package com.stradaos.launcher;

import android.view.View;

/** Fork: la barra de Android en el tema Aauto: cuándo tapa la hora propia y de qué color van sus íconos. */
final class BarWatch implements Runnable {
    private final Main m;

    BarWatch(Main m) { this.m = m; }

    static final int LIGHT_BAR = 0x00002000;   // SYSTEM_UI_FLAG_LIGHT_STATUS_BAR (API 23)

    /** Fork: en Aauto la barra de Android queda sobre nuestro fondo: en modo claro, la hora y los íconos blancos no se leían. */
    boolean barDarkIcons() { return Main.LIGHT && Main.SDK >= 23 && m.premium && Prem.aauto(); }

    /**
     * Fork: con otra app en ventana, Android 12 fuerza su barra cada vez que cambia el foco, y StradaOS no la puede esconder.
     * Esconder y volver a mostrar la ventana la quitaba, pero hecho dos veces seguidas dejó a Waze sin dibujar (hueco negro,
     * TS10S, 27 dic. 2026). Ahora no se toca la ventana: mientras la barra está a la vista, la hora propia, que quedaba debajo de
     * sus botones, no se muestra (la barra trae la suya). Con el mapa propio igual: la otra app queda escondida en la esquina,
     * no cerrada, y mientras siga ahí Android no quita su barra (28 dic. 2026: la hora salía dos veces, encimada).
     */
    public void run() {
        m.h.removeCallbacks(this);
        boolean over = Main.SDK >= 30 && MapWin.possible() && m.premium && Prem.aauto() && m.barsHidden();
        // cambió el modo claro u oscuro
        if (((m.getWindow().getDecorView().getSystemUiVisibility() & LIGHT_BAR) != 0) != barDarkIcons()) m.hideBars();
        // se sigue mirando mientras StradaOS esté a la vista: al despertar la unidad o cerrar un aviso, la barra vuelve sin avisar
        if (over && m.winStarted && !m.isFinishing()) m.h.postDelayed(this, 1500);
        try { over = over && Bars.statusShown(m.getWindow()); } catch (Throwable e) { over = false; }
        int v = over ? View.INVISIBLE : View.VISIBLE;
        if (m.aautoDock.aaRailClock != null && m.aautoDock.aaRailClock.getVisibility() != v) m.aautoDock.aaRailClock.setVisibility(v);
    }
}
