package com.stradaos.launcher;

import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.AbsListView;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.List;

/**
 * Fork StradaAuto: manejo con la perilla central del carro. Las pantallas Topway la entregan como teclas de flecha
 * (girar = izquierda/derecha) y Enter (presionar). Girar recorre todo lo que se puede tocar en la ventana, el elegido
 * se marca con un borde y presionar lo toca. El borde se quita solo o al tocar la pantalla.
 *
 * No usa el foco de Android a propósito: los botones de StradaOS no dibujan un estado enfocado, y el foco se pierde
 * cada vez que la pantalla se rearma.
 */
final class Perilla {
    private static final long HIDE_MS = 8000;

    private final View root;
    private View cur;
    /** En qué orden se recorren; null: como están puestas en la pantalla. */
    java.util.Comparator<View> order;
    /** El lugar del mapa: el borde va más afuera, porque la ventana de la otra app tapa lo de adentro. */
    View wide;
    private Drawable ring;
    private boolean shown;
    private final Rect tmp = new Rect(), last = new Rect();

    Perilla(View root) { this.root = root; }

    /** El borde está a la vista: se está usando la perilla. */
    boolean active() { return shown; }

    /** true si la tecla era de la perilla y ya se atendió. */
    boolean key(KeyEvent e) {
        int c = e.getKeyCode();
        boolean ok = c == KeyEvent.KEYCODE_ENTER || c == KeyEvent.KEYCODE_DPAD_CENTER;
        boolean next = c == KeyEvent.KEYCODE_DPAD_RIGHT, prev = c == KeyEvent.KEYCODE_DPAD_LEFT;
        boolean up = c == KeyEvent.KEYCODE_DPAD_UP, down = c == KeyEvent.KEYCODE_DPAD_DOWN;
        if (Build.VERSION.SDK_INT < 18 || !(ok || next || prev || up || down)) return false;
        if (root.findFocus() instanceof EditText) return false;      // escribiendo: las flechas y Enter son del texto
        if (e.getAction() != KeyEvent.ACTION_DOWN) { boolean mine = downKey == c; downKey = 0; return mine; }
        if (ok && !shown) { downKey = 0; return false; }
        if (ok) { if (e.getRepeatCount() == 0) press(); downKey = c; return true; }
        boolean done = turn(next, up, down);
        downKey = done ? c : 0;
        return done;
    }

    /** Tecla que se atendió al bajar: solo entonces se atiende también al soltarla. */
    private int downKey;

    private boolean turn(boolean next, boolean up, boolean down) {
        List<View> l = targets();
        if (l.isEmpty()) { hide(); return false; }
        int i = cur == null ? -1 : l.indexOf(cur);
        if (i < 0 || !shown) { select(i < 0 ? l.get(0) : cur); return true; }   // el primer giro solo muestra dónde está
        if (up || down) { View v = vertical(l, down); if (v != null) select(v); return true; }
        if (stepList(next)) return true;
        select(l.get((i + (next ? 1 : l.size() - 1)) % l.size()));
        return true;
    }

    /** Se tocó la pantalla: el borde ya no hace falta. */
    /** Ese botón ya no se puede tocar. */
    void gone(View v) { if (v == cur) hide(); }

    void hide() {
        root.removeCallbacks(hider);
        if (!shown) return;
        shown = false;
        hidAt = android.os.SystemClock.uptimeMillis();
        root.getViewTreeObserver().removeOnPreDrawListener(follow);
        if (ring != null) root.getOverlay().remove(ring);
    }

    private final Runnable hider = new Runnable() { public void run() { hide(); } };

    /** El borde sigue al botón si la lista se desliza, y se quita si el botón desaparece. */
    private final ViewTreeObserver.OnPreDrawListener follow = new ViewTreeObserver.OnPreDrawListener() {
        public boolean onPreDraw() { if (shown) place(); return true; }
    };

    private View before;             // de dónde venía la perilla
    private long beforeAt = -60000, hidAt = -60000;

    /** Hasta cuándo estuvo la perilla en algo de esa parte de la ventana (uptimeMillis). */
    long lastIn(Rect zone) {
        if (shown && in(cur, zone)) return android.os.SystemClock.uptimeMillis();
        return Math.max(in(cur, zone) ? hidAt : -60000, in(before, zone) ? beforeAt : -60000);
    }

