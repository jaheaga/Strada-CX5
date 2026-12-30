package com.stradaos.launcher;

import android.content.SharedPreferences;
import android.os.SystemClock;

/**
 * Fork: las alertas del escáner ayudan, no interrumpen (pedido del dueño, 30 dic. 2026). De fábrica no suenan, y el aire de admisión y
 * la batería esperan hasta que el problema sea de verdad. Visto en el CX-5, sano y quieto: admisión de 59 a 61 °C con 24 a 27 °C afuera,
 * y 12,6 V en el escáner mientras la pantalla medía 13,2 V.
 */
final class ObdCalma {
    private ObdCalma() { }

    /**
     * Aire de admisión: quieto o en trancón el motor lo calienta y no es una falla. Se empieza a contar desde GOING km/h y por debajo de
     * JAM se empieza de nuevo; entre las dos sigue la cuenta, para que una curva no la borre. Andando, el aire nuevo saca en uno o dos
     * minutos el calor que quedó de una parada: si a los tres sigue alto, ya no era eso.
     */
    static final float GOING = 40, JAM = 20;
    static final long AIR_MS = 3 * 60000L;
    /**
     * Batería baja con el motor prendido: muchos carros, y el CX-5, dejan de cargar por ratos para gastar menos. Un alternador que no
     * carga no se recupera: la batería sigue bajando y pasa los dos límites.
     */
    static final long LOW_MS = 5 * 60000L, VERY_LOW_MS = 60000L;
    /** Sin revisar en este tiempo (escáner callado o desconectado), no se sabe qué pasó en medio y se empieza de nuevo. */
    private static final long GAP_MS = 30000L;

    private static long air, low, veryLow, airSeen, lowSeen;   // desde cuándo (elapsedRealtime); 0 = no está pasando

    /** Un solo interruptor para la voz y el pitido. Quien ya había escogido conserva lo suyo. */
    static boolean sound(SharedPreferences p) { return p.getBoolean("obd_voice", false); }

    /** true = la espera de este dato se lleva aquí. */
    static boolean own(Obd.Sensor s, int raw, boolean engineOn) { return s == Obd.INTAKE || lowVolt(s, raw) && engineOn; }

    private static boolean lowVolt(Obd.Sensor s, int raw) { return s == Obd.VOLT && raw != Obd.OK && s.value < 13; }

    /** El nivel que ya se puede avisar: «raw» o uno menor si falta esperar. */
    static int level(Obd.Sensor s, int raw, boolean engineOn) {
        long now = SystemClock.elapsedRealtime();
        if (s == Obd.INTAKE) {
            if (now - airSeen > GAP_MS) air = 0;
            airSeen = now;
            boolean known = Obd.SPEED.has() && now - Obd.SPEED.at < 10000;   // sin velocidad no se sabe si va andando
            if (raw == Obd.OK || !known || Obd.SPEED.value < JAM) air = 0;
            else if (air == 0 && Obd.SPEED.value >= GOING) air = now;
            return air != 0 && now - air >= AIR_MS ? raw : Obd.OK;
        }
        if (s != Obd.VOLT) return raw;
        if (now - lowSeen > GAP_MS) { low = 0; veryLow = 0; }
        lowSeen = now;
        boolean bad = engineOn && lowVolt(s, raw);
        if (!bad) low = 0; else if (low == 0) low = now;
        if (!bad || raw != Obd.CRIT) veryLow = 0; else if (veryLow == 0) veryLow = now;
        if (!bad) return raw;
        if (veryLow != 0 && now - veryLow >= VERY_LOW_MS) return Obd.CRIT;
        return now - low >= LOW_MS ? Obd.WARN : Obd.OK;
    }

    /** Desde cuándo pasa, para decirlo en la alerta. */
    static long from(Obd.Sensor s) { return s == Obd.INTAKE ? air : low; }
}
