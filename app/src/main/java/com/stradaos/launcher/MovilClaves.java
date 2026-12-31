package com.stradaos.launcher;

import android.content.Context;
import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.DataInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Fork: los celulares emparejados con StradaMobile y el QR que está a la vista. Cada celular tiene su clave. Van en la carpeta que
 * Android no copia (getNoBackupFilesDir), y no en las preferencias, que sí entran en su copia automática y en «adb backup».
 */
final class MovilClaves {
    private MovilClaves() { }

    static final long QR_FOR = 120000;
    private static final SecureRandom RANDOM = new SecureRandom();

    static final class Phone {
        final String id, name; final byte[] key; final long last;
        Phone(String id, String name, byte[] key, long last) { this.id = id; this.name = name; this.key = key; this.last = last; }
    }

    private static final String FILE = "movil.json";
    private static File from;                         // de dónde se leyó lo que está en memoria
    private static Map<String, Phone> phones;

    /** null antes de Android 5, que no tiene esa carpeta: ahí StradaMobile no se ofrece (Movil.can) y la lista está vacía. */
    @android.annotation.TargetApi(21)
    private static File file(Context c) {
        try { return new File(c.getNoBackupFilesDir(), FILE); } catch (NoSuchMethodError e) { return null; }
    }

    private static Map<String, Phone> open(Context c) {
        File f = file(c);
        if (phones != null && f != null && f.equals(from)) return phones;
        Map<String, Phone> m = new LinkedHashMap<String, Phone>();
        if (f != null && f.exists()) try {
            JSONArray l = new JSONArray(read(f));
            for (int i = 0; i < l.length(); i++) {
                JSONObject o = l.getJSONObject(i);
                byte[] k = MovilCifra.unb64(o.optString("k", null), 32);
                if (k != null) m.put(o.getString("id"), new Phone(o.getString("id"), o.optString("n"), k, o.optLong("t")));
            }
        } catch (Exception e) { Guard.log("StradaMobile: no se pudo leer la lista de celulares: " + e.getClass().getSimpleName()); }
        from = f;
        return phones = m;
    }

    private static String read(File f) throws IOException {
        byte[] b = new byte[(int) f.length()];
        DataInputStream in = new DataInputStream(new FileInputStream(f));
        try { in.readFully(b); } finally { in.close(); }
        return new String(b, "UTF-8");
    }

    /** Se escribe aparte y se cambia de una vez: si se va la corriente queda la lista de antes. false = no se guardó y nada cambia. */
    private static boolean save(Context c, Map<String, Phone> m) {
        File f = file(c);
        if (f == null) return false;
        File part = new File(f.getPath() + ".nuevo");
        try {
            JSONArray l = new JSONArray();
            for (Phone p : m.values()) l.put(new JSONObject().put("id", p.id).put("n", p.name).put("k", MovilCifra.b64(p.key)).put("t", p.last));
            FileOutputStream o = new FileOutputStream(part);
            try { o.write(l.toString().getBytes("UTF-8")); o.getFD().sync(); } finally { o.close(); }
            if (!part.renameTo(f)) throw new IOException("no se pudo cambiar");
            from = f;
            phones = m;
            return true;
        } catch (Exception e) {
            Guard.log("StradaMobile: no se pudo guardar la lista de celulares: " + e.getClass().getSimpleName());
            part.delete();
            return false;
        }
    }

    /** El usado más hace poco, primero. */
    static synchronized List<Phone> all(Context c) {
        List<Phone> l = new ArrayList<Phone>();
        for (Phone f : open(c).values()) {
            int at = 0;
            while (at < l.size() && l.get(at).last >= f.last) at++;
            l.add(at, f);
        }
        return l;
    }

    /** Separados por comas; los usa Prestado para anotar quién puede terminar un préstamo. */
    static synchronized String ids(Context c) {
        StringBuilder s = new StringBuilder();
        for (String id : open(c).keySet()) s.append(s.length() > 0 ? "," : "").append(id);
        return s.toString();
    }

    /** Los que se quisieron quitar y no se pudo guardar: siguen en la lista, para volver a intentarlo, pero ya no valen. */
    private static final java.util.Set<String> out = new java.util.HashSet<String>();

    /**
     * false = no quedó quitado: con el carro prestado no se quita ni se agrega ninguno, y sin poder escribir volvería al reiniciar.
     * Prestado va siempre por fuera y MovilClaves por dentro, como en Prestado.start: al revés, los dos hilos se esperan para siempre.
     */
    static boolean delete(Context c, String id) {
        synchronized (Prestado.class) {
            if (Prestado.on(c)) return false;
            synchronized (MovilClaves.class) {
                confirmed(id);
                Map<String, Phone> m = new LinkedHashMap<String, Phone>(open(c));
                if (m.remove(id) != null && !save(c, m)) { out.add(id); return false; }
                out.remove(id);
                return true;
            }
        }
    }

    /** Vuelve a intentar los que no se pudieron quitar. */
    static void retry(Context c) {
        List<String> l;
        synchronized (MovilClaves.class) { l = new ArrayList<String>(out); }
        for (String id : l) MovilConexion.delete(c, id);
    }

    /** Se conectó: cuándo y cómo dice que se llama. */
    static synchronized void seen(Context c, String id, String name) {
        Phone p = open(c).get(id);
        if (p == null) return;
        Map<String, Phone> m = new LinkedHashMap<String, Phone>(open(c));
        m.put(id, new Phone(id, name != null ? name : p.name, p.key, System.currentTimeMillis()));
        save(c, m);
    }

    static synchronized boolean has(Context c, String id) { return open(c).containsKey(id) && !out.contains(id); }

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
    static boolean accept(Context c, String id, String name, byte[] key) {
        synchronized (Prestado.class) {              // en el mismo orden que delete
            if (Prestado.on(c)) return false;
            synchronized (MovilClaves.class) {
                Phone o = offered();
                if (o == null || !o.id.equals(id)) return false;
                Map<String, Phone> m = new LinkedHashMap<String, Phone>(open(c));
                m.put(id, new Phone(id, name == null ? "" : name, key, System.currentTimeMillis()));
                return save(c, m);
            }
        }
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
