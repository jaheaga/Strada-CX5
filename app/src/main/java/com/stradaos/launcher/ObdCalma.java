package com.stradaos.launcher;

import android.content.SharedPreferences;
import android.os.SystemClock;

/**
 * Fork: las alertas del escáner ayudan, no interrumpen (pedido del dueño, 30 dic. 2026). De fábrica no suenan, y la
 * batería espera hasta que el problema sea de verdad: el CX-5 sano marcó 12,6 V en el escáner mientras la pantalla medía 13,2 V.
 */
final class ObdCalma {
    private ObdCalma() { }

    /**
     * Batería baja con el motor prendido: muchos carros, y el CX-5, dejan de cargar por ratos para gastar menos. Un alternador que no
     * carga no se recupera: la batería sigue bajando y pasa los dos límites.
     */
    static final long LOW_MS = 5 * 60000L, VERY_LOW_MS = 60000L;
    /** Sin revisar en este tiempo (escáner callado o desconectado), no se sabe qué pasó en medio y se empieza de nuevo. */
    private static final long GAP_MS = 30000L;

    private static long low, veryLow, lowSeen;   // desde cuándo (elapsedRealtime); 0 = no está pasando

    /** Un solo interruptor para la voz y el pitido. Quien ya había escogido conserva lo suyo. */
    static boolean sound(SharedPreferences p) { return p.getBoolean("obd_voice", false); }

    /** true = la espera de este dato se lleva aquí. */
    static boolean own(Obd.Sensor s, int raw, boolean engineOn) { return lowVolt(s, raw) && engineOn; }

    private static boolean lowVolt(Obd.Sensor s, int raw) { return s == Obd.VOLT && raw != Obd.OK && s.value < 13; }

    /** El nivel que ya se puede avisar: «raw» o uno menor si falta esperar. */
    static int level(Obd.Sensor s, int raw, boolean engineOn) {
        if (s != Obd.VOLT) return raw;
        long now = SystemClock.elapsedRealtime();
        if (now - lowSeen > GAP_MS) { low = 0; veryLow = 0; }
        lowSeen = now;
        boolean bad = engineOn && lowVolt(s, raw);
        if (!bad) low = 0; else if (low == 0) low = now;
        if (!bad || raw != Obd.CRIT) veryLow = 0; else if (veryLow == 0) veryLow = now;
        if (!bad) return raw;
        if (veryLow != 0 && now - veryLow >= VERY_LOW_MS) return Obd.CRIT;
        return now - low >= LOW_MS ? Obd.WARN : Obd.OK;
    }

    /** Desde cuándo está baja, para decirlo en la alerta. */
    static long from() { return low; }
}
