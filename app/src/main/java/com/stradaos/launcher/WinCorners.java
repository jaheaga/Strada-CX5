package com.stradaos.launcher;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;

/**
 * Fork: esquinas redondeadas para la ventana de Waze o Maps. La ventana es de la otra app y Android no deja recortarla, así
 * que se ponen encima cuatro ventanitas del color del fondo, del tamaño de cada esquina y que dejan pasar los toques. Hace
 * falta «Mostrar sobre otras apps»; sin ese permiso no se hace nada. Si algo falla, se quitan todas.
 */
final class WinCorners {
    private WinCorners() { }

    private static final View[] views = new View[4];
    private static WindowManager wm;
    private static Rect at;

    /** r: la ventana, en píxeles de la pantalla. bg: el fondo del tema (a cualquier escala). */
    static void show(Activity a, Rect r, float radius, Bitmap bg, int fallback) {
        if (Build.VERSION.SDK_INT < 26 || r == null || !Modern.canOverlay(a)) { hide(); return; }
        if (r.equals(at) && views[0] != null) return;
        hide();
        BordeVivo.want(a, r);
        int z = Math.round(radius);
        if (z < 4) return;
        try {
            wm = (WindowManager) a.getApplicationContext().getSystemService(Context.WINDOW_SERVICE);
            android.graphics.Point p = new android.graphics.Point();
            wm.getDefaultDisplay().getRealSize(p);
            for (int i = 0; i < 4; i++) {
                boolean right = (i & 1) == 1, bottom = i > 1;
                int x = right ? r.right - z : r.left, y = bottom ? r.bottom - z : r.top;
                Corner v = new Corner(a.getApplicationContext(), right, bottom, color(bg, p, right ? r.right + 2 : r.left - 3, bottom ? r.bottom + 2 : r.top - 3, fallback));
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(z, z, x, y, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
                lp.gravity = Gravity.TOP | Gravity.LEFT;
                lp.windowAnimations = 0;
                if (Build.VERSION.SDK_INT >= 30) lp.setFitInsetsTypes(0);
                if (Build.VERSION.SDK_INT >= 28) lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
                lp.setTitle("StradaEsquina");
                wm.addView(v, lp);
                views[i] = v;
            }
            at = new Rect(r);
        } catch (Throwable e) {
            android.util.Log.w("StradaVentana", "esquinas: " + e);
            hide();
        }
    }

    static void hide() {
        BordeVivo.want(null, null);
        at = null;
        for (int i = 0; i < 4; i++) {
            View v = views[i];
            views[i] = null;
            if (v != null) try { wm.removeViewImmediate(v); } catch (Throwable ignored) { }
        }
    }

    private static int color(Bitmap b, android.graphics.Point screen, int x, int y, int fallback) {
        try {
            if (b == null || b.isRecycled()) return fallback;
            int bx = x * b.getWidth() / Math.max(1, screen.x), by = y * b.getHeight() / Math.max(1, screen.y);
            return 0xFF000000 | b.getPixel(Math.max(0, Math.min(b.getWidth() - 1, bx)), Math.max(0, Math.min(b.getHeight() - 1, by)));
        } catch (Throwable e) { return fallback; }
    }

    /** Lo que queda por fuera del cuarto de círculo. */
    private static final class Corner extends View {
        private final boolean right, bottom;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        Corner(Context c, boolean right, boolean bottom, int color) {
            super(c);
            this.right = right; this.bottom = bottom;
            p.setColor(color);
        }
        @Override protected void onDraw(Canvas c) {
            float z = getWidth();
            path.reset();
            path.setFillType(Path.FillType.EVEN_ODD);
            path.addRect(0, 0, z, z, Path.Direction.CW);
            path.addCircle(right ? 0 : z, bottom ? 0 : z, z, Path.Direction.CW);
            c.save();
            c.clipRect(0, 0, z, z);
            c.drawPath(path, p);
            c.restore();
        }
    }
}
