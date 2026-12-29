package com.stradaos.launcher;

import java.io.IOException;
import java.util.Locale;

/**
 * Fork: ¿el carro sabe la presión de sus llantas? Se le pregunta por el escáner al módulo de la carrocería (726, contesta
 * 72E) con lecturas UDS 22; no se escribe nada. La receta es la de Mazda en LiteDash (GPL-3.0, FactoryTires.kt), que viene
 * de OBDb (https://github.com/OBDb, CC BY-SA 4.0). Está confirmada en Mazda3 2019+, CX-30 y CX-50; en la CX-5 2019 es una
 * prueba. Al terminar, el escáner vuelve a hablarle al motor.
 */
final class MazdaTires {
    private MazdaTires() { }

    private static final int[] PRESSURE = {0xD922, 0xD923, 0xD924, 0xD925}, TEMP = {0xD926, 0xD927, 0xD928, 0xD929};
    /** Delantera izquierda, delantera derecha, trasera izquierda, trasera derecha. */
    private static final int[] PRESSURE2 = {0x2A06, 0x2A08, 0x2A05, 0x2A07};
    static final String[] WHEELS = {"Delantera izquierda", "Delantera derecha", "Trasera izquierda", "Trasera derecha"};

    /** En el hilo del escáner. */
    static void read(Elm elm, CarScan job) throws IOException {
        StringBuilder raw = new StringBuilder(), out = new StringBuilder();
        int answers = 0, values = 0;
        try {
            if (!elm.cmd("ATSH726", 1500).contains("OK") || !elm.cmd("ATCRA72E", 1500).contains("OK")) {
                job.result = I18n.t("El escáner no terminó de responder. Inténtalo otra vez.");
                return;
            }
            for (int i = 0; i < 4; i++) {
                if (job.stop()) return;
                String p = elm.cmd(String.format(Locale.US, "22%04X", PRESSURE[i]), 2000);
                if (job.stop()) return;
                String t = elm.cmd(String.format(Locale.US, "22%04X", TEMP[i]), 2000);
                raw.append(p.replaceAll("[\\r\\n]+", "/")).append(' ').append(t.replaceAll("[\\r\\n]+", "/")).append(' ');
                int a = value(p, PRESSURE[i]), b = value(t, TEMP[i]);
                if (a != -1) answers++;
                boolean ok = a > 0 && a < 0xFE;
                if (ok) values++;
                out.append(I18n.t(WHEELS[i])).append(": ").append(ok ? String.format(Locale.getDefault(), "%.0f psi", a / 5f) : "—")
                    .append(b > 0 && b < 0xFE ? " · " + (b - 50) + " °C" : "").append('\n');
            }
            // Segundo grupo de códigos de la CX-5 en OBDb, en otro módulo. En esta CX-5 2019 el primero contestó «7F 22 31»: no
            // tiene ese dato (27 dic. 2026).
            if (job.stop()) return;
            if (values == 0) {
                if (!elm.cmd("ATSH720", 1500).contains("OK") || !elm.cmd("ATCRA728", 1500).contains("OK")) {
                    job.result = I18n.t("El escáner no terminó de responder. Inténtalo otra vez.");
                    return;
                }
                StringBuilder o2 = new StringBuilder();
                if (job.stop()) return;
                String all = elm.cmd("22C901", 2000);
                raw.append("| 720: ").append(all.replaceAll("[\\r\\n]+", "/")).append(' ');
                for (int i = 0; i < 4; i++) {
                    if (job.stop()) return;
                    int a = value(all, 0xC901, i);
                    float psi = a / 5f;
                    if (a <= 0 || a >= 0xFE) {
                        String p = elm.cmd(String.format(Locale.US, "22%04X", PRESSURE2[i]), 2000);
                        raw.append(p.replaceAll("[\\r\\n]+", "/")).append(' ');
                        a = value(p, PRESSURE2[i]);
                        psi = a * 0.01373f * 14.5038f;   // viene en bares
                    }
                    if (a != -1) answers++;
                    boolean ok = a > 0 && a < 0xFE;
                    if (ok) values++;
                    o2.append(I18n.t(WHEELS[i])).append(": ").append(ok ? String.format(Locale.getDefault(), "%.0f psi", psi) : "—").append('\n');
                }
                if (values > 0) out = o2;
            }
            // el resultado queda listo antes de volver al motor: si eso falla, no se pierde
            android.util.Log.i("Cx5Car", "llantas: " + raw);
            job.result = values > 0 ? out.toString().trim()
                : answers > 0 ? I18n.t("El módulo contesta, pero no tiene presiones. Si ya anduviste varios minutos, lo más probable es que no traiga sensores.")
                : raw.indexOf("7F22") >= 0 ? I18n.t("El carro contestó que no tiene ese dato. Lo más probable es que no traiga sensores de presión.")
                : I18n.t("El carro no contestó. Puede que no tenga sensores o que use otros códigos.");
        } finally {
            // El motor otra vez, y comprobado: si el escáner no lo confirma, se reconecta desde cero. Si no, seguiría
            // hablándole al otro módulo y las alertas del motor quedarían calladas.
            if (!engine(elm) && !engine(elm)) {
                if (job.result == null) job.result = I18n.t("El escáner no volvió a leer el motor y se está reconectando. Inténtalo otra vez en un minuto.");
                throw new IOException("El escáner no volvió a leer el motor");
            }
        }
    }

    /** Dirección y filtro de fábrica. Algunos escáneres no aceptan ATCRA solo, pero sí ATAR. */
    static boolean engine(Elm elm) throws IOException {
        boolean head = elm.cmd("ATSH7DF", 1500).contains("OK");
        return (elm.cmd("ATCRA", 1500).contains("OK") | elm.cmd("ATAR", 1500).contains("OK")) && head;
    }

    /** El byte que sigue a «62 D9 2x»; -1 = no contestó eso. */
    static int value(String reply, int did) { return value(reply, did, 0); }

    /** El byte número «n» (desde 0) después del código. */
    static int value(String reply, int did, int n) {
        String s = CarReply.payload(reply);
        int at = 6 + 2 * n;
        if (s == null || !s.startsWith(String.format(Locale.US, "62%04X", did)) || at + 2 > s.length()) return -1;
        try { return Integer.parseInt(s.substring(at, at + 2), 16); } catch (NumberFormatException e) { return -1; }
    }
}
