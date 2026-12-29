package com.stradaos.launcher;

import android.os.SystemClock;

/** Fork: cuándo buscar una versión nueva. La búsqueda y el aviso siguen en Main. */
final class UpdTick implements Runnable {
    private final Main m;
    long updTried;

    UpdTick(Main m) { this.m = m; }

    /**
     * Fork: busca versiones nuevas una vez al día. El GPS tarda en fijar y el carro casi siempre arranca andando, así que
     * se mira cada 30 s mientras la pantalla está a la vista, y solo se busca con el carro detenido y sin nada abierto.
     */
    public void run() {
        m.h.removeCallbacks(this);
        m.h.postDelayed(this, 30000);
        if (Canal.PLAY || m.getPackageName().endsWith(".debug") || !m.prefs.getBoolean("auto_update", !Updates.fromFdroid(m))) return;
        if (System.currentTimeMillis() - m.prefs.getLong("upd_last", 0) <= 20L * 3600 * 1000) return;
        long now = SystemClock.elapsedRealtime();
        if (updTried > 0 && now - updTried < 30 * 60000L) return;      // sin internet: no insistir
        if (m.updBlocked() || Dlg.open > 0 || !m.hasWindowFocus() || !m.cx5Stopped()) return;
        updTried = now;
        m.checkNow();
    }
}
