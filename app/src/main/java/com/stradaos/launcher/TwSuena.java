package com.stradaos.launcher;

import android.content.Context;
import android.media.AudioManager;
import android.os.SystemClock;

/**
 * Fork: si la música del celular suena de verdad, cuando com.tw.bt dice «pausa» y no es cierto (TS10S, 29 dic. 2026). Pasa de dos
 * formas: su sesión se queda en pausa mientras el tiempo de la canción sigue llegando, o, tras un dictado por voz, deja también de
 * mandar el tiempo aunque el audio siga.
 *
 * Lo primero lo dice el tiempo, si avanza después de la supuesta pausa. Para lo segundo se le pregunta a Android si hay música
 * sonando. Medido en el carro: sonando, siempre «sí»; en pausa, «no», pero tarda hasta 8 s en decirlo. Como la voz del mapa u otra
 * app también la hacen sonar, solo vale con el celular como fuente, sin llamada, sin otra app sonando y si se mantiene un rato.
 */
final class TwSuena {
    private TwSuena() { }

    private static final long MOVES = 3000, SURE = 10000, TAP = 15000, GAP = 5000;
    private static long movedAt, pausedAt, tapAt, since, lookedAt;
    private static int quiet;
    private static boolean on, news;

    /** Avanzó el tiempo de la canción: eso sí es seguro. */
    static void moved(long now) { movedAt = now; since = 0; on = false; }

    /** Se tocó la pausa en la tarjeta: se le cree al dedo mientras el audio termina de callarse. */
    static void tapped(long now) { tapAt = now; since = 0; if (on) { on = false; news = true; } }

    /** Se desconectó el celular. */
    static void gone() { movedAt = pausedAt = since = 0; on = news = false; }

    /** Suena aunque com.tw.bt diga que no y ya no mande el tiempo. */
    static boolean on() { return on; }

    /** La sesión de com.tw.bt dice algo. true = dice «pausa» y no es verdad. */
    static boolean lies(boolean playing, long now) {
        if (playing) { pausedAt = 0; return false; }
        if (pausedAt == 0) pausedAt = now;
        // recién pausada, el último segundo puede llegar después
        return on || movedAt > pausedAt + 1500 && now - movedAt < MOVES;
    }

    /** Cada 2 s con el inicio a la vista. «ready»: el celular es la fuente y nada más puede estar sonando. true = cambió. */
    static boolean tick(boolean ready, boolean active, long now) {
        boolean was = on, tell = news;
        news = false;
        if (!ready || movedAt > 0 && now - movedAt < MOVES) { since = 0; if (!ready) on = false; }
        else if (active) {
            if (since == 0 || now - lookedAt > GAP) since = now;
            quiet = 0;
            if (now - since >= SURE && now - movedAt >= MOVES + SURE && (tapAt == 0 || now - tapAt >= TAP)) on = true;
        } else { since = 0; if (++quiet >= 2) on = false; }   // entre dos canciones hay un instante callado
        lookedAt = now;
        return tell || on != was;
    }

    static boolean look(Context c) {
        if (!Tw.present || Main.SDK < 21) return false;
        try {
            AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            boolean ready = TwSource.isBt() && a.getMode() == AudioManager.MODE_NORMAL && !MediaWatcher.otherPlaying(Tw.PKG);
            boolean changed = tick(ready, ready && a.isMusicActive(), SystemClock.elapsedRealtime());
            if (changed) android.util.Log.i("TwSuena", on ? "com.tw.bt dice pausa, pero la música suena" : "ya no suena");
            return changed;
        } catch (Throwable e) { return false; }
    }
}
