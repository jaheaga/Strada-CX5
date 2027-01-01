package com.stradaos.launcher;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.CornerPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.TouchDelegate;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Fork: la estrella de la tarjeta de la radio (pedido del dueño, 1 ene. 2027): vacía si la emisora no es favorita, llena y dorada si lo
 * es. Un toque la pone y otro la quita. Al quitarla sale «Deshacer» unos segundos, en un sitio que ya estaba libre: nada se mueve.
 */
final class RadioEstrella {
    /** Lado de la zona de toque, en unidades del tablero (76 dp en el carro), y de lo que se ve. */
    static final float ZONE = 95, DISC = 46;
    private static final long UNDO = 6000, AFTER = 1500;

    private final Main m;
    private View star, undo, pill;
    private RadioFavs.Gone gone;   // lo que se puede deshacer; null: nada

    RadioEstrella(Main m) { this.m = m; }

    /** En la esquina de arriba a la derecha de la tarjeta, que mide w de ancho; «Deshacer», a la altura del dial. */
    void build(FrameLayout to, float w, float p) {
        forget();
        star = new View(m);
        star.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { tap(); } });
        m.place(to, star, w - p - DISC, 8, DISC, DISC);
        // el toque vale en toda la esquina, aunque el dibujo sea más pequeño; la perilla rodea solo el dibujo
        to.setTouchDelegate(new TouchDelegate(new Rect((int) ((w - ZONE) * m.s), 0, (int) (w * m.s), (int) (ZONE * m.s)), star));
        FrameLayout u = new FrameLayout(m);
        TextView t = m.tv(I18n.t("Deshacer"), 14, 0xFF14161B, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setBackground(m.round(0xFFFFFFFF, 23));
        t.setPadding((int) (16 * m.s), 0, (int) (16 * m.s), 0);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, (int) (DISC * m.s));
        lp.gravity = Gravity.CENTER;
        u.addView(t, lp);
        u.setContentDescription(I18n.t("Deshacer"));
        u.setVisibility(View.INVISIBLE);
        u.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { back(); } });
        undo = u;
        pill = t;
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-2, (int) (60 * m.s));
        at.gravity = Gravity.TOP | Gravity.RIGHT;
        at.topMargin = (int) (66 * m.s);
        at.rightMargin = (int) (p * m.s);
        to.addView(undo, at);
    }

    void look(boolean kept) {
        star.setBackground(new Star(kept));
        star.setContentDescription(I18n.t(kept ? "Quitar de favoritas" : "Agregar a favoritas"));
    }

    /** Suena otra emisora, u otra cosa (0): lo de antes ya no se puede deshacer. */
    void now(int freq) { if (gone != null && gone.freq != freq) forget(); }

    private void tap() {
        int f = TwRadio.freq();
        now(f);
        if (gone != null) { back(); return; }   // se acaba de quitar: vuelve a su mismo puesto
        if (RadioFavs.has(m, f)) {
            gone = RadioFavs.remove(m, f);
            pill.setVisibility(View.VISIBLE);
            undo.setVisibility(View.VISIBLE);
            m.h.removeCallbacks(late);
            m.h.removeCallbacks(free);
            m.h.postDelayed(late, UNDO);
        } else if (!RadioFavs.add(m, f, TwRadio.name())) m.toast("Ya tienes " + RadioFavs.MAX + " favoritas: quita una primero");
        m.radioCard.aaRadioLook();
    }

    private void back() {
        now(TwRadio.freq());
        if (gone == null) return;
        RadioFavs.putBack(m, gone);
        forget();
        m.radioCard.aaRadioLook();
    }

    private final Runnable late = new Runnable() { public void run() { forget(); } };

    void forget() {
        m.h.removeCallbacks(late);
        gone = null;
        if (undo == null || undo.getVisibility() != View.VISIBLE || pill.getVisibility() != View.VISIBLE) return;
        pill.setVisibility(View.INVISIBLE);
        if (m.perilla != null) m.perilla.gone(undo);
        m.h.postDelayed(free, AFTER);
    }

    /** Su sitio sigue recibiendo el toque un momento más: el que llega tarde no hace nada, en vez de abrir la radio de la unidad. */
    private final Runnable free = new Runnable() { public void run() { if (undo != null) undo.setVisibility(View.INVISIBLE); } };

    /** Sobre un disco oscuro, para que se vea igual con el fondo de cualquier emisora. */
    private static final class Star extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final boolean full;
        Star(boolean full) { this.full = full; }
        @Override public void draw(Canvas c) {
            Rect b = getBounds();
            float d = Math.min(b.width(), b.height()), x = b.exactCenterX(), y = b.exactCenterY() + d * 0.02f, big = d * 0.33f;
            p.setStyle(Paint.Style.FILL);
            p.setPathEffect(null);
            p.setColor(0x99101318);
            c.drawCircle(x, b.exactCenterY(), d / 2f, p);
            path.reset();
            for (int i = 0; i < 10; i++) {
                double a = Math.PI * i / 5 - Math.PI / 2;
                float r = i % 2 == 0 ? big : big * 0.46f, px = x + (float) Math.cos(a) * r, py = y + (float) Math.sin(a) * r;
                if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
            }
            path.close();
            p.setPathEffect(new CornerPathEffect(d * 0.03f));
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(d * 0.05f);
            p.setStyle(full ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
            p.setColor(full ? 0xFFFFC44D : 0xFFFFFFFF);
            c.drawPath(path, p);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
