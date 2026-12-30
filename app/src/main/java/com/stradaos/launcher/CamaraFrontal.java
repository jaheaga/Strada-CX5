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
import android.widget.LinearLayout;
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
    private LinearLayout box;
    private TextView title, text, foot;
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
        if (no != null) { m.toast(no); return; }
        float keep = m.s;
        m.s = m.uiS;
        try { build(); } finally { m.s = keep; }
        m.h.post(watch);
        find();
        m.camaraChanged();
    }

    void close() {
        if (page == null) return;
        turn++;
        m.h.removeCallbacks(watch);
        drop();
        m.root.removeView(page);
        page = null;
        tex = null;
        m.camaraChanged();
    }

    /** Por qué no se puede ver ahora; null si se puede. Sin saber la velocidad cuenta como andando. */
    private String why() {
        if (TwSource.reverse() || ReversaSabida.state() == ReversaSabida.ON) return "En reversa manda la cámara de atrás";
        float v = m.currentKmh();
        return Float.isNaN(v) ? "La cámara se ve con el carro quieto, y ahora no se sabe la velocidad" : v >= MOVING ? "La cámara solo se ve con el carro quieto" : null;
    }

    /** Cambió la reversa. */
    void check() {
        if (page == null) return;
        String no = why();
        if (no != null) { close(); m.toast(no); }
    }

    private final Runnable watch = new Runnable() { public void run() {
        check();
        if (page == null) return;
        long t = SystemClock.elapsedRealtime() - since;
        if (player != null && !playing) {
            if (t > GIVE_UP) fail("tardó más de " + GIVE_UP / 1000 + " s");
            else if (t > SLOW) text.setText(I18n.t("La cámara contestó y se está tardando. Puede llegar a medio minuto."));
        }
        m.h.postDelayed(this, 500);
    } };

    // ── buscar ──

    private void find() {
        final int mine = ++turn;
        drop();
        say("Buscando la cámara", "", false);
        final String typed = m.prefs.getString("camara_url", ""), saved = m.prefs.getString("camara_ip", ""), path = m.prefs.getString("camara_path", null);
        final List<String> own = Link.localIps();
        if (typed.length() > 0) { cam = null; play(mine, typed); return; }
        if (own.isEmpty()) { say("Sin Wi-Fi", "Esta pantalla no está conectada a ninguna red. Conéctala al punto de acceso del celular, el mismo de la cámara.", true); return; }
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
                if (got == null) say("No encuentro la cámara", "Revisa que esté encendida y en Wi-Fi Station (en la A119 Mini 2: mantener REC y Wi-Fi), y en el mismo punto de acceso que esta pantalla.\n\nAlgunos celulares no dejan que los aparatos conectados se vean entre ellos.", true);
                else play(mine, got.url(CamaraBusca.PORT));
            } });
        } }, "camara-busca").start();
    }

    // ── ver ──

    private void play(final int mine, String url) {
        say("Conectando con la cámara", "", false);
        since = SystemClock.elapsedRealtime();
        playing = false;
        try {
            final MediaPlayer p = player = new MediaPlayer();
            p.setOnErrorListener(new MediaPlayer.OnErrorListener() { public boolean onError(MediaPlayer x, int what, int extra) {
                if (mine == turn) fail("error " + what + ", " + extra);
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

    private void fail(String why) {
        log("sin imagen: " + why);
        turn++;
        drop();
        say("La cámara no mandó imagen", I18n.t(cam != null ? "Contesta en la red, pero el video no llegó. Apaga y enciende su Wi-Fi e inténtalo otra vez." : "No contestó en la dirección que escribiste.") + "\n\n(" + why + ")", true);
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

    private void build() {
        page = new FrameLayout(m);
        page.setBackgroundColor(0xFF000000);
        page.setClickable(true);

        box = new LinearLayout(m);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(34), px(28), px(34), px(28));
        box.setBackground(m.round(Main.CARD, 28));
        title = m.tv("", 24, Main.TEXT, true);
        title.setSingleLine(false);
        box.addView(title);
        text = m.tv("", 16, Main.SOFT, false);
        text.setSingleLine(false);
        text.setLineSpacing(0, 1.2f);
        text.setPadding(0, px(10), 0, px(8));
        box.addView(text);
        LinearLayout row = new LinearLayout(m);
        button(row, "Buscar otra vez", true, new Runnable() { public void run() { find(); } });
        button(row, "Escribir la dirección", false, new Runnable() { public void run() { CamaraPage.address(m, new Runnable() { public void run() { if (page != null) find(); } }); } });
        box.addView(row);
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(px(m.vertical ? 540 : 660), -2);
        bl.gravity = Gravity.CENTER;
        page.addView(box, bl);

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
        m.root.addView(page, new FrameLayout.LayoutParams(-1, -1));
    }

    private void button(LinearLayout row, String name, boolean main, final Runnable run) {
        TextView b = m.tv(name, 16, main ? 0xFFFFFFFF : Main.TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(m.round(main ? Main.RED : Main.BTN, 16));
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { run.run(); } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, px(56), 1);
        if (row.getChildCount() > 0) lp.leftMargin = px(12);
        row.addView(b, lp);
    }

    /** Un aviso en el centro; con ways, los botones para salir del problema. */
    private void say(String t, String more, boolean ways) {
        box.setVisibility(View.VISIBLE);
        title.setText(I18n.t(t));
        text.setText(I18n.t(more));
        text.setVisibility(more.length() > 0 || !ways ? View.VISIBLE : View.GONE);
        box.getChildAt(2).setVisibility(ways ? View.VISIBLE : View.GONE);
    }
}
