package com.stradaos.launcher;

import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fork: el clima del tema Aauto (arriba del mapa y en la tarjeta de música) y la tarjeta lisa que va detrás de Waze o Maps. */
final class AautoWx {
    private final Main m;

    AautoWx(Main m) { this.m = m; }

    ImageView aaWxIc;   // Aauto: el clima va en el botón del reproductor (sustituye a la hora)
    TextView aaWxTemp, aaWxDesc;
    View aaWinBack, aaWxBtn;
    private FrameLayout aaWxTop;   // el clima, arriba del mapa
    private ImageView aaWx2Ic;
    private TextView aaWx2Tv;

    /** La pantalla se va a armar otra vez: lo de antes ya no sirve. */
    void clear() {
        aaWinBack = null; aaWxTop = null; aaWxBtn = null; aaWx2Ic = null; aaWx2Tv = null;
        aaWxIc = null; aaWxTemp = null; aaWxDesc = null;
    }

    void build(float boardH) {
        // Android no deja subir la ventana a la franja de su barra de iconos: ahí va el clima, que así no tapa la carátula
        LinearLayout wb = new LinearLayout(m);
        wb.setGravity(Gravity.CENTER_VERTICAL);
        aaWx2Ic = m.icon("cloud", 22);
        wb.addView(aaWx2Ic, new LinearLayout.LayoutParams((int) (22 * m.s), (int) (22 * m.s)));
        aaWx2Tv = m.tv("", 16, Main.SOFT, false);
        aaWx2Tv.setSingleLine(true);
        aaWx2Tv.setPadding((int) (8 * m.s), 0, 0, 0);
        wb.addView(aaWx2Tv);
        // en el renglón de la hora de Android y pegado al borde derecho de la ventana del mapa: a la izquierda van sus botones.
        // Con la app del mapa es solo para mirarlo (la barra se queda con los toques de esa franja), por eso no parece un botón
        float wy = 4, wh = Math.max(36, m.aautoLayout.statusBarPx() / m.s - wy);
        aaWxTop = new FrameLayout(m);
        m.placeWrap(aaWxTop, wb, 0, 0);
        FrameLayout.LayoutParams wl = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, (int) (wh * m.s), (m.playerLeft ? Gravity.LEFT : Gravity.RIGHT) | Gravity.TOP);
        wl.leftMargin = wl.rightMargin = (int) (12 * m.s);   // con la música a la izquierda, el borde derecho es el de la hora de Android
        wb.setLayoutParams(wl);
        wb.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { m.showWeatherDetail(); } });
        float bx = m.vertical ? m.aautoLayout.mapX : m.aautoLayout.aaMapX, bw = m.vertical ? m.aautoLayout.mapW : m.aautoLayout.aaMapW, by = m.vertical ? m.aautoLayout.mapY : wy, bh = m.vertical ? m.aautoLayout.mapH : boardH - 2 * wy;
        aaWinBack = new FrameLayout(m);
        m.place(m.board, aaWinBack, bx, by, bw, bh);
        m.place(m.board, aaWxTop, bx, by, bw, wh);
        // con la perilla: entrar a la app del mapa (30 s, o hasta tocar StradaOS)
        aaWinBack.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (m.perilla != null && m.perilla.active()) { m.perilla.hide(); MapKeys.give(30000); } } });
        aaWinBack.setContentDescription(I18n.t("Mapa"));
        aaWinBack.setFocusable(false);   // la perilla no usa el foco de Android, que le pintaba un recuadro gris
    }

    /** El clima de la tarjeta de música: si ya va arriba del mapa no se repite, y con la radio no cabe. */
    void aaWxLook() {
        if (aaWxBtn == null) return;
        boolean hide = aaWxTop != null && aaWxTop.getVisibility() == View.VISIBLE || m.radioCard.aaRadio != null && m.radioCard.aaRadio.getVisibility() == View.VISIBLE;
        aaWxBtn.setVisibility(hide ? View.GONE : View.VISIBLE);
        m.sourcePicker.aaSrcLook();
    }

    /** Fork, Aauto: con Waze o Maps en el lugar del mapa, detrás va una tarjeta lisa (si no, el otro mapa y sus botones se asoman por los bordes). */
    void aaWinLook(boolean on, View mapCardView) {
        if (aaWinBack == null) return;
        aaWinBack.setVisibility(on ? View.VISIBLE : View.GONE);
        aaWxTop.setVisibility(on || m.aautoLayout.aaMapCard ? View.VISIBLE : View.GONE);
        aaWxTop.getChildAt(0).setClickable(!on);
        aaWxLook();
        if (mapCardView != null) mapCardView.setVisibility(on ? View.INVISIBLE : View.VISIBLE);
        m.sourcePicker.aaSrcLook();
    }

    /** Aauto: el botón de clima del reproductor (ícono, temperatura y estado). */
    void renderAautoWx(Weather.Now n, String temp) {
        if (aaWx2Tv != null) {
            // sin datos todavía (sin internet al prender): la nube y «--°», que también se puede tocar
            aaWx2Ic.setImageBitmap(m.asset(n != null ? "ic/" + Weather.icon(n.code, n.day) + ".png" : "ic/cloud.png"));
            // la temperatura es lo que se busca de reojo: con el color y el peso del texto principal
            String deg = n != null ? temp : "--°";
            android.text.SpannableString wx = new android.text.SpannableString(n != null ? deg + "  " + I18n.t(Weather.describe(n.code)) : deg);
            wx.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, deg.length(), 0);
            wx.setSpan(new android.text.style.ForegroundColorSpan(Main.TEXT), 0, deg.length(), 0);
            aaWx2Tv.setText(wx);
        }
        if (aaWxIc == null) return;
        aaWxIc.setImageBitmap(n != null ? m.asset("ic/" + Weather.icon(n.code, n.day) + ".png") : m.asset("ic/cloud.png"));
        aaWxTemp.setText(n != null ? temp : "--°");
        aaWxDesc.setText(n != null ? I18n.t(Weather.describe(n.code)) : I18n.t("Clima"));
    }
}
