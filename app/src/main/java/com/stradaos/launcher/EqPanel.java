package com.stradaos.launcher;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Fork: el ecualizador en la página «Sonido»: perfiles de fábrica, la curva que informa la unidad y el balance. Se marca lo que ella
 * contesta, no lo que se tocó. Se pinta sobre lo mismo, sin rearmar la página: nada se mueve bajo el dedo. Lo que se puede mandar lo
 * decide EqLink.
 */
final class EqPanel {
    private static final int GAP = 8;
    private static final int[] AXIS = {EqLink.LEFT_RIGHT, EqLink.FRONT_REAR};
    private static final String[] TITLE = {"Izquierda y derecha", "Delante y detrás"};
    private static final String[][] SIDE = {{"Izquierda", "Derecha"}, {"Delante", "Detrás"}};

    private final Main m;
    private final float s;
    private final TextView[] profile = new TextView[EqState.NAMES.length], place = new TextView[2];
    private final TextView now, note;
    private final EqGraph graph;
    private String told = "";
    final LinearLayout view;

    /** Avisa cuando la página se ve y cuando deja de verse: al salir de Ajustes o al abrir otra app. */
    private static final class Box extends LinearLayout {
        Runnable shown, hidden;
        Box(Context c) { super(c); setOrientation(VERTICAL); }
        @Override protected void onWindowVisibilityChanged(int v) {
            super.onWindowVisibilityChanged(v);
            (v == VISIBLE ? shown : hidden).run();
        }
    }

    private final Runnable paint = new Runnable() { public void run() { paint(); } };

