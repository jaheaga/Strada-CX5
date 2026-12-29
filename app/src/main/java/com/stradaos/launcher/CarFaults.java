package com.stradaos.launcher;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Fork: las fallas guardadas en los otros computadores del carro (frenos, carrocería, dirección…), que la lectura de siempre no ve
 * porque solo le pregunta al motor. A mano y con el carro detenido. Solo lee (UDS 19 02): nunca borra ni abre sesiones de diagnóstico.
 *
 * A qué computadores se les pregunta y qué quiere decir cada código está en MazdaModules. Un computador que no contesta se informa
 * así: «no contestó» no es «no tiene fallas».
 */
final class CarFaults {
    private CarFaults() { }

    /** En el hilo del escáner. */
    static void read(android.content.Context c, Elm elm, CarScan job) throws IOException {
        StringBuilder bad = new StringBuilder(), raw = new StringBuilder();
        List<String> clean = new ArrayList<String>(), mute = new ArrayList<String>(), other = new ArrayList<String>();
        boolean stopped = false;
        try {
            List<String[]> all = new ArrayList<String[]>(java.util.Arrays.asList(MazdaModules.LIST));
            android.content.SharedPreferences prefs = c.getSharedPreferences("cx5_ecus", 0);
            String found = prefs.getString("found", null);
            boolean searched = found != null;
            if (searched) more(all, found);
            for (int i = 0; ; i++) {
                if (i == all.size() && !searched && !job.stop()) {   // al final: si el carro arranca, lo conocido ya se leyó
                    try { found = search(elm, job); }
                    catch (IOException e) { android.util.Log.w("Cx5Car", "búsqueda cortada: " + e.getMessage()); break; }   // lo ya leído se muestra
                    if (found == null) { stopped = true; break; }   // arrancó a la mitad
                    searched = true;
                    prefs.edit().putString("found", found).apply();
                    more(all, found);
                }
                if (i == all.size() && searched) break;
                if (job.stop()) { stopped = true; break; }
                String id = all.get(i)[0], name = I18n.t(all.get(i)[1]);

                if (!elm.cmd("ATSH" + id, 1500).contains("OK")) { mute.add(name); continue; }
                if (!elm.cmd(String.format(Locale.US, "ATCRA%03X", Integer.parseInt(id, 16) + 8), 1500).contains("OK")) { mute.add(name); continue; }
                if (job.stop()) { stopped = true; break; }
                String r = elm.cmd("1902FF", 5000);
                raw.append(id).append('=').append(r.replaceAll("[\\r\\n]+", "/")).append(' ');
                List<String> l = parse(r);
                if (l == null) (r.contains("7F19") ? other : mute).add(name);
                else if (l.isEmpty()) clean.add(name);
                else {
                    bad.append("⚠ ").append(name).append('\n');
                    for (String x : l) bad.append("   ").append(x).append(describe(c, x)).append('\n');
                }
            }
            android.util.Log.i("Cx5Car", "fallas: " + raw);
            StringBuilder o = new StringBuilder();
            if (stopped) o.append(I18n.t("Se detuvo porque el carro empezó a andar.")).append("\n\n");
            if (bad.length() > 0) o.append(bad).append('\n');
            line(o, "Sin fallas guardadas", clean);
            line(o, "Contestaron, pero no dan sus fallas así", other);
            line(o, "No contestaron (no se sabe si tienen fallas)", mute);
            if (bad.indexOf("▸") >= 0) o.append(I18n.t("▸ Puede dejar sin AUTO HOLD.")).append("\n\n");
            if (bad.length() > 0) o.append(I18n.t("«Activa» es de ahora; «guardada» ya pasó alguna vez. Muéstrale los códigos al taller. Aquí no se borra nada."));
            job.result = o.toString().trim();
        } finally {
            // el motor otra vez, y comprobado: si el escáner no lo confirma, se reconecta desde cero
            if (!CarScan.engine(elm) && !CarScan.engine(elm)) throw new IOException("El escáner no volvió a leer el motor");
        }
    }

