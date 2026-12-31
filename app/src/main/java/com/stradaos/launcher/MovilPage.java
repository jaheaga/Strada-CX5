package com.stradaos.launcher;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.DateFormat;
import java.util.Date;

/** Fork: StradaMobile en Ajustes › Conexión: los celulares emparejados y la ventana con el QR. */
final class MovilPage {
    private MovilPage() { }

    static void rows(final Main m, LinearLayout body) {
        LinearLayout c = m.section(body, "StradaMobile");
        if (!Movil.can()) { m.row(c, "No disponible en esta pantalla", "Su Android no trae el cifrado que se necesita. Hace falta Android 5 o más nuevo", null, null); return; }
        Movil.check();
        String now = MovilConexion.connected();
        for (final MovilClaves.Phone f : MovilClaves.all(m))
            m.row(c, name(f), f.id.equals(now) ? "Conectado" : I18n.t("La última vez:") + " " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, I18n.loc).format(new Date(f.last)), I18n.t("Quitar"),
                new Runnable() { public void run() { remove(m, f); } });
        m.row(c, "Agregar un celular", "Muestra un código para leerlo con la app StradaMobile", null, new Runnable() { public void run() { pair(m); } });
        // de último: aparece solo, y arriba correría los botones justo cuando se van a tocar
        if (now == null && MovilConexion.refused && !MovilClaves.all(m).isEmpty())
            m.row(c, "El celular no aceptó esta pantalla", "Abre StradaMobile. Si pide permitir esta red, tócalo. Si pide emparejar otra vez, quita aquí el celular y agrégalo de nuevo", null, null);
    }

    private static String name(MovilClaves.Phone f) { return f.name.length() > 0 ? f.name : I18n.t("Celular"); }

    private static void remove(final Main m, final MovilClaves.Phone f) {
        new TB(m, Main.dlg()).raw().setTitle(name(f)).setMessage(I18n.t("Si lo quitas, ya no podrá conectarse con esta pantalla. Para volver a usarlo hay que leer otro código."))
            .setPositiveButton(I18n.t("Quitar"), new DialogInterface.OnClickListener() { public void onClick(DialogInterface d, int w) {
                if (MovilConexion.delete(m, f.id)) MovilViajes.done(f.id, null);
                else m.toast("No quedó quitado: no se pudo guardar. Prueba otra vez");
                m.showSettings(Main.C_CONN);
            } })
            .setNegativeButton(I18n.t("Cancelar"), null).show();
    }

    // ── el código ──

    static void pair(final Main m) {
        if (Prestado.on(m)) return;
        final MovilClaves.Phone o = MovilClaves.offer();
        MovilConexion.outdated = MovilConexion.knocked = false;
        LinearLayout row = new LinearLayout(m);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int pad = (int) (22 * m.uiScale()), side = (int) (250 * m.uiScale());
        row.setPadding(pad, pad / 2, pad, pad / 2);
        ImageView qr = new ImageView(m);
        Bitmap b = Main.qr(MovilClaves.link(o, m.screenName()), side);
        qr.setImageBitmap(b);
        qr.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qr.setContentDescription(I18n.t("Código para emparejar"));
        row.addView(qr, new LinearLayout.LayoutParams(side, side));
        LinearLayout says = new LinearLayout(m);
        says.setOrientation(LinearLayout.VERTICAL);
        says.setPadding(pad, 0, 0, 0);
        float keep = m.s;
        m.s = m.uiScale();
        final TextView left;
        try {
            line(m, says, "Agregar un celular", 21, Main.TEXT, true);
            line(m, says, "1. Conecta esta pantalla al punto de acceso del celular.", 15, Main.SOFT, false);
            line(m, says, "2. Abre StradaMobile y lee este código.", 15, Main.SOFT, false);
            left = line(m, says, "", 15, Main.TEXT, true);
        } finally { m.s = keep; }
        row.addView(says, new LinearLayout.LayoutParams(0, -2, 1));
        final AlertDialog d = new TB(m, Main.dlg()).wide().setView(row).setNegativeButton("Cancelar", (DialogInterface.OnClickListener) null).show();
        Movil.start(m);
        m.h.post(new Runnable() { private String said = ""; public void run() {
            if (!d.isShowing() || m.isFinishing() || m.isDestroyed()) { withdraw(o); return; }
            if (!Movil.can()) { withdraw(o); d.dismiss(); m.toast("No disponible en esta pantalla"); m.showSettings(Main.C_CONN); return; }
            if (MovilClaves.has(m, o.id)) {
                d.dismiss();
                m.toast("Celular emparejado");
                m.showSettings(Main.C_CONN);
                return;
            }
            long ms = MovilClaves.offered() == o ? MovilClaves.offerLeft() : 0;
            if (ms <= 0) { d.dismiss(); m.toast("El código se venció. Pide otro"); return; }
            String say = MovilConexion.outdated ? "Actualiza StradaMobile en el celular y lee el código otra vez."
                : MovilConexion.knocked ? "Mira el celular: lee el código y, si lo pide, permite esta red." : "";
            if (!say.equals(said)) android.util.Log.i("StradaMovil", "aviso del código: " + (said = say));   // el reloj no deja leer la pantalla en las pruebas
            left.setText((say.length() > 0 ? I18n.t(say) + "\n" : "") + I18n.t("Sirve por {}").replace("{}", ms / 60000 + ":" + (ms / 1000 % 60 < 10 ? "0" : "") + ms / 1000 % 60));
            m.h.postDelayed(this, 500);
        } });
    }

    /** Solo el código de esta ventana: si la pantalla se rehízo, puede haber otro a la vista. */
    private static void withdraw(MovilClaves.Phone o) { if (MovilClaves.offered() == o) MovilClaves.withdraw(); }

    private static TextView line(Main m, LinearLayout to, String t, float size, int color, boolean bold) {
        TextView v = m.tv(t, size, color, bold);
        v.setSingleLine(false);
        v.setLineSpacing(0, 1.15f);
        v.setPadding(0, 0, 0, (int) (12 * m.s));
        to.addView(v);
        return v;
    }

    /** Cambió la conexión: solo se redibuja si es la página que se está viendo. */
    static void changed(Main m) { if (m.settingsView != null && m.settingsCat == Main.C_CONN && Dlg.open == 0) m.showSettings(Main.C_CONN); }
}
