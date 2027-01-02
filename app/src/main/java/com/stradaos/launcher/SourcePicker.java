package com.stradaos.launcher;

import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;

/** Fork: elegir la fuente de sonido (Bluetooth, radio o una app) en la tarjeta de música, en las pantallas Topway. */
final class SourcePicker {
    private final Main m;

    SourcePicker(Main m) { this.m = m; }

    LinearLayout aaSrc;
    private FrameLayout aaSrcBt, aaSrcRadio, aaSrcApp;
    private String aaSrcAppPkg;
    private boolean plain;   // sobre una tarjeta blanca, sin carátula: los colores al revés

    void aaSrcBuild(FrameLayout card, float x) {
        aaSrc = null;
        plain = false;
        if (!Tw.present) return;
        aaSrc = new LinearLayout(m);
        aaSrcBack();
        aaSrcBt = aaSrcChip("bluetooth", "Bluetooth");
        aaSrcRadio = aaSrcChip("radio", "Radio");
        aaSrcBt.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { AppSource.cancel(); TwSource.takeBt(m); } });
        aaSrcRadio.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { AppSource.cancel(); TwSource.takeRadio(); } });
        aaSrcRadio.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { m.openSlot(0); return true; } });
        aaSrcApp = aaSrcChip("music_note", "Música");
        aaSrcApp.setVisibility(View.GONE);
        aaSrcAppPkg = null;
        aaSrcApp.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            final String pkg = aaSrcAppPkg;
            if (Main.SDK < 21 || pkg == null) return;
            final boolean phone = m.nowPlaying != null && m.nowPlaying.twPlaying();
            AppSource.take(m, pkg, new AppSource.Host() {
                public void open() { m.launchPkg(pkg); }
                public boolean visible() { return m.winStarted; }
                // el celular se pausa cuando la app ya suena: antes, si no arrancaba, quedaba todo callado
                public void playing() { if (phone && m.nowPlaying != null && m.nowPlaying.twPlaying()) Tw.command(m, 0); }
            });
        } });
        aaSrcApp.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) {
            m.pickFor(AppSource.CHOSEN, "Música", new Runnable() { public void run() { aaSrcLook(); } });
            return true;
        } });
        m.placeWrap(card, aaSrc, x, 8);
        aaSrcLook();
    }

    private void aaSrcBack() {
        GradientDrawable g = m.round(plain ? 0xFFEEF1F4 : 0xE01A1E24, 23);
        if (!plain) g.setStroke(Math.max(1, (int) m.s), 0x33FFFFFF);
        aaSrc.setBackground(g);
    }

    /** Sobre una tarjeta blanca (nada sonando, tema claro) o sobre la carátula. */
    void plain(boolean on) {
        if (aaSrc == null || plain == on) return;
        plain = on;
        aaSrcBack();
        for (FrameLayout f : new FrameLayout[]{aaSrcBt, aaSrcRadio}) paint(f, f.isSelected());
        aaSrcApp.setBackground(aaSrcApp.isSelected() ? m.round(plain ? 0xFF14161B : 0xFFFFFFFF, 23) : null);
    }

    private FrameLayout aaSrcChip(String ic, String name) {
        FrameLayout f = new FrameLayout(m);
        ImageView iv = m.icon(ic, 24);
        iv.setColorFilter(0xFFE6E8EC);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams((int) (24 * m.s), (int) (24 * m.s));
        lp.gravity = Gravity.CENTER;
        f.addView(iv, lp);
        f.setContentDescription(I18n.t(name));
        aaSrc.addView(f, new LinearLayout.LayoutParams((int) (62 * m.s), (int) (46 * m.s)));
        return f;
    }

    /** Marca la fuente que la unidad dice que está activa. Mientras no conteste, no se muestra. */
    void aaSrcLook() {
        if (aaSrc == null) return;
        aaSrc.setVisibility(TwSource.known() ? View.VISIBLE : View.GONE);
        aaSrc.setTranslationY(m.aautoWx.aaWxBtn != null && m.aautoWx.aaWxBtn.getVisibility() == View.VISIBLE ? 56 * m.s : 0);   // debajo del clima
        aaSrcMark(aaSrcBt, TwSource.isBt());
        aaSrcMark(aaSrcRadio, TwSource.isRadio());
        // la app de música de la pantalla, con su ícono: siempre, aunque esté cerrada (pedido del dueño)
        String pkg = Main.SDK >= 21 ? AppSource.pkg(m, m.prefs, Main.MUSIC_PKGS) : null;
        aaSrcApp.setVisibility(pkg != null ? View.VISIBLE : View.GONE);
        if (pkg == null) return;
        if (!pkg.equals(aaSrcAppPkg)) {
            aaSrcAppPkg = pkg;
            try {
                PackageManager pm = m.getPackageManager();
                ImageView iv = (ImageView) aaSrcApp.getChildAt(0);
                iv.setImageDrawable(pm.getApplicationIcon(pkg));
                iv.clearColorFilter();
                aaSrcApp.setContentDescription(pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)));
            } catch (Throwable ignored) { }
        }
        boolean on = MediaWatcher.appOn && !TwSource.isBt() && !TwSource.isRadio();
        if (aaSrcApp.isSelected() != on) { aaSrcApp.setSelected(on); aaSrcApp.setBackground(on ? m.round(plain ? 0xFF14161B : 0xFFFFFFFF, 23) : null); }
    }

    private void aaSrcMark(FrameLayout f, boolean on) {
        if (f.isSelected() == on) return;
        f.setSelected(on);
        paint(f, on);
    }

    private void paint(FrameLayout f, boolean on) {
        f.setBackground(on ? m.round(plain ? 0xFF14161B : 0xFFFFFFFF, 23) : null);
        ((ImageView) f.getChildAt(0)).setColorFilter(on != plain ? 0xFF14161B : 0xFFE6E8EC);
    }
}
