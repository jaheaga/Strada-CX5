package com.stradaos.launcher;

import android.content.pm.PackageManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;

/** Fork: la copia de seguridad en Ajustes › Sistema: su sección, hacer la completa y restaurar. Las viejas se borran en {@link CopiaLimpia}. */
final class CopiaPage {
    static final int WIDE = 860;
    private final Main m;
    private TextView autoNote, autoAt, oldNote;
    /** La completa, ya cerrada con su contraseña, mientras se escoge dónde guardarla. Así la contraseña no espera en la memoria. */
    private static String ready, readyName;
    private volatile boolean looking;
    private boolean again;

    CopiaPage(Main m) { this.m = m; }

    // ── la sección ──

    void section(LinearLayout body) {
        LinearLayout c = m.section(body, "Copia de seguridad");
        m.toggle(c, "Copia automática", autoSays(), CopiaTurno.on(m.prefs), new Main.IntCb() { public void on(int i) { turn(i == 1); } });
        LinearLayout r = (LinearLayout) c.getChildAt(c.getChildCount() - 1);
        autoNote = (TextView) ((LinearLayout) r.getChildAt(0)).getChildAt(1);
        autoAt = m.tv(at(), 14, Main.MUTED, false);
        autoAt.setPadding(0, 0, (int) (14 * m.s), 0);
        r.addView(autoAt, 1);
        boolean can = Main.SDK >= 21;                     // antes, Android no trae el cifrado
        m.row(c, "Hacer una copia completa", can ? "También tu nombre, tus lugares y la foto del carro. Se protege con una contraseña" : "Necesita Android 5 o más nuevo", null, can ? new Runnable() { public void run() { if (still()) complete(); } } : null);
        m.row(c, "Restaurar una copia", "Después de restablecer la pantalla, o para pasar todo a otra", null, new Runnable() { public void run() { if (still()) m.backupRestore(); } });
        m.row(c, "Copias viejas sin protección", "Buscando…", null, new Runnable() { public void run() { if (still()) new CopiaLimpia(m).open(); } });
        r = (LinearLayout) c.getChildAt(c.getChildCount() - 1);
        oldNote = (TextView) ((LinearLayout) r.getChildAt(0)).getChildAt(1);
        look();
    }

    /** Sin velocidad se puede: en el garaje no hay GPS. Andando, no. */
    boolean still() {
        float v = m.currentKmh();
        if (Float.isNaN(v) || m.cx5Stopped()) return true;
        m.toast("Solo con el carro detenido");
        return false;
    }

    private String autoSays() {
        if (CopiaTurno.on(m.prefs) && m.prefs.getBoolean(CopiaTurno.BAD, false)) return "La última vez no se pudo guardar. Se intenta otra vez con el próximo cambio";
        if (CopiaTurno.on(m.prefs) && m.prefs.getBoolean("backup_fragile", false)) return "Sin nombres, lugares ni claves. Se borra si desinstalas StradaAuto: antes, haz una completa";
        return "Guarda tus ajustes con el carro quieto. No lleva nombres, lugares, viajes ni claves";
    }

    private String at() {
        long t = m.prefs.getLong(CopiaTurno.AT, 0);
        return t <= 0 ? "" : today(t) ? I18n.t("Hoy") + ", " + clock(t) : I18n.sdf("d MMM, HH:mm").format(new Date(t));
    }

    static boolean today(long t) {
        SimpleDateFormat d = new SimpleDateFormat("yyyyMMdd", java.util.Locale.US);
        return d.format(new Date(t)).equals(d.format(new Date()));
    }

    static String clock(long t) { return I18n.sdf("H:mm").format(new Date(t)); }

    static String when(long t) { return I18n.sdf("d MMM yyyy, HH:mm").format(new Date(t)); }

    private static String savedAt(long t) {
        return t <= 0 ? "" : today(t) ? I18n.t("Guardada hoy a las {}").replace("{}", clock(t)) : I18n.t("Guardada el {}").replace("{}", when(t));
    }

    private void turn(boolean on) {
        m.prefs.edit().putBoolean(CopiaTurno.ON, on).apply();
        if (on && Main.SDK >= 23 && Main.SDK <= 28 && m.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED)
            m.requestPermissions(new String[]{android.Manifest.permission.WRITE_EXTERNAL_STORAGE}, Main.REQ_BACKUP_A);
        else if (on) m.carLinks.turno.later(500);
        m.showSettings(m.settingsCat);
    }

    /** Terminó una automática: solo cambian los textos, nada se mueve. */
    void saved() {
        if (m.settingsView == null || autoAt == null) return;
        autoAt.setText(at());
        autoNote.setText(I18n.t(autoSays()));
    }

    /** Cuántas viejas hay. Buscar en las memorias tarda: fuera del hilo de la pantalla. */
    void look() {
        if (looking) { again = true; return; }
        looking = true;
        new Thread(new Runnable() { public void run() {
            int n = -1;
            try { n = CopiaLimpia.old(m).size(); } catch (Throwable e) { Guard.log("Copias viejas: " + e); } finally { looking = false; }
            final int found = n;
            m.h.post(new Runnable() { public void run() {
                if (m.isFinishing() || oldNote == null) return;
                if (again) { again = false; look(); return; }
                oldNote.setText(found < 0 ? I18n.t("No se pudo buscar") : found == 0 ? I18n.t("No se encontró ninguna")
                    : found == 1 ? I18n.t("Hay 1 con tu nombre y tus lugares a la vista. Revisa si la borras")
                    : I18n.t("Hay {} con tu nombre y tus lugares a la vista. Revisa cuáles borrar").replace("{}", String.valueOf(found)));
                oldNote.setTextColor(found > 0 ? Contrast.amber() : Main.MUTED);
            } });
        } }, "copias viejas").start();
    }

