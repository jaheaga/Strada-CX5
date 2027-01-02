package com.stradaos.launcher;

import android.os.SystemClock;

/**
 * Fork: lo que se le ha pedido cambiar al carro y si ya lo confirmó. Lo que se muestra como elegido es siempre lo que informa el carro;
 * aquí solo se sabe si hay algo en camino o si se quedó sin respuesta. Una orden a la vez. Todo en el hilo principal.
 */
final class CarSets {
    private CarSets() { }

    /** Cuánto se espera al carro, y cuánto se deja a la vista que no contestó. */
    static final long WAIT = 3000, TELL = 20000;

    private static int group = -1, item = -1, want = -1;
    private static long since;
    private static boolean lost;

    /** Hay una orden en camino. */
    static boolean busy() { settle(); return want >= 0 && !lost; }

    static void sent(int g, int k, int value) {
        group = g; item = k; want = value; lost = false;
        since = SystemClock.elapsedRealtime();
    }

    static void clear() { group = item = want = -1; lost = false; }

    /** Queda algo por confirmar, o por decir que no se confirmó. */
    static boolean pending() { settle(); return want >= 0; }

    /** El renglón de abajo de esa opción; null = nada que decir. */
    static String note(int g, int k) {
        settle();
        if (want < 0 || g != group || k != item) return null;
        return lost ? "El carro no lo confirmó" : "Esperando al carro…";
    }

    private static void settle() {
        if (want < 0) return;
        if (MazdaCar.heardAt(MazdaOptions.message(group, item)) >= since && MazdaOptions.current(group, item) == want) clear();   // también si contestó tarde
        else if (SystemClock.elapsedRealtime() - since >= TELL) clear();
        else if (SystemClock.elapsedRealtime() - since >= WAIT - 50) lost = true;
    }
}
