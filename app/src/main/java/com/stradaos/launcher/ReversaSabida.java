package com.stradaos.launcher;

/**
 * Fork: si se sabe de verdad cómo está la reversa, para contárselo a StradaCaller (ver CuidaLlamadas y TemaProvider). La unidad
 * solo avisa los cambios, así que al arrancar no se sabe. Se sabe cuando:
 * - llega 0x9F1C, el aviso visto en esta unidad: manda sobre lo demás;
 * - el 0x020B dice «puesta» (si dice «quitada» no basta);
 * - sin ningún aviso, el carro lleva 5 s a más de 30 km/h, con lecturas nuevas y seguidas, todas medidas después de encenderse la pantalla: no está puesta.
 * Al apagarse la pantalla se olvida: no está comprobado que los cambios lleguen mientras la unidad duerme o despierta. Hasta que
 * Android avise que se encendió, un «quitada» no se cree (pudo salir de antes de dormir) y un «puesta» sí, y al encenderse no se
 * borra: una reversa recién puesta nunca se pierde, y «quitada» solo vale si llega después. El ajuste
 * REVERSE_STATUS_FOR_PROTOCOL no sirve para saberlo: solo dice si com.tw.reverse tiene puesta la ventana de la cámara, y nadie
 * lo pone al día al arrancar. CamaraVista lo usa aparte, y solo para no estorbarle a la cámara. En StradaAuto, no saber vale igual
 * que «quitada» (el dueño, 31 dic. 2026): nada espera a que se use la reversa.
 */
final class ReversaSabida {
    private ReversaSabida() { }

    static final int UNKNOWN = 0, OFF = 1, ON = 2;
    private static final float FAST = 30, ACCURATE = 40;
    private static final long FOR = 5000, FRESH = 2000, GAP = 3500;
    private static final int READINGS = 3;
    private static boolean heard, said, other, moved, asleep;
    private static long fastAt, lastAt, awakeAt;
    private static int readings;
    private static volatile int state;

    /** Se llama en el hilo principal cuando cambia lo que se sabe. */
    static Runnable onChange;

    /** UNKNOWN, OFF u ON. Se puede leer desde cualquier hilo; quien use más de un dato, que lo lea una sola vez. */
    static int state() { return state; }

    /** Aviso de la unidad; «real» = 0x9F1C. */
    static void message(boolean real, boolean reverse) {
        if (real) { heard = !asleep || reverse; said = reverse; other = false; }
        else other = reverse;
        settle();
    }

    /**
     * Las dos velocidades y de cuándo es cada una: la del GPS, cuándo se midió (HoraGps); la del escáner, cuándo llegó (0 = no se sabe). Hace falta la del GPS: un escáner congelado repite la última como si
     * fuera nueva. Si el escáner también está fresco, vale la menor: tienen que estar de acuerdo. La del GPS cuenta con un error de
     * 40 m o menos; si no dice cuánto («accuracy» en 0), no cuenta.
     */
    static void speeds(float gps, long gpsAt, float accuracy, float scanner, long scannerAt, long now) {
        if (!(accuracy > 0 && accuracy <= ACCURATE)) return;
        boolean both = scannerAt > 0 && now - scannerAt < FRESH;
        speed(both ? Math.min(gps, scanner) : gps, gpsAt, now);
    }

    /** La última lectura de velocidad y de cuándo es. No cuenta la misma repetida, una más vieja que la anterior ni una de antes de despertar. */
    static void speed(float kmh, long readAt, long now) {
        if (asleep || readAt <= 0 || readAt > now || now - readAt >= FRESH || readAt <= lastAt || readAt <= awakeAt) return;
        boolean follows = readings > 0 && readAt - lastAt <= GAP;
        lastAt = readAt;
        if (!(kmh > FAST)) { readings = 0; return; }
        if (!follows) { readings = 0; fastAt = readAt; }
        if (++readings >= READINGS && readAt - fastAt >= FOR && !moved) { moved = true; settle(); }
    }

    /** La pantalla se apagó: hay que volver a saberlo. */
    static void forget() {
        asleep = true;
        heard = said = other = moved = false;
        readings = 0;
        settle();
    }

    static boolean asleep() { return asleep; }

    /** La pantalla se encendió: desde aquí se cree todo otra vez. */
    static void awake(long now) { asleep = false; awakeAt = now; readings = 0; }

    private static void settle() {
        int v = said || other ? ON : heard || moved ? OFF : UNKNOWN;
        if (v == state) return;
        state = v;
        if (onChange != null) onChange.run();
    }
}
