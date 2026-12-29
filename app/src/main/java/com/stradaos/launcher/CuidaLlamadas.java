package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

/**
 * Fork: mantiene encendida a StradaCaller. Al apagar el carro, la unidad la cierra a la fuerza y nadie la vuelve a abrir (29 dic.
 * 2026); StradaAuto sí sigue. Se le avisa al arrancar, al despertar, al volver al inicio y cada minuto con la pantalla
 * encendida. Android no deja saber si su servicio sigue vivo, así que se avisa siempre: ella solo enciende lo que falte, y nada
 * si el dueño la apagó. De paso se le cuenta si está puesta la reversa, solo si se sabe (ver ReversaSabida).
 */
final class CuidaLlamadas implements Runnable {
    private static final String TAG = "CuidaLlamadas", PKG = "com.topwayllamadas.app";
    private static final long EVERY = 60000, MIN = 5000;

    private final Main m;
    private long sentAt = -MIN;
    private boolean on, told;

    CuidaLlamadas(Main m) { this.m = m; }

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) { m.h.removeCallbacks(CuidaLlamadas.this); m.h.removeCallbacks(watch); told = false; }
            else { now(); watch.run(); }
        }
    };

    /** La reversa entró o salió: se cuenta ya, por si su servicio está arrancando justo ahora. */
    private final Runnable reverse = new Runnable() { public void run() {
        TemaProvider.reverseChanged(m);
        CuidaLlamadas.this.run();
        note("cambió");
    } };

    /** Mientras no se sepa la reversa: andando rápido, no está puesta. Se deja de mirar apenas se sabe. */
    private final Runnable watch = new Runnable() { public void run() {
        m.h.removeCallbacks(this);
        if (!on || !Tw.present || ReversaSabida.known()) return;
        if (TwSource.listening()) ReversaSabida.speed(speed(), SystemClock.elapsedRealtime());
        m.h.postDelayed(this, 1500);
    } };

    /** La del escáner si está fresca; si no, la del GPS. Con el escáner de demostración, ninguna. */
    private float speed() {
        if (Obd.running() && "demo".equals(m.prefs.getString("obd_addr", "demo"))) return Float.NaN;
        return Obd.SPEED.has() && SystemClock.elapsedRealtime() - Obd.SPEED.at < 3000 ? Obd.SPEED.value : m.currentKmh();
    }

    /** Solo para aprender: si este ajuste de la unidad dice cómo está la reversa al arrancar. Se lee y se anota; no se usa. */
    private static final String SETTING = "REVERSE_STATUS_FOR_PROTOCOL";
    private void note(String when) {
        String v;
        try { v = Settings.System.getString(m.getContentResolver(), SETTING); } catch (Throwable e) { v = "no se pudo leer"; }
        Log.i(TAG, when + ": reversa " + (!ReversaSabida.known() ? "sin saber" : ReversaSabida.on() ? "puesta" : "quitada") + ", " + SETTING + "=" + v);
    }
    private final ContentObserver setting = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override public void onChange(boolean self) { note("cambió el ajuste"); }
    };

    void start() {
        on = true;
        ReversaSabida.onChange = reverse;
        note("al arrancar");
        try { m.getContentResolver().registerContentObserver(Settings.System.getUriFor(SETTING), false, setting); } catch (Throwable ignored) { }
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        try { m.registerReceiver(screen, f); } catch (Throwable ignored) { }
        now();
        watch.run();
    }

    void stop() {
        on = false;
        if (ReversaSabida.onChange == reverse) ReversaSabida.onChange = null;   // si ya hay otra pantalla, es de ella
        m.h.removeCallbacks(watch);
        try { m.getContentResolver().unregisterContentObserver(setting); } catch (Throwable ignored) { }
        m.h.removeCallbacks(this);
        try { m.unregisterReceiver(screen); } catch (Throwable ignored) { }
    }

    /** Al arrancar, despertar o volver al inicio; varias seguidas valen por una. */
    void now() {
        if (!on) return;
        if (SystemClock.elapsedRealtime() - sentAt >= MIN) run();
        else { m.h.removeCallbacks(this); m.h.postDelayed(this, MIN); }
    }

    @Override public void run() {
        m.h.removeCallbacks(this);
        if (!on) return;
        m.h.postDelayed(this, EVERY);
        sentAt = SystemClock.elapsedRealtime();
        ApplicationInfo a;
        try { a = m.getPackageManager().getApplicationInfo(PKG, 0); } catch (Throwable e) { return; }   // no está instalada
        boolean closed = (a.flags & ApplicationInfo.FLAG_STOPPED) != 0, known = ReversaSabida.known();
        try {
            m.sendBroadcast(new Intent(PKG + ".DESPERTAR").setClassName(PKG, PKG + ".Despertar").addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                .putExtra("reversaSabida", known).putExtra("reversa", ReversaSabida.on()));
            // en el registro, solo la primera vez tras despertar y cuando la habían cerrado
            if (!told || closed) Log.i(TAG, "se despierta a StradaCaller" + (closed ? " (la habían cerrado)" : "") + ", reversa sabida=" + known);
        } catch (Throwable e) {
            if (!told) Log.w(TAG, "no se pudo despertar a StradaCaller: " + e.getClass().getSimpleName());
        }
        told = true;
    }
}
