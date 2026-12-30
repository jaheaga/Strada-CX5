package com.stradaos.launcher;

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.List;

/** Fork: borrar las copias de antes, que llevan todo a la vista. Solo las que la persona marca, y después de decir que sí. */
final class CopiaLimpia {
    private final Main m;
    private final List<Backup.Info> marked = new ArrayList<Backup.Info>();

    CopiaLimpia(Main m) { this.m = m; }

    /** Las de antes, y solo esas: ni las automáticas nuevas ni las completas. */
    static List<Backup.Info> old(android.content.Context c) {
        List<Backup.Info> l = new ArrayList<Backup.Info>();
        for (Backup.Info i : Backup.find(c)) if (i.kind.length() == 0 && i.settings > 0) l.add(i);
        return l;
    }

    void open() {
        m.toast("Buscando copias…");
        new Thread(new Runnable() { public void run() {
            final List<Backup.Info> l = old(m);
            m.h.post(new Runnable() { public void run() {
                if (m.isFinishing() || m.settingsView == null || Prestado.on(m)) return;
                if (l.isEmpty()) m.toast("No se encontró ninguna"); else show(l);
            } });
        } }, "copias viejas").start();
    }

    private void show(final List<Backup.Info> l) {
        final Aviso a = new Aviso(m);
        a.say("Copias viejas sin protección", "Cualquiera que abra estos archivos ve tu nombre y tus lugares. Marca las que quieras borrar.", true);
        final LinearLayout list = new LinearLayout(m);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(0, 0, 0, a.px(16));
        a.more(list);
        final TextView[] del = new TextView[1];
        for (final Backup.Info i : l) {
            if (list.getChildCount() > 0) { View d = new View(m); d.setBackgroundColor(Main.BTN); list.addView(d, new LinearLayout.LayoutParams(-1, Math.max(1, a.px(1)))); }
            final LinearLayout r = new LinearLayout(m);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setMinimumHeight(a.px(66));
            final TextView box = a.text("✓", 19, 0xFFFFFFFF, true);
            box.setGravity(Gravity.CENTER);
            r.addView(box, new LinearLayout.LayoutParams(a.px(34), a.px(34)));
            LinearLayout c = new LinearLayout(m);
            c.setOrientation(LinearLayout.VERTICAL);
            c.setPadding(a.px(18), 0, 0, 0);
            c.addView(a.text(name(i), 16, Main.TEXT, true));
            c.addView(a.text(where(i.file), 14, Main.MUTED, false));
            r.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
            final Runnable paint = new Runnable() { public void run() {
                boolean on = marked.contains(i);
                GradientDrawable g = m.round(on ? Contrast.accentFill() : 0, 8);
                if (!on) g.setStroke(Math.max(2, a.px(1.6f)), Main.LIGHT ? 0xFF8A93A1 : 0xFF6A7180);
                box.setBackground(g);
                box.setTextColor(on ? 0xFFFFFFFF : 0);
                r.setContentDescription(name(i) + ". " + where(i.file) + ": " + I18n.t(on ? "marcada" : "sin marcar"));
                if (del[0] != null) { del[0].setText(count("Borrar", "Borrar 1 copia", "Borrar {} copias")); del[0].setAlpha(marked.isEmpty() ? 0.45f : 1); }
            } };
            r.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (!marked.remove(i)) marked.add(i); paint.run(); } });
            paint.run();
            list.addView(r, new LinearLayout.LayoutParams(-1, -2));
        }
        del[0] = a.button("Borrar", true, new Runnable() { public void run() { if (marked.isEmpty()) m.toast("Marca primero cuáles"); else sure(); } });
        del[0].setAlpha(0.45f);
        a.button("Volver sin borrar", false, new Runnable() { public void run() { m.showSettings(Main.C_SYS); } });
        PrestadoPage.page(m, a, CopiaPage.WIDE, Main.C_SYS);
    }

    private String count(String none, String one, String many) {
        int n = marked.size();
        return n == 0 ? I18n.t(none) : n == 1 ? I18n.t(one) : I18n.t(many).replace("{}", String.valueOf(n));
    }

    private static String name(Backup.Info i) { return CopiaPage.when(i.created) + (Backup.AUTO.equals(i.file.getName()) ? " (" + I18n.t("automática") + ")" : ""); }

    private String where(File f) {
        String dir = f.getParent(), root = Backup.primary().getAbsolutePath();
        boolean screen = dir.equals(root) || dir.startsWith(root + "/");
        if (!screen) for (File u : Backup.removable(m)) if ((dir + "/").startsWith(u.getAbsolutePath() + "/")) root = u.getAbsolutePath();
        String in = dir.startsWith(root) ? dir.substring(root.length()) : dir;
        while (in.startsWith("/")) in = in.substring(1);
        String s = I18n.t(screen ? "En la pantalla" : "En la memoria USB");
        return in.length() == 0 ? s : s + ", " + I18n.t("carpeta") + " " + in;
    }

    /** «Sí» queda al otro lado de donde estaba «Borrar»: un doble toque cae en «No». */
    private void sure() {
        Aviso a = new Aviso(m);
        StringBuilder b = new StringBuilder();
        for (Backup.Info i : marked) b.append(name(i)).append(". ").append(where(i.file)).append('\n');
        a.say(count("", "¿Borrar 1 copia?", "¿Borrar {} copias?"), b + "\n" + I18n.t("No se pueden recuperar."), true);
        a.button("No, conservarlas", false, new Runnable() { public void run() { m.showSettings(Main.C_SYS); } });
        a.button("Sí, borrar", true, new Runnable() { public void run() { if (m.carLinks.copia.still()) delete(); } });
        PrestadoPage.page(m, a, CopiaPage.WIDE, Main.C_SYS);
    }

    private void delete() {
        final List<Backup.Info> l = new ArrayList<Backup.Info>(marked);
        marked.clear();
        m.showSettings(Main.C_SYS);
        new Thread(new Runnable() { public void run() {
            int n = 0;
            boolean no = false;
            for (Backup.Info i : l) try {                  // otra vez, por si cambiaron la memoria USB: que siga siendo esa misma
                Backup.Info now = Backup.peek(new String(Backup.readAll(new FileInputStream(i.file)), "UTF-8"));
                if (now == null || now.kind.length() > 0 || now.settings != i.settings || now.created > 0 && now.created != i.created) continue;
                if (i.file.delete()) n++; else no = true;
            } catch (Throwable e) { Guard.log("Borrar copia vieja: " + e); }
            final int gone = n;
            final boolean denied = no && Main.SDK >= 29;
            m.h.post(new Runnable() { public void run() {
                if (m.isFinishing()) return;
                if (gone == l.size()) m.toast(gone == 1 ? "Se borró 1 copia" : I18n.t("Se borraron {} copias").replace("{}", String.valueOf(gone)));
                else new TB(m, Main.dlg()).setTitle("Quedaron copias sin borrar")     // desde Android 10 no deja borrar un archivo que esta instalación no hizo
                    .setMessage(I18n.t("Se borraron {} de {1}. Las demás siguen ahí").replace("{1}", String.valueOf(l.size())).replace("{}", String.valueOf(gone))
                        + "." + (denied ? "\n\n" + I18n.t("Android no deja borrarlas desde aquí. Bórralas con la app de archivos de la pantalla.") : ""))
                    .setPositiveButton("OK", null).show();
                m.carLinks.copia.look();
            } });
        } }, "borrar copias").start();
    }
}
