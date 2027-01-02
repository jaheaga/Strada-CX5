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
    private static long rodeAt, rode;          // último instante andando; tiempo desde el último «add» o desde la última parada larga
    private static double rodeM;               // lo mismo, en metros
    private static boolean split;              // hubo una parada de más de NEW: lo de antes de ella es otro viaje
    private static final Object RODE = new Object();   // llega desde el hilo del escáner

    /** Una velocidad del escáner y cuándo la dio (elapsedRealtime). */
    static void speed(float kmh, long at) {
        if (!(kmh > 0)) return;
        synchronized (RODE) {
            long d = rodeAt > 0 ? at - rodeAt : 0;
            if (d >= NEW) { split = true; rode = 0; rodeM = 0; }
            else if (d > 0 && d <= STOP) { rode += d; if (d <= 15000) rodeM += kmh / 3.6 * d / 1000; }
            rodeAt = at;
        }
    }

    static void add(SharedPreferences p, float meters) {
        load(p);
        long now = SystemClock.elapsedRealtime(), measured, still;
        double after;
        boolean other, cold = movedAt == Long.MIN_VALUE;     // recién encendida, y lo último que anduvo fue hace más de NEW o no se sabe cuándo
        synchronized (RODE) {
            measured = rode; after = rodeM; other = split; still = now - rodeAt;
            rode = 0; rodeM = 0; split = false;
        }
        long gap = movedAt == Long.MIN_VALUE ? 0 : now - movedAt, before = ms;
        boolean fresh = false;
        // si el GPS siguió contando, el que faltó fue el escáner, no el carro: no hubo parada.
        // Límite conocido: con el escáner callado, lo que el GPS se mueve solo estando quieto también cuenta, y una parada larga de verdad
        // puede no empezar otro viaje
        if (other && gap >= NEW - 60000) {   // solo lo andado después de esa parada; lo de antes, a su viaje
            float old = (float) Math.max(0, meters - after);
            if (old > 0) { Prestado.rode(old, 0, false); if (!Prestado.on()) MovilViajes.late(old); }
            meters -= old;
            m = 0; ms = Math.min(measured, gap); before = 0; fresh = true;
        }
        else if (gap >= NEW && (measured == 0 || still >= NEW)) { m = 0; ms = 0; before = 0; fresh = true; }
        else if (gap <= STOP) ms += gap;
        else if (measured > 0) ms += Math.min(measured, gap);
        else if (moving(meters, gap)) ms += gap;   // sin escáner
        movedAt = now;
        m += meters;
        // para la tarjeta da igual: ya empieza en cero. Para lo que se guarda, es otro viaje
        Prestado.rode(meters, ms - before, fresh || cold);
        if (!Prestado.on()) MovilViajes.rode(meters, ms - before, fresh || cold, MovilConexion.connected(), System.currentTimeMillis());
        if (now - savedAt < 20000) return;
        savedAt = now;
        p.edit().putFloat("car_trip_m", (float) m).putLong("car_trip_ms", ms).putLong("car_trip_at", System.currentTimeMillis()).apply();
    }

    /** Se apaga el carro: lo de los últimos segundos, sin esperar. La hora es la de lo último que anduvo, no la de ahora. */
    static void save(SharedPreferences p) {
        SharedPreferences.Editor e = p.edit();
        if (movedAt != Long.MIN_VALUE)
            e.putFloat("car_trip_m", (float) m).putLong("car_trip_ms", ms).putLong("car_trip_at", System.currentTimeMillis() - (SystemClock.elapsedRealtime() - movedAt));
        e.commit();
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

    /** Empieza de cero: el viaje de antes no es de quien toma el carro. */
    static void reset(SharedPreferences p) {
        loaded = true;
        m = 0; ms = 0; movedAt = Long.MIN_VALUE; savedAt = 0;
        synchronized (RODE) { rode = 0; rodeM = 0; rodeAt = 0; split = false; }
        p.edit().remove("car_trip_m").remove("car_trip_ms").remove("car_trip_at").apply();
    }

    static boolean fresh() { return movedAt != Long.MIN_VALUE && SystemClock.elapsedRealtime() - movedAt < NEW; }

    static float km() { return fresh() ? (float) (m / 1000) : 0; }
    static int minutes() { return (int) (ms / 60000); }
}
