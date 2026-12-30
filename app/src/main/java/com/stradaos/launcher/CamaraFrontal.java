package com.stradaos.launcher;

import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Fork: ver la cámara del parabrisas (VIOFO en Wi-Fi Station, metida en la red del celular) con el reproductor de Android. Solo con el
 * carro quieto: al andar o en reversa se cierra. Nunca sirve para dar reversa: el reproductor guarda unos 3 s antes de mostrar.
 * Android 12 entiende RTSP con H.264 y H.265; antes de Android 12, solo H.264.
 */
final class CamaraFrontal {
    static final float MOVING = 5;
    /** El reproductor prueba primero por UDP y a los 10 o 20 s cambia a TCP. */
    private static final long GIVE_UP = 40000, SLOW = 12000;

    private final Main m;
    private FrameLayout page;
    private TextureView tex;
    private Aviso box;
    private TextView foot;
    private MediaPlayer player;
    private int turn;                  // cada intento tiene su número: lo que llegue de uno viejo se ignora
    private long since;
    private boolean playing;
    private CamaraBusca.Found cam;

    CamaraFrontal(Main m) { this.m = m; }

    boolean open() { return page != null; }

    // ── abrir y cerrar ──

    void show() {
        if (page != null) return;
        String no = why();
        if (no != null) { log("no abre: " + no); m.toast(no); return; }
        float keep = m.s;
        m.s = m.uiScale();
        try { build(); } finally { m.s = keep; }
        log("abierta");
        m.h.post(watch);
        find();
        m.winLater(0);          // la ventana de Waze o Maps se pinta por encima: se esconde
    }

    void close() { if (page != null) m.leaveSettings(); }

    /** La página salió de la pantalla, por donde sea: Atrás, Inicio, otra página o el inicio que se arma de nuevo. */
    private void ended() {
        if (page == null) return;
        log("cerrada");
        turn++;
        m.h.removeCallbacks(watch);
        drop();
        page = null;
        tex = null;
        m.winLater(0);
    }

    /** Por qué no se puede ver ahora; null si se puede. Sin saber la velocidad cuenta como andando. */
    private String why() {
        if (m.prefs.getBoolean("camara_off", false)) return "La cámara está apagada. Enciéndela en Ajustes, Conexión";
        if (TwSource.reverse() || ReversaSabida.state() == ReversaSabida.ON) return "En reversa manda la cámara de atrás";
        float v = m.currentKmh();
        return Float.isNaN(v) ? "La cámara se ve con el carro quieto, y ahora no se sabe la velocidad" : v >= MOVING ? "La cámara solo se ve con el carro quieto" : null;
    }

    /** Cambió la reversa. */
    void check() {
        if (page == null) return;
        String no = why();
        if (no != null) { log("se cierra: " + no); close(); m.toast(no); }
    }

    private final Runnable watch = new Runnable() { public void run() {
        check();
        if (page == null) return;
        long t = SystemClock.elapsedRealtime() - since;
        if (player != null && !playing) {
            if (t > GIVE_UP) fail("tardó más de " + GIVE_UP / 1000 + " s");
            else if (t > SLOW) box.say("Conectando con la cámara", "La cámara contestó y se está tardando. Puede llegar a medio minuto.", false);
        }
        m.h.postDelayed(this, 500);
    } };

    // ── buscar ──

