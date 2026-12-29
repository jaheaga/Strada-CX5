package com.stradaos.launcher;

/** Fork: el consumo en la unidad que se escoja. Sirve igual si lo informa el carro o si lo calcula el escáner. */
final class CarFuel {
    private CarFuel() { }

    /** Unidades del consumo (preferencia «cx5_fuel»). El galón es el de Estados Unidos, que es el que se usa en Colombia. */
    static final String[] UNITS = {"km/L", "km/gal", "L/100 km"};
    private static final float GALLON = 3.785412f;

    /** l100: litros cada 100 km. */
    static String text(float l100, int unit) {
        if (Float.isNaN(l100) || l100 <= 0) return "Sin dato";
        float kml = 100 / l100, v = unit == 1 ? kml * GALLON : unit == 2 ? l100 : kml;
        return String.format(I18n.loc, "%.1f %s", v, UNITS[unit < 0 || unit > 2 ? 0 : unit]);
    }
    /** De la unidad elegida a litros cada 100 km. */
    static float toL100(float v, int unit) { return v <= 0 ? Float.NaN : unit == 2 ? v : 100 / (unit == 1 ? v / GALLON : v); }
}
