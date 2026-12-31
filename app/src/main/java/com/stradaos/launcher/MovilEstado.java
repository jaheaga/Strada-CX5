package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Fork: lo que la pantalla le cuenta al celular: el carro, la canción, los viajes y el resumen del préstamo. Solo con uno conectado, y
 * solo datos frescos: el que falta no va. Aquí se lee; ninguna orden sale para el carro.
 */
final class MovilEstado {
    private static final long LOOK = 2000;

    private final Main m;
    private String to, state = "", song = "";
    private final java.util.Set<String> broken = new java.util.HashSet<String>();
    private JSONArray due = new JSONArray(), soon = new JSONArray();
    private long dueAt = Long.MIN_VALUE;

    MovilEstado(Main m) { this.m = m; }

    private final Runnable tick = new Runnable() { public void run() {
        String id = MovilConexion.connected();
        if (id == null) { to = null; return; }            // sin celular no se sigue mirando
        // cada cosa por su lado: un dato raro no puede cerrar la app ni dejar de contar lo demás
        try {
            if (!id.equals(to)) { to = id; state = song = ""; trips(MovilViajes.still()); loan(); }   // lo que no alcanzó a salir al apagar
            JSONObject s = state();
            if (!s.toString().equals(state)) { state = s.toString(); MovilConexion.send("estado", s.put("hora", System.currentTimeMillis()), null); }
        } catch (Throwable e) { broke("estado", e); }
        try {
            JSONObject t = song();
            if (!t.toString().equals(song)) { song = t.toString(); MovilConexion.send("musica", t, null); }
        } catch (Throwable e) { broke("música", e); }
        m.h.postDelayed(this, LOOK);
    } };

    /** Una vez por cada falla distinta, no cada dos segundos. */
    private void broke(String what, Throwable e) {
        String s = what + ": " + e;
        if (broken.add(s) && broken.size() <= 20) Guard.log("StradaMobile, " + s);
    }

    /** Se conectó o se fue. */
    void look() { m.h.removeCallbacks(tick); m.h.post(tick); }

    private final BroadcastReceiver off = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        if (!((android.os.PowerManager) m.getSystemService(Context.POWER_SERVICE)).isScreenOn()) bye.run();   // dormida, la unidad lo entrega al despertar
    } };

    void start() {
        m.registerReceiver(off, new IntentFilter(Intent.ACTION_SCREEN_OFF));   // al quitar el contacto, otras unidades apagan la pantalla; la Topway, ver ViajeSeguro
        look();
    }

    void stop() {
        m.h.removeCallbacks(tick);
        try { m.unregisterReceiver(off); } catch (Throwable ignored) { }
    }

    /** Se apaga la pantalla: lo último que se sabe, antes de perder el Wi-Fi. */
    final Runnable bye = new Runnable() { public void run() {
        if (MovilConexion.connected() == null) return;
        try {
            trips(true);
            MovilConexion.send("apagando", new JSONObject().put("estado", state().put("hora", System.currentTimeMillis())), null);
        } catch (Throwable e) { Guard.log("StradaMobile, al apagar: " + e); }
    } };

    // ── el carro ──

    private JSONObject state() throws JSONException {
        JSONObject o = new JSONObject().put("prestado", Prestado.on(m));
        CarCardData d = m.carCardData;
        if (CarCardData.aaFresh(Obd.FUEL)) o.put("gasolina", Math.round(Obd.FUEL.value));
        int left = d.rangeKm();
        if (left >= 0) o.put("autonomia", left);
        if (m.prefs.contains("odo_base_km")) o.put("km", Math.round(m.odoKm()));      // sin el del tablero, el número no dice nada
        if (MazdaCar.live(0x02) && MazdaCar.doors >= 0) o.put("puertas", doors(MazdaCar.doors));
        if (MazdaCar.live(0x02) && MazdaCar.flags >= 0) o.put("luces", (MazdaCar.flags & MazdaCar.LIGHTS) != 0);
        long t = android.os.SystemClock.elapsedRealtime();
        if (dueAt == Long.MIN_VALUE || t - dueAt > 60000) {     // cambian en días o en kilómetros: con una vez por minuto basta
            java.util.List<Object[]> l = d.due();
            due = texts(l, false);
            soon = texts(l, true);
            dueAt = t;
        }
        if (due.length() > 0) o.put("mantenimientos", due);
        o.put("pronto", soon);     // siempre, también vacía: si falta, el celular sabe que esta pantalla es de una versión vieja
        return o;
    }

    /** Los mantenimientos como se leen en la pantalla. soon: solo los que ella avisa, con el mismo texto (CarCardData.due). */
    static JSONArray texts(java.util.List<Object[]> due, boolean soon) {
        JSONArray a = new JSONArray();
        for (Object[] x : due) if (!soon || (Boolean) x[4] || (Double) x[0] <= 0) a.put(x[2] + ": " + x[3]);
        return a;
    }

    /** Las abiertas; vacía = todas cerradas. */
    static JSONArray doors(int d) {
        JSONArray a = new JSONArray();
        if ((d & MazdaCar.DRIVER) != 0) a.put("conductor");
        if ((d & MazdaCar.PASSENGER) != 0) a.put("pasajero");
        if ((d & MazdaCar.REAR) != 0) a.put("atras");
        if ((d & MazdaCar.TRUNK) != 0) a.put("baul");
        return a;
    }

    // ── la canción ──

    private JSONObject song() throws JSONException {
        JSONObject o = new JSONObject();
        if (m.songTitle() != null) o.put("titulo", m.songTitle());
        if (m.songArtist() != null) o.put("artista", m.songArtist());
        if (m.sounding() != null) o.put("sonando", m.sounding().booleanValue());
        return o;
    }

    // ── viajes y préstamo ──

    private void trips(boolean current) throws JSONException {
        final String id = MovilConexion.connected();
        if (id == null) return;
        JSONArray l = MovilViajes.pending(id, current);
        for (int i = 0; i < l.length(); i++) {
            final String trip = l.getJSONObject(i).getString("id");
            MovilConexion.send("viaje", l.getJSONObject(i), new MovilConexion.Done() { public void done() { MovilViajes.done(id, trip); } });
        }
    }

    /** El carro ya no está prestado: cuánto anduvo, a quien lo tenía conectado al prestarlo o, si no había nadie, al primero que llegue. */
    private void loan() throws JSONException {
        final String id = MovilConexion.connected();
        final Prestado.Summary s = Prestado.summaryFor(m, id);
        if (s == null) return;
        MovilConexion.send("resumenPrestado", new JSONObject().put("desde", s.from).put("hasta", s.to).put("km", Math.round(s.km * 10) / 10.0)
            .put("minutos", s.ms / 60000).put("viajes", s.trips), new MovilConexion.Done() { public void done() { Prestado.summaryTold(m, s.number); } });
    }

    /** Terminó el préstamo con el celular conectado. */
    void again() { to = null; look(); }
}
