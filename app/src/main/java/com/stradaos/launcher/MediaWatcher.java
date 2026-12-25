package com.stradaos.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import java.util.ArrayList;
import java.util.List;

/** Pista en reproducción en Android 5+: cualquier app de música, Android Auto/CarPlay nativos, Bluetooth del sistema. */
public class MediaWatcher {
    private static MediaWatcher instance;
    private final Context ctx;
    private final NowPlaying.Listener listener;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private MediaSessionManager msm;
    private MediaController current;
    /** Todas las sesiones activas, cada una con su escucha: si otra app empieza a sonar (p. ej. un video que
     *  se puso en segundo plano), el reproductor pasa a ella aunque la lista de sesiones no haya cambiado. */
    private final List<MediaController> all = new ArrayList<MediaController>();
    private final List<MediaController.Callback> allCb = new ArrayList<MediaController.Callback>();

    // ── 2.54 r2: Z-Link (CarPlay / Android Auto por Wi-Fi de Zjinnova) tiene la canción pero no la comparte: su sesión
    // multimedia está vacía y la pasa por un canal propio (ver docs/ESTADO_PROYECTO.md). Mientras esa sesión vacía sea la
    // que se muestra y suene algo, el reproductor dice «Z-Link» / «Música del celular» en vez de «Nada sonando». Los botones siguen
    // yendo por la tecla multimedia, como antes (command devuelve false), porque así ya funcionaban.
    static final String ZLINK_SRC = "Z-Link";   // r3: sirve igual con CarPlay y con Android Auto (Z-Link no dice cuál es)
    static final String ZLINK_TITLE = "Música del celular";
    /** Desde cuándo (elapsedRealtime) la sesión vacía de Z-Link es la actual y suena algo; 0 = no. */
    private long zlSince;
    /** Última vez que sonó algo con esa sesión vacía como la actual. */
    private long zlLast;
    /** Lo último que se le mostró al reproductor fue «Z-Link». */
    private boolean zlShown;
    /** Sin sonido tanto tiempo, se deja de mostrar (el celular se desconectó o la app quedó abierta sin nada). */
    private static final long ZL_QUIET = 10 * 60 * 1000L;

    static boolean isZlink(String pkg) {
        return pkg != null && pkg.toLowerCase(java.util.Locale.US).contains("zlink");
    }

    public MediaWatcher(Context c, NowPlaying.Listener l) {
        ctx = c.getApplicationContext();
        listener = l;
        instance = this;
    }

    static void kick(Context c) { if (instance != null) instance.start(); }

    public boolean start() {
        try {
            msm = (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            ComponentName cn = new ComponentName(ctx, MediaListener.class);
            msm.removeOnActiveSessionsChangedListener(sessions);
            msm.addOnActiveSessionsChangedListener(sessions, cn);
            pick(msm.getActiveSessions(cn));
            return true;
        } catch (Throwable e) {
            return false;   // sin "Acceso a notificaciones"
        }
    }

    public void stop() {
        ui.removeCallbacks(zlTick);
        try { if (msm != null) msm.removeOnActiveSessionsChangedListener(sessions); } catch (Throwable ignored) { }
        if (current != null) try { current.unregisterCallback(cb); } catch (Throwable ignored) { }
        current = null;
        watchAll(null);
    }

    /**
     * Fork: en Topway, NavRadio+ sigue diciendo «sonando» aunque la unidad ya haya pasado el sonido a otra fuente, y la
     * tarjeta alternaba entre la emisora y la canción del celular (visto en el carro el 25 dic. 2026). La radio solo cuenta
     * si la unidad informa que la fuente activa es la radio, o si no ha informado ninguna.
     */
    private static boolean radioSilent(MediaController m) {
        try { return m != null && "com.navimods.radio".equals(m.getPackageName()) && TwSource.notRadio(); }
        catch (Throwable e) { return false; }
    }

    private static boolean playing(MediaController m) {
        if (radioSilent(m)) return false;
        try {
            PlaybackState st = m.getPlaybackState();
            return st != null && (st.getState() == PlaybackState.STATE_PLAYING || st.getState() == PlaybackState.STATE_BUFFERING);
        } catch (Throwable e) { return false; }
    }

    /**
     * 2.54: la sesión dice algo (un estado o una canción). Z-Link abre una vacía y la deja ahí: si estaba de primera, el
     * reproductor se quedaba con ella aunque otra app sí tuviera canción.
     */
    private static boolean useful(MediaController m) {
        if (m == null) return false;
        try {
            PlaybackState st = m.getPlaybackState();
            if (st != null && st.getState() != PlaybackState.STATE_NONE) return true;
            MediaMetadata md = m.getMetadata();
            return md != null && (md.getString(MediaMetadata.METADATA_KEY_TITLE) != null || md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) != null
                || md.getString(MediaMetadata.METADATA_KEY_ARTIST) != null);
        } catch (Throwable e) { return false; }
    }

