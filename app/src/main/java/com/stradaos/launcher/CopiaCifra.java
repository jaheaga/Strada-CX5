package com.stradaos.launcher;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Fork: el cifrado de la copia completa. Todo es estándar: la clave sale de la contraseña con PBKDF2-HMAC-SHA256 (RFC 8018) y el contenido va en
 * AES-256-GCM, que además nota si alguien cambió el archivo. La contraseña no se guarda en ninguna parte: si se olvida, la copia no se abre.
 * No importa nada de Android, para probarlo en la JVM.
 */
final class CopiaCifra {
    static final int SHORTEST = 10, SALT = 16, IV = 12;
    static final int ROUNDS = 600000;                       // lo que recomienda OWASP para SHA-256
    private static final int LEAST = 100000, MOST = 5000000;   // un archivo ajeno no puede pedir una clave regalada ni dejar la pantalla ocupada
    private static final int MAX = 24 * 1024 * 1024;

    /** La contraseña no abre este archivo, o alguien lo cambió: con GCM no se distingue. */
    static final class Wrong extends Exception { }

    private CopiaCifra() { }

    static boolean longEnough(char[] pass) { return pass != null && Character.codePointCount(pass, 0, pass.length) >= SHORTEST; }

    static byte[] random(int n) { byte[] b = new byte[n]; new SecureRandom().nextBytes(b); return b; }

    /** head: lo que va a la vista en el archivo. Queda sellado: si lo cambian, no abre. */
    static byte[] seal(byte[] plain, char[] pass, byte[] salt, byte[] iv, int rounds, byte[] head) throws Exception {
        return run(Cipher.ENCRYPT_MODE, zip(plain), pass, salt, iv, rounds, head);
    }

    static byte[] open(byte[] sealed, char[] pass, byte[] salt, byte[] iv, int rounds, byte[] head) throws Exception {
        if (salt.length != SALT || iv.length != IV || rounds < LEAST || rounds > MOST) throw new java.io.IOException("copia dañada");
        byte[] zipped;
        try { zipped = run(Cipher.DECRYPT_MODE, sealed, pass, salt, iv, rounds, head); }
        catch (javax.crypto.BadPaddingException e) { throw new Wrong(); }   // AEADBadTagException es una de estas
        return unzip(zipped);
    }

    private static byte[] run(int mode, byte[] data, char[] pass, byte[] salt, byte[] iv, int rounds, byte[] head) throws GeneralSecurityException {
        byte[] secret = bytes(pass), key = null;
        try {
            key = pbkdf2(secret, salt, rounds, 32);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(mode, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, iv));
            c.updateAAD(head);
            return c.doFinal(data);
        } finally {
            Arrays.fill(secret, (byte) 0);
            if (key != null) Arrays.fill(key, (byte) 0);
        }
    }

    /** NFC: la misma «ñ» puede llegar de dos formas según el teclado. */
    private static byte[] bytes(char[] pass) {
        try { return Normalizer.normalize(new String(pass), Normalizer.Form.NFC).getBytes("UTF-8"); }
        catch (java.io.UnsupportedEncodingException e) { throw new IllegalStateException(e); }
    }

    /** RFC 8018, 5.2. A mano porque «PBKDF2WithHmacSHA256» solo viene desde Android 8. */
    static byte[] pbkdf2(byte[] pass, byte[] salt, int rounds, int length) throws GeneralSecurityException {
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(pass.length == 0 ? new byte[1] : pass, "HmacSHA256"));
        byte[] out = new byte[length], u = new byte[32], t = new byte[32];
        for (int at = 0, block = 1; at < length; at += 32, block++) {
            m.update(salt);
            m.update(new byte[]{(byte) (block >>> 24), (byte) (block >>> 16), (byte) (block >>> 8), (byte) block});
            m.doFinal(u, 0);
            System.arraycopy(u, 0, t, 0, 32);
            for (int i = 1; i < rounds; i++) {
                m.update(u);
                m.doFinal(u, 0);
                for (int j = 0; j < 32; j++) t[j] ^= u[j];
            }
            System.arraycopy(t, 0, out, at, Math.min(32, length - at));
        }
        return out;
    }

    private static byte[] zip(byte[] b) throws java.io.IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        GZIPOutputStream z = new GZIPOutputStream(o);
        z.write(b);
        z.close();
        return o.toByteArray();
    }

    private static byte[] unzip(byte[] b) throws java.io.IOException {
        GZIPInputStream z = new GZIPInputStream(new ByteArrayInputStream(b));
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        for (int n; (n = z.read(buf)) > 0; ) {
            o.write(buf, 0, n);
            if (o.size() > MAX) throw new java.io.IOException("copia demasiado grande");
        }
        return o.toByteArray();
    }
}
