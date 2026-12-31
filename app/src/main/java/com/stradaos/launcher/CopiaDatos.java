package com.stradaos.launcher;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.regex.Pattern;

/**
 * Fork: qué ajustes van en la copia automática, que queda a la vista en la memoria. Se decide por lista de lo PERMITIDO: un dato nuevo no se guarda
 * hasta anotarlo aquí. Quedan fuera a propósito: nombre, placa, nombre del carro, lugares, ciudad, destinos, viajes, direcciones y claves de servicios,
 * licencias, adaptador del escáner, accesos propios, nombres escritos a mano y qué apps se usan más. copia-jvm.sh avisa de los que nadie clasificó.
 *
 * Los textos se revisan además por su forma: una palabra sin espacios ni «://», como un color o el paquete de una app. Una frase o una dirección no pasa.
 */
final class CopiaDatos {
    private CopiaDatos() { }

    private static HashSet<String> set(String s) { return new HashSet<String>(Arrays.asList(s.trim().split("\\s+"))); }

    static final HashSet<String> YES_NO = set("aa_map_btn aa_off_bt aa_panel_open allow_easyconn auto_bright auto_sun auto_update boot_open boot_play bt_auto3 "
        + "bt_open_connect car_speed cards_player_open carb_ov_open ck_wide ar_wide cobalto_accent cover_online cr_hidden cr_live cr_nav cx5_al_door cx5_al_brake cx5_al_belt "
        + "cx5_al_lights cx5_rotate dock_fill dock_labels fyt_data fyt_temp fyt_volt gps_passive gps_sats hide_navbar hl_on hl_on0 hl_on1 hl_stack hl_swap home_guard home_never "
        + "idle_on layout_mig_222 link_bt_audio link_cards link_handle link_on link_tab_mig map_cross_names map_gauge map_heading map_live map_road_name map_tilt map_traffic "
        + "map_upright_names map_win_force nav_alternatives nav_avoid_motorways nav_avoid_tolls nav_eta_clock nav_incidents nav_lanes nav_speed_alert nav_speed_cams "
        + "nav_speed_sound nav_tls_compat nav_voice notif_hint_off obd_ai_vin obd_autostart obd_bar obd_bar_btn obd_handle obd_multi obd_on obd_panel_auto obd_speed obd_voice "
        + "oil_home oil_on prem_map_only ra_bump ra_cam ra_early ra_rail ra_toll ra_tunnel road_alerts road_limit setup_done show_car show_player speed_warn_sound speedo_rpm "
        + "status_icons theme_delay_on video_flat weather_on welcome_on welcome_voice");
    static final HashSet<String> WHOLE = set("aa_media_style accent beep_route bright_dark bt_return_ms center_page cx5_fuel dark_end dark_start dock_count dock_icon_size "
        + "drawer_cols drawer_icon faro_mapa font_size idle_color idle_min idle_size idle_speed map_bright map_car_pos map_gauge_size map_speed_zoom map_style_day "
        + "map_style_night map_win_floats mg_dim mg_glass nav_btn_size nav_speed_tol obd_usb_baud ra_how road_limit_margin road_limit_sound speedo speed_warn_hide "
        + "theme_delay_dark theme_delay_light welcome_voice_route");
    static final HashSet<String> LONG = set("obd_chart_win");
    static final HashSet<String> DECIMAL = set("ar_ms ar_mx ar_my cx5_trip_cal obd_displacement odo_base_km odo_gps_m oil_interval_km oil_last_km oil_snooze_km speed_warn_kmh");
    static final HashSet<String> WORD = set("aa apps_manual apps_order ar_dock boot_app bt btaudio cam carb_car carb_dock cards_dock cards_player carplay center_card ck_dock "
        + "ck_player clock conn_app conn_buttons cr_side cr_tab dock_mode dock_style faro_car files hidden_apps hl_bg hl_data hl_dir hl_in0 hl_in1 icon_pack lang layout_mode "
        + "maint_unit map_gauge_corner map_home map_theme mg_wall mg_win music_app nav_app nav_btn_side obd_bar_items obd_panel_side obd_protocol obd_units player_app "
        + "player_side premium_theme radio rail_side settings speed_offset speed_offset_unit road_limit_margin_unit speed_unit temp_unit theme video_moving");
    /** Los que llevan un número o el nombre de un dato al final. */
    private static final Pattern WORD_N = Pattern.compile("(dock|cards_app|cr_app|link_app)_\\d{1,2}|mapbtn_(aauto|cristal)_[hv]"),
        YES_NO_N = Pattern.compile("obd_alert_[a-z0-9_]{1,30}"), DECIMAL_N = Pattern.compile("obd_thr_[a-z0-9_]{1,30}");
    static final String MAINT = "maint", RADIO = "cx5_radio_favs", BAR = "aa_dock";

