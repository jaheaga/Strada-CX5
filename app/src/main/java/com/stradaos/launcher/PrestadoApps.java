package com.stradaos.launcher;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.net.Uri;

import java.util.Arrays;

/**
 * Fork: qué apps no abre StradaAuto con el carro prestado, porque muestran cosas del dueño. Toda la lista está aquí. Solo deja de
 * abrirlas: no las cierra, no las detiene ni las cambia. La de Bluetooth de fábrica sigue trabajando por detrás, que de ella dependen
 * las llamadas y la música. Lo que se abra por otro lado (la barra de Android, recientes, una llamada que la saque) no pasa por aquí.
 */
final class PrestadoApps {
    private PrestadoApps() { }

    static final String SAY = "Oculto mientras el carro está prestado";

    /** Por su nombre: las de la unidad Topway y StradaOS, que tiene sus propios datos; la de Bluetooth guarda contactos y llamadas,
     *  y la de VIOFO, los videos grabados. */
    private static final String[] HIDDEN = {Tw.PKG, "com.tw.twfileexplore", "com.stradaos.launcher", "com.android.documentsui", "com.google.android.documentsui",
        "com.google.android.apps.photos", "com.google.android.apps.nbu.files", "com.google.android.gm", "com.google.android.contacts", "com.google.android.dialer",
        "com.google.android.apps.messaging", "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
        "com.viofo.viofo", "com.google.android.googlequicksearchbox", "com.android.vending", "com.google.android.calendar", "com.android.settings"};

    /** Estas siguen aunque también sepan marcar o abrir una página: StradaCaller esconde lo suyo. Además, los mapas y la música de Main. */
    private static final String[] STAY = {"com.topwayllamadas.app", "com.topwayllamadas.app.debug"};

    /** Por lo que hacen, para las demás unidades: contactos, teléfono, mensajes, fotos, archivos, correo, navegador, calendario, tienda, búsquedas y ajustes de Android. */
    private static final String[] ROLES = {"android.intent.category.APP_CONTACTS", "android.intent.category.APP_MESSAGING", "android.intent.category.APP_GALLERY",
        "android.intent.category.APP_EMAIL", "android.intent.category.APP_BROWSER", "android.intent.category.APP_FILES",
        "android.intent.category.APP_CALENDAR", "android.intent.category.APP_MARKET"};
    private static final String[][] DOES = {{Intent.ACTION_DIAL, "tel:"}, {Intent.ACTION_SENDTO, "smsto:"}, {Intent.ACTION_SENDTO, "mailto:"}, {Intent.ACTION_VIEW, "http://example.com"},
        {Intent.ACTION_WEB_SEARCH, ""},
        {android.provider.Settings.ACTION_SETTINGS, ""}};   // desde los ajustes de Android, Apps › Abrir llega a todas las demás

    static boolean hidden(Context c, String pkg) { return pkg != null && Prestado.on(c) && personal(c, pkg); }

    private static boolean personal(Context c, String pkg) {
        if (pkg.equals(c.getPackageName()) || in(STAY, pkg) || in(Main.NAV_PKGS, pkg) || in(Main.MUSIC_PKGS, pkg)) return false;
        if (in(HIDDEN, pkg)) return true;
        for (String r : ROLES) if (handles(c, new Intent(Intent.ACTION_MAIN).addCategory(r), pkg)) return true;
        for (String[] d : DOES) if (handles(c, d[1].length() == 0 ? new Intent(d[0]) : new Intent(d[0], Uri.parse(d[1])), pkg)) return true;
        return false;
    }

    private static boolean in(String[] l, String pkg) { return Arrays.asList(l).contains(pkg); }

    private static boolean handles(Context c, Intent i, String pkg) {
        try { return !c.getPackageManager().queryIntentActivities(i.setPackage(pkg), 0).isEmpty(); } catch (RuntimeException e) { return false; }
    }

    /** true si no se abre; ya lo dijo. Por aquí pasa todo lo que se abre desde el inicio: cajón, barra, tarjetas, ventanas y perilla. */
    static boolean stops(Main m, Intent i) {
        if (i == null || !Prestado.on(m)) return false;
        String pkg = target(m, i);
        if (pkg == null) return false;
        m.toast(SAY);
        android.util.Log.i("StradaPrestado", "no se abre " + pkg);
        return true;
    }

    /** La app escondida a la que iría, o null. Sin decir cuál, Android puede preguntar entre varias: basta que una sea de estas. */
    private static String target(Main m, Intent i) {
        ComponentName n = i.getComponent();
        String pkg = n != null ? n.getPackageName() : i.getPackage();
        if (pkg != null) return hidden(m, pkg) ? pkg : null;
        try { for (ResolveInfo r : m.getPackageManager().queryIntentActivities(i, 0)) if (hidden(m, r.activityInfo.packageName)) return r.activityInfo.packageName; }
        catch (RuntimeException ignored) { }
        return null;
    }
}
