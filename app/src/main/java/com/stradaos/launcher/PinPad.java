package com.stradaos.launcher;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.drawable.StateListDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fork: la ventana para escribir un PIN con teclas grandes, sin el teclado de Android. También se usa con la perilla. */
final class PinPad {
    interface Done {
        /** Al tocar OK, con 4 a 8 números. Devuelve null para cerrar la ventana, o lo que hay que decir para volver a pedirlo. */
        String pin(String pin);
    }

    private final Main m;
    private final StringBuilder typed = new StringBuilder();
    private TextView dots, note;

    private PinPad(Main m) { this.m = m; }

    static void ask(Main m, String title, String note, Done done) {
        float keep = m.s;
        m.s = m.uiScale();
        try { new PinPad(m).show(title, note, done); } finally { m.s = keep; }
    }

    private int px(float v) { return (int) (v * m.s); }

    private void show(String title, String first, final Done done) {
        LinearLayout row = new LinearLayout(m);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(px(26), px(10), px(26), px(6));

        LinearLayout left = new LinearLayout(m);
        left.setOrientation(LinearLayout.VERTICAL);
        left.setPadding(0, 0, px(18), 0);
        TextView t = m.tv(title, 21, Main.TEXT, true);
        t.setSingleLine(false);
        left.addView(t);
        dots = m.tv("", 26, Main.RED, true);
        dots.setPadding(0, px(16), 0, px(12));
        left.addView(dots);
        note = m.tv(first, 14, Main.SOFT, false);
        note.setSingleLine(false);
        note.setLineSpacing(0, 1.15f);
        left.addView(note);
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));

        LinearLayout keys = new LinearLayout(m);
        keys.setOrientation(LinearLayout.VERTICAL);
        final AlertDialog[] d = new AlertDialog[1];
        String[][] rows = {{"1", "2", "3"}, {"4", "5", "6"}, {"7", "8", "9"}, {"OK", "0", "⌫"}};
        for (String[] r : rows) {
            LinearLayout line = new LinearLayout(m);
            for (final String k : r) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(74), px(58));
                lp.setMargins(px(4), px(4), px(4), px(4));
                TextView b = m.tv("", 23, Main.TEXT, true);
                b.setText(k);
                b.setGravity(Gravity.CENTER);
                StateListDrawable bg = new StateListDrawable();
                bg.addState(new int[]{android.R.attr.state_pressed}, m.round(Dlg.pressedOf(Main.BTN), 14));
                bg.addState(new int[0], m.round(Main.BTN, 14));
                b.setBackground(bg);
                if ("⌫".equals(k)) b.setContentDescription(I18n.t("Borrar"));
                b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { key(k, done, d[0]); } });
                line.addView(b, lp);
            }
            keys.addView(line);
        }
        row.addView(keys);
        paint();
        d[0] = PrestadoPuerta.show(new TB(m, Main.dlg()).wide().setView(row).setNegativeButton("Cancelar", (DialogInterface.OnClickListener) null));
    }

    private void key(String k, Done done, AlertDialog d) {
        if ("⌫".equals(k)) { if (typed.length() > 0) typed.setLength(typed.length() - 1); }
        else if (!"OK".equals(k)) { if (typed.length() < Prestado.LONG) typed.append(k); }
        paint();
        if (!"OK".equals(k) || typed.length() < Prestado.SHORT) return;
        String again = done.pin(typed.toString());
        if (again == null) { try { d.dismiss(); } catch (Throwable ignored) { } return; }
        typed.setLength(0);
        note.setText(again);
        note.setTextColor(Main.TEXT);
        paint();
    }

    /** Los puntos no dicen los números: quien va al lado no los lee. */
    private void paint() {
        StringBuilder o = new StringBuilder();
        for (int i = 0; i < Math.max(Prestado.SHORT, typed.length()); i++) o.append(i > 0 ? " " : "").append(i < typed.length() ? "●" : "○");
        dots.setText(o);
    }
}
