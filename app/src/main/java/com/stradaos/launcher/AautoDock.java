package com.stradaos.launcher;

import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/** Fork: la barra de apps del tema Aauto: la hora, la fecha, el estado, los botones de la persona, el del mapa y los tres fijos de abajo. Parte del tema de vickoc911 (PR #142). */
final class AautoDock {
    private final Main m;

    final BarraQuieta quieta;

    AautoDock(Main m) { this.m = m; quieta = new BarraQuieta(m); }

    /** Fork: el botón del mapa, en la barra: va y vuelve entre nuestro mapa y Waze o Maps; sostenido, se elige cuál. */
    ImageView aaMapIv;
    TextView aaMapTv;
    FrameLayout aaMapHit;
    LinearLayout aaRailList;
    TextView aaRailClock;   // la hora de la barra de apps

    private FrameLayout aaMapTile;
    private int aaMapPx;

    private FrameLayout aaMapBtn(float size) {
        FrameLayout f = aaMapHit = new FrameLayout(m);
        aaMapTile = new FrameLayout(m);
        aaMapPx = (int) (size * m.s);
        aaMapIv = new ImageView(m);
        aaMapIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        aaMapTile.addView(aaMapIv, BarraColor.center(aaMapPx));
        aaMapTv = m.dockLabels ? m.tv("", RailNames.SIZE, Main.SOFT, true) : null;
        RailNames.put(f, aaMapTile, aaMapPx, aaMapTv);
        f.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (m.winReady()) m.winToggle(); else m.winPick(); } });
        f.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { m.winPick(); return true; } });
        aaMapLook(m.winReady() && m.winWant);
        answers(f, m.s);
        return f;
    }

    /** Muestra a dónde lleva: el mapa de StradaOS o el ícono de la otra app. */
    void aaMapLook(boolean on) {
        if (aaMapIv == null) return;
        Drawable app = on || !m.winReady() ? null : m.winIcon();
        if (app != null) { aaMapIv.clearColorFilter(); aaMapIv.setImageDrawable(app); }
        else { aaMapIv.setImageBitmap(m.asset("ic/map.png")); aaMapIv.setColorFilter(0xFFFFFFFF); }
        aaMapTile.setBackground(app != null ? null : BarraColor.circle(BarraColor.of("mapa")));
        aaMapIv.setLayoutParams(BarraColor.center(app != null ? aaMapPx : (int) (aaMapPx * BarraColor.GLYPH)));   // el ícono de la app va entero, sin disco
        aaMapHit.setContentDescription(app != null ? m.winLabel() : I18n.t("Mapa de StradaAuto"));
        if (aaMapTv != null) aaRailName(aaMapTv, app != null ? RailNames.app(m.winLabel()) : I18n.t("Mapa"));
    }

    private void aaRailName(TextView t, String name) { RailNames.fit(t, name, RailNames.SIZE * m.s * Main.FONT, (m.aautoLayout.aaRailW - 2) * m.s); }

    /** Todo el botón se aclara apenas se toca, sin animación: se nota que el toque llegó. */
    static void answers(View b, float s) {
        android.graphics.drawable.StateListDrawable d = new android.graphics.drawable.StateListDrawable();
        GradientDrawable on = new GradientDrawable();
        on.setColor(Main.LIGHT ? 0x33000000 : 0x40FFFFFF);
        on.setCornerRadius(12 * s);
        d.addState(new int[]{android.R.attr.state_pressed}, on);
        b.setBackground(d);
    }

    /** Wi-Fi y Bluetooth, en la barra o en la fila de arriba (buildAautoTop, sin barra). Un poco más juntos: la celda de statusIcon mide 36dp con icono de 20dp. */
    void status(LinearLayout row) {
        m.wifiIc = m.statusIcon(row, "wifi", new Runnable() { public void run() { m.toggleWifi(); } },
            new Runnable() { public void run() { m.openSettingsPage(Settings.ACTION_WIFI_SETTINGS, new Runnable() { public void run() { m.openSystemSettings(); } }); } });
        m.btIc = m.statusIcon(row, "bluetooth", new Runnable() { public void run() { m.toggleBt(); } },
            new Runnable() { public void run() {
                if (m.clwBt) m.openSlot(1);
                else m.openSettingsPage(Settings.ACTION_BLUETOOTH_SETTINGS, new Runnable() { public void run() { m.openSlot(1); } });
            } });
        View btBox = (View) m.btIc.getParent();
        LinearLayout.LayoutParams btp = (LinearLayout.LayoutParams) btBox.getLayoutParams();
        btp.leftMargin = -(int) (5 * m.s);
        btBox.setLayoutParams(btp);
    }

    /** Uno de los tres botones que siempre están, con su nombre; se toca en todo el espacio. */
    private void fixed(LinearLayout to, String id, float size, float high, String name, String desc, View.OnClickListener tap) {
        FrameLayout b = new FrameLayout(m);
        TextView t = m.tv("", RailNames.SIZE, Main.SOFT, true);
        t.setSingleLine(true);
        aaRailName(t, I18n.t(name));
        RailNames.put(b, BarraColor.disc(m, id, size), (int) (size * m.s), t);
        b.setContentDescription(I18n.t(desc));
        answers(b, m.s);
        b.setOnClickListener(tap);
        to.addView(b, new LinearLayout.LayoutParams(-1, (int) (high * m.s)));
    }

    /**
     * Barra de apps de Aauto: rail lateral (izquierda por defecto; Ajustes → Barra de apps → «Lado de la barra
     * lateral» la mueve). Arriba, como Android Auto: la fecha (día en letras y debajo día / mes) y, en una línea,
     * Wi-Fi y Bluetooth. Debajo, centrados todos juntos (pedido del dueño, 1 ene. 2027): los botones de la
     * persona (dock_icon_size, dock_style), el del mapa, los ajustes de Strada, los de Android y el cajón de apps.
     */
    void buildAautoDock() {
        aaMapIv = null;
        aaMapTv = null;
        aaRailList = null;
        m.botonCelular.forget();
        float rw = m.aautoLayout.aaRailW;
        float x = m.aautoLayout.aaRailX;
        float y = m.aautoLayout.aaRailY;
        AautoCard.aautoCard(m, x, m.aautoLayout.aaRailTop, rw, m.aautoLayout.aaRailEnd - m.aautoLayout.aaRailTop);
        final float dateY = m.aautoLayout.aaMapCard ? m.aautoLayout.aaRailTop + 7 : y + 38;   // lo primero dentro de la tarjeta; sin la app del mapa, la hora también va adentro

        // ── 1. ARRIBA: Hora (estilo Android Auto), fecha en 2 líneas e iconos de estado ──
        // fork: un texto normal que pone updateClock (TextClock es de Android 4.2 y no seguía el ajuste de 12 o 24 horas)
        TextView clock = aaRailClock = m.tv("", 20, Main.TEXT, true);
        clock.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        clock.setGravity(Gravity.CENTER);
        clock.setSingleLine(true);
        m.barWatch.born(clock);
        m.place(m.board, clock, x, m.aautoLayout.aaMapCard ? Math.min(y + 8, Math.max(0, m.aautoLayout.aaRailTop - 28)) : y + 8, rw, 28);   // con la tarjeta a la altura del mapa, encima de ella

        m.dateTv = m.tv("", 11.5f, Main.SOFT, true);
        m.dateTv.setSingleLine(false);
        m.dateTv.setMaxLines(2);
        m.dateTv.setEllipsize(null);
        m.dateTv.setGravity(Gravity.CENTER);
        m.dateTv.setLineSpacing(0f, 1.05f);

        m.dateTv.addTextChangedListener(new android.text.TextWatcher() {
            private boolean selfChange = false;
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable e) {
                if (selfChange) return;
                String raw = e.toString().trim();
                if (raw.contains("/")) {
                    String[] parts = raw.split("/");
                    String left = parts[0].trim();
                    String right = parts[1].trim();
                    String[] dw = left.split("\\s+");
                    if (dw.length >= 2) {
                        String dayName = dw[0];
                        String dayNum = dw[1];
                        dayName = dayName.substring(0, 1).toUpperCase() + dayName.substring(1);
                        if (right.length() > 3) right = right.substring(0, 3);
                        selfChange = true;
                        e.replace(0, e.length(), dayName + "\n" + dayNum + " " + right);
                        selfChange = false;
                    }
                }
            }
        });
        m.place(m.board, m.dateTv, x, dateY, rw, 34);

        float topBound = dateY + 38;
        if (m.prefs.getBoolean("status_icons", true)) {
            LinearLayout sr = new LinearLayout(m);
            sr.setGravity(Gravity.CENTER);
            sr.setBaselineAligned(false);
            status(sr);
            // la fila entera, un toque a la derecha
            View wxBox = (View) m.wifiIc.getParent();
            LinearLayout.LayoutParams wxp = (LinearLayout.LayoutParams) wxBox.getLayoutParams();
            wxp.leftMargin = (int) (6 * m.s);
            wxBox.setLayoutParams(wxp);
            m.place(m.board, sr, x, dateY + 36, rw, 26);
            topBound = dateY + 66;
        } else {
            m.wifiIc = null;
            m.btIc = null;
        }

        // ── Cálculo global de tamaño según configuración (dock_icon_size) ──
        // fork: «Apps» y «Ajustes» ya tienen su botón fijo abajo; los de la barra no se repiten (si la persona puso otra app, sí va)
        final List<Integer> slots = new ArrayList<Integer>();
        final List<String[]> dock = m.dockList.aaDock();
        for (int i = 0; i < dock.size(); i++) if (m.dockList.aaDockOk(dock.get(i))) slots.add(i);
        if (MapWin.possible() && !m.vertical && m.prefs.getBoolean("aa_map_btn", true)) slots.add(Math.min(2, slots.size()), -1);   // el botón del mapa (antes flotaba sobre la carátula)
        final int n = slots.size();
        boolean phone = false;
        for (int i : slots) if (i >= 0 && BotonCelular.ID.equals(dock.get(i)[0])) phone = true;
        int isz = m.prefs.getInt("dock_icon_size", 1);
        float ik = isz == 0 ? 0.86f : isz == 2 ? 1.12f : 1f;
        final boolean appStyle = "apps".equals(m.prefs.getString("dock_style", "circle"));

        // Un solo tamaño para todos: el que deja caber los de la lista y los tres fijos sin deslizar, contando siempre el del celular, para
        // que conectarlo no cambie el tamaño de los demás. Si ni apretados caben, la lista se desliza y los fijos quedan abajo
        final float cap = RailNames.cap(Main.FONT);       // el nombre bajo los tres botones fijos
        final float end = m.aautoLayout.aaMapCard ? m.aautoLayout.aaRailEnd - 2 : m.aautoLayout.aaRailEnd;
        final float nameH = m.dockLabels ? cap : 0;    // y bajo los demás, si están puestos en Ajustes
        final float two = phone ? nameH : 0;           // «Android Auto» va en dos renglones
        final int all = n + 3;
        final float each = (end - topBound - two - cap * 3 - nameH * n) / all, want = Math.min(50 * ik, rw - 8), least = Math.min(want, m.dockLabels ? 33 : 38);
        float gap = 6.5f, tsz = Math.min(want, each - gap);
        if (tsz < 44) { gap = 3; tsz = Math.min(44, Math.min(want, each - gap)); }
        final boolean fits = tsz >= least;
        if (!fits) { gap = 8; tsz = Math.min(want, 40); }
        else gap = Math.min(10, each - tsz);
        final float item = tsz + nameH + gap, setH = tsz + cap + gap;

        LinearLayout list = aaRailList = new LinearLayout(m), last = list;
        list.setOrientation(LinearLayout.VERTICAL);
        list.setGravity(Gravity.CENTER);
        for (int i = 0; i < n; i++) {
            final int idx = slots.get(i);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, (int) (item * m.s));
            if (idx < 0) { list.addView(aaMapBtn(tsz), lp); continue; }
            if (BotonCelular.ID.equals(dock.get(idx)[0])) {
                View c = m.botonCelular.build(tsz, lp.height, (int) (two * m.s));
                c.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { m.dockList.aaDockMenu(idx, null); return true; } });
                list.addView(c);
            } else list.addView(own(dock.get(idx), idx, tsz, appStyle), lp);
        }
        if (fits) m.place(m.board, list, x, topBound, rw, end - topBound);
        else {
            last = new LinearLayout(m);
            last.setOrientation(LinearLayout.VERTICAL);
            m.place(m.board, last, x, end - setH * 3, rw, setH * 3);
            android.widget.ScrollView sc = new android.widget.ScrollView(m);
            sc.setVerticalScrollBarEnabled(false);
            sc.setVerticalFadingEdgeEnabled(true);   // se desvanece en el borde: se nota que hay más
            sc.setFadingEdgeLength((int) (24 * m.s));
            sc.addView(list, new FrameLayout.LayoutParams(-1, -2));
            m.place(m.board, sc, x, topBound, rw, Math.max(0, end - setH * 3 - topBound));
        }
        // fork: antes un solo engranaje abría unos ajustes con un toque y los otros sostenido, y eso no se adivina (27 dic. 2026). Se
        // distinguen por color, dibujo y nombre, que en estos tres va siempre
        fixed(last, "strada", tsz, setH, "Strada", "Ajustes de Strada", new View.OnClickListener() { public void onClick(View v) { m.openSettings(); } });
        fixed(last, "settings", tsz, setH, "Android", "Ajustes de Android", new View.OnClickListener() { public void onClick(View v) { m.openSlot(4); } });
        fixed(last, "apps", tsz, setH, "Apps", "Apps", new View.OnClickListener() { public void onClick(View v) { m.openDrawer(); } });
    }

    /** Un botón que puso la persona: una app, con su ícono, o una función, con su disco de color. */
    private View own(final String[] slot, final int idx, float size, boolean appStyle) {
        String t = slot[0], id = t.substring(t.indexOf(':') + 1);
        Drawable appIc = t.startsWith("app:") ? m.appIcon(id) : appStyle ? m.fnAppIcon(id) : null;
        View inner;
        if (appIc != null) {
            ImageView iv = new ImageView(m);
            iv.setImageDrawable(appIc);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            inner = iv;
        } else inner = BarraColor.disc(m, id, size);
        FrameLayout b = new FrameLayout(m);
        TextView nm = m.dockLabels ? m.tv("", RailNames.SIZE, Main.SOFT, true) : null;
        if (nm != null) aaRailName(nm, RailNames.of(slot[0], slot[1], m.dockList.aaDockName(slot)));
        RailNames.put(b, inner, (int) (size * m.s), nm);
        b.setContentDescription(m.dockList.aaDockName(slot));
        answers(b, m.s);
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { m.runTarget(slot[0], m.dockList.aaDockName(slot)); } });
        b.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { m.dockList.aaDockMenu(idx, null); return true; } });
        return b;
    }

    /** Pruebas: a qué altura de la pantalla está el centro de cada botón, en orden, y el aire que queda arriba y abajo de la lista. */
    String where() {
        if (aaRailList == null) return "";
        StringBuilder t = new StringBuilder(" botones=");
        View first = null, end = null;
        int[] p = new int[2];
        for (int i = 0; i < aaRailList.getChildCount(); i++) {
            View c = aaRailList.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE) continue;
            c.getLocationOnScreen(p);
            t.append(first == null ? "" : ",").append(p[1] + c.getHeight() / 2);
            if (first == null) first = c;
            end = c;
        }
        return first == null ? "" : t + " aire=" + first.getTop() + "," + (aaRailList.getHeight() - end.getBottom());
    }

    /** La hora de la barra. */
    void aaClock(boolean h24, Date now) {
        // Aauto: sin «A. M. / P. M.», como en Android Auto
        if (aaRailClock != null) {
            String rc = I18n.sdf(h24 ? "HH:mm" : "h:mm").format(now);
            // que quepa siempre en la barra: con 24 horas y letra grande salía «18:…»
            float full = 20 * m.s, room = m.aautoLayout.aaRailW * m.s - 4 * m.s;
            aaRailClock.setPadding(0, 0, 0, 0);
            aaRailClock.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, full);
            float wide = aaRailClock.getPaint().measureText(rc);
            if (wide > room && room > 0) aaRailClock.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, full * room / wide * 0.98f);
            aaRailClock.setText(rc);
        }
    }

    /**
     * Fila mínima de arriba, solo cuando toca: sin barra lateral (hora, fecha, cajón de apps, estado y Ajustes)
     * o con barra pero sin la tarjeta de música (solo la hora: el estado y la fecha ya van en el rail). Con barra
     * y música no hay fila: la hora va sobre la carátula (buildAautoMedia).
     */
    LinearLayout buildAautoTop() {
        LinearLayout row = new LinearLayout(m);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBaselineAligned(false);
        m.timeTv = m.tv("", m.vertical ? 20 : 17, Main.TEXT, true);
        row.addView(m.timeTv);
        if (m.noDock) {
            m.dateTv = m.tv("", 12, Main.MUTED, false);
            m.dateTv.setPadding((int) (10 * m.s), 0, 0, 0);
            row.addView(m.dateTv);
            row.addView(new View(m), new LinearLayout.LayoutParams(0, 1, 1f));
            // Sin barra lateral: el cajón se abre desde aquí y el estado (Wi-Fi y Bluetooth) vuelve a la fila
            FrameLayout apps = m.strokeBtn(Faro.I_APPS, 34, 18, Aauto.tile(Main.LIGHT));
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams((int) (34 * m.s), (int) (34 * m.s));
            alp.leftMargin = (int) (10 * m.s);
            row.addView(apps, alp);
            apps.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { m.openDrawer(); } });
            if (m.prefs.getBoolean("status_icons", true)) status(row);
            FrameLayout gear = m.circleIcon("settings", 34, 18, 0);
            GradientDrawable gd = m.round(Aauto.tile(Main.LIGHT), 17);
            gd.setStroke(Math.max(1, (int) m.s), Aauto.glassEdge(Main.LIGHT));
            gear.setBackground(gd);
            LinearLayout.LayoutParams glp = new LinearLayout.LayoutParams((int) (34 * m.s), (int) (34 * m.s));
            glp.leftMargin = (int) (10 * m.s);
            row.addView(gear, glp);
            gear.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { m.openSettings(); } });
        }
        m.place(m.board, row, m.aautoLayout.aaTopX, m.aautoLayout.aaTopY, m.aautoLayout.aaTopW, AautoLayout.cbTopH);
        return row;
    }
}
