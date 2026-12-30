package com.stradaos.launcher;

import java.util.Arrays;

/**
 * Fork: con el carro prestado no se abre ninguna ventana de StradaAuto, salvo las de esta lista. Casi todo lo que cambia StradaAuto o los
 * datos del carro (foto, mantenimientos, botones, cajón, apps, copias) pasa por una ventana, y todas se muestran en Dlg.show: por eso se
 * cierra ahí y no menú por menú. Una ventana nueva, o una de StradaOS que cambie de nombre, queda cerrada mientras no se anote aquí.
 * Los avisos de verdad del carro no son ventanas: salen en la tarjeta y por voz, y siguen.
 */
final class PrestadoPuerta {
    private PrestadoPuerta() { }

    /** Clase.método que la muestra: ir a un sitio, la ruta, el clima, el Wi-Fi y el Bluetooth, y conectar el celular. Depende de los nombres: por eso
     *  app/build.gradle no deja compilar con minifyEnabled. */
    private static final String[] OPEN = {"Main.openNavSearch", "Main.showSearchResults", "Main.showRouteChooser", "Main.showIncidentsDialog", "Main.openNavMenu",
        "Main.openPlaceOptions", "Main.askNavHere", "Main.showWeatherDetail", "Main.toggleWifi", "Main.toggleBt",
        "Main.chooseConnection", "Main.openAndroidAuto", "Main.openCarPlay"};

    private static boolean pass;
    private static long touched;

    /** El PIN del dueño se abre siempre y no depende de la lista ni de cómo se llame nada: sin él no habría cómo terminar. */
    static android.app.AlertDialog show(TB b) {
        pass = true;
        try { return b.show(); } finally { pass = false; }
    }

    /** Alguien tocó la pantalla o la perilla. */
    static void touch() { touched = android.os.SystemClock.uptimeMillis(); }

    /** Lo pregunta Dlg antes de mostrarse. true = no se abre. */
    static boolean shuts(android.content.Context c) {
        if (pass || !Prestado.on(c)) return false;
        String who = who(new Throwable().getStackTrace());
        if (in(OPEN, who)) return false;
        android.util.Log.i("StradaPrestado", "ventana cerrada: " + who);
        // si salió sola no se dice nada: puede ir andando
        if (Dlg.open > 0 || android.os.SystemClock.uptimeMillis() - touched < 2000) say(c);
        return true;
    }

    /** Lo mismo para las pocas pantallas de edición que no son ventanas. */
    static boolean stops(Main m) {
        if (!Prestado.on(m)) return false;
        say(m);
        return true;
    }

    private static void say(android.content.Context c) { android.widget.Toast.makeText(c, I18n.t(PrestadoApps.SAY), android.widget.Toast.LENGTH_SHORT).show(); }

    /** Quién la muestra: lo primero que no sea la ventana misma. Un toque dentro de otra ventana es otra clase (Main$12) y no está en la lista. */
    static String who(StackTraceElement[] stack) {
        for (StackTraceElement e : stack) {
            String n = e.getClassName().substring(e.getClassName().lastIndexOf('.') + 1);
            if (!n.equals("PrestadoPuerta") && !n.equals("Dlg") && !n.equals("TB")) return n + "." + e.getMethodName();
        }
        return "";
    }

    static boolean opens(String who) { return in(OPEN, who); }

    private static boolean in(String[] l, String x) { return Arrays.asList(l).contains(x); }
}
