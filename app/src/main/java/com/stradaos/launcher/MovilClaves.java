package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.SystemClock;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;

/**
 * Fork: los celulares emparejados con StradaMobile y el QR que está a la vista. Cada celular tiene su clave. Van en su propio archivo,
 * fuera de las copias de seguridad: una clave copiada a la memoria la leería cualquiera.
 */
final class MovilClaves {
    private MovilClaves() { }

    static final long QR_FOR = 120000;
    private static final SecureRandom RANDOM = new SecureRandom();

    static final class Phone {
        final String id, name; final byte[] key; final long last;
        Phone(String id, String name, byte[] key, long last) { this.id = id; this.name = name; this.key = key; this.last = last; }
    }

    private static SharedPreferences file(Context c) { return c.getSharedPreferences("movil", 0); }

    /** El usado más hace poco, primero. */
    static synchronized List<Phone> all(Context c) {
        SharedPreferences p = file(c);
        List<Phone> l = new ArrayList<Phone>();
        for (String id : p.getString("ids", "").split(",")) {
            byte[] k = MovilCifra.unb64(p.getString("k_" + id, null), 32);
            if (id.length() == 0 || k == null) continue;
            Phone f = new Phone(id, p.getString("n_" + id, ""), k, p.getLong("t_" + id, 0));
            int at = 0;
            while (at < l.size() && l.get(at).last >= f.last) at++;
            l.add(at, f);
        }
        return l;
    }

    static String ids(Context c) { return file(c).getString("ids", ""); }

    /** Con el carro prestado no se quita ni se agrega ninguno: false. */
    static synchronized boolean delete(Context c, String id) {
        if (Prestado.on(c)) return false;
        StringBuilder rest = new StringBuilder();
        for (Phone f : all(c)) if (!f.id.equals(id)) rest.append(rest.length() > 0 ? "," : "").append(f.id);
        confirmed(id);
        file(c).edit().putString("ids", rest.toString()).remove("k_" + id).remove("n_" + id).remove("t_" + id).commit();
        return true;
    }

    /** Se conectó: cuándo y cómo dice que se llama. */
    static synchronized void seen(Context c, String id, String name) {
        if (!file(c).contains("k_" + id)) return;
        SharedPreferences.Editor e = file(c).edit().putLong("t_" + id, System.currentTimeMillis());
        if (name != null) e.putString("n_" + id, name);
        e.apply();
    }

    static boolean has(Context c, String id) { return file(c).contains("k_" + id); }

    // ── el QR ──

    private static Phone offer;
    private static long offerAt;

    /** Un QR nuevo; el anterior deja de valer. */
    static synchronized Phone offer() {
        byte[] id = new byte[8], k = new byte[32];
        RANDOM.nextBytes(id);
        RANDOM.nextBytes(k);
        StringBuilder h = new StringBuilder();
        for (byte b : id) h.append(Character.forDigit(b >> 4 & 15, 16)).append(Character.forDigit(b & 15, 16));
        offerAt = SystemClock.elapsedRealtime();
        return offer = new Phone(h.toString(), "", k, 0);
    }

    static synchronized Phone offered() {
        if (offer != null && offerLeft() <= 0) offer = null;
        return offer;
    }

    static synchronized long offerLeft() { return offer == null ? 0 : Math.max(0, QR_FOR - (SystemClock.elapsedRealtime() - offerAt)); }

    static synchronized void withdraw() { offer = null; }

    /**
     * El celular demostró que leyó el QR: queda emparejado con la clave nueva, no con la del QR. El QR sigue en memoria hasta que
     * {@link #confirmed} diga que el celular también guardó, o hasta que venza: si se corta en medio, se repite y vale la última.
     * false si se venció o se cambió mientras tanto.
     */
    static synchronized boolean accept(Context c, String id, String name, byte[] key) {
        Phone o = offered();
        if (o == null || !o.id.equals(id) || Prestado.on(c)) return false;
        String ids = file(c).getString("ids", "");
        return file(c).edit().putString("ids", has(c, id) ? ids : ids.length() > 0 ? ids + "," + id : id).putString("k_" + id, MovilCifra.b64(key))
            .putString("n_" + id, name == null ? "" : name).putLong("t_" + id, System.currentTimeMillis()).commit();
    }

    /** El celular ya habló con la clave nueva: el QR no vale más. */
    static synchronized void confirmed(String id) { if (offer != null && offer.id.equals(id)) offer = null; }

    /** El QR a la vista, si todavía no lo ha leído nadie. */
    static synchronized Phone waiting(Context c) { Phone o = offered(); return o == null || has(c, o.id) ? null : o; }

    static String link(Phone o, String name) {
        try { return "stradamobile://emparejar?v=1&id=" + o.id + "&k=" + MovilCifra.b64(o.key) + "&n=" + java.net.URLEncoder.encode(name, "UTF-8").replace("+", "%20"); }
        catch (java.io.UnsupportedEncodingException e) { throw new RuntimeException(e); }
    }
}