    /**
     * 2.54.1 (Phil Gable, comprador de todos los temas: «desde la actualización los botones no pasan ni pausan»): en la
     * 2.54.0 CUALQUIER sesión vacía cedía el puesto a otra con canción. Hay reproductores que suenan con la sesión vacía
     * (solo la usan para las teclas): StradaOS se pasaba a la canción vieja de otra app y los botones le llegaban a ella.
     * Desde la 2.54.1 NINGUNA cede: la elección es exactamente la de la 2.53 para todos (r2, 18 dic.: tampoco Z-Link; su
     * sesión vacía ya era la que se mostraba en la pantalla de Javier, y si cediera, con una canción vieja en pausa de
     * otra app le pasaría lo mismo que a Phil). Lo de Z-Link es solo el aviso «Z-Link · Música del celular» de emit().
     * Regla: un arreglo para una pantalla actúa solo en esa pantalla; lo que ya funcionaba queda como estaba.
     */
    private static boolean skipEmpty(MediaController m) {
        return testOld254 && (m == null || !useful(m));
    }

    /** Solo para la regresión (gancho «musica-254:1»): elegir la sesión como la 2.54.0, para ver el fallo. */
    static boolean testOld254;

    private static boolean same(MediaController a, MediaController b) {
        return a != null && b != null && a.getSessionToken().equals(b.getSessionToken());
    }

    /** Escucha el estado de todas las sesiones (no solo la que se muestra). */
    private void watchAll(List<MediaController> list) {
        for (int i = 0; i < all.size(); i++) try { all.get(i).unregisterCallback(allCb.get(i)); } catch (Throwable ignored) { }
        all.clear();
        allCb.clear();
        if (list == null) return;
        for (final MediaController m : list) {
            MediaController.Callback c = new MediaController.Callback() {
                public void onPlaybackStateChanged(PlaybackState st) {
                    // otra app empezó a sonar y la que se muestra no: pasar a la que suena
                    if (st != null && st.getState() == PlaybackState.STATE_PLAYING && !radioSilent(m)
                            && (current == null || (!current.getSessionToken().equals(m.getSessionToken()) && !playing(current)))) {
                        switchTo(m);
                    } else if (skipEmpty(current) && !same(current, m) && useful(m)) switchTo(m);
                }
                public void onMetadataChanged(MediaMetadata md) {
                    if (skipEmpty(current) && !same(current, m) && useful(m)) switchTo(m);
                }
            };
            try { m.registerCallback(c, ui); all.add(m); allCb.add(c); } catch (Throwable ignored) { }
        }
    }

    private void switchTo(MediaController best) {
        if (current != null && best != null && current.getSessionToken().equals(best.getSessionToken())) { emit(); return; }
        if (current != null) try { current.unregisterCallback(cb); } catch (Throwable ignored) { }
        current = best;
        if (current != null) current.registerCallback(cb, ui);
        // 2.54.1: qué app se muestra (para el diagnóstico en el registro y para la regresión)
        try { android.util.Log.i("StradaMusica", "se muestra " + (current != null ? current.getPackageName() : "ninguna")); } catch (Throwable ignored) { }
        emit();
    }

    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = new MediaSessionManager.OnActiveSessionsChangedListener() {
        public void onActiveSessionsChanged(List<MediaController> list) { pick(list); }
    };

    private void pick(List<MediaController> list) {
        watchAll(list);
        MediaController best = null;
        if (list != null) {
            for (MediaController m : list) if (playing(m)) { best = m; break; }
            // nada suena: se mantiene la que se mostraba si sigue activa; si no, la primera de la lista
            if (best == null && current != null)
                for (MediaController m : list) if (same(m, current) && !radioSilent(m)) { best = m; break; }
            // solo en la regresión (como la 2.54.0): la que se mostraba está vacía → la primera que tenga algo
            if (skipEmpty(best)) for (MediaController m : list) if (useful(m)) { best = m; break; }
            if (best == null) for (MediaController m : list) if (!radioSilent(m)) { best = m; break; }
        }
        switchTo(best);
    }

