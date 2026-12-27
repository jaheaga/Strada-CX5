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
    private static Object tw;
    private static boolean failed;
    private static long askedAt, answeredAt, claimedAt, sinceAt, lastAt, busyAt, wantedAt;
    private static int claims;
    /** La radio viene del viaje anterior: lo primero que suene en el celular la reemplaza, una sola vez. */
    private static boolean radioOld;

    /** La unidad despertó después de un buen rato (el carro estuvo apagado). */
    static void wake() { if (source == RADIO) radioOld = true; }

    /** Se pausó desde la tarjeta: que no se reanude por un cambio de fuente de hace un momento. */
    static void paused() { claimedAt = 0; wantedAt = 0; }

    /** Se llama en el hilo principal cuando cambia la fuente de sonido. */
    static Runnable onSource;
    static boolean known() { return Tw.present && source >= 0; }
    static boolean isBt() { return source == BT; }
    static boolean isRadio() { return source == RADIO; }
    /** Está puesta la radio: lo del celular no se oye aunque avance. */
    static boolean btMuted() { return known() && source == RADIO; }

    /** La persona eligió el celular: se pide ya, esté sonando o en pausa; si queda en pausa, claim la reanuda. */
    static boolean takeBt(Context c) {
        if (!known() || !open()) return false;
        if (source == BT) return true;
        if (radioHeld) { radioHeld = false; TwRadio.source(); }
        claims = 0;
        wantedAt = SystemClock.elapsedRealtime();
        return claim(c);
    }

    /** La persona cambió de emisora: la radio ya no es la del viaje anterior. */
    static void keepRadio() { radioOld = false; }

    /** La persona eligió la radio. */
    static boolean takeRadio() {
        if (!known() || !open()) return false;
        radioOld = false;
        if (source == RADIO) return true;
        wantedAt = 0;
        write(MSG_ACTIVITY, RADIO);
        write(MSG_SOURCE, MAIN, RADIO);
        write(MSG_REQUEST, MAIN, RADIO);
        Log.i(TAG, "se pide la radio (estaba en " + source + ")");
        handler.postDelayed(new Runnable() { public void run() { write(MSG_SOURCE, ASK); } }, 500);
        return true;
    }

    private static final Handler handler = new Handler(Looper.getMainLooper()) {
        @Override public void handleMessage(Message m) {
            if ((m.what & 0xFFFF) == MSG_REVERSE || (m.what & 0xFFFF) == MSG_REVERSE2) {
                boolean r = m.arg1 != 0;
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
            if (v != 0) radioHeld = false;
            if (changed) Log.i(TAG, "fuente " + source + " -> " + v);
            // la unidad arranca con la última fuente: esa radio nadie la eligió ahora. Si cambia a radio estando abierta, sí
            if (changed) radioOld = v == RADIO && source < 0;
            source = v;
            if (changed) TwRadio.source();   // antes de que la tarjeta elija otra vez
            if (changed && onSource != null) onSource.run();
            if (changed && android.os.Build.VERSION.SDK_INT >= 21) MediaWatcher.kick(null);   // que la tarjeta elija otra vez qué mostrar
            answeredAt = SystemClock.elapsedRealtime();
            if (v == BT) wantedAt = 0;   // «claims» no se borra: si la unidad la suelta sola, no se insiste sin fin
        }
    };

    private static boolean open() {
        if (tw != null) return true;
        if (failed || !Tw.present) return false;
        try {
            Class<?> k = Class.forName("android.tw.john.TWUtil");
            Object t = k.getConstructor().newInstance();
            Object r = k.getMethod("open", short[].class).invoke(t, new Object[]{new short[]{(short) MSG_SOURCE, (short) MSG_REVERSE, (short) MSG_REVERSE2}});
            if (r instanceof Integer && (Integer) r != 0) { failed = true; Log.w(TAG, "no se pudo abrir: " + r); return false; }
            k.getMethod("addHandler", String.class, Handler.class).invoke(t, NAME, handler);
            k.getMethod("start").invoke(t);
            tw = t;
            return true;
        } catch (Throwable e) {
            failed = true;
            Log.w(TAG, "no disponible: " + (e.getCause() != null ? e.getCause() : e));
            return false;
        }
    }

    private static volatile boolean reverse;
    /** Se llama en el hilo principal cuando entra o sale la reversa. */
    static Runnable onReverse;
    static boolean reverse() { return reverse; }

    /** Al arrancar: escucha la reversa y pregunta qué fuente está activa. */
    static void start() { if (open()) { askedAt = SystemClock.elapsedRealtime(); write(MSG_SOURCE, ASK); } }

    /** La radio se pausó desde la tarjeta: se sigue mostrando, en pausa, hasta que suene otra fuente. */
    private static boolean radioHeld;
    private static long heldAt;
    static boolean radioHeld() { return radioHeld; }

    /**
     * Pausa o reanuda la radio desde la tarjeta. NavRadio+ no atiende la pausa de su sesión (visto en el carro el 25 dic.
     * 2026), así que se suelta o se pide su fuente de sonido, como hace la radio de fábrica. Idea y órdenes de LiteDash
     * (https://github.com/IrvingGuerra/litedash, GPL-3.0, TopWayRadio.kt). false = no se sabe la fuente: que siga como antes.
     */
    static boolean radioToggle() {
        if (source < 0 || !open()) return false;
        radioOld = false;
        if (source == RADIO) {
            radioHeld = true;
            heldAt = SystemClock.elapsedRealtime();
            write(MSG_ACTIVITY, RADIO | RELEASE);
            write(MSG_REQUEST, MAIN, RADIO | RELEASE);
        } else {
            write(MSG_ACTIVITY, RADIO);
            write(MSG_SOURCE, MAIN, RADIO);
            write(MSG_REQUEST, MAIN, RADIO);
        }
        Log.i(TAG, "radio: " + (source == RADIO ? "pausa" : "suena") + " (estaba en " + source + ")");
        handler.postDelayed(new Runnable() { public void run() { write(MSG_SOURCE, ASK); } }, 500);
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
        if (now - askedAt > (source == BT ? 15000 : 5000)) { askedAt = now; write(MSG_SOURCE, ASK); return; }
        boolean want = wantedAt > 0 && now - wantedAt < 10000;
        if (source == BT) return;
        // pausó la radio: quiere silencio, salvo que después haya puesto música en el celular
        if (radioHeld && sinceAt > heldAt) { radioHeld = false; TwRadio.source(); }
        if (radioHeld && !want) return;
        // la unidad arrancó en radio, el dueño puso una canción y siguió sonando la radio (27 dic. 2026). Solo con la radio del
        // viaje anterior: si la persona la eligió, se queda, aunque el celular siga o vuelva a sonar.
        if (radioOld && source == RADIO && now - sinceAt >= 2000) {
            if (claims >= 3) radioOld = false;   // la unidad no hizo caso: no se insiste. Si hace caso, se apaga al cambiar la fuente
            else want = true;
        }
        if (!want) {
            boolean busy;
            try {
                busy = ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).isMusicActive()
                    || android.os.Build.VERSION.SDK_INT >= 21 && MediaWatcher.otherPlaying(Tw.PKG);
            } catch (Throwable e) { busy = true; }
            if (busy) busyAt = now;
            // sola: la unidad contestó a la última pregunta que no hay fuente, y todo lleva 2,5 s callado
            if (source != 0 || answeredAt < askedAt || now - sinceAt < 2500 || busyAt > 0 && now - busyAt < 2500) return;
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
        // las tres órdenes, como la app de fábrica y LiteDash (takeBluetooth): si antes se eligió la radio, la unidad seguía
        // creyendo que la «actividad» era la radio y los botones de pausa y siguiente no llegaban al celular (27 dic. 2026)
        write(MSG_ACTIVITY, BT);
        write(MSG_SOURCE, MAIN, BT);
        write(MSG_REQUEST, MAIN, BT);
        final Context app = c.getApplicationContext();
        final long mine = claimedAt;
        handler.postDelayed(new Runnable() { public void run() { write(MSG_SOURCE, ASK); } }, 500);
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

    private static void write(int what, int... a) {
        try {
            Class<?> k = tw.getClass();
            if (a.length == 1) k.getMethod("write", int.class, int.class).invoke(tw, what, a[0]);
            else k.getMethod("write", int.class, int.class, int.class).invoke(tw, what, a[0], a[1]);
        } catch (Throwable e) { Log.w(TAG, "enviar: " + (e.getCause() != null ? e.getCause() : e)); }
    }
}
