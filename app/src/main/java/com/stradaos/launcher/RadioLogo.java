package com.stradaos.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URLEncoder;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Fork: el logo de la emisora de FM. La señal solo trae texto (RDS), así que se busca por el nombre y el dial en Radio Browser
 * (https://www.radio-browser.info, directorio abierto de dominio público) y se guarda en el equipo. Solo con «Buscar carátulas
 * en internet» encendido; se envían el nombre de la emisora y el país, nada más.
 */
final class RadioLogo {
    private static final String TAG = "RadioLogo", UA = "StradaCX5";
    private static final String[] SERVERS = {"de1.api.radio-browser.info", "de2.api.radio-browser.info"};
    private static final int MAX_BYTES = 1500000, WAIT = 2500;
    private static final long WEEK = 7 * 24 * 3600000L;

    private RadioLogo() { }

    private static final Handler ui = new Handler(Looper.getMainLooper());
    private static final ExecutorService work = Executors.newSingleThreadExecutor();
    private static final HashSet<String> failed = new HashSet<>();   // sin internet o sin logo: no se repite hasta reabrir la app
    private static final HashMap<String, Bitmap> last = new HashMap<>();   // solo la emisora actual
    private static volatile int errors;
    private static String wanted;
    private static Runnable pending;

    /** El logo si ya se tiene; si no, null y se busca: «ready» avisa en el hilo principal. Llamar en el hilo principal. */
    static Bitmap get(final Context c, final String name, final String dial, final Runnable ready) {
        if (c == null || name == null || dial == null || !c.getSharedPreferences("launcher", Context.MODE_PRIVATE).getBoolean("cover_online", false)) return null;
        final String n = norm(name);
        if (n.replace(" ", "").length() < 4 || "radio".equals(n)) return null;
        final String key = n + "|" + dial;
        Bitmap b = last.get(key);
        if (b != null || key.equals(wanted) || failed.contains(key)) return b;
        wanted = key;
        if (pending != null) ui.removeCallbacks(pending);
        final Context app = c.getApplicationContext();
        // al buscar emisora pasan muchos diales: solo se pregunta por la que se queda
        pending = new Runnable() { public void run() { work.execute(new Runnable() { public void run() {
            Bitmap r = null;
            boolean net = false;
            try { r = load(app, n, dial); } catch (Throwable e) { net = true; Log.w(TAG, key + ": " + e); }
            final Bitmap got = r;
            final boolean again = net && ++errors < 8;   // al prender el carro internet puede tardar: se reintenta al minuto
            ui.post(new Runnable() { public void run() {
                if (got == null && !again) failed.add(key);
                if (!key.equals(wanted)) return;
                wanted = null;
                if (again) ui.postDelayed(ready, 60000);
                if (got == null) return;
                last.clear();
                last.put(key, got);
                ready.run();
            } });
        } }); } };
        ui.postDelayed(pending, WAIT);
        return null;
    }

    /** Borra lo guardado (botón «Borrar carátulas guardadas»). */
    static void clear(Context c) {
        failed.clear();
        last.clear();
        errors = 0;
        File[] l = new File(c.getCacheDir(), "radio").listFiles();
        if (l != null) for (File f : l) f.delete();
    }

    private static Bitmap load(Context c, String n, String dial) throws Exception {
        File dir = new File(c.getCacheDir(), "radio");
        dir.mkdirs();
        String id = (n + "_" + dial).replaceAll("[^a-z0-9.]+", "_");
        File f = new File(dir, id + ".img"), none = new File(dir, id + ".no");
        if (f.exists()) {
            Bitmap b = decode(read(new FileInputStream(f)));
            if (b != null) return card(b);
            f.delete();
        }
        if (none.exists() && System.currentTimeMillis() - none.lastModified() < WEEK) return null;
        JSONArray list = null;
        Exception err = null;
        for (String host : SERVERS) try {
            list = new JSONArray(new String(http("https://" + host + "/json/stations/search?hidebroken=false&limit=40&order=votes&reverse=true&name="
                + URLEncoder.encode(n, "UTF-8") + "&countrycode=" + country()), "UTF-8"));
            break;
        } catch (Exception e) { err = e; }
        if (list == null) throw err;
        HashSet<String> tried = new HashSet<>();
        // primero las que dicen el mismo dial; después, las de la misma cadena
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.getJSONObject(i);
            String title = norm(o.optString("name")), url = o.optString("favicon").trim();
            if (!(" " + title + " ").contains(" " + n + " ") || !url.startsWith("http")) continue;
            // sin el dial, el nombre tiene que empezar igual: con «Rumba» salía «Ke Rumba Radio Tv», que es otra
            if (pass == 1 && !(title + " ").replaceFirst("^(radio|emisora) ", "").startsWith(n + " ") && !(title + " ").startsWith(n + " ")) continue;
            if (pass == 0 && !hasDial(o.optString("name"), dial) || tried.size() >= 6 || !tried.add(url)) continue;
            try {
                byte[] raw = http(url.replaceFirst("^http:", "https:"));
                Bitmap b = decode(raw);
                if (b == null || b.getWidth() < 48 || b.getHeight() < 48) continue;
                OutputStream out = new FileOutputStream(f);
                try { out.write(raw); } finally { out.close(); }
                Log.i(TAG, n + " " + dial + ": " + o.optString("name").trim());
                return card(b);
            } catch (Exception ignored) { }
        }
        Log.i(TAG, n + " " + dial + ": sin logo");
        none.delete();
        new FileOutputStream(none).close();
        return null;
    }

    /** El nombre del directorio trae ese dial: «Caracol Radio - 100.9 FM». */
    static boolean hasDial(String title, String dial) {
        String d = dial.replaceAll("[^0-9.]", "");
        return d.length() > 0 && (" " + title.replace(',', '.') + " ").matches("(?s).*[^0-9.]" + d.replace(".", "\\.") + "0?[^0-9].*");
    }

    static String norm(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9]+", " ").trim();
    }

    /** El país por la zona horaria (la unidad no tiene SIM); si no se sabe, el del idioma. */
    private static String country() {
        String r = "";
        if (android.os.Build.VERSION.SDK_INT >= 24) try { r = android.icu.util.TimeZone.getRegion(java.util.TimeZone.getDefault().getID()); } catch (Throwable ignored) { }
        return r.length() == 2 ? r : Locale.getDefault().getCountry();
    }

    /** Los logos son cuadrados y chicos: se ponen sobre una placa blanca en un fondo oscuro con la forma de la tarjeta, sin recortarlos. */
    private static Bitmap card(Bitmap logo) {
        int w = 640, h = 496;
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setShader(new LinearGradient(0, 0, 0, h, 0xFF3A3F47, 0xFF15171B, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, h, p);
        p.setShader(null);
        float max = 176, k = Math.min(max / logo.getWidth(), max / logo.getHeight());
        float lw = logo.getWidth() * k, lh = logo.getHeight() * k, cx = w / 2f, cy = 176, pad = 14;
        p.setColor(0xFFFFFFFF);
        c.drawRoundRect(new RectF(cx - lw / 2 - pad, cy - lh / 2 - pad, cx + lw / 2 + pad, cy + lh / 2 + pad), 26, 26, p);
        c.drawBitmap(logo, null, new RectF(cx - lw / 2, cy - lh / 2, cx + lw / 2, cy + lh / 2), p);
        return out;
    }

    private static Bitmap decode(byte[] d) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(d, 0, d.length, o);
        if (o.outWidth <= 0 || o.outHeight <= 0) return null;
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 800) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        return BitmapFactory.decodeByteArray(d, 0, d.length, o);
    }

    private static byte[] http(String url) throws Exception {
        HttpURLConnection h = Net.open(url, 8000);
        try {
            h.setRequestProperty("User-Agent", UA);
            int code = h.getResponseCode();
            if (code != 200) throw new java.io.IOException("HTTP " + code);
            return read(h.getInputStream());
        } finally { h.disconnect(); }
    }

    private static byte[] read(InputStream in) throws Exception {
        try {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) {
                o.write(b, 0, n);
                if (o.size() > MAX_BYTES) throw new java.io.IOException("muy grande");
            }
            return o.toByteArray();
        } finally { in.close(); }
    }
}