    private static boolean in(View v, Rect zone) {
        if (v == null) return false;
        int[] p = new int[2];
        v.getLocationInWindow(p);
        return zone.contains(p[0] + v.getWidth() / 2, p[1] + v.getHeight() / 2);
    }

    /** Pruebas: en qué está, con lo que lee la accesibilidad. */
    String at() { return shown && cur != null ? String.valueOf(cur.getContentDescription()).replace(' ', '_') : ""; }

    private void select(View v) {
        if (shown && cur != v) { before = cur; beforeAt = android.os.SystemClock.uptimeMillis(); }
        cur = v;
        v.requestRectangleOnScreen(new Rect(0, 0, v.getWidth(), v.getHeight()), true);
        if (!shown) {
            shown = true;
            if (ring == null) ring = ring();
            last.setEmpty();
            root.getOverlay().add(ring);
            root.getViewTreeObserver().addOnPreDrawListener(follow);
        }
        place();
        root.invalidate();
        root.removeCallbacks(hider);
        root.postDelayed(hider, HIDE_MS);
    }

    private void place() {
        if (cur == null || !cur.isShown() || !inside(cur, root) || !cur.getGlobalVisibleRect(tmp)) tmp.setEmpty();
        else {
            int[] a = new int[2], b = new int[2];
            cur.getLocationInWindow(a);
            root.getLocationInWindow(b);
            int m = px(cur == wide ? 6 : 3);
            tmp.set(a[0] - b[0] - m, a[1] - b[1] - m, a[0] - b[0] + cur.getWidth() + m, a[1] - b[1] + cur.getHeight() + m);
            if (!tmp.intersect(0, 0, root.getWidth(), root.getHeight())) tmp.setEmpty();
        }
        if (!tmp.equals(last)) { last.set(tmp); ring.setBounds(tmp); root.invalidate(); }
    }

    private void press() {
        View v = cur;
        if (v == null || !v.isShown() || !inside(v, root)) { hide(); return; }
        root.removeCallbacks(hider);
        root.postDelayed(hider, HIDE_MS);
        if (v.getParent() instanceof AbsListView) {
            AbsListView lv = (AbsListView) v.getParent();
            int p = lv.getPositionForView(v);
            if (p != AbsListView.INVALID_POSITION) lv.performItemClick(v, p, lv.getItemIdAtPosition(p));
        } else v.performClick();
    }

    /** Listas largas: solo existen las filas visibles; al llegar al borde se desliza y se elige la siguiente. */
    private boolean stepList(boolean next) {
        if (!(cur.getParent() instanceof AbsListView)) return false;
        final AbsListView lv = (AbsListView) cur.getParent();
        final int want = lv.getPositionForView(cur) + (next ? 1 : -1);
        if (want < 0 || want >= lv.getCount()) return false;
        View v = lv.getChildAt(want - lv.getFirstVisiblePosition());
        if (v != null && v.getTop() >= 0 && v.getBottom() <= lv.getHeight()) return false;
        lv.setSelection(want);
        lv.post(new Runnable() { public void run() {
            View n = lv.getChildAt(want - lv.getFirstVisiblePosition());
            if (n != null && shown && lv.isShown()) select(n);
        }});
        return true;
    }

    /** El más cercano hacia arriba o abajo, dando preferencia a la misma columna. */
    private View vertical(List<View> l, boolean down) {
        int[] a = new int[2], b = new int[2];
        cur.getLocationInWindow(a);
        int cx = a[0] + cur.getWidth() / 2, cy = a[1] + cur.getHeight() / 2;
        View best = null;
        long score = Long.MAX_VALUE;
        for (View v : l) {
            if (v == cur) continue;
            v.getLocationInWindow(b);
            int dy = (b[1] + v.getHeight() / 2 - cy) * (down ? 1 : -1);
            if (dy <= Math.min(cur.getHeight(), v.getHeight()) / 3) continue;
            long k = dy + 2L * Math.abs(b[0] + v.getWidth() / 2 - cx);
            if (k < score) { score = k; best = v; }
        }
        return best;
    }

