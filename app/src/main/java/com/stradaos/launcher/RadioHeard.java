package com.stradaos.launcher;

import android.content.Context;
import android.util.Log;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Fork: lo que manda cada emisora por RDS, para comprobar con eso la lista de RadioSabana. Un renglón por dial, zona y texto distinto en
 * Android/data/…/files/emisoras-oidas.txt; la zona va redondeada a 0,1° (unos 11 km) porque un mismo dial es otra emisora en otro
 * municipio. No sale de la unidad.
 */
final class RadioHeard {
    private RadioHeard() { }

    /** Hay emisoras que pasan canciones y lemas: con unos cuantos basta para reconocerla. */
    private static final int PER_DIAL = 8, LINES = 600;
    private static Set<String> seen;
    /** Lo ya pedido: unas emisoras alternan textos cada 3 segundos. Hilo principal. */
    private static final Set<String> asked = new HashSet<>();
    private static final Map<String, Integer> count = new HashMap<>();

    /** «text» vacío = sonó un minuto sin mandar nombre. Hilo principal. */
    static void note(final Context c, final int freq, final String text, final double[] at) {
        if (c == null || freq <= 0) return;
        final String where = at == null ? "?" : String.format(Locale.US, "%.1f,%.1f", at[0], at[1]);
        final String clean = text.replaceAll("[\\t\\r\\n]", " ").trim();
        if (asked.size() > LINES) asked.clear();
        if (!asked.add(freq + where + clean)) return;
        new Thread(new Runnable() { public void run() {
            try { add(c, freq + "\t" + where, clean.length() == 0 ? "(sin nombre)" : clean); }
            catch (Exception e) { Log.w("TwRadio", "emisoras oídas: " + e); }
        } }, "emisoras").start();
    }

    private static synchronized void add(Context c, String key, String text) throws java.io.IOException {
        File dir = c.getExternalFilesDir(null);
        if (dir == null) return;
        File f = new File(dir, "emisoras-oidas.txt");
        if (seen == null) {
            Set<String> s = new HashSet<>();
            if (f.exists()) {
                BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
                try {
                    for (String l; (l = r.readLine()) != null; ) if (s.add(l)) up(l.substring(0, Math.max(0, l.lastIndexOf('\t'))));
                } finally { r.close(); }
            }
            seen = s;
        }
        String line = key + "\t" + text;
        Integer n = count.get(key);
        if (seen.size() >= LINES || n != null && n >= PER_DIAL || seen.contains(line)) return;
        FileOutputStream o = new FileOutputStream(f, true);
        try { o.write((line + "\n").getBytes("UTF-8")); } finally { o.close(); }
        seen.add(line);
        up(key);
        Log.i("TwRadio", "emisora oída: " + key.substring(0, key.indexOf('\t')) + " " + text);   // sin la zona: el registro lo puede leer cualquiera con un cable
    }

    private static void up(String key) {
        Integer n = count.get(key);
        count.put(key, n == null ? 1 : n + 1);
    }
}
