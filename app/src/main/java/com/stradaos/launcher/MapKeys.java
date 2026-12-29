package com.stradaos.launcher;

import android.app.Activity;
import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * Fork: la perilla con Waze o Maps en el lugar del mapa. Con esa ventana a la vista StradaOS no puede tener el foco (al
 * tomarlo, Android lo pone delante y la tapa), así que los giros le llegaban a la otra app y desde la perilla no se podía ir a
 * la música ni a la barra. Una ventanita de 1 píxel recibe las teclas y se las pasa a StradaOS.
 *
 * Al tocar la otra app se le devuelve el foco (para escribir una dirección) y se retoma al rato, sin el teclado abierto.
 * Hace falta «Mostrar sobre otras apps»; sin ese permiso no se hace nada.
 */
final class MapKeys {
    private MapKeys() { }

    interface Host {
        boolean mapKey(KeyEvent e);
        boolean keyboardOpen();
        /** StradaOS está a la vista y nada más lo tapa (ni otra ventana ni la cámara de reversa). */
        boolean mapKeysOk();
    }

    private static final long AFTER_TOUCH_MS = 10000;
    private static final Handler h = new Handler(Looper.getMainLooper());
    private static WindowManager wm;
    private static WindowManager.LayoutParams lp;
    private static View view;
    private static Host host;

    private static final Runnable take = new Runnable() { public void run() {
        if (view == null || host == null) return;
        if (host.keyboardOpen() || !host.mapKeysOk()) { h.postDelayed(this, 3000); return; }
        focus(true);
    }};

    static void show(Activity a, Host to) {
        if (Build.VERSION.SDK_INT < 26 || !Modern.canOverlay(a)) return;
        host = to;
        if (view != null) return;
        try {
            Context c = a.getApplicationContext();
            wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
            View v = new View(c) {
                @Override public boolean dispatchKeyEvent(KeyEvent e) {
                    if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) { if (e.getAction() == KeyEvent.ACTION_UP) give(AFTER_TOUCH_MS); return true; }
                    return host != null && host.mapKey(e);
                }
                @Override public boolean onTouchEvent(MotionEvent e) {
                    // un toque en otra app llega sin coordenadas; en StradaOS, con ellas
                    if (e.getAction() == MotionEvent.ACTION_OUTSIDE && e.getRawX() == 0 && e.getRawY() == 0) give(AFTER_TOUCH_MS);
                    return false;
                }
            };
            // NOT_TOUCH_MODAL: los toques siguen llegando a lo que hay debajo
            lp = new WindowManager.LayoutParams(1, 1, 0, 0, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                    | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                    | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
            lp.gravity = Gravity.TOP | Gravity.LEFT;
            lp.windowAnimations = 0;
            lp.setTitle("StradaPerilla");
            wm.addView(v, lp);
            view = v;
            // con el foco desde antes de que la otra app aparezca: si cambia después, Android saca su barra (ver Main.barWatch)
            android.util.Log.i("StradaVentana", "perilla: StradaOS, desde el comienzo");
        } catch (Throwable e) {
            android.util.Log.w("StradaVentana", "perilla: " + e);
            hide();
        }
    }

    static void hide() {
        h.removeCallbacks(take);
        View v = view;
        view = null;
        host = null;
        if (v != null) try { wm.removeViewImmediate(v); } catch (Throwable ignored) { }
    }

    /** Las teclas van a la otra app durante ese tiempo. */
    static void give(long ms) {
        if (view == null) return;
        focus(false);
        again(ms);
    }

    /** Se tocó StradaOS: la perilla vuelve a ser suya. */
    static void again(long ms) {
        if (view == null) return;
        h.removeCallbacks(take);
        h.postDelayed(take, ms);
    }

    private static void focus(boolean ours) {
        int f = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, alt = WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        int want = ours ? lp.flags & ~f | alt : lp.flags & ~alt | f;
        if (want == lp.flags) return;
        lp.flags = want;
        try { wm.updateViewLayout(view, lp); android.util.Log.i("StradaVentana", "perilla: " + (ours ? "StradaOS" : "la app del mapa")); }
        catch (Throwable e) { android.util.Log.w("StradaVentana", "perilla: " + e); hide(); }
    }
}
