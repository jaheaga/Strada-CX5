package com.stradaos.launcher;

/**
 * Fork: si se sabe de verdad cómo está la reversa, para contárselo a StradaCaller (ver CuidaLlamadas y TemaProvider). La unidad
 * solo avisa los cambios, así que al arrancar no se sabe. Se sabe cuando:
 * - llega 0x9F1C, el aviso visto en esta unidad: manda sobre lo demás;
 * - el 0x020B dice «puesta» (si dice «quitada» no basta);
 * - sin ningún aviso, el carro lleva 3 s a más de 15 km/h: no está puesta.
 * No se olvida al dormir la pantalla: mientras StradaAuto siga abierta, el siguiente cambio llega. Con el proceso nuevo, se empieza de cero.
 */
final class ReversaSabida {
    private ReversaSabida() { }

    private static final float FAST = 15;
    private static final long FOR = 3000, GAP = 4000;
    private static boolean heard, said, other, moved;
    private static long fastAt, lastAt;
    /** Las lee TemaProvider desde otro hilo: 0 = no se sabe, 1 = quitada, 2 = puesta. */
    private static volatile int state;

    /** Se llama en el hilo principal cuando cambia lo que se sabe. */
    static Runnable onChange;

    static boolean known() { return state != 0; }
    static boolean on() { return state == 2; }

    /** Aviso de la unidad; «real» = 0x9F1C. */
    static void message(boolean real, boolean reverse) {
        if (real) { heard = true; said = reverse; other = false; }
        else other = reverse;
        settle();
    }

    /** Velocidad de ahora (NaN = sin dato), cada segundo y medio mientras no se sepa. */
    static void speed(float kmh, long now) {
        if (!(kmh > FAST)) { fastAt = 0; return; }
        if (fastAt == 0 || now - lastAt > GAP) fastAt = now;
        lastAt = now;
        if (now - fastAt >= FOR && !moved) { moved = true; settle(); }
    }

    private static void settle() {
        int v = said || other ? 2 : heard || moved ? 1 : 0;
        if (v == state) return;
        state = v;
        if (onChange != null) onChange.run();
    }
}
