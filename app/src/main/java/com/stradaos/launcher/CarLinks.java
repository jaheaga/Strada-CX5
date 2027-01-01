package com.stradaos.launcher;

/** Fork: lo que avisan el carro y la unidad Topway (puertas, reversa, fuente de sonido y emisora), mientras la pantalla exista. */
final class CarLinks {
    private final Main m;
    private Runnable twReverse, twSrc;   // cambió la reversa; cambió la fuente de sonido
    private Runnable cx5Doors;
    private Runnable profile;   // el VIN dijo qué carro es
    private NowPlaying.Listener twRadio;   // la emisora que informa la unidad

    private Runnable movil;      // se conectó o se fue el celular de StradaMobile

    private final CuidaLlamadas llamadas;
    final CopiaPage copia;         // la copia de seguridad: sus pantallas
    final CopiaTurno turno;        // y cuándo se hace la automática
    final MovilEstado estado;      // lo que se le cuenta a StradaMobile
    private final ViajeSeguro viaje;

    CarLinks(Main m) { this.m = m; llamadas = new CuidaLlamadas(m); estado = new MovilEstado(m); copia = new CopiaPage(m); turno = new CopiaTurno(m); viaje = new ViajeSeguro(m, estado.bye); }

    /** StradaAuto vuelve a estar a la vista. */
    void back() { ZlinkSuena.ask(m.getApplicationContext()); llamadas.now(); Movil.start(m); PrestadoPage.back(m); PrestadoPage.watch(m); }

    void start() {
        PhoneTab.offOnce(m.prefs);
        movil = new Runnable() { public void run() { if (m.isFinishing()) return; estado.look(); m.startOdo(); MovilPage.changed(m); } };
        Movil.onChange = movil;
        Movil.screen = m;
        estado.start();
        turno.start();
        viaje.start();
        llamadas.start();
        m.celularBt.start();
        MazdaCar.start(m);   // fork: datos del carro por la caja CAN
        cx5Doors = new Runnable() { public void run() { CarAlerts.check(m, m.prefs, m.currentKmh()); m.carCardData.aaCx5Paint(); } };
        MazdaCar.onDoors = cx5Doors;
        profile = new Runnable() { public void run() {
            if (CarProfile.has(m, CarProfile.CAN)) MazdaCar.start(m); else MazdaCar.forget();
            if (!m.isFinishing()) m.carInfo.profileChanged();
        } };
        CarProfile.onChange = profile;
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
        m.celularBt.stop();
        m.botonCelular.stop();
        estado.stop();
        turno.stop();
        viaje.stop();
        if (Movil.onChange == movil) { Movil.onChange = null; Movil.screen = null; }
        if (TwSource.onReverse == twReverse) TwSource.onReverse = null;
        if (CarProfile.onChange == profile) CarProfile.onChange = null;
        if (TwSource.onSource == twSrc) TwSource.onSource = null;
        if (Main.SDK >= 21 && MediaWatcher.onApp == twSrc) MediaWatcher.onApp = null;
        if (TwRadio.listener == twRadio) TwRadio.listener = null;
        if (MazdaCar.onDoors == cx5Doors || MazdaCar.onDoors == null) { MazdaCar.onDoors = null; CarAlerts.stop(); }   // si ya hay otra pantalla, es de ella
    }
}
