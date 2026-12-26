package com.stradaos.launcher;

import java.io.IOException;
import java.util.Locale;

/**
 * Fork: ¿el carro sabe la presión de sus llantas? Se le pregunta por el escáner al módulo de la carrocería (726, contesta
 * 72E) con lecturas UDS 22; no se escribe nada. La receta es la de Mazda en LiteDash (GPL-3.0, FactoryTires.kt), que viene
 * de OBDb (https://github.com/OBDb, CC BY-SA 4.0). Está confirmada en Mazda3 2019+, CX-30 y CX-50; en la CX-5 2019 es una
 * prueba. Al terminar, el escáner vuelve a hablarle al motor.
 */
final class Cx5Tires {
    private Cx5Tires() { }

    private static final int[] PRESSURE = {0xD922, 0xD923, 0xD924, 0xD925}, TEMP = {0xD926, 0xD927, 0xD928, 0xD929};
    static final String[] WHEELS = {"Delantera izquierda", "Delantera derecha", "Trasera izquierda", "Trasera derecha"};

    static volatile boolean requested;
    /** Lo último que se leyó, listo para mostrar; null = todavía nada. */
    static volatile String result;

    static void request() { result = null; requested = true; }

    /** En el hilo del escáner. */
    static void read(Elm elm) throws IOException {
        StringBuilder raw = new StringBuilder(), out = new StringBuilder();
        int answers = 0, values = 0;
        try {
            elm.cmd("ATSH726", 1500);
            elm.cmd("ATCRA72E", 1500);
            for (int i = 0; i < 4; i++) {
                String p = elm.cmd(String.format(Locale.US, "22%04X", PRESSURE[i]), 2000);
                String t = elm.cmd(String.format(Locale.US, "22%04X", TEMP[i]), 2000);
                raw.append(p.replaceAll("[\\r\\n]+", "/")).append(' ').append(t.replaceAll("[\\r\\n]+", "/")).append(' ');
                int a = value(p, PRESSURE[i]), b = value(t, TEMP[i]);
                if (a != -1) answers++;
                boolean ok = a > 0 && a < 0xFE;
                if (ok) values++;
                out.append(I18n.t(WHEELS[i])).append(": ").append(ok ? String.format(Locale.getDefault(), "%.0f psi", a / 5f) : "—")
                    .append(b > 0 && b < 0xFE ? " · " + (b - 50) + " °C" : "").append('\n');
            }
            // el resultado queda listo antes de volver al motor: si eso falla, no se pierde
            android.util.Log.i("Cx5Car", "llantas: " + raw);
            result = values > 0 ? out.toString().trim()
                : answers > 0 ? I18n.t("El módulo contesta, pero no tiene presiones. Prueba después de andar unos minutos.")
                : I18n.t("El carro no contestó. Puede que no tenga sensores o que use otros códigos.");
        } finally {
            // El motor otra vez, y comprobado: si el escáner no lo confirma, se reconecta desde cero. Si no, seguiría
            // hablándole al otro módulo y las alertas del motor quedarían calladas.
            if (!engine(elm) && !engine(elm)) {
                if (result == null) result = I18n.t("El escáner no volvió a leer el motor y se está reconectando. Inténtalo otra vez en un minuto.");
                throw new IOException("El escáner no volvió a leer el motor");
            }
        }
    }

    /** Dirección y filtro de fábrica. Algunos escáneres no aceptan ATCRA solo, pero sí ATAR. */
    private static boolean engine(Elm elm) throws IOException {
        boolean head = elm.cmd("ATSH7DF", 1500).contains("OK");
        return (elm.cmd("ATCRA", 1500).contains("OK") | elm.cmd("ATAR", 1500).contains("OK")) && head;
    }

    /** El byte que sigue a «62 D9 2x»; -1 = no contestó eso. */
    static int value(String reply, int did) {
        String k = String.format(Locale.US, "62%04X", did), s = reply.replaceAll("[^0-9A-F]", "");
        int i = s.indexOf(k);
        if (i < 0 || i + 8 > s.length()) return -1;
        try { return Integer.parseInt(s.substring(i + 6, i + 8), 16); } catch (NumberFormatException e) { return -1; }
    }
}
