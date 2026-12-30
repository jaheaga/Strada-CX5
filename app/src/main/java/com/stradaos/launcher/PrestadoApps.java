package com.stradaos.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/**
 * Fork: con el carro prestado, StradaAuto no abre las apps que muestran cosas del dueño. Solo deja de abrirlas: no las cierra, no las
 * detiene ni las cambia. La de Bluetooth de fábrica sigue trabajando por detrás, que de ella dependen las llamadas y la música.
 * Lo que se abra por otro lado (ajustes de Android, recientes, una llamada que la saque) no pasa por aquí.
 */
final class PrestadoApps {
    private PrestadoApps() { }

    /** Guarda su propia copia de los contactos y las llamadas del celular. */
    private static final String[] HIDDEN = {Tw.PKG};

    static final String SAY = "Oculto mientras el carro está prestado";

    static boolean hidden(Context c, String pkg) { return pkg != null && java.util.Arrays.asList(HIDDEN).contains(pkg) && Prestado.on(c); }

    /** true si no se abre; ya lo dijo. Por aquí pasa todo lo que se abre desde el inicio: cajón, barra, tarjetas, ventanas y perilla. */
    static boolean stops(Main m, Intent i) {
        if (i == null || !Prestado.on(m)) return false;
        ComponentName n = i.getComponent();
        if (n == null) n = i.resolveActivity(m.getPackageManager());      // sin decir la app: la que Android escogería
        String pkg = n != null ? n.getPackageName() : i.getPackage();
        if (!hidden(m, pkg)) return false;
        m.toast(SAY);
        android.util.Log.i("StradaPrestado", "no se abre " + pkg);
        return true;
    }
}
