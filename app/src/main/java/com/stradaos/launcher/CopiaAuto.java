package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * Fork: la copia automática. Lleva solo lo de {@link CopiaDatos}, y al restaurarla no se toca nada más: el nombre, los lugares y lo demás se quedan
 * como estén. «format» 2 hace que StradaAuto 1.5 y las anteriores la rechacen; ellas borrarían todo lo que la copia no trae.
 */
final class CopiaAuto {
    static final int FORMAT = 2, KEEP = 3, OTHERS = 5;
    private static final long MOST = 1 << 20;
    static final String KIND = "ajustes";
    private static final String START = Backup.PREFIX + "-ajustes-";
    private static final Pattern NAME = Pattern.compile(Pattern.quote(START) + "\\d{4}-\\d{2}-\\d{2}-[0-9a-f]{8}" + Pattern.quote(Backup.EXT));
    /** Lo que cambia solo con andar: no hace una copia nueva, actualiza la última. */
    private static final String ODO = "odo_gps_m";

    private CopiaAuto() { }

    static boolean is(JSONObject root) { return root != null && root.optInt("format", 1) == FORMAT && KIND.equals(root.optString("kind")); }

    static JSONObject build(Context c, long now) throws Exception {
        JSONObject out = new JSONObject();
        JSONArray left = new JSONArray();
        // en orden, para poder comparar una copia con la anterior
        for (Map.Entry<String, ?> e : new TreeMap<String, Object>(c.getSharedPreferences("launcher", 0).getAll()).entrySet()) {
            String k = e.getKey();
            char t = CopiaDatos.type(k);
            if (t == 0) continue;
            Object v = CopiaDatos.clean(k, e.getValue());
            if (v == null) left.put(k);                            // había algo que no puede ir, como un acceso propio: al restaurar no se toca
            else out.put(k, new JSONObject().put("t", String.valueOf(t)).put("v", t == 'f' ? String.valueOf(v) : v));
        }
        return new JSONObject().put("app", "StradaOS").put("format", FORMAT).put("kind", KIND).put("version", Updates.currentVersion(c))
            .put("created", now).put("by", id(c)).put("left", left).put("prefs", out);
    }

    /** De cuál instalación es: un número al azar, que no vuelve al restaurar. Así una pantalla recién restablecida, u otro carro con la misma USB, no pisa estas copias. */
    private static String id(Context c) {
        SharedPreferences p = c.getSharedPreferences("launcher", 0);
        String s = p.getString("backup_id", "");
        if (s.matches("[0-9a-f]{8}")) return s;
        s = String.format(java.util.Locale.US, "%08x", new java.security.SecureRandom().nextInt());
        p.edit().putString("backup_id", s).commit();
        return s;
    }

    // ── guardar ──

    /** ¿Dicen lo mismo, sin contar los kilómetros andados? */
    private static boolean same(JSONObject a, JSONObject b) {
        JSONObject x = a.optJSONObject("prefs"), y = b.optJSONObject("prefs");
        if (x == null || y == null || !String.valueOf(a.opt("left")).equals(String.valueOf(b.opt("left")))) return false;
        ArrayList<String> k = keys(x), l = keys(y);
        k.remove(ODO); l.remove(ODO);
        if (!k.equals(l)) return false;
        for (String s : k) if (!String.valueOf(x.opt(s)).equals(String.valueOf(y.opt(s)))) return false;
        return true;
    }

    private static ArrayList<String> keys(JSONObject o) {
        ArrayList<String> l = new ArrayList<String>();
        for (Iterator<String> it = o.keys(); it.hasNext(); ) l.add(it.next());
        Collections.sort(l);
        return l;
    }

    private static final class Old {
        final File file;
        final JSONObject root;
        final long turn;
        Old(File f, JSONObject r, boolean own) { file = f; root = r; turn = r.optLong(own ? "turn" : "created"); }
    }

    /** Las automáticas de esa carpeta, de la más nueva a la más vieja: las de esta instalación (own) o las de otras. Las demás copias ni se abren. */
    private static List<Old> list(File dir, String by, boolean own) {
        ArrayList<Old> l = new ArrayList<Old>();
        File[] all = dir.listFiles();
        if (all != null) for (File f : all) try {
            if (!NAME.matcher(f.getName()).matches() || !f.isFile() || f.length() > MOST) continue;
            JSONObject o = new JSONObject(new String(Backup.readAll(new FileInputStream(f)), "UTF-8"));
            if (is(o) && by.equals(o.optString("by")) == own) l.add(new Old(f, o, own));
        } catch (Exception e) { Guard.log("Copia automática que no se lee: " + f.getName()); }
        Collections.sort(l, new Comparator<Old>() { public int compare(Old a, Old b) { return a.turn < b.turn ? 1 : a.turn > b.turn ? -1 : b.file.getName().compareTo(a.file.getName()); } });
        return l;
    }

