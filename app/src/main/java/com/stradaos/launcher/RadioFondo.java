package com.stradaos.launcher;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/**
 * Fork: el fondo de la tarjeta de la radio. Los colores salen del logo de la emisora y abajo va la escala de un radio de carro con la
 * aguja en su lugar. Al cambiar de emisora los colores se funden y la aguja se desliza; quieto no gasta nada.
 */
final class RadioFondo extends Drawable {
    private final float s, scaleY;      // px por unidad y altura de la escala
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
    private final Path clip = new Path();
    private final Typeface face = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private int freq;
    private Bitmap art;
    private final float[] now = new float[7], goal = new float[7];   // los dos colores (r, g, b) y la aguja, de 0 a 1
    private long at;                    // último cuadro; 0 = quieto

    RadioFondo(float s, float scaleY) { this.s = s; this.scaleY = scaleY; }

    void set(int freq, Bitmap art) {
        if (freq == this.freq && art == this.art) return;
        boolean jump = this.freq == 0 || freq < 2000 != this.freq < 2000;   // recién abierta o cambió de banda: la escala es otra
        this.freq = freq; this.art = art;
        colors();
        goal[6] = Math.max(0, Math.min(1, am() ? (freq - 530) / 1200f : (freq - 8800) / 2000f));
        if (jump) System.arraycopy(goal, 0, now, 0, 7);
        at = SystemClock.uptimeMillis();
        invalidateSelf();
    }

    /** Un cuadro de la animación. */
    private void step() {
        if (at == 0) return;
        long t = SystemClock.uptimeMillis();
        float k = 1 - (float) Math.exp(-Math.min(50, t - at) / 130f), left = 0;
        at = t;
        for (int i = 0; i < 7; i++) {
            now[i] += (goal[i] - now[i]) * k;
            left = Math.max(left, Math.abs(goal[i] - now[i]) * (i < 6 ? 1 / 255f : 1));
        }
        if (left < 0.002f) { System.arraycopy(goal, 0, now, 0, 7); at = 0; }
        else scheduleSelf(new Runnable() { public void run() { invalidateSelf(); } }, t + 16);
    }

    private static void put(float[] to, int i, int color) { to[i] = Color.red(color); to[i + 1] = Color.green(color); to[i + 2] = Color.blue(color); }

