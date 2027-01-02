package com.stradaos.launcher;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Fork: la conexión con StradaMobile. La pantalla busca al celular en su puerta de enlace (el celular es el punto de acceso) y no
 * escucha en ningún puerto. Sin celulares emparejados ni QR a la vista no corre nada. Los mensajes son de {@link #oyente}.
 */
final class MovilConexion {
    static final int PORT = 47630;
    static final int VERSION = 1;
    private static final int HELLO_MAX = 1024, CONNECT = 3000, ANSWER = 6000, ALIVE = 20000;
    /** Punto 8: tanto tiempo sin oír nada y se corta, diga lo que diga su «hola». Solo la prueba lo cambia. */
    static int quiet = 65000;
    /** Buscar cada vez más despacio: 5 s, 10, 20, 40 y 60. Con el QR a la vista, cada 1,5 s. Si hay un celular que
     *  contesta y cuelga (pide permitir esta red, o tiene la app cerrándose), nunca más de 10. */
    private static final long FIRST = 5000, SLOWEST = 60000, NEAR = 10000, PAIRING = 1500;

    /** Lo que llega de un celular ya identificado, en el hilo de la conexión. Un tipo que no se conoce se ignora aquí mismo. */
    interface Oyente {
        String[] funciones();
        void mensaje(String id, String t, long n, JSONObject d);
        void cambio();
    }

    /** De dónde sale la dirección del celular y el cable hasta él; en las pruebas, este mismo equipo. */
    interface Red { String puerta(); Socket enchufe() throws IOException; int puerto(); }

    /** El celular contestó «listo» a ese mensaje. */
    interface Done { void done(); }

    static volatile Oyente oyente;
    /** El celular que leyó el código tiene un StradaMobile viejo, que no sabe emparejarse con esta pantalla. */
    static volatile boolean outdated;
    /** Con el código a la vista, el celular está pero cuelga sin saludar: no lo ha leído, o pide permitir esta red. */
    static volatile boolean knocked;

    /** Hay un celular que cuelga dos veces seguidas a los emparejados sin saludar: ya no los conoce, o pide permitir esta red. */
    static volatile boolean refused;

    /** Cuánto esperar después de no lograrlo. near: había un celular. */
    static long after(long pause, boolean near) { return Math.min(near ? NEAR : SLOWEST, pause * 2); }

    /** Cambia con cada saludo: lo que se pidió en una conexión no se contesta en la siguiente. Solo la cambia el hilo de la conexión. */
    static volatile int session;

    private static Worker worker;
    private static final ExecutorService MAIL = Executors.newSingleThreadExecutor();

    static synchronized void start(Context c, Red red, String version) {
        if (worker != null) {
            MovilClaves.Phone o = MovilClaves.waiting(c);
            if (o != null && !o.id.equals(worker.calling)) worker.hang();   // para emparejar otro hay que soltar el de ahora; si ya es él, no
            worker.wake();
            return;
        }
        if (MovilClaves.all(c).isEmpty() && MovilClaves.offered() == null) return;
        worker = new Worker(c, red, version);
        worker.start();
    }

    static synchronized void stop() { if (worker != null) { worker.quit(); worker = null; } }

    private static synchronized void gone(Worker w) { if (worker == w) worker = null; }

    /** El celular conectado ahora, o null. */
    static synchronized String connected() { Line l = worker == null ? null : worker.line; return l == null ? null : l.id; }

    static boolean delete(Context c, String id) {
        boolean gone = MovilClaves.delete(c, id);
        // sin poder guardarlo tampoco vale más: se corta igual
        if (!MovilClaves.has(c, id)) synchronized (MovilConexion.class) { if (id.equals(connected())) worker.hang(); }
        if (gone) MovilViajes.done(id, null);
        return gone;
    }

    /** Se manda en orden y fuera del hilo de la pantalla; sin celular conectado, no se guarda ni se manda después. */
    static void send(final String t, final JSONObject d, final Done done) {
        final Line l;
        synchronized (MovilConexion.class) { l = worker == null ? null : worker.line; }
        if (l != null) MAIL.execute(new Runnable() { public void run() { l.post(t, d, done); } });
    }

    /** Una sesión: su cable, su cifrado y su cuenta. Lo que se pidió en una nunca puede salir por la siguiente. */
    private static final class Line {
        final String id;
        final Socket s;
        private final OutputStream out;
        private final MovilCifra cifra;
        private long n;
        private final java.util.Map<Long, Done> waiting = new java.util.HashMap<Long, Done>();   // lo que espera su «listo»

        Line(String id, Socket s, OutputStream out, MovilCifra cifra) { this.id = id; this.s = s; this.out = out; this.cifra = cifra; }

        /** Sellar y escribir van juntos: el contador tiene que salir en orden. */
        synchronized void post(String t, JSONObject d, Done done) {
            if (done != null) waiting.put(n + 1, done);
            try { MovilCifra.write(out, cifra.seal(new JSONObject().put("t", t).put("n", ++n).put("d", d).toString().getBytes("UTF-8"))); }
            catch (Throwable e) { try { s.close(); } catch (IOException ignored) { } }
        }

        synchronized Done answered(long n) { return waiting.remove(n); }

        JSONObject read(DataInputStream in) throws Exception { return new JSONObject(new String(cifra.open(MovilCifra.read(in, MovilCifra.MAX)), "UTF-8")); }
    }

    private static final class Worker extends Thread {
        private final Context c; private final Red red; private final String version;
        private volatile boolean running = true;
        volatile Line line;                                     // la que ya se saludó; null si no hay celular
        volatile String calling;                                // a quién se está llamando o con quién se está
        private volatile Socket sock;
        private long pause = FIRST;
        private int hungUp;
        private boolean answered;                               // alguien saludó en esta vuelta
        private final Object bell = new Object();

        Worker(Context c, Red red, String version) { super("stradamobile"); this.c = c; this.red = red; this.version = version; setDaemon(true); }

        void wake() { synchronized (bell) { pause = FIRST; bell.notifyAll(); } }
        void quit() { running = false; hang(); wake(); }
        void hang() { Socket s = sock; if (s != null) try { s.close(); } catch (IOException ignored) { } }

        @Override public void run() {
            try {
                if (!MovilCifra.available()) return;            // tarda: aquí y no en el hilo de la pantalla
                while (running) {
                    MovilClaves.Phone o = MovilClaves.waiting(c);
                    List<MovilClaves.Phone> l = new ArrayList<MovilClaves.Phone>();
                    if (o == null) {
                        l.addAll(MovilClaves.all(c));
                        o = MovilClaves.offered();              // aquí se guardó y allá quizá no: primero la guardada y, si cuelga, otra vez con «ec» (punto 22)
                    }
                    if (o != null) l.add(o);                    // con el QR a la vista solo se busca a quien lo lea
                    if (l.isEmpty()) synchronized (MovilConexion.class) {
                        if (MovilClaves.offered() != null || !MovilClaves.all(c).isEmpty()) continue;
                        gone(this);                             // nada que buscar: el hilo termina
                        return;
                    }
                    String at = red.puerta();
                    boolean near = false, in = false;
                    answered = false;
                    if (at != null) for (MovilClaves.Phone f : l) {
                        if (!running) break;
                        if (f != o && !MovilClaves.has(c, f.id)) continue;   // se quiso quitar y no se pudo guardar
                        int r = talk(at, f, f == o);
                        if (r == MET) { pause = FIRST; in = true; break; }
                        near |= r == NOT_IT;
                        if (r == NOBODY) break;                 // no hay quien conteste: con las otras claves tampoco
                    }
                    hungUp = near && !in && !answered && MovilClaves.offered() == null ? hungUp + 1 : 0;
                    if (refused != hungUp > 1) { refused = hungUp > 1; tell(); }
                    synchronized (bell) {
                        if (!running) break;
                        long w = MovilClaves.offered() != null ? PAIRING : near ? Math.min(NEAR, pause) : pause;
                        pause = after(pause, near);
                        try { bell.wait(w); } catch (InterruptedException e) { break; }
                    }
                }
            } finally { gone(this); }
        }

        private static final int NOBODY = 0, NOT_IT = 1, MET = 2;

        /** Una sesión entera con ese celular. No se sabe cuál es hasta que contesta: si no es él, corta y se prueba con el siguiente. */
        private int talk(String at, MovilClaves.Phone f, boolean pairing) {
            Socket s = null;
            boolean reached = false, greeted = false, met = false;
            try {
                s = red.enchufe();
                s.setTcpNoDelay(true);                              // además crea por dentro el socket: hasta Android 12 y Java 17, cerrar uno
                calling = f.id;
                sock = s;                                           // sin crear mientras otro hilo lo conecta lo da por cerrado y lo deja abierto y mudo
                // desde aquí hang() ya puede cortarla; lo que pasó antes de tener cable se mira ahora, o se quedaría con el celular de antes
                MovilClaves.Phone wanted = MovilClaves.waiting(c);
                if (!running || wanted != null && !wanted.id.equals(f.id)) return NOBODY;
                s.connect(new InetSocketAddress(at, red.puerto()), CONNECT);
                reached = true;
                s.setSoTimeout(ANSWER);
                DataInputStream in = new DataInputStream(new BufferedInputStream(s.getInputStream()));
                OutputStream out = s.getOutputStream();
                byte[] mine = new byte[32];
                new SecureRandom().nextBytes(mine);
                java.security.KeyPair ec = pairing ? MovilCifra.ephemeral() : null;
                MovilCifra.write(out, new JSONObject().put("v", VERSION).put("id", f.id).put("azar", MovilCifra.b64(mine))
                    .put("ec", ec == null ? null : MovilCifra.b64(MovilCifra.spki(ec))).toString().getBytes("UTF-8"));
                JSONObject h = new JSONObject(new String(MovilCifra.read(in, HELLO_MAX), "UTF-8"));
                greeted = answered = true;
                if (pairing) knocked = false;
                byte[] theirs = MovilCifra.unb64(h.optString("azar", null), 32);
                if (h.optInt("v") != VERSION || !f.id.equals(h.optString("id")) || theirs == null) return NOT_IT;
                if (pairing && (outdated = !h.has("ec"))) return NOT_IT;   // leyó el QR con una versión de antes: se dice en la ventana del código
                byte[] k = f.key;
                if (pairing) k = MovilCifra.join(k, MovilCifra.shared(ec, MovilCifra.unb64(h.optString("ec", null), MovilCifra.SPKI)));   // lanza si falta o no es de la curva
                Line l = new Line(f.id, s, out, new MovilCifra(k, mine, theirs, true));
                Oyente o = oyente;
                JSONArray does = new JSONArray();
                if (o != null) for (String x : o.funciones()) does.put(x);
                does.put("vivo");
                l.post("hola", new JSONObject().put("app", "StradaAuto").put("version", version).put("funciones", does), null);
                JSONObject first = l.read(in);   // aquí demuestra que tiene la clave
                if (!"hola".equals(first.optString("t"))) return NOT_IT;
                JSONObject d = first.optJSONObject("d");
                String name = d == null ? "" : clean(d.optString("nombre", ""));
                if (pairing ? !MovilClaves.accept(c, f.id, name, MovilCifra.keep(k, mine, theirs)) : !MovilClaves.has(c, f.id)) return NOT_IT;
                if (!pairing) {
                    MovilClaves.seen(c, f.id, name.length() > 0 ? name : null);
                    MovilClaves.confirmed(f.id);                    // entró con la guardada: allá también quedó (punto 22)
                }
                if (pairing) l.post("vivo", new JSONObject(), null);   // aquí ya quedó guardada (punto 21)
                session++;
                line = l;
                if (!MovilClaves.has(c, f.id)) return NOT_IT;       // lo quitaron mientras se saludaban: delete() todavía no lo veía conectado
                met = true;
                refused = false;
                s.setSoTimeout(quiet);
                tell();
                Thread pulse = pulse(l);
                try { while (running) hear(l, l.read(in)); }
                finally { pulse.interrupt(); }
                return MET;
            } catch (Throwable e) {                             // también lo que haga reventar al lector de JSON
                if (pairing && reached && !greeted) knocked = true;
                return met ? MET : reached ? NOT_IT : NOBODY;
            } finally {
                line = null;
                calling = null;
                if (s != null) try { s.close(); } catch (IOException ignored) { }
                sock = null;
                if (met) tell();
            }
        }

        private void hear(Line l, JSONObject m) {
            String id = l.id;
            String t = clean(m.optString("t"));                 // lo escribe el celular y puede quedar en el registro de fallos
            if ("vivo".equals(t)) MovilClaves.confirmed(id);    // allá ya quedó guardada (punto 21)
            if ("vivo".equals(t) || "hola".equals(t) || t.length() == 0) return;
            JSONObject d = m.optJSONObject("d");
            if ("listo".equals(t) || "no".equals(t)) {
                Done w = l.answered(d == null ? -1L : d.optLong("n", -1));
                if (w != null && "listo".equals(t)) w.done();
                return;
            }
            Oyente o = oyente;
            if (o != null) try { o.mensaje(id, t, m.optLong("n", -1), d == null ? new JSONObject() : d); } catch (RuntimeException e) { Guard.log("StradaMobile, " + t + ": " + e); }
        }

        private void tell() { Oyente o = oyente; if (o != null) o.cambio(); }

        /** Cada 20 s, para notar que el celular se fue sin despedirse. */
        private Thread pulse(final Line l) {
            Thread p = new Thread("stradamobile-vivo") { @Override public void run() {
                try { while (!l.s.isClosed()) { Thread.sleep(ALIVE); l.post("vivo", new JSONObject(), null); } } catch (InterruptedException ignored) { }
            } };
            p.setDaemon(true);
            p.start();
            return p;
        }
    }

    /** El nombre lo escribe el celular: corto y sin caracteres de control. */
    static String clean(String s) { return clean(s, 40); }

    static String clean(String s, int max) {
        s = s.replaceAll("[\\p{Cntrl}\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069]", " ").trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
}
