package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.util.Log;

import java.util.HashMap;

/**
 * Fork Strada CX-5: avisos por voz con lo que informa el carro (puertas, luces, freno de mano). Son una ayuda extra: no
 * reemplazan los del tablero y solo funcionan mientras Strada CX-5 está leyendo el GPS (en pantalla).
 */
final class Cx5Alerts {
    static final String DOOR = "cx5_al_door", BRAKE = "cx5_al_brake", BELT = "cx5_al_belt", LIGHTS = "cx5_al_lights";
    /** Desde esta velocidad se considera que el carro va andando (el GPS detenido puede marcar 2 o 3 km/h). */
    private static final float MOVING = 10;
    private static final long AGAIN_MS = 30000;

    private static TextToSpeech tts;
    private static boolean ready;
    private static String waiting;
    private static int lastDoors = -1;
    private static final HashMap<String, Long> said = new HashMap<String, Long>();

    private Cx5Alerts() { }

    static boolean on(SharedPreferences p, String key) { return p.getBoolean(key, DOOR.equals(key) || BRAKE.equals(key)); }

    /** Con cada velocidad del GPS y con cada cambio de puertas. kmh = NaN si no se sabe. Siempre en el hilo principal. */
    static void check(Context c, SharedPreferences p, float kmh) {
        int d = Cx5Car.doors, f = Cx5Car.flags;
        if (d < 0) return;
        boolean opened = lastDoors >= 0 && (d & Cx5Car.DRIVER) != 0 && (lastDoors & Cx5Car.DRIVER) == 0;
        lastDoors = d;
        if (kmh >= MOVING) {
            if (d != 0 && on(p, DOOR)) say(c, DOOR, doorText(d));
            else if ((f & Cx5Car.BRAKE) != 0 && on(p, BRAKE)) say(c, BRAKE, "Revisa el freno de mano");
            else if ((f & Cx5Car.BELTS) != 0 && on(p, BELT)) say(c, BELT, "Revisa los cinturones");
        } else if (opened && (f & Cx5Car.LIGHTS) != 0 && on(p, LIGHTS)) say(c, LIGHTS, "Las luces están encendidas");
    }

    private static String doorText(int d) {
        if (d == Cx5Car.TRUNK) return "El baúl está abierto";
        if (d == Cx5Car.DRIVER) return "La puerta del conductor está abierta";
        if (d == Cx5Car.PASSENGER) return "La puerta del pasajero está abierta";
        if ((d & ~Cx5Car.REAR) == 0) return "Hay una puerta de atrás abierta";
        return "Hay puertas abiertas";
    }

    private static void say(Context c, String key, String text) {
        long now = SystemClock.elapsedRealtime();
        Long t = said.get(key);
        if (t != null && now - t < AGAIN_MS) return;
        said.put(key, now);
        speak(c, text);
    }

    /** También lo usa «Probar la voz». */
    static void speak(Context c, String text) {
        Log.i("Cx5Car", "aviso: " + text);
        if (tts == null) {
            waiting = text;
            tts = new TextToSpeech(c.getApplicationContext(), new TextToSpeech.OnInitListener() { public void onInit(int st) {
                ready = st == TextToSpeech.SUCCESS && tts != null;
                if (!ready) { Log.w("Cx5Car", "sin motor de voz"); stop(); return; }
                try { tts.setLanguage(I18n.loc); } catch (Throwable ignored) { }
                String w = waiting; waiting = null;
                if (w != null) out(w);
            }});
        } else if (ready) out(text);
        else waiting = text;
    }

    @SuppressWarnings("deprecation")
    private static void out(String text) {
        HashMap<String, String> p = new HashMap<String, String>();
        p.put(TextToSpeech.Engine.KEY_PARAM_STREAM, String.valueOf(AudioManager.STREAM_MUSIC));
        try { tts.speak(text, TextToSpeech.QUEUE_FLUSH, p); } catch (Throwable e) { Log.w("Cx5Car", "voz: " + e); }
    }

    static void stop() {
        TextToSpeech t = tts;
        tts = null; ready = false; waiting = null;
        if (t != null) try { t.shutdown(); } catch (Throwable ignored) { }
    }
}