    /**
     * Una por día y las tres últimas: si algo cambió, la de hoy se reemplaza o se crea; si solo avanzó el kilometraje, se actualiza la última. El orden
     * lo lleva un turno y no la fecha, que en estas pantallas se daña. Las de otras instalaciones no se tocan, salvo las más viejas si ya son más de cinco. No se borra nada más.
     */
    static File save(Context c, File root, JSONObject copy, String day) throws Exception {
        Exception first = null;
        for (File d : Backup.dirs(c, root)) try { return saveIn(d, copy, day); } catch (Exception e) { if (first == null) first = e; }
        throw first;
    }

    private static File saveIn(File dir, JSONObject copy, String day) throws Exception {
        String by = copy.getString("by"), name = START + day + "-" + by + Backup.EXT;
        List<Old> old = list(dir, by, true);
        Old last = old.isEmpty() ? null : old.get(0);
        if (last != null && same(last.root, copy)) {
            if (String.valueOf(last.root.getJSONObject("prefs").opt(ODO)).equals(String.valueOf(copy.getJSONObject("prefs").opt(ODO)))) return last.file;
            name = last.file.getName();
        }
        File f = Backup.writeFile(dir, name, new JSONObject(copy.toString()).put("turn", last == null ? 1 : last.turn + 1).toString());
        old = list(dir, by, true);
        for (int i = KEEP; i < old.size(); i++) drop(old.get(i));
        ArrayList<String> others = new ArrayList<String>();        // cada una ya se dejó las suyas en tres: solo se quitan las de hace muchas instalaciones
        for (Old o : list(dir, by, false)) {
            String who = o.root.optString("by");
            if (!others.contains(who)) others.add(who);
            if (others.indexOf(who) >= OTHERS) drop(o);
        }
        return f;
    }

    private static void drop(Old o) {
        if (!o.file.delete()) Guard.log("Copia automática: no se pudo quitar " + o.file.getName());
    }

    // ── restaurar ──

    /** Mantenimientos con nombre propio que volvieron sin él: el nombre no va en la automática y aquí ya no estaba. */
    static volatile int unnamed;

    /** null si salió bien, o el motivo. Todo se revisa antes de cambiar nada. */
    static String apply(Context c, JSONObject root) {
        unnamed = 0;
        JSONObject pr = root.optJSONObject("prefs");
        if (!is(root) || pr == null || pr.length() == 0) return "La copia está dañada o incompleta";
        try {
            SharedPreferences p = c.getSharedPreferences("launcher", 0);
            Map<String, ?> before = p.getAll();
            TreeMap<String, Object> now = new TreeMap<String, Object>();
            for (String k : keys(pr)) {
                char t = CopiaDatos.type(k);
                if (t == 0) continue;                              // de otra versión, o puesto a mano: esta no lo conoce y no lo toca
                Object v = value(pr.getJSONObject(k), t);
                Object safe = v == null ? null : CopiaDatos.clean(k, v);
                Object old = before.get(k);
                if (safe == null || old != null && old.getClass() != safe.getClass()) return "La copia está dañada o incompleta";
                now.put(k, safe);
            }
            // sin nada que se conozca, lo de abajo solo borraría lo que hay hoy
            if (now.isEmpty()) return "La copia está dañada o incompleta";
            HashSet<String> left = new HashSet<String>();
            JSONArray l = root.optJSONArray("left");
            if (l != null) for (int i = 0; i < l.length(); i++) left.add(l.optString(i));
            int lost = names(now, before);
            SharedPreferences.Editor e = p.edit();
            for (Map.Entry<String, ?> o : before.entrySet())       // lo que hoy está y ese día no; lo que la copia no podía llevar se queda
                if (!now.containsKey(o.getKey()) && !left.contains(o.getKey()) && CopiaDatos.clean(o.getKey(), o.getValue()) != null) e.remove(o.getKey());
            for (Map.Entry<String, Object> n : now.entrySet()) {
                Object v = n.getValue();
                if (v instanceof Boolean) e.putBoolean(n.getKey(), (Boolean) v);
                else if (v instanceof Integer) e.putInt(n.getKey(), (Integer) v);
                else if (v instanceof Long) e.putLong(n.getKey(), (Long) v);
                else if (v instanceof Float) e.putFloat(n.getKey(), (Float) v);
                else e.putString(n.getKey(), (String) v);
            }
            for (String k : before.keySet())                       // el nombre propio de un botón, solo si el botón sigue siendo el mismo
                if (k.matches("dock_\\d{1,2}_name") && !left.contains(k.substring(0, k.length() - 5)) && !same(before, now, k.substring(0, k.length() - 5))) e.remove(k);
            e.putBoolean("setup_done", true);                      // quien restaura ya configuró
            if (!RestoreFiles.save(c, null, null, p, e, before)) return "No se pudo guardar la configuración";
            unnamed = lost;
            return null;
        } catch (Throwable ex) {
            Guard.log("Restaurar copia automática: " + ex);
            return "La copia está dañada o incompleta";
        }
    }

