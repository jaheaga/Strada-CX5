package com.stradaos.launcher;

import android.content.Context;
import android.os.SystemClock;
import java.io.IOException;

/** Una sola lectura manual a la vez. Cada petición conserva su propio resultado y su plazo. */
final class CarScan {
    private static CarScan active;
    final boolean tires;
    private final long until;
    private boolean claimed;
    volatile boolean moving, cancelled, finished;
    volatile String result;

    CarScan(boolean tires) {
        this.tires = tires;
        until = SystemClock.elapsedRealtime() + (tires ? 45000 : 180000);
    }

    static synchronized CarScan request(boolean tires) {
        if (active != null && (active.claimed || !active.expired())) return null;
        return active = new CarScan(tires);
    }

    boolean expired() { return cancelled || SystemClock.elapsedRealtime() >= until; }
    boolean stop() { return moving || expired(); }

    void cancel() {
        synchronized (CarScan.class) {
            cancelled = true;
            if (active == this && !claimed) active = null;
        }
    }

    /** El hilo del escáner termina de volver al motor antes de aceptar otra petición. */
    static void poll(Context c, Elm elm) throws IOException {
        CarScan job;
        synchronized (CarScan.class) {
            job = active;
            if (job == null || job.claimed) return;
            job.claimed = true;
        }
        try {
            if (job.stop()) return;
            if (job.tires) MazdaTires.read(elm, job);
            else CarFaults.read(c, elm, job);
        } finally {
            synchronized (CarScan.class) {
                if (job.expired()) job.result = null;
                job.finished = true;
                active = null;
            }
        }
    }
}
