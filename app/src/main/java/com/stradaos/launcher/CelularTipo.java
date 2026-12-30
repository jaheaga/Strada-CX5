package com.stradaos.launcher;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Fork: si un celular es Android o iPhone, por el nombre que tiene puesto y por el fabricante de su dirección de Bluetooth. Solo
 * contesta con un indicio claro y sin contradicciones; si no, UNKNOWN. Que una dirección no esté en las listas no es indicio de nada: puede ser nueva. No depende de Android.
 */
final class CelularTipo {
    static final int UNKNOWN = 0, ANDROID = 1, IPHONE = 2;
    private static final int BOTH = 3;

    private static final Pattern APPLE = Pattern.compile("iphone");
    /** Marcas y modelos. «vivo», «poco», «honor», «moto» y «tecno» también son palabras: solo cuentan con el modelo al lado. */
    private static final Pattern OTHER = Pattern.compile("\\b(android|samsung|galaxy|xiaomi|redmi|huawei|motorola|oneplus|oppo|realme|infinix"
        + "|pixel \\d\\w*|poco [cfmx]\\d+\\w*|moto ?[cegxz]\\d+\\w*|moto edge|honor (\\d+|x\\d+|magic)\\w*|vivo [stvxy]\\d+\\w*|tecno (spark|camon|pova|phantom|pop)|sm-[a-z]\\d{3}\\w*)\\b");

    private final byte[] iphone, android;

    /** Comienzos de dirección de 3 bytes, en orden (ver .github/scripts/cx5/fabricantes.py). */
    CelularTipo(byte[] iphone, byte[] android) { this.iphone = iphone; this.android = android; }

    int of(String name, String address) {
        int n = byName(name), a = byAddress(address);
        if (n == BOTH || n != UNKNOWN && a != UNKNOWN && n != a) return UNKNOWN;
        return n != UNKNOWN ? n : a;
    }

    static int byName(String name) {
        String s = name == null ? "" : name.toLowerCase(Locale.ROOT).replace('_', ' ');
        return (OTHER.matcher(s).find() ? ANDROID : 0) | (APPLE.matcher(s).find() ? IPHONE : 0);
    }

    int byAddress(String address) {
        String h = clean(address);
        if (h.length() == 0) return UNKNOWN;
        int p = Integer.parseInt(h.substring(0, 6), 16);
        if ((p >> 16 & 3) != 0) return UNKNOWN;      // al azar o de grupo: no dice quién la hizo
        return has(iphone, p) ? IPHONE : has(android, p) ? ANDROID : UNKNOWN;
    }

    /** Los 12 dígitos en mayúsculas, venga con dos puntos o sin ellos; vacío si no es una dirección. */
    static String clean(String address) {
        String h = address == null ? "" : address.trim().replaceAll("[:\\- ]", "").toUpperCase(Locale.ROOT);
        return h.matches("[0-9A-F]{12}") && !h.equals("000000000000") && !h.equals("FFFFFFFFFFFF") ? h : "";
    }

    private static boolean has(byte[] l, int p) {
        int a = 0, b = l.length / 3 - 1;
        while (a <= b) {
            int c = (a + b) >>> 1, v = (l[c * 3] & 255) << 16 | (l[c * 3 + 1] & 255) << 8 | l[c * 3 + 2] & 255;
            if (v == p) return true;
            if (v < p) a = c + 1; else b = c - 1;
        }
        return false;
    }
}
