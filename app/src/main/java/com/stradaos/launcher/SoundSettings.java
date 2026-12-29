package com.stradaos.launcher;

import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fork: la página «Sonido» de los ajustes: el ecualizador de la unidad (EqPanel), el Bose del carro (BoseTiles) y lo demás del sonido de la pantalla (TwEq). */
final class SoundSettings {
    private final Main m;

    SoundSettings(Main m) { this.m = m; }

    private void head(LinearLayout body, String name) {
        TextView t = m.tv(name, 14, Main.SOFT, true);
        t.setPadding((int) (6 * m.s), 0, 0, (int) (8 * m.s));
        body.addView(t);
    }

    void catSound(LinearLayout body) {
        head(body, "Ecualizador");
        final EqPanel panel = new EqPanel(m);
        body.addView(panel.view);
        head(body, "Bose");
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = (int) (6 * m.s);
        body.addView(new BoseTiles(m, m.s, Main.FONT, Main.CARD, Main.TEXT, Main.SOFT, Contrast.accentFill()).view, lp);
        TextView n = m.tv("Se muestra lo que contesta el carro. La app de fábrica confunde estos dos.", 13, Main.MUTED, false);
        n.setPadding((int) (6 * m.s), 0, 0, (int) (6 * m.s));
        body.addView(n);

        LinearLayout q = m.section(body, "Sonido de la pantalla");
        m.row(q, "Volumen", null, TwEq.volume < 0 ? "—" : volume(), null);
        final TextView vol = Cx5Settings.lastValue(q);
        final Intent eq = m.getPackageManager().getLaunchIntentForPackage("com.tw.eq");
        if (eq != null) m.row(q, "Ecualizador de fábrica", "Graves, agudos y balance", null, new Runnable() { public void run() { try { m.startActivity(eq); } catch (Exception e) { m.toast("No se pudo abrir"); } } });
        m.row(q, "Chip de sonido", "Solo para saber qué ecualizador se puede hacer", TwEq.chip(TwEq.version) == null ? "—" : I18n.t(TwEq.chip(TwEq.version)), null);
        final TextView chip = Cx5Settings.lastValue(q);
        final Runnable heard = new Runnable() { public void run() {
            if (TwEq.volume >= 0) vol.setText(volume());
            if (TwEq.chip(TwEq.version) != null) chip.setText(I18n.t(TwEq.chip(TwEq.version)));
            panel.versionHeard();
        } };
        TwEq.onChange = heard;
        body.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) { if (TwEq.onChange == heard) TwEq.onChange = null; }
        });
        TwEq.ask();
    }

    private static String volume() { return TwEq.volumeMax > 0 ? TwEq.volume + " de " + TwEq.volumeMax : "" + TwEq.volume; }
}
