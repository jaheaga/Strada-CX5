package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Fork: la tarjeta del carro del tema Aauto, lisa y sin cuadritos adentro (pedido del dueño, 1 ene. 2027). A la izquierda, la
 * velocidad; a la derecha, un renglón con el estado del carro y el viaje, y cuatro datos con el nombre encima. Solo dibuja: qué se muestra lo decide CarCardData.
 * El color es únicamente para avisar: ámbar, poner atención; rojo, grave. Lo demás va en los grises del tema.
 */
final class CarCard {
    /** Un dato. level: 0 normal, 1 ámbar, 2 rojo. */
    static final class Item {
        final String key, label, value;
        final int level;
        String head;   // lo mismo dicho en una frase, para el renglón de arriba; null: «nombre: dato»
        Item(String key, String label, String value, int level) { this.key = key; this.label = label; this.value = value; this.level = level; }
    }

    static final int TILES = 4;

    private final Context c;
    private final FrameLayout card;
    private final float s, font;
    private final boolean light;
    private final int text, soft;
    final TextView speed;
    private final TextView state, trip, unit;
    private final View line, sign;
    private final int headW, colW;   // ancho del renglón de arriba y de cada columna, en píxeles
    private final float row;         // alto de cada fila de datos, en unidades
    private final float k;           // lo que se achica la letra de los datos en una tarjeta baja
    private final LinearLayout[] box = new LinearLayout[TILES];
    private final TextView[] label = new TextView[TILES], value = new TextView[TILES];
    private final String[] shown = new String[TILES];
    private int alarm = -1;
    private boolean two;   // el aviso ocupa varios renglones: abajo queda sitio para dos datos y los cuatro se turnan, de a dos
    private int pair;      // cuáles se ven entonces: 0, los dos primeros; 1, los otros
    private boolean fresh; // recién entró el aviso: se empieza por los dos primeros

    /** s: píxeles por unidad del tablero; w y h, en unidades. */
    CarCard(FrameLayout card, float w, float h, float s, float font, boolean light, int text, int soft, String unitName) {
        c = card.getContext();
        this.card = card; this.s = s; this.font = font; this.light = light; this.text = text; this.soft = soft;
        float sw = Math.min(118, w * 0.24f), x0 = sw + 32, in = w - x0 - 14;
        row = (h - TOP - 4) / 2;
        k = Math.min(1, row / (28.7f * font * 1.2f + 1));
        headW = px(in);
        colW = px(in / 2 - 6);

        LinearLayout sp = new LinearLayout(c);
        sp.setOrientation(LinearLayout.VERTICAL);
        sp.setGravity(Gravity.CENTER);
        speed = tv(Math.min(Math.min(48, h * 0.36f), sw / (1.8f * font)), text, true);   // que quepan tres cifras
        speed.setGravity(Gravity.CENTER);
        speed.setText("0");
        sp.addView(speed, new LinearLayout.LayoutParams(-1, -2));
        unit = tv(12.7f, soft, false);
        unit.setGravity(Gravity.CENTER);
        unit.setText(unitName);
        sp.addView(unit, new LinearLayout.LayoutParams(-1, -2));
        place(sp, 7, 0, sw, h);
        line = new View(c);
        place(line, sw + 12, 20, 1.7f, h - 40);

        sign = new Aviso(c);
        state = tv(HEAD, soft, true);
        trip = tv(13, soft, false);
        LinearLayout head = new LinearLayout(c);
        head.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(px(SIGN), px(SIGN));
        gl.rightMargin = px(7);
        head.addView(sign, gl);
        head.addView(state, new LinearLayout.LayoutParams(0, -2, 1f));
        head.addView(trip, new LinearLayout.LayoutParams(-2, -2));
        place(head, x0, 8, in, 30);

        for (int i = 0; i < TILES; i++) {
            LinearLayout b = box[i] = new LinearLayout(c);
            b.setOrientation(LinearLayout.VERTICAL);
            label[i] = tv(12, soft, false);
            b.addView(label[i], new LinearLayout.LayoutParams(-1, -2));
            value[i] = tv(16.7f, text, true);
            b.addView(value[i], new LinearLayout.LayoutParams(-1, -2));
            place(b, x0 + (i % 2) * (in / 2), TOP + (i / 2) * row, in / 2 - 6, row);
        }
        alarm(0);
    }

    private static final float HEAD = 14.7f, SIGN = 22, TOP = 41;

