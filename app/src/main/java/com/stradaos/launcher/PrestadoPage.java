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
        else if ("escoger".equals(v)) choose(m, false);
        else if ("menus".equals(v)) menus(m);
        else if ("andar".equals(v)) for (int i = 0; i < 3; i++) Prestado.rode(4200, 11 * 60000L, i == 1);
        else if (v.startsWith("fin=")) { if (Prestado.tryPin(m, v.substring(4)) == Prestado.OK) { changed(m); summary(m); } }
        else if (Prestado.start(m, "otra".equals(v) ? null : v, MovilConexion.connected(), false)) changed(m);
        android.util.Log.i("StradaPrestado", "prestado=" + Prestado.on(m) + " nombre=" + Prestado.name(m).length() + " etiqueta=" + Prestado.tag(m).length()
            + " recientes=" + Nav.recents(m).size() + " favoritos=" + Nav.favorites(m).size() + " casa=" + (Nav.savedPlace(m, "nav_home") != null) + " ruta=" + (Nav.active != null)
            + " invitado=" + Prestado.guest(m) + " espera=" + (Prestado.holdMs(m) + 999) / 1000 + " abiertas=" + Dlg.open);
    }

    /** Pide las ventanas que cambian algo y anota cuáles se abrieron: sin prestar, todas; prestado, ninguna. */
    private static void menus(final Main m) {
        String[] name = {"foto", "escoger foto", "app de música", "botón de la barra"};
        Runnable[] open = {new Runnable() { public void run() { m.carPhotoMenu(); } }, new Runnable() { public void run() { m.carPhotoPick(); } },
            new Runnable() { public void run() { m.pickFor("music_app", "Música"); } }, new Runnable() { public void run() { m.dockList.aaDockMenu(0, null); } }};
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < open.length; i++) { int n = Dlg.open; open[i].run(); s.append(i > 0 ? ", " : "").append(name[i]).append(Dlg.open > n ? " abre" : " cerrada"); }
        android.util.Log.i("StradaPrestado", "ventanas: " + s);
    }

    // ── empezar ──

    private static void start(final Main m) {
        Aviso a = new Aviso(m);
        a.say("Presté el carro", ABOUT, true);
        boolean has = Prestado.hasPin(m);
        if (has) a.button("Prestarlo", true, new Runnable() { public void run() { whose(m, false); } });
        a.button(has ? "Cambiar el PIN" : "Escoger el PIN", !has, new Runnable() { public void run() { whose(m, true); } });
        a.button("Ver la lista", false, new Runnable() { public void run() { list(m); } });
        a.button("Cancelar", false, new Runnable() { public void run() { m.showSettings(Main.C_VEHICLE); } });
        page(m, a, 900);
    }

    /** De quién es el celular conectado: StradaCaller esconde los de antes del préstamo. Se pregunta antes del PIN, que es lo último. */
    private static void whose(final Main m, final boolean pin) {
        if (!m.maybePhone()) { next(m, pin, false); return; }
        Aviso a = new Aviso(m);
        a.say("¿El celular conectado es de quien se lleva el carro?", "Con «Sí», esa persona ve en StradaCaller los contactos y las llamadas de ese celular.\n\nSi es el tuyo, o no hay ninguno conectado, toca «No».", true);
        a.button("No", true, new Runnable() { public void run() { next(m, pin, false); } });
        a.button("Sí, es de esa persona", false, new Runnable() { public void run() { next(m, pin, true); } });
        a.button("Volver", false, new Runnable() { public void run() { start(m); } });
        page(m, a, 760);
    }

    private static void next(Main m, boolean pin, boolean guest) { if (pin) choose(m, guest); else go(m, null, guest); }

    private static void list(final Main m) {
        Aviso a = new Aviso(m);
        a.say("Qué se esconde", LIST, true);
        a.button("Volver", true, new Runnable() { public void run() { start(m); } });
        page(m, a, 900);
    }

    /** Primero lo que no cubre: es lo que el dueño no puede dejar de leer. */
    private static final String ABOUT = "No cubre las apps recientes, la barra de Android ni la app de Bluetooth si sale sola en una llamada.\n\nEsconde tus destinos, tu nombre, los papeles, los ajustes y las apps que muestran cosas tuyas.\n\nConecta el otro celular antes de prestar. Termina con un PIN de 4 a 8 números: si lo olvidas, toca borrar los datos de StradaAuto.";
    private static final String LIST = "En StradaAuto: destinos, nombre, etiqueta, papeles y ajustes. La ruta se detiene y no se guarda a dónde vaya quien lo use.\n\nNo se abren desde aquí: contactos, teléfono, mensajes, fotos, videos y archivos de la memoria, correo, calendario, navegador, Google, la tienda de apps, la app de la cámara, StradaOS, los ajustes de Android ni la app de Bluetooth de fábrica.\n\nSiguen: Waze, Maps, la música, la radio y las apps de video. Muestran tu cuenta si la tienen.";

    private static void go(Main m, String pin, boolean guest) {
        if (!Prestado.start(m, pin, MovilConexion.connected(), false, guest)) { m.toast("No se pudo empezar"); return; }
        changed(m);
        m.toast("El carro quedó prestado");
    }

    private static void choose(final Main m, final boolean guest) {
        final String[] first = {null};
        PinPad.ask(m, "PIN para terminar", "Escoge de 4 a 8 números y toca OK", new PinPad.Done() { public String pin(String pin) {
            if (first[0] == null) { first[0] = pin; return I18n.t("Escríbelo otra vez"); }
            if (!first[0].equals(pin)) { first[0] = null; return I18n.t("No coinciden. Escoge de 4 a 8 números y toca OK"); }
            go(m, pin, guest);
            return null;
        } });
    }

    // ── mientras está prestado ──

    /** Prestado, va en lugar de todos los ajustes: así ninguna página muestra lo personal. true si se puso. */
    static boolean instead(final Main m) {
        if (!Prestado.on(m)) return false;
        Aviso a = new Aviso(m);
        a.say("El carro está prestado", "Los ajustes y lo personal del dueño están escondidos. Se quita con su PIN.", true);
        a.button("Volver al inicio", true, new Runnable() { public void run() { m.leaveSettings(); } });
        a.button("Terminar con el PIN", false, new Runnable() { public void run() { finish(m); } });
        page(m, a, 660);
        return true;
    }

    /** Un aviso solo en la pantalla, en el lugar de los ajustes. */
    private static void page(Main m, Aviso a, int wide) { page(m, a, wide, Main.C_VEHICLE); }

    /** cat: la página de Ajustes a la que pertenece. */
    static void page(Main m, Aviso a, int wide, int cat) {
        if (m.settingsView != null) m.leaveSettings();
        m.settingsView = new FrameLayout(m);
        m.settingsView.setBackgroundColor(Main.BG);
        m.settingsView.setClickable(true);
        m.settingsCat = cat;
        m.board.setVisibility(View.INVISIBLE);
        a.in(m.settingsView, wide);
        m.rootBox().addView(m.settingsView, new FrameLayout.LayoutParams(-1, -1));
    }

    /** Empezó o terminó: fuera lo que estaba a la vista, y el inicio se arma de nuevo. */
    static void changed(Main m) {
        if (Prestado.on(m)) Dlg.closeAll();          // lo pudo pedir el celular con el buscador o un menú a la vista
        else if (Prestado.unsaved()) m.toast("Terminó, pero no se pudo guardar. Si al encender sigue prestado, escribe el PIN otra vez");
        if (m.settingsView != null) m.leaveSettings();
        m.leaveDrawer();
        m.endRoute();
        CarTrip.reset(m.prefs);
        MovilDestino.cancel();
        MovilReunion.set(m, false, "", "");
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
            if (w != null) watch(m);
            return w != null ? w : I18n.t("Ese no es");
        } });
    }

    /** Mientras haya que esperar, se guarda cada 15 s cuánto falta: si se apaga la unidad, no empieza de nuevo. */
    static void watch(final Main m) {
        if (watching || !Prestado.on(m) || Prestado.holdMs(m) <= 0) return;
        watching = true;
        m.h.postDelayed(new Runnable() { public void run() { watching = false; watch(m); } }, 15000);
    }

    private static boolean watching;

    /** StradaAuto vuelve a estar a la vista: el resumen que falte, si el préstamo lo terminó el celular. */
    static void back(final Main m) {
        Prestado.unsaved();
        m.h.postDelayed(new Runnable() { public void run() { if (!m.isFinishing() && m.hasWindowFocus() && !Prestado.on(m)) summary(m); } }, 1500);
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
