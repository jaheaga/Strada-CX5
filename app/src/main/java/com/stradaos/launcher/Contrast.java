package com.stradaos.launcher;

/** Fork: que lo escrito se lea sobre su fondo: contraste entre dos colores y el acento ajustado para cumplirlo. */
final class Contrast {
    private Contrast() { }

    /** Fork: luminancia y contraste según WCAG. */
    private static double lum(int c) {
        double r = 0;
        for (int i = 0; i < 3; i++) {
            double v = (c >> (16 - 8 * i) & 0xFF) / 255.0;
            r += (i == 0 ? 0.2126 : i == 1 ? 0.7152 : 0.0722) * (v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4));
        }
        return r;
    }
    static double contrast(int a, int b) { double x = lum(a), y = lum(b); return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05); }

    /** Fork: el mismo color, llevado hacia el blanco o el negro lo justo para que se distinga de «on» (4,5). */
    static int readable(int c, int on) {
        int to = lum(on) < 0.18 ? 255 : 0;
        for (int k = 0; k <= 20; k++) {
            float f = k / 20f;
            int o = 0xFF000000;
            for (int sh = 0; sh <= 16; sh += 8) o |= Math.round((c >> sh & 0xFF) * (1 - f) + to * f) << sh;
            if (contrast(o, on) >= 4.5) return o;
        }
        return to == 255 ? 0xFFFFFFFF : 0xFF000000;
    }

    /** Fork: el acento como fondo de un texto blanco, y como texto sobre una tarjeta. */
    static int accentFill() { return readable(Main.RED, 0xFFFFFFFF); }
    static int amber() { return readable(ObdDialogs.AMBER, Main.CARD); }
    static int accentText() { return readable(Main.RED, Main.CARD); }
}
