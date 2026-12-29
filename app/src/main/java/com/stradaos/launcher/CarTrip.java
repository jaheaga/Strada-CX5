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

    /**
     * Con otra app delante los kilómetros llegan de una sola vez al volver, y de la distancia no se sabe cuánto fue andar y cuánto
     * esperar: 1,1 km en 4 min es un trancón, y también una parada con un arranque rápido. Por eso el tiempo se va sumando con cada
     * velocidad del escáner, que sigue llegando, y con la misma regla de siempre: lo parado cuenta si no pasa de STOP.
     */
    private static long rodeAt, rode;
    private static final Object RODE = new Object();   // llega desde el hilo del escáner

    /** Una velocidad del escáner y cuándo la dio (elapsedRealtime). */
    static void speed(float kmh, long at) {
        if (!(kmh > 0)) return;
        synchronized (RODE) {
            if (rodeAt > 0 && at > rodeAt && at - rodeAt <= STOP) rode += at - rodeAt;
            rodeAt = at;
        }
    }

    static void add(SharedPreferences p, float meters) {
        load(p);
        long now = SystemClock.elapsedRealtime(), measured;
        synchronized (RODE) { measured = rode; rode = 0; }
        long gap = movedAt == Long.MIN_VALUE ? 0 : now - movedAt;
        // más de media hora con otra app delante no es otro viaje si el escáner lo vio andar
        if (gap - Math.min(measured, gap) >= NEW) { m = 0; ms = 0; movedAt = Long.MIN_VALUE; }
        else if (gap <= STOP) ms += gap;
        else if (measured > 0) ms += Math.min(measured, gap);
        else if (moving(meters, gap)) ms += gap;   // sin escáner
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
