package com.stradaos.launcher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** Fork: los botones de la barra de Aauto son discos de color, cada función con el suyo, para reconocerlos sin leer (pedido del dueño, 1 ene. 2027). */
final class BarraColor {
    private BarraColor() { }

    /** Lo que ocupa el dibujo dentro del disco. */
    static final float GLYPH = 0.68f;

    // el dibujo blanco se lee sobre todos (4 o más), y todos se ven sobre la barra oscura y la clara (3 o más). Sin ámbar: ese es para avisar
    private static final Object[][] COLORS = {
        {"celular", 0xFF1E8E4E}, {"aa", 0xFF1E8E4E}, {"phone", 0xFF1E8E4E}, {"carplay", 0xFF0B7F8C}, {"bt", 0xFF1F6FEB}, {"mapa", 0xFF7C4DFF}, {"nav", 0xFF7C4DFF},
        {"strada", 0xFFE5391F}, {"settings", 0xFF5F6C7C}, {"radio", 0xFFA9501B}, {"music", 0xFFC2336B}, {"cam", 0xFF3E7D74}, {"web", 0xFF2C7DA8},
        {"files", 0xFF80682A}, {"nav_home", 0xFF2F7F86}, {"nav_work", 0xFF4F6BB8}, {"obd", 0xFF4A7D5B},
    };

    static int of(String id) {
        for (Object[] c : COLORS) if (c[0].equals(id)) return (Integer) c[1];
        return 0xFF5F6C7C;
    }

    static Drawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    /** El botón de una función: su disco y su dibujo en blanco. */
    static View disc(Main m, String id, float size) {
        if ("apps".equals(id)) { View v = new View(m); v.setBackground(new Apps()); return v; }
        FrameLayout tile = new FrameLayout(m);
        tile.setBackground(circle(of(id)));
        ImageView iv = new ImageView(m);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setImageBitmap(m.asset("ic/" + ("strada".equals(id) ? "strada" : m.dockFn(id)[2]) + ".png"));
        iv.setColorFilter(0xFFFFFFFF);
        tile.addView(iv, center((int) (size * GLYPH * m.s)));
        return tile;
    }

    static FrameLayout.LayoutParams center(int px) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px, px);
        lp.gravity = Gravity.CENTER;
        return lp;
    }

    /** «Apps»: nueve puntos de colores, sobre claro en el tema oscuro y sobre oscuro en el claro. */
    private static final class Apps extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float d = Math.min(b.width(), b.height()), step = d * 0.2f, half = d * 0.065f;
            p.setColor(Main.LIGHT ? 0xFF1F2731 : 0xFFE8ECF1);
            c.drawCircle(b.exactCenterX(), b.exactCenterY(), d / 2f, p);
            int[] k = Main.LIGHT ? new int[]{0xFF4CC47F, 0xFF6FA3FF, 0xFFA98BFF} : new int[]{0xFF1E8E4E, 0xFF1F6FEB, 0xFF7C4DFF};
            for (int i = 0; i < 9; i++) {
                float x = b.exactCenterX() + (i % 3 - 1) * step, y = b.exactCenterY() + (i / 3 - 1) * step;
                r.set(x - half, y - half, x + half, y + half);
                p.setColor(k[i % 3]);
                c.drawRoundRect(r, half * 0.6f, half * 0.6f, p);
            }
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
