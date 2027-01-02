package com.stradaos.launcher;

import android.content.Context;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Fork: la tarjeta de música con Android Auto o CarPlay por ZLINK (31 dic. 2026). ZLINK no dice qué canción suena; la sabe com.tw.bt,
 * pero solo la cuenta si se le pide, y se le pedía cada 90 s: al volver al inicio la tarjeta duraba casi un minuto en «Nada sonando».
 *
 * Ahora se le pide al volver al inicio y cuando ZLINK avisa que se conectó o que empezó a sonar: ya, a los 2 y a los 5 s, y no más.
 * Mientras no haya canción y algo suene, la tarjeta dice «Música del celular», sin inventar cuál. Lo que pone esta clase lleva su
 * propio origen: al desconectarse ZLINK solo se quita eso, nunca la canción que siga por Bluetooth.
 */
final class ZlinkSuena {
    private ZlinkSuena() { }

    static final String ACTION = "com.zjinnova.zlink", ORIGIN = "zlink";
    /** SURE: sin que ZLINK lo diga, más que una frase del mapa (como en TwSuena). QUIET: en pausa se sigue mostrando ese rato. */
    private static final long SURE = 20000, QUIET = 10 * 60 * 1000L, GAP = 5000, AGAIN = 10000, FRESH = 3000, HUSH = 12000, TOUCH = 15000, BREATH = 6000, NAP = 10 * 60 * 1000L;
    private static final int[] TRIES = {0, 2000, 5000};

    // ── pedir la canción ──

    private static final Handler ui = new Handler(Looper.getMainLooper());
    private static long askedAt = -AGAIN;
    private static int turn;
    private static boolean later;

    /** Una ronda de tres pedidos: sobran los que falten cuando la canción llega. Antes de 10 s no se empieza otra: queda una sola, aplazada. */
    static void ask(final Context c) {
        final long now = SystemClock.elapsedRealtime();
        if (!Tw.present || later) return;
        long w = wait(now, askedAt);
        if (w > 0) {
            later = true;
            final int mine = turn;
            ui.postDelayed(new Runnable() { public void run() { if (mine == turn) { later = false; ask(c); } } }, w);
            return;
        }
        if (Tw.lastAt > 0 && now - Tw.lastAt < FRESH) return;   // ya está llegando
        askedAt = now;
        final int mine = ++turn;
        for (final int ms : TRIES) ui.postDelayed(new Runnable() { public void run() {
            if (mine == turn && Tw.lastAt < now) Tw.ask(c);
        } }, ms);
    }

    /** Cuánto falta para poder empezar otra ronda. */
    static long wait(long now, long asked) { return Math.max(0, asked + AGAIN - now); }

    static void stop() { turn++; later = false; }

    // ── «Música del celular» ──

    private static long since, heardAt, lookedAt, hushAt, playAt, sleptAt;
    /** linked: hay un celular en ZLINK. said: ZLINK dijo que suena su música. */
    private static boolean linked, said, shown, playing, retell;
    private static int quiet;

    /** Lo que avisa ZLINK. true = hay que volver a pedir la canción. */
    static boolean said(String status, String phone) {
        if (status == null) return false;
        if (!linked && !"DISCONNECT".equals(status) && (phone != null && phone.length() > 0 || "CONNECTED".equals(status) || "MAIN_AUDIO_START".equals(status))) {
            linked = true;
            retell = true;   // si ya decía «Música del celular», que diga por dónde
        }
        if ("MAIN_AUDIO_START".equals(status)) { said = true; return true; }
        if ("MAIN_AUDIO_STOP".equals(status)) { said = false; since = 0; return false; }
        if ("DISCONNECT".equals(status)) { gone(); return true; }   // la música puede seguir por Bluetooth
        return "CONNECTED".equals(status);
    }

    private static void gone() { linked = said = false; retell = true; since = heardAt = 0; }

