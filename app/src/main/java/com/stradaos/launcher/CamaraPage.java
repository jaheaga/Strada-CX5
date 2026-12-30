package com.stradaos.launcher;

import android.content.SharedPreferences;
import android.widget.LinearLayout;

/** Fork: los ajustes de la cámara frontal, en Ajustes › Conexión. */
final class CamaraPage {
    private CamaraPage() { }

    static void rows(final Main m, LinearLayout body) {
        final SharedPreferences p = m.prefs;
        LinearLayout c = m.section(body, "Cámara frontal");
        final boolean off = p.getBoolean("camara_off", false);
        m.toggle(c, "Usar la cámara frontal", off && p.getInt("camara_fell", 0) > 1 ? "Se apagó sola: tumbó dos veces el reproductor de Android, el mismo de la música" : "Apágala si te corta la música", !off, new Main.IntCb() { public void on(int i) {
            p.edit().putBoolean("camara_off", i != 1).remove("camara_fell").apply();
            m.showSettings(Main.C_CONN);
        }});
        if (off) return;
        m.row(c, "Ver la cámara", "Una VIOFO en Wi-Fi Station, en el mismo punto de acceso que esta pantalla. Solo con el carro quieto", null, new Runnable() { public void run() { m.carLinks.camara.show(); } });
        String typed = p.getString("camara_url", ""), ip = p.getString("camara_ip", "");
        m.row(c, "Dirección de la cámara", "La busca sola. Escríbela solo si no la encuentra", typed.length() > 0 ? typed : ip.length() > 0 ? ip : I18n.t("Automática"),
            new Runnable() { public void run() { address(m, new Runnable() { public void run() { m.showSettings(Main.C_CONN); } }); } });
        if (p.contains("camara_last")) m.row(c, "La última vez que se vio", "Tamaño, formato y lo que tardó en salir", p.getString("camara_last", ""), null);
    }

    static void address(final Main m, final Runnable after) {
        m.askText("Dirección de la cámara (vacío: buscarla sola)", m.prefs.getString("camara_url", ""), new Main.TextCb() { public void on(String v) {
            String u = clean(v);
            if (u == null) { m.toast("Escríbela como 192.168.43.20"); return; }
            m.prefs.edit().putString("camara_url", u).remove("camara_ip").remove("camara_path").apply();
            after.run();
        } });
    }

    /** «192.168.43.20» o «rtsp://…»; vacío = automática; null = no sirve. */
    static String clean(String v) {
        v = v == null ? "" : v.trim();
        if (v.length() == 0) return "";
        if (v.matches("(?i)rtsp://[^\\s/]+(/\\S*)?")) return v;
        return v.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}(:[0-9]{1,5})?(/\\S*)?") ? "rtsp://" + v + (v.indexOf('/') < 0 ? "/" : "") : null;
    }
}
