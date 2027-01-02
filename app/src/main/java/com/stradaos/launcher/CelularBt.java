package com.stradaos.launcher;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.SystemClock;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Properties;

/**
 * Fork: qué celular está conectado por Bluetooth en las unidades Topway. Ahí Android no lo ve: lo sabe la app de fábrica, com.tw.bt, que
 * contesta GET_PAIR_INFO con el nombre y la dirección del conectado, vacíos si no hay (protocolo leído para StradaCaller, com.tw.bt
 * V1.0.0.20211202). Con dos celulares a la vez se usa el que ella informe: sin probar.
 *
 * El nombre y la dirección no se guardan ni van al registro. De lo que la persona corrige en Ajustes queda un código de 16 bits con
 * sal, en un archivo aparte que no entra en la copia de StradaAuto ni en la de Android.
 */
final class CelularBt {
    private static final String ASK = "com.unisound.intent.action.GET_PAIR_INFO", TELL = "com.unisound.intent.action.SEND_PAIR_INFO",
        ON = "com.android.bt.connected", OFF = "com.android.bt.disconnected";
    private static final int KEEP = 16;              // celulares que se recuerdan
    private static final long EVERY = 60000;

    private final Main m;
    private CelularTipo types;
    private String name = "", address = "", code = "";
    private int kind;
    private boolean chosen, listening;
    private long waiting;                            // desde cuándo no contesta; 0: contestó la última
    private int step;                                // por cuál pregunta va la ronda; 0: no hay
    private boolean more;

    CelularBt(Main m) { this.m = m; }

    static boolean possible(Main m) { return m.has(Tw.PKG); }

    /** Hay un celular conectado y se sabe cuál. */
    boolean here() { return code.length() > 0; }
    /** CelularTipo.ANDROID, IPHONE o UNKNOWN. */
    int kind() { return kind; }
    /** Lo dijo la persona; si no, se reconoció solo. */
    boolean chosen() { return chosen; }
    /** Para distinguir uno de otro sin usar su dirección. */
    String code() { return code; }

