package com.stradaos.launcher;

import android.content.SharedPreferences;
import android.os.SystemClock;

/**
 * Fork: cuándo se hace la copia automática: poco después de cambiar un ajuste, y cada media hora si solo avanzó el kilometraje. Siempre con el
 * carro quieto, fuera del hilo de la pantalla y nunca prestado. Viene encendida; quien la había apagado la sigue teniendo apagada.
 */
final class CopiaTurno implements Runnable, SharedPreferences.OnSharedPreferenceChangeListener {
    static final String ON = "backup_auto", AT = "backup_auto_at", BAD = "backup_auto_bad";
    private static final long SOON = 8000, ODO = 30 * 60000L, WAIT = 15000, BLIND = 2 * 60000L;
    private final Main m;
    private long due;
    private static volatile boolean busy;
    private long looked, blind;                                     // desde cuándo no se sabe la velocidad

    CopiaTurno(Main m) { this.m = m; }

    static boolean on(SharedPreferences p) { return p.getBoolean(ON, true); }

    void start() {
        m.prefs.registerOnSharedPreferenceChangeListener(this);
        later(ODO / 60);                                   // un cambio de última hora pudo quedar sin copiar al apagar; si no hay nada nuevo, no escribe
    }

    void stop() { m.prefs.unregisterOnSharedPreferenceChangeListener(this); m.h.removeCallbacks(this); due = 0; }

    void later(long ms) {
        long t = SystemClock.uptimeMillis() + ms;
        if (due != 0 && due <= t) return;                  // ya hay una programada para antes
        due = t;
        m.h.removeCallbacks(this);
        m.h.postDelayed(this, ms);
    }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (key != null && CopiaDatos.type(key) != 0 && on(p)) later("odo_gps_m".equals(key) ? ODO : SOON);
    }

    @Override public void run() {
        due = 0;
        if (m.isFinishing() || !on(m.prefs) || Prestado.on(m) || !m.prefs.getBoolean("setup_done", false)) return;   // recién restablecida no hay nada que copiar; al terminar el préstamo la pantalla se arma otra vez y algo cambia
        if (busy || !quiet()) { later(WAIT); return; }
        now(null);
    }

    /** Quieto. Sin velocidad, como en un sótano, también vale si pasan dos minutos así y lo último que se supo no fue andando. */
    private boolean quiet() {
        float v = m.currentKmh();
        long now = SystemClock.elapsedRealtime();
        if (!Float.isNaN(v)) { blind = 0; return m.cx5Stopped(); }
        if (blind == 0 || now - looked > 4 * WAIT) blind = now;    // los dos minutos cuentan solo si se ha estado mirando
        looked = now;
        return now - blind >= BLIND && !(m.seenKmh >= 5) && !(Obd.SPEED.has() && Obd.SPEED.value >= 5);
    }

    /** then: en el hilo de la pantalla, al terminar. */
    void now(final Runnable then) {
        busy = true;
        new Thread(new Runnable() { public void run() {
            int n = 0;
            try { n = Backup.auto(m); } finally { busy = false; }
            if (!Prestado.on(m)) {
                SharedPreferences.Editor e = m.prefs.edit().putBoolean(BAD, n == 0);
                if (n > 0) e.putLong(AT, System.currentTimeMillis()).putBoolean("backup_fragile", Backup.autoFragile);
                e.apply();
            }
            m.h.post(new Runnable() { public void run() {
                if (m.isFinishing()) return;
                m.carLinks.copia.saved();
                if (then != null) then.run();
            } });
        } }, "copia").start();
    }
}
