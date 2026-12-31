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
        for (String k : new String[]{MARGIN, OFFSET}) if (p.contains(k) && !p.contains(k + UNIT)) p.edit().putString(k + UNIT, name(mph)).apply();
    }

    private static String name(boolean mph) { return mph ? "mph" : "kmh"; }

    private static int shown(SharedPreferences p, String k, int n, boolean mph) {
        String u = p.getString(k + UNIT, name(mph));
        return u.equals(name(mph)) ? n : Math.round(mph ? n * MI : n / MI);
    }

    static int margin(SharedPreferences p, boolean mph) {
        note(p, mph);
        return p.contains(MARGIN) ? Math.max(1, shown(p, MARGIN, p.getInt("road_limit_margin", 5), mph)) : 5;
    }

    static void margin(SharedPreferences p, boolean mph, int n) { p.edit().putInt("road_limit_margin", n).putString(MARGIN + UNIT, name(mph)).apply(); }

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

    static void offset(SharedPreferences p, boolean mph, String o) { p.edit().putString("speed_offset", o).putString(OFFSET + UNIT, name(mph)).apply(); }

    /** Las opciones, con la de hoy de primera si al convertirla no quedó ninguna igual: la lista no puede decir otra cosa. */
    static String[] with(String[] opts, String now) {
        if (Arrays.asList(opts).contains(now)) return opts;
        List<String> l = new ArrayList<String>(Arrays.asList(opts));
        l.add(0, now);
        return l.toArray(new String[0]);
    }
}
