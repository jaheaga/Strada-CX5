package com.stradaos.launcher;

import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Fork: un botón de la barra de Aauto que dice «Android Auto» o «CarPlay» según el celular conectado (ver CelularBt), y los dos si no se sabe
 * cuál es: no se pregunta (pedido del dueño, 30 dic. 2026). Sin celular, el puesto queda vacío y los demás botones no se mueven. Nunca
 * abre nada solo: solo con el toque.
 */
final class BotonCelular {
    static final String ID = "fn:celular", NAME = "Android Auto o CarPlay";
    private static final String ZLINK = "com.zjinnova.zlink", MOVED = "aa_celular_puesto", RADIO = "com.navimods.radio";

    private final Main m;
    private FrameLayout slot;
    private ImageView pic;
    private TextView label;

    BotonCelular(Main m) { this.m = m; }

    /** Está en la barra que se ve: al cambiar de tema, la barra vieja queda suelta. */
    boolean placed() {
        Object v = slot;
        while (v instanceof View && v != m.board) v = ((View) v).getParent();
        return v != null && v == m.board;
    }

    /** Está en la barra, o tomará el puesto de NavRadio+ cuando se sepa que la unidad contesta. */
    boolean wanted() { return placed() || canTake(); }

    /** La barra se va a armar otra vez. */
    void forget() { slot = null; pic = null; label = null; }

