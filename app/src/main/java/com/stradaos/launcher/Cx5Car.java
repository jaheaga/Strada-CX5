package com.stradaos.launcher;

import android.content.Context;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.Locale;

/**
 * Fork Strada CX-5: datos del carro en pantallas Topway (TS10S) con el perfil CAN 558 (Mazda CX-5).
 *
 * La caja CAN le cuenta al sistema de la pantalla lo que pasa en el carro y {@code android.tw.john.TWUtil} (parte del
 * Android de Topway) lo reparte a quien se suscriba: mensaje 0x501, arg1 = código, obj = byte[]. El significado sale de
 * los archivos CarServiceConfig.xml y CarSettingConfig.xml del perfil. Aparte de
 * preguntar el estado (ver {@link #ask}), solo se envían las órdenes de Bose y las de comodidad de {@link Cx5Options#allowed}, y solo
 * cuando el usuario las toca. Nada de frenado, carril, punto ciego ni límite de velocidad. En cualquier otra pantalla no hace nada.
 */
final class Cx5Car {
    private static final String TAG = "Cx5Car", NAME = "stradacx5";
    private static final int MSG = 0x501;

    /** Estado de la conexión, para mostrarlo tal cual. */
    static volatile String state = "sin iniciar";
    static volatile int count;
    private static volatile long lastAt;

    /** NaN o -1 = el carro todavía no lo ha informado. */
    static volatile float avgFuel = Float.NaN, coolant = Float.NaN;
    static volatile int distanceKm = -1;
    /** Byte 2 del mensaje 0x0D (ajustes): -1 = sin confirmar. */
    private static volatile int bose = -1;

    private static Object tw;
    private static final Handler handler = new Handler(Looper.getMainLooper()) {
        @Override public void handleMessage(Message m) {
            if (m.what != MSG || !(m.obj instanceof byte[])) return;
            try { read(m.arg1 & 0xFF, (byte[]) m.obj); } catch (Throwable e) { Log.w(TAG, "mensaje: " + e); }
        }
    };

    private Cx5Car() { }

    private static boolean told;

    /** Solo en Topway y con el perfil CAN 558: en otro carro los mismos códigos pueden significar otra cosa. */
    static boolean present(Context c) {
        if (Build.VERSION.SDK_INT < 21) return false;
        try {
            c.getPackageManager().getPackageInfo("com.tw.service", 0);
            String id = android.provider.Settings.System.getString(c.getContentResolver(), "MCUID");
            boolean ok = "558".equals(id);
            if (!ok && !told) { told = true; state = "perfil CAN no reconocido: " + id; Log.w(TAG, state); }
            return ok;
        } catch (Throwable e) {
            if (!told) { told = true; Log.w(TAG, "sin Topway o sin perfil CAN: " + e); }
            return false;
        }
    }

    /** Se suscribe a los mensajes del carro. Si Android no lo permite, queda anotado en {@link #state}. */
    static synchronized void start(Context c) {
        if (tw != null || !present(c)) return;
        try {
            Class<?> k = Class.forName("android.tw.john.TWUtil");
            Object t = k.getConstructor().newInstance();
            Object r = k.getMethod("open", short[].class).invoke(t, new Object[]{new short[]{(short) MSG}});
            int code = r instanceof Integer ? (Integer) r : -1;
            if (code != 0) { state = "no se pudo abrir (" + code + ")"; Log.w(TAG, state); return; }
            Method add = k.getMethod("addHandler", String.class, Handler.class);
            add.invoke(t, NAME, handler);
            k.getMethod("start").invoke(t);
            tw = t;
            state = "escuchando";
            handler.postDelayed(new Runnable() { public void run() { ask(); } }, 2000);   // estado de los ajustes al arrancar
        } catch (Throwable e) {
            Throwable z = e.getCause() != null ? e.getCause() : e;
            state = "no disponible: " + z.getClass().getSimpleName();
            Log.w(TAG, state + " " + z.getMessage());
            return;
        }
        Log.i(TAG, state);
    }

    static synchronized void stop() {
        if (tw == null) return;
        try {
            Class<?> k = tw.getClass();
            k.getMethod("removeHandler", String.class).invoke(tw, NAME);
            k.getMethod("stop").invoke(tw);
            k.getMethod("close").invoke(tw);
        } catch (Throwable e) { Log.w(TAG, "cerrar: " + e); }
        tw = null;
        state = "detenido";
    }

    private static int u(byte b) { return b & 0xFF; }

