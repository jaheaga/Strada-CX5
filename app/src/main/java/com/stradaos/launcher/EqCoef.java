package com.stradaos.launcher;

/**
 * Fork: los 20 bytes del filtro de una banda para el chip ROHM, con la fórmula de la app de fábrica (com.tw.eq). Todavía no se usa: es para
 * la curva propia, y ninguna orden sale de aquí. Un filtro mal calculado es ruido fuerte, por eso se comprueba aparte
 * (regression-jvm.sh).
 */
final class EqCoef {
    private EqCoef() { }

    /** Cinco enteros de 32 bits, primero el byte alto, cada número multiplicado por 2^27; a 48 kHz. */
    static byte[] band(double hz, double q, double db) {
        double a = Math.pow(10, db / 40), w = 2 * Math.PI * hz / 48000, al = Math.sin(w) * Math.pow(10, Math.abs(db) / 40) / (2 * q), a0 = 1 + al / a;
        double[] k = {(1 + al * a) / a0, -2 * Math.cos(w) / a0, (1 - al * a) / a0, 2 * Math.cos(w) / a0, -(1 - al / a) / a0};
        byte[] o = new byte[20];
        for (int i = 0; i < 5; i++) {
            int v = (int) (k[i] * (1 << 27));
            for (int j = 0; j < 4; j++) o[4 * i + j] = (byte) (v >> 24 - 8 * j);
        }
        return o;
    }
}
