package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/**
 * Tema «Aauto», de vickoc911 (PR #142 de StradaOS), traído al fork Strada CX-5 sobre la 2.55.1; en oscuro, con los
 * colores neutros del boceto del fork. Gratis para todos (Prem.free, sin código ni donación).
 *
 * Diseño al estilo Android Auto: fondo azul noche con una luz que sube de abajo a la izquierda hasta arriba a la
 * derecha; en el lateral (izquierda por defecto) la barra de apps: la fecha arriba (día en letras y día / mes),
 * Wi-Fi y Bluetooth en una línea, y abajo Ajustes y el cajón de apps; el mapa con su buscador llena el resto; y a
 * la derecha la música que suena con la carátula a todo lo ancho de la tarjeta (la hora encima y los botones del
 * reproductor clásico) y la foto del carro de «Mi vehículo» (como el tema clásico) con el velocímetro digital,
 * analógico o mixto. En el modo claro, acero con tarjetas blancas.
 *
 * Reusa las piezas de Faro (tarjetas, íconos de trazo, línea de tiempo, buscador del mapa): Faro pregunta a
 * {@link Prem#aauto()} para devolver los colores de Aauto.
 */
final class Aauto {
    private Aauto() { }

    static final String ID = "aauto";

    // ── colores (oscuro / claro) ──
    static int base(boolean l) { return l ? 0xFFE7EDF5 : 0xFF0B0F14; }
    /** Relleno de las tarjetas: negro al 35 % sobre el fondo azul en oscuro, blanco en claro. */
    static int glass(boolean l) { return l ? 0xF5FFFFFF : 0xFF171D25; }
    static int glassEdge(boolean l) { return l ? 0xFFCCCCCC : 0x14FFFFFF; }
    static int pill(boolean l) { return l ? 0xF2FFFFFF : 0x66000000; }
    static int pillEdge(boolean l) { return l ? 0xFFE0E0E0 : 0x1AFFFFFF; }
    static int pillIcon(boolean l) { return l ? 0xFF1C1E23 : 0xFFE8ECF1; }
    static int soft(boolean l) { return l ? 0x0F000000 : 0x14FFFFFF; }
    static int tile(boolean l) { return l ? 0xFFFFFFFF : 0xFF1F2731; }
    static int track(boolean l) { return l ? 0xFFD8DBE0 : 0x33FFFFFF; }
    /** Acento: el botón de reproducir y los detalles. */
    static int accent(boolean l) { return l ? 0xFF1A5FD0 : 0xFF8AB4F8; }
    static final int WARM = 0xFFFFF4E0, LAVENDER = 0xFFC9C4FF;
    private static int base0(boolean l) { return l ? 0xFFECEEF1 : 0xFF0B0C0F; }

    // ── fondo ──

    /**
     * Degradado de azul noche: abajo a la izquierda casi negro (navy) subiendo hasta un azul acero arriba a la
     * derecha, con un resplandor suave en la esquina superior derecha. En claro, la versión invertida en blanco.
     * Se pinta una vez a media resolución.
     */