    private void find() {
        final int mine = ++turn;
        drop();
        box.say("Buscando la cámara", "", false);
        final String typed = m.prefs.getString("camara_url", ""), saved = m.prefs.getString("camara_ip", ""), path = m.prefs.getString("camara_path", null);
        final List<String> own = Link.localIps();
        if (typed.length() > 0) { cam = null; play(mine, typed); return; }
        if (own.isEmpty()) { box.say("Sin Wi-Fi", "Esta pantalla no está conectada a ninguna red. Conéctala al punto de acceso del celular, el mismo de la cámara.", true); return; }
        new Thread(new Runnable() { public void run() {
            CamaraBusca.Found f = saved.length() > 0 ? CamaraBusca.look(saved, CamaraBusca.PORT, path, 1500) : null;
            for (int i = 0; f == null && i < own.size() && mine == turn; i++) {
                List<CamaraBusca.Found> l = CamaraBusca.scan(CamaraBusca.around(own.get(i)), CamaraBusca.PORT, 600);
                if (!l.isEmpty()) f = l.get(0);
            }
            final CamaraBusca.Found got = f;
            m.h.post(new Runnable() { public void run() {
                if (mine != turn || page == null) return;
                cam = got;
                log(got == null ? "no contestó ninguna" : "contesta, camino " + got.path + ", " + got.codec);
                if (got == null) box.say("No encuentro la cámara", "Revisa que esté encendida y en Wi-Fi Station (en la A119 Mini 2: mantener REC y Wi-Fi), y en el mismo punto de acceso que esta pantalla.\n\nAlgunos celulares no dejan que los aparatos conectados se vean entre ellos.", true);
                else play(mine, got.url(CamaraBusca.PORT));
            } });
        } }, "camara-busca").start();
    }

    // ── ver ──

