package com.stradaos.launcher;

import android.content.Context;
import android.net.DhcpInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;

import org.json.JSONObject;

import java.io.IOException;
import java.net.Socket;

/** Fork: une StradaMobile con la app: de dónde sale la dirección del celular y a quién se le avisa cuando algo cambia. */
final class Movil implements MovilConexion.Oyente, MovilConexion.Red {
    private static Movil one;
    /** Cambió la conexión o la lista de celulares; en el hilo de la pantalla. */
    static Runnable onChange;
    /** La pantalla abierta, o null. */
    static Main screen;

    private final Context c;
    private final Handler h = new Handler(Looper.getMainLooper());

    private Movil(Context c) { this.c = c; }

    /** Hay algún celular: entonces los viajes se cuentan aunque nada más los necesite. */
    static boolean paired(Context c) { return can() && !MovilClaves.all(c).isEmpty(); }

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
        if (!MovilClaves.all(app).isEmpty()) MovilViajes.open(app);
        MovilClaves.retry(app);   // después de abrir los viajes: los de ese celular también se van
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

    public String[] funciones() { return new String[]{"destinos", "copiloto", "estado", "viajes", "reuniones"}; }

    /**
     * Todo lo que puede pedir un celular está aquí: abrir un destino, la música, el volumen, el nombre de una reunión y prestar el
     * carro. Ninguna de estas llega al carro, y no se debe agregar una que llegue.
     */
    public void mensaje(final String id, final String t, final long n, final JSONObject d) {
        final int session = MovilConexion.session;
        h.post(new Runnable() { public void run() {
            if (!MovilClaves.has(c, id)) return;       // lo quitaron mientras esto esperaba su turno
            String no;
            try { no = act(id, t, d); } catch (RuntimeException e) { Guard.log("StradaMobile, " + t + ": " + e); no = "fallo"; }
            if (IGNORED.equals(no) || session != MovilConexion.session) return;   // la respuesta es solo de esa conexión
            try { MovilConexion.send(no == null ? "listo" : "no", no == null ? new JSONObject().put("n", n) : new JSONObject().put("n", n).put("razon", no), null); }
            catch (org.json.JSONException ignored) { }
        } });
    }

    private static final String IGNORED = "?";

    /** null = hecho; si no, la razón. */
    private String act(String id, String t, JSONObject d) {
        if ("reunion".equals(t) && Prestado.on(c) && d.optBoolean("activa")) return "prestado";     // el nombre de una reunión es del dueño
        if ("reunion".equals(t)) { MovilReunion.set(c, d.optBoolean("activa"), MovilConexion.clean(d.optString("app", "")), MovilConexion.clean(d.optString("titulo", ""), 120)); return null; }
        if ("mensaje".equals(t)) return "todavia no";
        if ("archivo".equals(t)) return "apagada";     // aquí todavía no se reciben archivos
        boolean known = "destino".equals(t) || "musica".equals(t) || "volumen".equals(t) || "prestado".equals(t);
        if (!known) return IGNORED;
        Main m = screen;
        if (m == null || m.isFinishing()) return "pantalla cerrada";
        if ("prestado".equals(t)) return lend(m, id, d);
        if ("volumen".equals(t)) { int by = d.optInt("paso"); if (by != 1 && by != -1) return "ilegible"; m.volumeStep(by); return null; }
        if ("musica".equals(t)) return music(m, d.optString("orden"));
        if (Prestado.on(m)) return "prestado";
        MovilDestino.Place p = MovilDestino.read(d);
        return p == null ? "sin lugar" : MovilDestino.open(m, p);
    }

    /** El botón de la tarjeta es uno solo para sonar y pausar: si ya está como se pide, no se toca. */
    private static String music(Main m, String order) {
        int key = "siguiente".equals(order) ? KeyEvent.KEYCODE_MEDIA_NEXT : "anterior".equals(order) ? KeyEvent.KEYCODE_MEDIA_PREVIOUS : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
        if (key == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
            boolean play = "play".equals(order);
            if (!play && !"pausa".equals(order)) return "ilegible";
            if (m.sounding() == null ? !play : m.sounding() == play) return m.sounding() == null ? "fallo" : null;
        }
        m.mediaClick(key).onClick(null);
        return null;
    }

    private static String lend(Main m, String id, JSONObject d) {
        boolean was = Prestado.on(m);
        if (!(d.opt("si") instanceof Boolean)) return "ilegible";     // sin decir qué se quiere no se termina un préstamo
        String no = Prestado.asked(m, id, d.optBoolean("si"), d.optString("pin", ""));
        if (Prestado.on(m) != was) {
            PrestadoPage.changed(m);
            if (was) PrestadoPage.summary(m);
        }
        return no;
    }

    public void cambio() { h.post(new Runnable() { public void run() { if (MovilConexion.connected() == null) MovilReunion.set(c, false, "", ""); else MovilViajes.open(c); if (onChange != null) onChange.run(); } }); }
}
