package com.stradaos.launcher;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.security.GeneralSecurityException;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Fork: el cifrado de StradaMobile (docs/PROTOCOLO.md de ese repositorio, v1 con sus precisiones): HKDF-SHA256 y tramas AES-256-GCM con un contador por
 * dirección. No importa nada de Android, para probarlo en la JVM. AES-GCM viene en Android desde la 5.0: antes, la función no está.
 */
final class MovilCifra {
    static final int MAX = 1 << 20;            // una trama, cifrada y con su sello
    static final int TAG = 16;
    static final String TO_PHONE = "stradamobile v1 a>c", TO_CAR = "stradamobile v1 c>a";

    private final SecretKeySpec out, in;
    private long sent, got;

    /** a: el azar de la pantalla, que es la que llama; c: el del celular. */
    MovilCifra(byte[] k, byte[] a, byte[] c, boolean car) throws GeneralSecurityException {
        byte[] salt = new byte[a.length + c.length];
        System.arraycopy(a, 0, salt, 0, a.length);
        System.arraycopy(c, 0, salt, a.length, c.length);
        SecretKeySpec toCar = key(k, salt, TO_CAR), toPhone = key(k, salt, TO_PHONE);
        out = car ? toPhone : toCar;
        in = car ? toCar : toPhone;
    }

    private static SecretKeySpec key(byte[] k, byte[] salt, String info) throws GeneralSecurityException {
        try { return new SecretKeySpec(hkdf(k, salt, info.getBytes("US-ASCII"), 32), "AES"); }
        catch (java.io.UnsupportedEncodingException e) { throw new GeneralSecurityException(e); }
    }

    /** RFC 5869. */
    static byte[] hkdf(byte[] ikm, byte[] salt, byte[] info, int length) throws GeneralSecurityException {
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(salt.length == 0 ? new byte[32] : salt, "HmacSHA256"));
        byte[] prk = m.doFinal(ikm), t = new byte[0], o = new byte[length];
        m.init(new SecretKeySpec(prk, "HmacSHA256"));
        for (int at = 0, i = 1; at < length; i++) {
            m.update(t); m.update(info); m.update((byte) i);
            t = m.doFinal();
            int n = Math.min(t.length, length - at);
            System.arraycopy(t, 0, o, at, n);
            at += n;
        }
        return o;
    }

    /** ¿Esta pantalla puede cifrar? Se prueba de verdad, no por la versión. */
    static boolean available() {
        try {
            byte[] k = new byte[32], r = new byte[32];
            MovilCifra car = new MovilCifra(k, r, r, true), phone = new MovilCifra(k, r, r, false);
            return Arrays.equals(phone.open(car.seal(new byte[]{1, 2, 3})), new byte[]{1, 2, 3});
        } catch (Throwable e) { return false; }
    }

    private static byte[] nonce(long n) {
        byte[] b = new byte[12];               // cuatro ceros y el contador, el byte grande primero
        for (int i = 11; i >= 4; i--) { b[i] = (byte) n; n >>>= 8; }
        return b;
    }

    synchronized byte[] seal(byte[] plain) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, out, new GCMParameterSpec(TAG * 8, nonce(sent++)));
        return c.doFinal(plain);
    }

    /** Lanza si alguien cambió, repitió, quitó o desordenó una trama. */
    byte[] open(byte[] sealed) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, in, new GCMParameterSpec(TAG * 8, nonce(got++)));
        return c.doFinal(sealed);
    }

    // ── tramas: cuatro bytes de largo y el contenido ──

    static void write(OutputStream o, byte[] b) throws IOException {
        if (b.length == 0 || b.length > MAX) throw new IOException("trama de " + b.length);
        byte[] f = new byte[4 + b.length];
        f[0] = (byte) (b.length >>> 24); f[1] = (byte) (b.length >>> 16); f[2] = (byte) (b.length >>> 8); f[3] = (byte) b.length;
        System.arraycopy(b, 0, f, 4, b.length);
        o.write(f);
        o.flush();
    }

    /** El largo se revisa antes de apartar memoria. */
    static byte[] read(DataInputStream in, int max) throws IOException {
        int n = in.readInt();
        if (n <= 0 || n > max) throw new IOException("trama de " + n);
        byte[] b = new byte[n];
        in.readFully(b);
        return b;
    }

    // ── base64url sin relleno: el de Android no está en la JVM ni el de Java antes de Android 8 ──

    private static final String ABC = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";

    static String b64(byte[] b) {
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < b.length; i += 3) {
            int v = (b[i] & 255) << 16 | (i + 1 < b.length ? (b[i + 1] & 255) << 8 : 0) | (i + 2 < b.length ? b[i + 2] & 255 : 0), n = Math.min(3, b.length - i) + 1;
            for (int j = 0; j < n; j++) s.append(ABC.charAt(v >> 18 - 6 * j & 63));
        }
        return s.toString();
    }

    /** null si no es base64url de esa cantidad de bytes. */
    static byte[] unb64(String s, int bytes) {
        if (s == null) return null;
        while (s.endsWith("=")) s = s.substring(0, s.length() - 1);
        if (s.length() != (bytes * 8 + 5) / 6) return null;
        byte[] o = new byte[bytes];
        int v = 0, bits = 0, at = 0;
        for (int i = 0; i < s.length(); i++) {
            int x = ABC.indexOf(s.charAt(i));
            if (x < 0) return null;
            v = (v << 6 | x) & 0xFFFF; bits += 6;
            if (bits >= 8) { bits -= 8; if (at < bytes) o[at++] = (byte) (v >> bits); }
        }
        return o;
    }
}