    /** bad: algo está mal y se queda fijo hasta que se resuelva; entonces toda la tarjeta toma el color del aviso. */
    void head(String st, int level, boolean bad, String tr) {
        alarm(bad ? level : 0);
        set(state, st);
        state.setTextColor(level > 0 ? color(level) : soft);
        float room = headW - (bad ? px(SIGN + 7) : 0), z = HEAD * s * font;
        TextPaint p = new TextPaint(state.getPaint());
        p.setTextSize(z);
        float wide = p.measureText(st) + 2;
        boolean fits = tr.length() > 0 && wide + px(12) + trip.getPaint().measureText(tr) < room;
        set(trip, fits ? tr : "");   // lo importante es lo primero; el viaje, si cabe
        // un aviso largo se lee entero, en dos o tres renglones, y no recortado
        boolean big = bad && wide * 0.85f > room * 0.96f;
        float lines = big ? room * 2.5f : room * 0.96f;   // hasta tres renglones; algo se pierde al partir por palabras
        size(state, big ? z * Math.max(0.75f, Math.min(0.92f, lines / wide)) : wide > lines ? z * Math.max(0.85f, lines / wide) : z);
        if (big == two) return;
        two = big;
        pair = 0;
        fresh = true;
        state.setSingleLine(!big);
        state.setMaxLines(big ? 3 : 1);
        state.setEllipsize(TextUtils.TruncateAt.END);
        View h = (View) state.getParent();
        h.getLayoutParams().height = px(big ? 68 : 30);
        h.requestLayout();
        for (int i = 0; i < TILES; i++) {
            ((FrameLayout.LayoutParams) box[i].getLayoutParams()).topMargin = px(TOP + (big ? 1 : i / 2) * row);
            see(i);
        }
    }

    private void see(int i) { box[i].setVisibility(shown[i] == null || two && i / 2 != pair ? View.INVISIBLE : View.VISIBLE); }

    /** El fondo de la tarjeta: el del tema o, con algo mal, ámbar o rojo apagado. */
    private void alarm(int level) {
        if (level == alarm) return;
        alarm = level;
        boolean on = level > 0;
        card.setBackground(shape(on ? level > 1 ? light ? 0xFFFFDAD6 : 0xFF3F1512 : light ? 0xFFFFE9BF : 0xFF3A2C0E : Aauto.glass(light), Aauto.R));
        line.setBackgroundColor(on ? Aurora.a(color(level), 0.35f) : light ? 0xFFD5DAE0 : 0xFF3A3E44);
        sign.setVisibility(on ? View.VISIBLE : View.GONE);
        sign.invalidate();   // de ámbar a rojo ya estaba a la vista
        for (TextView t : label) t.setTextColor(on ? text : soft);
        unit.setTextColor(on ? text : soft);
    }

    /** Pone un dato en su sitio; si cambió cuál es, entra suave. null: queda vacío. */
    private void put(int i, Item it) {
        String key = it == null ? null : it.key;
        boolean other = shown[i] != null && key != null && !key.equals(shown[i]);
        shown[i] = key;
        see(i);
        if (it == null) return;
        set(label[i], it.label);
        set(value[i], it.value);
        fit(label[i], 12);
        fit(value[i], 16.7f);
        value[i].setTextColor(it.level > 0 ? color(it.level) : text);
        if (!other) return;
        label[i].setAlpha(0f); label[i].animate().alpha(1f).setDuration(350);
        value[i].setAlpha(0f); value[i].animate().alpha(1f).setDuration(350);
    }

    /** Con la letra grande de Ajustes, lo que no cabe a lo ancho se achica lo justo antes de recortarse. */
    private void fit(TextView t, float u) {
        float z = u * s * font * k;
        TextPaint p = new TextPaint(t.getPaint());
        p.setTextSize(z);
        float wide = p.measureText(t.getText().toString()) + 2;
        size(t, wide > colW ? z * Math.max(0.7f, colW / wide) : z);
    }