    /** El puesto, con el alto de siempre: dos renglones de nombre aunque el de ahora use uno, para que nada se mueva. */
    View build(float size, Drawable circle) {
        FrameLayout tile = new FrameLayout(m);
        slot = new FrameLayout(m);
        tile.setBackground(circle);
        pic = new ImageView(m);
        pic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        pic.setColorFilter(Faro.pillIcon(Main.LIGHT));
        int px = (int) (size * 0.72f * m.s);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px, px);
        lp.gravity = Gravity.CENTER;
        tile.addView(pic, lp);
        label = m.dockLabels ? m.tv("", RailNames.SIZE, Main.SOFT, true) : null;
        RailNames.put(slot, tile, (int) (size * m.s), label);
        if (label != null) { label.setSingleLine(false); label.setLines(2); label.setEllipsize(null); label.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP); }
        AautoDock.answers(slot, m.s);
        paint();
        m.celularBt.look();
        return slot;
    }

    private void paint() {
        if (slot == null) return;
        int k = m.celularBt.kind();
        boolean on = m.celularBt.here();
        slot.getChildAt(0).setVisibility(on ? View.VISIBLE : View.INVISIBLE);
        slot.setOnClickListener(!on ? null : new View.OnClickListener() { public void onClick(View v) { open(); } });
        slot.setClickable(on);
        slot.setContentDescription(on ? k == CelularTipo.IPHONE ? "CarPlay" : k == CelularTipo.ANDROID ? "Android Auto" : I18n.t(NAME) : null);
        if (!on) { if (m.perilla != null) m.perilla.gone(slot); return; }
        pic.setImageBitmap(m.asset(k == CelularTipo.IPHONE ? "ic/play_circle.png" : k == CelularTipo.ANDROID ? "ic/navigation.png" : "ic/phone_android.png"));
        if (label != null) name(k == CelularTipo.IPHONE ? "CarPlay" : k == CelularTipo.ANDROID ? "Android\nAuto" : "Android /\nCarPlay");
    }

    /** Con letra grande el renglón más largo no cabría y se llevaría el de abajo: se achica lo justo. */
    private void name(String t) {
        float full = RailNames.SIZE * m.s * Main.FONT, room = (m.aautoLayout.aaRailW - 2) * m.s, wide = 0;
        label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, full);
        for (String l : t.split("\n")) wide = Math.max(wide, label.getPaint().measureText(l));
        if (wide > room) label.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, full * room / wide * 0.98f);
        label.setText(t);
    }

    private void open() {
        int k = m.celularBt.kind();
        boolean iphone = k == CelularTipo.IPHONE;
        // la app que la persona haya escogido manda; si no, ZLINK, la que trae la unidad, sin preguntar entre las demás
        boolean own = k != CelularTipo.UNKNOWN && m.prefs.contains(iphone ? "carplay" : "aa") || !iphone && m.prefs.contains("conn_app");
        if (!own && m.has(ZLINK) && m.launchPkg(ZLINK)) return;
        m.runTarget(iphone ? "fn:carplay" : "fn:aa", iphone ? "CarPlay" : "Android Auto");
    }

    /** Se conectó, se fue, cambió o se supo qué es. */
    void changed() { paint(); }

    /** StradaAuto vuelve a estar a la vista. */
    void back() { if (wanted()) m.celularBt.back(); }

    /** Pruebas («celular»): qué dice el botón, dónde está y dónde queda el que sigue. Ni el nombre ni la dirección del celular. */
    void say() {
        String s = "no está en la barra";
        if (placed()) {
            android.view.ViewGroup l = (android.view.ViewGroup) slot.getParent();
            View next = l.getChildAt(l.indexOfChild(slot) + 1);
            int[] p = new int[2], q = new int[2];
            slot.getLocationOnScreen(p);
            if (next != null) next.getLocationOnScreen(q);
            boolean cut = label != null && label.getLayout() != null && (label.getLayout().getLineCount() > 2 || label.getLayout().getHeight() > label.getHeight());
            for (int i = 0; label != null && label.getLayout() != null && i < label.getLayout().getLineCount(); i++) cut |= label.getLayout().getLineWidth(i) > label.getWidth();
            s = "«" + (slot.isClickable() ? slot.getContentDescription() : "") + "» toque=" + (p[0] + slot.getWidth() / 2) + "," + (p[1] + slot.getHeight() / 2) + " sigue=" + q[1] + (cut ? " CORTADO" : "");
        }
        android.util.Log.i("StradaCelular", s);
    }

    // ── Ajustes → Barra de apps ──

    /** Para corregirlo, mientras el celular esté conectado. */
    void row(LinearLayout card, final Runnable after) {
        if (!CelularBt.possible(m) || !inBar(m.dockList.aaDock())) return;
        final CelularBt c = m.celularBt;
        if (!c.here()) { m.row(card, "Celular conectado", "Conecta un celular por Bluetooth para ver si se reconoce", "Ninguno", null); return; }
        m.segmented(card, "Celular conectado", c.chosen() ? "Lo escogiste tú" : c.kind() == CelularTipo.UNKNOWN ? "No se reconoció. Si quieres, escógelo aquí" : "Se reconoció solo. Si no es, cámbialo aquí",
            new String[]{"Android", "iPhone"}, c.kind() - 1, new Main.IntCb() { public void on(int i) {
                c.tell(i == 1 ? CelularTipo.IPHONE : CelularTipo.ANDROID);
                after.run();
            } });
    }

    static boolean inBar(List<String[]> l) { for (String[] b : l) if (ID.equals(b[0])) return true; return false; }

    /** Una sola vez, y solo en Aauto. */
    private boolean canTake() {
        return !m.prefs.contains(MOVED) && m.premium && Prem.aauto() && CelularBt.possible(m) && m.has(ZLINK) && m.has(RADIO);
    }

    /**
     * Toma el puesto de NavRadio+ en la barra (pedido del dueño, 30 dic. 2026), y solo cuando la unidad ya dijo qué celular hay: si no
     * contesta, NavRadio+ se queda. La radio sigue en su tarjeta y la app no se toca.
     */
    void takePlace() {
        if (!canTake() || Prestado.on(m) || !m.resumed || m.settingsView != null) return;
        List<String[]> l = m.dockList.aaDock();
        m.prefs.edit().putBoolean(MOVED, true).apply();
        for (int i = 0; i < l.size() && !inBar(l); i++) if (l.get(i)[0].startsWith("app:" + RADIO)) {
            l.set(i, new String[]{ID, "", l.get(i)[0]});
            m.dockList.aaDockSave(l, null);
        }
    }
}
