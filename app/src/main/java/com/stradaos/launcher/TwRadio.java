package com.stradaos.launcher;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;

import java.util.Locale;

/**
 * Fork: la radio de las pantallas Topway en la tarjeta de música, hablándole directo al sintonizador.
 *
 * Mientras la unidad diga que suena la radio, la tarjeta es de esta clase, esté o no abierta NavRadio+: su sesión no atiende
 * siguiente ni anterior y a veces no trae el dial. Solo si no se logra la conexión se usa esa sesión (MediaWatcher).
 *
 * Mensajes (idea y órdenes de LiteDash, https://github.com/IrvingGuerra/litedash, GPL-3.0; formato visto en la TS10S el 27 dic.
 * 2026): 0x0401 trae bytes, «10F8 276A 00 CARACOL » = banderas, 0x276A = 10090 (100,9 MHz) y el nombre RDS; 0x0404 trae el
 * nombre como texto cuando cambia; escribir 0x0401 (1, 0) busca la emisora siguiente y (1, 1) la anterior. De la radio de fábrica:
 * 0x0402 (255, frecuencia) va a un dial exacto y 0x0401 (5, banda) cambia de banda (0 = FM, 2 = AM).
 */
final class TwRadio {
    static final String ORIGIN = "twr";
    private static final int MSG_RADIO = 0x0401, MSG_TUNE = 0x0402, MSG_RDS = 0x0404, ASK = 0xFF;
    /** Los botones del volante, medido en el CX-5 el 28 dic. 2026: 19 adelantar, 21 atrasar. */
    private static final int MSG_KEY = 0x0201, KEY_NEXT = 19, KEY_PREV = 21;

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
    /** El último pedazo de nombre que llegó: Tropicana, de 9 letras, manda «TROPICAN» y «A» por turnos. */
    private static String piece = "";
    /** Lo último que se mostró; null = la tarjeta no es de la radio. */
    private static String sent;

    /** «96.3 FM»; «» si no se sabe. */
    static String dial(int f) {
        return f <= 0 ? "" : f < 2000 ? f + " AM" : String.format(Locale.US, f % 10 == 0 ? "%.1f FM" : "%.2f FM", f / 100f);
    }

    static int freq() { return freq; }
    /** El que manda la emisora o, si se sabe cuál es por el dial, el completo. */
    static String name() {
        RadioSabana.Station s = station();
        return s != null ? s.name : name;
    }
    private static RadioSabana.Station station() { return ctx == null ? null : RadioSabana.at(ctx, freq, name); }
    static boolean am() { return freq > 0 && freq < 2000; }

    /** El dial al que se va; 0 = ninguno. */
    private static int goal;
    private static int steps, way, from, rounds;
    /**
     * Solo para saltar a un dial exacto. El TS10S del CX-5 no le hace caso a quien no se presenta como la radio (27 dic. 2026); NavRadio+
     * manda la misma orden presentándose con el 1 y salta de una.
     */
    private static TwLink tuner;
    /** Este sintonizador no atendió el dial exacto: se va directo a los pasos. */
    private static boolean deaf;
    /** Saltos seguidos que no llegaron: uno solo puede ser que la banda o la radio en pausa tardaran. */
    private static int missed;

    /** Va a ese dial. Si es de la otra banda, primero cambia de banda. */
    static void tune(int f) {
        if (!owns() || f <= 0) return;
        if (!TwSource.isRadio()) TwSource.takeRadio();   // estaba en pausa: que se oiga
        boolean other = f < 2000 != am();
        if (other) link.write(MSG_RADIO, 5, f < 2000 ? 2 : 0);
        stop();   // la favorita anterior, si todavía iba en camino
        goal = f;
        steps = rounds = 0;
        from = 0;
        handler.postDelayed(go, other ? 500 : 0);
    }

    private static final Runnable go = new Runnable() { public void run() {
        if (goal == 0 || !owns()) return;
        if (!deaf) {
            Log.i("TwRadio", "ir a " + goal + " desde " + freq);
            if (tuner == null) tuner = TwLink.openAs(1, "TwRadio", "tuner", new Handler(Looper.getMainLooper()), MSG_TUNE);
            if (tuner == null) deaf = true;
            else tuner.write(MSG_TUNE, ASK, goal);
        }
        handler.postDelayed(ask, 300);
        handler.postDelayed(walk, deaf ? 600 : 1200);
    } };

