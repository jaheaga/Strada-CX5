package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.os.SystemClock;
import android.util.Log;

/**
 * Fork: mantiene encendida a StradaCaller. Al apagar el carro, la unidad la cierra a la fuerza y nadie la vuelve a abrir (29 dic.
 * 2026); StradaAuto sí sigue. Se le avisa al arrancar, al despertar, al volver al inicio y cada minuto con la pantalla
 * encendida. Android no deja saber si su servicio sigue vivo, así que se avisa siempre: ella solo enciende lo que falte, y nada
 * si el dueño la apagó. De paso se le cuenta si está puesta la reversa, solo cuando la unidad lo ha dicho de verdad.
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
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) { TwSource.slept(); m.h.removeCallbacks(CuidaLlamadas.this); told = false; }
            else now();
        }
    };

    void start() {
        on = true;
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        try { m.registerReceiver(screen, f); } catch (Throwable ignored) { }
        now();
    }

    void stop() {
        on = false;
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
        boolean closed = (a.flags & ApplicationInfo.FLAG_STOPPED) != 0, known = TwSource.reverseKnown();
        try {
            m.sendBroadcast(new Intent(PKG + ".DESPERTAR").setClassName(PKG, PKG + ".Despertar").addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                .putExtra("reversaSabida", known).putExtra("reversa", known && TwSource.reverseSaid()));
            // en el registro, solo la primera vez tras despertar y cuando la habían cerrado
            if (!told || closed) Log.i(TAG, "se despierta a StradaCaller" + (closed ? " (la habían cerrado)" : "") + ", reversa sabida=" + known);
        } catch (Throwable e) {
            if (!told) Log.w(TAG, "no se pudo despertar a StradaCaller: " + e.getClass().getSimpleName());
        }
        told = true;
    }
}
