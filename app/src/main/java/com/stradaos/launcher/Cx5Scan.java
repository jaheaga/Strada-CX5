package com.stradaos.launcher;

import android.content.Context;
import android.os.SystemClock;
import java.io.IOException;

/** Una sola lectura manual a la vez. Cada petición conserva su propio resultado y su plazo. */
final class Cx5Scan {
    private static Cx5Scan active;
    final boolean tires;
    private final long until;
    private boolean claimed;
    volatile boolean moving, cancelled, finished;
    volatile String result;

    Cx5Scan(boolean tires) {
        this.tires = tires;
        until = SystemClock.elapsedRealtime() + (tires ? 45000 : 180000);
    }

    static synchronized Cx5Scan request(boolean tires) {
        if (active != null && (active.claimed || !active.expired())) return null;
        return active = new Cx5Scan(tires);
    }

    boolean expired() { return cancelled || SystemClock.elapsedRealtime() >= until; }
    boolean stop() { return moving || expired(); }

    void cancel() {
        synchronized (Cx5Scan.class) {
            cancelled = true;
            if (active == this && !claimed) active = null;
        }
    }

    /** El hilo del escáner termina de volver al motor antes de aceptar otra petición. */
    static void poll(Context c, Elm elm) throws IOException {
        Cx5Scan job;
        synchronized (Cx5Scan.class) {
            job = active;
            if (job == null || job.claimed) return;
            job.claimed = true;
        }
        try {
            if (job.stop()) return;
            if (job.tires) Cx5Tires.read(elm, job);
            else CarFaults.read(c, elm, job);
        } finally {
            synchronized (Cx5Scan.class) {
                if (job.expired()) job.result = null;
                job.finished = true;
                active = null;
            }
        }
    }
}
