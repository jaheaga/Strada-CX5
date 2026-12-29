package com.stradaos.launcher;

import android.content.SharedPreferences;
import android.os.SystemClock;

/**
 * Fork: los kilómetros y el tiempo del viaje de ahora, para la tarjeta del carro. Suma lo mismo que el kilometraje (escáner o GPS),
 * así que también cuenta con otra app encima. Más de media hora sin moverse es otro viaje, aunque la pantalla solo haya dormido.
 */
final class CarTrip {
    private CarTrip() { }

    private static final long NEW = 30 * 60000L, STOP = 3 * 60000L;   // una parada más larga que STOP no suma tiempo
    /** Con otra app delante, el escáner entrega el tramo de una sola vez: si dio para ir a esta velocidad (km/h), el carro andaba. */
    private static final float MOVING = 20, IMPOSSIBLE = 250;
    private static double m;
    private static long ms, movedAt = Long.MIN_VALUE, savedAt;   // Puede ser negativo tras reiniciar.
    private static boolean loaded;

    static void add(SharedPreferences p, float meters) {
        load(p);
        long now = SystemClock.elapsedRealtime();
        if (!fresh()) { m = 0; ms = 0; movedAt = Long.MIN_VALUE; }
        if (movedAt != Long.MIN_VALUE && (now - movedAt <= STOP || moving(meters, now - movedAt))) ms += now - movedAt;
        movedAt = now;
        m += meters;
        if (now - savedAt < 20000) return;
        savedAt = now;
        p.edit().putFloat("car_trip_m", (float) m).putLong("car_trip_ms", ms).putLong("car_trip_at", System.currentTimeMillis()).apply();
    }

    private static boolean moving(float meters, long gap) {
        float kmh = meters * 3600f / gap;
        return kmh >= MOVING && kmh <= IMPOSSIBLE;
    }

    /** Si Android cerró la app a mitad de viaje, sigue desde donde iba. */
    static void load(SharedPreferences p) {
        if (loaded) return;
        loaded = true;
        long ago = System.currentTimeMillis() - p.getLong("car_trip_at", 0);
        if (ago < 0 || ago >= NEW) return;   // negativo: la fecha de la pantalla está mal y no se sabe de cuándo es
        m = p.getFloat("car_trip_m", 0);
        ms = p.getLong("car_trip_ms", 0);
        movedAt = SystemClock.elapsedRealtime() - ago;
    }

    static boolean fresh() { return movedAt != Long.MIN_VALUE && SystemClock.elapsedRealtime() - movedAt < NEW; }

    static float km() { return fresh() ? (float) (m / 1000) : 0; }
    static int minutes() { return (int) (ms / 60000); }
}
