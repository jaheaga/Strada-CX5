package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.SystemClock;

/**
 * Fork: que apagar el carro no se lleve el final del viaje. En la unidad (30 dic. 2026) la pantalla no se apaga sola: al quitar el
 * contacto avisa ACC_OFF, medio segundo después cierra a la fuerza todas las apps, StradaAuto renace por ser la de inicio y a los diez
 * segundos la cierra otra vez. «Se apagó la pantalla» llega cuando ya no hay a quién avisarle, o al volver a encender.
 */
final class ViajeSeguro implements Obd.Listener {
    static final String OFF = "com.unisound.intent.action.ACC_OFF", SHUTDOWN = "com.unisound.intent.action.DO_SHUTDOWN";
    private static final long EACH = 5000, ONCE = 5000;

    private final Main m;
    private final Runnable bye;      // lo que se le dice al celular al apagar
    private long at, offAt = Long.MIN_VALUE;

    ViajeSeguro(Main m, Runnable bye) { this.m = m; this.bye = bye; }

    private final BroadcastReceiver off = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { off(); } };

    void start() {
        IntentFilter f = new IntentFilter(OFF);
        f.addAction(SHUTDOWN);
        try { m.registerReceiver(off, f); } catch (Throwable e) { Guard.log("Viaje: no se oye el apagado: " + e); }
        Obd.addListener(this);
    }

    void stop() {
        Obd.removeListener(this);
        try { m.unregisterReceiver(off); } catch (Throwable ignored) { }
    }

    /** Con otra app a pantalla completa nadie recogía lo que mide el escáner: quedaba en memoria hasta volver, y se perdía al apagar. */
    @Override public void onObd() {
        if (m.resumed) return;       // a la vista ya lo recoge la pantalla, con cada lectura
        long now = SystemClock.elapsedRealtime();
        if (now - at < EACH) return;
        at = now;
        m.odoFromObd();
    }

    /** Las dos señales llegan juntas: vale la primera. Se escribe de una vez, sin dejarlo para después. */
    private void off() {
        long now = SystemClock.elapsedRealtime();
        if (offAt != Long.MIN_VALUE && now - offAt < ONCE) return;
        offAt = now;
        try {
            m.odoFromObd();
            MovilViajes.save();
            Prestado.save();
            m.odoSave();
            Obd.tripSave();
            CarTrip.save(m.prefs);   // de último: es el archivo grande, y escribe también lo de arriba
        } catch (Throwable e) { Guard.log("Viaje, al apagar: " + e); }
        bye.run();
        android.util.Log.i("StradaViaje", "apagado: guardado en " + (SystemClock.elapsedRealtime() - now) + " ms");
    }
}
