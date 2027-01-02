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
    private Thread by;              // el hilo del escáner que la tomó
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
            // solo pregunta el hilo de ahora: si la tomó otro, ese se quedó colgado y ya lo reemplazaron
            if (job != null && job.claimed && job.by != Thread.currentThread()) active = null;
            if (job == null || job.claimed) return;
            job.claimed = true;
            job.by = Thread.currentThread();
        }
        try {
            // desde que se pidió, el escáner pudo volver a conectarse en otro carro
            if (!CarProfile.has(c, CarProfile.MODULES)) job.cancelled = true;
            if (job.stop()) return;
            if (job.tires) MazdaTires.read(elm, job);
            else CarFaults.read(c, elm, job);
        } finally {
            synchronized (CarScan.class) {
                if (job.expired()) job.result = null;
                job.finished = true;
                if (active == job) active = null;      // el que estaba colgado puede volver tarde: la de ahora no es suya
            }
        }
    }

    /** Dirección y filtro de fábrica. Algunos escáneres no aceptan ATCRA solo, pero sí ATAR. */
    static boolean engine(Elm elm) throws IOException {
        boolean head = elm.cmd("ATSH7DF", 1500).contains("OK");
        return (elm.cmd("ATCRA", 1500).contains("OK") | elm.cmd("ATAR", 1500).contains("OK")) && head;
    }
}