    private static void read(int code, byte[] d) {
        count++;
        lastAt = SystemClock.elapsedRealtime();
        seen.put(code, lastAt);
        switch (code) {
            case 0x02: if (d.length >= 2 && (doors != u(d[0]) || flags != u(d[1]))) {
                doors = u(d[0]); flags = u(d[1]);
                Log.i(TAG, "puertas=" + doors + " avisos=" + flags);
                if (onDoors != null) onDoors.run();
            } return;
            case 0x0B: if (d.length >= 2) { int v = u(d[0]) << 8 | u(d[1]); avgFuel = v == 0 || v >= 999 ? Float.NaN : v / 10f; } break;
            case 0x11: if (d.length >= 1) coolant = u(d[0]) - 40; break;
            case 0x10: if (d.length >= 4) distanceKm = (u(d[0]) & 1) == 1 ? u(d[1]) << 16 | u(d[2]) << 8 | u(d[3]) : -1; break;
            case 0x0D: if (d.length >= 3) {
                bose = u(d[2]); boseAt = lastAt; sets.put(code, d.clone());
                Runnable r = onBose; onBose = null;
                if (r != null) handler.post(r);
            } break;
            case 0x09: {
                sets.put(code, d.clone());
                Runnable r = onSettings; onSettings = null;
                if (r != null) handler.post(r);
            } break;
            default: return;
        }
        Log.i(TAG, String.format(Locale.US, "0x%02X consumo=%.1f temp=%.0f km=%d bose=%d", code, avgFuel, coolant, distanceKm, bose));
    }

    /** Unidades del consumo (preferencia «cx5_fuel»). El galón es el de Estados Unidos, que es el que se usa en Colombia. */
    static final String[] FUEL_UNITS = {"km/L", "km/gal", "L/100 km"};
    private static final float GALLON = 3.785412f;

    static String fuelText(int unit) {
        return fuelText(avgFuel, unit);
    }

    /** l100: litros cada 100 km. */
    static String fuelText(float l100, int unit) {
        if (Float.isNaN(l100) || l100 <= 0) return "Sin dato";
        float kml = 100 / l100, v = unit == 1 ? kml * GALLON : unit == 2 ? l100 : kml;
        return String.format(I18n.loc, "%.1f %s", v, FUEL_UNITS[unit < 0 || unit > 2 ? 0 : unit]);
    }
    /** De la unidad elegida a litros cada 100 km. */
    static float toL100(float v, int unit) { return v <= 0 ? Float.NaN : unit == 2 ? v : 100 / (unit == 1 ? v / GALLON : v); }

    static String coolantText() { return Float.isNaN(coolant) ? "Sin dato" : Math.round(coolant) + " °C"; }

    /** Medido en el carro: CenterPoint cambia el bit 1 (la app de fábrica lo muestra, por error, como AudioPilot). */
    /** Últimos mensajes de ajustes (0x09, 0x0D); null = el carro no lo ha informado. */
    private static final java.util.Map<Integer, byte[]> sets = new java.util.concurrent.ConcurrentHashMap<Integer, byte[]>();
    static byte[] settings(int code) { return sets.get(code); }

    private static volatile long boseAt, askAt;
    /** Se llama una vez, en el hilo principal, cuando llega el próximo 0x0D. */
    static Runnable onBose;
    /** Lo mismo con el próximo 0x09 (comodidad). */
    static Runnable onSettings;

    private static final int[] QUERY = {0x09, 0x0D, 0x02, 0x0B, 0x11};
    private static final java.util.Map<Integer, Long> seen = new java.util.concurrent.ConcurrentHashMap<Integer, Long>();
    private static final Runnable retry = new Runnable() { public void run() {
        for (int k = 0; k < QUERY.length; k++) { Long t = seen.get(QUERY[k]); if (t == null || t < askAt) query(QUERY[k], k * 150); }
    }};

    /**
     * Pide que se repita el estado (0x83): los ajustes que consulta la app de fábrica más 0x0D, que en este carro
     * responde, y los datos que pide su servicio (puertas, consumo y temperatura). Son preguntas: no cambian nada. Van
     * separadas porque seguidas se pierde alguna, y al segundo se repite lo que no contestó.
     */
    static synchronized void ask() {
        if (tw == null) return;
        askAt = SystemClock.elapsedRealtime();
        for (int k = 0; k < QUERY.length; k++) query(QUERY[k], k * 150);
        handler.removeCallbacks(retry);
        handler.postDelayed(retry, 1100);
    }

    /** Ese mensaje llegó hace menos de «ms». */
    static boolean recent(int code, long ms) {
        Long t = seen.get(code);
        return t != null && SystemClock.elapsedRealtime() - t < ms;
    }

