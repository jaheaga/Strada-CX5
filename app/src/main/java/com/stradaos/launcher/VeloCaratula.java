package com.stradaos.launcher;

import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.RoundRectShape;

/** Fork: lo que oscurece la carátula detrás del título y los botones, para que se lean también sobre una carátula blanca (contraste de 4,5 o más). */
final class VeloCaratula {
    private VeloCaratula() { }

    /** radius y title (dónde empieza el título), en píxeles; unit: píxeles por unidad del tablero. */
    static Drawable of(float radius, final float title, final float unit) {
        float[] r = new float[8];
        java.util.Arrays.fill(r, radius);
        ShapeDrawable d = new ShapeDrawable(new RoundRectShape(r, null, null));
        d.getPaint().setDither(true);
        d.setShaderFactory(new ShapeDrawable.ShaderFactory() { @Override public Shader resize(int w, int h) {
            float hh = Math.max(1, h);
            float a = Math.max(0, title - 110 * unit) / hh, b = Math.max(0, title - 7 * unit) / hh, c = (title + 38 * unit) / hh, e = (title + 84 * unit) / hh;
            return new LinearGradient(0, 0, 0, hh, new int[]{0x00000000, 0x33000000, 0xA8000000, 0xCC000000, 0xE6000000, 0xF0000000},
                new float[]{0, Math.min(a, 1), Math.min(b, 1), Math.min(c, 1), Math.min(e, 1), 1}, Shader.TileMode.CLAMP);
        } });
        return d;
    }
}
