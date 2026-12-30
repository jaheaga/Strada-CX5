package com.stradaos.launcher;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigInteger;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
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
    static final String TO_PHONE = "stradamobile v1 a>c", TO_CAR = "stradamobile v1 c>a", KEEP = "stradamobile v1 guardada";

    private final SecretKeySpec out, in;
    private long sent, got;

    /** a: el azar de la pantalla, que es la que llama; c: el del celular. */
    MovilCifra(byte[] k, byte[] a, byte[] c, boolean car) throws GeneralSecurityException {
        byte[] salt = join(a, c);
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

    private static volatile Boolean can;

    /** Lo que ya se sabe, sin hacer la prueba: null si todavía no. Sirve en el hilo de la pantalla. */
    static Boolean known() { return can; }

    /** ¿Esta pantalla puede cifrar? Se prueba de verdad, no por la versión, y una sola vez. */
    static synchronized boolean available() { return can != null ? can : (can = works()); }

    private static boolean works() {
        try {
            KeyPair a = ephemeral(), b = ephemeral();
            if (!Arrays.equals(shared(a, spki(b)), shared(b, spki(a)))) return false;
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

    // ── al emparejar: una clave que la foto del QR no da (punto 20) ──

    /** Lo que va antes de X e Y en la clave pública P-256 sin comprimir, en SPKI. */
    private static final byte[] HEAD = {0x30, 0x59, 0x30, 0x13, 0x06, 0x07, 0x2a, (byte) 0x86, 0x48, (byte) 0xce, 0x3d, 0x02, 0x01, 0x06, 0x08, 0x2a, (byte) 0x86, 0x48,
        (byte) 0xce, 0x3d, 0x03, 0x01, 0x07, 0x03, 0x42, 0x00, 0x04};
    static final int SPKI = HEAD.length + 64;
    private static final BigInteger P = new BigInteger("ffffffff00000001000000000000000000000000ffffffffffffffffffffffff", 16),
        B = new BigInteger("5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b", 16);

    /** De un solo uso. */
    static KeyPair ephemeral() throws GeneralSecurityException {
        KeyPairGenerator g = KeyPairGenerator.getInstance("EC");
        g.initialize(new ECGenParameterSpec("secp256r1"));
        return g.generateKeyPair();
    }

    static byte[] spki(KeyPair k) { return k.getPublic().getEncoded(); }

    /** Tiene que ser de P-256 y estar en la curva: y² = x³ − 3x + b. Se revisa aquí, sin confiar en lo que haga cada Android. */
    static boolean onCurve(byte[] spki) {
        if (spki == null || spki.length != SPKI || !Arrays.equals(Arrays.copyOf(spki, HEAD.length), HEAD)) return false;
        BigInteger x = new BigInteger(1, Arrays.copyOfRange(spki, HEAD.length, HEAD.length + 32)), y = new BigInteger(1, Arrays.copyOfRange(spki, HEAD.length + 32, SPKI));
        if (x.compareTo(P) >= 0 || y.compareTo(P) >= 0) return false;
        return y.multiply(y).mod(P).equals(x.multiply(x).multiply(x).subtract(x.multiply(BigInteger.valueOf(3))).add(B).mod(P));
    }

    static byte[] shared(KeyPair mine, byte[] theirs) throws GeneralSecurityException {
        if (!onCurve(theirs)) throw new GeneralSecurityException("esa clave no es de P-256");
        PublicKey k = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(theirs));
        KeyAgreement a = KeyAgreement.getInstance("ECDH");
        a.init(mine.getPrivate());
        a.doPhase(k, true);
        return a.generateSecret();
    }

    /** k ‖ Z: con esto se sacan las claves de la sesión y la que se guarda. */
    static byte[] join(byte[] a, byte[] b) {
        byte[] o = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, o, a.length, b.length);
        return o;
    }

    /** La que queda en lugar de la del QR. a: el azar de la pantalla; c: el del celular. */
    static byte[] keep(byte[] ikm, byte[] a, byte[] c) throws GeneralSecurityException { return key(ikm, join(a, c), KEEP).getEncoded(); }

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