    EqPanel(Main main) {
        m = main;
        s = m.s;   // mientras se arma la página «s» es el de los Ajustes; después cambia
        Box box = new Box(m);
        view = box;
        profiles();

        LinearLayout card = new LinearLayout(m);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(m.round(Main.CARD, 18));
        card.setPadding(px(18), px(14), px(18), px(10));
        LinearLayout head = new LinearLayout(m);
        now = m.tv("", 16, Main.TEXT, true);
        head.addView(now, new LinearLayout.LayoutParams(-2, -2));
        note = m.tv("", 14, Main.SOFT, false);
        note.setGravity(Gravity.RIGHT);
        note.setPadding(px(12), 0, 0, 0);
        head.addView(note, new LinearLayout.LayoutParams(0, -2, 1f));
        card.addView(head);
        graph = new EqGraph(m, s, Main.FONT, Main.TEXT, Main.MUTED, Main.BTN, Contrast.accentText());
        card.addView(graph, new LinearLayout.LayoutParams(-1, px(240)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = lp.bottomMargin = px(GAP);
        view.addView(card, lp);

        LinearLayout b = m.section(view, "Balance");
        for (int i = 0; i < 2; i++) axis(b, i);
        TextView all = m.tv("Los cambios valen para toda la pantalla, no solo para StradaAuto. Sin comprobar todavía en el carro.", 13, Main.MUTED, false);
        all.setSingleLine(false);
        all.setPadding(px(6), 0, 0, px(12));
        view.addView(all);

        box.shown = new Runnable() { public void run() { EqLink.open(m, paint); paint(); } };
        box.hidden = new Runnable() { public void run() { EqLink.close(paint); } };
        paint();
    }

    /** Llegó la versión de la unidad: ya se sabe si el chip es ROHM. */
    void versionHeard() { EqLink.ask(m); paint(); }

    /** Los ocho en una fila; si con la letra o el idioma no cabe un nombre entero, en dos. */
    private void profiles() {
        float w = ((m.vertical ? 672 : 720) - 7 * GAP) / 8f * s;
        int per = 8;
        for (int i = 0; i < profile.length; i++) {
            profile[i] = button(EqState.NAMES[i], new View.OnClickListener() { public void onClick(View v) { pick((Integer) v.getTag()); } });
            profile[i].setTag(EqState.FIRST + i);
            if (profile[i].getPaint().measureText(profile[i].getText().toString()) > w - 12 * s) per = 4;
        }
        LinearLayout row = null;
        for (int i = 0; i < profile.length; i++) {
            if (i % per == 0) {
                row = new LinearLayout(m);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
                if (i > 0) rp.topMargin = px(GAP);
                view.addView(row, rp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, px(60), 1f);
            if (i % per > 0) lp.leftMargin = px(GAP);
            row.addView(profile[i], lp);
        }
    }

    private void axis(LinearLayout card, final int i) {
        LinearLayout r = new LinearLayout(m);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(0, px(8), 0, px(8));
        LinearLayout col = new LinearLayout(m);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t = m.tv(TITLE[i], 15, Main.TEXT, true);
        t.setSingleLine(false);
        col.addView(t);
        place[i] = m.tv("—", 14, Main.SOFT, false);
        place[i].setPadding(0, px(3), 0, 0);
        col.addView(place[i]);
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        String[] name = {SIDE[i][0], "Centrar", SIDE[i][1]};
        for (int k = 0; k < 3; k++) {
            final int step = k - 1;
            TextView b = button(name[k], new View.OnClickListener() { public void onClick(View v) { move(AXIS[i], step); } });
            b.setBackground(m.round(Main.BTN, 16));
            b.setContentDescription(I18n.t(TITLE[i]) + ": " + I18n.t(name[k]));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(118), px(60));
            lp.leftMargin = px(GAP);
            r.addView(b, lp);
        }
        card.addView(r);
    }

    private TextView button(String name, View.OnClickListener l) {
        TextView b = m.tv(name, 15, Main.TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(px(4), 0, px(4), 0);
        b.setOnClickListener(l);
        return b;
    }

    private void pick(final int id) {
        EqState st = EqLink.state;
        if (st == null || !st.custom()) { send(EqLink.PROFILE, id); return; }
        if (!m.carSettings.stopped()) return;
        new TB(m, Main.dlg()).setTitle("¿Salir de «Personalizado»?").setMessage("Ese sonido se hizo en la app de fábrica y StradaAuto no puede volver a ponerlo.")
            .setPositiveButton("Cambiar", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) { send(EqLink.PROFILE, id); } })
            .setNegativeButton("Cancelar", null).show();
    }

    /** step: -1 y 1, un paso hacia cada lado; 0, al centro. */
    private void move(int what, int step) {
        EqState st = EqLink.state;
        int to = st == null || step == 0 ? EqState.CENTER : st.value(what) + step;
        if (to >= 0 && to <= EqState.EDGE) send(what, to);   // en el borde no hay más
    }

    private void send(int what, int value) {
        EqState st = EqLink.state;
        if (st != null && st.value(what) == value || !m.carSettings.stopped()) return;
        if (!EqLink.set(m, m.cx5Stopped(), what, value)) m.toast(EqLink.note().length() > 0 ? EqLink.note() : "Esperando a la pantalla…");
    }

    private void paint() {
        EqState st = EqLink.state;
        String say = EqLink.note();
        if (say.length() == 0 && st != null && st.custom()) say = "Curva aproximada";
        for (int i = 0; i < profile.length; i++) {
            boolean on = st != null && st.profile == EqState.FIRST + i;
            profile[i].setBackground(m.round(on ? Contrast.accentFill() : Main.CARD, 16 * s / m.s));
            profile[i].setTextColor(on ? Color.WHITE : Main.TEXT);
            profile[i].setContentDescription(I18n.t(EqState.NAMES[i]) + (on ? ": " + I18n.t("encendido") : ""));
        }
        now.setText(I18n.t(st == null ? "—" : "Suena: " + st.name()));
        note.setText(I18n.t(say));
        graph.set(st == null ? null : st.db);
        for (int i = 0; i < 2; i++) place[i].setText(where(st, i));
        String t = (st == null ? "—" : st.name()) + "|" + where(st, 0) + "|" + where(st, 1) + "|" + say;
        if (!t.equals(told)) Log.i("TwEq", "en pantalla: " + (told = t));
    }

    /** «Centrado», «Delante 1»… o «—». */
    private static String where(EqState st, int i) {
        if (st == null) return "—";
        int d = st.value(AXIS[i]) - EqState.CENTER;
        return d == 0 ? I18n.t("Centrado") : I18n.t(SIDE[i][d < 0 ? 0 : 1]) + " " + Math.abs(d);
    }

    private int px(float v) { return Math.round(v * s); }
}