    private static void size(TextView t, float z) { if (Math.abs(z - t.getTextSize()) > 0.1f) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, z); }

    /** Un vencimiento, vaya cerca o no: se turna con lo demás, nunca se queda fijo. */
    static boolean due(Item i) { return i.key.startsWith("maint"); }

    private static boolean fixed(Item i) {
        return i.level > 0 && !due(i) || "motor".equals(i.key) || "consumo".equals(i.key) || "viaje".equals(i.key) || "auto".equals(i.key);
    }

    private int next = TILES;   // a qué sitio le toca cambiar

    /**
     * Reparte los datos: fijos, primero lo que está mal (rojo y luego ámbar) y después motor, consumo y autonomía, hasta tres;
     * los sitios que queden se turnan los demás, de a uno. turn: toca cambiar. Sin repetir ninguno.
     */
    void show(List<Item> all, boolean turn) {
        if (two && turn && !fresh) { pair ^= 1; turn = pair == 0; }   // los últimos cambian mientras no se ven: así pasan todos
        fresh = false;
        List<Item> fix = new ArrayList<Item>(), rest = new ArrayList<Item>();
        for (int k = 2; k >= 0; k--) for (Item i : all) if (i.level == k && fixed(i)) fix.add(i);
        for (Item i : all) if (!fixed(i)) rest.add(i);
        int n = Math.min(rest.isEmpty() ? TILES : TILES - 1, fix.size());
        rest.addAll(0, fix.subList(n, fix.size()));
        Item[] r = new Item[TILES];
        for (int i = 0; i < n; i++) r[i] = fix.get(i);
        for (int i = n; i < TILES; i++) r[i] = find(rest, shown[i], r);
        int free = TILES - n;
        if (turn && rest.size() > free && free > 0) {
            next = next + 1 >= TILES || next + 1 < n ? n : next + 1;
            r[next] = after(rest, shown[next], r);
        }
        for (int i = n; i < TILES; i++) if (r[i] == null) r[i] = after(rest, shown[i], r);
        for (int i = 0; i < TILES; i++) put(i, r[i]);
    }

    /** Lo que se lee en los cuatro datos, para la prueba; «—vacío—» = quedó un hueco. */
    String text() {
        StringBuilder o = new StringBuilder();
        for (int i = 0; i < TILES; i++) o.append(i > 0 ? "|" : "").append(shown[i] == null ? "—vacío—" : label[i].getText() + ": " + value[i].getText());
        return o.toString();
    }

    private static boolean has(Item[] r, Item x) { for (Item i : r) if (i == x) return true; return false; }

    private static Item find(List<Item> l, String key, Item[] r) {
        for (Item i : l) if (i.key.equals(key) && !has(r, i)) return i;
        return null;
    }

    /** El que sigue de «key» y no está en otro sitio; null si ya están todos. */
    private static Item after(List<Item> l, String key, Item[] r) {
        int at = -1;
        for (int i = 0; i < l.size(); i++) if (l.get(i).key.equals(key)) at = i;
        for (int k = 1; k <= l.size(); k++) {
            Item i = l.get((at + k) % l.size());
            if (!has(r, i)) return i;
        }
        return null;
    }

    private int color(int level) { return level > 1 ? (light ? 0xFFB71C1C : 0xFFFF8A80) : light ? 0xFF8A5200 : 0xFFFFC14D; }

    private static void set(TextView t, String v) { if (!v.contentEquals(t.getText())) t.setText(v); }

    private int px(float u) { return (int) (u * s); }

    private GradientDrawable shape(int color, float r) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(r * s);
        return d;
    }

    private TextView tv(float size, int color, boolean medium) {
        TextView v = new TextView(c);
        v.setTextColor(color);
        v.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * s * font);
        v.setIncludeFontPadding(false);
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.END);
        v.setTypeface(Typeface.create(medium ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        return v;
    }

    private void place(View v, float x, float y, float w, float h) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(w), px(h));
        lp.leftMargin = px(x);
        lp.topMargin = px(y);
        lp.gravity = Gravity.TOP | Gravity.LEFT;
        card.addView(v, lp);
    }

    /** El triángulo de aviso, del color de la falla. */
    private final class Aviso extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        Aviso(Context c) { super(c); }
        @Override protected void onDraw(Canvas cv) {
            float w = getWidth(), h = getHeight(), r = w * 0.1f;
            path.reset();
            path.moveTo(w / 2, r * 1.2f); path.lineTo(w - r, h - r * 1.4f); path.lineTo(r, h - r * 1.4f); path.close();
            p.setColor(color(alarm));
            p.setStyle(Paint.Style.FILL_AND_STROKE);
            p.setStrokeWidth(r * 1.2f);
            p.setStrokeJoin(Paint.Join.ROUND);
            cv.drawPath(path, p);
            p.setColor(light ? 0xFFFFFFFF : 0xFF2A2008);
            p.setStrokeWidth(w * 0.1f);
            p.setStrokeCap(Paint.Cap.ROUND);
            cv.drawLine(w / 2, h * 0.38f, w / 2, h * 0.58f, p);
            cv.drawCircle(w / 2, h * 0.74f, w * 0.03f, p);
        }
    }
}
