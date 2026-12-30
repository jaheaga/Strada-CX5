package com.stradaos.launcher;

import org.json.JSONObject;

/**
 * Fork: la copia completa, hecha a mano y cerrada con contraseña. Por dentro es la de siempre ({@link Backup#build}). Por fuera, solo la fecha y la
 * versión. Lleva «format» 2 y unos ajustes vacíos para que las versiones viejas la muestren y la rechacen sin tocar nada.
 * Los celulares emparejados, el PIN y el préstamo están en otros archivos y no van. PBKDF2 tarda: nunca en el hilo de la pantalla.
 */
final class CopiaCompleta {
    static final String KIND = "completa", KDF = "PBKDF2-HMAC-SHA256", CIPHER = "AES-256-GCM";

    private CopiaCompleta() { }

    static boolean is(JSONObject root) { return root != null && root.optInt("format", 1) == CopiaAuto.FORMAT && KIND.equals(root.optString("kind")); }

    static String name(String when) { return Backup.PREFIX + "-completa-" + when + Backup.EXT; }

    private static byte[] head(JSONObject o) throws Exception {
        String s = "";
        for (String k : new String[]{"app", "format", "kind", "version", "created", "kdf", "rounds", "salt", "cipher", "iv"}) s += k + "=" + o.get(k) + "\n";
        return s.getBytes("UTF-8");
    }

    static String close(String plain, char[] pass, String version, long now) throws Exception { return close(plain, pass, version, now, CopiaCifra.ROUNDS); }

    static String close(String plain, char[] pass, String version, long now, int rounds) throws Exception {
        if (!CopiaCifra.longEnough(pass)) throw new IllegalArgumentException("contraseña corta");
        byte[] salt = CopiaCifra.random(CopiaCifra.SALT), iv = CopiaCifra.random(CopiaCifra.IV);
        JSONObject o = new JSONObject().put("app", "StradaOS").put("format", CopiaAuto.FORMAT).put("kind", KIND).put("version", version).put("created", now)
            .put("kdf", KDF).put("rounds", rounds).put("salt", MovilCifra.b64(salt)).put("cipher", CIPHER).put("iv", MovilCifra.b64(iv)).put("prefs", new JSONObject());
        return o.put("data", MovilCifra.b64(CopiaCifra.seal(plain.getBytes("UTF-8"), pass, salt, iv, rounds, head(o)))).toString();
    }

    /** El texto de adentro. Lanza {@link CopiaCifra.Wrong} si la contraseña no es o si cambiaron el archivo. */
    static String open(JSONObject o, char[] pass) throws Exception {
        if (!is(o) || !KDF.equals(o.optString("kdf")) || !CIPHER.equals(o.optString("cipher"))) throw new java.io.IOException("copia de otra clase");
        String data = o.getString("data");
        byte[] salt = MovilCifra.unb64(o.getString("salt"), CopiaCifra.SALT), iv = MovilCifra.unb64(o.getString("iv"), CopiaCifra.IV),
            sealed = MovilCifra.unb64(data, data.length() * 6 / 8);
        if (salt == null || iv == null || sealed == null) throw new java.io.IOException("copia dañada");
        return new String(CopiaCifra.open(sealed, pass, salt, iv, o.getInt("rounds"), head(o)), "UTF-8");
    }
}
