package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/**
 * Fork: la curva del ecualizador, solo para ver. No lleva perillas ni carriles, que invitarían a arrastrar: barras desde el cero, su número
 * y la curva. La escala es siempre la misma, ±12 dB, para poder comparar un perfil con otro.
 */
final class EqGraph extends View {
    private static final int TOP = 12;
    private static final String[] ZONE = {"Graves", "Medios", "Agudos"};
    /** La primera banda de cada zona, y el final. */
    private static final int[] FROM = {0, 5, 11, 16};

    private final float s, f;
    private final int text, muted, line, red;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path curve = new Path(), fill = new Path();
    private final RectF r = new RectF();
    private final Typeface bold = Typeface.create("sans-serif-medium", Typeface.NORMAL), plain = Typeface.create("sans-serif", Typeface.NORMAL);
    private final String[] zone = new String[3];
    private int[] db;

    EqGraph(Context c, float s, float font, int text, int muted, int line, int red) {
        super(c);
        this.s = s; f = Math.min(font, 1.15f); this.text = text; this.muted = muted; this.line = line; this.red = red;
        for (int i = 0; i < 3; i++) zone[i] = I18n.t(ZONE[i]);
    }

    /** null = sin dato: queda la cuadrícula sola. */
    void set(int[] db) { this.db = db; invalidate(); }

    @Override protected void onDraw(Canvas g) {
        float x0 = 38 * s, w = (getWidth() - x0) / 16f, top = 20 * s, bottom = getHeight() - 60 * s, mid = (top + bottom) / 2, k = (bottom - top) / 2 / TOP;
        for (int d = -TOP; d <= TOP; d += 6) {
            p.setColor(d == 0 ? muted : line);
            p.setStrokeWidth((d == 0 ? 2 : 1.2f) * s);
            g.drawLine(x0, mid - d * k, getWidth(), mid - d * k, p);
            write(g, number(d), x0 - 8 * s, mid - d * k + 4 * s, 11, false, muted, Paint.Align.RIGHT);
        }
        if (db != null) {
            shape(x0, w, mid, k);
            p.setColor(red); p.setAlpha(46);
            g.drawPath(fill, p);
            p.setAlpha(255);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * s);
            g.drawPath(curve, p);
            p.setStyle(Paint.Style.FILL);
        }
        for (int i = 0; i < 16; i++) {
            float x = x0 + (i + 0.5f) * w;
            write(g, EqState.HZ[i], x, bottom + 31 * s, 11, false, muted, Paint.Align.CENTER);
            if (db == null) continue;
            float y = mid - db[i] * k;
            p.setColor(red);
            r.set(x - 4 * s, Math.min(y, mid), x + 4 * s, Math.max(y, mid));
            g.drawRoundRect(r, 3 * s, 3 * s, p);
            write(g, number(db[i]), x, db[i] < 0 ? y + 19 * s : y - 8 * s, 13, true, text, Paint.Align.CENTER);
        }
        for (int i = 0; i < 3; i++) write(g, zone[i], x0 + (FROM[i] + FROM[i + 1]) / 2f * w, bottom + 53 * s, 13, true, text, Paint.Align.CENTER);
    }

    private void shape(float x0, float w, float mid, float k) {
        curve.rewind();
        float px = x0, py = mid - db[0] * k;
        curve.moveTo(px, py);
        for (int i = 0; i <= 16; i++) {
            float x = i < 16 ? x0 + (i + 0.5f) * w : x0 + 16 * w, y = mid - db[Math.min(i, 15)] * k, m = (px + x) / 2;
            curve.cubicTo(m, py, m, y, x, y);
            px = x; py = y;
        }
        fill.set(curve);
        fill.lineTo(px, mid);
        fill.lineTo(x0, mid);
        fill.close();
    }

    private static String number(int d) { return d > 0 ? "+" + d : d < 0 ? "−" + -d : "0"; }

    private void write(Canvas g, String t, float x, float y, float size, boolean strong, int color, Paint.Align a) {
        p.setColor(color);
        p.setTypeface(strong ? bold : plain);
        p.setTextSize(size * s * f);
        p.setTextAlign(a);
        g.drawText(t, x, y, p);
    }
}