    // ── qué se puede tocar ──

    private List<View> targets() {
        List<View> all = new ArrayList<View>(), out = new ArrayList<View>();
        collect(root, all);
        for (View v : all) if (reachable(v)) out.add(v);
        if (order != null) try { java.util.Collections.sort(out, order); } catch (RuntimeException ignored) { }
        return out;
    }

    private void collect(View v, List<View> out) {
        if (v.getVisibility() != View.VISIBLE || v.getAlpha() < 0.05f || !v.isEnabled()) return;
        boolean full = v.getWidth() > root.getWidth() * 0.85f && v.getHeight() > root.getHeight() * 0.85f;
        boolean row = v.getParent() instanceof AbsListView;
        if (v.getWidth() > 0 && v.getHeight() > 0 && !full && (row || (v.hasOnClickListeners() && v.isClickable()))) out.add(v);
        if (row || !(v instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
    }

    /** Nada lo tapa (un panel, los ajustes, la lista de apps). Lo que está más abajo en una lista deslizable sí cuenta. */
    private boolean reachable(View v) {
        View t = v;
        int[] a = new int[2], b = new int[2];
        root.getLocationInWindow(b);
        View sc = scroller(v);
        for (int k = 0; k < 2; k++) {
            t.getLocationInWindow(a);
            int x = a[0] - b[0] + t.getWidth() / 2, y = a[1] - b[1] + t.getHeight() / 2;
            Rect r = new Rect();
            boolean on = t.getGlobalVisibleRect(r) && x >= 0 && y >= 0 && x < root.getWidth() && y < root.getHeight();
            if (on && k == 0 && sc != null) {
                int[] s = new int[2];
                sc.getLocationInWindow(s);
                int sx = s[0] - b[0], sy = s[1] - b[1];
                on = x >= sx && x < sx + sc.getWidth() && y >= sy && y < sy + sc.getHeight();
            }
            if (on) {
                View hit = hit(root, x + b[0], y + b[1]);
                return hit == null || inside(hit, t) || (row(t) && inside(t, hit));
            }
            if (sc == null) return false;
            t = sc;      // fuera de la vista: vale si se puede tocar la zona deslizable donde está
        }
        return false;
    }

    private static boolean row(View v) { return v.getParent() instanceof AbsListView; }

    private View scroller(View v) {
        for (Object p = v.getParent(); p instanceof View && p != root; p = ((View) p).getParent())
            if (p instanceof ScrollView || p instanceof HorizontalScrollView) return (View) p;
        return null;
    }

    /** Lo que recibiría un toque en ese punto de la ventana. */
    private static View hit(View v, int x, int y) {
        if (v.getVisibility() != View.VISIBLE || v.getAlpha() < 0.05f) return null;
        int[] a = new int[2];
        v.getLocationInWindow(a);
        if (x < a[0] || y < a[1] || x >= a[0] + v.getWidth() || y >= a[1] + v.getHeight()) return null;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) {
                View h = hit(g.getChildAt(i), x, y);
                if (h != null) return h;
            }
        }
        return v.isClickable() || v instanceof AbsListView || v instanceof ScrollView || v instanceof HorizontalScrollView ? v : null;
    }

    private static boolean inside(View v, View parent) {
        for (Object p = v; p instanceof View; p = ((View) p).getParent()) if (p == parent) return true;
        return false;
    }

    private int px(float dp) { return Math.round(dp * root.getResources().getDisplayMetrics().density); }

    /** Doble borde (oscuro y claro) para que se vea sobre cualquier tema, con el color de acento adentro. */
    private Drawable ring() {
        Drawable[] d = new Drawable[3];
        int[] col = {Color.BLACK, Color.WHITE, Main.RED};
        for (int i = 0; i < 3; i++) {
            GradientDrawable g = new GradientDrawable();
            g.setColor(Color.TRANSPARENT);
            g.setCornerRadius(px(10 - 2 * i));
            g.setStroke(px(2), col[i]);
            d[i] = g;
        }
        LayerDrawable l = new LayerDrawable(d);
        for (int i = 1; i < 3; i++) l.setLayerInset(i, px(2 * i), px(2 * i), px(2 * i), px(2 * i));
        return l;
    }
}
