package android.tw.john;

import android.app.Application;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SOLO en la versión de prueba (src/debug): una TS10S de mentira para el emulador, con los mensajes grabados en la CX-5 el 27 dic.
 * 2026. En la pantalla de verdad gana la clase del firmware. Desde afuera: am broadcast -a cx5.sim --ei fuente 1 | puertas 128 | luces 1 | reversa 1
 */
public class TWUtil {
    private static final int SOURCE = 0x0301, REQUEST = 0x9E11, RADIO = 0x0401, TUNE = 0x0402, RDS = 0x0404, CAN = 0x0501, REVERSE = 0x020B;
    private static final int[] DIAL = {10040, 10090, 10190, 10290, 10440};
    private static final String[] NAME = {"Los 40", "CARACOL", "Candela", "TROPICAN", "ALERTA"};

    private static final Handler ui = new Handler(Looper.getMainLooper());
    private static final List<TWUtil> all = new ArrayList<>();
    private static int source, station = 1, freq = DIAL[1], doors, flags, seek;
    private static String name = NAME[1];
    private static boolean listening, mute;
    private static int bose = 3;

    private final Map<String, Handler> handlers = new HashMap<>();
    private short[] codes = {};

    /** Con qué número se presentó: como la unidad de verdad, el dial exacto solo se le atiende a la radio (1). */
    private final int id;

    public TWUtil() { this(0); }
    public TWUtil(int id) { this.id = id; }

