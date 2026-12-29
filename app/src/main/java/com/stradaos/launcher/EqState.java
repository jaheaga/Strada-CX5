package com.stradaos.launcher;

/**
 * Fork: lo que contesta la unidad por 0x0101 con el chip ROHM: perfil, ganancia de las 16 bandas y balance. Solo traduce los bytes, sin
 * Android. Con otro largo o valores que no cuadran no se adivina nada: no hay lectura.
 */
final class EqState {
    /** Medido en la unidad: 52 bytes. Otro chip manda otra cosa. */
    private static final int LENGTH = 52, BANDS = 16;
    static final int CUSTOM = 1, FIRST = 6;
    /** Los perfiles de fábrica, del 6 al 13. */
    static final String[] NAMES = {"Plano", "Jazz", "Pop", "Clásica", "Rock", "Suave", "Voz", "Metal"};
    static final int LAST = FIRST + NAMES.length - 1;
    /** Del balance: 0 a 18, con el centro en 9. */
    static final int CENTER = 9, EDGE = 18;
    /** La frecuencia de cada banda, según la tabla de la app de fábrica. */
    static final String[] HZ = {"20", "50", "80", "125", "200", "315", "500", "800", "1k", "1,3k", "2k", "3,2k", "5k", "8k", "12,5k", "16k"};

    final int profile;
    /** dB de cada banda. En el perfil propio la app de fábrica usa otro cero (12 y no 14): ahí la curva es aproximada. */
    final int[] db;
    /** 0 adelante y 18 atrás; 0 izquierda y 18 derecha. */
    final int frontRear, leftRight;

    private EqState(int profile, int[] db, int frontRear, int leftRight) {
        this.profile = profile; this.db = db; this.frontRear = frontRear; this.leftRight = leftRight;
    }

    /** null = no se entiende. */
    static EqState parse(byte[] b) {
        if (b == null || b.length != LENGTH) return null;
        int p = b[0] & 0xFF, fr = b[EqLink.FRONT_REAR] & 0xFF, lr = b[EqLink.LEFT_RIGHT] & 0xFF;
        if (p != CUSTOM && (p < FIRST || p > LAST) || fr > EDGE || lr > EDGE) return null;
        int zero = p == CUSTOM ? 12 : 14;
        int[] db = new int[BANDS];
        for (int i = 0; i < BANDS; i++) {
            int v = b[1 + i] & 0xFF;
            if (v > 28) return null;
            db[i] = v - zero;
        }
        return new EqState(p, db, fr, lr);
    }

    boolean custom() { return profile == CUSTOM; }

    String name() { return custom() ? "Personalizado" : NAMES[profile - FIRST]; }

    /** Lo que informa la unidad de algo que se puede cambiar (EqLink.PROFILE, FRONT_REAR o LEFT_RIGHT). */
    int value(int what) { return what == EqLink.PROFILE ? profile : what == EqLink.FRONT_REAR ? frontRear : leftRight; }
}