    private final BroadcastReceiver heard = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            if (OFF.equals(i.getAction())) { BordeVivo.call(0); TwSuena.call(0); }   // se fue el celular: una llamada a medias ya no avisa que terminó
            if (TELL.equals(i.getAction())) {
                waiting = 0;
                is(i.getStringExtra("pairName"), i.getStringExtra("pairMac"));
                if (here()) m.botonCelular.takePlace();
            } else if (!m.resumed || !m.botonCelular.wanted()) return;   // al volver se pregunta
            else askAll();
        }
    };

    /** Al conectarse puede contestar antes de saber cuál es, y al irse, antes de olvidarlo: se pregunta ya, a los 1,5 y a los 3 s. */
    private final Runnable round = new Runnable() { public void run() {
        if (step <= 3) { ask(); step++; m.h.postDelayed(this, 1500); return; }
        if (waiting > 0 && SystemClock.elapsedRealtime() - waiting > 2500) is("", "");   // calló en las dos últimas, no solo en la tercera: no se sabe quién está
        step = more ? 1 : 0;
        more = false;
        if (step > 0) m.h.post(this);
    } };

    /** A veces se va sin avisar. Solo mientras StradaAuto está a la vista y el botón está, o va a estar, en la barra. */
    private final Runnable watch = new Runnable() { public void run() {
        if (!listening || !m.resumed || !m.botonCelular.wanted()) return;
        if (waiting > 0 && SystemClock.elapsedRealtime() - waiting > EVERY * 5 / 2) is("", "");
        ask();
        m.h.postDelayed(this, EVERY);
    } };

    void start() {
        if (listening || !possible(m)) return;
        IntentFilter f = new IntentFilter(TELL);
        f.addAction(ON);
        f.addAction(OFF);
        try { m.registerReceiver(heard, f); listening = true; } catch (Throwable ignored) { }
    }

    void stop() {
        if (listening) try { m.unregisterReceiver(heard); } catch (Throwable ignored) { }
        listening = false;
        m.h.removeCallbacks(watch);
        m.h.removeCallbacks(round);
        step = 0;
        more = false;
    }

    private void askAll() {
        if (step > 0) more = true;                   // llegan repetidos: se termina esta ronda y se hace otra
        else { step = 1; m.h.post(round); }
    }

    /** StradaAuto vuelve a estar a la vista: pudo cambiar mientras tanto. */
    void back() {
        if (!listening) return;
        askAll();
        m.h.removeCallbacks(watch);
        m.h.postDelayed(watch, EVERY);
    }

    /** Se armó la barra. */
    void look() {
        m.h.removeCallbacks(watch);
        m.h.post(watch);
    }

    private void ask() {
        if (waiting == 0) waiting = SystemClock.elapsedRealtime();
        try { m.sendBroadcast(new Intent(ASK).setPackage(Tw.PKG)); } catch (Throwable ignored) { }
    }

    private void is(String n, String a) {
        a = CelularTipo.clean(a);
        n = n == null ? "" : n.trim();
        if (a.equals(address) && n.equals(name)) return;
        address = a;
        name = n;
        settle();
    }

    private void settle() {
        String id = address.length() > 0 ? address : name;   // sin dirección, el nombre también dice que hay uno
        code = id.length() == 0 ? "" : code(id);
        int said = here() ? told(code) : 0;
        chosen = said != 0;
        kind = !here() ? CelularTipo.UNKNOWN : chosen ? said : types().of(name, address);
        m.botonCelular.changed();
    }

    /** La persona dijo qué es, en Ajustes (cerrados con el carro prestado). */
    void tell(int what) {
        if (!here()) return;
        StringBuilder l = new StringBuilder(code).append(what);
        int n = 1;
        for (String x : file().getProperty("told", "").split(",")) if (x.length() == 5 && !x.startsWith(code) && n++ < KEEP) l.append(',').append(x);
        file().setProperty("told", l.toString());
        save();
        settle();
    }

    private int told(String c) {
        for (String x : file().getProperty("told", "").split(",")) if (x.length() == 5 && x.startsWith(c)) return x.charAt(4) == '2' ? CelularTipo.IPHONE : CelularTipo.ANDROID;
        return 0;
    }

    private Properties file;

    private File path() { return new File(Main.SDK >= 21 ? m.getNoBackupFilesDir() : m.getFilesDir(), "celulares"); }

    private Properties file() {
        if (file == null) {
            file = new Properties();
            if (path().exists()) try {
                FileInputStream in = new FileInputStream(path());
                try { file.load(in); } finally { in.close(); }
            } catch (Exception ignored) { }          // dañado: se empieza de nuevo
        }
        return file;
    }

    private void save() {
        try {
            FileOutputStream o = new FileOutputStream(path());
            try { file().store(o, null); } finally { o.close(); }
        } catch (Exception ignored) { }
    }

    private String code(String a) {
        try {
            String salt = file().getProperty("salt", "");
            if (salt.length() == 0) {
                salt = Long.toHexString(new SecureRandom().nextLong()) + Long.toHexString(new SecureRandom().nextLong());
                file().setProperty("salt", salt);
                save();
            }
            byte[] d = MessageDigest.getInstance("SHA-256").digest((salt + a).getBytes("UTF-8"));
            return String.format(java.util.Locale.ROOT, "%02x%02x", d[0], d[1]);
        } catch (Exception e) { return ""; }
    }

    private CelularTipo types() {
        if (types == null) types = new CelularTipo(read("celular/iphone.bin"), read("celular/android.bin"));
        return types;
    }

    private byte[] read(String f) {
        try {
            InputStream in = m.getAssets().open(f);
            try {
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                byte[] b = new byte[4096];
                for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
                return o.toByteArray();
            } finally { in.close(); }
        } catch (Exception e) { return new byte[0]; }
    }
}
