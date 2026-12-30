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
    static final int FORMAT = 2, KEEP = 3;
    static final String KIND = "ajustes";
    private static final String START = Backup.PREFIX + "-ajustes-";
    private static final Pattern NAME = Pattern.compile(Pattern.quote(START) + "\\d{4}-\\d{2}-\\d{2}" + Pattern.quote(Backup.EXT));
    /** Lo que cambia solo con andar: no hace una copia nueva, actualiza la última. */
    private static final String ODO = "odo_gps_m";

    private CopiaAuto() { }

    static boolean is(JSONObject root) { return root != null && root.optInt("format", 1) == FORMAT && KIND.equals(root.optString("kind")); }

    private static JSONObject prefs(Context c) throws Exception {
        JSONObject out = new JSONObject();
        // en orden, para poder comparar una copia con la anterior
        for (Map.Entry<String, ?> e : new TreeMap<String, Object>(c.getSharedPreferences("launcher", 0).getAll()).entrySet()) {
            String k = e.getKey();
            Object v = CopiaDatos.clean(k, e.getValue());
            if (v == null) continue;
            char t = CopiaDatos.type(k);
            out.put(k, new JSONObject().put("t", String.valueOf(t)).put("v", t == 'f' ? String.valueOf(v) : v));
        }
        return out;
    }

    static JSONObject build(Context c, long now) throws Exception {
        return new JSONObject().put("app", "StradaOS").put("format", FORMAT).put("kind", KIND).put("version", Updates.currentVersion(c))
            .put("created", now).put("prefs", prefs(c));
    }

    // ── guardar ──

    /** ¿Dicen lo mismo, sin contar los kilómetros andados? */
    private static boolean same(JSONObject a, JSONObject b) {
        JSONObject x = a.optJSONObject("prefs"), y = b.optJSONObject("prefs");
        if (x == null || y == null) return false;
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

    private static JSONObject read(File f) {
        try {
            JSONObject o = new JSONObject(new String(Backup.readAll(new FileInputStream(f)), "UTF-8"));
            return is(o) && NAME.matcher(f.getName()).matches() ? o : null;
        } catch (Throwable e) { return null; }
    }

    /** Las automáticas nuestras de esa carpeta, de la más nueva a la más vieja. */
    private static List<File> mine(File dir) {
        ArrayList<File> l = new ArrayList<File>();
        File[] all = dir.listFiles();
        if (all != null) for (File f : all) if (f.isFile() && read(f) != null) l.add(f);
        Collections.sort(l, new Comparator<File>() { public int compare(File a, File b) { return b.getName().compareTo(a.getName()); } });
        return l;
    }

    /**
     * Una por día y las tres últimas: si algo cambió, la de hoy se reemplaza o se crea; si solo avanzó el kilometraje, se actualiza la última.
     * De lo demás que haya en la carpeta no se borra nada.
     */
    static File save(Context c, File root, JSONObject copy, String day) throws Exception {
        Exception first = null;
        for (File d : Backup.dirs(c, root)) try { return saveIn(d, copy, day); } catch (Exception e) { if (first == null) first = e; }
        throw first;
    }

    private static File saveIn(File dir, JSONObject copy, String day) throws Exception {
        List<File> old = mine(dir);
        File last = old.isEmpty() ? null : old.get(0);
        JSONObject before = last == null ? null : read(last);
        String name = START + day + Backup.EXT;
        if (before != null && same(before, copy)) {
            if (String.valueOf(before.optJSONObject("prefs").opt(ODO)).equals(String.valueOf(copy.getJSONObject("prefs").opt(ODO)))) return last;
            name = last.getName();
        } else if (last != null && last.getName().compareTo(name) > 0) name = last.getName();   // la hora de la pantalla se atrasó: no perder el orden
        File f = Backup.writeFile(dir, name, copy.toString());
        old = mine(dir);
        for (int i = KEEP; i < old.size(); i++) if (!old.get(i).delete()) Guard.log("Copia automática: no se pudo reemplazar " + old.get(i).getName());
        return f;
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
            int lost = names(now, before);
            SharedPreferences.Editor e = p.edit();
            for (Map.Entry<String, ?> o : before.entrySet())       // lo que hoy está y ese día no; lo que la copia no podía llevar se queda
                if (!now.containsKey(o.getKey()) && CopiaDatos.clean(o.getKey(), o.getValue()) != null) e.remove(o.getKey());
            for (Map.Entry<String, Object> n : now.entrySet()) {
                Object v = n.getValue();
                if (v instanceof Boolean) e.putBoolean(n.getKey(), (Boolean) v);
                else if (v instanceof Integer) e.putInt(n.getKey(), (Integer) v);
                else if (v instanceof Long) e.putLong(n.getKey(), (Long) v);
                else if (v instanceof Float) e.putFloat(n.getKey(), (Float) v);
                else e.putString(n.getKey(), (String) v);
            }
            for (String k : before.keySet())                       // el nombre propio de un botón, solo si el botón sigue siendo el mismo
                if (k.matches("dock_\\d{1,2}_name") && !same(before, now, k.substring(0, k.length() - 5))) e.remove(k);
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
