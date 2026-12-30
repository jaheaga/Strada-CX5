package com.stradaos.launcher;

import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.SystemClock;

import org.json.JSONObject;

import java.util.Locale;

/** Fork: un destino que llega del celular se abre en la app del mapa que se usa en esta pantalla, en su misma ventana si está en una. */
final class MovilDestino {
    private MovilDestino() { }

    static final class Place {
        final double lat, lon; final String text, title;   // sin coordenadas, NaN
        Place(double lat, double lon, String text, String title) { this.lat = lat; this.lon = lon; this.text = text; this.title = title; }
        boolean point() { return !Double.isNaN(lat); }
    }

    /** null si no trae a dónde ir. Las coordenadas van las dos o ninguna, y dentro del mundo. */
    static Place read(JSONObject d) {
        double lat = d.optDouble("lat", Double.NaN), lon = d.optDouble("lon", Double.NaN);
        boolean ok = Math.abs(lat) <= 90 && Math.abs(lon) <= 180 && !(lat == 0 && lon == 0);   // NaN da falso
        String text = MovilConexion.clean(d.optString("texto", ""), 300), title = MovilConexion.clean(d.optString("titulo", ""), 80);
        if (!ok && text.length() == 0) return null;
        return new Place(ok ? lat : Double.NaN, ok ? lon : Double.NaN, text, title);
    }

    /** La dirección que entiende cada app. Waze y Google Maps arrancan la ruta; las demás muestran el lugar. */
    static String uri(String pkg, Place p) {
        String at = p.point() ? String.format(Locale.US, "%.6f,%.6f", p.lat, p.lon) : null, name = p.title.length() > 0 ? p.title : p.text;
        if ("com.waze".equals(pkg)) return "waze://?" + (at != null ? "ll=" + at : "q=" + enc(p.text)) + "&navigate=yes";
        if (pkg != null && pkg.startsWith("com.google.android.apps.maps")) return "google.navigation:q=" + (at != null ? at : enc(p.text));
        return at != null ? "geo:" + at + "?q=" + at + (name.length() > 0 ? "(" + enc(name) + ")" : "") : "geo:0,0?q=" + enc(p.text);
    }

    private static String enc(String s) {
        try { return java.net.URLEncoder.encode(s, "UTF-8").replace("+", "%20"); } catch (java.io.UnsupportedEncodingException e) { throw new RuntimeException(e); }
    }

    // ── abrirlo ──

    private static int turn;
    private static android.app.AlertDialog asking;

    static final int WAIT = 0, GO = 1, ASK = 2, DROP = 3;
    /** Sin saber de la reversa se espera un poco, por si llega el aviso. En reversa, después de LONG ya no se abre solo. */
    private static final long BLIND = 15000, LONG = 180000, END = 30 * 60000L;

    /**
     * Qué hacer con un destino que lleva «waited» esperando. Nunca se abre el mapa sin saber que la reversa está quitada: puede tapar la
     * cámara. Si no se sabe, se pregunta con una ventana de StradaAuto, que queda debajo de la cámara: quien la toca la está viendo.
     */
    static int next(int reverse, long waited) {
        if (waited > END) return DROP;                 // preguntar por algo de hace media hora ya no ayuda
        if (reverse == ReversaSabida.ON) return WAIT;
        if (reverse == ReversaSabida.OFF) return waited > LONG ? ASK : GO;
        return waited < BLIND ? WAIT : ASK;
    }

    /** Empezó o terminó un préstamo: lo que estaba esperando ya no va. */
    static void cancel() {
        turn++;
        if (asking != null) try { asking.dismiss(); } catch (Throwable ignored) { }
        asking = null;
    }

    /** null si se va a abrir; si no, la razón. En reversa espera: nada se pone encima de la cámara. */
    static String open(final Main m, final Place p) {
        String saved = m.prefs.getString("nav_app", null), win = m.mapWindowApp();
        ComponentName cn = saved == null || "internal".equals(saved) ? null : ComponentName.unflattenFromString(saved);
        final String pkg = win != null ? win : cn != null ? cn.getPackageName() : "internal".equals(saved) ? null : m.installedOf(Main.NAV_PKGS);
        if (pkg == null && !p.point()) { if (!m.prefs.getBoolean("map_live", true)) return "sin mapa"; }
        cancel();                                      // si llega otro mientras se espera, vale el último
        hold(m, pkg, p);
        return null;
    }

    private static void hold(final Main m, final String pkg, final Place p) {
        final int mine = turn;
        final long from = SystemClock.elapsedRealtime();
        new Runnable() { public void run() {
            if (mine != turn || m.isFinishing() || Prestado.on(m)) return;
            int what = next(ReversaSabida.state(), SystemClock.elapsedRealtime() - from);
            if (what == GO) go(m, pkg, p);
            else if (what == ASK && m.resumed) ask(m, pkg, p);
            else if (what == DROP) Guard.log("Destino del celular: media hora esperando, no se abrió");
            else m.h.postDelayed(this, 500);
        } }.run();
    }

    private static void ask(final Main m, final String pkg, final Place p) {
        android.util.Log.i("StradaMovil", "destino: se pregunta");
        asking = new TB(m, Main.dlg()).raw().setTitle(I18n.t("Destino del celular")).setMessage(name(p))
            .setPositiveButton(I18n.t("Ir ahora"), new android.content.DialogInterface.OnClickListener() { public void onClick(android.content.DialogInterface d, int w) {
                asking = null;
                if (ReversaSabida.state() == ReversaSabida.ON) hold(m, pkg, p); else go(m, pkg, p);
            } })
            .setNegativeButton(I18n.t("Cancelar"), null).show();
    }

    /** Corto, para un aviso o una ventana. */
    static String name(Place p) {
        String s = p.title.length() > 0 ? p.title : p.text.length() > 0 ? p.text : I18n.t("un punto en el mapa");
        return s.length() > 60 ? s.substring(0, 59).trim() + "…" : s;
    }

    private static void go(Main m, String pkg, Place p) {
        m.toast(I18n.t("Destino del celular") + ": " + name(p));
        if (pkg == null) {
            if (!p.point()) { m.findPlace(p.text); return; }
            Nav.Place to = new Nav.Place();
            to.name = p.title.length() > 0 ? p.title : p.text.length() > 0 ? p.text : I18n.t("Destino del celular");
            to.sub = p.text;
            to.lat = p.lat;
            to.lon = p.lon;
            m.goTo(to);
            return;
        }
        Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(uri(pkg, p))).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            android.os.Bundle window = pkg.equals(m.mapWindowApp()) ? m.mapWindowOptions() : null;
            if (window != null) m.startActivity(i, window); else m.startActivity(i);
            android.util.Log.i("StradaMovil", "destino en " + pkg + (m.winShown ? ", en su ventana" : ""));
        } catch (Throwable e) {
            Guard.log("Destino del celular en " + pkg + ": " + e.getClass().getSimpleName());
            m.toast("Esa app no pudo abrir el destino");
        }
    }
}
