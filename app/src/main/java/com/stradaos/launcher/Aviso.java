package com.stradaos.launcher;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Fork: una tarjeta en el centro de la pantalla con un título, una explicación y botones para seguir. Usa la medida de los Ajustes. */
final class Aviso extends LinearLayout {
    private final Main m;
    private final float s;
    private final TextView title, text;
    private final LinearLayout buttons;

    Aviso(Main m) {
        super(m);
        this.m = m;
        s = m.uiScale();
        float keep = m.s;
        m.s = s;
        try {
            setOrientation(VERTICAL);
            setPadding(px(34), px(28), px(34), px(28));
            setBackground(m.round(Main.CARD, 28));
            title = m.tv("", 24, Main.TEXT, true);
            title.setSingleLine(false);
            addView(title);
            text = m.tv("", 16, Main.SOFT, false);
            text.setSingleLine(false);
            text.setLineSpacing(0, 1.2f);
            text.setPadding(0, px(10), 0, px(18));
            ScrollView roll = new ScrollView(m);   // solo se mueve si no cabe: los botones nunca se salen
            roll.addView(text);
            addView(roll, new LayoutParams(-1, -2, 1));
            addView(buttons = new LinearLayout(m));
        } finally { m.s = keep; }
    }

    private int px(float v) { return (int) (v * s); }

    /** more: null o vacío si no hay nada más que decir. */
    void say(String t, String more, boolean ways) {
        if (more == null) more = "";
        title.setText(I18n.t(t));
        text.setText(I18n.t(more));
        text.setVisibility(more.length() > 0 ? VISIBLE : GONE);
        buttons.setVisibility(ways ? VISIBLE : GONE);
    }

    /** main: el que va con el color del tema. */
    void button(String name, boolean main, final Runnable run) {
        float keep = m.s;
        m.s = s;
        TextView b = m.tv(name, 16, main ? 0xFFFFFFFF : Main.TEXT, true);
        b.setBackground(m.round(main ? Contrast.accentFill() : Main.BTN, 16));
        m.s = keep;
        b.setGravity(Gravity.CENTER);
        b.setOnClickListener(new OnClickListener() { public void onClick(View v) { run.run(); } });
        LayoutParams lp = new LayoutParams(0, px(56), 1);
        if (buttons.getChildCount() > 0) lp.leftMargin = px(12);
        buttons.addView(b, lp);
    }

    void in(FrameLayout page) { in(page, 660); }

    void in(FrameLayout page, int wide) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(m.vertical ? 540 : wide), -2);
        lp.gravity = Gravity.CENTER;
        page.addView(this, lp);
    }
}
