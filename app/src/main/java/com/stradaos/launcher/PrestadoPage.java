package com.stradaos.launcher;

import android.content.DialogInterface;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.text.DateFormat;
import java.util.Date;
import java.util.List;

/** Fork: lo que se ve de «Presté el carro»: su fila en Ajustes, la pantalla que los reemplaza mientras está prestado y el resumen al terminar. */
final class PrestadoPage {
    private PrestadoPage() { }

    static void row(final Main m, LinearLayout body) {
        LinearLayout c = m.section(body, "Prestar el carro");
        m.row(c, "Presté el carro", "Esconde tus destinos, tu nombre, los papeles y los ajustes hasta que escribas tu PIN", null, new Runnable() { public void run() { start(m); } });
    }

    /** El menú de un lugar: prestado, solo «Ir ahora» y «Añadir como parada», que son los dos primeros. */
    static String[] places(Main m, String[] items) { return Prestado.on(m) ? java.util.Arrays.copyOf(items, 2) : items; }

    /** Lo mismo en el menú de la ruta: sin lo que guarda lugares. */
    static void route(Main m, List<String> labels, List<Runnable> actions) {
        if (!Prestado.on(m)) return;
        for (String s : new String[]{"Añadir a favoritos", "Quitar de favoritos", "Guardar como Casa", "Guardar como Trabajo"}) {
            int i = labels.indexOf(I18n.t(s));
            if (i >= 0) { labels.remove(i); actions.remove(i); }
        }
    }

    /** Solo la versión de pruebas: prestado:1234 empieza, prestado:otra empieza con el PIN guardado, prestado:fin=1234 prueba el PIN, prestado:fila abre la ventana de empezar. */
    static void test(Main m, String v) {
        if ("fila".equals(v)) start(m);
        else if ("pin".equals(v)) finish(m);
        else if ("escoger".equals(v)) choose(m);
        else if ("andar".equals(v)) for (int i = 0; i < 3; i++) Prestado.rode(4200, 11 * 60000L, i == 1);
        else if (v.startsWith("fin=")) { if (Prestado.tryPin(m, v.substring(4)) == Prestado.OK) { changed(m); summary(m); } }
        else if (Prestado.start(m, "otra".equals(v) ? null : v, MovilConexion.connected(), false)) changed(m);
        android.util.Log.i("StradaPrestado", "prestado=" + Prestado.on(m) + " nombre=" + Prestado.name(m).length() + " etiqueta=" + Prestado.tag(m).length()
            + " recientes=" + Nav.recents(m).size() + " favoritos=" + Nav.favorites(m).size() + " casa=" + (Nav.savedPlace(m, "nav_home") != null) + " ruta=" + (Nav.active != null)
            + " espera=" + (Prestado.holdMs(m) + 999) / 1000);
    }

    // ── empezar ──