    private void settings() { m.showSettings(Main.C_SYS); }

    // ── la completa ──

    void complete() {
        final CopiaClave k = new CopiaClave(m, "Contraseña de la copia completa", I18n.t("Guárdala en un lugar seguro. Si la olvidas, nadie puede abrir la copia: ni tú, ni StradaAuto."), true);
        k.buttons("Guardar la copia", new CopiaClave.Done() { public void pass(char[] p) { close(k, p); } }, new Runnable() { public void run() { settings(); } });
        k.show();
    }

    private void close(final CopiaClave k, final char[] pass) {
        k.busy("Protegiendo la copia…");
        final long now = System.currentTimeMillis();
        new Thread(new Runnable() { public void run() {
            String made = null;
            try { made = CopiaCompleta.close(Backup.build(m), pass, Updates.currentVersion(m), now); }
            catch (Throwable e) { Guard.log("Copia completa: " + e); }
            finally { java.util.Arrays.fill(pass, '\0'); }
            final String text = made;
            m.h.post(new Runnable() { public void run() {
                if (!k.alive() || Prestado.on(m)) return;
                settings();
                if (text == null) { m.toast("No se pudo proteger la copia"); return; }
                ready = text;
                readyName = CopiaCompleta.name(new SimpleDateFormat("yyyy-MM-dd-HHmm", java.util.Locale.US).format(new Date(now)));
                m.backupSave();
            } });
        } }, "copia completa").start();
    }

    String name() { return readyName != null ? readyName : Backup.name(); }

    /** Ya quedó guardada. */
    void done() { ready = readyName = null; }

    String text() throws Exception {
        if (ready == null) throw new Exception(I18n.t("La pantalla se reinició mientras escogías la carpeta. Haz la copia otra vez"));
        return ready;
    }

    // ── restaurar ──

    static String label(Backup.Info i) {
        return CopiaAuto.KIND.equals(i.kind) || Backup.AUTO.equals(i.file.getName()) ? "  ·  " + I18n.t("automática") : CopiaCompleta.KIND.equals(i.kind) ? "  ·  " + I18n.t("completa") : "";
    }

    /** true si es de las nuevas y aquí se sigue. Las de antes siguen por donde siempre. */
    boolean restore(final String json) {
        final JSONObject o;
        try { o = new JSONObject(json); } catch (Throwable e) { return false; }
        if (CopiaCompleta.is(o)) { unlock(o); return true; }
        if (!CopiaAuto.is(o)) return false;
        Aviso a = new Aviso(m);
        a.say("¿Restaurar esta copia automática?", savedAt(o.optLong("created")), true);
        LinearLayout two = new LinearLayout(m);
        half(two, a, "Vuelven como estaban", "Tema, barra de apps, emisoras favoritas, aceite, mantenimientos y kilometraje");
        half(two, a, "No cambian", "Tu nombre, lugares, viajes, claves y celulares. Esta copia no los trae");
        a.more(two);
        a.button("Restaurar", true, new Runnable() { public void run() {
            if (!still()) return;
            settings();
            m.applyBackup(json);
            if (CopiaAuto.unnamed > 0) unnamed();
        } });
        a.button("Cancelar", false, new Runnable() { public void run() { settings(); } });
        PrestadoPage.page(m, a, WIDE, Main.C_SYS);
        return true;
    }

    private void half(LinearLayout two, Aviso a, String title, String text) {
        LinearLayout c = new LinearLayout(m);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(0, 0, a.px(24), a.px(20));
        TextView t = a.text(title, 16, Main.TEXT, true), b = a.text(text, 15, Main.MUTED, false);
        b.setPadding(0, a.px(5), 0, 0);
        c.addView(t);
        c.addView(b);
        two.addView(c, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void unnamed() {
        CopiaAuto.unnamed = 0;
        new TB(m, Main.dlg()).setTitle("Mantenimientos sin su nombre")
            .setMessage("La copia automática no guarda los nombres que escribes a mano. Por eso sale «Otro mantenimiento». Ábrelo en Mantenimientos para ponerle el nombre otra vez.")
            .setPositiveButton("OK", null).show();
    }

    private void unlock(final JSONObject o) {
        final CopiaClave k = new CopiaClave(m, "Contraseña de esta copia", savedAt(o.optLong("created")) + ". " + I18n.t("Es la que escogiste al hacerla."), false);
        k.buttons("Abrir la copia", new CopiaClave.Done() { public void pass(char[] p) { open(k, o, p); } }, new Runnable() { public void run() { settings(); } });
        k.show();
    }

    private void open(final CopiaClave k, final JSONObject o, final char[] pass) {
        k.busy("Abriendo la copia…");
        new Thread(new Runnable() { public void run() {
            String in = null, why = null;
            try { in = CopiaCompleta.open(o, pass); }
            catch (CopiaCifra.Wrong e) { why = "Esa no es la contraseña, o el archivo está dañado"; }
            catch (Throwable e) { Guard.log("Abrir copia: " + e); why = "La copia está dañada o incompleta"; }
            finally { java.util.Arrays.fill(pass, '\0'); }
            final String text = in, bad = why;
            m.h.post(new Runnable() { public void run() {
                if (!k.alive() || Prestado.on(m)) return;
                if (text == null) { k.again(bad); return; }
                settings();
                m.confirmRestore(text);
            } });
        } }, "abrir copia").start();
    }
}
