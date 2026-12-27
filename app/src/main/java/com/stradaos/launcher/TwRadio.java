package com.stradaos.launcher;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;

import java.util.Locale;

/**
 * Fork: la radio de las pantallas Topway en la tarjeta de música, hablándole directo al sintonizador.
 *
 * Mientras la unidad diga que suena la radio, la tarjeta es de esta clase, esté o no abierta NavRadio+: su sesión no atiende
 * siguiente ni anterior y a veces no trae el dial. Solo si no se logra la conexión se usa esa sesión (MediaWatcher).
 *
 * Mensajes (idea y órdenes de LiteDash, https://github.com/IrvingGuerra/litedash, GPL-3.0; formato visto en la TS10S el 27 dic.
 * 2026): 0x0401 trae bytes, «10F8 276A 00 CARACOL » = banderas, 0x276A = 10090 (100,9 MHz) y el nombre RDS; 0x0404 trae el
 * nombre como texto cuando cambia; escribir 0x0401 (1, 0) busca la emisora siguiente y (1, 1) la anterior.
 */
final class TwRadio {
    static final String ORIGIN = "twr";
    private static final int MSG_RADIO = 0x0401, MSG_RDS = 0x0404, ASK = 0xFF;

    private TwRadio() { }

    /** Recibe la emisora, en el hilo principal. */
    static NowPlaying.Listener listener;
    /** El de la aplicación, para buscar el logo. */
    static Context ctx;

    private static TwLink link;
    private static boolean failed;
    /** FM en centésimas de MHz, AM en kHz; 0 = la unidad no la ha dicho. */
    private static int freq;
    private static String name = "";
    /** Lo último que se mostró; null = la tarjeta no es de la radio. */
    private static String sent;

    /** «96.3 FM»; «» si no se sabe. */
    static String dial(int f) {
        return f <= 0 ? "" : f < 2000 ? f + " AM" : String.format(Locale.US, f % 10 == 0 ? "%.1f FM" : "%.2f FM", f / 100f);
    }

    /** La frecuencia dentro de los bytes de 0x0401; 0 = no se entiende. */
    static int packed(byte[] b) {
        if (b.length < 4) return 0;
        int v = (b[2] & 0xFF) << 8 | b[3] & 0xFF;
        return v >= 7600 && v <= 10800 || v >= 500 && v <= 1800 ? v : 0;
    }

    /** La tarjeta es de la radio: está puesta, o en pausa desde la tarjeta, y hay conexión con el sintonizador. */
    static boolean owns() { return link != null && TwSource.radioOn(); }

    /** Cambió la fuente de sonido de la unidad. Hilo principal. */
    static void source() {
        handler.removeCallbacks(ask);
        if (TwSource.isRadio() && open()) {
            ask.run();
            handler.postDelayed(ask, 2000);   // recién encendido puede tardar en contestar
        }
        if (owns()) {
            sent = null;   // la tarjeta puede ser otra: que se pinte sí o sí
            show();
        } else if (sent != null) {
            sent = null;
            NowPlaying.Track t = new NowPlaying.Track();
            t.origin = ORIGIN;
            t.clear = true;
            t.artSet = true;
            if (listener != null) listener.onTrack(t);
        }
    }

    /** Botones de la tarjeta: 1 siguiente, -1 anterior, 0 pausa o reproducir. false = no es de la radio. */
    static boolean command(int which) {
        if (!owns()) return false;
        if (which == 0) return TwSource.radioToggle();
        link.write(MSG_RADIO, 1, which > 0 ? 0 : 1);
        return true;
    }

    private static final Runnable ask = new Runnable() { public void run() {
        link.write(MSG_RADIO, ASK);
        link.write(MSG_RDS, ASK, 0);
    } };

    private static final Runnable show = new Runnable() { public void run() { show(); } };

    /** Pinta la tarjeta si cambió algo: el dial, el nombre, la pausa o el logo. */
    private static void show() {
        if (listener == null || !owns()) return;
        String dial = dial(freq);
        NowPlaying.Track t = new NowPlaying.Track();
        t.origin = ORIGIN;
        t.source = "Radio";
        t.title = freq > 0 ? dial : name.length() > 0 ? name : "Radio";   // nunca vacío: los botones siguen siendo de la radio
        t.artist = freq > 0 ? name : "";
        t.playing = TwSource.isRadio();
        t.art = freq > 0 ? RadioLogo.get(ctx, name, dial, show) : null;
        t.artSet = true;   // sin la carátula de la canción anterior
        String k = t.title + "|" + t.artist + "|" + t.playing + "|" + (t.art != null);
        if (k.equals(sent)) return;
        sent = k;
        listener.onTrack(t);
    }

    private static final Handler handler = new Handler(Looper.getMainLooper()) {
        @Override public void handleMessage(Message m) {
            if (m.what == MSG_RADIO && m.obj instanceof byte[]) {
                byte[] b = (byte[]) m.obj;
                int f = packed(b);
                if (f == 0) return;
                String n = "";
                try { if (b.length > 5) n = new String(b, 5, b.length - 5, "ISO-8859-1").trim(); } catch (Exception ignored) { }
                if (f != freq) name = "";   // el nombre era de la otra emisora
                freq = f;
                if (n.length() > 0) name = n;
            } else if (m.what == MSG_RDS) name = m.obj instanceof String ? ((String) m.obj).trim() : "";
            else return;
            show();
        }
    };

    /** Conexión aparte de la de TwSource: si esta falla, el sonido y la reversa siguen igual. */
    private static boolean open() {
        if (link == null && !failed && Tw.present) failed = (link = TwLink.open("TwRadio", "radio", handler, MSG_RADIO, MSG_RDS)) == null;
        return link != null;
    }
}
