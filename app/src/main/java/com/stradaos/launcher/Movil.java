package com.stradaos.launcher;

import android.content.Context;
import android.net.DhcpInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONObject;

import java.io.IOException;
import java.net.Socket;

/** Fork: une StradaMobile con la app: de dónde sale la dirección del celular y a quién se le avisa cuando algo cambia. */
final class Movil implements MovilConexion.Oyente, MovilConexion.Red {
    private static Movil one;
    /** Cambió la conexión o la lista de celulares; en el hilo de la pantalla. */
    static Runnable onChange;

    private final Context c;
    private final Handler h = new Handler(Looper.getMainLooper());

    private Movil(Context c) { this.c = c; }

    /** Antes de Android 5 no se toca MovilCifra: le faltan clases y la app se cerraría. */
    static boolean can() { return Main.SDK >= 21 && !Boolean.FALSE.equals(MovilCifra.known()); }

    /** Al abrir la página: la prueba tarda y va aparte. Si esta pantalla no puede, la página se vuelve a dibujar. */
    static void check() {
        if (Main.SDK < 21 || MovilCifra.known() != null) return;
        new Thread("stradamobile-cifra") { @Override public void run() {
            if (!MovilCifra.available()) new Handler(Looper.getMainLooper()).post(new Runnable() { public void run() { if (onChange != null) onChange.run(); } });
        } }.start();
    }

    /** Al volver al inicio, al emparejar y al cambiar algo. Sin celulares no hace nada. */
    static void start(Context c) {
        if (!can()) return;
        Context app = c.getApplicationContext();
        if (MovilClaves.offered() == null && MovilClaves.all(app).isEmpty()) return;
        if (one == null) one = new Movil(app);
        MovilConexion.oyente = one;
        String v = "";
        try { v = app.getPackageManager().getPackageInfo(app.getPackageName(), 0).versionName; } catch (Exception ignored) { }
        MovilConexion.start(app, one, v);
    }

    // ── el camino hasta el celular ──

    /** El celular es el punto de acceso: su dirección es la puerta de enlace del Wi-Fi. */
    public String puerta() {
        try {
            DhcpInfo d = ((WifiManager) c.getSystemService(Context.WIFI_SERVICE)).getDhcpInfo();
            int g = d == null ? 0 : d.gateway;
            return g == 0 ? null : (g & 255) + "." + (g >> 8 & 255) + "." + (g >> 16 & 255) + "." + (g >> 24 & 255);
        } catch (Throwable e) { return null; }
    }

    /** Por el Wi-Fi aunque la pantalla tenga otra red con internet. */
    public Socket enchufe() throws IOException {
        Socket s = Main.SDK >= 21 ? WifiNet.socket(c) : null;
        return s != null ? s : new Socket();
    }

    public int puerto() { return MovilConexion.PORT; }

    // ── lo que llega ──

    public String[] funciones() { return new String[0]; }

    public void mensaje(String id, String t, long n, JSONObject d) { }

    public void cambio() { h.post(new Runnable() { public void run() { if (onChange != null) onChange.run(); } }); }
}
