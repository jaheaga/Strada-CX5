package com.stradaos.launcher;

/** Fork: lo que avisan el carro y la unidad Topway (puertas, reversa, fuente de sonido y emisora), mientras la pantalla exista. */
final class CarLinks {
    private final Main m;
    private Runnable twReverse, twSrc;   // cambió la reversa; cambió la fuente de sonido
    private Runnable cx5Doors;
    private NowPlaying.Listener twRadio;   // la emisora que informa la unidad

    private final CuidaLlamadas llamadas;

    CarLinks(Main m) { this.m = m; llamadas = new CuidaLlamadas(m); }

    /** StradaAuto vuelve a estar a la vista. */
    void back() { llamadas.now(); }

    void start() {
        llamadas.start();
        Cx5Car.start(m);   // fork: datos del carro por la caja CAN
        cx5Doors = new Runnable() { public void run() { Cx5Alerts.check(m, m.prefs, m.currentKmh()); m.cx5Card.aaCx5Paint(); } };
        Cx5Car.onDoors = cx5Doors;
        twReverse = new Runnable() { public void run() { m.winLater(TwSource.reverse() ? 0 : 400); } };
        TwSource.onReverse = twReverse;
        twSrc = new Runnable() { public void run() { if (m.isFinishing()) return; m.sourcePicker.aaSrcLook(); m.playIconLook(); } };
        TwSource.onSource = twSrc;
        if (Main.SDK >= 21) MediaWatcher.onApp = twSrc;
        twRadio = new NowPlaying.Listener() { public void onTrack(NowPlaying.Track t) { if (!m.isFinishing()) m.trackLook(t); } };
        TwRadio.ctx = m.getApplicationContext();
        TwRadio.listener = twRadio;
        m.h.post(new Runnable() { public void run() { if (!m.isFinishing()) TwRadio.source(); } });   // si la pantalla se rehízo con la radio puesta
    }

    void stop() {
        llamadas.stop();
        if (TwSource.onReverse == twReverse) TwSource.onReverse = null;
        if (TwSource.onSource == twSrc) TwSource.onSource = null;
        if (Main.SDK >= 21 && MediaWatcher.onApp == twSrc) MediaWatcher.onApp = null;
        if (TwRadio.listener == twRadio) TwRadio.listener = null;
        if (Cx5Car.onDoors == cx5Doors) { Cx5Car.onDoors = null; Cx5Alerts.stop(); }   // si ya hay otra pantalla, es de ella
    }
}