    private static void more(List<String[]> all, String found) {
        for (String id : found.split(" ")) if (id.length() == 3) all.add(new String[]{id, "Computador " + id});
    }

    /**
     * Los computadores que no están en la lista: el del freno de parqueo no aparece en ninguna parte con su dirección. A cada una se le
     * pregunta solo si está («3E 00»), que no lee ni cambia nada. Se hace una vez y se recuerda. null = se interrumpió.
     */
    private static String search(Elm elm, CarScan job) throws IOException {
        StringBuilder o = new StringBuilder();
        elm.cmd("ATST19", 1500);   // 100 ms por respuesta: el que está contesta mucho antes
        try {
            for (int a = 0x700; a < 0x7C0; a++) {
                if (job.stop()) return null;
                String id = String.format(Locale.US, "%03X", a);
                boolean known = false;
                for (String[] m : MazdaModules.LIST) if (m[0].equals(id) || Integer.parseInt(m[0], 16) + 8 == a) known = true;   // ni donde contesta otro
                if (o.indexOf(String.format(Locale.US, "%03X ", a - 8)) >= 0) known = true;
                if (known) continue;

                if (!elm.cmd("ATSH" + id, 1500).contains("OK")) continue;
                if (!elm.cmd(String.format(Locale.US, "ATCRA%03X", a + 8), 1500).contains("OK")) continue;
                if (job.stop()) return null;
                String r = elm.cmd("3E00", 1500);
                if (r.contains("7E00") || r.contains("7F3E")) o.append(id).append(' ');
            }
        } finally { if (!elm.cmd("ATST32", 1500).contains("OK")) elm.cmd("ATST32", 1500); }   // el de fábrica
        android.util.Log.i("Cx5Car", "computadores: " + o);
        return o.toString().trim();
    }

    private static void line(StringBuilder o, String title, List<String> l) {
        if (l.isEmpty()) return;
        o.append(I18n.t(title)).append(": ");
        for (int i = 0; i < l.size(); i++) o.append(i > 0 ? ", " : "").append(l.get(i));
        o.append("\n\n");
    }

    /**
     * «59 02 máscara» y luego grupos de cuatro bytes: tres del código y uno de su estado. null = no contestó eso. Solo las que
     * están activas (bit 0) o confirmadas (bit 3): las demás son pruebas que aún no han corrido.
     */
    static List<String> parse(String reply) {
        String s = CarReply.payload(reply);
        if (s == null || !s.startsWith("5902") || s.length() < 6 || (s.length() - 6) % 8 != 0) return null;
        List<String> l = new ArrayList<String>();
        for (int i = 6; i + 8 <= s.length(); i += 8) {
            int code = Integer.parseInt(s.substring(i, i + 4), 16), st = Integer.parseInt(s.substring(i + 6, i + 8), 16);
            if (code == 0 || (st & 0x09) == 0) continue;
            l.add("PCBU".charAt(code >> 14) + String.format(Locale.US, "%04X-", code & 0x3FFF) + s.substring(i + 4, i + 6) + " " + I18n.t((st & 1) != 0 ? "(activa)" : "(guardada)"));
        }
        return l;
    }

    private static String describe(android.content.Context c, String x) {
        String code = x.substring(0, 5);
        for (String[] k : MazdaModules.KNOWN) if (k[0].equals(code)) return ": " + I18n.t(k[1]);
        DtcInfo.Entry e = DtcInfo.get(c, code);
        if (e.es != null) return ": " + I18n.t(e.es);
        if (e.en != null) return ": " + e.en;
        // estos los usa cada computador para lo suyo: no se le puede achacar al freno de parqueo lo que diga el radio
        if (code.startsWith("U300")) return ": " + I18n.t("falla interna o de voltaje de ese mismo computador");
        return code.startsWith("U0") || code.startsWith("U1") ? ": " + I18n.t("comunicación entre computadores") : "";
    }
}