    private static void start(final Main m) {
        boolean has = Prestado.hasPin(m);
        TB b = new TB(m, Main.dlg());
        b.setTitle("Presté el carro").setMessage(ABOUT).setNegativeButton("Cancelar", null);
        DialogInterface.OnClickListener other = new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) { choose(m); } };
        if (has) b.setPositiveButton("Prestarlo", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) { go(m, null); } }).setNeutralButton("Cambiar el PIN", other);
        else b.setPositiveButton("Escoger el PIN", other);
        b.show();
    }

    private static final String ABOUT = "Se esconden tus destinos, tu nombre, la etiqueta, los papeles y los ajustes de StradaAuto. Se detiene la ruta y no se guarda a dónde vaya quien lo use.\n\nStradaAuto tampoco abre contactos, teléfono, mensajes, fotos, archivos, correo, calendario, navegador, Google, la tienda de apps, la app de la cámara, StradaOS ni la app de Bluetooth de fábrica. Waze, Maps, la música, la radio y el video siguen: muestran tu cuenta si la tienen.\n\nNo cubre lo que se abra por fuera de StradaAuto: los ajustes de Android, las apps recientes, o la app de Bluetooth si sale sola en una llamada.\n\nTermina con un PIN de 4 a 8 números. Si lo olvidas, solo se quita borrando los datos de StradaAuto.";

    private static void go(Main m, String pin) {
        if (!Prestado.start(m, pin, MovilConexion.connected(), false)) { m.toast("No se pudo empezar"); return; }
        changed(m);
        m.toast("El carro quedó prestado");
    }

    private static void choose(final Main m) {
        final String[] first = {null};
        PinPad.ask(m, "PIN para terminar", "Escoge de 4 a 8 números y toca OK", new PinPad.Done() { public String pin(String pin) {
            if (first[0] == null) { first[0] = pin; return I18n.t("Escríbelo otra vez"); }
            if (!first[0].equals(pin)) { first[0] = null; return I18n.t("No coinciden. Escoge de 4 a 8 números y toca OK"); }
            go(m, pin);
            return null;
        } });
    }

    // ── mientras está prestado ──

    /** Prestado, va en lugar de todos los ajustes: así ninguna página muestra lo personal. true si se puso. */
    static boolean instead(final Main m) {
        if (!Prestado.on(m)) return false;
        if (m.settingsView != null) m.leaveSettings();
        m.settingsView = new FrameLayout(m);
        m.settingsView.setBackgroundColor(Main.BG);
        m.settingsView.setClickable(true);
        m.settingsCat = Main.C_VEHICLE;
        m.board.setVisibility(View.INVISIBLE);
        Aviso a = new Aviso(m);
        a.say("El carro está prestado", "Los ajustes y lo personal del dueño están escondidos. Se quita con su PIN.", true);
        a.button("Volver al inicio", true, new Runnable() { public void run() { m.leaveSettings(); } });
        a.button("Terminar con el PIN", false, new Runnable() { public void run() { finish(m); } });
        a.in(m.settingsView);
        m.rootBox().addView(m.settingsView, new FrameLayout.LayoutParams(-1, -1));
        return true;
    }

    /** Empezó o terminó: fuera lo que estaba a la vista, y el inicio se arma de nuevo. */
    static void changed(Main m) {
        if (m.settingsView != null) m.leaveSettings();
        m.leaveDrawer();
        m.endRoute();
        CarTrip.reset(m.prefs);
        MovilViajes.cut();
        m.carLinks.estado.again();
        m.rebuild();
    }

    // ── terminar ──

    private static void finish(final Main m) {
        String wait = hold(m);
        PinPad.ask(m, "PIN del dueño", wait != null ? wait : I18n.t("Escríbelo y toca OK"), new PinPad.Done() { public String pin(String pin) {
            int r = Prestado.tryPin(m, pin);
            if (r == Prestado.OK) { changed(m); summary(m); return null; }
            String w = hold(m);
            return w != null ? w : I18n.t("Ese no es");
        } });
    }

    private static String hold(Main m) {
        long ms = Prestado.holdMs(m);
        return ms <= 0 ? null : I18n.t("Demasiados intentos. Prueba otra vez en {} min").replace("{}", String.valueOf((ms + 59999) / 60000));
    }

    /** Al terminar, y también al volver al inicio si lo terminó el celular. */
    static void summary(Main m) {
        Prestado.Summary s = Prestado.takeSummary(m);
        if (s != null) new TB(m, Main.dlg()).raw().setTitle(I18n.t("Mientras estuvo prestado")).setMessage(text(m, s)).setPositiveButton(I18n.t("Listo"), null).show();
    }

    static String text(Main m, Prestado.Summary s) {
        String when = s.from > 0 && s.to > s.from ? date(s.from) + " – " + date(s.to) + "\n\n" : "";   // con la fecha de la pantalla cambiada no se inventa
        if (s.trips == 0) return when + I18n.t("No se registró ningún recorrido.");
        long min = s.ms / 60000;
        return when + I18n.t("Recorrido") + ": " + String.format(I18n.loc, "%.1f", m.toUnit(s.km)) + " " + m.unit()
            + "\n" + I18n.t("Andando") + ": " + (min >= 60 ? min / 60 + " h " + min % 60 + " min" : min + " min")
            + "\n" + I18n.t("Viajes") + ": " + s.trips;
    }

    private static String date(long t) { return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, I18n.loc).format(new Date(t)); }
}
