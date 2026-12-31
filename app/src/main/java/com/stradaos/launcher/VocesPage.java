package com.stradaos.launcher;

import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fork: Ajustes → «Alertas con sonido». El único sitio donde se encienden o se apagan las alertas que suenan (Sonidos). */
final class VocesPage {
    private VocesPage() { }

    private static final String FIRST = "Primero enciende «Dejar que suenen»";

    /** En la página de cada función, la fila que trae aquí y dice si hoy suena. */
    static void link(final Main m, LinearLayout card, String sub, String... who) {
        boolean any = false;
        for (String w : who) any |= Sonidos.can(m.prefs, w);
        m.row(card, "Alertas con sonido", sub, any ? "Encendido" : "Apagado", new Runnable() { public void run() {
            int cat = m.settingsCat, y = m.settingsScroll == null ? 0 : m.settingsScroll.getScrollY();
            String sub = m.settingsSub;
            m.showSettings(Main.C_VOICES);
            from = cat;
            fromSub = sub;
            fromY = y;
        } });
    }

    /** De qué página se llegó por una de esas filas, para que Atrás vuelva a ella; -1 si se entró por el menú. */
    static int from = -1;
    private static String fromSub;
    private static int fromY;

    static boolean back(Main m) {
        if (m.settingsCat != Main.C_VOICES || from < 0) return false;
        m.settingsSub = fromSub;
        m.settingsScrollCat = from;                    // y al mismo punto de esa página
        m.settingsScrollSub = fromSub == null ? "" : fromSub;
        m.settingsPendingY = fromY;
        m.showSettings(from);
        return true;
    }

    static void draw(final Main m, LinearLayout body) {
        final boolean on = Sonidos.on(m.prefs);
        LinearLayout g = m.section(body, "Interruptor general");
        m.toggle(g, "Dejar que suenen", on ? "Suenan solo las que enciendas aquí abajo" : "Apagado, ninguna suena. Se siguen viendo en la pantalla",
            on, new Main.IntCb() { public void on(int i) {
                m.prefs.edit().putBoolean("voces_on", i == 1).apply();
                changed(m, i, null);
            }});
        TextView n = m.tv("La voz de navegación se maneja en Mapa y clima. La música, los videos, las llamadas y los sensores de reversa no cambian.", 13, Main.MUTED, false);
        n.setSingleLine(false);
        n.setPadding((int) (6 * m.s), 0, 0, (int) (6 * m.s));
        body.addView(n);

        LinearLayout c = m.section(body, "Tu carro");
        one(m, c, "Alertas del escáner", "Voz y pitido: motor, batería, códigos de falla y Datos propios", Sonidos.SCANNER);
        if (CarProfile.has(m, CarProfile.CAN)) {
            one(m, c, "Puerta o baúl abierto", "Voz al andar, mientras StradaAuto está en pantalla", CarAlerts.DOOR);
            one(m, c, "Freno de mano puesto", "Voz al andar. Sin comprobar todavía en el carro", CarAlerts.BRAKE);
            one(m, c, "Cinturones", "Voz al andar. Sin comprobar todavía en el carro", CarAlerts.BELT);
            one(m, c, "Luces encendidas", "Voz al abrir la puerta del conductor, aunque el motor siga encendido", CarAlerts.LIGHTS);
        }
        pause(m, c, on);

        LinearLayout v = m.section(body, "Velocidad y vía");
        one(m, v, "Alerta de velocidad", m.prefs.getFloat("speed_warn_kmh", 0) > 0 ? "Un pitido al pasarla y cada 15 s mientras sigas por encima"
            : "Para que suene, escoge antes la velocidad en Tu vehículo", Sonidos.SPEED);
        some(m, v, "Límite de la vía", m.prefs.getBoolean("road_limit", true) ? "Al pasarte del límite de la calle por donde vas"
            : "Para que suene, enciende antes el límite en Mapa y clima", Sonidos.LIMIT, "Sin sonido", "Un pitido", "Un pitido y luego repetido");
        if (Sonidos.chosen(m.prefs, Sonidos.LIMIT) == 2) margin(m, v);
        some(m, v, "Alertas de vía", m.prefs.getBoolean("road_alerts", false) ? "Radares, pasos de tren y lo demás que tengas encendido"
            : "Para que suenen, enciéndelas antes en Mapa y clima", Sonidos.ROAD, "Sin sonido", "Con un pitido", "Con voz");
        pause(m, v, on);

        LinearLayout w = m.section(body, "Al encender");
        one(m, w, "Saludo por voz", !m.prefs.getBoolean("welcome_on", false) ? "Para que suene, enciende antes la bienvenida en Sistema"
            : Welcome.voiceNote != null ? Welcome.voiceNote : "Con la voz de la pantalla, sin internet. Si no hay voz para tu idioma, solo sale el texto", Sonidos.WELCOME);
        pause(m, w, on);

        how(m, m.section(body, "Probar y ajustar"));
    }