     static void paint(Canvas c, float w, float h, boolean light, int accent) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        p.setShader(new LinearGradient(0, h, w, 0,
            light ? new int[]{0xFFB7C9DE, 0xFFDDE8F3, 0xFFF7FAFD} : new int[]{0xFF0B0F14, 0xFF0B0F14, 0xFF121922},
            new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        float gr = Math.min(w, h) * 0.8f;
        p.setShader(new RadialGradient(w * 0.86f, h * 0.08f, gr,
            new int[]{Aurora.a(light ? 0xFFFFFFFF : 0xFF6C93C4, light ? 0.50f : 0.06f),
                Aurora.a(light ? 0xFFFFFFFF : 0xFF6C93C4, light ? 0.18f : 0.02f), 0},
            new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    }

/*    static void paint(Canvas c, float w, float h, boolean light, int accent) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.DITHER_FLAG);
        boolean tall = h > w * 1.05f;
        int base = base0(light);
        p.setShader(new LinearGradient(0, 0, w, h,
            light ? new int[]{0xFFF4F5F7, 0xFFECEEF1, 0xFFE1E4E8} : new int[]{0xFF121317, 0xFF0B0C0F, 0xFF060709},
            new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        // brillo detrás del velocímetro (arriba a la izquierda; en vertical, a la izquierda del medio)
        float gx = tall ? w * 0.22f : w * 0.155f, gy = tall ? h * 0.56f : h * 0.20f, gr = Math.min(w, h) * (tall ? 0.36f : 0.36f);
        p.setShader(new RadialGradient(gx, gy, gr, new int[]{Aurora.a(light ? 0xFFFFFFFF : LAVENDER, light ? 0.85f : 0.05f),
            Aurora.a(light ? 0xFFFFFFFF : LAVENDER, light ? 0.30f : 0.015f), 0}, new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        // haz diagonal: banda suave perpendicular a la diagonal (0,h)→(w,0)
        float diag = (float) Math.hypot(w, h), nx = h / diag, ny = w / diag;
        float cx = w * 0.56f, cy = h * 0.54f, bw = diag * (light ? 0.24f : 0.20f);
        int core = light ? 0xFFFFFFFF : 0xFFC9D3E6;
        float a = light ? 0.80f : 0.17f;
        p.setShader(new LinearGradient(cx - nx * bw, cy - ny * bw, cx + nx * bw, cy + ny * bw,
            new int[]{0, Aurora.a(core, a * 0.30f), Aurora.a(core, a), Aurora.a(core, a * 0.30f), 0},
            new float[]{0f, 0.28f, 0.5f, 0.72f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        // reflejo de borde nítido, paralelo al haz y un poco más abajo
        float ox = cx + nx * bw * 0.55f, oy = cy + ny * bw * 0.55f, sw = diag * 0.10f;
        float a2 = light ? 0.45f : 0.06f;
        p.setShader(new LinearGradient(ox - nx * sw, oy - ny * sw, ox + nx * sw, oy + ny * sw,
            new int[]{0, Aurora.a(core, a2 * 0.5f), Aurora.a(core, a2), 0, 0},
            new float[]{0f, 0.40f, 0.5f, 0.506f, 1f}, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        // el haz se apaga hacia abajo a la izquierda (encima, el color de la base cada vez más opaco)
        p.setShader(new LinearGradient(0, h, w * 0.5f, h * 0.5f, new int[]{Aurora.a(base, light ? 0.55f : 0.70f), Aurora.a(base, 0)},
            null, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
    } */

    // ── miniatura para la galería ──

    /** Miniatura con la misma distribución que buildAauto en Main: barra lateral a la izquierda, mapa y, a la
     *  derecha, música y la foto del carro. */
    static final class Thumb extends View {
        final boolean portrait, light;
        boolean selected;
        private final float s;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private Bitmap bg;

        Thumb(Context c, float s, boolean portrait, boolean light) {
            super(c);
            this.s = s;
            this.portrait = portrait;
            this.light = light;
        }

        @Override protected void onMeasure(int wSpec, int hSpec) {
            int w = MeasureSpec.getSize(wSpec);
            setMeasuredDimension(w, (int) (w * (portrait ? 1.42f : 0.586f)));
        }

        private void rr(Canvas c, float l, float t, float rt, float b, float rad, int color) {
            p.setStyle(Paint.Style.FILL);
            p.setShader(null);
            p.setColor(color);
            r.set(l, t, rt, b);
            c.drawRoundRect(r, rad, rad, p);
        }

        private void card(Canvas c, float l, float t, float rt, float b, float rad) {
            if (light) rr(c, l, t + rad * 0.12f, rt, b + rad * 0.2f, rad, 0x121C2230);
            rr(c, l, t, rt, b, rad, glass(light));
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, s * 0.6f));
            p.setColor(glassEdge(light));
            r.set(l, t, rt, b);
            c.drawRoundRect(r, rad, rad, p);
        }

        @Override protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            float u = portrait ? w : h, rad = u * 0.06f, crad = u * 0.045f;
            if (bg == null || bg.getWidth() != w || bg.getHeight() != h) {
                try {
                    bg = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                    paint(new Canvas(bg), w, h, light, Main.RED);
                    Aurora.grain(bg, light ? 4 : 6);
                } catch (Throwable e) { bg = null; }
            }
            r.set(0, 0, w, h);
            if (bg != null) {
                p.setStyle(Paint.Style.FILL);
                p.setShader(new android.graphics.BitmapShader(bg, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
                c.drawRoundRect(r, rad, rad, p);
                p.setShader(null);
            } else rr(c, 0, 0, w, h, rad, base(light));
            int text = light ? 0xFF15171B : 0xFFF2F3F5, muted = light ? 0xFF6C717A : 0xFF8C919A;
            float pad = u * 0.035f, gap = u * 0.03f;
            float railW = (w - 2 * pad - gap) * 0.105f, cx0 = pad + railW + gap, cx1 = w - pad;
            if (!portrait) {
                float rcW = (cx1 - cx0 - gap) * (2f / 6f), rcX = cx1 - rcW;
                float carH = (h - 2 * pad - gap) / 4;
                rail(c, pad, pad, pad + railW, h - pad, crad, u);
                map(c, cx0, pad, rcX - gap, h - pad, crad, u);
                media(c, rcX, pad, rcW, h - pad - gap - carH, crad, text, muted);
                car(c, rcX, h - pad - carH, rcW, carH, crad, text, muted);
            } else {
                rail(c, pad, pad, pad + railW, h - pad, crad, u);
                float rowH = h * 0.22f, rowY = h - pad - rowH;
                map(c, cx0, pad, cx1, rowY - gap, crad, u);
                float mw = (cx1 - cx0 - gap) * 0.58f;
                media(c, cx0, rowY, mw, rowH, crad, text, muted);
                car(c, cx0 + mw + gap, rowY, cx1 - cx0 - mw - gap, rowH, crad, text, muted);
            }
            if (selected) {
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(2.5f * s);
                p.setColor(Main.RED);
                r.set(1.25f * s, 1.25f * s, w - 1.25f * s, h - 1.25f * s);
                c.drawRoundRect(r, rad, rad, p);
            }
        }

        /** Barra lateral: la fecha arriba (día en letras y día / mes), Wi-Fi y Bluetooth en una línea, los
         *  botones de apps y, abajo, Ajustes y el cajón de apps. */
        private void rail(Canvas c, float l, float t, float rt, float b, float crad, float u) {
            card(c, l, t, rt, b, crad);
            float cx = (l + rt) / 2, rh = b - t;
            float bw = (rt - l) * 0.52f;
            rr(c, cx - bw / 2, t + rh * 0.05f, cx + bw / 2, t + rh * 0.05f + rh * 0.022f, rh * 0.011f, Aurora.a(pillIcon(light), 0.6f));
            rr(c, cx - bw / 2, t + rh * 0.09f, cx + bw / 2, t + rh * 0.09f + rh * 0.02f, rh * 0.01f, Aurora.a(pillIcon(light), 0.45f));
            p.setStyle(Paint.Style.FILL);
            p.setColor(Aurora.a(pillIcon(light), 0.75f));
            float d = (rt - l) * 0.15f;
            c.drawCircle(cx - d * 1.5f, t + rh * 0.17f, d, p);
            c.drawCircle(cx + d * 1.5f, t + rh * 0.17f, d, p);
            p.setColor(Aurora.a(tile(light), 0.9f));
            float by = t + rh * 0.26f, bh = rh * 0.56f;
            for (int i = 0; i < 5; i++)
                c.drawCircle(cx, by + bh * i / 5f + bh * 0.1f, (rt - l) * 0.2f, p);
            p.setColor(Aurora.a(tile(light), 0.65f));
            c.drawCircle(cx, t + rh * 0.885f, (rt - l) * 0.18f, p);
            c.drawCircle(cx, t + rh * 0.955f, (rt - l) * 0.18f, p);
        }

        private void map(Canvas c, float l, float t, float rt, float b, float crad, float u) {
            float mw = rt - l, mh = b - t;
            card(c, l, t, rt, b, crad);
            c.save();
            c.clipRect(l, t, rt, b);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1.5f, u * 0.01f));
            p.setColor(light ? 0xFFFFFFFF : 0xFF33415C);
            for (int i = 1; i < 7; i++) c.drawLine(l, t + mh * i / 7f, rt, t + mh * i / 7f - mh * 0.12f, p);
            for (int i = 1; i < 7; i++) c.drawLine(l + mw * i / 7f, t, l + mw * i / 7f + mw * 0.05f, b, p);
            c.restore();
            rr(c, l + mw * 0.05f, t + mh * 0.05f, l + mw * 0.4f, t + mh * 0.05f + u * 0.05f, u * 0.014f, tile(light));
            p.setStyle(Paint.Style.FILL);
            p.setColor(accent(light));
            android.graphics.Path a = new android.graphics.Path();
            float ax = l + mw * 0.55f, ay = t + mh * 0.36f, as = u * 0.03f;
            a.moveTo(ax, ay - as); a.lineTo(ax + as * 0.7f, ay + as * 0.7f); a.lineTo(ax, ay + as * 0.35f); a.lineTo(ax - as * 0.7f, ay + as * 0.7f); a.close();
            c.drawPath(a, p);
        }

        /** Tarjeta de música: la carátula a todo lo ancho (al fondo), la hora arriba y, abajo, la canción y los
         *  botones del reproductor clásico (previo / play de acento / siguiente). */
        private void media(Canvas c, float x, float y, float w, float hh, float rad, int text, int muted) {
            card(c, x, y, x + w, y + hh, rad);
            float in = Math.min(w, hh) * 0.045f;
            rr(c, x + in * 0.5f, y + in * 0.5f, x + w - in * 0.5f, y + hh - in * 0.5f, rad * 0.9f, Aurora.a(accent(light), 0.8f));
            p.setStyle(Paint.Style.FILL);
            rr(c, x + w * 0.055f, y + hh * 0.035f, x + w * 0.055f + w * 0.17f, y + hh * 0.035f + in * 0.55f, in * 0.27f, Aurora.a(text, 0.9f));
            rr(c, x + w * 0.055f, y + hh - hh * 0.21f, x + w * 0.72f, y + hh - hh * 0.21f + in * 0.6f, in * 0.3f, Aurora.a(text, 0.9f));
            rr(c, x + w * 0.055f, y + hh - hh * 0.175f, x + w * 0.5f, y + hh - hh * 0.175f + in * 0.45f, in * 0.22f, Aurora.a(muted, 0.7f));
            float cy = y + hh - hh * 0.085f;
            float ps = Math.min(w, hh) * 0.085f, bs = Math.min(w, hh) * 0.065f;
            float cx = x + w / 2f;
            p.setColor(Aurora.a(text, 0.85f));
            c.drawCircle(cx - w * 0.17f, cy, bs / 2f, p);
            c.drawCircle(cx + w * 0.17f, cy, bs / 2f, p);
            p.setColor(accent(light));
            c.drawCircle(cx, cy, ps / 2f, p);
        }

        /** Tarjeta del carro: la foto de «Mi vehículo» a la izquierda y el velocímetro (aro y aguja) a la derecha. */
        private void car(Canvas c, float x, float y, float w, float hh, float rad, int text, int muted) {
            card(c, x, y, x + w, y + hh, rad);
            float in = Math.min(w, hh) * 0.09f;
            float pw = w * 0.40f;
            rr(c, x + in, y + in, x + in + pw, y + hh - in, rad * 0.6f, Aurora.a(text, 0.3f));
            float zw = w - in * 2 - pw;
            float gs = Math.min(zw, hh - 2 * in) * 0.9f;
            float gx = x + in + pw + (zw - gs) / 2f + gs / 2f, gy = y + hh / 2f;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(Math.max(1f, gs * 0.06f));
            p.setColor(Aurora.a(muted, 0.5f));
            android.graphics.RectF ar = new android.graphics.RectF(gx - gs / 2f, gy - gs / 2f, gx + gs / 2f, gy + gs / 2f);   // con RectF: sirve desde Android 4.1
            c.drawArc(ar, 150, 240, false, p);
            p.setColor(accent(light));
            c.drawArc(ar, 150, 150, false, p);
            android.graphics.Path nd = new android.graphics.Path();
            nd.moveTo(gx, gy);
            double a = Math.toRadians(300);
            nd.lineTo(gx + (float) Math.cos(a) * gs * 0.38f, gy + (float) Math.sin(a) * gs * 0.38f);
            c.drawPath(nd, p);
        }
    }
}
