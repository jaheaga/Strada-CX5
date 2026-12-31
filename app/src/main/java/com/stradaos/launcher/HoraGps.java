package com.stradaos.launcher;

import android.location.Location;
import android.os.SystemClock;
import android.util.Log;

/**
 * Fork: cuándo midió el GPS una posición, no cuándo llegó. Al despertar, Android puede entregar de golpe posiciones de antes de dormir,
 * y con la hora de llegada parecerían de ahora. Solo se usa para saber la reversa (ver ReversaSabida). Ante la duda, 0: no se sabe,
 * y no se reemplaza por la hora de llegada.
 */
final class HoraGps {
    private HoraGps() { }

    private static final long EVERY = 60000;
    private static volatile long at;
    private static long loggedAt = -EVERY;

    /** Cuándo se midió la última, en el reloj de SystemClock.elapsedRealtime; 0 = no se sabe. */
    static long at() { return at; }

    static void fix(Location l) {
        long now = SystemClock.elapsedRealtime(), nanos = Main.SDK >= 17 ? l.getElapsedRealtimeNanos() : 0;
        at = measured(nanos, now);
        if (now - loggedAt < EVERY) return;
        loggedAt = now;   // para ver qué entrega cada unidad; sin la posición
        Log.i("HoraGps", nanos <= 0 ? "no trae hora de medida" : "medida hace " + (now - nanos / 1000000) + " ms");
    }

    /** Una hora que falta o que todavía no ha pasado no sirve. La fija, la vieja o la de otro reloj las descarta ReversaSabida. */
    static long measured(long nanos, long now) {
        long ms = nanos / 1000000;
        return ms <= 0 || ms > now ? 0 : ms;
    }
}
