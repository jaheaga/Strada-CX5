package com.stradaos.launcher;

import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * Fork: un botón de la barra de Aauto que dice «Android Auto» o «CarPlay» según el celular conectado (ver CelularBt), y los dos si no se sabe
 * cuál es: no se pregunta (pedido del dueño, 30 dic. 2026). Nunca abre nada solo: solo con el toque.
 *
 * Sin celular no está, y los demás quedan centrados (pedido del dueño, 1 ene. 2027). Para que un parpadeo del Bluetooth no los mueva,
 * entra cuando el celular lleva 2 s y sale a los 10 s de haberse ido; y nunca mientras se usa la barra (BarraQuieta).
 */
final class BotonCelular {
    static final String ID = "fn:celular", NAME = "Android Auto o CarPlay";
    private static final String ZLINK = ZlinkDirecto.PKG, MOVED = "aa_celular_puesto", RADIO = "com.navimods.radio";

    private final Main m;
    private static final long ENTER = 2000, LEAVE = 10000, RETRY = 500;

    private final IconoCelular icons;
    private final ZlinkDirecto direct;
    private FrameLayout slot, tile;
    private ImageView pic;
    private TextView label;
    private int tilePx, oneLine, more;   // lado del dibujo, alto del botón con un renglón de nombre y lo que agrega el segundo
    private boolean shown;               // lo que dice la barra, que va detrás de lo que dice CelularBt
    private int kind, nextKind;
    private boolean next;
    private long since;                  // desde cuándo es distinto; 0: es igual

    BotonCelular(Main m) { this.m = m; icons = new IconoCelular(m); direct = new ZlinkDirecto(m); }

    /** Está en la barra que se ve: al cambiar de tema, la barra vieja queda suelta. */
    boolean placed() {
        Object v = slot;
        while (v instanceof View && v != m.board) v = ((View) v).getParent();
        return v != null && v == m.board;
    }

    /** Está en la barra, o tomará el puesto de NavRadio+ cuando se sepa que la unidad contesta. */
    boolean wanted() { return placed() || canTake(); }

    /** La barra se va a armar otra vez. */
    void forget() { slot = null; tile = null; pic = null; label = null; icons.forget(); }

