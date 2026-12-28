package com.stradaos.launcher;

import android.os.SystemClock;

import java.io.IOException;

/**
 * Fork: temperatura del aceite de la caja automática del CX-5. Es un dato propio de Mazda: se le pide por el escáner al módulo de la
 * caja (7E1) con una lectura UDS 22, una vez por minuto; no se escribe nada. Contestó el 8 dic. 2026 («04 D4» = 77 °C con el motor
 * a 89 °C). La cuenta, entre 16, es la más creíble pero falta confirmarla: por eso se muestra y no da alertas.
 */
final class Cx5Gearbox {
    private Cx5Gearbox() { }

    private static final int DID = 0x1E1C;
    private static final long EVERY = 60000;
    private static volatile float temp = Float.NaN;
    private static volatile long at;
    private static long askedAt;
    private static int silent;
    private static Elm last;

    /** °C, o NaN si no hay un dato de los últimos minutos. */
    static float celsius() { return at > 0 && SystemClock.elapsedRealtime() - at < 3 * EVERY ? temp : Float.NaN; }

    /** En el hilo del escáner, en cada vuelta con el motor contestando. Si no responde tres veces, no se insiste hasta reconectar. */
    static void poll(Elm elm) throws IOException {
        long now = SystemClock.elapsedRealtime();
        if (elm != last) { last = elm; silent = 0; askedAt = 0; }
        if (silent >= 3 || askedAt > 0 && now - askedAt < EVERY) return;
        askedAt = now;
        try {
            if (!elm.cmd("ATSH7E1", 1500).contains("OK")) { silent = 3; return; }
            String r = elm.cmd("221E1C", 2000);
            int a = Cx5Tires.value(r, DID, 0), b = Cx5Tires.value(r, DID, 1);
            float c = (a * 256 + b) / 16f;
            if (a < 0 || b < 0 || c < 1 || c > 180) { silent++; return; }
            silent = 0;
            temp = c;
            at = now;
        } finally {
            // de vuelta al motor, y comprobado: si no, sus alertas quedarían calladas
            if (!elm.cmd("ATSH7DF", 1500).contains("OK") && !elm.cmd("ATSH7DF", 1500).contains("OK")) throw new IOException("El escáner no volvió a leer el motor");
        }
    }
}