    /** Para el diagnóstico: cada sesión multimedia activa (app, estado, canción). «*» = la que se muestra. */
    static String report() {
        MediaWatcher w = instance;
        if (w == null) return "el lector no arrancó";
        List<MediaController> list;
        try {
            list = w.msm.getActiveSessions(new ComponentName(w.ctx, MediaListener.class));
        } catch (Throwable e) {
            return "sin acceso (" + e.getClass().getSimpleName() + ")";
        }
        if (list == null || list.isEmpty()) return "ninguna (ninguna app publica lo que suena)";
        StringBuilder sb = new StringBuilder(list.size() + "");
        for (MediaController m : list) {
            boolean cur = w.current != null && w.current.getSessionToken().equals(m.getSessionToken());
            String st = "?";
            try {
                PlaybackState p = m.getPlaybackState();
                if (p != null) st = p.getState() == PlaybackState.STATE_PLAYING ? "sonando"
                    : p.getState() == PlaybackState.STATE_PAUSED ? "en pausa"
                    : p.getState() == PlaybackState.STATE_BUFFERING ? "cargando" : "estado " + p.getState();
            } catch (Throwable ignored) { }
            String song = "sin datos de la canción";
            try {
                MediaMetadata md = m.getMetadata();
                if (md != null) {
                    String t = md.getString(MediaMetadata.METADATA_KEY_TITLE), a = md.getString(MediaMetadata.METADATA_KEY_ARTIST);
                    if (t != null || a != null) song = "«" + t + "» — " + a;
                }
            } catch (Throwable ignored) { }
            sb.append("\n  ").append(cur ? "* " : "· ").append(m.getPackageName()).append(": ").append(st).append(", ").append(song);
        }
        if (zlEmpty(w.current)) sb.append("\n  Z-Link sin canción: ").append(w.zlShown ? "se muestra «" + ZLINK_SRC + "»"
            : "esperando sonido (música activa: " + (w.musicOn() ? "sí" : "no") + ")");
        return sb.toString();
    }

    /** 2.54 r2: paquete de Z-Link si el reproductor muestra «Z-Link» (para abrirla al tocar el reproductor). */
    static String zlPkg() {
        MediaWatcher w = instance;
        try { return w != null && w.zlShown && w.current != null ? w.current.getPackageName() : null; } catch (Throwable e) { return null; }
    }