    /** El botón, con su alto puesto; quien arma la barra solo lo agrega. */
    View build(float size, int high, int second) {
        slot = new FrameLayout(m);
        tile = new FrameLayout(m);
        tilePx = (int) (size * m.s);
        oneLine = high;
        more = second;
        pic = new ImageView(m);
        pic.setScaleType(ImageView.ScaleType.FIT_CENTER);
        tile.addView(pic, BarraColor.center(tilePx));
        label = m.dockLabels ? m.tv("", RailNames.SIZE, Main.SOFT, true) : null;
        RailNames.put(slot, tile, tilePx, label);
        if (label != null) { label.setSingleLine(false); label.setEllipsize(null); label.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP); }
        AautoDock.answers(slot, m.s);
        slot.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { open(); } });
        slot.setLayoutParams(new LinearLayout.LayoutParams(-1, high));
        paint();
        m.h.removeCallbacks(tick);
        m.h.post(tick);
        m.celularBt.look();
        return slot;
    }

    private void paint() {
        if (slot == null) return;
        slot.setVisibility(shown ? View.VISIBLE : View.GONE);
        slot.setContentDescription(!shown ? null : kind == CelularTipo.IPHONE ? "CarPlay" : kind == CelularTipo.ANDROID ? "Android Auto" : I18n.t(NAME));
        if (!shown) { if (m.perilla != null) m.perilla.gone(slot); return; }
        android.graphics.Bitmap logo = icons.of(kind, tilePx);
        if (logo != null) { pic.clearColorFilter(); pic.setImageBitmap(logo); }
        else {
            pic.setImageBitmap(m.asset(kind == CelularTipo.IPHONE ? "ic/play_circle.png" : kind == CelularTipo.ANDROID ? "ic/navigation.png" : "ic/phone_android.png"));
            pic.setColorFilter(0xFFFFFFFF);
        }
        tile.setBackground(logo != null ? null : BarraColor.circle(BarraColor.of(kind == CelularTipo.IPHONE ? "carplay" : "celular")));
        pic.setLayoutParams(BarraColor.center(logo != null ? tilePx : (int) (tilePx * BarraColor.GLYPH)));
        boolean one = label == null || kind == CelularTipo.IPHONE;
        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) slot.getLayoutParams();
        lp.height = oneLine + (one ? 0 : more);
        slot.setLayoutParams(lp);
        if (label == null) return;
        label.setLines(one ? 1 : 2);
        name(kind == CelularTipo.IPHONE ? "CarPlay" : kind == CelularTipo.ANDROID ? "Android\nAuto" : "Android /\nCarPlay");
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
        int k = m.celularBt.here() ? m.celularBt.kind() : kind;   // recién se fue y el botón sigue: lo que dice
        boolean iphone = k == CelularTipo.IPHONE;
        // la app que la persona haya escogido manda; si no, ZLINK, la que trae la unidad, sin preguntar entre las demás
        boolean own = k != CelularTipo.UNKNOWN && m.prefs.contains(iphone ? "carplay" : "aa") || !iphone && m.prefs.contains("conn_app");
        if (!own && m.has(ZLINK) && direct.open(k)) return;
        m.runTarget(iphone ? "fn:carplay" : "fn:aa", iphone ? "CarPlay" : "Android Auto");
    }

    /** Se conectó, se fue, cambió o se supo qué es. */
    void changed() { m.h.removeCallbacks(tick); tick.run(); }

    /** Pone en la barra lo que dice CelularBt cuando ya pasó su tiempo y nadie la está usando. Solo corre mientras hay algo pendiente. */
    private final Runnable tick = new Runnable() { public void run() {
        boolean here = m.celularBt.here();
        int k = here ? m.celularBt.kind() : 0;
        if (here == shown && (!here || k == kind)) { since = 0; return; }
        long now = SystemClock.uptimeMillis();
        if (since == 0 || here != next || k != nextKind) { since = now; next = here; nextKind = k; }
        long left = placed() ? left(here, now - since) : 0;   // fuera de la barra no mueve nada
        if (left > 0 || placed() && !m.aautoDock.quieta.canMove()) { m.h.postDelayed(this, left > 0 ? left : RETRY); return; }
        since = 0;
        shown = here;
        if (here) kind = k;
        if (!placed()) return;
        paint();
        m.aautoDock.quieta.moved();
        android.util.Log.i("StradaBarra", shown ? "entra el celular" : "sale el celular");
    } };

    /** Lo que falta para hacerle caso a un cambio que lleva ese tiempo. */
    static long left(boolean here, long lasted) { return Math.max(0, (here ? ENTER : LEAVE) - lasted); }

    /** La actividad se acaba. */
    void stop() { m.h.removeCallbacks(tick); direct.stop(); }

    /** StradaAuto vuelve a estar a la vista. */
    void back() { direct.hidden(false); if (wanted()) m.celularBt.back(); }
    void away() { direct.hidden(true); }
    void covered() { direct.covered(); }
    void home(android.content.Intent i) { if (i != null && i.hasCategory(android.content.Intent.CATEGORY_HOME)) direct.home(); }

    /** Pruebas («boton-celular»): qué dice el botón, de dónde salió su logo y dónde está; después, los demás. Ni el nombre ni la dirección del celular. */
    void say() {
        String s = "no está en la barra";
        if (placed()) {
            int[] p = new int[2];
            slot.getLocationOnScreen(p);
            boolean cut = label != null && label.getLayout() != null && (label.getLayout().getLineCount() > 2 || label.getLayout().getHeight() > label.getHeight());
            for (int i = 0; label != null && label.getLayout() != null && i < label.getLayout().getLineCount(); i++) cut |= label.getLayout().getLineWidth(i) > label.getWidth();
            s = "«" + (shown ? slot.getContentDescription() : "") + "» logo=" + (shown ? icons.from : "") + " toque=" + (p[0] + slot.getWidth() / 2) + "," + (p[1] + slot.getHeight() / 2)
                + " lado=" + tilePx + (shown && cut ? " CORTADO" : "");
        }
        android.util.Log.i("StradaCelular", s + m.aautoDock.where() + " perilla=" + (m.perilla == null ? "" : m.perilla.at()));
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
