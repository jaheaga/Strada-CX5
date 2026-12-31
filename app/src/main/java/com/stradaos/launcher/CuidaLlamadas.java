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
 * si el dueño la apagó. De paso se le cuenta si está puesta la reversa, solo si se sabe (ver ReversaSabida).
 */
final class CuidaLlamadas implements Runnable {
    private static final String TAG = "CuidaLlamadas", PKG = "com.topwayllamadas.app";
    private static final long EVERY = 60000, MIN = 5000;

    private final Main m;
    private long sentAt = -MIN;
    private boolean on;
    private static boolean told, ready;
    private static CuidaLlamadas current;   // la de la pantalla que hay

    CuidaLlamadas(Main m) { this.m = m; }

    /**
     * Lo de la reversa vive mientras viva la app, no la pantalla: si Android la rehace, un cambio en ese momento también se cuenta
     * y la pantalla apagada también se nota.
     */
    private static void setUp(Context c) {
        if (ready) return;
        ready = true;
        final Context app = c.getApplicationContext();
        CamaraVista.start(app);
        ReversaSabida.onChange = new Runnable() { public void run() {
            BordeVivo.look();
            TemaProvider.reverseChanged(app);
            CuidaLlamadas now = current;   // se volvió a no saber con la pantalla encendida: a mirar otra vez la velocidad
            if (now != null && ReversaSabida.state() == ReversaSabida.UNKNOWN && !ReversaSabida.asleep()) now.watch.run();
            send(app, ReversaSabida.state() != ReversaSabida.UNKNOWN);   // al olvidarla (pantalla apagada) no se abre a nadie, solo se cuenta
        } };
        try {
            IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
            f.addAction(Intent.ACTION_SCREEN_ON);
            app.registerReceiver(new BroadcastReceiver() {
                @Override public void onReceive(Context x, Intent i) {
                    if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) { ReversaSabida.awake(SystemClock.elapsedRealtime()); ZlinkSuena.awake(SystemClock.elapsedRealtime()); CamaraVista.look(); return; }
                    told = false;
                    ReversaSabida.forget();
                    ZlinkSuena.asleep(SystemClock.elapsedRealtime());
                }
            }, f);
            // la app arrancó con la pantalla apagada (Android la había cerrado): es lo mismo que haberla visto apagarse
            android.os.PowerManager p = (android.os.PowerManager) app.getSystemService(Context.POWER_SERVICE);
            if (!(Main.SDK >= 20 ? p.isInteractive() : p.isScreenOn())) ReversaSabida.forget();
            else ReversaSabida.awake(SystemClock.elapsedRealtime());   // lo medido antes de arrancar no cuenta
        } catch (Throwable ignored) { }
    }

    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) { m.h.removeCallbacks(CuidaLlamadas.this); m.h.removeCallbacks(watch); }
            else { now(); watch.run(); }
        }
    };

    /** Mientras no se sepa la reversa: andando rápido, no está puesta. Se deja de mirar apenas se sabe. */
    private final Runnable watch = new Runnable() { public void run() {
        m.h.removeCallbacks(this);
        if (!on || !Tw.present || ReversaSabida.state() != ReversaSabida.UNKNOWN) return;
        if (TwSource.listening()) look(SystemClock.elapsedRealtime());
        m.h.postDelayed(this, 1000);
    } };

    /** Con el escáner de demostración, ninguna. */
    private void look(long now) {
        if (Obd.running() && "demo".equals(m.prefs.getString("obd_addr", "demo"))) return;
        ReversaSabida.speeds(m.gpsKmh(), m.gpsAt() > 0 ? HoraGps.at() : 0, m.gpsAccuracy(), Obd.SPEED.value, Obd.SPEED.has() ? Obd.SPEED.at : 0, now);
    }

    void start() {
        on = true;
        current = this;
        setUp(m);
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_ON);
        f.addAction(Intent.ACTION_SCREEN_OFF);
        try { m.registerReceiver(screen, f); } catch (Throwable ignored) { }
        now();
        watch.run();
    }

    void stop() {
        on = false;
        if (current == this) current = null;
        m.h.removeCallbacks(watch);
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
        send(m, true);
    }

    /** «wake»: también si la unidad la había cerrado a la fuerza. */
    private static void send(Context c, boolean wake) {
        ApplicationInfo a;
        try { a = c.getPackageManager().getApplicationInfo(PKG, 0); } catch (Throwable e) { return; }   // no está instalada
        boolean closed = (a.flags & ApplicationInfo.FLAG_STOPPED) != 0;
        int r = ReversaSabida.state();
        try {
            Intent i = new Intent(PKG + ".DESPERTAR").setClassName(PKG, PKG + ".Despertar")
                .putExtra("reversaSabida", r != ReversaSabida.UNKNOWN).putExtra("reversa", r == ReversaSabida.ON);
            if (wake) i.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
            c.sendBroadcast(i);
            // en el registro, solo la primera vez tras despertar y cuando la habían cerrado
            if (wake && (!told || closed)) Log.i(TAG, "se despierta a StradaCaller" + (closed ? " (la habían cerrado)" : "") + ", reversa sabida=" + (r != ReversaSabida.UNKNOWN));
        } catch (Throwable e) {
            if (!told) Log.w(TAG, "no se pudo despertar a StradaCaller: " + e.getClass().getSimpleName());
        }
        if (wake) told = true;
    }
}
