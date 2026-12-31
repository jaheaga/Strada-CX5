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

    AautoDock(Main m) { this.m = m; }

    /** Fork: el botón del mapa, en la barra: va y vuelve entre nuestro mapa y Waze o Maps; sostenido, se elige cuál. */
    ImageView aaMapIv;
    TextView aaMapTv;
    FrameLayout aaMapHit;
    LinearLayout aaRailList;
    TextView aaRailClock;   // la hora de la barra de apps

    private FrameLayout aaMapBtn(float size) {
        FrameLayout f = aaMapHit = new FrameLayout(m), tile = new FrameLayout(m);
        tile.setBackground(circle(size));
        aaMapIv = new ImageView(m);
        aaMapIv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams ip = new FrameLayout.LayoutParams((int) (size * 0.72f * m.s), (int) (size * 0.72f * m.s));
        ip.gravity = Gravity.CENTER;
        tile.addView(aaMapIv, ip);
        aaMapTv = m.dockLabels ? m.tv("", RailNames.SIZE, Main.SOFT, true) : null;
        RailNames.put(f, tile, (int) (size * m.s), aaMapTv);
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
        else { aaMapIv.setImageBitmap(m.asset("ic/map.png")); aaMapIv.setColorFilter(Faro.pillIcon(Main.LIGHT)); }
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

    /** El círculo de los botones de la barra, con su borde. */
    private GradientDrawable circle(float size) {
        GradientDrawable d = m.round(Aauto.soft(Main.LIGHT), size / 2f);
        d.setStroke(Math.max(1, (int) m.s), Aauto.glassEdge(Main.LIGHT));
        return d;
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

    /** Un botón fijo de abajo con su nombre; se toca en todo el espacio. */
    private View aaSetBtn(View icon, float size, String name, String desc, float x, float y, float w, float hh) {
        LinearLayout b = new LinearLayout(m);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.addView(icon, new LinearLayout.LayoutParams((int) (size * m.s), (int) (size * m.s)));
        TextView t = m.tv(name, RailNames.SIZE, Main.SOFT, true);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        aaRailName(t, I18n.t(name));
        b.addView(t, new LinearLayout.LayoutParams(-1, -2));
        b.setContentDescription(I18n.t(desc));
        m.place(m.board, b, x, y, w, hh);
        answers(b, m.s);
        return b;
    }

    /**
     * Barra de apps de Aauto: rail lateral (izquierda por defecto; Ajustes → Barra de apps → «Lado de la barra
     * lateral» la mueve). Arriba, como Android Auto: la fecha (día en letras y debajo día / mes) y, en una línea,
     * Wi-Fi y Bluetooth. Abajo: los ajustes de Strada, los de Android y el cajón de apps. Entre medias, los botones de la barra de
     * siempre (dock_count, dock_icon_size, dock_style).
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

        // Un solo tamaño para todos: el que deja caber los de la lista y los tres fijos sin deslizar. Si ni apretados caben, la lista se desliza.
        final float cap = RailNames.cap(Main.FONT);       // el nombre bajo los tres botones fijos
        final float end = m.aautoLayout.aaMapCard ? m.aautoLayout.aaRailEnd - 2 : m.aautoLayout.aaRailEnd, slim = Math.min(rw, Main.RAIL * 0.6f);   // la tarjeta más ancha da aire, no íconos más grandes
        final float nameH = m.dockLabels ? cap : 0;    // y bajo los demás, si están puestos en Ajustes
        final float two = phone ? nameH : 0;           // «Android Auto» va en dos renglones
        final float space = end - topBound - two, want = Math.min((slim - 12) * ik, slim - 6), least = Math.min(want, m.dockLabels ? 33 : 38);
        float gap = 10, air = m.dockLabels ? 4 : 10;
        float tsz = (space - cap * 3 - gap * 2 - 12 - n * (nameH + air)) / (n + 3);
        if (tsz < 40) { gap = 4; air = m.dockLabels ? 1 : 10; tsz = (space - cap * 3 - gap * 2 - 12 - n * (nameH + air)) / (n + 3); }
        if (tsz < least) { gap = 10; air = 10; tsz = 40; }
        tsz = Math.min(tsz, want);

        // ── 2. ABAJO: ajustes de Strada, ajustes de Android y cajón de apps respetando el tamaño (tsz / ik) ──
        // fork: antes un solo engranaje abría unos con un toque y los otros sostenido, y eso no se adivina (27 dic. 2026). Se distinguen
        // por color, forma y nombre: el logo de Strada, cuadrado, y el engranaje de siempre para Android. El nombre de estos tres va siempre.
        final float btnSz = tsz;
        final float bottomBound = end - (btnSz * 3 + cap * 3 + gap * 2 + 12), availH = Math.max(0, bottomBound - topBound);
        final float item = Math.max(tsz + nameH + air, Math.min(m.dockLabels ? tsz + nameH + 10 : 66, (availH - two) / Math.max(1, n)));

        float setH = btnSz + cap + gap, setY = bottomBound + 4 - gap / 2;
        ImageView strada = new ImageView(m);
        strada.setImageBitmap(m.asset("logo.png"));
        int edge = (int) (btnSz * 0.06f * m.s);   // el cuadrado pesa más que el círculo: un poco más chico se ven iguales
        strada.setPadding(edge, edge, edge, edge);
        aaSetBtn(strada, btnSz, "Strada", "Ajustes de Strada", x, setY, rw, setH).setOnClickListener(new View.OnClickListener() { public void onClick(View v) { m.openSettings(); } });
        FrameLayout gear = m.circleIcon("settings", btnSz, btnSz * 0.72f, 0);
        gear.setBackground(circle(btnSz));
        aaSetBtn(gear, btnSz, "Android", "Ajustes de Android", x, setY + setH, rw, setH).setOnClickListener(new View.OnClickListener() { public void onClick(View v) { m.openSlot(4); } });

        FrameLayout apps = m.circleIcon("apps", btnSz, btnSz * 0.82f, 0);
        apps.setBackground(circle(btnSz));
        aaSetBtn(apps, btnSz, "Apps", "Apps", x, setY + setH * 2, rw, setH).setOnClickListener(new View.OnClickListener() { public void onClick(View v) { m.openDrawer(); } });

        // ── 3. CENTRO: Botones de apps respetando el mismo tamaño (tsz) ──
        if (n <= 0) return;

        LinearLayout list = aaRailList = new LinearLayout(m);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setGravity(Gravity.CENTER);

        for (int i = 0; i < n; i++) {
            final int idx = slots.get(i);
            if (idx < 0) { list.addView(aaMapBtn(tsz), new LinearLayout.LayoutParams((int) (rw * m.s), (int) (item * m.s))); continue; }
            final String[] slot = dock.get(idx);
            String t = slot[0];
            if (BotonCelular.ID.equals(t)) {
                View c = m.botonCelular.build(tsz, circle(tsz));
                c.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { if (!m.celularBt.here()) return false; m.dockList.aaDockMenu(idx, null); return true; } });
                list.addView(c, new LinearLayout.LayoutParams((int) (rw * m.s), (int) ((item + two) * m.s)));
                continue;
            }
            Drawable appIc = t.startsWith("app:") ? m.appIcon(t.substring(4)) : appStyle ? m.fnAppIcon(t.substring(3)) : null;
            FrameLayout b = new FrameLayout(m);
            View inner;
            if (appIc != null) {
                ImageView iv = new ImageView(m);
                iv.setImageDrawable(appIc);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                inner = iv;
            } else {
                String id = t.substring(t.indexOf(':') + 1);
                FrameLayout tile = new FrameLayout(m);
                // fork: el mismo círculo y el mismo tamaño de ícono que el engranaje de abajo
                tile.setBackground(circle(tsz));
                View g;
                float gs;
                if ("apps".equals(id)) {
                    g = new Faro.Icon(m, Faro.I_APPS, Faro.pillIcon(Main.LIGHT));
                    gs = tsz * 0.72f;
                } else {
                    ImageView iv = m.icon(m.dockFn(id)[2], tsz * 0.72f);
                    iv.setColorFilter(Faro.pillIcon(Main.LIGHT));
                    g = iv;
                    gs = tsz * 0.72f;
                }
                FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams((int) (gs * m.s), (int) (gs * m.s));
                glp.gravity = Gravity.CENTER;
                tile.addView(g, glp);
                inner = tile;
            }
            TextView nm = m.dockLabels ? m.tv("", RailNames.SIZE, Main.SOFT, true) : null;
            if (nm != null) aaRailName(nm, RailNames.of(slot[0], slot[1], m.dockList.aaDockName(slot)));
            RailNames.put(b, inner, (int) (tsz * m.s), nm);
            b.setContentDescription(m.dockList.aaDockName(slot));
            answers(b, m.s);
            list.addView(b, new LinearLayout.LayoutParams((int) (rw * m.s), (int) (item * m.s)));
            b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { m.runTarget(slot[0], m.dockList.aaDockName(slot)); } });
            b.setOnLongClickListener(new View.OnLongClickListener() { public boolean onLongClick(View v) { m.dockList.aaDockMenu(idx, null); return true; } });
        }

        float listH = item * n + two;
        float startY = topBound + Math.max(0, (availH - listH) / 2f);
        if (listH <= availH + 0.5f) { m.place(m.board, list, x, startY, rw, listH); return; }
        android.widget.ScrollView sc = new android.widget.ScrollView(m);
        sc.setVerticalScrollBarEnabled(false);
        sc.setVerticalFadingEdgeEnabled(true);   // se desvanece en el borde: se nota que hay más
        sc.setFadingEdgeLength((int) (24 * m.s));
        sc.addView(list, new FrameLayout.LayoutParams(-1, (int) (listH * m.s)));
        m.place(m.board, sc, x, topBound, rw, availH);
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
