package com.stradaos.launcher;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Fork: encuentra la cámara frontal en la red de la pantalla. Mira solo la red propia (las 254 direcciones vecinas) y solo pregunta lo
 * que pregunta cualquier reproductor de RTSP: OPTIONS y DESCRIBE. No manda claves ni cambia nada en la cámara.
 */
final class CamaraBusca {
    private CamaraBusca() { }

    static final int PORT = 554;
    /** La guía de VIOFO dice «rtsp://IP»; la de la A129, «rtsp://IP/xxx.mov». */
    static final String[] PATHS = {"", "/xxx.mov"};

    static final class Found {
        final String ip, path, codec;   // path y codec: null si contesta pero no describe el video
        Found(String ip, String path, String codec) { this.ip = ip; this.path = path; this.codec = codec; }
        String url(int port) { return "rtsp://" + ip + (port == PORT ? "" : ":" + port) + (path == null || path.length() == 0 ? "/" : path); }
    }

    /** ¿Hay una cámara (o cualquier cosa que hable RTSP) en esa dirección? Primero el camino que ya sirvió. null si no contesta. */
    static Found look(String ip, int port, String known, int timeout) {
        if (!speaks(ip, port, timeout)) return null;
        List<String> paths = new ArrayList<String>();
        if (known != null) paths.add(known);
        for (String p : PATHS) if (!paths.contains(p)) paths.add(p);
        for (String p : paths) {
            String sdp = ask("DESCRIBE", "rtsp://" + ip + ":" + port + (p.length() == 0 ? "/" : p), ip, port, Math.max(timeout, 2500));
            if (sdp != null && sdp.startsWith("RTSP/1.0 200") && sdp.contains("m=video")) return new Found(ip, p, codec(sdp));
        }
        return new Found(ip, null, null);
    }

    static boolean speaks(String ip, int port, int timeout) {
        String r = ask("OPTIONS", "rtsp://" + ip + ":" + port + "/", ip, port, timeout);
        return r != null && r.startsWith("RTSP/1.");
    }

    static String codec(String sdp) {
        String u = sdp.toUpperCase(java.util.Locale.US);
        return u.contains("H265/") || u.contains("HEVC/") ? "H.265" : u.contains("H264/") ? "H.264" : "?";
    }

    /** Las otras direcciones de la misma red que «own». */
    static List<String> around(String own) {
        List<String> out = new ArrayList<String>();
        int dot = own == null ? -1 : own.lastIndexOf('.');
        if (dot < 0) return out;
        for (int i = 1; i < 255; i++) { String ip = own.substring(0, dot + 1) + i; if (!ip.equals(own)) out.add(ip); }
        return out;
    }

    /** Pregunta a todas a la vez; unos 5 s si ninguna contesta. La que describe un video va primero. */
    static List<Found> scan(List<String> ips, final int port, final int timeout) {
        final List<Found> hits = Collections.synchronizedList(new ArrayList<Found>());
        ExecutorService pool = Executors.newFixedThreadPool(32);
        for (final String ip : ips) pool.execute(new Runnable() { public void run() {
            Found f = look(ip, port, null, timeout);
            if (f != null) hits.add(f);
        } });
        pool.shutdown();
        try { pool.awaitTermination(20, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        pool.shutdownNow();
        List<Found> out = new ArrayList<Found>();
        synchronized (hits) {
            for (Found f : hits) if (f.path != null) out.add(f);
            for (Found f : hits) if (f.path == null) out.add(f);
        }
        return out;
    }

    /** Una pregunta y su respuesta entera (encabezado y contenido, 16 KB como máximo); null si no hubo. */
    private static String ask(String method, String url, String ip, int port, int timeout) {
        Socket s = new Socket();
        try {
            s.connect(new InetSocketAddress(ip, port), timeout);
            s.setSoTimeout(Math.max(timeout, 1500));
            s.getOutputStream().write((method + " " + url + " RTSP/1.0\r\nCSeq: 1\r\n" + ("DESCRIBE".equals(method) ? "Accept: application/sdp\r\n" : "") + "\r\n").getBytes("US-ASCII"));
            s.getOutputStream().flush();
            InputStream in = s.getInputStream();
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] buf = new byte[2048];
            while (b.size() < 16384) {
                int n;
                try { n = in.read(buf); } catch (java.net.SocketTimeoutException e) { break; }
                if (n < 0) break;
                b.write(buf, 0, n);
                if (whole(b.toString("ISO-8859-1"))) break;
            }
            return b.size() == 0 ? null : b.toString("ISO-8859-1");
        } catch (IOException e) { return null; }
        finally { try { s.close(); } catch (IOException ignored) { } }
    }

    private static boolean whole(String r) {
        int end = r.indexOf("\r\n\r\n");
        if (end < 0) return false;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?i)\r\ncontent-length: *([0-9]{1,6})").matcher(r.substring(0, end + 2));
        return !m.find() || r.length() >= end + 4 + Integer.parseInt(m.group(1));
    }
}
