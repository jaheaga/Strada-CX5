package com.stradaos.launcher;

import android.app.Activity;
import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

/**
 * Fork: que respondan los botones pegados a la ventana de Waze o Maps. Android le da a esa ventana también los toques que caen hasta
 * 30 dp por fuera de su borde (para cambiarle el tamaño): en la CX-5 se perdía el tercio derecho de toda la barra de apps y el borde
 * de la tarjeta de música (31 dic. 2026). Dos franjas invisibles, a cada lado y sin pisar la ventana, reciben esos toques y se los
 * pasan a StradaAuto donde cayeron.
 *
 * Se ponen y se quitan con las esquinas (WinCorners): solo con la ventana puesta y StradaAuto a la vista, y con el permiso «Mostrar
 * sobre otras apps». Se quitan con la reversa puesta o la cámara a la vista, en una llamada (la tarjeta de StradaCaller también va encima) y si otra app
 * pone algo translúcido delante. Sin saber de la reversa sí van (el dueño, 31 dic. 2026): la unidad solo avisa los cambios, y la
 * barra tiene que responder desde que enciende el carro. Si StradaAuto se cierra de golpe, Android las quita con ella.
 */
final class BordeVivo {
    private BordeVivo() { }

    /** Lo que Android le agrega a la ventana, y 1 dp por los redondeos. */
    private static final int REACH = 31;
    private static final Handler ui = new Handler(Looper.getMainLooper());

    private static final View[] views = new View[2];
    private static WindowManager wm;
    private static Activity owner;   // de quién son los botones; null = no se quieren
    private static Rect want, at;
    private static boolean call, inside, covered;
    private static Activity held;    // a quién se le está pasando un toque
    private static View touched;     // por cuál franja

    /** r: la ventana, en píxeles de la pantalla. null: no hay. Siempre en el hilo principal. */
    static void want(Activity a, Rect r) { owner = r == null ? null : a; want = r == null ? null : new Rect(r); look(); }

    /** Aviso de llamada de com.tw.bt: 0 = libre. */
    static void call(int state) {
        ui.removeCallbacks(callEnd);
        if (state != 0) { call = true; look(); } else ui.postDelayed(callEnd, 2000);   // la tarjeta de la llamada puede seguir un momento
    }

    private static final Runnable callEnd = new Runnable() { public void run() { call = false; look(); } };

    /** StradaAuto en pausa: hay algo de otra app delante, aunque se vea por detrás. Antes de Android 10 no se sabe: también pasa con Waze. */
    static void covered(boolean on) { covered = on && Build.VERSION.SDK_INT >= 29; look(); }

    static boolean allowed(int reverse, boolean call, boolean covered) { return reverse != ReversaSabida.ON && !call && !covered; }

    /** Cada toque que recibe StradaAuto. Otro dedo, por fuera de la franja, se queda con el gesto: lo que siga por ella ya no cuenta. */
    static void touch(MotionEvent e) { if (!inside && e.getActionMasked() == MotionEvent.ACTION_DOWN) { held = null; touched = null; } }

    /** Cambió la ventana, la reversa o la llamada. */
    static void look() {
        if (want == null || Build.VERSION.SDK_INT < 26 || !allowed(CamaraVista.reverse(), call, covered) || !Modern.canOverlay(owner)) { remove(); return; }
        if (want.equals(at)) return;
        remove();
        try {
            wm = (WindowManager) owner.getApplicationContext().getSystemService(Context.WINDOW_SERVICE);
            int w = Math.round(REACH * owner.getResources().getDisplayMetrics().density);
            for (int i = 0; i < 2; i++) add(i, i == 0 ? want.left - w : want.right, w);
            at = new Rect(want);
            Log.i("StradaVentana", "bordes puestos " + at.toShortString());
        } catch (Throwable e) {
            Log.w("StradaVentana", "bordes: " + e);
            remove();
        }
    }

    private static void add(int i, final int x, int w) {
        final Activity a = owner;
        final int y = want.top;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(w, want.height(), x, y, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        lp.windowAnimations = 0;
        if (Build.VERSION.SDK_INT >= 30) lp.setFitInsetsTypes(0);
        if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        lp.setTitle("StradaBorde");
        View v = new View(a.getApplicationContext()) {
            @Override public boolean onTouchEvent(MotionEvent e) {
                int k = e.getActionMasked();
                if (k == MotionEvent.ACTION_DOWN) { if (held != null) return true; held = a; touched = this; }   // un dedo a la vez
                else if (held == null || touched != this) return true;   // ya se canceló
                if (k == MotionEvent.ACTION_UP || k == MotionEvent.ACTION_CANCEL) held = null;
                pass(a, e, x, y);
                return true;
            }
        };
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        wm.addView(v, lp);
        views[i] = v;
    }

    /** El mismo toque, en las medidas de StradaAuto. */
    private static void pass(Activity a, MotionEvent e, int x, int y) {
        MotionEvent t = MotionEvent.obtain(e);
        inside = true;
        try {
            int[] o = new int[2];
            a.getWindow().getDecorView().getLocationOnScreen(o);
            t.offsetLocation(x - o[0], y - o[1]);
            a.dispatchTouchEvent(t);
        } finally { inside = false; t.recycle(); }
    }

    private static void remove() {
        at = null;
        final Activity a = held;
        held = null;
        touched = null;
        for (int i = 0; i < 2; i++) {
            View v = views[i];
            views[i] = null;
            if (v != null) try { if (inside) wm.removeView(v); else wm.removeViewImmediate(v); } catch (Throwable ignored) { }
        }
        // con el dedo puesto: ya no llegará cuando se levante, y el botón quedaría oprimido
        if (a == null) return;
        if (inside) ui.post(new Runnable() { public void run() { cancel(a); } }); else cancel(a);
    }

    private static void cancel(Activity a) {
        long now = SystemClock.uptimeMillis();
        MotionEvent c = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, 0, 0, 0);
        a.dispatchTouchEvent(c);
        c.recycle();
    }
}
