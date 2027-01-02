package com.stradaos.launcher;

import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Fork: el margen del pitido repetido y la corrección del velocímetro se guardaban como un número suelto, en la unidad que se veía. Al cambiar de km/h
 * a mph, «+5» pasaba de 5 km/h a 5 mph (8 km/h) sin avisar. Ahora junto al número queda su unidad, y si se ve en la otra se convierte. El número
 * sigue donde estaba, para que una versión anterior lo entienda.
 */
final class EnSuUnidad {
    private EnSuUnidad() { }

    private static final String MARGIN = "road_limit_margin", OFFSET = "speed_offset", UNIT = "_unit";
    private static final float MI = 0.621371f;

    /** Lo guardado antes de esto está en la unidad de hoy: se anota al abrir y justo antes de cambiarla. */
    static void note(SharedPreferences p, boolean mph) {
        if (p.contains(MARGIN)) note(p, MARGIN, String.valueOf(p.getInt("road_limit_margin", 5)), mph);
        if (p.contains(OFFSET)) note(p, OFFSET, p.getString("speed_offset", "0"), mph);
    }

    /** Se anota con su número («kmh:5»): si no coinciden, lo cambió una versión anterior y vale lo que ella mostraba. */
    private static void note(SharedPreferences p, String k, String n, boolean mph) {
        if (!p.getString(k + UNIT, "").endsWith(":" + n)) p.edit().putString(k + UNIT, name(mph) + ":" + n).apply();
    }

    private static String name(boolean mph) { return mph ? "mph" : "kmh"; }

    private static int shown(SharedPreferences p, String k, int n, boolean mph) {
        return p.getString(k + UNIT, name(mph)).startsWith(name(mph)) ? n : Math.round(mph ? n * MI : n / MI);
    }

    static int margin(SharedPreferences p, boolean mph) {
        note(p, mph);
        return p.contains(MARGIN) ? Math.max(1, shown(p, MARGIN, p.getInt("road_limit_margin", 5), mph)) : 5;
    }

    static void margin(SharedPreferences p, boolean mph, int n) { p.edit().putInt("road_limit_margin", n).putString(MARGIN + UNIT, name(mph) + ":" + n).apply(); }

    /** «+5», «-3» o «+2%»: un porcentaje vale igual en las dos. */
    static String offset(SharedPreferences p, boolean mph) {
        note(p, mph);
        String o = p.getString("speed_offset", "0").trim();
        if (o.endsWith("%")) return o;
        int n;
        try { n = Integer.parseInt(o.startsWith("+") ? o.substring(1) : o); } catch (Throwable e) { return o; }
        n = shown(p, OFFSET, n, mph);
        return n > 0 ? "+" + n : String.valueOf(n);
    }

    static void offset(SharedPreferences p, boolean mph, String o) { p.edit().putString("speed_offset", o).putString(OFFSET + UNIT, name(mph) + ":" + o).apply(); }

    /** Las opciones, con la de hoy de primera si al convertirla no quedó ninguna igual: la lista no puede decir otra cosa. */
    static String[] with(String[] opts, String now) {
        if (Arrays.asList(opts).contains(now)) return opts;
        List<String> l = new ArrayList<String>(Arrays.asList(opts));
        l.add(0, now);
        return l.toArray(new String[0]);
    }
}
