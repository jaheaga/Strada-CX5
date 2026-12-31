package com.stradaos.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.os.SystemClock;
import android.speech.tts.TextToSpeech;
import android.util.Log;

import java.util.HashMap;

/**
 * Fork StradaAuto: avisos por voz con lo que informa el carro (puertas, luces, freno de mano). Son una ayuda extra: no
 * reemplazan los del tablero y solo funcionan mientras StradaAuto está leyendo el GPS (en pantalla).
 */
final class CarAlerts {
    static final String DOOR = "cx5_al_door", BRAKE = "cx5_al_brake", BELT = "cx5_al_belt", LIGHTS = "cx5_al_lights";
    /** Desde esta velocidad se considera que el carro va andando (el GPS detenido puede marcar 2 o 3 km/h). */
    private static final float MOVING = 10;
    private static final long AGAIN_MS = 30000;
    /** Veces que se repite cada aviso mientras no cambie nada: insistir más distrae. */
    private static final int TIMES = 3;
    private static final long GAP_MS = 8000;
    private static long lastSay, lastQuery;

    private static TextToSpeech tts;
    private static boolean ready;
    private static Context app;
    private static String waiting, waitingWho;
    private static int lastDoors = -1;
    private static int lastFlags = -1;
    private static final HashMap<String, Long> said = new HashMap<String, Long>();
    private static final HashMap<String, Integer> times = new HashMap<String, Integer>();

    private CarAlerts() { }

    private static boolean on(SharedPreferences p, String key) { return Sonidos.can(p, key); }

    /** Con cada velocidad del GPS y con cada cambio de puertas. kmh = NaN si no se sabe. Siempre en el hilo principal. */
    static void check(Context c, SharedPreferences p, float kmh) {
        if (MazdaCar.doors < 0) return;
        if (!MazdaCar.live(0x02)) {
            // cada 3 s hasta que conteste: si se pierde una respuesta, el aviso de puerta abierta no puede tardar medio minuto
            if (kmh >= MOVING && SystemClock.elapsedRealtime() - lastQuery >= 3000) {
                lastQuery = SystemClock.elapsedRealtime();
                MazdaCar.askDoors();
            }
            return;
        }
        int d = MazdaCar.doors & MazdaCar.ANY, f = MazdaCar.flags;
        if (d != lastDoors) times.remove(DOOR);
        if (((f ^ lastFlags) & MazdaCar.BRAKE) != 0) times.remove(BRAKE);
        if (((f ^ lastFlags) & MazdaCar.BELTS) != 0) times.remove(BELT);
        lastFlags = f;
        boolean opened = lastDoors >= 0 && (d & MazdaCar.DRIVER) != 0 && (lastDoors & MazdaCar.DRIVER) == 0;
        if (opened) times.remove(LIGHTS);
        lastDoors = d;
        if (kmh >= MOVING) {
            // uno por vez: si el primero ya sonó hace poco o se agotó, sigue el siguiente
            if (d != 0 && on(p, DOOR) && say(c, DOOR, doorText(d))) return;
            if ((f & MazdaCar.BRAKE) != 0 && on(p, BRAKE) && say(c, BRAKE, "Revisa el freno de mano")) return;
            if ((f & MazdaCar.BELTS) != 0 && on(p, BELT)) say(c, BELT, "Revisa los cinturones");
        } else if (opened && (f & MazdaCar.LIGHTS) != 0 && on(p, LIGHTS)) say(c, LIGHTS, "Las luces están encendidas");
    }

    private static String doorText(int d) {
        if (d == MazdaCar.TRUNK) return "El baúl está abierto";
        if (d == MazdaCar.DRIVER) return "La puerta del conductor está abierta";
        if (d == MazdaCar.PASSENGER) return "La puerta del pasajero está abierta";
        if ((d & ~MazdaCar.REAR) == 0) return "Hay una puerta de atrás abierta";
        return "Hay puertas abiertas";
    }

    /** true si habló. Entre un aviso y otro, sea cual sea, pasan al menos {@link #GAP_MS}. */
    private static boolean say(Context c, String key, String text) {
        if (Prestado.on(c)) return false;   // nada suena: quien lo lleva ya tiene los avisos del tablero
        long now = SystemClock.elapsedRealtime();
        Long t = said.get(key);
        if (t != null && now - t < AGAIN_MS || !LIGHTS.equals(key) && lastSay > 0 && now - lastSay < GAP_MS) return false;   // el de luces tiene una sola oportunidad
        Integer n = times.get(key);
        if (n != null && n >= TIMES) return false;
        lastSay = now;
        said.put(key, now);
        times.put(key, n == null ? 1 : n + 1);
        MazdaCar.askDoors();   // para la próxima vez, el estado fresco
        speak(c, key, text);
        return true;
    }

    /** También lo usa «Probar la voz». false = la pantalla no tiene motor de voz. */
    static boolean speak(Context c, String who, String text) {
        Log.i("Cx5Car", "aviso: " + text);
        am = (AudioManager) c.getApplicationContext().getSystemService(Context.AUDIO_SERVICE);
        app = c.getApplicationContext();
        waiting = text;
        waitingWho = who;
        if (tts != null) { if (ready) begin(); return true; }
        failed = false;
        final int id = ++opened;
        TextToSpeech t = new TextToSpeech(c.getApplicationContext(), new TextToSpeech.OnInitListener() { public void onInit(int st) {
            if (id != opened) return;     // contestó uno que ya se había cerrado
            if (st != TextToSpeech.SUCCESS) { failed = true; Log.w("Cx5Car", "sin motor de voz"); stop(); return; }
            ready = true;
            if (tts == null) return;      // contestó antes de terminar el constructor: sigue abajo
            begin();
        }});
        if (failed) { try { t.shutdown(); } catch (Throwable ignored) { } return false; }   // sin motor, Android contesta dentro del constructor
        tts = t;
        if (ready) begin();
        return true;
    }

    private static int opened;
    private static boolean failed;
    private static AudioManager am;
    private static final android.os.Handler ui = new android.os.Handler(android.os.Looper.getMainLooper());
    private static final AudioManager.OnAudioFocusChangeListener focus = new AudioManager.OnAudioFocusChangeListener() { public void onAudioFocusChange(int x) { } };
    @SuppressWarnings("deprecation")
    private static final Runnable release = new Runnable() { public void run() { try { if (am != null) am.abandonAudioFocus(focus); } catch (Throwable ignored) { } } };

    private static void begin() {
        String w = waiting; waiting = null;
        if (w != null && Sonidos.can(app, waitingWho)) out(waitingWho, w);
    }

    @SuppressWarnings("deprecation")
    private static void out(String who, String text) {
        HashMap<String, String> p = new HashMap<String, String>();
        p.put(TextToSpeech.Engine.KEY_PARAM_STREAM, String.valueOf(AudioManager.STREAM_MUSIC));
        try {
            tts.setLanguage(I18n.loc);
            am.requestAudioFocus(focus, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK);   // baja la música un momento
            ui.removeCallbacks(release);
            ui.postDelayed(release, 4000);
            Sonidos.speak(app, who, tts, I18n.t(text), TextToSpeech.QUEUE_FLUSH, p);
        } catch (Throwable e) { Log.w("Cx5Car", "voz: " + e); }
    }

    static void stop() {
        TextToSpeech t = tts;
        opened++;
        tts = null; ready = false; waiting = null;
        ui.removeCallbacks(release);
        release.run();
        if (t != null) try { t.shutdown(); } catch (Throwable ignored) { }
    }
}
