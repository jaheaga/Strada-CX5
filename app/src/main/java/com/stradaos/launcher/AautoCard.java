package com.stradaos.launcher;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.widget.FrameLayout;

/** Fork: la tarjeta del tema Aauto, con su borde y su sombra: la usan la barra, la música, la radio y el carro. Parte del tema de vickoc911 (PR #142). */
final class AautoCard {
    private AautoCard() { }

    /** Tarjeta de Aauto: redondeado translúcido con un borde fino y sombra suave como la de Faro (en claro y oscuro). */
    static FrameLayout aautoCard(Main main, float x, float y, float w, float hh) {
        float m = 8; // margen alrededor de la tarjeta: ahí se dibuja la sombra
        FrameLayout outer = new FrameLayout(main);
        outer.setBackground(new AautoCardShadow(Main.LIGHT, m * main.s, main.s));
        main.place(main.board, outer, x - m, y - m, w + 2 * m, hh + 2 * m);
        FrameLayout card = new FrameLayout(main);
        GradientDrawable d = main.round(Aauto.glass(Main.LIGHT), 18);
        d.setStroke(Math.max(1, (int) main.s), Aauto.glassEdge(Main.LIGHT));
        card.setBackground(d);
        main.place(outer, card, m, m, w, hh);
        return card;
    }

    /** Sombra suave de la tarjeta de Aauto: 6 capas redondeadas muy tenues (como la de Faro, en modo claro
     *  y también en oscuro, con negro más presente). */
    private static final class AautoCardShadow extends Drawable {
        private final boolean light;
        private final float m, k;
        private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF b = new android.graphics.RectF();

        AautoCardShadow(boolean light, float marginPx, float scale) {
            this.light = light;
            this.m = marginPx;
            this.k = scale;
        }

        @Override public void draw(android.graphics.Canvas c) {
            android.graphics.Rect bd = getBounds();
            int col = light ? 0xFF1C2230 : 0xFF000000;
            float a0 = light ? 0.018f : 0.03f, da = light ? 0.004f : 0.01f;
            for (int i = 5; i >= 0; i--) {
                float g = (i + 1) * 1.1f * k;
                p.setColor(Aurora.a(col, a0 + (5 - i) * da));
                b.set(bd.left + m - g, bd.top + m - g * 0.5f + 2.5f * k, bd.right - m + g, bd.bottom - m + g + 2.5f * k);
                c.drawRoundRect(b, 18 * k + g, 18 * k + g, p);
            }
        }

        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(android.graphics.ColorFilter cf) { }
        @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
}
