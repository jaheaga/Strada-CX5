package com.stradaos.launcher;

import android.content.DialogInterface;
import android.os.SystemClock;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Fork: la página de los ajustes propios del carro (seguros, luces, tablero…). Qué se puede cambiar lo dice MazdaOptions y lo pedido lo
 * lleva CarSets; aquí están las filas, la exigencia de carro detenido y la espera de la respuesta.
 */
final class CarSettings {
    private final Main m;

    CarSettings(Main m) { this.m = m; }

    private long carAskedAt = -60000;

    /** Fork: lo que el carro deja configurar. Se marca lo que informa el carro, no lo que se pidió. */
    void catCar(LinearLayout body) {
        if (!CarSets.busy() && SystemClock.elapsedRealtime() - carAskedAt > 30000) {   // recién abierta: que lo diga el carro
            carAskedAt = SystemClock.elapsedRealtime();
            cx5Wait(false);
            m.h.postDelayed(new Runnable() { public void run() { if (m.settingsView != null && m.settingsCat == Main.C_CAR) m.showSettings(Main.C_CAR); } }, 1800);   // 0x0D llega después
        }
        TextView n = m.tv(m.cx5Stopped() ? "El carro tiene que estar detenido para cambiar algo." : "Para cambiar algo, detén el carro.", 13, Main.MUTED, false);
        n.setSingleLine(false);
        n.setPadding((int) (6 * m.s), 0, 0, (int) (4 * m.s));
        body.addView(n);
        for (int g = 0; g < MazdaOptions.GROUPS.length; g++) {
            LinearLayout l = m.section(body, g < MazdaOptions.SAFETY ? MazdaOptions.GROUPS[g] : I18n.t(MazdaOptions.GROUPS[g]) + " · " + I18n.t("solo para ver"));
            for (int k = 0; k < MazdaOptions.size(g); k++) carOption(l, g, k);
        }
        TextView e = m.tv("Las ayudas de manejo no se cambian desde aquí, por seguridad.", 13, Main.MUTED, false);
        e.setSingleLine(false);
        e.setPadding((int) (6 * m.s), 0, 0, 0);
        body.addView(e);
    }

    private void carOption(LinearLayout card, final int g, final int k) {
        final String[] o = MazdaOptions.choices(g, k);
        String title = MazdaOptions.title(g, k), note = CarSets.note(g, k);
        if (o == null) { m.row(card, title, null, MazdaOptions.text(g, k), null); return; }
        int chars = 0;
        for (String x : o) chars += I18n.t(x).length();
        boolean known = MazdaOptions.current(g, k) >= 0 && !MazdaCar.old(MazdaOptions.message(g, k));
        String sub = note != null ? note : !known ? "Sin confirmar" : MazdaOptions.checked(g, k) ? null : "Sin comprobar";
        if (o.length <= 5 && chars <= 24) m.segmented(card, title, sub, o, known ? MazdaOptions.current(g, k) : -1, new Main.IntCb() { public void on(int i) { carSet(g, k, i); } });
        else m.row(card, title, sub, known ? MazdaOptions.choice(g, k) : "—", cx5Pick(g, k));
        // todos del mismo alto, con o sin renglón de abajo: si creciera al salir un aviso, lo demás se correría bajo el dedo
        card.getChildAt(card.getChildCount() - 1).setMinimumHeight((int) (70 * m.s * Main.FONT));
    }

    /** Detenido, que es la única forma de cambiar algo; si no, dice por qué. */
    boolean stopped() {
        if (m.cx5Stopped()) return true;
        m.toast(Float.isNaN(m.currentKmh()) ? "Sin velocidad del GPS: no se puede cambiar" : "Solo con el carro detenido");
        return false;
    }

    void carSet(int g, int k, int value) {
        if (!stopped()) return;
        if (CarSets.busy()) { m.toast("Esperando al carro…"); return; }
        if (!MazdaCar.set(MazdaOptions.code(g, k), value)) { m.toast("No se pudo enviar al carro"); return; }
        CarSets.sent(g, k, value);
        m.showSettings(m.settingsCat);
        cx5Wait(MazdaOptions.message(g, k) == 0x0D);
    }

    private Runnable cx5Pick(final int g, final int k) {
        return new Runnable() { public void run() {
            if (!stopped()) return;
            new TB(m, Main.dlg()).wide().setTitle(MazdaOptions.title(g, k))
                .setSingleChoiceItems(MazdaOptions.choices(g, k), MazdaOptions.current(g, k), new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                    d.dismiss();
                    carSet(g, k, w);
                }})
                .setNegativeButton("Cancelar", null).show();
        }};
    }

    /** Pregunta el estado y repinta con la respuesta del carro (0x0D o 0x09), o a los 3 s si no contestó. */
    private void cx5Wait(boolean from0D) {
        final Runnable paint = new Runnable() { public void run() { if (m.settingsView != null && m.settingsCat == Main.C_CAR) m.showSettings(Main.C_CAR); } };
        if (from0D) MazdaCar.onBose = paint; else MazdaCar.onSettings = paint;
        MazdaCar.askLater();
        m.h.postDelayed(new Runnable() { public void run() {
            boolean mine = MazdaCar.onBose == paint || MazdaCar.onSettings == paint;
            if (MazdaCar.onBose == paint) MazdaCar.onBose = null;
            if (MazdaCar.onSettings == paint) MazdaCar.onSettings = null;
            if (mine || CarSets.pending()) paint.run();
        } }, 3000);
        // la primera respuesta puede traer todavía el valor de antes: se mira otra vez con la siguiente
        m.h.postDelayed(new Runnable() { public void run() { if (CarSets.pending()) paint.run(); } }, 2000);
    }
}
