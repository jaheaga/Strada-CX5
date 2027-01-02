package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Fork: «Presté el carro». Mientras está puesto, StradaAuto no muestra ni guarda lo personal (destinos, nombre, etiqueta, papeles, ajustes) y
 * TemaProvider se lo dice a StradaCaller. Siempre hay un PIN para terminarlo, y se guarda para la próxima; nunca termina con un toque.
 * Los datos no se borran ni se mueven: solo se dejan de leer. Va en su propio archivo, fuera de las copias de seguridad: restaurar
 * una copia no lo quita ni lo pone.
 */
final class Prestado {
    private Prestado() { }

    static final int SHORT = 4, LONG = 8;            // cuántos números puede tener el PIN
    static final int FREE = 5;                      // intentos antes de tener que esperar
    private static final long WAIT = 60000L, MAX = 10 * 60000L;
    private static final int ROUNDS = 4000;

    private static volatile SharedPreferences p;
    private static volatile boolean on;

    private static synchronized SharedPreferences open(Context c) {
        if (p == null && c != null) {
            SharedPreferences f = c.getSharedPreferences("prestado", 0);
            on = f.getBoolean("on", false);
            if (on && f.getLong("number", 0) == 0) f.edit().putLong("number", newNumber()).commit();   // empezó con una versión que no lo tenía
            meters = f.getFloat("m", 0);
            ms = f.getLong("ms", 0);
            trips = f.getInt("trips", 0);
            p = f;
        }
        return p;
    }

    /** Ya cargado no espera a nadie: se pregunta a cada rato, y emparejar escribe con el candado puesto. */
    static boolean on(Context c) { if (p == null) open(c); return on; }

    private static long newNumber() { return 1 + (new SecureRandom().nextLong() >>> 2); }

    /** Cuál préstamo es: al azar y nunca 0; sin préstamo, 0. Así StradaCaller sabe si terminó uno y empezó otro mientras no estaba. */
    static synchronized long number(Context c) { return on(c) ? p.getLong("number", 0) : 0; }

    /** prestado, invitado y numero, leídos a la vez. */
    static synchronized Object[] row(Context c) { return new Object[]{on(c) ? 1 : 0, guest(c) ? 1 : 0, number(c)}; }

    static synchronized boolean guest(Context c) { return on(c) && p.getBoolean("guest", false); }

    /** Para lo que solo tiene las preferencias a mano; Main lo carga al abrir. */
    static boolean on() { return on; }

    // ── empezar y terminar ──

    static synchronized boolean hasPin(Context c) { open(c); return p.contains("pin") && p.contains("salt"); }

    static boolean start(Context c, String pin, String phone, boolean asked) { return start(c, pin, phone, asked, false); }

    /**
     * pin: null = el que ya está guardado. Sin ninguno no empieza: no habría cómo terminar. phone: el celular que estaba conectado, que
     * recibe el resumen; con asked, fue él quien lo pidió. Quién más puede terminarlo queda anotado aquí: uno emparejado después no sirve.
     * guest: el celular conectado por Bluetooth es de quien se lleva el carro; StradaCaller no lo esconde. Vale para todo este préstamo.
     */
    static synchronized boolean start(Context c, String pin, String phone, boolean asked, boolean guest) {
        if (on(c) || (pin == null ? !hasPin(c) : !valid(pin))) return false;
        String salt = p.getString("salt", null), h = p.getString("pin", null), oldSalt = salt, oldPin = h;
        if (pin != null) {
            byte[] s = new byte[16];
            new SecureRandom().nextBytes(s);
            salt = hex(s);
            h = hash(pin, s);
            if (h == null) return false;
        }
        meters = 0; ms = 0; trips = 0;
        if (!p.edit().clear().putString("salt", salt).putString("pin", h).putString("phone", phone).putString("ends", asked ? phone : MovilClaves.ids(c))
            .putBoolean("on", true).putBoolean("guest", guest).putLong("number", newNumber()).putLong("from", System.currentTimeMillis()).commit()) {
            p.edit().putBoolean("on", false).putString("salt", oldSalt).putString("pin", oldPin).commit();         // Android ya lo tiene en memoria: con otra cosa que se guarde quedaría prestado al reiniciar
            return false;
        }
        unsaved = false;
        on = true;
        TemaProvider.lentChanged(c);
        return true;
    }

    static final int OK = 0, WRONG = 1, HOLD = 2;

    /** Un intento con el PIN. Con HOLD no se miró: hay que esperar holdMs(). */
    static synchronized int tryPin(Context c, String pin) {
        if (!on(c)) return OK;
        if (holdMs(c) > 0) return HOLD;
        String saved = p.getString("pin", null), salt = p.getString("salt", null);
        String h = saved == null || salt == null || !valid(pin) ? null : hash(pin, unhex(salt));
        if (h != null && MessageDigest.isEqual(h.getBytes(), saved.getBytes())) { end(c); return OK; }
        int bad = p.getInt("bad", 0) + 1;
        SharedPreferences.Editor e = p.edit().putInt("bad", bad);
        if (bad >= FREE) e.putLong("hold", Math.min(MAX, WAIT << Math.min(6, bad - FREE))).putLong("holdAt", SystemClock.elapsedRealtime());
        e.commit();
        return WRONG;
    }

    /**
     * Lo que falta para poder probar otra vez. Cuenta con el reloj de encendido, así que cambiar la hora no sirve. Se va guardando lo que
     * falta: al reiniciar sigue desde ahí, y el tiempo apagada no cuenta porque no hay cómo saberlo.
     */
    static synchronized long holdMs(Context c) {
        open(c);
        long hold = p.getLong("hold", 0);
        if (hold <= 0) return 0;
        long at = p.getLong("holdAt", 0), now = SystemClock.elapsedRealtime();
        long waited = now < at ? now : now - at;            // un reloj menor es que se reinició: solo cuenta lo de este encendido
        long left = Math.max(0, hold - waited);
        if (now < at || left == 0 || waited >= 5000) p.edit().putLong("hold", left).putLong("holdAt", now).commit();
        return left;
    }

