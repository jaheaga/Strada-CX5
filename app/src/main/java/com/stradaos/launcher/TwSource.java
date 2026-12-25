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
    private static final int MSG_SOURCE = 0x0301, MSG_REQUEST = 0x9E11, ASK = 0xFF, MAIN = 0xC0, BT = 8;

    private TwSource() { }

    /** Fuente activa que informa la unidad; -1 = no ha contestado. */
    private static int source = -1;
    private static Object tw;
    private static boolean failed;
    private static long askedAt, claimedAt, sinceAt, lastAt, wantedAt;
    private static int claims;

    private static final Handler handler = new Handler(Looper.getMainLooper()) {
        @Override public void handleMessage(Message m) {
            if (m.what != MSG_SOURCE) return;
            int v = m.arg1 & 0xFF;
            if (v != source) Log.i(TAG, "fuente " + source + " -> " + v);
            source = v;
            if (v == BT) { claims = 0; wantedAt = 0; }
        }
    };

    private static boolean open() {
        if (tw != null) return true;
        if (failed || !Tw.present) return false;
        try {
            Class<?> k = Class.forName("android.tw.john.TWUtil");
            Object t = k.getConstructor().newInstance();
            Object r = k.getMethod("open", short[].class).invoke(t, new Object[]{new short[]{(short) MSG_SOURCE}});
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

    /** La persona tocó reproducir en la tarjeta con el Bluetooth: vale por 10 s. */
    static void wanted() { if (Tw.present) { wantedAt = SystemClock.elapsedRealtime(); claims = 0; } }

    /** El celular se desconectó. */
    static void gone() { claims = 0; sinceAt = 0; wantedAt = 0; }

    /** Se llama cada vez que avanza el tiempo de la canción del celular (más o menos cada segundo), en el hilo principal. */
    static void playing(Context c) {
        long now = SystemClock.elapsedRealtime();
        if (sinceAt == 0 || now - lastAt > 4000) sinceAt = now;     // empezó (o volvió) a sonar
        lastAt = now;
        if (source == BT || !open()) return;
        if (now - askedAt > 5000) { askedAt = now; write(MSG_SOURCE, ASK); }   // por si se perdió un aviso; es una pregunta
        boolean want = wantedAt > 0 && now - wantedAt < 10000;
        if (source < 0 || now - sinceAt < 2500 || now - askedAt < 500) return;   // que alcance a contestar
        if (source != 0 && !want) return;
        if (claims >= 3 || claimedAt > 0 && now - claimedAt < 4000) return;
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            if (am.getMode() != AudioManager.MODE_NORMAL) return;
            if (!want && (am.isMusicActive() || android.os.Build.VERSION.SDK_INT >= 21 && MediaWatcher.otherPlaying(Tw.PKG))) return;
        } catch (Throwable e) { return; }
        claimedAt = now;
        claims++;
        Log.i(TAG, "se pide la fuente Bluetooth (estaba en " + source + ", intento " + claims + ")");
        BtBridge.log("TW: se pide el sonido para el Bluetooth (fuente " + source + ")");
        write(MSG_REQUEST, MAIN, BT);
    }

    private static void write(int what, int... a) {
        try {
            Class<?> k = tw.getClass();
            if (a.length == 1) k.getMethod("write", int.class, int.class).invoke(tw, what, a[0]);
            else k.getMethod("write", int.class, int.class, int.class).invoke(tw, what, a[0], a[1]);
        } catch (Throwable e) { Log.w(TAG, "enviar: " + (e.getCause() != null ? e.getCause() : e)); }
    }
}
