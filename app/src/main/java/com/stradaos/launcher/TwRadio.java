package com.stradaos.launcher;

import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Fork: la emisora de la radio en las pantallas Topway, preguntada a la unidad.
 *
 * El selector de la tarjeta enciende la radio sin abrir ninguna app, y entonces nadie decía qué emisora suena: la tarjeta
 * se quedaba con la canción del celular (lo vio el dueño el 27 dic. 2026). Con NavRadio+ abierta manda su sesión, como antes.
 *
 * Mensajes tomados de LiteDash (https://github.com/IrvingGuerra/litedash, GPL-3.0, TopWayRadio.kt): 0x0401 con arg1 = 1
 * banda y arg1 = 2 frecuencia; 0x0404 nombre RDS; escribir 0x0401 (1, 0) busca la siguiente y (1, 1) la anterior.
 */
final class TwRadio {
    static final String ORIGIN = "twr";
    private static final String TAG = "TwRadio";
    private static final int MSG_RADIO = 0x0401, MSG_RDS = 0x0404, ASK = 0xFF, BAND_AM = 2;

    private TwRadio() { }

    /** Recibe la emisora, en el hilo principal. */
    static NowPlaying.Listener listener;

    private static Object tw;
    private static Method write;
    private static boolean failed;
    private static int band, freq;
    private static String name = "", sent;
    private static final java.util.HashSet<String> seen = new java.util.HashSet<>();   // para el registro: cada mensaje una vez

    /** «96.3 FM»; null = la unidad no la ha dicho. */
    static String dial(int band, int f) {
        if (f <= 0) return null;
        if (band == BAND_AM) return f + " AM";
        // en centésimas de MHz (9630); por si otra unidad la da en décimas o en kHz
        float mhz = f >= 50000 ? f / 1000f : f >= 5000 ? f / 100f : f / 10f;
        if (mhz < 60 || mhz > 120) return null;
        return String.format(Locale.US, Math.round(mhz * 100) % 10 == 0 ? "%.1f FM" : "%.2f FM", mhz);
    }

    /** El dial; si la unidad solo dio el nombre RDS, el nombre; y si no dijo nada, «Radio», para que los botones sigan siendo suyos. */
    private static String title() {
        String d = dial(band, freq);
        return d != null ? d : name.length() > 0 ? name : "Radio";
    }

    /**
     * Frecuencia de los bytes de 0x0401: «10F8 276A 00 CARACOL » = banderas, 0x276A = 10090 (100,9 MHz) y el nombre (visto en el
     * carro el 27 dic. 2026). FM en centésimas de MHz, AM en kHz; 0 = no se entiende.
     */
    static int packed(byte[] b) {
        if (b.length < 4) return 0;
        int v = (b[2] & 0xFF) << 8 | b[3] & 0xFF;
        return v >= 7600 && v <= 10800 || v >= 500 && v <= 1800 ? v : 0;
    }

    private static String hex(byte[] b) {
        StringBuilder o = new StringBuilder();
        for (int i = 0; i < b.length && i < 48; i++) o.append(String.format(Locale.US, "%02X", b[i]));
        return b.length + ":" + o;
    }

    private static final Runnable ask = new Runnable() { public void run() {
        if (!TwSource.isRadio() || !open()) return;
        write1(MSG_RADIO, ASK);   // así la pide la app de fábrica
        write(MSG_RDS, ASK, 0);
    } };

    /** La tarjeta es de la radio: está puesta (o en pausa desde la tarjeta), se sabe la emisora y no la informa NavRadio+. */
    static boolean owns() {
        return Tw.present && (TwSource.isRadio() || TwSource.radioHeld())
            && !(android.os.Build.VERSION.SDK_INT >= 21 && MediaWatcher.radioApp());
    }

    /** Cambió la fuente de sonido de la unidad. Hilo principal. */
    static void source() {
        if (TwSource.isRadio()) {
            // el sintonizador puede tardar en contestar recién encendido
            handler.removeCallbacks(ask);
            ask.run();
            handler.postDelayed(ask, 700);
            handler.postDelayed(ask, 2500);
            emit(true);
        } else if (TwSource.radioHeld()) emit(true);
        else if (sent != null) {
            sent = null;
            if (listener == null) return;
            NowPlaying.Track t = new NowPlaying.Track();
            t.origin = ORIGIN;
            t.clear = true;
            t.artSet = true;
            listener.onTrack(t);
        }
    }

    /** Botones de la tarjeta: 1 siguiente, -1 anterior, 0 pausa o reproducir. false = no es de la radio. */
    static boolean command(int which) {
        if (!owns()) return false;
        return which == 0 ? TwSource.radioToggle() : seek(which);
    }

    /** El dial, para completar lo que dice NavRadio+; null = no se sabe. */
    static String dial() { return dial(band, freq); }

    /** Busca la emisora siguiente (1) o anterior (-1), directo en el sintonizador. También con NavRadio+ abierta. */
    static boolean seek(int which) {
        if (!TwSource.isRadio() && !TwSource.radioHeld() || !open()) return false;
        write(MSG_RADIO, 1, which > 0 ? 0 : 1);
        return true;
    }

    static android.content.Context ctx;

    /** El logo de la emisora, si se tiene; si no, se busca y la tarjeta se vuelve a pintar cuando llegue. */
    static android.graphics.Bitmap logo() {
        if (name.length() == 0) return null;
        return RadioLogo.get(ctx, name, dial(), new Runnable() { public void run() {
            if (!TwSource.isRadio() && !TwSource.radioHeld()) return;
            if (android.os.Build.VERSION.SDK_INT >= 21 && MediaWatcher.radioApp()) MediaWatcher.kick(null);
            else emit(true);
        } });
    }

    private static void emit(boolean force) {
        if (listener == null || !owns()) return;
        NowPlaying.Track t = new NowPlaying.Track();
        t.origin = ORIGIN;
        t.source = "Radio";
        t.title = title();
        t.artist = name.length() > 0 && !name.equals(t.title) ? name : "";
        t.playing = TwSource.isRadio();
        t.art = logo();
        t.artSet = true;   // sin la carátula de la canción anterior
        String k = t.title + "|" + t.artist + "|" + t.playing + "|" + (t.art != null);
        if (!force && k.equals(sent)) return;
        sent = k;
        listener.onTrack(t);
    }

    private static final Handler handler = new Handler(Looper.getMainLooper()) {
        @Override public void handleMessage(Message m) {
            String hex = m.obj instanceof byte[] ? hex((byte[]) m.obj) : String.valueOf(m.obj);
            if (seen.size() < 200 && seen.add(m.what + " " + m.arg1 + " " + m.arg2 + " " + hex))
                Log.i(TAG, "mensaje 0x" + Integer.toHexString(m.what) + " " + m.arg1 + " " + m.arg2 + " " + hex);
            if (m.what == MSG_RADIO && m.obj instanceof byte[]) {
                // en la TS10S la frecuencia viene dentro de los bytes, con arg1 y arg2 en 0 (visto en el carro el 27 dic. 2026)
                int f = packed((byte[]) m.obj);
                if (f == 0 || f == freq) return;
                band = f < 2000 ? BAND_AM : 0;
                freq = f;
                name = "";   // el nombre era de la otra emisora
                removeCallbacks(ask);
                postDelayed(ask, 1500);   // por si el nombre nuevo llegó antes que el dial
                Log.i(TAG, "emisora " + freq + " = " + dial(band, freq));
                emit(false);
                // con NavRadio+ la tarjeta la llena MediaWatcher: que ponga el dial nuevo
                if (android.os.Build.VERSION.SDK_INT >= 21 && MediaWatcher.radioApp()) MediaWatcher.kick(null);
                return;
            }
            if (m.what == MSG_RADIO && m.arg1 == 1) band = m.arg2;
            else if (m.what == MSG_RADIO && m.arg1 == 2) {
                if (m.arg2 == freq) return;
                freq = m.arg2;
                name = "";   // el nombre era de la otra emisora
                Log.i(TAG, "emisora " + freq + " (banda " + band + ") = " + dial(band, freq));
            } else if (m.what == MSG_RDS) {
                String n = m.obj instanceof String ? ((String) m.obj).trim() : "";
                if (n.equals(name)) return;
                name = n;
                Log.i(TAG, "nombre «" + name + "»");
            } else return;
            emit(false);
        }
    };

    /** Conexión propia, aparte de la de TwSource: si esta falla, el sonido y la reversa siguen igual. */
    private static boolean open() {
        if (tw != null) return true;
        if (failed || !Tw.present) return false;
        try {
            Class<?> k = Class.forName("android.tw.john.TWUtil");
            Object t = k.getConstructor().newInstance();
            Object r = k.getMethod("open", short[].class).invoke(t, new Object[]{new short[]{(short) MSG_RADIO, (short) MSG_RDS}});
            if (r instanceof Integer && (Integer) r != 0) { failed = true; Log.w(TAG, "no se pudo abrir: " + r); return false; }
            k.getMethod("addHandler", String.class, Handler.class).invoke(t, "radio", handler);
            k.getMethod("start").invoke(t);
            write = k.getMethod("write", int.class, int.class, int.class);
            tw = t;
            return true;
        } catch (Throwable e) {
            failed = true;
            Log.w(TAG, "no disponible: " + (e.getCause() != null ? e.getCause() : e));
            return false;
        }
    }

    private static void write1(int what, int a) {
        try { tw.getClass().getMethod("write", int.class, int.class).invoke(tw, what, a); }
        catch (Throwable e) { write(what, a, 0); }
    }

    private static void write(int what, int a, int b) {
        try { write.invoke(tw, what, a, b); }
        catch (Throwable e) { Log.w(TAG, "enviar: " + (e.getCause() != null ? e.getCause() : e)); }
    }
}
