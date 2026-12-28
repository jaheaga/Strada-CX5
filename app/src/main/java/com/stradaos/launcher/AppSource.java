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
    /** Sube con cada toque del selector y cada vez que la persona hace otra cosa: lo que estuviera esperando deja de valer. */
    private static int turn;
    private static boolean opened;   // la app se abrió desde aquí y aún no se ha vuelto

    interface Host {
        /** Abre la app como cualquier otra. */
        void open();
        /** StradaOS está a la vista. */
        boolean visible();
        /** Ya suena: lo que sonaba en el celular se puede pausar. */
        void playing();
    }

    static void cancel() { turn++; opened = false; MediaWatcher.appTurn++; }

    /** StradaOS volvió a verse sin que lo pidiéramos: la persona se devolvió sola. */
    static void shown() { if (opened) cancel(); }

    /** Cuál va en el botón: la que suena, la escogida, la que está en pausa, la última que sonó o la que haya instalada. null: ninguna. */
    static String pkg(Context c, SharedPreferences p, String[] known) {
        String now = MediaWatcher.appPkg;
        // solo apps de música: un video en el navegador no se queda con el botón
        if (now != null && java.util.Arrays.asList(known).contains(now) && !now.equals(p.getString(LAST, null))) p.edit().putString(LAST, now).apply();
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

    /** El toque en el botón: si la app tiene sesión, que suene; si no, o si está dormida, se abre. */
    static void take(final Activity a, final String pkg, final Host host) {
        cancel();
        final int t = turn;
        if (!MediaWatcher.playPkg(pkg)) { start(a, pkg, host, t); return; }
        final long t0 = SystemClock.elapsedRealtime();
        ui.postDelayed(new Runnable() { public void run() {
            if (t != turn) return;
            if (on(pkg)) { host.playing(); return; }
            if (SystemClock.elapsedRealtime() - t0 < 4000) { ui.postDelayed(this, 400); return; }
            if (host.visible()) start(a, pkg, host, t);   // si ya se fue a otra app, no se le pone nada encima
        } }, 400);
    }

    private static void start(final Activity a, final String pkg, final Host host, final int t) {
        if (a.isFinishing() || TwSource.reverse()) return;
        host.open();
        opened = true;
        final long t0 = SystemClock.elapsedRealtime();
        ui.postDelayed(new Runnable() {
            long asked, sounded;
            public void run() {
                if (t != turn || a.isFinishing()) return;
                long now = SystemClock.elapsedRealtime();
                if (on(pkg)) {
                    if (TwSource.reverse()) { ui.postDelayed(this, 500); return; }   // al salir de reversa
                    if (sounded == 0) { sounded = now; host.playing(); }
                    // puede sonar antes de que la app termine de taparla; si la persona ya se devolvió, shown() anuló todo esto
                    if (host.visible() && now - sounded < 6000) { ui.postDelayed(this, 300); return; }
                    opened = false;
                    if (!host.visible()) back(a);
                    return;
                }
                // un solo pedido, y poco tiempo: si no arrancó, la persona ya está escogiendo su canción y no se le interrumpe
                if (asked == 0 && now - t0 > 1500 && MediaWatcher.playPkg(pkg)) asked = now;
                if (asked > 0 ? now - asked > 3500 : now - t0 > 8000) { opened = false; return; }
                ui.postDelayed(this, 400);
            }
        }, 1000);
    }

    private static void back(Activity a) {
        try {
            a.startActivity(new Intent(a, a.getClass()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP));
        } catch (Throwable ignored) { }   // sin permiso para volver, queda la app abierta y sonando
    }
}
