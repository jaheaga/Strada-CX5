package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.util.Log;

/**
 * Fork: qué carro es este y qué tiene. Manda el código de la caja CAN (558 = CX-5). Sin ella, lo que se escogió en «Tu vehículo» y, en
 * «Automático», la marca que dice el VIN leído con el escáner. Del VIN solo se guarda la marca.
 *
 * Lo que viene del carro o le llega al carro pide la caja 558 y que el VIN no diga con seguridad que es de otra marca. Escogerlo a mano
 * cambia el nombre y los datos generales, nunca eso. Va en un archivo aparte porque es de ESTA pantalla: no se copia a otra.
 *
 * El escáner es Bluetooth y puede estar en el carro de al lado: con la caja 558, lo que diga su VIN vale solo mientras siga conectado,
 * no se guarda, y «Este es mi carro» lo deja sin efecto. Una marca que no se conoce no dice nada.
 */
final class CarProfile {
    private CarProfile() { }

    static final int OTHER = 0, CX5 = 1, LOGAN = 2, MAZDA_ANY = 3;   // el último no se escoge: un Mazda sin saber cuál
    static final String[] NAMES = {"Otro", "Mazda CX-5", "Renault Logan", "Mazda"};

    /** Lo que puede tener: datos por la caja CAN, ajustes propios, Bose, aceite de la caja, y la lista de computadores (fallas y llantas). */
    static final int CAN = 1, SETTINGS = 2, BOSE = 4, GEARBOX = 8, MODULES = 16;
    /** Por carro, con su caja CAN confirmada. El Logan no tiene. */
    private static final int[] HAS = {0, CAN | SETTINGS | BOSE | GEARBOX | MODULES, 0, 0};
    /** Litros del tanque; 0 = no se sabe. CX-5 AWD (ficha); el del Logan es el de catálogo. */
    private static final float[] TANK = {0, 58, 50, 0};
    /** Unidad de consumo si no se ha escogido (CarFuel.UNITS). */
    private static final int[] FUEL_UNIT = {0, 0, 1, 0};

    static final String MAZDA = "mazda", RENAULT = "renault", FOREIGN = "otra";
    private static final String BOX_CX5 = "558", PREFS = "car_profile", MAKER = "maker", CHOSEN = "chosen", TAG = "CarProfile";
    static final int AUTO = -1;

    // ── La decisión, sin Android: box = código de la caja (null = no hay), maker = marca del VIN (null = no se sabe) ──

    /** La única condición para hablarle al carro. Lo escogido a mano ni siquiera entra aquí. */
    static boolean orders(String box, String maker) { return BOX_CX5.equals(box) && (maker == null || MAZDA.equals(maker)); }

    static int which(String box, String maker, int chosen) {
        if (orders(box, maker)) return CX5;
        // sin la caja, el escáner pudo haber estado un día en otro carro: lo que escogió la persona manda
        boolean picked = chosen >= OTHER && chosen <= LOGAN;
        if (picked && !BOX_CX5.equals(box)) return chosen;
        if (MAZDA.equals(maker)) return MAZDA_ANY;   // puede ser un 3 o un 2: otro tanque
        return RENAULT.equals(maker) ? LOGAN : picked ? chosen : OTHER;
    }

    static int caps(String box, String maker, int chosen) { return orders(box, maker) ? HAS[which(box, maker, chosen)] : 0; }

    /**
     * La marca por las tres primeras letras del VIN; null si lo leído no parece un VIN o si no se sabe de quién es. Se exige que esté bien porque de esto depende que
     * se le pueda hablar al carro: con dos computadores contestando a la vez los pedazos se mezclan y el final sale repetido.
     */
    static String maker(String vin) {
        if (vin == null || !vin.matches("[A-HJ-NPR-Z0-9]{13}[0-9]{4}") || vin.substring(3, 10).equals(vin.substring(10))) return null;
        String w = vin.substring(0, 3);
        // JM es de varias marcas japonesas: JMA, JMB y JMY son Mitsubishi
        if (w.matches("JM[0-9Z]|3M[DVZ]|1YV|4F[24]|7MM|MM[678]|LVR|9FC")) return MAZDA;
        if (w.matches("VF[12]|93Y|9FB|8A1|X7L|UU1|VS5|KNM|MEE")) return RENAULT;
        return w.matches(OTHERS) ? FOREIGN : null;
    }