    /** Se apagó la pantalla: ZLINK puede irse sin avisar mientras la unidad duerme. Si duerme más de 10 min, se olvida. */
    static void asleep(long now) { stop(); said = false; since = 0; sleptAt = now; }
    static void awake(long now) { if (sleptAt > 0 && now - sleptAt > NAP) gone(); sleptAt = 0; }

    /**
     * Se tocó play o pausa con esto en la tarjeta: se le cree al dedo. Android tarda hasta 12 s en decir que la música se calló, y el
     * botón seguiría ofreciendo la pausa. Devuelve lo que hay que mostrar, o null.
     */
    static Integer tapped(long now) {
        if (!shown) return null;
        if (!playing) { playAt = now; hushAt = 0; return null; }   // si suena pronto, se cree
        playing = said = false;
        since = 0;
        hushAt = now;
        heardAt = Math.min(heardAt, now - BREATH);
        playAt = 0;
        return 0;
    }

    static NowPlaying.Track tapped() { Integer r = tapped(SystemClock.elapsedRealtime()); return r == null ? null : track(r); }

    static boolean linked() { return linked; }

    /**
     * Cada 2 s con el inicio a la vista. «card»: la tarjeta está vacía (0), con lo que puso esta clase (1) o con una canción de
     * verdad (2). «ready»: si algo suena, es el celular. Devuelve lo que hay que mostrar: 1 suena, 0 en pausa, -1 quitarlo, null nada nuevo.
     */
    static Integer tick(int card, boolean ready, boolean active, long now) {
        if (now - lookedAt > GAP) since = 0;   // con el inicio tapado no se miraba
        lookedAt = now;
        // en pausa, una frase del mapa no la da por sonando; un silencio corto entre dos canciones no es una pausa
        boolean was = shown && (playing || heardAt > 0 && now - heardAt < BREATH) || playAt > 0 && now - playAt < TOUCH;
        if (hushAt > 0 && now - hushAt < HUSH) active = false; else hushAt = 0;
        if (card != 1) shown = playing = false;   // la pantalla se pudo armar otra vez, vacía
        if (card == 2) { since = 0; return null; }
        if (!ready || !active) since = 0; else if (since == 0) since = now;
        boolean on = ready && active && (said || was || now - since >= SURE);
        if (on) { heardAt = now; quiet = 0; playAt = 0; }
        else if (playing && ready && ++quiet < 2) return null;   // entre dos canciones hay un instante callado
        if (on) { if (shown && playing && !retell) return null; shown = playing = true; retell = false; return 1; }
        if (!shown) return null;
        if (!ready || heardAt == 0 || now - heardAt > QUIET) { shown = playing = false; return -1; }
        if (!playing) return null;
        playing = said = false;
        return 0;
    }

    /** null = la tarjeta queda como está. */
    static NowPlaying.Track look(Context c, String origin) {
        if (!Tw.present) return null;
        try {
            AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            boolean ready = (linked || TwSource.isBt()) && !TwSource.radioOn() && !TwSuena.calling() && a.getMode() == AudioManager.MODE_NORMAL
                && (Main.SDK < 21 || !MediaWatcher.otherPlaying(Tw.PKG));
            Integer r = tick(origin == null ? 0 : ORIGIN.equals(origin) ? 1 : 2, ready, ready && a.isMusicActive(), SystemClock.elapsedRealtime());
            return r == null ? null : track(r);
        } catch (Throwable e) { return null; }
    }

    private static NowPlaying.Track track(int r) {
        NowPlaying.Track t = new NowPlaying.Track();
        t.origin = ORIGIN;
        t.playing = r == 1;
        t.artSet = true;
        if (r < 0) t.clear = true;
        else { t.title = I18n.t("Música del celular"); t.artist = ""; t.source = linked ? MediaWatcher.ZLINK_SRC : "Bluetooth"; }
        android.util.Log.i("ZlinkSuena", r < 0 ? "se quita" : r == 1 ? "suena sin canción" : "en pausa sin canción");
        return t;
    }

    static void cast(Context c, String action, Bundle x) {
        if (ACTION.equals(action) && x != null && said(x.getString("status"), x.getString("phoneMode"))) ask(c);
    }
}
