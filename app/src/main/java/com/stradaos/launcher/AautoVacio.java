package com.stradaos.launcher;

import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;

/** Fork: la tarjeta de música de Aauto sin nada sonando: lisa, con una nota en gris; en el tema claro, blanca con letra oscura. */
final class AautoVacio {
    private final Main m;
    private View scrim;
    private ImageView note, prevIv, nextIv;
    private FrameLayout prev, play, next;
    private Boolean shown;

    AautoVacio(Main m) { this.m = m; }

    /** title: dónde empieza el título; la nota va centrada en lo que queda libre arriba. */
    void build(FrameLayout card, View scrim, float w, float title) {
        this.scrim = scrim;
        note = m.icon("music_note", 120);
        note.setColorFilter(Main.LIGHT ? 0xFFAEB6C0 : 0xFF555B63);
        note.setVisibility(View.INVISIBLE);
        float top = 62, z = Math.max(0, Math.min(120, title - top - 8));
        m.place(card, note, (w - z) / 2, top + (title - top - z) / 2, z, z);
    }

    /** full: con la carátula de fondo; el estilo de disco queda como estaba. */
    void buttons(boolean full, FrameLayout prev, ImageView prevIv, FrameLayout play, FrameLayout next, ImageView nextIv) {
        shown = null;
        if (!full) { note = null; return; }
        this.prev = prev; this.prevIv = prevIv; this.play = play; this.next = next; this.nextIv = nextIv;
    }

    void look(boolean empty) {
        empty &= !TwRadio.ORIGIN.equals(m.curOrigin);   // la radio tiene su propio fondo
        if (note == null || !(m.premium && Prem.aauto()) || shown != null && shown == empty) return;
        shown = empty;
        int art = empty ? View.INVISIBLE : View.VISIBLE;
        m.playerArt.setVisibility(art);
        scrim.setVisibility(art);
        note.setVisibility(empty ? View.VISIBLE : View.INVISIBLE);
        if (!Main.LIGHT) return;
        m.trackTv.setTextColor(empty ? Main.TEXT : 0xFFF2F3F5);
        m.artistTv.setTextColor(empty ? Main.SOFT : 0xFFE6E8EC);
        float blur = empty ? 0 : 3 * m.s;
        m.trackTv.setShadowLayer(blur, 0, m.s, 0xCC000000);
        m.artistTv.setShadowLayer(blur, 0, m.s, 0xCC000000);
        side(prev, prevIv, empty);
        side(next, nextIv, empty);
        play.setBackground(m.round(empty ? 0xFF14161B : 0xFFFFFFFF, 32));
        m.playIc.setColorFilter(empty ? 0xFFFFFFFF : 0xFF14161B);
        m.sourcePicker.plain(empty);
    }

    private void side(FrameLayout b, ImageView iv, boolean empty) {
        GradientDrawable d = m.round(empty ? 0xFFEEF1F4 : 0x70808896, 16);
        if (!empty) d.setStroke(Math.max(1, (int) m.s), 0x3AFFFFFF);
        b.setBackground(d);
        iv.setColorFilter(empty ? 0xFF14161B : 0xFFE0E2E6);
    }
}
