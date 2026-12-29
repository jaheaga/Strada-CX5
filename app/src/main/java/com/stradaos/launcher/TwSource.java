package com.stradaos.launcher;

import android.content.Context;
import android.media.AudioManager;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.util.Log;

/**
 * Fork: que la música del celular por Bluetooth suene sola en las pantallas Topway (com.tw.bt).
 *
 * La unidad recibe la canción y el audio apenas se conecta el celular, pero deja el Bluetooth en silencio hasta que
 * alguien pide su fuente de sonido, y la app de fábrica solo la pide en su pestaña de música (visto en el carro el 25 dic.
 * 2026: «sbc_process_decode mute(1)» y nadie con el foco de audio). Aquí se manda esa misma petición, 0x9E11 {0xC0, 8}.
 *
 * Solo cuando la música del celular avanza, la unidad dice que no hay ninguna fuente activa (0x0301 = 0), ninguna otra app
 * suena y no hay llamada. Así no se le quita el sonido a la radio, a Android Auto ni a CarPlay. Si la persona toca
 * reproducir en StradaOS con el Bluetooth en la tarjeta, se pide aunque haya otra fuente.
 */
final class TwSource {
    private static final String TAG = "TwSource", NAME = "stradacx5src";
    private static final int MSG_SOURCE = 0x0301, MSG_REQUEST = 0x9E11, ASK = 0xFF, MAIN = 0xC0, RADIO = 1, BT = 8;
    /** Reversa: los dos mensajes que mira el servicio de comandos de la unidad (com.tw.service.xt); arg1 distinto de 0 = puesta. */
    private static final int MSG_REVERSE = 0x020B, MSG_REVERSE2 = 0x9F1C;
    /** «Actividad» de quien tiene el sonido; con 0x80, que lo suelta (como la radio de fábrica al abrirse y al cerrarse). */
    private static final int MSG_ACTIVITY = 0x9E00, RELEASE = 0x80;

    private TwSource() { }

    /** Fuente activa que informa la unidad; -1 = no ha contestado. */
    private static int source = -1;
    private static TwLink link;
    private static boolean failed;
    private static long askedAt, answeredAt, claimedAt, sinceAt, lastAt, busyAt, wantedAt;
    private static int claims;
    /** Se pausó desde la tarjeta: que no se reanude por un cambio de fuente de hace un momento. */
    static void paused() { claimedAt = 0; wantedAt = 0; }

    /** Se llama en el hilo principal cuando cambia la fuente de sonido. */
    static Runnable onSource;
    static boolean known() { return Tw.present && source >= 0; }
    static boolean isBt() { return source == BT; }
    static boolean isRadio() { return source == RADIO; }
    /** La radio manda en la tarjeta: está sonando (lo del celular no se oye aunque avance) o se pausó desde ahí. */
    static boolean radioOn() { return source == RADIO || heldAt > 0; }

    /** La canción del celular avanza sin oírse: está puesta la radio, o suena una app de la pantalla. */
    static boolean btMuted() {
        return radioOn() || known() && source != BT && android.os.Build.VERSION.SDK_INT >= 21 && MediaWatcher.appOn;
    }

    /** La persona eligió el celular: se pide ya, esté sonando o en pausa; si queda en pausa, claim la reanuda. */
    static boolean takeBt(Context c) {
        if (!known() || !open()) return false;
        if (source == BT) return true;
        unhold();
        appPause();
        claims = 0;
        wantedAt = SystemClock.elapsedRealtime();
        return claim(c);
    }

    /** La app de la pantalla que suena: se pausa, para que no siga gastando datos en silencio. */
    private static void appPause() { if (android.os.Build.VERSION.SDK_INT >= 21) MediaWatcher.appPlay(false); }

    /** La persona eligió la radio. */
    static boolean takeRadio() {
        if (!known() || !open()) return false;
        if (source == RADIO) return true;
        wantedAt = 0;
        appPause();
        Log.i(TAG, "se pide la radio (estaba en " + source + ")");
        request(RADIO);
        return true;
    }