    /** Si no atendió el dial exacto: se cuentan los pasos, se mandan todos y al final se comprueba (avisa tarde). */
    private static final Runnable walk = new Runnable() { public void run() {
        if (goal == 0 || !owns() || goal < 2000 != am()) { goal = 0; return; }
        if (steps > 0) {
            steps--;
            link.write(MSG_RADIO, 2, way);
            if (steps == 0) handler.postDelayed(ask, 900);
            handler.postDelayed(this, steps > 0 ? 90 : 1300);
            return;
        }
        if (freq == goal) { if (rounds == 0 && !deaf) { missed = 0; Log.i("TwRadio", "llegó de un salto a " + goal); } goal = 0; return; }
        if (rounds == 0 && !deaf && ++missed >= 3) deaf = true;
        if (++rounds > 3 || freq == from) { Log.w("TwRadio", "se quedó en " + freq + ", iba a " + goal); goal = 0; return; }
        from = freq;
        way = goal > freq ? 0 : 1;
        steps = Math.min(250, Math.abs(goal - freq) / 10);   // un paso: 0,1 MHz en FM, 10 kHz en AM
        Log.i("TwRadio", steps + " pasos de " + freq + " a " + goal);
        if (steps > 0) handler.post(this); else goal = 0;
    } };

    /** Lo que estuviera en camino ya no va. */
    private static void stop() {
        goal = 0;
        handler.removeCallbacks(go);
        handler.removeCallbacks(walk);
    }

    static void band(boolean am) {
        if (!owns() || am == am()) return;
        stop();
        if (!TwSource.isRadio()) TwSource.takeRadio();
        link.write(MSG_RADIO, 5, am ? 2 : 0);
    }

    /**
     * Un pedazo de nombre. El primero que sirve se muestra ya; si otro se queda quieto 5 segundos, es el nombre de verdad (las que
     * alternan textos cambian cada 3). El que sigue a uno de 8 letras, el máximo del RDS, es su continuación.
     */
    private static void piece(final String p) {
        if (p.equals(piece)) return;
        String before = piece;
        piece = p;
        final int f = freq;
        handler.postDelayed(new Runnable() { public void run() {   // justo al cambiar de dial puede llegar todavía el de la anterior
            if (f == freq && p.length() > 0 && p.equals(piece)) RadioHeard.note(ctx, f, p.equals(earlier) ? p + " (¿de la anterior?)" : p, RadioSabana.place(ctx));
        } }, 2500);
        handler.removeCallbacks(settle);
        boolean tail = before.length() == 8 && p.length() > 0 && p.length() <= 4 && letters(p) == p.length() && !p.equalsIgnoreCase("FM") && !p.equalsIgnoreCase("AM");
        if (tail && (before + p).length() > name.length()) name = before + p;
        else if (letters(p) >= 3 && !name.startsWith(p)) {
            if (name.length() == 0) name = p;
            else handler.postDelayed(settle, 5000);
        }
    }

    private static final Runnable settle = new Runnable() { public void run() { name = piece; show(); } };

    /** Para mostrarlo: unas emisoras mandan «TROPICANA» y otras «Candela». Las siglas (RCN, HJCK, FM) se dejan. */
    static String pretty(String n) {
        if (!n.equals(n.toUpperCase(Locale.ROOT))) return n;
        StringBuilder o = new StringBuilder();
        for (String w : n.split(" ")) o.append(o.length() > 0 ? " " : "").append(sigla(w) ? w : w.charAt(0) + w.substring(1).toLowerCase(Locale.ROOT));
        return o.toString();
    }

    /** Sin vocales, o de 2 o 3 letras que no son un artículo. */
    private static boolean sigla(String w) {
        return w.length() < 2 || w.equals("HJUT") || !w.matches(".*[AEIOUÁÉÍÓÚ].*") || w.length() < 4 && !" LA EL LOS LAS DE DEL SOL MAR ".contains(" " + w + " ");
    }

