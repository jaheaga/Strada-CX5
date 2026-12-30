package com.stradaos.launcher;

import android.widget.LinearLayout;

/**
 * Fork: las páginas del carro dentro de «Tu vehículo»: estado y consumo, revisión con escáner y avisos por voz.
 * Aquí están sus nombres, sus filas y cómo se abren; lo que trae cada una está en CarInfo. No pasan por el monitor OBD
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

    /** Esa página tiene algo que mostrar en este carro. «Estado y consumo» sirve en todos: el consumo del viaje sale del escáner. */
    private static boolean available(Main m, String sub) {
        return STATE.equals(sub) || CarProfile.has(m, SCAN.equals(sub) ? CarProfile.MODULES : CarProfile.CAN);
    }

    /** «Sonido» y «Ajustes del carro» solo salen si el carro los tiene. */
    static boolean category(Main m, int cat) {
        return cat != Main.C_SOUND && cat != Main.C_CAR || CarProfile.has(m, cat == Main.C_SOUND ? CarProfile.BOSE : CarProfile.SETTINGS);
    }

    /** Qué carro es, y las páginas que este carro sí tiene. */
    static void rows(final Main m, LinearLayout body) {
        LinearLayout c = m.section(body, "Tu carro");
        vehicle(m, c);
        boolean can = CarProfile.has(m, CarProfile.CAN);
        for (final String[] p : PAGES) if (available(m, p[0])) m.row(c, p[1], can ? p[2] : "Consumo del viaje, con el escáner", null, new Runnable() { public void run() { open(m, p[0]); } });
        PrestadoPage.row(m, body);
    }

    /** Se reconoce solo; escogerlo a mano sirve cuando no se puede, y no permite darle órdenes al carro. */
    private static void vehicle(final Main m, LinearLayout card) {
        final int[] cars = {CarProfile.AUTO, CarProfile.CX5, CarProfile.LOGAN, CarProfile.OTHER};
        String[] names = new String[cars.length];
        int sel = 0;
        for (int i = 0; i < cars.length; i++) {
            names[i] = cars[i] == CarProfile.AUTO ? "Automático" : CarProfile.NAMES[cars[i]];
            if (cars[i] == CarProfile.chosen(m)) sel = i;
        }
        String sub = CarProfile.conflict(m) ? "La caja del carro y el escáner no coinciden: no se le dan órdenes al carro"
            : CarProfile.found(m) ? I18n.t(CarProfile.byBox(m) ? "Se reconoció solo: {}. Lo que escojas aquí se usa cuando no se reconozca" : "Se reconoció solo: {}. Si no es, escógelo aquí").replace("{}", CarProfile.NAMES[CarProfile.current(m)])
            : "No se reconoció solo. Escogido a mano, no se le dan órdenes al carro";
        m.choice(card, "Vehículo", sub, names, sel, new Main.IntCb() { public void on(int i) {
            CarProfile.choose(m, cars[i]);
            m.carInfo.profileChanged();
        }});
        if (CarProfile.conflict(m)) m.row(card, "Este es mi carro", "El escáner leyó un carro de otra marca. Si está conectado en otro, desconéctalo; si está en este, toca aquí", null,
            new Runnable() { public void run() { CarProfile.mine(m); } });
    }

    /** Lo nuestro en «Conexión»: cada función agrega aquí su sección. */
    static void connection(Main m, LinearLayout body) {
        MovilPage.rows(m, body);
    }

    static void open(Main m, String sub) {
        m.settingsSub = available(m, sub) ? sub : null;
        m.showSettings(Main.C_VEHICLE);
    }

    static boolean showing(Main m, String sub) {
        return m.settingsView != null && m.settingsCat == Main.C_VEHICLE && sub.equals(m.settingsSub);
    }

    /** Dibuja la página si es una de estas. */
    static boolean draw(Main m, LinearLayout body, String sub) {
        if (STATE.equals(sub)) m.carInfo.statePage(body);
        else if (SCAN.equals(sub)) m.carInfo.scanPage(body);
        else if (VOICE.equals(sub)) m.carInfo.voicePage(body);
        else return false;
        return true;
    }
}
