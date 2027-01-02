package com.stradaos.launcher;

import android.os.SystemClock;
import android.view.View;

/** Fork: la barra de Android en el tema Aauto: cuándo tapa la hora propia y de qué color van sus íconos. */
final class BarWatch implements Runnable {
    private final Main m;

    BarWatch(Main m) { this.m = m; }

    private static final long SETTLE = 700, SETTLE_MAP = 4000;
    private long backAt = -SETTLE;
    private boolean watching, wasStrip;

    /** StradaOS vuelve a estar a la vista. */
    void back() { backAt = SystemClock.elapsedRealtime(); run(); }

    /** Android cambió sus barras: solo esconde; mostrarla otra vez le toca a la revisión de siempre. */
    void onBars() {
        drawer();
        try { if (over() && Bars.statusShown(m.getWindow())) clock(View.INVISIBLE); }
        catch (Throwable ignored) { }
    }

    /** La barra de Android va encima del inicio, que ya le deja su franja (Aauto con otra app en ventana). */
    boolean over() { return Main.SDK >= 30 && m.premium && Prem.aauto() && m.barsHidden() && MapWin.possible(); }

    /**
     * El inicio deja libre esa franja por su cuenta: solo acostado, con la barra de apps (sin ella, «Apps» y el engranaje van arriba) y
     * con Waze o Maps elegido. En los demás, Android tiene que correrlo todo. Se mira cómo está la pantalla y no m.vertical, que sale
     * del alto que esto mismo cambia: en una casi cuadrada iría y vendría sin parar.
     */
    boolean strip() {
        return over() && m.getResources().getConfiguration().orientation != android.content.res.Configuration.ORIENTATION_PORTRAIT
            && !m.noDock && m.mapAppSet();
    }

    static final int LIGHT_BAR = 0x00002000;   // SYSTEM_UI_FLAG_LIGHT_STATUS_BAR (API 23)

    /** Fork: en Aauto la barra de Android queda sobre nuestro fondo: en modo claro, la hora y los íconos blancos no se leían. */
    boolean barDarkIcons() { return Main.LIGHT && Main.SDK >= 23 && m.premium && Prem.aauto(); }

    /**
     * Fork: con otra app en ventana, Android 12 fuerza su barra cada vez que cambia el foco, y StradaOS no la puede esconder.
     * Esconder y volver a mostrar la ventana la quitaba, pero hecho dos veces seguidas dejó a Waze sin dibujar (hueco negro,
     * TS10S, 27 dic. 2026). Ahora no se toca la ventana: mientras la barra está a la vista, la hora propia, que quedaba debajo de
     * sus botones, no se muestra (la barra trae la suya). Con el mapa propio igual: la otra app queda escondida en la esquina,
     * no cerrada, y mientras siga ahí Android no quita su barra (28 dic. 2026: la hora salía dos veces, encimada).
     *
     * Al volver de otra app, la barra de Android llega un momento después que StradaOS, y mirando solo cada 1,5 s la hora propia
     * alcanzaba a salir encima del botón Atrás (29 dic. 2026). Por eso se espera {@link #SETTLE} antes de mostrarla y se esconde
     * en el mismo instante en que Android avisa que puso su barra. Si va a volver la ventana de Waze o Maps, la espera es
     * {@link #SETTLE_MAP}: la barra de la otra app sigue pintada hasta que ese mapa abre, y mientras tanto Android dice que no está
     * (en el emulador, 3 de 16 regresos salieron con las dos horas encimadas).
     */
    public void run() {
        m.h.removeCallbacks(this);
        drawer();
        boolean over = over();
        boolean strip = strip();
        if (strip != wasStrip) { wasStrip = strip; if (watching) m.getWindow().getDecorView().requestApplyInsets(); }   // otro tema u otro mapa: Android vuelve a repartir
        // cambió el modo claro u oscuro
        if (((m.getWindow().getDecorView().getSystemUiVisibility() & LIGHT_BAR) != 0) != barDarkIcons()) m.hideBars();
        // se sigue mirando mientras StradaOS esté a la vista: al despertar la unidad o cerrar un aviso, la barra vuelve sin avisar
        if (over && m.winStarted && !m.isFinishing()) {
            if (!watching) try { Bars.watch(m.getWindow(), this); watching = true; } catch (Throwable ignored) { }
            long from = m.winShown ? Math.max(backAt, m.winAt) : backAt;   // la ventana del mapa se abre también sin salir de StradaOS
            long wait = from + (m.winWant && m.winReady() ? SETTLE_MAP : SETTLE) - SystemClock.elapsedRealtime();
            m.h.postDelayed(this, wait > 0 ? wait : 1500);
            if (wait > 0) { clock(View.INVISIBLE); return; }
        }
        try { over = over && Bars.statusShown(m.getWindow()); } catch (Throwable e) { over = false; }
        clock(over ? View.INVISIBLE : View.VISIBLE);
    }

    /** Lo que tapa arriba la barra de Android si está a la vista, o si ya viene con la ventana del mapa; en píxeles. */
    int room() {
        if (Main.SDK < 30 || !m.premium || !Prem.aauto() || !MapWin.possible() || !m.barsHidden()) return 0;   // con la barra fija, Android ya deja el espacio
        try {
            return Bars.statusShown(m.getWindow()) || m.winWant && m.winReady() ? m.aautoLayout.statusBarPx() : 0;
        } catch (Throwable e) { return 0; }
    }

    /** La barra puede llegar o irse con el cajón de apps abierto. */
    private void drawer() {
        if (m.drawer == null) return;
        int r = room();
        if (m.drawer.getPaddingTop() != r) m.drawer.setPadding(0, r, 0, 0);
    }

    /** Para las pruebas: dónde quedan en la pantalla el título del cajón y sus botones, ya abierto. */
    void drawerTop() {
        m.h.postDelayed(new Runnable() { public void run() {
            if (m.drawer == null || m.drawer.getChildCount() < 2) return;
            int[] a = new int[2], b = new int[2];
            m.drawer.getChildAt(0).getLocationOnScreen(a); m.drawer.getChildAt(1).getLocationOnScreen(b);
            android.util.Log.i("StradaVentana", "cajon=" + a[1] + "/" + b[1]);
        } }, 1500);
    }

    private int look = View.VISIBLE;

    /**
     * La pantalla se vuelve a armar en pleno regreso (tema, carátula) y su hora nueva nacía a la vista, encima de la de Android,
     * hasta la siguiente revisión (30 dic. 2026, emulador): nace como estaba la anterior.
     */
    void born(View clock) {
        clock.setVisibility(look);
        if (look == View.VISIBLE) android.util.Log.i("StradaVentana", "hora propia: se muestra (nueva)");
        m.h.post(this);
    }

    private void clock(int v) {
        look = v;
        if (m.aautoDock.aaRailClock == null || m.aautoDock.aaRailClock.getVisibility() == v) return;
        m.aautoDock.aaRailClock.setVisibility(v);
        android.util.Log.i("StradaVentana", "hora propia: " + (v == View.VISIBLE ? "se muestra" : "se esconde"));
    }
}
