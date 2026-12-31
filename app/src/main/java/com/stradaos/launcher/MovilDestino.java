package com.stradaos.launcher;

import android.content.ComponentName;
import android.content.DialogInterface;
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
    /** Después de LONG seguidos en reversa ya no se abre solo: se pregunta. */
    private static final long LONG = 180000, END = 30 * 60000L;

    /**
     * Un destino que espera a que se quite la reversa. Si no se sabe cómo está, se abre de una: la unidad solo avisa los cambios, y nada
     * puede depender de usarla (el dueño, 31 dic. 2026). La pregunta queda debajo de la cámara, y se sigue mirando mientras pregunta.
     */
    static final class Turn {
        private long since = -1;                           // desde cuándo está en reversa
        private boolean late;

        /** WAIT y GO también quieren decir que, si se estaba preguntando, la ventana se cierra. waited: cuánto lleva, en ms. */
        int step(int reverse, long waited) {
            if (waited > END) return DROP;                 // preguntar por algo de hace media hora ya no ayuda
            if (reverse == ReversaSabida.ON) {
                if (since < 0) since = waited;
                late |= waited - since > LONG;
                return WAIT;
            }
            since = -1;
            return late ? ASK : GO;
        }
    }

    /** Empezó o terminó un préstamo, o llegó otro: lo que estaba esperando ya no va. */
    static void cancel() { turn++; close(); }

    private static void close() {
        android.app.AlertDialog d = asking;
        asking = null;
        if (d == null) return;
        android.util.Log.i("StradaMovil", "destino: se quita la pregunta");
        try { d.dismiss(); } catch (Throwable ignored) { }
    }

    /** null si se va a abrir; si no, la razón. En reversa espera: nada se pone encima de la cámara. */
    static String open(final Main m, final Place p) {
        String saved = m.prefs.getString("nav_app", null), win = m.mapWindowApp();
        ComponentName cn = saved == null || "internal".equals(saved) ? null : ComponentName.unflattenFromString(saved);
        final String pkg = win != null ? win : cn != null ? cn.getPackageName() : "internal".equals(saved) ? null : m.installedOf(Main.NAV_PKGS);
        if (pkg == null && !p.point()) { if (!m.prefs.getBoolean("map_live", true)) return "sin mapa"; }
        cancel();                                      // si llega otro mientras se espera, vale el último
        hold(pkg, p);
        return null;
    }

    /** Mira cada medio segundo hasta que se abre, se cancela o se descarta; ahí se acaba. */
    private static void hold(final String pkg, final Place p) {
        final int mine = turn;
        final long from = SystemClock.elapsedRealtime();
        final Turn w = new Turn();
        new Runnable() { private Main last = Movil.screen; public void run() {
            if (mine != turn) { last = null; return; }
            Main m = Movil.screen;                     // si la pantalla se rehízo, sigue con la de ahora
            if (m == null || m.isFinishing() || Prestado.on(m)) { cancel(); return; }
            if (m != last) {                           // la pregunta era de la de antes
                android.util.Log.i("StradaMovil", "destino: sigue en la pantalla nueva");
                close();
                last = m;
            }
            int reverse = CamaraVista.reverse();
            if (reverse == ReversaSabida.UNKNOWN && ReversaSabida.asleep() && !awake(m)) { m.h.postDelayed(this, 500); return; }   // la pantalla está apagada
            int what = w.step(reverse, SystemClock.elapsedRealtime() - from);
            if (what == ASK) { if (asking == null && m.resumed) ask(m, pkg, p); }
            else close();
            if (what == GO) { turn++; go(m, pkg, p); return; }
            if (what == DROP) { turn++; Guard.log("Destino del celular: media hora esperando, no se abrió"); return; }
            m.h.postDelayed(this, 500);
        } }.run();
    }

    /** Se le pregunta a Android: si se perdiera el aviso de pantalla encendida, el destino no se queda esperando. */
    private static boolean awake(Main m) {
        android.os.PowerManager p = (android.os.PowerManager) m.getSystemService(android.content.Context.POWER_SERVICE);
        return Main.SDK >= 20 ? p.isInteractive() : p.isScreenOn();
    }

    private static void ask(final Main m, final String pkg, final Place p) {
        android.util.Log.i("StradaMovil", "destino: se pregunta");
        final android.app.AlertDialog d = new TB(m, Main.dlg()).raw().setTitle(I18n.t("Destino del celular")).setMessage(name(p))
            .setPositiveButton(I18n.t("Ir ahora"), new DialogInterface.OnClickListener() { public void onClick(DialogInterface x, int w) {
                if (CamaraVista.reverse() == ReversaSabida.ON) return;      // acaba de entrar: se cierra y sigue esperando
                turn++;
                go(m, pkg, p);
            } })
            .setNegativeButton(I18n.t("Cancelar"), new DialogInterface.OnClickListener() { public void onClick(DialogInterface x, int w) { turn++; } })
            .setOnCancelListener(new DialogInterface.OnCancelListener() { public void onCancel(DialogInterface x) { turn++; } })   // Atrás o un toque por fuera
            .show();
        asking = d;
        d.setOnDismissListener(new DialogInterface.OnDismissListener() { public void onDismiss(DialogInterface x) { if (asking == d) asking = null; } });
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
