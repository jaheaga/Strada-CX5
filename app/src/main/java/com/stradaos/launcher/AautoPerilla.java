package com.stradaos.launcher;

import android.content.Context;
import android.view.KeyEvent;
import android.view.View;

/** Fork: la perilla en el inicio del tema Aauto: en qué orden recorre la pantalla y qué hace con otra app en el lugar del mapa. */
final class AautoPerilla {
    private final Main m;

    AautoPerilla(Main m) { this.m = m; }

    /** Fork, Aauto: la perilla recorre la barra de arriba abajo, el mapa y después las tarjetas. */
    final java.util.Comparator<View> aaOrder = new java.util.Comparator<View>() {
        private long at(View v) {
            int[] p = new int[2], b = new int[2];
            v.getLocationInWindow(p);
            m.board.getLocationInWindow(b);
            float x = (p[0] - b[0] + v.getWidth() / 2f) / m.s, y = (p[1] - b[1] + v.getHeight() / 2f) / m.s;
            int col = v == m.aautoWx.aaWinBack ? 1 : !m.noDock && x >= m.aautoLayout.aaRailX && x <= m.aautoLayout.aaRailX + m.aautoLayout.aaRailW ? 0 : x >= m.aautoLayout.mapX && x <= m.aautoLayout.mapX + m.aautoLayout.mapW ? 1 : 2;
            if (m.aautoDock.aaRailList != null && v.getParent() == m.aautoDock.aaRailList) return 10000000L + v.getTop();
            if (m.radioCard.aaRadio != null && v.getParent() == m.radioCard.aaRadioFavs) return 200000000L + (long) Math.max(0, y / 16) * 10000 + v.getLeft() / 10;   // también las que quedaron fuera de la fila
            if (col == 0 && y > m.aautoLayout.aaRailY + m.aautoLayout.aaRailH / 2) return 20000000L + (long) y;
            return col * 100000000L + (long) Math.max(0, y / 16) * 10000 + (long) Math.max(0, x);
        }
        public int compare(View a, View b) { long d = at(a) - at(b); return d < 0 ? -1 : d > 0 ? 1 : 0; }
    };

    /** Fork: las teclas de la perilla mientras otra app ocupa el lugar del mapa (ver MapKeys). */
    final MapKeys.Host mapKeys = new MapKeys.Host() {
        public boolean mapKey(KeyEvent e) {
            int c = e.getKeyCode();
            if (!(c >= KeyEvent.KEYCODE_DPAD_UP && c <= KeyEvent.KEYCODE_DPAD_CENTER || c == KeyEvent.KEYCODE_ENTER)) return false;
            return backing() || m.dispatchKeyEvent(e);   // con la cámara puesta no se toca nada de lo que tapa
        }
        public boolean keyboardOpen() { return AautoPerilla.this.keyboardOpen(); }
        public boolean mapKeysOk() { return m.resumed && m.winShown && !m.homeBusy() && !backing(); }
    };

    /** En reversa. Si la pantalla no avisó que se quitó, andando a más de 20 km/h ya no se cree. Sin dato de velocidad (NaN), sí. */
    private boolean backing() { return TwSource.reverse() && !(m.currentKmh() >= 20); }

    /** El teclado está a la vista, aunque escriba otra app (método oculto de Android; si no está, se supone que no). */
    private boolean keyboardOpen() {
        try {
            Object im = m.getSystemService(Context.INPUT_METHOD_SERVICE);
            return ((Integer) im.getClass().getMethod("getInputMethodWindowVisibleHeight").invoke(im)) > 0;
        } catch (Throwable e) { return false; }
    }
}