    /** Las de otras marcas que se conocen bien. Lo que no esté aquí no cuenta como «de otra marca». */
    private static final String OTHERS = "WVW|WV[12]|3VW|9BW|8AW|WAU|WUA|TRU|TMB|VSS"          // Volkswagen, Audi, Skoda, Seat
        + "|JT[A-Z]|4T[13]|5TD|2T[123]|8AJ|9BR|MR0|JH[LMN]|1HG|2HG|5J6|93H"                     // Toyota, Honda
        + "|JN[1368]|1N[46]|3N[168]|94D|JM[ABEY]|MMB|JF[12]|4S[34]|JS[2A]|TSM"                 // Nissan, Mitsubishi, Subaru, Suzuki
        + "|KM[HF8]|9BH|MAL|KN[ACDE]|U5Y|3KP|1G[1CN]|2G1|3G[1N]|KL[14]|9BG|8AG|9GA"             // Hyundai, Kia, Chevrolet
        + "|1F[ATM]|2FM|3FA|WF0|9BF|8AF|WB[ASY]|WD[BCD]|W1[KN]|VF[37]|9BD|ZFA|1C4|1J4|SAL|YV1";   // Ford, BMW, Mercedes, Peugeot, Citroën, Fiat, Jeep…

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
    /** La marca del escáner conectado ahora y las tres letras de donde salió. Solo en memoria. */
    private static volatile String session, letters;
    /** Las letras de los VIN que se dijo que no valen («Este es mi carro»). Solo mientras la app siga abierta. */
    private static final java.util.Set<String> mine = new java.util.concurrent.CopyOnWriteArraySet<String>();

    /** Con la caja, solo cuenta el escáner de ahora; sin ella, sirve también lo último que se supo. */
    private static String maker(Context c) {
        String s = session;
        if (BOX_CX5.equals(box(c))) return s != null && mine.contains(String.valueOf(letters)) ? null : s;
        return s != null ? s : prefs(c).getString(MAKER, null);
    }

    static int chosen(Context c) { return prefs(c).getInt(CHOSEN, AUTO); }
    static void choose(Context c, int car) { prefs(c).edit().putInt(CHOSEN, car).apply(); }

    static int current(Context c) { return which(box(c), maker(c), chosen(c)); }
    static boolean has(Context c, int what) { return (caps(box(c), maker(c), chosen(c)) & what) != 0; }
    static boolean orders(Context c) { return orders(box(c), maker(c)); }
    /** Se reconoció solo y eso es lo que vale; sin la caja, solo en «Automático». */
    static boolean found(Context c) { return byBox(c) || chosen(c) == AUTO && current(c) != OTHER; }
    /** Lo dice la caja: escogerlo a mano no cambia nada. */
    static boolean byBox(Context c) { return orders(c); }
    /** Es la pantalla de un carro (Topway), aunque todavía no se sepa cuál: ni la caja sin contestar ni el VIN de otro carro lo cambian. */
    static boolean headUnit(Context c) { box(c); return Boolean.TRUE.equals(topway); }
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
        if (c == null || m == null) return;
        String w = vin.substring(0, 3);
        if (w.equals(letters)) return;
        int was = current(c);
        boolean could = orders(c);
        letters = w;
        session = m;
        if (!BOX_CX5.equals(box(c)) && !m.equals(prefs(c).getString(MAKER, null))) prefs(c).edit().putString(MAKER, m).apply();
        Log.i(TAG, "marca por el escáner: " + m);
        tell(c, was, could);
    }

    /** Se cerró la conexión con el escáner: lo que decía de la marca ya no vale. */
    static void ended(Context c) {
        if (c == null || session == null) return;
        int was = current(c);
        boolean could = orders(c);
        session = letters = null;
        tell(c, was, could);
    }

    /**
     * «Este es mi carro»: el VIN de ese otro carro deja de frenar al que dice la caja. No reemplaza a la caja: sin la 558 no sale nada,
     * se toque lo que se toque.
     */
    static void mine(Context c) {
        String w = letters;
        if (w == null) return;   // el escáner ya se fue: no hay nada que quitar, y lo dicho antes sigue valiendo
        int was = current(c);
        boolean could = orders(c);
        mine.add(w);
        tell(c, was, could);
    }

    private static void tell(Context c, int was, boolean could) {
        Runnable r = onChange;
        if (r != null && (was != current(c) || could != orders(c))) new android.os.Handler(android.os.Looper.getMainLooper()).post(r);
    }
}
