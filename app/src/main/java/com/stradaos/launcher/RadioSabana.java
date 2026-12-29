package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.SystemClock;

import java.io.InputStream;

/**
 * Fork: las emisoras FM de Bogotá y la Sabana, con su logo dentro de la app: nombre y logo salen con solo el dial, sin internet y
 * aunque la señal llegue sin RDS. En el resto del país se buscan en línea (RadioLogo).
 *
 * Diales y municipios: listado de emisoras del MinTIC, noviembre de 2026 (mintic.gov.co/portal/maparadio); los nombres que esa lista
 * trae atrasados, de https://es.wikipedia.org/wiki/Anexo:Emisoras_de_Bogot%C3%A1. Logos: de la página de cada emisora y, donde no
 * tiene, de su ficha en un directorio (99.9 fue W Radio hasta enero de 2026; Caracol Estéreo sale con la imagen de Caracol Radio); son marcas de sus dueños y aquí solo las identifican. Sin logo = no hay uno que sirva.
 */
final class RadioSabana {
    private RadioSabana() { }

    /** Dial, nombre, cómo se reconoce en el RDS (sin espacios ni tildes; «|» separa varias), logo, desde dónde transmite y hasta cuántos km. */
    private static final String[][] FM = {
        {"8890", "Radio Uno", "uno", "radiouno.png", "4.65", "-74.08", "70"},
        {"8990", "Blu Radio", "blu", "blu.png", "4.65", "-74.08", "70"},
        {"9040", "LAUD Estéreo", "laud", "laud.png", "4.65", "-74.08", "70"},
        {"9090", "La Mega", "mega", "lamega.png", "4.65", "-74.08", "70"},
        {"9190", "Javeriana Estéreo", "javer", "javeriana.png", "4.65", "-74.08", "70"},
        {"9240", "Radio Policía Nacional", "polic", "", "4.65", "-74.08", "70"},
        {"9290", "Mix Radio", "mix", "mix.png", "4.65", "-74.08", "70"},
        {"9340", "Colombia Estéreo", "colom", "", "4.65", "-74.08", "70"},
        {"9390", "La FM Plus", "lafm", "lafmplus.png", "4.65", "-74.08", "70"},
        {"9490", "La FM", "lafm", "lafm.png", "4.65", "-74.08", "70"},
        {"9540", "Radio Nacional de Colombia", "nacion", "radionacional.png", "4.65", "-74.08", "70"},
        {"9590", "Radio Nacional de Colombia", "nacion", "radionacional.png", "4.65", "-74.08", "70"},
        {"9690", "La Kalle", "kalle", "lakalle.png", "4.65", "-74.08", "70"},
        {"9740", "Bésame", "besame", "besame.jpg", "4.65", "-74.08", "70"},
        {"9790", "Radioacktiva", "radioa", "radioacktiva.png", "4.65", "-74.08", "70"},
        {"9850", "Radio UNAL", "un", "unal.png", "4.65", "-74.08", "70"},
        {"9910", "Radiónica", "radion", "radionica.png", "4.65", "-74.08", "70"},
        {"9990", "Caracol Estéreo", "carac|wradio", "caracol.png", "4.65", "-74.08", "70"},
        {"10040", "Los 40", "40", "los40.png", "4.65", "-74.08", "70"},
        {"10090", "Caracol Radio", "carac", "caracol.png", "4.65", "-74.08", "70"},
        {"10190", "Candela Estéreo", "cande", "candela.png", "4.65", "-74.08", "70"},
        {"10290", "Tropicana", "tropi", "tropicana.png", "4.65", "-74.08", "70"},
        {"10390", "La X", "lax", "lax.png", "4.65", "-74.08", "70"},
        {"10440", "Alerta Bogotá", "alert", "alerta.png", "4.65", "-74.08", "70"},
        {"10490", "Vibra", "vibra", "vibra.png", "4.65", "-74.08", "70"},
        {"10540", "El Sol", "sol", "elsol.png", "4.65", "-74.08", "70"},
        {"10590", "Olímpica Stereo", "olimp", "olimpica.png", "4.65", "-74.08", "70"},
        {"10690", "HJUT", "hjut", "hjut.png", "4.65", "-74.08", "70"},
        {"10790", "Minuto de Dios Radio", "minut", "minutodedios.png", "4.65", "-74.08", "70"},
        {"9630", "Esperanza Radio", "espera", "esperanza.png", "5.02", "-74.00", "35"},
        {"10740", "Catedral Stereo", "cated", "catedral.jpg", "5.02", "-74.00", "15"},
        {"10340", "La Joya", "joya", "lajoya.jpg", "4.92", "-74.03", "35"},
        {"10640", "Luna Estéreo", "luna", "luna.png", "4.86", "-74.06", "22"},
        {"9950", "El Dorado Radio", "dorado", "eldorado.png", "4.99", "-73.87", "45"},
        {"9560", "Sopó Radio", "sopo", "", "4.91", "-73.94", "35"},
        {"8830", "La Voz del Agua", "agua", "", "5.06", "-73.98", "15"},
        {"10780", "Radio Viva", "viva", "", "5.07", "-73.88", "15"},
        {"9440", "Alegría FM", "alegr", "", "4.97", "-73.91", "15"},
        {"9160", "Asivag Estéreo", "asivag", "", "4.99", "-73.87", "15"},
        {"10740", "Angelus Stereo", "angel", "", "5.04", "-73.80", "15"},
        {"9440", "Roca Estéreo", "roca", "", "5.10", "-73.80", "15"},
        {"10640", "Guatavita FM", "guatav", "", "4.94", "-73.83", "15"},
        {"8830", "Tabio Estéreo", "tabio", "", "4.92", "-74.09", "15"},
        {"9440", "Subachoque Estéreo", "subac", "", "4.93", "-74.17", "15"},
        {"8810", "Teusacá Radio", "teusac|calera", "", "4.72", "-73.97", "25"},
        {"10130", "La Calera FM", "calera", "", "4.72", "-73.97", "15"},
        {"10240", "T Radio", "tradio", "", "5.20", "-73.89", "30"},
        {"9440", "Bacatá Stereo", "bacat", "", "4.72", "-74.21", "15"},
        {"10640", "Asoam Stereo", "asoam", "asoam.jpg", "4.71", "-74.23", "15"},
        {"8830", "Oasis Estéreo", "oasis", "", "4.73", "-74.26", "15"},
        {"9640", "Cundinamarca Stereo", "cundi", "", "4.73", "-74.26", "35"},
        {"9140", "Vilmar Stereo", "vilmar", "vilmar.png", "4.81", "-74.35", "35"},
        {"10740", "Radio Rumbo", "rumbo", "", "4.58", "-74.22", "12"},
        {"9440", "Cajicá Radio Internacional", "cajic", "", "4.92", "-74.03", "15"},
        {"9440", "La Exitosa Radio", "exitos", "", "4.87", "-74.14", "15"},
        {"10740", "Majuy Estéreo", "majuy", "", "4.81", "-74.10", "15"},
        {"9550", "Tu 95.5 FM", "tu95|presenc", "tu955.png", "4.65", "-74.06", "8"},
        {"9440", "Vientos Stereo", "viento", "", "4.55", "-74.11", "8"},
        {"10640", "Radio Sur", "sur", "", "4.59", "-74.16", "8"},
        {"10140", "Alternativa Estéreo", "altern", "", "4.59", "-74.16", "10"},
        {"10760", "Radio Buena", "buena", "", "4.73", "-74.34", "15"},
        {"8830", "Siba Stereo", "siba", "", "4.49", "-74.26", "15"},
        {"8830", "Choachí FM Stereo", "choach", "", "4.53", "-73.92", "15"},
        {"8930", "La Consentida", "consen", "", "5.15", "-73.68", "25"},
        {"10230", "Cristalina Estéreo", "cristal", "", "4.63", "-74.46", "25"},
        {"9440", "Radio Unilatina", "unilat", "", "4.81", "-74.35", "12"},
        {"8840", "Suba al Aire", "suba", "", "4.74", "-74.08", "8"},
        {"8840", "Ambiente Stereo", "ambien", "ambiente.png", "4.62", "-74.11", "8"},
        {"9440", "La Norte FM", "norte", "", "4.72", "-74.05", "8"}};