    private static boolean same(Map<String, ?> a, Map<String, ?> b, String k) {
        Object x = a.get(k), y = b.get(k);
        if (y == null && x != null && CopiaDatos.clean(k, x) == null) return true;   // un acceso propio: se queda, con su nombre
        return x == null ? y == null : x.equals(y);
    }

    private static Object value(JSONObject o, char t) throws Exception {
        if (!String.valueOf(t).equals(o.optString("t"))) return null;
        if (t == 'b') return o.getBoolean("v");
        if (t == 'i') return o.getInt("v");
        if (t == 'l') return o.getLong("v");
        if (t == 'f') return Float.parseFloat(o.getString("v"));
        return o.get("v") instanceof String ? o.getString("v") : null;
    }

    /** Devuelve a los mantenimientos y a los botones el nombre que tienen hoy. Cuántos mantenimientos se quedaron sin el suyo. */
    private static int names(Map<String, Object> now, Map<String, ?> before) throws Exception {
        int lost = 0;
        if (now.containsKey(CopiaDatos.MAINT)) {
            JSONArray a = new JSONArray((String) now.get(CopiaDatos.MAINT)), had = array(before.get(CopiaDatos.MAINT));
            boolean[] used = new boolean[had.length()];
            for (int pass = 0; pass < 2; pass++)                   // primero los idénticos; luego los mismos con otra fecha
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    if (!o.optBoolean("own")) continue;
                    for (int j = 0; j < had.length(); j++) {
                        JSONObject h = had.optJSONObject(j);
                        if (h == null || used[j] || h.optString("n", "").length() == 0 || !alike(o, h, pass == 0)) continue;
                        used[j] = true;
                        o.put("n", h.getString("n")).remove("own");
                        break;
                    }
                }
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (!o.optBoolean("own")) continue;
                o.remove("own");
                lost++;
                if (o.optString("t", "").length() == 0) o.put("n", I18n.t("Otro mantenimiento"));   // los de la lista recuperan el nombre de fábrica
            }
            now.put(CopiaDatos.MAINT, a.toString());
        }
        if (now.containsKey(CopiaDatos.BAR)) {
            JSONArray a = new JSONArray((String) now.get(CopiaDatos.BAR)), had = array(before.get(CopiaDatos.BAR));
            for (int i = 0; i < a.length(); i++)
                for (int j = 0; j < had.length(); j++) {
                    JSONArray h = had.optJSONArray(j);
                    if (h != null && a.getJSONArray(i).getString(0).equals(h.optString(0))) { a.getJSONArray(i).put(1, h.optString(1, "")); break; }
                }
            now.put(CopiaDatos.BAR, a.toString());
        }
        return lost;
    }

    private static JSONArray array(Object s) {
        try { return new JSONArray((String) s); } catch (Throwable e) { return new JSONArray(); }
    }

    private static boolean alike(JSONObject a, JSONObject b, boolean dates) {
        for (String k : dates ? new String[]{"t", "ic", "km", "mo", "dd", "ld", "lkm"} : new String[]{"t", "ic", "km", "mo", "dd"})
            if (a.opt(k) instanceof Number && b.opt(k) instanceof Number ? a.optDouble(k) != b.optDouble(k) : !a.optString(k).equals(b.optString(k))) return false;
        return true;
    }
}