    /** Los dos tonos que más pesan en el logo; sin logo o en blanco y negro, según el lugar en el dial: azul abajo, rojo arriba. */
    private void colors() {
        float[] w = new float[24], hsv = new float[3];
        float total = 0;
        if (art != null) {
            Bitmap t = Bitmap.createScaledBitmap(art, 32, 32, true);
            for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
                int k = t.getPixel(x, y);
                if (Color.alpha(k) < 128) continue;
                Color.colorToHSV(k, hsv);
                if (hsv[1] < 0.3f || hsv[2] < 0.25f) continue;
                float q = hsv[1] * hsv[2];
                w[(int) (hsv[0] / 15) % 24] += q;
                total += q;
            }
        }
        float h1, h2;
        if (total < 25) {
            float at = am() ? (freq - 530) / 1170f : (freq - 8800) / 2000f;
            h1 = 215 + 145 * Math.max(0, Math.min(1, at));
            h2 = h1 + 32;
        } else {
            int i1 = best(w, -1), i2 = best(w, i1);
            h1 = i1 * 15 + 7;
            h2 = i2 >= 0 && w[i2] > w[i1] * 0.08f ? i2 * 15 + 7 : h1 + 22;
        }
        put(goal, 0, tone(h1, 0.86f, 0.66f));
        put(goal, 3, tone(h2, 0.82f, 0.56f));
    }

    private static int best(float[] w, int not) {
        int r = -1;
        for (int i = 0; i < 24; i++) {
            int d = not < 0 ? 12 : Math.min((i - not + 24) % 24, (not - i + 24) % 24);
            if (d >= 3 && w[i] > 0 && (r < 0 || w[i] > w[r])) r = i;
        }
        return r;
    }

    /** El amarillo oscuro se ve verde oliva: se lleva a dorado. El verde se baja un poco, para que el texto blanco se lea. */
    private static int tone(float h, float sat, float v) {
        h = (h + 360) % 360;
        if (h > 32 && h < 75) { h = 34; sat = 0.92f; }
        else if (h >= 75 && h < 170) v *= 0.76f;
        return Color.HSVToColor(new float[]{h, sat, v});
    }

    private static int mix(int x, float k) { return Color.rgb((int) (Color.red(x) * k), (int) (Color.green(x) * k), (int) (Color.blue(x) * k)); }
    private static int alpha(int x, int al) { return x & 0xFFFFFF | al << 24; }
    private boolean am() { return freq > 0 && freq < 2000; }

    @Override public void draw(Canvas cv) {
        Rect r = getBounds();
        float w = r.width(), hh = r.height();
        cv.save();
        clip.reset();
        clip.addRoundRect(new RectF(r), Aauto.R * s, Aauto.R * s, Path.Direction.CW);
        if (android.os.Build.VERSION.SDK_INT >= 18) cv.clipPath(clip);   // antes no se puede con aceleración
        step();
        color(cv, w, hh, Color.rgb((int) now[0], (int) now[1], (int) now[2]), Color.rgb((int) now[3], (int) now[4], (int) now[5]));
        if (freq > 0) dial(cv, w, hh);
        cv.restore();
    }

    private void fill(Canvas cv, float w, float hh, Shader sh) {
        p.setShader(sh);
        cv.drawRect(0, 0, w, hh, p);
        p.setShader(null);
    }

    private void color(Canvas cv, float w, float hh, int a, int b) {
        fill(cv, w, hh, new LinearGradient(0, 0, w * 0.35f, hh, mix(a, 0.72f), mix(a, 0.20f), Shader.TileMode.CLAMP));
        fill(cv, w, hh, new RadialGradient(w * 0.16f, hh * 0.22f, w * 0.75f, a, alpha(a, 0), Shader.TileMode.CLAMP));
        fill(cv, w, hh, new RadialGradient(w * 1.02f, hh * 0.05f, w * 0.72f, b, alpha(b, 0), Shader.TileMode.CLAMP));
        fill(cv, w, hh, new LinearGradient(0, hh * 0.45f, 0, hh, 0x00000000, 0x8C000000, Shader.TileMode.CLAMP));
    }

    /** La escala de un radio de carro, con la aguja donde está la emisora. */
    private void dial(Canvas cv, float w, float hh) {
        float x0 = 26 * s, x1 = w - 26 * s, y = scaleY * s;
        int lo = am() ? 530 : 8800, hi = am() ? 1730 : 10800, ink = 0xFFFFFFFF, step = am() ? 40 : 50, big = am() ? 200 : 400, from = am() ? 600 : 8800;
        float nx = x0 + (x1 - x0) * now[6];
        // la luz detrás de la aguja
        fill(cv, w, hh, new RadialGradient(nx, y + 6 * s, 62 * s, alpha(ink, 0x4C), alpha(ink, 0), Shader.TileMode.CLAMP));
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(face);
        p.setTextSize(12 * s);
        for (int f = am() ? 560 : lo; f <= hi; f += step) {
            boolean lab = (f - from) % big == 0, mid = !am() && f % 100 == 0;
            float x = x0 + (x1 - x0) * (f - lo) / (float) (hi - lo);
            float near = Math.max(0, 1 - Math.abs(x - nx) / (110 * s));
            p.setColor(alpha(ink, (int) ((lab ? 150 : mid ? 95 : 60) + near * 95)));
            p.setStrokeWidth((lab ? 2 : 1.4f) * s);
            cv.drawLine(x, y, x, y + (lab ? 15 : mid ? 10 : 6) * s, p);
            if (lab) cv.drawText(String.valueOf(f / (am() ? 1 : 100)), x, y + 30 * s, p);
        }
        p.setColor(ink);
        p.setStrokeWidth(3.2f * s);
        p.setStrokeCap(Paint.Cap.ROUND);
        cv.drawLine(nx, y - 5 * s, nx, y + 19 * s, p);
        p.setStrokeCap(Paint.Cap.BUTT);
    }

    @Override public void setAlpha(int x) { }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
