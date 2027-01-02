package com.stradaos.launcher;

import android.widget.FrameLayout;

/** Fork: la tarjeta del tema Aauto, lisa, sin borde ni sombra: la usan la música, la radio y el carro. Parte del tema de vickoc911 (PR #142). */
final class AautoCard {
    private AautoCard() { }

    static FrameLayout aautoCard(Main main, float x, float y, float w, float hh) {
        FrameLayout card = new FrameLayout(main);
        card.setBackground(main.round(Aauto.glass(Main.LIGHT), Aauto.R));
        main.place(main.board, card, x, y, w, hh);
        return card;
    }
}