    static final class Station {
        final String name, logo;
        Station(String name, String logo) { this.name = name; this.logo = logo; }
    }

    private static final long EVERY = 60000;
    private static long checkedAt;      // 0 = nunca
    private static int sureFreq;        // dial en el que el RDS ya confirmó cuál es
    private static String[] sure;
    private static double[] here;

    /** La de ese dial que transmite más cerca; null = no se sabe, estamos lejos o el RDS dice que es otra. Hilo principal. */
    static Station at(Context c, int freq, String rds) {
        if (freq != sureFreq) sure = null;
        String r = null;
        String[] best = null;
        float near = 0;
        for (String[] s : FM) {
            if (Integer.parseInt(s[0]) != freq) continue;
            if (r == null) r = CoverFetch.norm(rds).replaceAll("[^a-z0-9]", "");
            if (r.length() >= 3 && !says(r, s[2])) continue;
            float km = km(c, s);
            if (km <= Integer.parseInt(s[6]) && (best == null || km < near)) { best = s; near = km; }
        }
        if (best == null) {   // ya se supo cuál es: lo que manda ahora es un lema o una canción. Salvo que el carro ya esté lejos
            if (sure == null || km(c, sure) > Integer.parseInt(sure[6])) return null;
            best = sure;
        } else if (r.length() >= 3) { sureFreq = freq; sure = best; }
        return new Station(best[1], best[3]);
    }