    /**
     * Pide la fuente con las tres órdenes de la app de fábrica (y de LiteDash). Con menos, la unidad seguía creyendo que la
     * «actividad» era la radio y los botones no llegaban al celular (27 dic. 2026). Al rato se pregunta cuál quedó.
     */
    private static void request(int src) {
        link.write(MSG_ACTIVITY, src);
        link.write(MSG_SOURCE, MAIN, src);
        link.write(MSG_REQUEST, MAIN, src);
        handler.postDelayed(askSource, 500);
    }

    private static final Runnable askSource = new Runnable() { public void run() { link.write(MSG_SOURCE, ASK); } };

    private static final Handler handler = new Handler(Looper.getMainLooper()) {
        @Override public void handleMessage(Message m) {
            if ((m.what & 0xFFFF) == MSG_REVERSE || (m.what & 0xFFFF) == MSG_REVERSE2) {
                boolean r = m.arg1 != 0;
                if ((m.what & 0xFFFF) == MSG_REVERSE2) { said = r; saidAsleep = asleepMs(); heard = true; }
                if (r == reverse) return;
                reverse = r;
                Log.i(TAG, "reversa " + r + " (0x" + Integer.toHexString(m.what & 0xFFFF) + ", " + m.arg1 + ")");
                if (r) WinCorners.hide();
                if (onReverse != null) onReverse.run();
                return;
            }
            if (m.what != MSG_SOURCE) return;
            int v = m.arg1 & 0xFF;
            boolean changed = v != source;
            if (v != 0) heldAt = 0;
            if (changed) Log.i(TAG, "fuente " + source + " -> " + v);
            source = v;
            if (changed) TwRadio.source();   // antes de que la tarjeta elija otra vez
            if (changed && onSource != null) onSource.run();
            if (changed && android.os.Build.VERSION.SDK_INT >= 21) MediaWatcher.kick(null);   // que la tarjeta elija otra vez qué mostrar
            answeredAt = SystemClock.elapsedRealtime();
            if (v == BT) wantedAt = 0;   // «claims» no se borra: si la unidad la suelta sola, no se insiste sin fin
        }
    };

    private static boolean open() {
        if (link == null && !failed && Tw.present) failed = (link = TwLink.open(TAG, NAME, handler, MSG_SOURCE, MSG_REVERSE, MSG_REVERSE2)) == null;
        return link != null;
    }

    private static volatile boolean reverse;
    /** Se llama en el hilo principal cuando entra o sale la reversa. */
    static Runnable onReverse;
    static boolean reverse() { return reverse; }

    /** Lo último que dijo 0x9F1C, el único aviso de reversa visto en esta unidad, y si todavía vale (ver CuidaLlamadas). */
    private static boolean heard, said;
    private static long saidAsleep;
    static boolean reverseSaid() { return said; }
    /** Lo dijo la unidad desde que StradaAuto arrancó y no ha dormido después. */
    static boolean reverseKnown() { return heard && asleepMs() - saidAsleep < 2000; }
    static void slept() { heard = false; }
    /** Cuánto ha dormido la unidad desde que se encendió. */
    private static long asleepMs() { return SystemClock.elapsedRealtime() - SystemClock.uptimeMillis(); }

    /** Al arrancar: escucha la reversa y pregunta qué fuente está activa. */
    static void start() { if (open()) { askedAt = SystemClock.elapsedRealtime(); askSource.run(); } }

    /** Cuándo se pausó la radio desde la tarjeta (0 = no): se sigue mostrando, en pausa, hasta que suene otra fuente. */
    private static long heldAt;

    private static void unhold() { if (heldAt > 0) { heldAt = 0; TwRadio.source(); } }

    /**
     * Pausa o reanuda la radio desde la tarjeta. NavRadio+ no atiende la pausa de su sesión (visto en el carro el 25 dic.
     * 2026), así que se suelta o se pide su fuente de sonido, como hace la radio de fábrica. Idea y órdenes de LiteDash
     * (https://github.com/IrvingGuerra/litedash, GPL-3.0, TopWayRadio.kt). false = no se sabe la fuente: que siga como antes.
     */
    static boolean radioToggle() {
        if (source < 0 || !open()) return false;
        if (source != RADIO) return takeRadio();
        Log.i(TAG, "radio: pausa");
        heldAt = SystemClock.elapsedRealtime();
        link.write(MSG_ACTIVITY, RADIO | RELEASE);
        link.write(MSG_REQUEST, MAIN, RADIO | RELEASE);
        handler.postDelayed(askSource, 500);
        return true;
    }