    public int open(short[] c) {
        codes = c;
        if (!listening) try {
            Context app = (Application) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
            app.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) {
                if (i.hasExtra("fuente")) source(i.getIntExtra("fuente", 0));
                if (i.hasExtra("tecla")) send(0x0201, 1, i.getIntExtra("tecla", 0), null);   // volante: 19 adelantar, 21 atrasar
                if (i.hasExtra("luces")) { flags = i.getIntExtra("luces", 0) != 0 ? 4 : 0; can(0x02); }
                if (i.hasExtra("puertas")) { doors = i.getIntExtra("puertas", 0); can(0x02); }
                if (i.hasExtra("mudo")) mute = i.getIntExtra("mudo", 0) != 0;   // el carro no contesta las órdenes del Bose
                if (i.hasExtra("eqmudo")) eqMute = i.getIntExtra("eqmudo", 0) != 0;   // el ecualizador no hace caso, pero sigue diciendo cómo está
                if (i.hasExtra("eqperfil")) profile(i.getIntExtra("eqperfil", 10));   // como si se cambiara en la app de fábrica
                if (i.hasExtra("dial")) go(i.getIntExtra("dial", 0));
                if (i.hasExtra("marcha")) send(0x9F1C, i.getIntExtra("marcha", 0), 0, null);   // la reversa como la avisa la unidad de verdad
                if (i.hasExtra("reversa")) send(REVERSE, i.getIntExtra("reversa", 0), 0, null);
            } }, new IntentFilter("cx5.sim"));
            listening = true;
            ui.postDelayed(alternate, 3000);
        } catch (Throwable e) { Log.w("TWSIM", "sin control: " + e); }
        return 0;
    }

    public void start() { if (!all.contains(this)) all.add(this); }
    public void stop() { all.remove(this); }
    public void close() { all.remove(this); }
    public void addHandler(String n, Handler h) { handlers.put(n, h); }
    public void removeHandler(String n) { handlers.remove(n); }

    public int write(int what, int a) { return write(what, a, 0, null); }
    public int write(int what, int a, int b) { return write(what, a, b, null); }

    public int write(int what, int a, int b, Object o) {
        if (what != SOURCE && what != CAN) Log.i("TWSIM", "orden 0x" + Integer.toHexString(what) + " " + a + " " + b);
        if (what == CAN) Log.i("TWSIM", "al carro 0x" + Integer.toHexString(a) + (o instanceof byte[] ? " " + java.util.Arrays.toString((byte[]) o) : ""));
        if (what == SOURCE && a == 0xFF) send(SOURCE, source, 0, null);
        else if (what == REQUEST && a == 0xC0) source((b & 0x80) != 0 ? 0 : b);
        else if (what == RADIO && a == 0xFF) dial();
        else if (what == RADIO && a == 1) search(b == 0 ? 1 : -1);
        else if (what == RADIO && a == 5) go(b == 2 ? 810 : DIAL[1]);
        else if (what == TUNE && a == 0xFF) { if (id == 1) go(b); }
        else if (what == RDS && a == 0xFF) send(RDS, 0, 0, name);
        else if (what == CAN && a == 0x83 && o instanceof byte[]) can(((byte[]) o)[0] & 0xFF);
        else if (what == CAN && a == 0x84 && o instanceof byte[] && !mute) {   // Bose, como el carro: solo contesta si algo cambió
            int c = ((byte[]) o)[0], v = ((byte[]) o)[1], bit = c == 0x50 ? 2 : c == 0x51 ? 1 : 0, was = bose;
            bose = v != 0 ? bose | bit : bose & ~bit;
            if (bose != was) can(0x0D);
            if (bit == 0) option(c & 0xFF, v);
        }
        else if (what == 0x010A && a == 0xFF) send(0x010A, 0, 0, "Ts10.1.1-100-558-A7C69D-260130");
        else if (what == 0x0101 && a == 0xFF) send(0x0101, 0, 0, eq.clone());
        else if (what == 0x0101 && !eqMute) {
            if (a == 0) profile(b);
            else if (a == 42 || a == 43) eq[a] = (byte) b;
            else Log.e("TWSIM", "ORDEN PELIGROSA al ecualizador: " + a + " " + b);
        }
        else if (what == 0x0203 && a == 0xFF) send(0x0203, 12, 0x8000001E, null);
        return 1;
    }

    /** Los 52 bytes de 0x0101 que contestó la unidad de verdad el 29 dic. 2026: Rock y un paso adelante. */
    private static final byte[] eq = {10, 20, 18, 18, 20, 16, 10, 12, 14, 15, 16, 14, 16, 16, 18, 22, 13, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22, 22,
        1, 7, 0x1B, 0, 5, 0, 5, 0, 0, 8, 9, 0, 0, 0, 0, 0, 0, 0, 7};
    private static final byte[] ROCK = eq.clone();
    private static boolean eqMute;

    /** Solo la curva de Rock es la medida; Plano se supone en cero y las demás son inventadas. */
    private static void profile(int id) {
        eq[0] = (byte) id;
        for (int i = 1; i <= 16; i++) eq[i] = id == 10 ? ROCK[i] : (byte) (id == 6 ? 14 : 14 + (i * id) % 7 - 3);
    }

    private static void source(int s) {
        if (s != source) Log.i("TWSIM", "fuente " + source + " -> " + s);
        source = s;
        send(SOURCE, s, 0, null);
    }

    /** 13 bytes, como en el carro: banderas, frecuencia, 0 y el nombre rellenado a 8. */
    private static void dial() {
        byte[] d = new byte[13];
        d[0] = 0x10; d[1] = (byte) 0xF8; d[2] = (byte) (freq >> 8); d[3] = (byte) freq;
        for (int i = 0; i < 8; i++) d[5 + i] = (byte) (i < name.length() ? name.charAt(i) : ' ');
        send(RADIO, 0, 0, d);
    }

    /** Pasa por todos los diales, unos 10 por segundo, y el nombre llega un segundo después de quedarse. */
    private static void search(final int dir) {
        final int mine = ++seek, to = (station + dir + DIAL.length) % DIAL.length;
        ui.post(new Runnable() { public void run() {
            if (mine != seek) return;
            name = "";
            if (freq == DIAL[to]) {
                station = to;
                send(RDS, 0, 0, null);
                ui.postDelayed(new Runnable() { public void run() { if (mine == seek) rds(NAME[station]); } }, 1000);
                return;
            }
            freq += freq < DIAL[to] ? 10 : -10;
            dial();
            ui.postDelayed(this, 100);
        } });
    }

    /** Directo a un dial, sin pasar por los demás. */
    private static void go(int f) {
        final int mine = ++seek;
        freq = f;
        name = "";
        for (int i = 0; i < DIAL.length; i++) if (DIAL[i] == f) station = i;
        dial();
        ui.postDelayed(new Runnable() { public void run() { if (mine == seek && DIAL[station] == freq) rds(NAME[station]); } }, 1000);
    }

    private static void rds(String n) { name = n; send(RDS, 0, 0, n); }

    /** Alerta 104.4 alterna su nombre con el dial cada 3 segundos; Tropicana, de 9 letras, lo manda en dos pedazos. */
    private static final Runnable alternate = new Runnable() { public void run() {
        if (freq == 10440 && name.length() > 0) rds("ALERTA".equals(name) ? "104.4" : "ALERTA");
        if (freq == 10290 && name.length() > 0) rds("TROPICAN".equals(name) ? "A" : "TROPICAN");
        ui.postDelayed(this, 3000);
    } };

    /** Lo que informa el carro de sus opciones, como el 22 dic. 2026; el tercer byte de 0x0D es el Bose. */
    private static final byte[] set9 = {(byte) 0xB4, 0x65, 0x34, (byte) 0x92, 13, 20, 2, 0}, setD = {(byte) 0x8C, 8, 0};

    /** Cambia los bits de esa opción según la tabla de la app y contesta, como el carro. */
    private static void option(int code, int v) {
        try {
            java.lang.reflect.Field f = Class.forName("com.stradaos.launcher.MazdaOptions").getDeclaredField("T");
            f.setAccessible(true);
            for (String[] g : (String[][]) f.get(null)) for (String l : g) {
                String[] p = l.split("\\|");
                if (p.length < 7 || Integer.parseInt(p[6], 16) != code) continue;
                byte[] d = "09".equals(p[1]) ? set9 : setD;
                int n = Integer.parseInt(p[2]), lo = Integer.parseInt(p[3]), hi = Integer.parseInt(p[4]), m = (1 << hi - lo + 1) - 1 << lo;
                d[n] = (byte) (d[n] & ~m | v << lo & m);
                can(Integer.parseInt(p[1], 16));
            }
        } catch (Exception e) { Log.w("TWSIM", "opción: " + e); }
    }

    private static void can(int code) {
        byte[] d = code == 0x02 ? new byte[]{(byte) doors, (byte) flags} : code == 0x0B ? new byte[]{0, 95} : code == 0x11 ? new byte[]{(byte) 128}
            : code == 0x10 ? new byte[]{1, 0, 0x0A, 0x2A} : code == 0x0D ? new byte[]{setD[0], setD[1], (byte) bose} : code == 0x09 ? set9.clone() : null;
        if (d != null) send(CAN, code, d.length, d);
    }

    private static void send(int what, int a, int b, Object o) {
        for (TWUtil t : new ArrayList<>(all)) for (short c : t.codes) if ((c & 0xFFFF) == what)
            for (Handler h : new ArrayList<>(t.handlers.values())) Message.obtain(h, what, a, b, o).sendToTarget();
    }
}