    /**
     * true si una app distinta de «pkg» está sonando ahora y dice qué canción es (YouTube Music, Spotify…). Una sesión
     * vacía (Z-Link) no cuenta: ahí el Bluetooth puede ser lo único que sabe la canción.
     */
    static boolean otherPlaying(String pkg) {
        MediaWatcher w = instance;
        if (w == null) return false;
        for (MediaController m : w.all) {
            try {
                if (m.getPackageName().equals(pkg) || !playing(m)) continue;
                MediaMetadata md = m.getMetadata();
                if (md != null && (md.getString(MediaMetadata.METADATA_KEY_TITLE) != null
                        || md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) != null)) return true;
            } catch (Throwable ignored) { }
        }
        return false;
    }

    /** true si hay una sesión activa de cualquier app (aunque esté en pausa). */
    public boolean hasSession() { return current != null; }

    private final MediaController.Callback cb = new MediaController.Callback() {
        public void onMetadataChanged(MediaMetadata m) { emit(); }
        public void onPlaybackStateChanged(PlaybackState s) { emit(); }
        public void onSessionDestroyed() { start(); }
    };

    /** La sesión es de Z-Link y no dice nada (ni estado ni canción). */
    private static boolean zlEmpty(MediaController m) {
        try { return m != null && isZlink(m.getPackageName()) && !useful(m); } catch (Throwable e) { return false; }
    }

    /** Solo para la regresión (gancho «zlink-sonido»): null = el sonido real; true/false = forzado (el emulador va sin audio). */
    static Boolean testSound;

    /** ¿Suena algo ahora? (el sonido de Z-Link sale por la pantalla, no por Bluetooth) */
    private boolean musicOn() {
        if (testSound != null) return testSound;
        try { return ((android.media.AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE)).isMusicActive(); }
        catch (Throwable e) { return false; }
    }

    /** Una sesión vacía no avisa nada: mientras Z-Link sea la actual se revisa el sonido cada 2 s. */
    private final Runnable zlTick = new Runnable() {
        public void run() {
            if (!zlEmpty(current)) { zlSince = 0; if (zlShown) emit(); return; }
            boolean on = musicOn(), hold = zlStep(on);
            if (hold != zlShown || (hold && on != lastOn)) emit();   // emit vuelve a programar la revisión
            else ui.postDelayed(this, 2000);
        }
    };
    private boolean lastOn;

    /** Actualiza zlSince/zlLast; decide si se muestra «Z-Link». */
    private boolean zlStep(boolean on) {
        long now = SystemClock.elapsedRealtime();
        if (on) { if (zlSince == 0) zlSince = now; zlLast = now; }
        else if (zlSince != 0 && now - zlLast > ZL_QUIET) zlSince = 0;
        return zlSince != 0;
    }

    private void emit() {
        if (radioSilent(current)) return;
        final NowPlaying.Track t = new NowPlaying.Track();
        t.origin = "ms";
        // 2.54 r2: Z-Link con la sesión vacía
        boolean zl = zlEmpty(current);
        boolean on = zl && musicOn();
        boolean hold = zl && zlStep(on);
        if (!zl) zlSince = 0;
        ui.removeCallbacks(zlTick);
        if (zl) ui.postDelayed(zlTick, 2000);
        if (zlShown && !hold) {
            // se deja de mostrar: se borra la pista para que «Música del celular» no se quede pegada
            NowPlaying.Track c = new NowPlaying.Track();
            c.origin = "ms";
            c.clear = true;
            c.artSet = true;
            listener.onTrack(c);
        }
        zlShown = hold;
        lastOn = on;
        if (hold) {
            t.source = ZLINK_SRC;
            t.title = I18n.t(ZLINK_TITLE);
            t.playing = on;
            t.artSet = true;   // sin carátula
            listener.onTrack(t);
            return;
        }
        if (current == null) {
            t.clear = true;
            t.artSet = true;
        } else {
            try {
                t.source = String.valueOf(ctx.getPackageManager().getApplicationLabel(
                        ctx.getPackageManager().getApplicationInfo(current.getPackageName(), 0)));
            } catch (Throwable e) { t.source = current.getPackageName(); }
            MediaMetadata m = current.getMetadata();
            if (m != null) {
                t.title = m.getString(MediaMetadata.METADATA_KEY_TITLE);
                if (t.title == null) t.title = m.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
                t.artist = m.getString(MediaMetadata.METADATA_KEY_ARTIST);
                if (t.artist == null) t.artist = m.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE);
                t.album = m.getString(MediaMetadata.METADATA_KEY_ALBUM);
                long d = m.getLong(MediaMetadata.METADATA_KEY_DURATION);
                if (d > 0) t.durationMs = d;
                Bitmap art = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
                if (art == null) art = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
                t.art = art;
                t.artSet = true;
            }
            PlaybackState st = current.getPlaybackState();
            if (st != null) {
                t.playing = st.getState() == PlaybackState.STATE_PLAYING || st.getState() == PlaybackState.STATE_BUFFERING;
                long pos = st.getPosition();
                if (pos >= 0) {
                    if (t.playing && st.getLastPositionUpdateTime() > 0)
                        pos += (long) ((SystemClock.elapsedRealtime() - st.getLastPositionUpdateTime()) * st.getPlaybackSpeed());
                    t.positionMs = pos;
                }
            }
        }
        listener.onTrack(t);
    }

    /** Controles: 1 siguiente, -1 anterior, 0 play/pausa. Devuelve false si no hay sesión. */
    public boolean command(int which) {
        MediaController c = current;
        if (c == null) return false;
        if (zlShown || zlEmpty(c)) return false;   // 2.54 r2: Z-Link vacía: la tecla multimedia, como antes
        MediaController.TransportControls tc = c.getTransportControls();
        if (which == 1) tc.skipToNext();
        else if (which == -1) tc.skipToPrevious();
        else {
            PlaybackState st = c.getPlaybackState();
            if (st != null && st.getState() == PlaybackState.STATE_PLAYING) tc.pause(); else tc.play();
        }
        return true;
    }
}
