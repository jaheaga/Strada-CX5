package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

/**
 * Fork: qué carro es este y qué tiene. Se reconoce, en este orden, por el código de la caja CAN (558 = CX-5), por la marca que dice el
 * VIN leído con el escáner y, si nada de eso se sabe, por lo que se escogió en «Tu vehículo». Del VIN solo se guarda la marca.
 *
 * Lo que viene del carro o le llega al carro pide la caja 558 y que el VIN, si se conoce, no diga que es de otra marca. Escogerlo a mano
 * cambia el nombre y los datos generales, nunca eso. Va en un archivo aparte porque es de ESTA pantalla: no se copia a otra.
 */
final class CarProfile {
    private CarProfile() { }

    static final int OTHER = 0, CX5 = 1, LOGAN = 2;
    static final String[] NAMES = {"Otro", "Mazda CX-5", "Renault Logan"};

    /** Lo que puede tener: datos por la caja CAN, ajustes propios, Bose, aceite de la caja, y la lista de computadores (fallas y llantas). */
    static final int CAN = 1, SETTINGS = 2, BOSE = 4, GEARBOX = 8, MODULES = 16;
    /** Por carro, con su caja CAN confirmada. El Logan no tiene. */
    private static final int[] HAS = {0, CAN | SETTINGS | BOSE | GEARBOX | MODULES, 0};
    /** Litros del tanque; 0 = no se sabe. CX-5 AWD (ficha); el del Logan es el de catálogo. */
    private static final float[] TANK = {0, 58, 50};
    /** Unidad de consumo si no se ha escogido (CarFuel.UNITS). */
    private static final int[] FUEL_UNIT = {0, 0, 1};

    static final String MAZDA = "mazda", RENAULT = "renault", FOREIGN = "otra";
    private static final String BOX_CX5 = "558", PREFS = "car_profile", MAKER = "maker", CHOSEN = "chosen", TAG = "CarProfile";
    static final int AUTO = -1;

    // ── La decisión, sin Android: box = código de la caja (null = no hay), maker = marca del VIN (null = no se sabe) ──

    /** La única condición para hablarle al carro. Lo escogido a mano ni siquiera entra aquí. */
    static boolean orders(String box, String maker) { return BOX_CX5.equals(box) && (maker == null || MAZDA.equals(maker)); }

    static int which(String box, String maker, int chosen) {
        if (orders(box, maker) || MAZDA.equals(maker)) return CX5;
        if (RENAULT.equals(maker)) return LOGAN;
        return chosen > OTHER && chosen < NAMES.length ? chosen : OTHER;
    }

    static int caps(String box, String maker, int chosen) { return orders(box, maker) ? HAS[which(box, maker, chosen)] : 0; }

    /**
     * La marca por las tres primeras letras del VIN; null si lo leído no parece un VIN. Se exige que esté bien porque de esto depende que
     * se le pueda hablar al carro: con dos computadores contestando a la vez los pedazos se mezclan y el final sale repetido.
     */
    static String maker(String vin) {
        if (vin == null || !vin.matches("[A-HJ-NPR-Z0-9]{13}[0-9]{4}") || vin.substring(3, 10).equals(vin.substring(10))) return null;
        String w = vin.substring(0, 3);
        // JM es de varias marcas japonesas: JMA, JMB y JMY son Mitsubishi
        if (w.matches("JM[0-9Z]|3M[DVZ]|1YV|4F[24]|7MM|MM[678]|LVR|9FC")) return MAZDA;
        return w.matches("VF[12]|93Y|9FB|8A1|X7L|UU1|VS5|KNM|MEE") ? RENAULT : FOREIGN;
    }

    // ── Con la pantalla ──

    private static Boolean topway;
    private static String told = "";

    private static String box(Context c) {
        if (Build.VERSION.SDK_INT < 21) return null;
        try {
            if (topway == null) {
                try { c.getPackageManager().getPackageInfo("com.tw.service", 0); topway = true; }
                catch (android.content.pm.PackageManager.NameNotFoundException e) { topway = false; }
            }
            String id = topway ? android.provider.Settings.System.getString(c.getContentResolver(), "MCUID") : null;
            if (!String.valueOf(id).equals(told)) { told = String.valueOf(id); Log.i(TAG, "caja CAN: " + id); }
            return id;
        } catch (Throwable e) { return null; }
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, 0); }
    private static String maker(Context c) { return prefs(c).getString(MAKER, null); }

    static int chosen(Context c) { return prefs(c).getInt(CHOSEN, AUTO); }
    static void choose(Context c, int car) { prefs(c).edit().putInt(CHOSEN, car).apply(); }

    static int current(Context c) { return which(box(c), maker(c), chosen(c)); }
    static boolean has(Context c, int what) { return (caps(box(c), maker(c), chosen(c)) & what) != 0; }
    static boolean orders(Context c) { return orders(box(c), maker(c)); }
    /** Se reconoció solo, sin escogerlo. */
    static boolean found(Context c) { return which(box(c), maker(c), AUTO) != OTHER; }
    /** La caja dice CX-5 y el VIN dice otra marca. */
    static boolean conflict(Context c) { return BOX_CX5.equals(box(c)) && !orders(c); }

    /** La tarjeta del inicio es la de los datos; si no se sabe qué carro es, la de la foto, como en StradaOS. */
    static boolean card(Context c) { return current(c) != OTHER; }

    static float tank(Context c) { return TANK[current(c)]; }
    static int fuelUnit(Context c) { return FUEL_UNIT[current(c)]; }

    /** Se llama en el hilo principal cuando el VIN cambia lo que se sabía. */
    static volatile Runnable onChange;

    /** En el hilo del escáner, al conectar. Solo queda la marca; el VIN no se guarda ni se anota. */
    static void heard(Context c, String vin) {
        String m = maker(vin);
        if (c == null || m == null || m.equals(maker(c))) return;
        int was = current(c);
        boolean could = orders(c);
        prefs(c).edit().putString(MAKER, m).apply();
        Log.i(TAG, "marca por el escáner: " + m);
        Runnable r = onChange;
        if (r != null && (was != current(c) || could != orders(c))) new android.os.Handler(android.os.Looper.getMainLooper()).post(r);
    }
}