    /** Cuándo llegó ese mensaje por última vez (elapsedRealtime); 0 = nunca. */
    static long heardAt(int code) { Long t = seen.get(code); return t == null ? 0 : t; }

    /** Se preguntó por ese mensaje y no llegó ninguna respuesta. */
    static boolean old(int code) {
        Long t = seen.get(code);
        return t == null || askAt - t > 1000 && SystemClock.elapsedRealtime() - askAt > 2500;
    }

    private static void query(final int code, long delay) {
        handler.postDelayed(new Runnable() { public void run() { send(0x83, code, 0); } }, delay);
    }

    /** Escribe {código, valor}. Privado: solo lo usan la consulta y las órdenes permitidas. */
    private static synchronized boolean send(int to, int code, int value) {
        if (tw == null) return false;
        try {
            Object r = tw.getClass().getMethod("write", int.class, int.class, int.class, Object.class).invoke(tw, MSG, to, 2, new byte[]{(byte) code, (byte) value});
            return !(r instanceof Integer) || (Integer) r > 0;
        } catch (Throwable e) { Log.w(TAG, "enviar: " + e); return false; }
    }

    /** Pregunta un momento después de una orden, para no leer el estado de antes. */
    static void askLater() { handler.postDelayed(new Runnable() { public void run() { ask(); } }, 400); }

    /** Se preguntó y el carro no contestó: lo que se sabía ya no vale. */
    private static boolean stale() { return askAt - boseAt > 1000 && SystemClock.elapsedRealtime() - askAt > 2500; }

    static final int CENTERPOINT = 0x50, AUDIOPILOT = 0x51;

    /** Medido en el carro (22-dic-2026): 0x50 cambia el bit 1 y 0x51 el bit 0. El archivo de la app de fábrica dice 2 y 1. */
    static String boseText(int item) {
        int v = boseState(item);
        return v < 0 ? "Sin confirmar" : v == 1 ? "Encendido" : "Apagado";
    }

    /** 1 encendido, 0 apagado, -1 el carro no lo ha dicho. */
    static int boseState(int item) { return bose < 0 || stale() ? -1 : (bose & (item == CENTERPOINT ? 2 : 1)) != 0 ? 1 : 0; }

    /** Cuándo lo informó el carro por última vez (elapsedRealtime). */
    static long boseAt() { return boseAt; }

    /** La misma orden que manda la app de fábrica: destino 0x84, {opción, 0 o 1}. */
    static boolean bose(int item, boolean on) {
        if (item != CENTERPOINT && item != AUDIOPILOT) return false;
        boolean ok = send(0x84, item, on ? 1 : 0);
        Log.i(TAG, String.format(Locale.US, "bose 0x%02X %b -> %b", item, on, ok));
        return ok;
    }

    /** Cambia una opción de comodidad. Lo que no esté en la lista se rechaza. Quien llama comprueba que el carro esté detenido. */
    static boolean set(int code, int value) {
        if (!Cx5Options.allowed(code, value)) { Log.w(TAG, "opción no permitida: " + code); return false; }
        boolean ok = send(0x84, code, value);
        Log.i(TAG, String.format(Locale.US, "opción 0x%02X = %d -> %b", code, value, ok));
        return ok;
    }

    /** Puertas y luces (0x02), medido en el carro el 22-dic-2026. -1 = el carro no lo ha informado. */
    static volatile int doors = -1, flags = -1;
    static final int DRIVER = 0x80, PASSENGER = 0x40, REAR = 0x30, TRUNK = 0x08, ANY = 0xF8;
    static final int BELTS = 0x30, BRAKE = 0x08, LIGHTS = 0x04;
    /** Se llama en el hilo principal cuando cambian las puertas o las luces. */
    static Runnable onDoors;

    /** Vuelve a preguntar por las puertas: si se perdió el mensaje de una que se cerró, se corrige. */
    static void askDoors() { query(0x02, 0); }

    static String doorsText() {
        if (doors < 0) return "Sin confirmar";
        StringBuilder b = new StringBuilder();
        if ((doors & DRIVER) != 0) b.append(", conductor");
        if ((doors & PASSENGER) != 0) b.append(", pasajero");
        if ((doors & REAR) != 0) b.append(", atrás");
        if ((doors & TRUNK) != 0) b.append(", baúl");
        return b.length() == 0 ? (doors & ANY) != 0 ? "Alguna abierta" : "Cerradas" : "Abiertas: " + b.substring(2);
    }

    static String report() {
        return state + (count > 0 ? " · " + count + " mensajes, el último hace " + (SystemClock.elapsedRealtime() - lastAt) / 1000 + " s" : "");
    }
}
