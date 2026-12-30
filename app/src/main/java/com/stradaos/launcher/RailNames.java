package com.stradaos.launcher;

import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fork: el nombre debajo de cada botón de la barra lateral de Aauto. La barra es angosta: los largos van con su forma corta. */
final class RailNames {
    private RailNames() { }

    /** El tamaño de la letra, en unidades del tablero. */
    static final float SIZE = 11.5f;

    /** Lo que ocupa el renglón del nombre, según el tamaño de letra escogido. */
    static float cap(float font) { return Math.max(15, SIZE * font * 1.2f + 0.5f); }

    private static final String[][] SHORT = {
        {"fn:web", "Navegador"}, {"fn:nav_home", "Casa"}, {"fn:nav_work", "Trabajo"}, {"fn:obd", "Vehículo"}, {"fn:aa", "A. Auto"}, {"fn:settings", "Android"}, {"fn:dashcam", "Cámara"},
    };

    /** El nombre que se escribe en la barra. El que puso la persona no se toca. */
    static String of(String target, String own, String full) {
        if (own.length() > 0) return own;
        for (String[] f : SHORT) if (f[0].equals(target)) return I18n.t(f[1]);
        return target.startsWith("app:") ? app(full) : full;
    }

    /** «Google Maps» es «Maps» y «YouTube Music», «YT Music»: cortados se confundirían con otra app. */
    static String app(String full) {
        String n = full.trim();
        if ("Android Auto".equals(n)) return "A. Auto";
        if (n.startsWith("Google ") && n.length() > 7) return n.substring(7);
        return n.startsWith("YouTube ") ? "YT " + n.substring(8) : n;
    }

    /** Lo escribe entero si cabe achicando un poco la letra; si no, termina en puntos suspensivos. */
    static void fit(TextView t, String name, float fullPx, float roomPx) {
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX, fullPx);
        float wide = t.getPaint().measureText(name);
        if (wide > roomPx) t.setTextSize(TypedValue.COMPLEX_UNIT_PX, fullPx * Math.max(0.87f, roomPx / wide * 0.98f));
        t.setText(name);
    }

    /** Mete el ícono en el botón; con nombre, el nombre debajo y los dos centrados. */
    static void put(FrameLayout button, View icon, int px, TextView name) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px, px);
        lp.gravity = Gravity.CENTER;
        if (name == null) { button.addView(icon, lp); return; }
        LinearLayout col = new LinearLayout(button.getContext());
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER);
        col.addView(icon, new LinearLayout.LayoutParams(px, px));
        name.setGravity(Gravity.CENTER);
        col.addView(name, new LinearLayout.LayoutParams(-1, -2));
        button.addView(col, new FrameLayout.LayoutParams(-1, -1));
    }
}
