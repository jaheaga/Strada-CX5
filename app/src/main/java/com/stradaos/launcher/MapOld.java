package com.stradaos.launcher;

import android.content.DialogInterface;
import android.content.Intent;
import android.provider.Settings;

/** Fork: al cambiar la app del mapa, qué hacer con la que queda abierta por detrás. */
final class MapOld {
    private MapOld() { }

    /** Fork: Android no deja cerrar otra app; la anterior puede seguir hablando por detrás. Se ofrece ir a cerrarla. */
    static void winOld(final Main m, final String old) {
        String n;
        try { n = m.getPackageManager().getApplicationLabel(m.getPackageManager().getApplicationInfo(old, 0)).toString(); } catch (Throwable e) { return; }
        new TB(m, Main.dlg()).setTitle(I18n.t("¿Cerrar {}?").replace("{}", n))
            .setMessage(I18n.t("Sigue abierta por detrás y puede dar avisos de voz. Para cerrarla, toca «Forzar detención» en la pantalla que se abre."))
            .setPositiveButton("Ir a cerrarla", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                // la app nueva espera a que vuelva: si no, se abriría encima de los ajustes de Android
                if (m.winWant) { m.winWant = false; m.winBack = true; }
                try {
                    m.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + old)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                } catch (Throwable e) { if (m.winBack) { m.winBack = false; m.winWant = true; } m.openSystemSettings(); }
            }})
            .setNegativeButton("Dejarla", null).show();
    }
}