    /** La persona tocó reproducir en la tarjeta con el Bluetooth: vale por 10 s. */
    static void wanted() { if (Tw.present) { wantedAt = SystemClock.elapsedRealtime(); claims = 0; } }

    /** La unidad informó una fuente y no es la radio. */
    static boolean notRadio() { return source >= 0 && source != RADIO; }

    /** El celular se desconectó. */
    static void gone() { claims = 0; sinceAt = 0; wantedAt = 0; claimedAt = 0; }

    /** Se llama cada vez que avanza el tiempo de la canción del celular (más o menos cada segundo), en el hilo principal. */
    static void playing(Context c) {
        long now = SystemClock.elapsedRealtime();
        if (sinceAt == 0 || now - lastAt > 4000) { sinceAt = now; claims = 0; }     // empezó (o volvió) a sonar
        lastAt = now;
        if (!open()) return;
        // se pregunta siempre, también con el Bluetooth activo: por si se perdió el aviso de un cambio
        if (now - askedAt > (source == BT ? 15000 : 5000)) { askedAt = now; askSource.run(); return; }
        boolean want = wantedAt > 0 && now - wantedAt < 10000;
        if (source == BT) return;
        // pausó la radio: quiere silencio, salvo que después haya puesto música en el celular
        if (sinceAt > heldAt) unhold();
        if (heldAt > 0 && !want) return;
        // La unidad manda (decisión del dueño, 27 dic. 2026): si está puesta la radio, sigue la radio aunque se ponga música en el
        // celular, también al prender el carro. Se cambia en la pantalla: el selector de la tarjeta o su botón de reproducir.
        if (!want) {
            if (source != 0) return;   // antes de mirar qué suena: con la radio puesta esto pasa cada segundo
            boolean busy;
            try {
                busy = ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).isMusicActive()
                    || android.os.Build.VERSION.SDK_INT >= 21 && MediaWatcher.otherPlaying(Tw.PKG);
            } catch (Throwable e) { busy = true; }
            if (busy) busyAt = now;
            // sola: la unidad contestó a la última pregunta que no hay fuente, y todo lleva 2,5 s callado
            if (answeredAt < askedAt || now - sinceAt < 2500 || busyAt > 0 && now - busyAt < 2500) return;
        }
        if (claims >= 3 || claimedAt > 0 && now - claimedAt < 4000) return;
        claim(c);
    }

    /** Pide la fuente Bluetooth, salvo en una llamada. */
    private static boolean claim(Context c) {
        try {
            if (((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).getMode() != AudioManager.MODE_NORMAL) return false;   // llamada
        } catch (Throwable e) { return false; }
        claimedAt = SystemClock.elapsedRealtime();
        claims++;
        Log.i(TAG, "se pide la fuente Bluetooth (estaba en " + source + ", intento " + claims + ")");
        BtBridge.log("TW: se pide el sonido para el Bluetooth (fuente " + source + ")");
        request(BT);
        final Context app = c.getApplicationContext();
        final long mine = claimedAt;
        handler.postDelayed(new Runnable() { public void run() { resume(app, mine); } }, 4500);
        return true;
    }

    /**
     * Al recibir la fuente, com.tw.bt a veces le manda «play/pausa» al celular creyendo que estaba en pausa, y la canción que
     * ya andaba se detiene (visto en el carro el 25 dic.). Si se detuvo justo después de pedirla, se reanuda una sola vez.
     */
    private static void resume(Context c, long mine) {
        if (claimedAt != mine || source != BT || SystemClock.elapsedRealtime() - lastAt < 3000) return;
        Log.i(TAG, "la canción quedó en pausa al cambiar de fuente: se reanuda");
        Tw.command(c, 0);
    }
}
