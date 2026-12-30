package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Fork: los viajes que se le mandan al celular. Cada uno es de quien iba conectado: si no iba ninguno, no se guarda. El que está en
 * curso se manda al apagar y otra vez al terminar, con el mismo id: el último vale. Se borra de aquí cuando el celular contesta «listo».
 */
final class MovilViajes {
    private MovilViajes() { }

    private static final int KEEP = 60;
    private static final float SHORT = 300;           // metros: mover el carro en el parqueadero no es un viaje

    private static SharedPreferences p;
    private static JSONObject now;                    // el que está en curso
    private static long savedAt;

    static synchronized void open(Context c) {
        if (p != null) return;
        p = c.getSharedPreferences("movil_viajes", 0);
        try { String s = p.getString("ahora", null); now = s == null ? null : new JSONObject(s); } catch (JSONException e) { now = null; }
    }

    /** Al azar y no por la hora: la unidad puede encender siempre con la misma fecha equivocada, y el celular guarda uno por id. */
    private static String newId() { return new java.math.BigInteger(64, new java.security.SecureRandom()).setBit(64).toString(16).substring(1); }

    /** Un tramo, contado con lo mismo que la tarjeta del carro. */
    static synchronized void rode(float m, long ms, boolean fresh, String phone, long wall) {
        if (p == null) return;
        try {
            if (now != null && (fresh || wall < now.getLong("inicio"))) finish();
            if (now == null) now = new JSONObject().put("id", newId()).put("inicio", wall).put("m", 0).put("ms", 0);
            now.put("m", now.getDouble("m") + Math.max(0, m)).put("ms", now.getLong("ms") + Math.max(0, ms)).put("fin", wall);
            if (phone != null && !now.has("de")) now.put("de", phone);
            long t = SystemClock.elapsedRealtime();
            if (!fresh && t - savedAt < 20000) return;
            savedAt = t;
            p.edit().putString("ahora", now.toString()).apply();
        } catch (JSONException e) { now = null; }
    }

    /** Al prestar el carro y al devolverlo: lo de otro no es un viaje del dueño. */
    static synchronized void cut() { if (p != null) try { finish(); } catch (JSONException e) { now = null; } }

    private static void finish() throws JSONException {
        JSONObject v = now;
        now = null;
        SharedPreferences.Editor e = p.edit().remove("ahora");
        if (v != null && v.has("de") && v.getDouble("m") >= SHORT) {
            JSONArray q = queue(), rest = new JSONArray();
            for (int i = Math.max(0, q.length() - KEEP + 1); i < q.length(); i++) rest.put(q.get(i));
            e.putString("cola", rest.put(v).toString());
        }
        e.commit();
    }

    private static JSONArray queue() { try { return new JSONArray(p.getString("cola", "[]")); } catch (JSONException e) { return new JSONArray(); } }

    /** Los que faltan por entregarle a ese celular; con el que está en curso al final si se pide. */
    static synchronized JSONArray pending(String phone, boolean current) {
        JSONArray o = new JSONArray();
        if (p == null) return o;
        JSONArray q = queue();
        try {
            for (int i = 0; i < q.length(); i++) if (phone.equals(q.getJSONObject(i).optString("de"))) o.put(message(q.getJSONObject(i)));
            if (current && now != null && phone.equals(now.optString("de")) && now.getDouble("m") >= SHORT) o.put(message(now));
        } catch (JSONException ignored) { }
        return o;
    }

    private static JSONObject message(JSONObject v) throws JSONException {
        return new JSONObject().put("id", v.getString("id")).put("inicio", v.getLong("inicio")).put("fin", v.getLong("fin"))
            .put("km", Math.round(v.getDouble("m") / 100) / 10.0).put("minutos", v.getLong("ms") / 60000);
    }

    /** El celular ya lo tiene, o dejó de estar emparejado (id null: todos los suyos). */
    static synchronized void done(String phone, String id) {
        if (p == null) return;
        JSONArray q = queue(), rest = new JSONArray();
        for (int i = 0; i < q.length(); i++) {
            JSONObject v = q.optJSONObject(i);
            if (v != null && !(phone.equals(v.optString("de")) && (id == null || id.equals(v.optString("id"))))) rest.put(v);
        }
        p.edit().putString("cola", rest.toString()).commit();
        if (id == null && now != null && phone.equals(now.optString("de"))) now.remove("de");
    }
}