    private static boolean says(String rds, String keys) {
        for (String k : keys.split("\\|")) if (rds.contains(k)) return true;
        return false;
    }

    private static float km(Context c, String[] s) {
        double[] at = where(c);
        return at == null ? Float.MAX_VALUE : RadioLogo.km(at, Double.parseDouble(s[4]), Double.parseDouble(s[5]));
    }

    static double[] place(Context c) { return c == null ? null : where(c); }

    /** Recién encendido no hay ubicación: vale la última, guardada en la unidad con 1 km de precisión. */
    private static double[] where(Context c) {
        long now = SystemClock.elapsedRealtime();
        if (checkedAt > 0 && now - checkedAt < (here != null ? EVERY : 5000)) return here;
        checkedAt = now;
        SharedPreferences p = c.getSharedPreferences("launcher", Context.MODE_PRIVATE);
        double[] at = RadioLogo.where(c);
        if (at == null) {
            if (here == null && p.contains("cx5_radio_lat")) here = new double[]{p.getFloat("cx5_radio_lat", 0), p.getFloat("cx5_radio_lon", 0)};
        } else {
            at = new double[]{Math.round(at[0] * 100) / 100.0, Math.round(at[1] * 100) / 100.0};
            if (here == null || at[0] != here[0] || at[1] != here[1])
                p.edit().putFloat("cx5_radio_lat", (float) at[0]).putFloat("cx5_radio_lon", (float) at[1]).apply();
            here = at;
        }
        return here;
    }

    static Bitmap logo(Context c, String file) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        if (!read(c, file, o, null)) return null;
        o.inJustDecodeBounds = false;
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 700) o.inSampleSize *= 2;
        Bitmap[] b = new Bitmap[1];
        return read(c, file, o, b) ? b[0] : null;
    }

    private static boolean read(Context c, String file, BitmapFactory.Options o, Bitmap[] to) {
        try {
            InputStream in = c.getAssets().open("radio/" + file);
            try { Bitmap b = BitmapFactory.decodeStream(in, null, o); if (to != null) to[0] = b; } finally { in.close(); }
            return true;
        } catch (Exception e) { return false; }
    }
}
