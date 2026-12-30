package com.stradaos.launcher;

import android.content.SharedPreferences;
import android.widget.LinearLayout;

/** Fork: la pestaña del borde que abre el panel del celular (StradaOS Link). */
final class PhoneTab {
    private PhoneTab() { }

    /**
     * StradaOS Link es una app cerrada de StradaOS. De este lado no hay impedimento: la pantalla revisa la firma del celular, con la llave
     * oficial, y no manda ninguna suya. Si la app revisa el nombre de la pantalla no lo sabemos: docs/pantalla-del-celular.md.
     */
    static final String UNTESTED = "Sin probar con StradaAuto";
    static final String UNTESTED_WHY = "StradaOS Link es una app aparte, hecha para StradaOS. Todavía no hemos comprobado que se conecte con StradaAuto";

    /**
     * En Aauto la barra de apps va pegada a ese borde: la pestaña quedaba encima de «Bluetooth» y «Mapa» y se abría al querer tocarlos
     * (30 dic. 2026). Ahí no va nunca; al panel se entra por Ajustes › Conexión o con un botón «Celular» en la barra.
     */
    static boolean fits(Main m) { return !(m.premium && Prem.aauto()); }

    /** Viene apagada. */
    static boolean on(Main m) { offOnce(m.prefs); return fits(m) && m.prefs.getBoolean("link_handle", false); }

    /** Antes venía puesta: se quita una sola vez, y quien la quiera en otro tema la vuelve a poner. */
    private static void offOnce(SharedPreferences p) {
        if (p.getBoolean("link_tab_mig", false)) return;
        p.edit().putBoolean("link_tab_mig", true).remove("link_handle").apply();
    }

    /** Lo de la pestaña y el panel en Ajustes › Conexión, con «Pantalla del celular» encendida. */
    static void rows(final Main m, LinearLayout c) {
        m.row(c, "Abrir el panel del celular", on(m) ? "También con la pestaña del borde o un botón «Celular» en la barra" : "También con un botón «Celular» en la barra", null,
            new Runnable() { public void run() { m.openPhonePanel(); } });
        if (fits(m)) m.toggle(c, "Pestaña en el borde", "Del lado contrario al panel del vehículo", on(m), new Main.IntCb() { public void on(int i) {
            m.prefs.edit().putBoolean("link_handle", i == 1).apply();
            m.attachPhone();
            m.showSettings(Main.C_CONN);
        }});
        m.row(c, UNTESTED, UNTESTED_WHY, null, null);
    }
}
