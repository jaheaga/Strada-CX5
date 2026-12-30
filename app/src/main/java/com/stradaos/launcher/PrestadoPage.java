package com.stradaos.launcher;

import android.content.DialogInterface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.Date;

/** Fork: lo que se ve de «Presté el carro»: su fila en Ajustes, la pantalla que los reemplaza mientras está prestado y el resumen al terminar. */
final class PrestadoPage {
    private PrestadoPage() { }

    static void row(final Main m, LinearLayout body) {
        LinearLayout c = m.section(body, "Prestar el carro");
        m.row(c, "Presté el carro", "Esconde tus destinos, tu nombre, los papeles y los ajustes hasta que escribas tu PIN", null, new Runnable() { public void run() { start(m); } });
    }

    /** Prestado no se guardan lugares; true si se dijo que no. */
    static boolean noSave(Main m) {
        if (Prestado.on(m)) m.toast("Con el carro prestado no se guardan lugares");
        return Prestado.on();
    }

    /** Solo la versión de pruebas: prestado:1234 empieza, prestado:fin=1234 prueba el PIN, prestado:fila abre la ventana de empezar. */
    static void test(Main m, String v) {
        if ("fila".equals(v)) start(m);
        else if ("pin".equals(v)) finish(m);
        else if ("escoger".equals(v)) choose(m);
        else if ("andar".equals(v)) for (int i = 0; i < 3; i++) Prestado.rode(4200, 11 * 60000L, i == 1);
        else if (v.startsWith("fin=")) { if (Prestado.tryPin(m, v.substring(4)) == Prestado.OK) { m.lentChanged(); summary(m); } }
        else if (Prestado.start(m, v)) m.lentChanged();
        android.util.Log.i("StradaPrestado", "prestado=" + Prestado.on(m) + " nombre=" + Prestado.name(m.prefs).length() + " etiqueta=" + Prestado.tag(m.prefs).length()
            + " recientes=" + Nav.recents(m).size() + " favoritos=" + Nav.favorites(m).size() + " casa=" + (Nav.savedPlace(m, "nav_home") != null) + " ruta=" + (Nav.active != null)
            + " espera=" + (Prestado.holdMs(m) + 999) / 1000);
    }

    // ── empezar ──

    private static void start(final Main m) {
        new TB(m, Main.dlg()).setTitle("Presté el carro")
            .setMessage("Se esconden tus destinos, tu nombre, la etiqueta, los papeles y los ajustes de StradaAuto. Se detiene la ruta y no se guarda a dónde vaya quien lo use.\n\nWaze, la música y las demás apps no cambian: si tienen tu cuenta, se siguen viendo.\n\nTermina con un PIN que escoges ahora. Si lo olvidas, solo se quita borrando los datos de StradaAuto.")
            .setPositiveButton("Escoger el PIN", new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) { choose(m); } })
            .setNegativeButton("Cancelar", null).show();
    }

    private static void choose(final Main m) {
        final String[] first = {null};
        PinPad.ask(m, "PIN para terminar", "Escoge cuatro números", new PinPad.Done() { public String pin(String pin) {
            if (first[0] == null) { first[0] = pin; return I18n.t("Escríbelo otra vez"); }
            if (!first[0].equals(pin)) { first[0] = null; return I18n.t("No coinciden. Escoge cuatro números"); }
            if (!Prestado.start(m, pin)) { m.toast("No se pudo empezar"); return null; }
            m.lentChanged();
            m.toast("El carro quedó prestado");
            return null;
        } });
    }

    // ── mientras está prestado ──

    /** Va en lugar de todos los ajustes, así ninguna página muestra lo personal. */
    static void draw(final Main m, FrameLayout page) {
        LinearLayout box = new LinearLayout(m);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(m, 34), px(m, 30), px(m, 34), px(m, 30));
        box.setBackground(m.round(Main.CARD, 28));
        TextView t = m.tv("El carro está prestado", 26, Main.TEXT, true);
        t.setSingleLine(false);
        box.addView(t);
        final boolean phone = Prestado.byPhone(m);
        TextView s = m.tv(phone ? "Los ajustes y lo personal del dueño están escondidos. Se quita desde su celular."
            : "Los ajustes y lo personal del dueño están escondidos. Se quita con su PIN.", 16, Main.SOFT, false);
        s.setSingleLine(false);
        s.setLineSpacing(0, 1.2f);
        s.setPadding(0, px(m, 12), 0, px(m, 24));
        box.addView(s);
        button(m, box, "Volver al inicio", true, new Runnable() { public void run() { m.showSettings(0); } });
        if (!phone) button(m, box, "Terminar con el PIN", false, new Runnable() { public void run() { finish(m); } });
        ScrollView sv = new ScrollView(m);
        sv.setVerticalScrollBarEnabled(false);
        sv.addView(box);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(px(m, 560), -2);
        lp.gravity = Gravity.CENTER;
        page.addView(sv, lp);
    }

    private static void button(Main m, LinearLayout box, String name, boolean main, final Runnable run) {
        TextView b = m.tv(name, 17, main ? 0xFFFFFFFF : Main.TEXT, true);
        b.setGravity(Gravity.CENTER);
        b.setBackground(m.round(main ? Main.RED : Main.BTN, 16));
        b.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { run.run(); } });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, px(m, 56));
        lp.topMargin = px(m, 10);
        box.addView(b, lp);
    }

    private static int px(Main m, float v) { return (int) (v * m.s); }

    // ── terminar ──

    private static void finish(final Main m) {
        String wait = hold(m);
        PinPad.ask(m, "PIN del dueño", wait != null ? wait : I18n.t("Escribe los cuatro números"), new PinPad.Done() { public String pin(String pin) {
            int r = Prestado.tryPin(m, pin);
            if (r == Prestado.OK) { m.lentChanged(); summary(m); return null; }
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
