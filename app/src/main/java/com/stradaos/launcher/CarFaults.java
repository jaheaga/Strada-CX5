package com.stradaos.launcher;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Fork: las fallas guardadas en los otros computadores del carro (frenos, carrocería, dirección…), que la lectura de siempre no ve
 * porque solo le pregunta al motor. A mano y con el carro detenido. Solo lee (UDS 19 02): nunca borra ni abre sesiones de diagnóstico.
 *
 * Las direcciones son las que suelen usar Ford y Mazda; en este CX-5 están comprobadas 7E0, 7E1, 726 y 720. Un computador que no
 * contesta se informa así: «no contestó» no es «no tiene fallas».
 */
final class CarFaults {
    private CarFaults() { }

    private static final String[][] MODULES = {
        {"760", "Frenos y estabilidad"}, {"7E0", "Motor"}, {"7E1", "Caja automática"}, {"726", "Carrocería"}, {"7B7", "Carrocería trasera"}, {"720", "Tablero"},
        {"730", "Dirección eléctrica"}, {"737", "Airbags"}, {"733", "Aire acondicionado"}, {"736", "Sensores de parqueo"},
        {"764", "Radar delantero"}, {"706", "Cámara delantera"}, {"761", "Tracción AWD"}, {"731", "Llave y encendido"}, {"7A7", "Sonido"},
    };

    /** Qué parte es, dicho con palabras propias a partir del manual de taller del CX-5 2019. ▸ = además deja sin AUTO HOLD, que también exige que el freno de parqueo eléctrico esté sin fallas. */
    private static final String[][] KNOWN = {
        {"C1139", "botón del AUTO HOLD: quedó oprimido o hay un corto en su cable"}, {"C0040", "▸ interruptor del pedal del freno, o su cable"},
        {"C0023", "señal de las luces de freno"}, {"C0044", "▸ sensor de presión del líquido de frenos"}, {"C0051", "▸ sensor de ángulo del timón"},
        {"C1128", "▸ botón del freno de parqueo eléctrico"}, {"C112A", "▸ motor del freno de parqueo en mala posición"},
        {"C2005", "▸ motor del freno de parqueo, trasero derecho"}, {"C2006", "▸ motor del freno de parqueo, trasero izquierdo"},
        {"U2000", "▸ motor del freno de parqueo recalentado"}, {"U0417", "el freno de parqueo manda una señal errada"},
        {"C1020", "▸ el freno de parqueo recibe una señal errada del computador de los frenos"},
        {"C0030", "▸ sensor de velocidad, rueda delantera izquierda"}, {"C0031", "▸ sensor de velocidad, rueda delantera izquierda"},
        {"C0033", "▸ sensor de velocidad, rueda delantera derecha"}, {"C0034", "▸ sensor de velocidad, rueda delantera derecha"},
        {"C0036", "▸ sensor de velocidad, rueda trasera izquierda"}, {"C0037", "▸ sensor de velocidad, rueda trasera izquierda"},
        {"C0039", "▸ sensor de velocidad, rueda trasera derecha"}, {"C003A", "▸ sensor de velocidad, rueda trasera derecha"},
    };

    static volatile boolean requested, moving;   // moving: lo pone la pantalla, con la velocidad de ahora
    static volatile String result, step = "";

    static void request() { result = null; step = ""; moving = false; requested = true; }