    private static int letters(String s) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (Character.isLetter(s.charAt(i))) n++;
        return n;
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
        if (!TwSource.radioOn()) stop();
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
        stop();
        if (which == 0) return TwSource.radioToggle();
        link.write(MSG_RADIO, 1, which > 0 ? 0 : 1);
        return true;
    }

    /**
     * Adelantar y atrasar desde el volante: la emisora con señal que sigue en el dial, como los botones de la tarjeta (así lo pidió el
     * dueño, no entre favoritas). La unidad se los manda a todos y solo los oía la app de Bluetooth: la radio de fábrica, que los
     * atendía, está deshabilitada.
     */
    private static void wheel(int step) {
        if (TwSource.isRadio()) command(step);   // con el celular, una app o la radio en pausa, lo atiende quien lo atendía
    }

    private static final Runnable ask = new Runnable() { public void run() {
        link.write(MSG_RADIO, ASK);
        link.write(MSG_RDS, ASK, 0);
    } };

    private static final Runnable show = new Runnable() { public void run() { show(); } };

    /** Vuelve a poner la emisora aunque no haya cambiado: otra fuente ocupó la tarjeta. false = la radio no manda ahora. */
    static boolean again() {
        if (listener == null || !owns()) return false;
        sent = null;
        show();
        return true;
    }

    /** Pinta la tarjeta si cambió algo: el dial, el nombre, la pausa o el logo. */
    private static void show() {
        if (listener == null || !owns()) return;
        String dial = dial(freq);
        NowPlaying.Track t = new NowPlaying.Track();
        t.origin = ORIGIN;
        t.source = "Radio";
        t.title = freq > 0 ? dial : name.length() > 0 ? name : "Radio";   // nunca vacío: los botones siguen siendo de la radio
        t.artist = freq > 0 ? name() : "";
        t.playing = TwSource.isRadio();
        t.art = freq > 0 ? RadioLogo.get(ctx, name, dial, station(), show) : null;
        t.artSet = true;   // sin la carátula de la canción anterior
        String k = t.title + "|" + t.artist + "|" + t.playing + "|" + (t.art != null);
        if (k.equals(sent)) return;
        sent = k;
        listener.onTrack(t);
    }

    /** Lo último que mandó la emisora anterior: a la unidad se le puede quedar pegado en una que no manda nada. */
    private static String earlier = "";

    /** Un minuto en la misma emisora y no mandó nombre: también sirve saberlo. */
    private static final Runnable nameless = new Runnable() { public void run() {
        if (piece.length() == 0 && TwSource.isRadio()) RadioHeard.note(ctx, freq, "", RadioSabana.place(ctx));
    } };

    private static final Handler handler = new Handler(Looper.getMainLooper()) {
        @Override public void handleMessage(Message m) {
            if (m.what == MSG_RADIO && m.obj instanceof byte[]) {
                byte[] b = (byte[]) m.obj;
                int f = packed(b);
                if (f == 0) return;
                String n = "";
                try { if (b.length > 5) n = new String(b, 5, b.length - 5, "ISO-8859-1").trim(); } catch (Exception ignored) { }
                if (f != freq) {   // el nombre era de la otra emisora
                    if (piece.length() > 0) earlier = piece;
                    name = piece = "";
                    removeCallbacks(settle);
                    removeCallbacks(nameless);
                    postDelayed(nameless, 60000);
                }
                freq = f;
                if (n.length() > 0) piece(n);
            } else if (m.what == MSG_KEY) {
                Log.i("TwRadio", "tecla " + m.arg1 + " " + m.arg2);
                if (m.arg2 == KEY_NEXT || m.arg2 == KEY_PREV) wheel(m.arg2 == KEY_NEXT ? 1 : -1);   // el código va en arg2, como lo lee com.tw.bt
                return;
            } else if (m.what == MSG_RDS && m.obj instanceof String) piece(((String) m.obj).trim());
            else return;
            if (name().length() > 0) RadioFavs.learn(ctx, freq, name());
            show();
        }
    };

    /** Conexión aparte de la de TwSource: si esta falla, el sonido y la reversa siguen igual. */
    private static boolean open() {
        if (link == null && !failed && Tw.present) failed = (link = TwLink.open("TwRadio", "radio", handler, MSG_RADIO, MSG_TUNE, MSG_RDS, MSG_KEY)) == null;
        return link != null;
    }
}
