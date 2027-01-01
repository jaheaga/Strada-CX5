package com.stradaos.launcher;

import android.graphics.Rect;
import android.os.SystemClock;
import android.view.MotionEvent;

/**
 * Fork: cuándo se pueden correr los botones de la barra de Aauto. Con el botón del celular, al entrar o salir, los demás se vuelven a
 * centrar: eso nunca pasa bajo el dedo ni con la perilla en la barra, ni en los 3 s siguientes. Y si el dedo ya iba en camino cuando se
 * corrieron, ese toque no cuenta: caería en el botón de al lado.
 */
final class BarraQuieta {
    static final long QUIET = 3000, LATE = 400, STUCK = 60000;
    private static final long NEVER = -60000;

    private final Main m;
    private boolean finger, eat;
    private long downAt, last = NEVER, moved = NEVER;

    BarraQuieta(Main m) { this.m = m; }

    static boolean free(boolean finger, long sinceFinger, long sinceKnob) { return !finger && sinceFinger >= QUIET && sinceKnob >= QUIET; }

    static boolean late(long sinceMove) { return sinceMove < LATE; }

    boolean canMove() {
        long now = SystemClock.uptimeMillis();
        boolean held = finger && now - downAt < STUCK;   // si Android nunca contó que el dedo se levantó, no se queda esperando para siempre
        return free(held, now - last, m.perilla == null || !there() ? QUIET : now - m.perilla.lastIn(rail()));
    }

    void moved() { moved = SystemClock.uptimeMillis(); }

    /** Cada toque que recibe StradaAuto, también los que pasan las franjas junto a Waze (BordeVivo). true: no es para nadie. */
    boolean touch(MotionEvent e) {
        int k = e.getActionMasked();
        long now = SystemClock.uptimeMillis();
        if (k == MotionEvent.ACTION_DOWN) {
            finger = in(e, 0);
            downAt = now;
            eat = finger && late(now - moved) && !m.homeBusy();   // con los Ajustes encima, la barra no es la que se toca
            if (eat) android.util.Log.i("StradaBarra", "toque que venía en camino: no cuenta");
        }
        else if (k == MotionEvent.ACTION_POINTER_DOWN && in(e, e.getActionIndex())) { finger = true; downAt = now; }
        boolean mine = eat;
        if (k == MotionEvent.ACTION_UP || k == MotionEvent.ACTION_CANCEL) { if (finger) last = now; finger = false; eat = false; }
        return mine;
    }

    private boolean in(MotionEvent e, int i) { return there() && rail().contains((int) e.getX(i), (int) e.getY(i)); }

    private boolean there() { return m.aautoDock.aaRailList != null && m.board != null && !m.noDock; }

    /** La barra entera, con la fecha y el Wi-Fi, en píxeles de la ventana. */
    private Rect rail() {
        int[] o = new int[2];
        m.board.getLocationInWindow(o);
        AautoLayout l = m.aautoLayout;
        return new Rect(o[0] + (int) ((l.aaRailX - 4) * m.s), o[1] + (int) (l.aaRailTop * m.s), o[0] + (int) ((l.aaRailX + l.aaRailW + 4) * m.s), o[1] + (int) (l.aaRailEnd * m.s));
    }
}