    private void play(final int mine, String url) {
        box.say("Conectando con la cámara", "", false);
        since = SystemClock.elapsedRealtime();
        playing = false;
        try {
            final MediaPlayer p = player = new MediaPlayer();
            p.setOnErrorListener(new MediaPlayer.OnErrorListener() { public boolean onError(MediaPlayer x, int what, int extra) {
                if (mine == turn) { if (what == MediaPlayer.MEDIA_ERROR_SERVER_DIED) died(); else fail("error " + what + ", " + extra); }
                return true;
            } });
            p.setOnVideoSizeChangedListener(new MediaPlayer.OnVideoSizeChangedListener() { public void onVideoSizeChanged(MediaPlayer x, int w, int h) { if (mine == turn) fit(w, h); } });
            p.setOnPreparedListener(new MediaPlayer.OnPreparedListener() { public void onPrepared(MediaPlayer x) { if (mine == turn) x.start(); } });
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() { public void onCompletion(MediaPlayer x) { if (mine == turn) fail("la cámara cortó"); } });
            p.setVolume(0, 0);                      // solo la imagen: la música sigue
            p.setDataSource(m, Uri.parse(url));
            screen(mine);
            p.prepareAsync();
        } catch (Throwable e) { fail(e.getClass().getSimpleName()); }
    }

    /** Una superficie nueva en cada intento: el reproductor anterior tarda en soltar la suya. */
    private void screen(final int mine) {
        if (tex != null) page.removeView(tex);
        tex = new TextureView(m);
        tex.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) { if (mine == turn) surface(); }
            public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) { }
            public boolean onSurfaceTextureDestroyed(SurfaceTexture st) { return true; }
            public void onSurfaceTextureUpdated(SurfaceTexture st) { if (mine == turn) firstFrame(); }
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -1);
        lp.gravity = Gravity.CENTER;
        page.addView(tex, 0, lp);
    }

    private void surface() {
        SurfaceTexture st = tex == null ? null : tex.getSurfaceTexture();
        if (player != null && st != null) player.setSurface(new Surface(st));
    }

    private void firstFrame() {
        if (playing || player == null) return;
        playing = true;
        long ms = SystemClock.elapsedRealtime() - since;
        box.setVisibility(View.GONE);
        foot.setVisibility(View.VISIBLE);
        String size = player.getVideoWidth() + "×" + player.getVideoHeight(), took = String.format(I18n.loc, "%.1f s", ms / 1000f);
        m.prefs.edit().putString("camara_last", size + (cam != null && cam.codec != null ? " · " + cam.codec : "") + " · " + took).apply();
        if (cam != null) m.prefs.edit().putString("camara_ip", cam.ip).putString("camara_path", cam.path == null ? "" : cam.path).apply();
        log("primera imagen en " + ms + " ms, " + size);
    }

    /**
     * Se cayó el servicio de medios de Android, el mismo de la música. En Android 12 hay una división por cero al recibir video por UDP
     * (ARTPConnection::checkRxBitrate): en x86 lo tumba; en ARM, como la unidad, se espera que no. Por si acaso: se cierra, no se reintenta
     * sola, y a la segunda queda apagada hasta que el dueño la encienda en Ajustes.
     */
    void died() {
        int n = m.prefs.getInt("camara_fell", 0) + 1;
        boolean off = n >= 2;
        m.prefs.edit().putInt("camara_fell", n).putBoolean("camara_off", off).apply();
        log("se cayó el servicio de medios, " + n + (off ? ": queda apagada" : ""));
        close();
        new TB(m, Main.dlg()).setTitle("La cámara tumbó el reproductor de Android").setMessage(off
            ? "Es la segunda vez, y puede cortar la música. La cámara queda apagada. Si quieres volver a usarla, enciéndela en Ajustes, Conexión."
            : "La música pudo cortarse un momento. La cámara se cerró y no se vuelve a abrir sola. Si pasa otra vez, queda apagada.").setPositiveButton("Entendido", null).show();
    }

    private void fail(String why) {
        log("sin imagen: " + why);
        turn++;
        drop();
        box.say("La cámara no mandó imagen", I18n.t(cam != null ? "Contesta en la red, pero el video no llegó. Apaga y enciende su Wi-Fi e inténtalo otra vez." : "No contestó en la dirección que escribiste.") + "\n\n(" + why + ")", true);
    }

    /** Soltar un reproductor de red puede tardar varios segundos: nunca en el hilo de la pantalla. */
    private void drop() {
        final MediaPlayer p = player;
        player = null;
        playing = false;
        if (foot != null) foot.setVisibility(View.GONE);
        if (p != null) new Thread(new Runnable() { public void run() { try { p.reset(); } catch (Throwable ignored) { } try { p.release(); } catch (Throwable ignored) { } } }, "camara-suelta").start();
    }

    private void fit(int w, int h) {
        if (page == null || w <= 0 || h <= 0 || page.getWidth() <= 0) return;
        float k = Math.min(page.getWidth() / (float) w, page.getHeight() / (float) h);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Math.round(w * k), Math.round(h * k));
        lp.gravity = Gravity.CENTER;
        tex.setLayoutParams(lp);
    }

    static void log(String s) { android.util.Log.i("StradaCamara", s); }

    // ── lo que se ve ──

    private int px(float v) { return (int) (v * m.s); }

    /** Ocupa el lugar de los Ajustes: así Main ya sabe cerrarla, volver y esconder el mapa. */
    private void build() {
        if (m.settingsView != null) m.leaveSettings();
        page = new FrameLayout(m) {
            @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); if (page == this) ended(); }
            @Override protected void onWindowVisibilityChanged(int v) {
                super.onWindowVisibilityChanged(v);
                if (v != VISIBLE && page == this) m.h.post(new Runnable() { public void run() { close(); } });   // otra app encima
            }
        };
        page.setBackgroundColor(0xFF000000);
        page.setClickable(true);
        box = new Aviso(m);
        box.button("Buscar otra vez", true, new Runnable() { public void run() { find(); } });
        box.button("Escribir la dirección", false, new Runnable() { public void run() { CamaraPage.address(m, new Runnable() { public void run() { if (page != null) find(); } }); } });
        box.in(page);

        foot = m.tv("Llega con varios segundos de retraso: no sirve para dar reversa", 14, 0xFFFFFFFF, false);
        foot.setBackground(m.round(0xB3000000, 14));
        foot.setPadding(px(16), px(9), px(16), px(9));
        foot.setVisibility(View.GONE);
        FrameLayout.LayoutParams fl = new FrameLayout.LayoutParams(-2, -2);
        fl.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        fl.bottomMargin = px(16);
        page.addView(foot, fl);

        TextView x = m.tv("Cerrar", 17, 0xFFFFFFFF, true);
        x.setGravity(Gravity.CENTER);
        x.setBackground(m.round(0xCC2A2E37, 18));
        x.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { close(); } });
        FrameLayout.LayoutParams xl = new FrameLayout.LayoutParams(px(120), px(56));
        xl.gravity = Gravity.TOP | Gravity.RIGHT;
        xl.topMargin = px(56); xl.rightMargin = px(20);      // debajo de la barra de Android
        page.addView(x, xl);
        m.settingsView = page;
        m.settingsCat = 0;
        m.board.setVisibility(View.INVISIBLE);
        m.rootBox().addView(page, new FrameLayout.LayoutParams(-1, -1));
    }
}
