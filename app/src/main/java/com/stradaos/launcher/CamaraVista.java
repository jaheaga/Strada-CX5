package com.stradaos.launcher;

import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;

/**
 * Fork: otra señal de la reversa, para cuando la unidad no ha dicho nada (solo avisa los cambios). com.tw.reverse escribe
 * REVERSE_STATUS_FOR_PROTOCOL en 1 al poner la cámara y en 0 al quitarla. Con la cámara a la vista no se le pone nada encima; sin
 * esa señal, no saber vale igual que «quitada»: nadie espera. Si com.tw.reverse se cae, el 1 se queda pegado: solo se le cree unos
 * minutos. Lo que diga la unidad manda siempre.
 */
final class CamaraVista {
    private CamaraVista() { }

    static final long OLD = 180000;
    private static Uri at;
    private static Handler h;
    private static Context app;
    private static boolean seen;
    private static long since;

    static void start(Context c) {
        if (app != null) return;
        app = c.getApplicationContext();
        at = Uri.withAppendedPath(Settings.System.CONTENT_URI, "REVERSE_STATUS_FOR_PROTOCOL");
        h = new Handler(Looper.getMainLooper());
        try {
            app.getContentResolver().registerContentObserver(at, false, new ContentObserver(h) { @Override public void onChange(boolean self) { look(); } });
        } catch (RuntimeException ignored) { }
        look();
    }

    /** Se vuelve a leer: al arrancar, al cambiar y al encenderse la pantalla. */
    static void look() {
        if (app == null) return;
        seen = read();
        since = SystemClock.elapsedRealtime();
        h.removeCallbacks(CHANGED);
        if (seen) h.postDelayed(CHANGED, OLD);
        CHANGED.run();
    }

    private static final Runnable CHANGED = new Runnable() { public void run() { BordeVivo.look(); } };   // MovilDestino mira solo mientras espera

    /** Lo que se sabe de la reversa, contando la cámara: ReversaSabida.UNKNOWN, OFF u ON. */
    static int reverse() { return mix(ReversaSabida.state(), seen, SystemClock.elapsedRealtime() - since); }

    static int mix(int known, boolean camera, long lasts) { return known == ReversaSabida.UNKNOWN && camera && lasts < OLD ? ReversaSabida.ON : known; }

    private static boolean read() {
        Cursor r = null;
        try {
            r = app.getContentResolver().query(at, new String[]{"value"}, null, null, null);
            return r != null && r.moveToFirst() && "1".equals(r.getString(0));
        } catch (RuntimeException e) { return false; }
        finally { if (r != null) r.close(); }
    }
}
