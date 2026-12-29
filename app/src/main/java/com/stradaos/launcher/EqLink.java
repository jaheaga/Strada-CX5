package com.stradaos.launcher;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;

import java.util.Locale;

/**
 * Fork: la única puerta por la que sale algo al ecualizador de la unidad (mensaje 0x0101). La lista de lo que se puede mandar es cerrada:
 * un perfil de fábrica o un paso de balance. Los mismos números significan otra cosa en otros chips y una banda mal calculada puede dañar
 * los parlantes, así que lo demás se rechaza. Solo con el chip ROHM y el CX-5 confirmados, la página abierta y una orden a la vez. Aquí
 * nada se manda solo: abrir la página únicamente pregunta (255). Todo en el hilo principal.
 */
final class EqLink {
    private EqLink() { }

    /** Qué se cambia: es el número del dato en la respuesta de la unidad. */
    static final int PROFILE = 0, FRONT_REAR = 42, LEFT_RIGHT = 43;
    private static final String TAG = "TwEq";
    private static final int MSG = 0x0101, ASK = 0xFF;
    /** Cuánto se espera a que la unidad lo confirme, y lo mínimo entre una orden y la siguiente. Medido en la TS10S: confirma en unos 20 ms. */
    static final long WAIT = 2000, GAP = 80;

    private static TwLink link;
    private static boolean failed;
    /** La página abierta; null = nadie mira, y entonces no se manda ni se atiende nada. */
    private static Runnable page;
    /** Lo último que informó la unidad desde que se abrió la página; null = nada todavía. */
    static EqState state;
    private static boolean silent, lost;
    private static int what, want = -1;
    private static long sentAt = -GAP;

    /** La lista completa de lo que se puede mandar. */
    static boolean allowed(int what, int value) {
        if (what == PROFILE) return value >= EqState.FIRST && value <= EqState.LAST;
        return (what == FRONT_REAR || what == LEFT_RIGHT) && value >= 0 && value <= EqState.EDGE;
    }

    private static boolean ready(Context c) { return TwEq.chipCode(TwEq.version) == '6' && Tw.present && CarProfile.orders(c); }

    /** Se abrió la página: lo que se sabía de antes ya no vale y se vuelve a preguntar. */
    static void open(Context c, Runnable changed) {
        reset();
        page = changed;
        ask(c);
        h.postDelayed(late, WAIT);
    }

    /** Se cerró: no queda nada esperando. */
    static void close(Runnable changed) {
        if (page != changed) return;
        page = null;
        reset();
    }

    private static void reset() {
        h.removeCallbacks(again);
        h.removeCallbacks(late);
        state = null;
        want = -1;
        silent = lost = false;
    }

    /** Pregunta cómo está. Antes de saber que el chip es ROHM no se pregunta ni eso. */
    static void ask(Context c) {
        if (page == null || state != null || !ready(c)) return;
        if (link == null && !failed) failed = (link = TwLink.open(TAG, "ecualizador", h, MSG)) == null;
        query();
        h.removeCallbacks(again);
        h.postDelayed(again, 1000);
    }

    /** Hay una orden en camino. */
    static boolean busy() { return want >= 0 && !lost; }

    /** Lo que hay que decir ahora; «» = nada. */
    static String note() {
        char k = TwEq.chipCode(TwEq.version);
        if (k != 0 && k != '6') return "Este chip de sonido no se maneja desde aquí";
        if (want >= 0) return lost ? "La pantalla no lo confirmó" : "Esperando a la pantalla…";
        return state != null ? "" : silent ? "La pantalla no contestó" : "Esperando a la pantalla…";
    }

    /** Pide un solo cambio, el que se tocó. false = no se mandó; la razón queda en el registro. */
    static boolean set(Context c, boolean stopped, int a, int value) {
        String no = !allowed(a, value) ? "no está en la lista" : page == null ? "la página no está abierta" : !stopped ? "el carro no está detenido"
            : !ready(c) || link == null ? "no es el chip o el carro" : state == null ? "no se sabe cómo está" : busy() || now() - sentAt < GAP ? "hay otra en camino"
            : state.value(a) == value ? "ya está así" : a != PROFILE && value != EqState.CENTER && Math.abs(value - state.value(a)) != 1 ? "es más de un paso" : null;
        if (no != null) { Log.w(TAG, "orden rechazada, " + a + " = " + value + ": " + no); return false; }
        what = a; want = value; lost = false;
        sentAt = now();
        write(a, value);
        h.removeCallbacks(again);
        h.removeCallbacks(late);
        h.postDelayed(again, 400);
        h.postDelayed(again, 1200);
        h.postDelayed(late, WAIT);
        page.run();
        return true;
    }

    private static long now() { return android.os.SystemClock.elapsedRealtime(); }

    /** El único envío que cambia algo. */
    private static void write(int a, int value) {
        if (link == null || !allowed(a, value)) return;
        Log.i(TAG, "orden " + a + " = " + value);
        link.write(MSG, a, value);
    }

    /** 255 es pregunta: no cambia nada. */
    private static void query() { if (link != null) link.write(MSG, ASK); }

    private static final Handler h = new Handler(Looper.getMainLooper()) {
        @Override public void handleMessage(Message m) {
            if (m.what != MSG || !(m.obj instanceof byte[]) || page == null) return;
            byte[] b = (byte[]) m.obj;
            EqState s = EqState.parse(b);
            if (s == null || state == null) {
                StringBuilder o = new StringBuilder();
                for (byte x : b) o.append(String.format(Locale.US, "%02X ", x & 0xFF));
                Log.i(TAG, (s == null ? "ajustes que no se entienden: " : "ajustes: ") + o);
            }
            if (s == null) return;
            state = s;
            if (want >= 0 && s.value(what) == want) { want = -1; lost = false; }   // también si contestó tarde
            page.run();
        }
    };

    private static final Runnable again = new Runnable() { public void run() { if (page != null && (state == null || busy())) query(); } };

    private static final Runnable late = new Runnable() { public void run() {
        if (page == null) return;
        if (want >= 0) lost = true;
        silent = state == null;
        page.run();
    } };
}
