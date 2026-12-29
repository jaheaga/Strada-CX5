package com.stradaos.launcher;

import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fork: la página «Sonido» de los ajustes: el Bose del carro (BoseTiles) y lo que se sabe del sonido de la pantalla (TwEq). */
final class SoundSettings {
    private final Main m;

    SoundSettings(Main m) { this.m = m; }

    /** Fork: el Bose y, solo para ver, el sonido de la pantalla. */
    void catSound(LinearLayout body) {
        TextView t = m.tv("Bose", 14, Main.SOFT, true);
        t.setPadding((int) (6 * m.s), 0, 0, (int) (8 * m.s));
        body.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = (int) (6 * m.s);
        body.addView(new BoseTiles(m, m.s, Main.FONT, Main.CARD, Main.TEXT, Main.SOFT, Main.accentFill()).view, lp);
        TextView n = m.tv("Se muestra lo que contesta el carro. La app de fábrica confunde estos dos.", 13, Main.MUTED, false);
        n.setPadding((int) (6 * m.s), 0, 0, (int) (6 * m.s));
        body.addView(n);

        LinearLayout q = m.section(body, "Sonido de la pantalla");
        m.row(q, "Volumen", null, TwEq.volume < 0 ? "—" : TwEq.volumeMax > 0 ? TwEq.volume + " de " + TwEq.volumeMax : "" + TwEq.volume, null);
        final TextView vol = Cx5Settings.lastValue(q);
        final Intent eq = m.getPackageManager().getLaunchIntentForPackage("com.tw.eq");
        if (eq != null) m.row(q, "Ecualizador de fábrica", "Graves, agudos y balance", null, new Runnable() { public void run() { try { m.startActivity(eq); } catch (Exception e) { m.toast("No se pudo abrir"); } } });
        m.row(q, "Chip de sonido", "Solo para saber qué ecualizador se puede hacer", TwEq.chip(TwEq.version) == null ? "—" : I18n.t(TwEq.chip(TwEq.version)), null);
        final TextView chip = Cx5Settings.lastValue(q);
        TwEq.onChange = new Runnable() { public void run() {
            if (m.settingsView == null || m.settingsCat != Main.C_SOUND) { TwEq.onChange = null; return; }
            if (TwEq.volume >= 0) vol.setText(TwEq.volumeMax > 0 ? TwEq.volume + " de " + TwEq.volumeMax : "" + TwEq.volume);
            if (TwEq.chip(TwEq.version) != null) chip.setText(I18n.t(TwEq.chip(TwEq.version)));
        } };
        TwEq.ask();
    }
}
