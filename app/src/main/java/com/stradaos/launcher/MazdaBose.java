package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Fork: el Bose del CX-5, dos botones grandes. Muestran lo que contesta el carro, no lo que se pidió: la app de fábrica lee esos dos
 * datos corridos un lugar y enseña uno por otro (medido el 22 dic. 2026). Mientras el carro no confirme, lo dicen.
 */
final class MazdaBose {
    private static final int[] ITEM = {MazdaCar.CENTERPOINT, MazdaCar.AUDIOPILOT};
    private static final String[] NAME = {"CenterPoint", "AudioPilot"}, WHAT = {"Sonido envolvente", "Compensa el ruido de la vía"};
    private static final long WAIT = 3000;

    private final Context c;
    private final float s, font;
    private final int text, soft, accent, off;
    private final LinearLayout[] box = new LinearLayout[2];
    private final TextView[] state = new TextView[2];
    private final Glyph[] glyph = new Glyph[2];
    private final Handler h = new Handler(Looper.getMainLooper());
    /** Lo pedido (1 encender, 0 apagar, -1 nada) y desde cuándo; noAnswer: se pidió y el carro no lo confirmó. */
    private final int[] want = {-1, -1};
    private final long[] since = new long[2];
    private final boolean[] noAnswer = new boolean[2];
    private final int[] asked = {-1, -1};
    private boolean attached;
    private final String[] told = new String[2];
    final LinearLayout view;

    MazdaBose(Context c, float s, float font, int card, int text, int soft, int accent) {
        this.c = c; this.s = s; this.font = font; this.text = text; this.soft = soft; this.accent = accent; off = card;
        view = new LinearLayout(c);
        for (int i = 0; i < 2; i++) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, px(168), 1f);
            if (i > 0) lp.leftMargin = px(10);
            view.addView(tile(i), lp);
        }
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { attached = true; MazdaCar.onBose = heard; MazdaCar.ask(); h.postDelayed(paint, WAIT); }
            @Override public void onViewDetachedFromWindow(View v) { attached = false; if (MazdaCar.onBose == heard) MazdaCar.onBose = null; h.removeCallbacksAndMessages(null); }
        });
        paint();
    }

    private final Runnable paint = new Runnable() { public void run() { paint(); } };
    /** Contestó: MazdaCar avisa una sola vez, así que se vuelve a pedir. */
    private final Runnable heard = new Runnable() { public void run() { if (!attached) return; MazdaCar.onBose = heard; paint(); } };

    private LinearLayout tile(final int i) {
        LinearLayout b = new LinearLayout(c);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(px(20), px(12), px(16), px(12));
        glyph[i] = new Glyph(c, i == 0);
        b.addView(glyph[i], new LinearLayout.LayoutParams(px(46), px(40)));
        TextView n = tv(NAME[i], 20, true);
        n.setPadding(0, px(8), 0, 0);
        b.addView(n);
        b.addView(tv(I18n.t(WHAT[i]), 13, false));
        state[i] = tv("", 14, true);
        state[i].setPadding(0, px(8), 0, 0);
        b.addView(state[i]);
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { press(i); } });
        return box[i] = b;
    }

    private void press(int i) {
        if (want[i] >= 0) return;   // ya va una orden en camino
        int now = MazdaCar.boseState(ITEM[i]);
        asked[i] = want[i] = now == 1 ? 0 : 1;   // sin saber cómo está, se enciende: así venía de fábrica
        since[i] = SystemClock.elapsedRealtime();
        noAnswer[i] = false;
        if (!MazdaCar.bose(ITEM[i], want[i] == 1)) { want[i] = -1; noAnswer[i] = true; paint(); return; }
        MazdaCar.onBose = heard;
        MazdaCar.askLater();
        paint();
        h.postDelayed(paint, WAIT);
    }

    private void paint() {
        for (int i = 0; i < 2; i++) {
            int now = MazdaCar.boseState(ITEM[i]);
            if (want[i] >= 0) {
                boolean fresh = MazdaCar.boseAt() >= since[i];
                if (fresh && now == want[i]) want[i] = -1;
                else if (SystemClock.elapsedRealtime() - since[i] >= WAIT - 50) { want[i] = -1; noAnswer[i] = true; }
            }
            if (noAnswer[i] && now == asked[i] && MazdaCar.boseAt() >= since[i]) noAnswer[i] = false;   // contestó tarde
            boolean on = now == 1;
            String t = want[i] >= 0 ? "Esperando al carro…" : noAnswer[i] ? "El carro no lo confirmó" : now < 0 ? "Sin confirmar" : on ? "Encendido" : "Apagado";
            int bg = on ? accent : off, ink = on ? Color.WHITE : text;
            box[i].setBackground(round(bg));
            for (int k = 1; k < box[i].getChildCount(); k++) ((TextView) box[i].getChildAt(k)).setTextColor(k == 2 && !on ? soft : ink);
            glyph[i].set(ink, on);
            if (!t.equals(told[i])) android.util.Log.i("Cx5Car", "Bose en pantalla, " + NAME[i] + ": " + (told[i] = t));
            state[i].setText(I18n.t(t));
            box[i].setContentDescription(NAME[i] + ": " + I18n.t(t));
        }
    }

    private GradientDrawable round(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(18 * s);
        return g;
    }

    private TextView tv(String t, float size, boolean bold) {
        TextView v = new TextView(c);
        v.setText(t);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * s * font);
        v.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        v.setIncludeFontPadding(false);
        v.setMaxLines(2);
        return v;
    }

    private int px(float v) { return Math.round(v * s); }

    /** CenterPoint: ondas a los dos lados de quien oye. AudioPilot: el ruido, y la música que se levanta por encima. */
    private static final class Glyph extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final boolean waves;
        private boolean on;

        Glyph(Context c, boolean waves) { super(c); this.waves = waves; p.setStrokeCap(Paint.Cap.ROUND); }

        void set(int color, boolean on) { p.setColor(color); this.on = on; invalidate(); }

        @Override protected void onDraw(Canvas g) {
            float w = getWidth(), hh = getHeight(), u = hh / 40f, cx = w / 2, cy = hh / 2;
            int a = p.getAlpha();
            p.setStrokeWidth(3.2f * u);
            if (waves) {
                p.setStyle(Paint.Style.FILL);
                g.drawCircle(cx, cy, 4.5f * u, p);
                p.setStyle(Paint.Style.STROKE);
                for (int k = 1; k <= 2; k++) {
                    float q = (4 + 7 * k) * u;
                    p.setAlpha(on || k == 1 ? a : a / 3);
                    r.set(cx - q, cy - q, cx + q, cy + q);
                    g.drawArc(r, -45, 90, false, p);
                    g.drawArc(r, 135, 90, false, p);
                }
            } else {
                float[] bar = {10, 20, 32, 24, 14};
                for (int k = 0; k < 5; k++) {
                    float x = cx + (k - 2) * 8.5f * u, l = (on ? bar[k] : 8) * u;
                    g.drawLine(x, cy - l / 2, x, cy + l / 2, p);
                }
            }
            p.setAlpha(a);
        }
    }
}
