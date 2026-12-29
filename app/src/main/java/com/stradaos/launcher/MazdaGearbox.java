package com.stradaos.launcher;

import android.content.Context;
import android.os.SystemClock;

import java.io.IOException;

/**
 * Fork: temperatura del aceite de la caja automática del CX-5. Es un dato propio de Mazda: se le pide por el escáner al módulo de la
 * caja (7E1) con una lectura UDS 22, una vez por minuto; no se escribe nada. Contestó el 8 dic. 2026 («04 D4» = 77 °C con el motor
 * a 89 °C). La cuenta, entre 16, es la más creíble pero falta confirmarla: por eso se muestra y no da alertas.
 */
final class MazdaGearbox {
    private MazdaGearbox() { }

    private static final int DID = 0x1E1C;
    /** La primera pregunta espera: un corte en los primeros 90 s haría que Obd le echara la culpa a la lectura agrupada. */
    private static final long EVERY = 60000, FIRST = 100000;
    private static volatile float temp = Float.NaN;
    private static volatile long at;
    private static long nextAt;
    private static int silent;
    private static Elm last;
    /** Quedó a medias: el escáner se cortó en plena pregunta. No se vuelve a intentar mientras la app siga abierta. */
    private static boolean broke;

    /** °C, o NaN si no hay un dato de los últimos minutos. */
    static float celsius() { return at > 0 && SystemClock.elapsedRealtime() - at < 3 * EVERY ? temp : Float.NaN; }

    /** En el hilo del escáner, en cada vuelta con el motor contestando. Si no responde tres veces, no se insiste hasta reconectar. */
    static void poll(Context c, Elm elm) throws IOException {
        long now = SystemClock.elapsedRealtime();
        if (elm != last) { last = elm; silent = 0; nextAt = now + FIRST; }
        if (broke || silent >= 3 || now < nextAt) return;
        nextAt = now + EVERY;
        if (!CarProfile.has(c, CarProfile.GEARBOX)) return;
        broke = true;
        String h = elm.cmd("ATSH7E1", 1500);
        boolean moved = h.contains("OK");
        if (moved) {
            String r = elm.cmd("221E1C", 2000);
            int a = CarReply.value(r, DID, 0), b = CarReply.value(r, DID, 1);
            float v = (a * 256 + b) / 16f;
            if (a < 0 || b < 0 || v < 1 || v > 180) silent++;
            else { silent = 0; temp = v; at = now; }
        } else silent++;
        // de vuelta al motor. Si aceptó salir, tiene que confirmar que volvió: si no, las alertas del motor quedarían calladas
        boolean back = elm.cmd("ATSH7DF", 1500).contains("OK") || elm.cmd("ATSH7DF", 1500).contains("OK");
        if (!back && (moved || !h.contains("?"))) throw new IOException("El escáner no volvió a leer el motor");
        broke = false;
        if (!back) silent = 3;   // no entiende la orden: la cabecera nunca cambió
    }
}