    /**
     * Lo pide un celular ya identificado. null = quedó como lo pidió; si no, la razón. Si ya hay un PIN en la pantalla sirve ese, y el que
     * llegue no se mira. El PIN nunca se escribe en un registro.
     */
    static synchronized String asked(Context c, String phone, boolean lend, String pin) {
        if (lend == on(c)) return null;
        if (!lend) {
            if (!canEnd(c, phone)) return "otro celular";
            end(c);
            return null;
        }
        if (hasPin(c)) pin = null;
        else if (pin.length() == 0) return "sin pin";
        else if (!valid(pin)) return "ilegible";
        return start(c, pin, phone, true) ? null : "fallo";
    }

    /** Además del PIN: el celular que lo pidió o, si se empezó en la pantalla, uno emparejado desde antes. */
    static synchronized boolean canEnd(Context c, String phone) { return on(c) && has("ends", phone); }

    private static boolean has(String key, String phone) { return phone.length() > 0 && java.util.Arrays.asList(p.getString(key, "").split(",")).contains(phone); }

    private static boolean unsaved;

    /** Terminó, pero no se pudo escribir: si se apaga ahora, al encender vuelve a estar prestado, con el mismo PIN. Se sigue intentando. */
    static synchronized boolean unsaved() {
        if (unsaved && !on && p != null) unsaved = !p.edit().putLong("retry", SystemClock.elapsedRealtime()).commit();
        return unsaved;
    }

    /** Termina sin PIN: solo lo llaman tryPin y, cuando exista, el celular emparejado ya identificado. */
    static synchronized void end(Context c) {
        if (!on(c)) return;
        unsaved = !p.edit().clear().putString("salt", p.getString("salt", null)).putString("pin", p.getString("pin", null))
            .putLong("lastNumber", p.getLong("number", 0)).putBoolean("lastTell", true).putString("lastFor", p.getString("phone", p.getString("ends", ""))).putLong("lastFrom", p.getLong("from", 0)).putLong("lastTo", System.currentTimeMillis())
            .putFloat("lastM", (float) meters).putLong("lastMs", ms).putInt("lastTrips", trips).putBoolean("lastNew", true).commit();
        on = false;
        TemaProvider.lentChanged(c);
    }

    // ── cuánto anduvo ──

    private static double meters;      // del préstamo en curso
    private static long ms, savedAt;
    private static int trips;

    /** Un tramo, contado con lo mismo que el viaje de la tarjeta. */
    static synchronized void rode(float m, long time, boolean newTrip) {
        if (!on || p == null) return;
        boolean first = trips == 0;
        if (first || newTrip) trips++;
        if (m > 0) meters += m;
        if (time > 0) ms += time;
        long now = SystemClock.elapsedRealtime();
        if (!first && !newTrip && now - savedAt < 20000) return;   // si se corta la corriente se pierden 20 s, no el viaje
        savedAt = now;
        p.edit().putFloat("m", (float) meters).putLong("ms", ms).putInt("trips", trips).apply();
    }

    /** Se apaga el carro: lo de los últimos segundos, sin esperar. */
    static synchronized void save() {
        unsaved();
        if (on && p != null) p.edit().putFloat("m", (float) meters).putLong("ms", ms).putInt("trips", trips).commit();
    }

    static final class Summary { long number, from, to, ms; float km; int trips; }

    /** El resumen del último préstamo, una sola vez; null si ya se mostró. */
    static synchronized Summary takeSummary(Context c) {
        open(c);
        if (on || !p.getBoolean("lastNew", false)) return null;
        p.edit().putBoolean("lastNew", false).apply();
        return last();
    }

    /** El resumen que falta contarle a ese celular: es del que estaba conectado al prestar o, sin ninguno, de uno emparejado desde antes. */
    static synchronized Summary summaryFor(Context c, String phone) {
        open(c);
        return !on && p.getBoolean("lastTell", false) && has("lastFor", phone) ? last() : null;
    }

    /** number: el de ese resumen. Una confirmación atrasada no borra el de otro préstamo. */
    static synchronized void summaryTold(Context c, long number) { open(c); if (p.getLong("lastNumber", 0) == number) p.edit().remove("lastTell").apply(); }

    private static Summary last() {
        Summary s = new Summary();
        s.number = p.getLong("lastNumber", 0);
        s.from = p.getLong("lastFrom", 0); s.to = p.getLong("lastTo", 0);
        s.km = p.getFloat("lastM", 0) / 1000; s.ms = p.getLong("lastMs", 0); s.trips = p.getInt("lastTrips", 0);
        return s;
    }

    // ── lo personal que está en las preferencias ──

    static String name(Main m) { return on(m) ? "" : m.prefs.getString("user_name", "").trim(); }
    static String tag(Main m) { return on(m) ? "" : m.prefs.getString("car_tag", "").trim(); }

    // ── el PIN ──

    static boolean valid(String pin) { return pin != null && pin.matches("[0-9]{" + SHORT + "," + LONG + "}"); }

    private static String hash(String pin, byte[] salt) {
        try {
            return hex(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(new PBEKeySpec(pin.toCharArray(), salt, ROUNDS, 160)).getEncoded());
        } catch (Exception e) { Guard.log("Prestado: " + e); return null; }
    }

    private static String hex(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
        return s.toString();
    }

    private static byte[] unhex(String s) {
        byte[] b = new byte[s.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        return b;
    }
}
