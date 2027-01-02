package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.ToneGenerator;
import android.speech.tts.TextToSpeech;

import java.util.HashMap;

/**
 * Fork: lo único que puede hacer hablar o pitar a StradaAuto (pedido del dueño, 31 dic. 2026). Todo lo que suena dice quién es y pasa por aquí;
 * voces-jvm.sh falla si aparece una voz o un tono por fuera. No tiene que ver con la música, los videos, las llamadas ni los sensores de reversa.
 *
 * El interruptor general es de las alertas y viene apagado para todos, también al actualizar. Lo que cada uno había escogido queda guardado debajo. Solo lo enciende
 * la persona en «Alertas con sonido» (VocesPage): no va en ninguna copia, así que restaurar una no lo cambia (Backup.SKIP, copia-fuera.txt).
 */
final class Sonidos {
    private Sonidos() { }

    /** Las indicaciones de la ruta (giros, ruta recalculada) no son una alerta: solo obedecen a la «Voz de navegación» de Mapa y clima, encendida de fábrica. */
    static final String ROUTE = "nav_voice";
    /** Cada alerta: es también la clave de su ajuste. Los dos con número traen 0 = sin sonido. */
    static final String SCANNER = "obd_voice", SPEED = "speed_warn_sound", LIMIT = "road_limit_sound", ROAD = "ra_how", WELCOME = "welcome_voice";
    /** «Probar la voz» y «Probar el pitido»: suenan porque alguien los tocó, aunque lo demás esté apagado. */
    static final String TEST = "probar";

    static boolean on(SharedPreferences p) { return p.getBoolean("voces_on", false); }

    /** Lo escogido para esa alerta, sin contar el general. De fábrica, nada. */
    static int chosen(SharedPreferences p, String who) {
        return LIMIT.equals(who) || ROAD.equals(who) ? p.getInt(who, 0) : p.getBoolean(who, false) ? 1 : 0;
    }

    static boolean can(SharedPreferences p, String who) {
        if (ROUTE.equals(who)) return p.getBoolean("nav_voice", true);
        return TEST.equals(who) || on(p) && chosen(p, who) > 0;
    }

    static boolean can(Context c, String who) { return c != null && can(c.getSharedPreferences("launcher", 0), who); }

    /** Habla si se puede. Quien llama pregunta antes con {@link #can}, para no bajar la música por nada; aquí se confirma. */
    @SuppressWarnings("deprecation")
    static void speak(Context c, String who, TextToSpeech tts, String text, int queue, HashMap<String, String> params) {
        if (can(c, who)) tts.speak(text, queue, params);
    }

    static void tone(Context c, String who, ToneGenerator t, int type, int ms) {
        if (can(c, who)) t.startTone(type, ms);
    }

    /** Se apagó esa alerta, o todas con null: si está sonando se calla ya. Una indicación de la ruta sigue. */
    static void hush(String who) {
        boolean all = who == null;
        if (all || SPEED.equals(who) || LIMIT.equals(who) || ROAD.equals(who)) Beep.stop();
        if (all || ROAD.equals(who)) Nav.hushAlert();
        if (all || SCANNER.equals(who)) Obd.hush();
        if (all || WELCOME.equals(who)) Welcome.Voice.hush();
        if (all || who.startsWith("cx5_al_")) CarAlerts.stop();
    }
}
