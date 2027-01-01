package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;

/** Fork: las emisoras favoritas de la tarjeta, en el orden en que se guardaron. No usa las memorias de la unidad ni las de NavRadio+. */
final class RadioFavs {
    private RadioFavs() { }

    static final class Fav {
        final int freq;
        String name;
        Fav(int freq, String name) { this.freq = freq; this.name = name; }
    }

    private static final String KEY = "cx5_radio_favs";
    static final int MAX = 20;
    private static List<Fav> list;

    static List<Fav> all(Context c) {
        if (list != null) return list;
        list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs(c).getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) list.add(new Fav(a.getJSONArray(i).getInt(0), a.getJSONArray(i).optString(1)));
        } catch (JSONException ignored) { }
        return list;
    }

    static boolean has(Context c, int freq) { return find(c, freq) != null; }

    /** Los ajustes cambiaron por fuera (se restauró una copia). */
    static void reset() { list = null; }

    /** Una que se acaba de quitar, con el puesto que tenía. */
    static final class Gone {
        final int freq, at;
        private final Fav fav;
        Gone(Fav fav, int at) { this.fav = fav; this.freq = fav.freq; this.at = at; }
    }

    /** La pone al final. false = no caben más. */
    static boolean add(Context c, int freq, String name) {
        if (freq <= 0 || has(c, freq)) return true;
        if (list.size() >= MAX) return false;
        list.add(new Fav(freq, name));
        save(c);
        return true;
    }

    /** null si no estaba. */
    static Gone remove(Context c, int freq) {
        Fav f = find(c, freq);
        if (f == null) return null;
        Gone g = new Gone(f, list.indexOf(f));
        list.remove(f);
        save(c);
        return g;
    }

    static void putBack(Context c, Gone g) {
        if (has(c, g.freq)) return;
        list.add(Math.min(g.at, list.size()), g.fav);
        save(c);
    }

    /** El nombre completo puede llegar después de guardarla. */
    static void learn(Context c, int freq, String name) {
        Fav f = find(c, freq);
        if (f == null || name.length() <= f.name.length() || !name.regionMatches(true, 0, f.name, 0, f.name.length())) return;
        f.name = name;
        save(c);
    }

    private static Fav find(Context c, int freq) {
        for (Fav f : all(c)) if (f.freq == freq) return f;
        return null;
    }

    private static void save(Context c) {
        JSONArray a = new JSONArray();
        for (Fav f : list) a.put(new JSONArray().put(f.freq).put(f.name));
        prefs(c).edit().putString(KEY, a.toString()).apply();
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("launcher", Context.MODE_PRIVATE); }
}
