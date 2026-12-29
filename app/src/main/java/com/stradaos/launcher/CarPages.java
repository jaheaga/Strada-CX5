package com.stradaos.launcher;

import android.widget.LinearLayout;

/**
 * Fork: las páginas del carro dentro de «Tu vehículo»: estado y consumo, revisión con escáner y avisos por voz.
 * Aquí están sus nombres, sus filas y cómo se abren; lo que trae cada una está en Cx5Settings. No pasan por el monitor OBD
 * de StradaOS: sus claves no empiezan por «obd».
 */
final class CarPages {
    private CarPages() { }

    static final String STATE = "car_state", SCAN = "car_scan", VOICE = "car_voice";

    /** Clave, nombre y el renglón gris de su fila. */
    private static final String[][] PAGES = {
        {STATE, "Estado y consumo", "Puertas, temperatura del motor y consumo del viaje"},
        {SCAN, "Revisión con escáner", "Fallas de todo el carro y presión de llantas"},
        {VOICE, "Avisos por voz", "Puertas, freno de mano, cinturones y luces"},
    };

    /** El nombre de la página, o null si la subpágina no es de estas. */
    static String title(String sub) {
        for (String[] p : PAGES) if (p[0].equals(sub)) return p[1];
        return null;
    }

    /** Las filas de «Tu vehículo»; solo salen en un carro que sí informa estos datos. */
    static void rows(final Main m, LinearLayout body) {
        if (!Cx5Car.present(m)) return;
        LinearLayout c = m.section(body, "Tu carro");
        for (final String[] p : PAGES) m.row(c, p[1], p[2], null, new Runnable() { public void run() { open(m, p[0]); } });
    }

    static void open(Main m, String sub) {
        m.settingsSub = sub;
        m.showSettings(Main.C_VEHICLE);
    }

    static boolean showing(Main m, String sub) {
        return m.settingsView != null && m.settingsCat == Main.C_VEHICLE && sub.equals(m.settingsSub);
    }

    /** Dibuja la página si es una de estas. */
    static boolean draw(Main m, LinearLayout body, String sub) {
        if (STATE.equals(sub)) m.cx5Settings.statePage(body);
        else if (SCAN.equals(sub)) m.cx5Settings.scanPage(body);
        else if (VOICE.equals(sub)) m.cx5Settings.voicePage(body);
        else return false;
        return true;
    }
}