    /** En el hilo del escáner. */
    static void read(android.content.Context c, Elm elm) throws IOException {
        StringBuilder bad = new StringBuilder(), raw = new StringBuilder();
        List<String> clean = new ArrayList<String>(), mute = new ArrayList<String>(), other = new ArrayList<String>();
        boolean stopped = false;
        try {
            List<String[]> all = new ArrayList<String[]>(java.util.Arrays.asList(MODULES));
            android.content.SharedPreferences prefs = c.getSharedPreferences("cx5_ecus", 0);
            String found = prefs.getString("found", null);
            boolean searched = found != null;
            if (searched) more(all, found);
            for (int i = 0; ; i++) {
                if (i == all.size() && !searched && !moving) {   // al final: si el carro arranca, lo conocido ya se leyó
                    try { found = search(elm); }
                    catch (IOException e) { android.util.Log.w("Cx5Car", "búsqueda cortada: " + e.getMessage()); break; }   // lo ya leído se muestra
                    if (found == null) { stopped = true; break; }   // arrancó a la mitad
                    searched = true;
                    prefs.edit().putString("found", found).apply();
                    more(all, found);
                }
                if (i == all.size() && searched) break;
                if (moving) { stopped = true; break; }
                String id = all.get(i)[0], name = I18n.t(all.get(i)[1]);
                step = (i + 1) + "/" + all.size();
                if (!elm.cmd("ATSH" + id, 1500).contains("OK")) { mute.add(name); continue; }
                elm.cmd(String.format(Locale.US, "ATCRA%03X", Integer.parseInt(id, 16) + 8), 1500);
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
            result = o.toString().trim();
        } finally {
            // el motor otra vez, y comprobado: si el escáner no lo confirma, se reconecta desde cero
            if (!Cx5Tires.engine(elm) && !Cx5Tires.engine(elm)) throw new IOException("El escáner no volvió a leer el motor");
        }
    }

    private static void more(List<String[]> all, String found) {
        for (String id : found.split(" ")) if (id.length() == 3) all.add(new String[]{id, "Computador " + id});
    }

    /**
     * Los computadores que no están en la lista: el del freno de parqueo no aparece en ninguna parte con su dirección. A cada una se le
     * pregunta solo si está («3E 00»), que no lee ni cambia nada. Se hace una vez y se recuerda. null = se interrumpió.
     */
    private static String search(Elm elm) throws IOException {
        StringBuilder o = new StringBuilder();
        elm.cmd("ATST19", 1500);   // 100 ms por respuesta: el que está contesta mucho antes
        try {
            for (int a = 0x700; a < 0x7C0; a++) {
                if (moving) return null;
                String id = String.format(Locale.US, "%03X", a);
                boolean known = false;
                for (String[] m : MODULES) if (m[0].equals(id) || Integer.parseInt(m[0], 16) + 8 == a) known = true;   // ni donde contesta otro
                if (o.indexOf(String.format(Locale.US, "%03X ", a - 8)) >= 0) known = true;
                if (known) continue;
                step = id;
                if (!elm.cmd("ATSH" + id, 1500).contains("OK")) continue;
                elm.cmd(String.format(Locale.US, "ATCRA%03X", a + 8), 1500);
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
        StringBuilder b = new StringBuilder();
        int len = -1;
        for (String t : reply.split("[\\r\\n]+")) {
            int k = t.indexOf(':');
            if (k < 0 && t.matches("[0-9A-F]{3}")) { len = Integer.parseInt(t, 16); continue; }   // el largo del mensaje, antes de las tramas
            b.append(t.substring(k + 1).replaceAll("[^0-9A-F]", ""));
        }
        String s = b.toString();
        int i = s.indexOf("5902");
        if (i < 0) return null;
        if (len > 0) s = s.substring(0, Math.min(s.length(), i + 2 * len));   // lo que sobra de la última trama es relleno
        List<String> l = new ArrayList<String>();
        for (i += 6; i + 8 <= s.length(); i += 8) {
            int code = Integer.parseInt(s.substring(i, i + 4), 16), st = Integer.parseInt(s.substring(i + 6, i + 8), 16);
            if (code == 0 || (st & 0x09) == 0) continue;
            l.add("PCBU".charAt(code >> 14) + String.format(Locale.US, "%04X-", code & 0x3FFF) + s.substring(i + 4, i + 6) + " " + I18n.t((st & 1) != 0 ? "(activa)" : "(guardada)"));
        }
        return l;
    }

    private static String describe(android.content.Context c, String x) {
        String code = x.substring(0, 5);
        for (String[] k : KNOWN) if (k[0].equals(code)) return ": " + I18n.t(k[1]);
        DtcInfo.Entry e = DtcInfo.get(c, code);
        if (e.es != null) return ": " + I18n.t(e.es);
        if (e.en != null) return ": " + e.en;
        // estos los usa cada computador para lo suyo: no se le puede achacar al freno de parqueo lo que diga el radio
        if (code.startsWith("U300")) return ": " + I18n.t("falla interna o de voltaje de ese mismo computador");
        return code.startsWith("U0") || code.startsWith("U1") ? ": " + I18n.t("comunicación entre computadores") : "";
    }
}
