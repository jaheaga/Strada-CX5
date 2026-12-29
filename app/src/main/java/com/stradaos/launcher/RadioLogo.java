package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.util.HashSet;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Fork: el logo de la emisora de FM. La señal solo trae texto (RDS), así que se busca por el nombre y el dial en Radio Browser
 * (https://www.radio-browser.info, directorio abierto de dominio público) y se guarda en el equipo. Solo con «Buscar carátulas
 * en internet» encendido; se envían el nombre de la emisora y el país, y la imagen se baja de donde diga el directorio.
 *
 * El logo es del dial, no del nombre: hay emisoras que alternan su nombre con otros textos cada 3 segundos (Alerta 104.4).
 */
final class RadioLogo {
    private static final String TAG = "RadioLogo", UA = "StradaCX5";
    private static final String[] SERVERS = {"de1.api.radio-browser.info", "de2.api.radio-browser.info"};
    private static final int MAX_BYTES = 1500000, NAMES = 3;
    private static final long WAIT = 1200, NAMELESS = 9000, RETRY = 60000, WEEK = 7 * 24 * 3600000L;

    private RadioLogo() { }

    private static final Handler ui = new Handler(Looper.getMainLooper());
    private static final ExecutorService work = Executors.newSingleThreadExecutor();

    // Todo lo de abajo es de la emisora actual y se usa en el hilo principal; el otro hilo solo mira «dial».
    private static volatile String dial;
    private static Bitmap logo;
    private static final HashSet<String> asked = new HashSet<>();   // nombres por los que ya se buscó
    private static final String KNOWN = "#";
    private static String shown;      // cuál de ellos
    private static boolean byDial;    // el logo es de los que trae la app
    private static boolean blind;     // la búsqueda en espera es sin nombre
    private static Runnable job;      // búsqueda esperando turno o en marcha
    private static long retryAt;      // sin internet: no antes de esta hora

    /** El logo si ya se tiene; si no, null y se busca: «ready» avisa en el hilo principal. Llamar en el hilo principal. */
    static Bitmap get(Context c, String name, String station, RadioSabana.Station known, Runnable ready) {
        String n = CoverFetch.norm(name);
        if (known != null) n = KNOWN + known.logo;   // se sabe cuál es: su logo, sin buscar por nombre
        else if (n.replaceAll("[^a-z]", "").length() < 3 || "radio".equals(n)) n = "";   // sin nombre: por el dial y el lugar
        // llegó el nombre mientras se esperaba para buscar sin él
        if (station.equals(dial) && job != null && blind && n.length() > 0) { ui.removeCallbacks(job); job = null; }
        if (!station.equals(dial)) {
            dial = station;
            logo = null;
            asked.clear();
            retryAt = 0;
            ui.removeCallbacks(job);
            job = null;
        }
        if (byDial != (known != null) || byDial && !n.equals(shown)) {   // el nombre dice que es otra, o que sí era la de la tabla: lo anterior no sirve
            byDial = known != null;
            shown = n;
            logo = null;
            ui.removeCallbacks(job);
            job = null;
            asked.remove(n);
        }
        if (KNOWN.equals(n)) return null;   // no tiene un logo que sirva
        if (logo != null || job != null) return logo;
        if (!byDial && (asked.size() >= NAMES || SystemClock.elapsedRealtime() < retryAt
            || !c.getSharedPreferences("launcher", Context.MODE_PRIVATE).getBoolean("cover_online", false))) return null;
        if (!asked.add(n)) return null;
        blind = n.length() == 0;
        // al buscar emisora pasan muchas: solo se pregunta por la que se queda; y sin nombre, se le da tiempo de llegar
        ui.postDelayed(job = search(c, n, name.length() >= 8, station, ready), byDial ? 0 : n.length() == 0 ? NAMELESS : WAIT);
        return null;
    }

    private static Runnable search(final Context c, final String n, final boolean cut, final String station, final Runnable ready) {
        return new Runnable() { public void run() {
            final Runnable me = this;
            blind = false;   // ya va en camino: no se cancela
            work.execute(new Runnable() { public void run() {
                if (!station.equals(dial)) return;
                Bitmap b = null;
                boolean net = false;
                try { b = load(c, n, cut, station); } catch (Throwable e) { net = true; Log.w(TAG, n + " " + station + ": " + e); }
                final Bitmap got = b;
                final boolean again = net;
                ui.post(new Runnable() { public void run() {
                    if (job != me) return;   // ya es otra emisora
                    job = null;
                    logo = got;
                    if (again) {   // al prender el carro internet puede tardar
                        asked.remove(n);
                        retryAt = SystemClock.elapsedRealtime() + RETRY;
                        ui.postDelayed(ready, RETRY + 100);
                    } else if (got != null) ready.run();
                } });
            } });
        } };
    }

    /** Borra lo guardado (botón «Borrar carátulas guardadas»). */
    static void clear(Context c) {
        dial = null;
        File[] l = dir(c).listFiles();
        if (l != null) for (File f : l) f.delete();
    }

    private static File dir(Context c) { return new File(c.getCacheDir(), "radio3"); }   // en «radio» y «radio2» quedaron anotadas sin logo emisoras que sí tienen

    /** null = no hay logo (se recuerda una semana). Lanza un error si no se pudo preguntar. */
    private static Bitmap load(Context c, String n, boolean cut, String station) throws Exception {
        if (n.startsWith(KNOWN)) return RadioSabana.logo(c, n.substring(KNOWN.length()));
        File dir = dir(c);
        dir.mkdirs();
        double[] at = n.length() == 0 ? where(c) : null;
        if (n.length() == 0 && at == null) throw new java.io.IOException("todavía sin ubicación");   // se reintenta al minuto
        String id = (n + "_" + station + (at == null ? "" : "_" + Math.round(at[0]) + "_" + Math.round(at[1]))).replaceAll("[^\\p{L}\\p{N}.]+", "_");
        File f = new File(dir, id + ".img"), none = new File(dir, id + ".no");
        if (f.exists()) return image(f);
        if (none.exists() && System.currentTimeMillis() - none.lastModified() < WEEK) return null;
        String query = "search?hidebroken=false&limit=40&order=votes&reverse=true&name="
            + URLEncoder.encode(n.length() > 0 ? n : station.replaceAll("[^0-9.]", ""), "UTF-8") + "&countrycode=" + country();
        JSONArray list = null;
        Exception err = null;
        for (int i = 0; i < SERVERS.length && list == null; i++) try {
            list = new JSONArray(new String(http("https://" + SERVERS[i] + "/json/stations/" + query), "UTF-8"));
        } catch (Exception e) { err = e; }
        if (list == null) throw err;
        // el RDS corta el nombre en 8 letras («TROPICAN»): entonces basta con que la palabra empiece así
        String word = cut ? n : n + " ";
        HashSet<String> tried = new HashSet<>();
        // primero las que dicen el mismo dial; después, las de la misma cadena, que tienen que empezar igual: con «Rumba» salía
        // «Ke Rumba Radio Tv», que es otra
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < list.length() && tried.size() < 6; i++) {
            JSONObject o = list.getJSONObject(i);
            String raw = o.optString("name"), title = CoverFetch.norm(raw) + " ", url = o.optString("favicon").trim();
            boolean same = at != null ? pass == 0 && hasDial(raw, station) && near(o, title, at) : pass == 0 ? hasDial(raw, station) && (" " + title).contains(" " + word)
                : title.startsWith(word) || title.replaceFirst("^(radio|emisora) ", "").startsWith(word);
            // ui-avatars.com inventa una imagen con las iniciales: no es un logo (Alerta 104.4 salía con «AP»)
            if (!same || !url.startsWith("http") || url.contains("ui-avatars.com") || !tried.add(url)) continue;
            try {
                // con otro nombre hasta que esté completo: el carro se puede apagar a medias
                File part = new File(dir, "nuevo");
                FileOutputStream out = new FileOutputStream(part);
                try { out.write(http(url.replaceFirst("^http:", "https:"))); } finally { out.close(); }
                Bitmap b = image(part);
                if (b == null || !part.renameTo(f)) continue;
                Log.i(TAG, n + " " + station + ": " + raw.trim());
                return b;
            } catch (Exception ignored) { }
        }
        Log.i(TAG, n + " " + station + ": sin logo");
        new FileOutputStream(none).close();
        none.setLastModified(System.currentTimeMillis());
        return null;
    }

    /** Dónde está el carro; null = no se sabe. */
    static double[] where(Context c) {
        try {
            android.location.LocationManager lm = (android.location.LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
            android.location.Location best = null;
            for (String p : lm.getProviders(true)) {
                android.location.Location x = lm.getLastKnownLocation(p);
                if (x != null && (best == null || x.getTime() > best.getTime())) best = x;
            }
            return best == null ? null : new double[]{best.getLatitude(), best.getLongitude()};
        } catch (SecurityException e) { return null; }
    }

    /** Ciudades con FM propia, como las nombra el directorio, que casi nunca trae coordenadas. */
    private static final Object[][] CITIES = {{"bogota", 4.65, -74.08}, {"distrito capital", 4.65, -74.08}, {"medellin", 6.25, -75.57}, {"cali", 3.45, -76.53}, {"barranquilla", 10.97, -74.80},
        {"cartagena", 10.40, -75.50}, {"bucaramanga", 7.12, -73.12}, {"pereira", 4.81, -75.69}, {"manizales", 5.07, -75.52}, {"armenia", 4.53, -75.68},
        {"cucuta", 7.89, -72.50}, {"ibague", 4.44, -75.23}, {"pasto", 1.21, -77.28}, {"tunja", 5.54, -73.36}, {"neiva", 2.93, -75.28},
        {"villavicencio", 4.14, -73.63}, {"santa marta", 11.24, -74.20}, {"monteria", 8.75, -75.88}, {"valledupar", 10.46, -73.25}, {"popayan", 2.44, -76.61}};

    /** La emisora es de aquí: a menos de 70 km, que es lo que alcanza una FM. Si no se sabe de dónde es, no. */
    private static boolean near(JSONObject o, String title, double[] at) {
        double la = o.optDouble("geo_lat"), lo = o.optDouble("geo_long");
        String text = " " + title + CoverFetch.norm(o.optString("state")) + " ";
        for (int i = 0; Double.isNaN(la) && i < CITIES.length; i++)
            if (text.contains(" " + CITIES[i][0] + " ")) { la = (Double) CITIES[i][1]; lo = (Double) CITIES[i][2]; }
        if (Double.isNaN(la) || Double.isNaN(lo)) return false;
        return km(at, la, lo) < 70;
    }

    static float km(double[] at, double la, double lo) {
        float[] d = new float[1];
        android.location.Location.distanceBetween(at[0], at[1], la, lo, d);
        return d[0] / 1000;
    }

    /** El nombre del directorio trae ese dial: «Caracol Radio - 100.9 FM». */
    static boolean hasDial(String title, String dial) {
        String d = dial.replaceAll("[^0-9.]", "");
        return d.length() > 0 && (" " + title.replace(',', '.') + " ").matches("(?s).*[^0-9.]" + d.replace(".", "\\.") + "0?[^0-9].*");
    }

    /** El país por la zona horaria (la unidad no tiene SIM); si no se sabe, el del idioma. */
    private static String country() {
        String r = "";
        if (android.os.Build.VERSION.SDK_INT >= 24) try { r = android.icu.util.TimeZone.getRegion(java.util.TimeZone.getDefault().getID()); } catch (Throwable ignored) { }
        return r.length() == 2 ? r : Locale.getDefault().getCountry();
    }

    /** null = no es una imagen útil. */
    private static Bitmap image(File f) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        if (o.outWidth < 48 || o.outHeight < 48) return null;
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 400) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(f.getPath(), o);
    }

    /** Con tope de tamaño: la dirección de la imagen la pone cualquiera en el directorio. */
    private static byte[] http(String url) throws Exception {
        HttpURLConnection h = Net.open(url, 8000);
        try {
            h.setRequestProperty("User-Agent", UA);
            int code = h.getResponseCode();
            if (code != 200) throw new java.io.IOException("HTTP " + code);
            InputStream in = h.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) {
                o.write(b, 0, n);
                if (o.size() > MAX_BYTES) throw new java.io.IOException("muy grande");
            }
            return o.toByteArray();
        } finally { h.disconnect(); }
    }
}
