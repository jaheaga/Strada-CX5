package com.stradaos.launcher;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Fork: la tarjeta cuando suena la radio: el dial en grande, las favoritas como las memorias de un radio de carro, y a los
 * lados de los botones la banda y guardar. Nada depende de dejar presionado: para quitar una favorita se toca otra vez «Guardada».
 * Va encima de la carátula en la tarjeta de música de Aauto (AautoMedia), que la arma; `Main` la repinta con cada cambio.
 */
final class RadioCard {
    private final Main m;

    RadioCard(Main m) { this.m = m; }

    FrameLayout aaRadio;
    private ImageView aaRadioLogo, aaRadioStar;
    private TextView aaRadioDial, aaRadioUnit, aaRadioName, aaRadioHint, aaRadioSave;
    LinearLayout aaRadioFavs;
    private LinearLayout aaRadioBand, aaRadioKeep;
    private TextView aaRadioFm, aaRadioAm;
    private String aaRadioKey;
    private RadioFondo aaRadioBg;

    void aaRadioBuild(FrameLayout card, float w, float hh, float p, float by, float ps, float mid) {
        aaRadio = null;
        float sw = (w - mid) / 2f - p - 12;
        if (!Tw.present || sw < 90 || by < 250) return;   // en una tarjeta angosta o baja no cabe: queda la de siempre
        aaRadio = new FrameLayout(m);
        aaRadio.setBackground(aaRadioBg = new RadioFondo(m.s, by - 42));
        m.place(card, aaRadio, 0, 0, w, hh);
        float lg = 88, ly = 66, tx = p + lg + 18;
        aaRadioLogo = new ImageView(m);
        aaRadioLogo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (Main.SDK >= 21) {
            aaRadioLogo.setClipToOutline(true);
            aaRadioLogo.setOutlineProvider(new android.view.ViewOutlineProvider() { public void getOutline(View v, android.graphics.Outline o) {
                o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), 16 * m.s);
            } });
        }
        m.place(aaRadio, aaRadioLogo, p, ly, lg, lg);
        LinearLayout row = new LinearLayout(m);
        row.setGravity(Gravity.BOTTOM);
        aaRadioDial = m.tv("", 42, 0xFFFFFFFF, true);
        aaRadioDial.setIncludeFontPadding(false);
        row.addView(aaRadioDial);
        aaRadioUnit = m.tv("", 17, 0xFFB4BAC4, true);
        aaRadioUnit.setPadding((int) (8 * m.s), 0, 0, (int) (6 * m.s));
        row.addView(aaRadioUnit);
        LinearLayout text = new LinearLayout(m);
        text.setOrientation(LinearLayout.VERTICAL);
        text.setGravity(Gravity.CENTER_VERTICAL);
        text.addView(row);
        aaRadioName = m.tv("", 18, 0xFFE2E5EA, false);
        aaRadioName.setSingleLine(true);
        aaRadioName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.addView(aaRadioName);
        m.place(aaRadio, text, tx, ly, w - tx - p, lg);
        // favoritas
        float fy = ly + lg + 22, fh = 74;   // altos: se tocan andando
        android.widget.HorizontalScrollView sc = new android.widget.HorizontalScrollView(m);
        sc.setHorizontalScrollBarEnabled(false);
        sc.setHorizontalFadingEdgeEnabled(true);
        sc.setFadingEdgeLength((int) (20 * m.s));
        aaRadioFavs = new LinearLayout(m);
        sc.addView(aaRadioFavs, new FrameLayout.LayoutParams(-2, -1));
        m.place(aaRadio, sc, p, fy, w - 2 * p, fh);
        aaRadioHint = m.tv(I18n.t("Toca Guardar y esta emisora queda aquí"), 14, 0xFFB4BAC4, false);
        aaRadioHint.setGravity(Gravity.CENTER_VERTICAL);
        m.place(aaRadio, aaRadioHint, p, fy, w - 2 * p, fh);
        // a los lados de los botones
        float sh = 46, sy = by + (ps - sh) / 2f;
        aaRadioBand = new LinearLayout(m);
        aaRadioBand.setBackground(m.round(0x24FFFFFF, sh / 2f));
        aaRadioFm = aaRadioBandBtn("FM", false, sw / 2f);
        aaRadioAm = aaRadioBandBtn("AM", true, sw / 2f);
        m.place(aaRadio, aaRadioBand, p, sy, sw, sh);
        aaRadioKeep = new LinearLayout(m);
        aaRadioKeep.setGravity(Gravity.CENTER);
        aaRadioKeep.setBackground(m.round(0x24FFFFFF, sh / 2f));
        aaRadioStar = m.icon("star", 20);
        aaRadioKeep.addView(aaRadioStar, new LinearLayout.LayoutParams((int) (20 * m.s), (int) (20 * m.s)));
        aaRadioSave = m.tv("", 12.5f, 0xFFFFFFFF, true);
        aaRadioSave.setSingleLine(true);
        aaRadioSave.setPadding((int) (5 * m.s), 0, 0, 0);
        aaRadioKeep.addView(aaRadioSave);
        aaRadioKeep.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            if (!RadioFavs.toggle(m, TwRadio.freq(), TwRadio.name())) m.toast("Ya tienes " + RadioFavs.MAX + " favoritas: quita una primero");
            aaRadioLook();
        } });
        m.place(aaRadio, aaRadioKeep, w - p - sw, sy, sw, sh);
        aaRadioKey = null;
    }

    /** El color del cuadro detrás del logo: 0 = trae el suyo; oscuro si el logo es blanco; si no, blanco. */
    private static int aaLogoTile(Bitmap b) {
        int w = b.getWidth(), hh = b.getHeight(), light = 0, n = 0;
        if (w < hh * 1.15f && hh < w * 1.15f && Color.alpha(b.getPixel(w / 2, 1)) > 200 && Color.alpha(b.getPixel(w / 2, hh - 2)) > 200
            && Color.alpha(b.getPixel(1, hh / 2)) > 200 && Color.alpha(b.getPixel(w - 2, hh / 2)) > 200) return 0;
        for (int y = 0; y < 40; y++) for (int x = 0; x < 40; x++) {
            int k = b.getPixel(x * w / 40, y * hh / 40);
            if (Color.alpha(k) < 128) continue;
            n++;
            if (Math.min(Color.red(k), Math.min(Color.green(k), Color.blue(k))) > 215) light++;
        }
        return light > n * 0.8f && n < 1500 ? 0xFF14161B : 0xFFFFFFFF;
    }

    private TextView aaRadioBandBtn(String name, final boolean am, float bw) {
        TextView t = m.tv(name, 14, 0xFFFFFFFF, true);
        t.setGravity(Gravity.CENTER);
        t.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { TwRadio.band(am); } });
        aaRadioBand.addView(t, new LinearLayout.LayoutParams((int) (bw * m.s), -1));
        return t;
    }

    /** Lo activo va en blanco, como en el selector de arriba. */
    private void aaRadioOn(TextView t, boolean on, float r) {
        t.setBackground(on ? m.round(0xFFFFFFFF, r) : null);
        t.setTextColor(on ? 0xFF14161B : 0xFFFFFFFF);
    }

    void aaRadioLook() {
        if (aaRadio == null) return;
        boolean on = TwRadio.ORIGIN.equals(m.curOrigin);
        int v = on ? View.VISIBLE : View.GONE, other = on ? View.INVISIBLE : View.VISIBLE;
        if (aaRadio.getVisibility() != v) aaRadio.setVisibility(v);
        if (m.trackTv.getVisibility() != other) {
            m.trackTv.setVisibility(other);
            m.artistTv.setVisibility(other);
            m.aautoWx.aaWxLook();
        }
        if (!on) return;
        int f = TwRadio.freq();
        String dial = TwRadio.dial(f), name = TwRadio.name();
        int sp = dial.indexOf(' ');
        aaRadioDial.setText(sp > 0 ? dial.substring(0, sp) : I18n.t("Radio"));
        aaRadioUnit.setText(sp > 0 ? dial.substring(sp + 1) : "");
        aaRadioBg.set(f, m.curArt);
        aaRadioName.setText(TwRadio.pretty(name));
        aaRadioName.setVisibility(name.length() > 0 ? View.VISIBLE : View.GONE);
        List<RadioFavs.Fav> favs = RadioFavs.all(m);
        StringBuilder k = new StringBuilder().append(RadioFavs.has(m, f) ? f : 0).append(TwRadio.am()).append(m.curArt == null ? 0 : m.curArt.hashCode());
        for (RadioFavs.Fav x : favs) k.append('|').append(x.freq).append(x.name);
        if (k.toString().equals(aaRadioKey)) return;   // al buscar emisora cambia el dial 10 veces por segundo: lo demás no se rehace
        aaRadioKey = k.toString();
        aaRadioLogo.setImageBitmap(m.curArt != null ? m.curArt : m.asset("ic/radio.png"));
        int tile = m.curArt == null ? 0x24FFFFFF : aaLogoTile(m.curArt);
        aaRadioLogo.setBackground(m.round(tile, 16));
        int in = (int) ((m.curArt == null ? 20 : tile == 0 ? 0 : 7) * m.s);   // el que trae su propio fondo llena el cuadro
        aaRadioLogo.setPadding(in, in, in, in);
        aaRadioOn(aaRadioFm, !TwRadio.am(), 23);
        aaRadioOn(aaRadioAm, TwRadio.am(), 23);
        boolean kept = RadioFavs.has(m, f);
        aaRadioStar.setColorFilter(kept ? 0xFFFFC44D : 0xFFB4BAC4);
        aaRadioSave.setText(I18n.t(kept ? "Guardada" : "Guardar"));
        aaRadioKeep.setContentDescription(I18n.t(kept ? "Quitar de favoritas" : "Guardar en favoritas"));
        aaRadioHint.setVisibility(favs.isEmpty() ? View.VISIBLE : View.GONE);
        // mismos diales: se repintan los botones que ya están, para que la perilla no pierda su lugar
        boolean same = aaRadioFavs.getChildCount() == favs.size();
        for (int i = 0; same && i < favs.size(); i++) same = Integer.valueOf(favs.get(i).freq).equals(aaRadioFavs.getChildAt(i).getTag());
        if (!same) {
            aaRadioFavs.removeAllViews();
            for (RadioFavs.Fav x : favs) aaRadioFavBtn(x.freq, favs.size() > 5 ? 80 : 89);   // con más de 5, la sexta se asoma: se nota que hay más
        }
        for (int i = 0; i < favs.size(); i++) {
            RadioFavs.Fav x = favs.get(i);
            LinearLayout b = (LinearLayout) aaRadioFavs.getChildAt(i);
            boolean now = x.freq == f;
            b.setBackground(m.round(now ? 0xFFFFFFFF : 0x24FFFFFF, 14));
            b.setContentDescription(TwRadio.dial(x.freq) + " " + x.name);
            TextView num = (TextView) b.getChildAt(0), nm = (TextView) b.getChildAt(1);
            num.setTextColor(now ? 0xFF14161B : 0xFFFFFFFF);
            nm.setTextColor(now ? 0xFF4A505A : 0xFFB4BAC4);
            nm.setText(TwRadio.pretty(x.name));
            nm.setVisibility(x.name.length() > 0 ? View.VISIBLE : View.GONE);
        }
    }

    private void aaRadioFavBtn(final int freq, float wide) {
        LinearLayout b = new LinearLayout(m);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setPadding((int) (6 * m.s), 0, (int) (6 * m.s), 0);
        b.setTag(freq);
        String d = TwRadio.dial(freq);
        for (int i = 0; i < 2; i++) {
            TextView t = m.tv(i > 0 ? "" : freq < 2000 ? d : d.substring(0, d.indexOf(' ')), i == 0 ? 21 : 13, 0xFFFFFFFF, i == 0);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            b.addView(t, new LinearLayout.LayoutParams(-1, -2));
        }
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { TwRadio.tune(freq); } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams((int) (wide * m.s), -1);
        lp.rightMargin = (int) (8 * m.s);
        aaRadioFavs.addView(b, lp);
    }
}
