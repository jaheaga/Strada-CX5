package com.stradaos.launcher;

import android.content.DialogInterface;

import java.util.ArrayList;
import java.util.List;

/**
 * Fork: los botones de la barra de Aauto, que tiene su propia lista: se agregan, se quitan y se ordenan. Los demás temas usan los
 * lugares numerados de StradaOS. La barra la dibuja AautoDock.
 */
final class DockList {
    private final Main m;

    DockList(Main m) { this.m = m; }

    static final int AA_DOCK_MAX = 12;

    /** Cada botón: {destino, nombre propio o ""}. Sin lista guardada: Radio, Bluetooth y lo que la persona ya hubiera puesto. */
    List<String[]> aaDock() {
        List<String[]> l = new ArrayList<String[]>();
        String j = m.prefs.getString("aa_dock", null);
        if (j != null) try {
            org.json.JSONArray a = new org.json.JSONArray(j);
            for (int i = 0; i < a.length() && l.size() < AA_DOCK_MAX; i++) {
                String t = a.getJSONArray(i).getString(0);
                if (BotonCelular.ID.equals(a.getJSONArray(i).optString(2))) l.add(new String[]{BotonCelular.ID, "", t});
                else if (t.startsWith("fn:") || t.startsWith("app:")) l.add(new String[]{t, a.getJSONArray(i).optString(1, "")});
            }
            return l;
        } catch (Throwable e) { l.clear(); }
        for (int i = 0; i < m.dockCount; i++) {
            String t = m.dockTarget(i);
            if ("fn:apps".equals(t) || "fn:settings".equals(t)) continue;   // ya tienen su botón fijo
            if (m.prefs.contains("dock_" + i) || "fn:radio".equals(t) || "fn:bt".equals(t)) l.add(new String[]{t, m.prefs.getString("dock_" + i + "_name", "").trim()});
        }
        return l;
    }

    /** Su app está instalada. Si falta, el botón no sale, pero sigue en la lista: puede ser solo por un rato. */
    boolean aaDockOk(String[] b) { return BotonCelular.ID.equals(b[0]) ? CelularBt.possible(m) : !b[0].startsWith("app:") || m.compOk(b[0].substring(4)); }

    void aaDockSave(List<String[]> l, Runnable after) {
        org.json.JSONArray a = new org.json.JSONArray();
        for (String[] b : l) {
            // el del celular va con lo que había en su puesto por delante: una versión que no lo conoce muestra eso, y no un botón que no abre
            if (BotonCelular.ID.equals(b[0])) b = new String[]{b.length > 2 ? b[2] : "fn:aa", "", BotonCelular.ID};
            a.put(new org.json.JSONArray(java.util.Arrays.asList(b)));
        }
        m.prefs.edit().putString("aa_dock", a.toString()).apply();
        m.dockChanged(after);
    }

    String aaDockName(String[] b) {
        if (b[1].length() > 0) return b[1];
        if (b[0].startsWith("app:")) return m.labelOf(b[0].substring(4));
        if (BotonCelular.ID.equals(b[0])) return I18n.t(BotonCelular.NAME);
        for (String[] f : aaFnRows()) if (f[0].equals(b[0])) return I18n.t(f[1]);
        return b[0].substring(3);
    }

    /** Las funciones que se pueden poner: todas menos Apps y los ajustes de StradaOS, que ya están fijos abajo. */
    private List<String[]> aaFnRows() {
        List<String[]> l = new ArrayList<String[]>();
        for (String[] f : Main.fnRows()) if (!"fn:apps".equals(f[0]) && !"fn:strada".equals(f[0])) l.add(f);
        if (CelularBt.possible(m) && !BotonCelular.inBar(aaDock())) l.add(new String[]{BotonCelular.ID, BotonCelular.NAME, "phone_android"});
        return l;
    }

    /** at < 0: uno nuevo, al final. */
    void aaDockPick(final int at, final Runnable after) {
        if (at < 0 && aaDock().size() >= AA_DOCK_MAX) { m.toast("Ya no caben más. Quita uno primero"); return; }
        final Main.TargetCb save = new Main.TargetCb() { public void on(String target) {
            List<String[]> l = aaDock();
            String[] b = {target, ""};
            if (at >= 0 && at < l.size()) l.set(at, b); else l.add(b);
            aaDockSave(l, after);
            m.toast("Guardado: " + aaDockName(b));
        }};
        List<String[]> extra = new ArrayList<String[]>();
        extra.add(new String[]{"fns", "★  Funciones de StradaAuto (Música, Navegación, Android Auto…)", "apps"});
        m.pickAppAcc(at < 0 ? "¿Qué abre el botón nuevo?" : "¿Qué abre este botón?", extra, new Main.TargetCb() { public void on(String target) {
            if ("fns".equals(target)) m.pickApp("Función del botón", aaFnRows(), null, false, save); else save.on(target);
        }});
    }

    void aaDockMenu(final int at, final Runnable after) {
        final List<String[]> l = aaDock();
        if (at < 0 || at >= l.size()) return;
        new TB(m, Main.dlg())
            .setTitle(aaDockName(l.get(at)))
            .setItems(new String[]{"Cambiar app o función", "Cambiar el nombre", "Mover arriba", "Mover abajo", "Quitar de la barra", "Agregar otro botón"},
                new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                    final List<String[]> l = aaDock();   // pudo cambiar con el menú abierto (BotonCelular.takePlace)
                    if (at >= l.size()) return;
                    if (w == 0) aaDockPick(at, after);
                    else if (w == 1 && BotonCelular.ID.equals(l.get(at)[0])) m.toast("Su nombre cambia con el celular conectado");
                    else if (w == 1) m.askText("Nombre del botón", aaDockName(l.get(at)), new Main.TextCb() { public void on(String v) {
                        l.get(at)[1] = v == null ? "" : v.trim();
                        aaDockSave(l, after);
                    }});
                    else if (w == 2 || w == 3) {
                        int to = at + (w == 2 ? -1 : 1);
                        if (to < 0 || to >= l.size()) { m.toast(w == 2 ? "Ya es el primero" : "Ya es el último"); return; }
                        java.util.Collections.swap(l, at, to);
                        aaDockSave(l, after);
                    } else if (w == 4) {
                        l.remove(at);
                        aaDockSave(l, after);
                        m.toast("Quitado. Para poner otro: Ajustes, Barra de apps");
                    } else aaDockPick(-1, after);
                }})
            .setNegativeButton("Cerrar", null)
            .show();
    }
}
