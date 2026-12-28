package com.stradaos.launcher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Fork: la app de música de la pantalla (YouTube Music…) como fuente que se escoge, esté sonando o no. Si está cerrada, se abre, se le
 * pide que suene y se vuelve a StradaOS. Si no arranca sola (la primera vez, o sin una canción a medias), se queda abierta para escoger.
 */
final class AppSource {
    private AppSource() { }

    static final String CHOSEN = "aa_src_app";
    private static final String LAST = "aa_src_last", YTM = "com.google.android.apps.youtube.music";
    private static final Handler ui = new Handler(Looper.getMainLooper());
    /** Sube con cada toque del selector: lo que estuviera esperando deja de valer. */
    private static int turn;

    static void cancel() { turn++; }

    /** Cuál va en el botón: la que suena, la escogida, la que está en pausa, la última que sonó o la que haya instalada. null: ninguna. */
    static String pkg(Context c, SharedPreferences p, String[] known) {
        String now = MediaWatcher.appPkg;
        if (now != null && !now.equals(p.getString(LAST, null))) p.edit().putString(LAST, now).apply();
        if (now != null && MediaWatcher.appOn) return now;
        String comp = p.getString(CHOSEN, null);
        ComponentName cn = comp == null ? null : ComponentName.unflattenFromString(comp);
        if (cn != null && installed(c, cn.getPackageName())) return cn.getPackageName();
        if (now != null) return now;
        String last = p.getString(LAST, null);
        if (last != null && installed(c, last)) return last;
        if (installed(c, YTM)) return YTM;
        for (String k : known) if (installed(c, k)) return k;
        return null;
    }

    private static boolean installed(Context c, String pkg) {
        try { return c.getPackageManager().getLaunchIntentForPackage(pkg) != null; } catch (Throwable e) { return false; }
    }

    private static boolean on(String pkg) { return MediaWatcher.appOn && pkg.equals(MediaWatcher.appPkg); }

    /** El toque en el botón. open: la abre como cualquier otra app. */
    static void take(final Activity a, final String pkg, final Runnable open) {
        final int t = ++turn;
        if (!MediaWatcher.playPkg(pkg)) { start(a, pkg, open, t); return; }
        // tenía una sesión, pero puede estar dormida: si no suena, se abre
        ui.postDelayed(new Runnable() { public void run() { if (t == turn && !on(pkg)) start(a, pkg, open, t); } }, 4000);
    }

    private static void start(final Activity a, final String pkg, Runnable open, final int t) {
        if (a.isFinishing() || TwSource.reverse()) return;
        open.run();
        final long t0 = SystemClock.elapsedRealtime();
        ui.postDelayed(new Runnable() {
            int asked;
            public void run() {
                long d = SystemClock.elapsedRealtime() - t0;
                if (t != turn || a.isFinishing() || d > 15000) return;
                if (on(pkg)) { if (!TwSource.reverse()) back(a); return; }
                // se le pide dos veces: recién abierta puede no estar lista
                if (asked < 2 && d > (asked == 0 ? 1500 : 6000) && MediaWatcher.playPkg(pkg)) asked++;
                ui.postDelayed(this, 500);
            }
        }, 1000);
    }

    private static void back(Activity a) {
        try {
            a.startActivity(new Intent(a, a.getClass()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        } catch (Throwable ignored) { }   // sin permiso para volver, queda la app abierta y sonando
    }
}
