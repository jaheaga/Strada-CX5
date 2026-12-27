package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

/**
 * Fork: las emisoras FM de Bogotá por su dial, para poner nombre y logo aunque la señal llegue sin RDS (débil, bajo techo).
 * Diales y nombres: https://es.wikipedia.org/wiki/Anexo:Emisoras_de_Bogot%C3%A1 (27 dic. 2026). El logo es el de esa ficha de
 * radio-browser.info, mirado uno por uno: por nombre salían los de otra ciudad. «» = no hay uno que sirva; sale solo el nombre.
 */
final class RadioBogota {
    private RadioBogota() { }

    /** Dial, nombre, cómo se reconoce en el RDS (sin espacios ni tildes) y ficha del logo. */
    private static final String[][] FM = {
        {"8890", "Radio Uno", "uno", "00bcda2d-4a6a-4200-acd5-f552fa39ce20"},
        {"8990", "Blu Radio", "blu", "4a7dbaeb-13fb-4a1f-86d8-962990a5a874"},
        {"9040", "LAUD Estéreo", "laud", ""},
        {"9090", "La Mega", "mega", ""},
        {"9190", "Javeriana Estéreo", "javer", "ec7f4121-e05e-4553-9b71-8c6866924511"},
        {"9240", "Radio Policía Nacional", "polic", ""},
        {"9290", "Mix Radio", "mix", "1de0e115-28b0-11ea-aa0c-52543be04c81"},
        {"9340", "Colombia Estéreo", "colom", ""},
        {"9390", "La FM Plus", "lafm", "0f7240c6-a148-4540-83c0-fddee3e5fb9d"},
        {"9490", "La FM", "lafm", "4eecec99-c57a-4c6f-ae4a-931f91012de4"},
        {"9590", "Radio Nacional de Colombia", "nacion", ""},
        {"9690", "La Kalle", "kalle", ""},
        {"9740", "Bésame", "besame", "555c30fd-85c6-4cd9-87ed-4c733f655f3f"},
        {"9790", "Radioacktiva", "radioa", "bc36c5f0-7b45-479f-aa41-3caf3a912377"},
        {"9850", "Radio UNAL", "un", "c2f2a297-1f53-4cda-b032-2c1cf24a1d43"},
        {"9910", "Radiónica", "radion", "96168833-0601-11e8-ae97-52543be04c81"},
        {"9990", "Caracol Estéreo", "carac", ""},
        {"10040", "Los 40", "40", "bb03737b-2116-42c3-ae23-81de72bbf729"},
        {"10090", "Caracol Radio", "carac", "6a436cad-5aa9-4a8d-a879-7f8328749b3e"},
        {"10190", "Candela Estéreo", "cande", "9331156b-9600-4365-85ef-0842b80b925a"},
        {"10290", "Tropicana", "tropi", "dd971796-bfa4-41aa-92e2-193112947116"},
        {"10390", "La X", "lax", "0de5bbfc-01ba-42d7-a249-56a1fc286003"},
        {"10440", "Alerta Bogotá", "alert", ""},
        {"10490", "Vibra", "vibra", "becdf4a0-0786-4c93-92af-2408dbb7502e"},
        {"10540", "El Sol", "sol", "0eff90d1-e0e1-49b9-8068-3bd88be4c0b0"},
        {"10590", "Olímpica Stereo", "olimp", "c6d59222-e9e0-4c0e-a1b0-1b6372e21131"},
        {"10690", "HJUT", "hjut", "addfb213-3bdf-45e0-9bd1-cc5d62ddca6e"},
        {"10790", "Minuto de Dios Radio", "minut", ""}};

    static final class Station {
        final String name, uuid;
        Station(String name, String uuid) { this.name = name; this.uuid = uuid; }
    }

    private static long checkedAt;
    private static Boolean here;

    /** La emisora de ese dial; null = no se sabe, no estamos cerca de Bogotá o el RDS dice que es otra. Hilo principal. */
    static Station at(Context c, int freq, String rds) {
        for (String[] s : FM) if (Integer.parseInt(s[0]) == freq) {
            String r = CoverFetch.norm(rds).replaceAll("[^a-z0-9]", "");
            return near(c) && (r.length() < 3 || r.contains(s[2])) ? new Station(s[1], s[3]) : null;
        }
        return null;
    }

    /** A menos de 70 km, lo que alcanza una FM. Recién encendido no hay ubicación: vale la de la última vez. */
    private static boolean near(Context c) {
        long now = SystemClock.elapsedRealtime();
        if (here != null && now - checkedAt < 60000) return here;
        checkedAt = now;
        SharedPreferences p = c.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        double[] at = RadioLogo.where(c);
        boolean before = here != null ? here : p.getBoolean("cx5_radio_bogota", false);
        here = at == null ? before : RadioLogo.within(at, 4.65, -74.08);
        if (here != before) p.edit().putBoolean("cx5_radio_bogota", here).apply();
        return here;
    }
}
