package com.stradaos.launcher;

import android.content.DialogInterface;
import android.content.Intent;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Fork: dónde guardar la copia hecha a mano. Primero lo que sigue ahí al desinstalar; si una memoria no lo cumple, lo dice antes de escogerla. */
final class CopiaDonde {
    private CopiaDonde() { }

    static void ask(final Main m, final Intent doc) {
        new Thread(new Runnable() { public void run() {        // una USB puede tardar en contestar
            final List<File> roots = new ArrayList<File>();
            final List<String> items = new ArrayList<String>();
            if (doc != null) { roots.add(null); items.add(I18n.t("Elegir otra carpeta…") + "\n" + I18n.t("Por ejemplo, en una USB. Sigue ahí si desinstalas StradaAuto")); }
            for (File u : Backup.removable(m)) {
                roots.add(u);
                items.add(I18n.t("Memoria USB") + "  ·  " + u.getName() + "\n" + (stays(u) ? u.getAbsolutePath() : I18n.t("Se puede borrar si desinstalas StradaAuto")));
            }
            final File own = Backup.primary();
            final boolean stays = stays(own);
            roots.add(own);
            items.add(I18n.t("Memoria de la pantalla") + "\n" + (stays ? new File(own, "StradaOS").getAbsolutePath() : I18n.t("Se borra si desinstalas StradaAuto")));
            m.h.post(new Runnable() { public void run() {
                if (m.isFinishing() || Prestado.on(m)) return;
                if (items.size() == 1 && stays) { m.backupWrite(own); return; }
                new TB(m, Main.dlg()).raw().wide()
                    .setTitle(I18n.t("¿Dónde guardar la copia?"))
                    .setItems(items.toArray(new String[0]), new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                        if (roots.get(w) != null) m.backupWrite(roots.get(w));
                        else try { m.startActivityForResult(doc, Main.REQ_BACKUP_CREATE); } catch (Throwable e) { m.toast("No se pudo abrir el selector de archivos"); }
                    } })
                    .setNegativeButton(I18n.t("Cancelar"), null)
                    .show();
            } });
        } }, "dónde guardar").start();
    }

    /** ¿Deja escribir en la carpeta a la vista? Si no, la copia iría a la carpeta propia de la app, que Android borra al desinstalar. */
    private static boolean stays(File root) {
        File d = new File(root, "StradaOS"), t = new File(d, ".prueba-" + System.nanoTime());
        boolean was = d.isDirectory();
        try {
            if (!was && !d.mkdirs()) return false;
            return t.createNewFile();
        } catch (Exception e) { return false; }
        finally { t.delete(); if (!was) d.delete(); }
    }
}
