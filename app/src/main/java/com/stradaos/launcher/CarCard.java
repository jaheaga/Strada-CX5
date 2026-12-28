package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Fork: la tarjeta del carro del tema Aauto. Arriba, un renglón con el estado del carro y el viaje; abajo, la velocidad y cuatro
 * cuadros con el nombre a la izquierda (en dos líneas si es largo) y el dato a la derecha. Solo dibuja: qué se muestra lo decide Main.
 * El color es únicamente para avisar: ámbar, poner atención; rojo, grave. Lo demás va en los grises del tema.
 */
final class CarCard {
    /** Un dato. level: 0 normal, 1 ámbar, 2 rojo. */
    static final class Item {
        final String key, label, value;
        final int level;
        Item(String key, String label, String value, int level) { this.key = key; this.label = label; this.value = value; this.level = level; }
    }

    static final int TILES = 4;

    private final Context c;
    private final float s, font;
    private final boolean light;
    private final int text, soft;
    final TextView speed;
    private final TextView state, trip;
    private final float tileU;   // ancho de un cuadro, en unidades y en píxeles
    private final int tileW;
    private final LinearLayout[] box = new LinearLayout[TILES];
    private final TextView[] label = new TextView[TILES], value = new TextView[TILES];
    private final String[] shown = new String[TILES];

    /** s: píxeles por unidad del tablero; w y h, en unidades. */
    CarCard(FrameLayout card, float w, float h, float s, float font, boolean light, int text, int soft, String unit) {
        c = card.getContext();
        this.s = s; this.font = font; this.light = light; this.text = text; this.soft = soft;
        float p = 12, gap = 8, headH = 20;
        state = tv(13.5f, text, true, 1);
        trip = tv(13, soft, false, 1);
        trip.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        state.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(state, new LinearLayout.LayoutParams(0, -1, 1f));
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-2, -1);
        tl.leftMargin = px(12);
        head.addView(trip, tl);
        place(card, head, p + 2, p - 4, w - 2 * p - 4, headH);

        float top = p + headH, th = h - top - p, sw = Math.min(118, w * 0.24f);
        LinearLayout sp = new LinearLayout(c);
        sp.setOrientation(LinearLayout.VERTICAL);
        sp.setGravity(Gravity.CENTER);
        sp.setBackground(tile());
        speed = tv(Math.min(42, th * 0.46f), text, true, 1);
        speed.setGravity(Gravity.CENTER);
        speed.setText("0");
        sp.addView(speed, new LinearLayout.LayoutParams(-1, -2));
        TextView u = tv(12.5f, soft, false, 1);
        u.setGravity(Gravity.CENTER);
        u.setText(unit);
        sp.addView(u, new LinearLayout.LayoutParams(-1, -2));
        place(card, sp, p, top, sw, th);

        float x0 = p + sw + gap, tw = (w - p - x0 - gap) / 2, bh = (th - gap) / 2;
        tileU = tw;
        tileW = px(tw);
        for (int i = 0; i < TILES; i++) {
            LinearLayout b = box[i] = new LinearLayout(c);
            b.setGravity(Gravity.CENTER_VERTICAL);
            b.setPadding(px(10), 0, px(10), 0);
            b.setBackground(tile());
            label[i] = tv(12.5f, soft, false, 2);
            b.addView(label[i], new LinearLayout.LayoutParams(0, -2, 1f));
            value[i] = tv(17, text, true, 1);
            value[i].setGravity(Gravity.RIGHT);
            value[i].setMaxWidth(px(tw * 0.62f));   // con letra grande, que al nombre le quede sitio
            LinearLayout.LayoutParams vl = new LinearLayout.LayoutParams(-2, -2);
            vl.leftMargin = px(6);
            b.addView(value[i], vl);
            place(card, b, x0 + (i % 2) * (tw + gap), top + (i / 2) * (bh + gap), tw, bh);
        }
    }

    void head(String st, int level, String tr) {
        set(state, st);
        state.setTextColor(level > 0 ? color(level) : soft);
        set(trip, tr);
    }

    /** Pone un dato en su cuadro; si cambió cuál es, entra suave. null: el cuadro queda vacío. */
    void put(int i, Item it) {
        box[i].setVisibility(it == null ? FrameLayout.INVISIBLE : FrameLayout.VISIBLE);
        String key = it == null ? null : it.key;
        boolean other = shown[i] != null && key != null && !key.equals(shown[i]);
        shown[i] = key;
        if (it == null) return;
        set(label[i], it.label);
        set(value[i], it.value);
        fit(i);
        value[i].setTextColor(it.level > 0 ? color(it.level) : text);
        if (!other) return;
        label[i].setAlpha(0f); label[i].animate().alpha(1f).setDuration(350);
        value[i].setAlpha(0f); value[i].animate().alpha(1f).setDuration(350);
    }

    /** Una palabra que no cabe a lo ancho se partiría por la mitad: antes se achica un poco la letra del nombre. */
    private void fit(int i) {
        TextView l = label[i];
        float full = 12.5f * s * font, room = tileW - px(26) - Math.min(px(tileU * 0.62f), value[i].getPaint().measureText(value[i].getText().toString())) - 2, wide = 0;
        l.setTextSize(TypedValue.COMPLEX_UNIT_PX, full);
        for (String w : l.getText().toString().split(" ")) wide = Math.max(wide, l.getPaint().measureText(w));
        if (wide > room && room > 0) l.setTextSize(TypedValue.COMPLEX_UNIT_PX, full * Math.max(0.8f, room / wide));
    }

    /**
     * Qué va en cada cuadro: primero lo que está mal (rojo y luego ámbar), después lo fijo, y el último cuadro rota entre lo que
     * no cupo: el que sigue de «last», el que estaba; con turn en false se queda ese mientras siga en la lista.
     */
    static Item[] choose(List<Item> all, String last, boolean turn) {
        List<Item> l = new ArrayList<Item>();
        for (int k = 2; k >= 0; k--) for (Item i : all) if (i.level == k) l.add(i);
        Item[] r = new Item[TILES];
        for (int i = 0; i < TILES - 1 && i < l.size(); i++) r[i] = l.get(i);
        int first = TILES - 1, rest = l.size() - first, at = -1;
        for (int i = first; i < l.size(); i++) if (l.get(i).key.equals(last)) at = i - first;
        if (rest > 0) r[first] = l.get(first + (at < 0 ? 0 : turn ? (at + 1) % rest : at));
        return r;
    }

    private int color(int level) { return level > 1 ? (light ? 0xFFC62828 : 0xFFFF8A80) : light ? 0xFF9A4508 : 0xFFFFB74D; }

    private static void set(TextView t, String v) { if (!v.contentEquals(t.getText())) t.setText(v); }

    private int px(float u) { return (int) (u * s); }

    private GradientDrawable tile() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Aauto.soft(light));
        d.setCornerRadius(12 * s);
        return d;
    }

    private TextView tv(float size, int color, boolean medium, int lines) {
        TextView v = new TextView(c);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * s * font);
        v.setIncludeFontPadding(false);
        if (lines == 1) v.setSingleLine(true); else v.setMaxLines(lines);
        v.setEllipsize(TextUtils.TruncateAt.END);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return v;
    }

    private void place(FrameLayout in, android.view.View v, float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(w), px(h));
        lp.leftMargin = px(x);
        lp.topMargin = px(y);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        in.addView(v, lp);
    }
}