    /** Por dónde sale el sonido, y cómo oírlo sin esperar una alerta. Se puede probar con todo apagado. */
    private static void how(final Main m, LinearLayout card) {
        m.choice(card, "Cómo suenan los pitidos", "Como la navegación: baja la música o la radio un momento y luego sigue. Si no oyes el pitido o la radio se calla, prueba la otra",
            new String[]{"Como la navegación", "Como notificación (antes)"}, m.prefs.getInt("beep_route", 0), set(m, "beep_route"));
        m.row(card, "Probar el pitido", "Suena una vez al tocar aquí", null, new Runnable() { public void run() { Beep.play(m, Sonidos.TEST, Beep.TWO, 260); } });
        if (android.os.Build.VERSION.SDK_INT >= 21 && m.prefs.getBoolean("welcome_on", false)) {
            // 2.50 (#118): en algunas pantallas la voz no suena como música; como navegación va por otro canal
            m.choice(card, "Sonido del saludo", heard(), new String[]{"Como la música", "Como la navegación"}, m.prefs.getInt("welcome_voice_route", 0) == 1 ? 1 : 0, set(m, "welcome_voice_route"));
        }
        m.row(card, "Probar la voz", "Habla una vez al tocar aquí", null, new Runnable() { public void run() {
            if (!CarAlerts.speak(m, Sonidos.TEST, "Los avisos por voz están listos")) m.toast("Falta un motor de voz en la pantalla");
        } });
    }

    private static String heard() {
        String st = Welcome.Voice.lastState;
        if (st == null) return "Si el saludo no suena, prueba «Como la navegación»";
        long from = Welcome.Voice.lastStartAt, to = Welcome.Voice.lastEndAt;
        return I18n.t("Última vez: {}").replace("{}", I18n.t(st) + (to > from && from > 0 ? " (" + Math.max(1, Math.round((to - from) / 1000f)) + " s)" : ""));
    }

    private static void margin(final Main m, LinearLayout card) {
        final boolean mph = m.useMph();
        String now = String.valueOf(EnSuUnidad.margin(m.prefs, mph));
        final String[] mg = EnSuUnidad.with(new String[]{"3", "5", "10"}, now);
        String[] names = new String[mg.length];
        for (int i = 0; i < mg.length; i++) names[i] = "+" + mg[i] + (mph ? " mph" : " km/h");
        m.choice(card, "Pitido repetido desde", "Cada 5 s mientras vayas así de rápido por encima del límite", names, java.util.Arrays.asList(mg).indexOf(now), new Main.IntCb() { public void on(int i) {
            EnSuUnidad.margin(m.prefs, mph, Integer.parseInt(mg[i]));
            again(m);
        }});
    }

    private static void one(final Main m, LinearLayout card, String title, String sub, final String who) {
        m.toggle(card, title, sub, Sonidos.chosen(m.prefs, who) > 0, new Main.IntCb() { public void on(int i) {
            m.prefs.edit().putBoolean(who, i == 1).apply();
            changed(m, i, who);
        }});
    }

    private static void some(final Main m, LinearLayout card, String title, String sub, final String who, String... opts) {
        m.choice(card, title, sub, opts, Sonidos.chosen(m.prefs, who), new Main.IntCb() { public void on(int i) {
            m.prefs.edit().putInt(who, i).apply();
            changed(m, i, who);
        }});
    }

    private static Main.IntCb set(final Main m, final String key) {
        return new Main.IntCb() { public void on(int i) { m.prefs.edit().putInt(key, i).apply(); again(m); } };
    }

    private static void changed(Main m, int i, String who) {
        if (i == 0) Sonidos.hush(who);
        again(m);
    }

    /** Dibuja otra vez la página sin olvidar de dónde se vino. */
    private static void again(Main m) {
        int cat = from, y = fromY;
        String sub = fromSub;
        m.showSettings(Main.C_VOICES);
        from = cat; fromSub = sub; fromY = y;
    }

    /** Con el general apagado se ve lo escogido, más tenue, y al tocarlo dice qué falta: un interruptor encendido que no suena engaña. */
    private static void pause(final Main m, ViewGroup card, boolean on) {
        for (int i = 0; !on && i < card.getChildCount(); i++) {
            View r = card.getChildAt(i);
            if (!(r instanceof LinearLayout)) continue;
            Main.lockTree(r);
            r.setAlpha(0.7f);
            r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { m.toast(FIRST); } });
        }
    }
}