    private static final Pattern SHAPE = Pattern.compile("[A-Za-z0-9_.,:;|/$#+\\-]{0,20000}");

    /** Una app, un color, una opción. Los accesos propios llevan a lugares, páginas o contactos: no van. */
    private static boolean word(String v) {
        return SHAPE.matcher(v).matches() && !v.contains("//") && !v.contains(Accesos.PKG) && !v.contains(":/");
    }

    /** La letra del tipo con que se guarda ('s', 'b', 'i', 'l', 'f'), o 0 si ese dato no va en la automática. */
    static char type(String k) {
        if (YES_NO.contains(k) || YES_NO_N.matcher(k).matches()) return 'b';
        if (WHOLE.contains(k)) return 'i';
        if (LONG.contains(k)) return 'l';
        if (DECIMAL.contains(k) || DECIMAL_N.matcher(k).matches()) return 'f';
        if (WORD.contains(k) || WORD_N.matcher(k).matches() || MAINT.equals(k) || RADIO.equals(k) || BAR.equals(k)) return 's';
        return 0;
    }

    /** Lo que se puede guardar de ese dato, o null si no va. Sirve igual para lo que llega en un archivo. */
    static Object clean(String k, Object v) {
        char t = type(k);
        if (t == 'b') return v instanceof Boolean ? v : null;
        if (t == 'i') return v instanceof Integer ? v : null;
        if (t == 'l') return v instanceof Long ? v : null;
        if (t == 'f') return v instanceof Float && !Float.isNaN((Float) v) && !Float.isInfinite((Float) v) ? v : null;
        if (t != 's' || !(v instanceof String)) return null;
        String s = (String) v;
        try {
            if (MAINT.equals(k)) return maint(new JSONArray(s)).toString();
            if (RADIO.equals(k)) return radio(new JSONArray(s)).toString();
            if (BAR.equals(k)) return bar(new JSONArray(s));
        } catch (Throwable e) { return null; }
        return word(s) ? s : null;
    }

    private static final String[] NUMBERS = {"km", "mo", "dd", "lkm", "ld", "sz", "sd"}, WORDS = {"t", "ic", "tu"};

    /** Mantenimientos: qué, cada cuánto y cuándo. El nombre escrito a mano se cambia por la marca «own». */
    static JSONArray maint(JSONArray a) throws org.json.JSONException {
        JSONArray out = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.getJSONObject(i), c = new JSONObject();
            for (String k : NUMBERS) {
                double d = o.optDouble(k, Double.NaN);
                if (o.opt(k) instanceof Number && !Double.isNaN(d) && !Double.isInfinite(d)) c.put(k, o.get(k));
            }
            for (String k : WORDS) if (o.opt(k) instanceof String && word(o.getString(k))) c.put(k, o.getString(k));
            if (o.optString("n", "").length() > 0 || o.optBoolean("own")) c.put("own", true);
            out.put(c);
        }
        return out;
    }

    /** Emisoras: la frecuencia y su nombre, que manda la emisora. */
    private static JSONArray radio(JSONArray a) throws org.json.JSONException {
        JSONArray out = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            JSONArray f = a.getJSONArray(i);
            out.put(new JSONArray().put(f.getInt(0)).put(f.optString(1, "")));
        }
        return out;
    }

    /** Los botones de la barra de Aauto, sin los nombres que se les puso. Si alguno es un acceso propio, no va ninguno: a medias quedaría otra barra. */
    private static String bar(JSONArray a) throws org.json.JSONException {
        JSONArray out = new JSONArray();
        for (int i = 0; i < a.length(); i++) {
            String target = a.getJSONArray(i).getString(0);
            if (!word(target)) return null;
            JSONArray b = new JSONArray().put(target).put("");
            if (BotonCelular.ID.equals(a.getJSONArray(i).optString(2))) b.put(BotonCelular.ID);   // el botón del celular, con lo que había en su puesto (DockList)
            out.put(b);
        }
        return out.toString();
    }
}
