package com.stradaos.launcher;

import android.os.SystemClock;
import android.view.View;
import android.widget.FrameLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * Fork: qué se muestra en la tarjeta del carro del tema Aauto: el renglón de arriba, los datos de los cuadros y cuándo se refrescan.
 * El dibujo está en CarCard. Vive con la pantalla: `Main` arma la tarjeta y arranca o para el refresco.
 */
final class CarCardData {
    private final Main m;

    CarCardData(Main m) { this.m = m; }

    CarCard aaCarCard;
    private long aaCx5Asked, aaTurnAt;
    private int aaTurn;
    private boolean aaHeadBusy;   // el renglón de arriba lo ocupa algo que está mal

    void buildAautoCx5(float x, float y, float w, float hh) {
        FrameLayout card = AautoCard.aautoCard(m, x, y, w, hh);
        m.gpsTv = null; m.carGauge = null;
        m.carTv = m.tv("", 14, Main.TEXT, true);   // sin título; otros temas sí lo usan
        aaCarCard = new CarCard(card, w, hh, m.s, Main.FONT, Main.LIGHT, Main.TEXT, Main.SOFT, m.useMph() ? "mph" : "km/h");
        m.gpsDot = new View(m); m.gpsTv = m.tv("GPS", 10, Main.MUTED, false);   // no se ven, pero showSpeed los usa junto con speedTv
        m.speedTv = aaCarCard.speed;   // la velocidad la pone showSpeed, como en los demás temas
        card.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { CarPages.open(m, CarPages.STATE); } });
        CarTrip.load(m.prefs);
        m.startOdo();   // el viaje también lo necesita
        aaCx5Paint();
        m.h.removeCallbacks(aaCx5Tick);
        if (m.resumed) m.h.post(aaCx5Tick);   // en pausa lo arranca onResume
    }

    void aaCx5Paint() {
        m.carInfo.cx5LivePaint();
        if (aaCarCard == null) return;
        boolean rotate = m.prefs.getBoolean("cx5_rotate", true);
        long now = SystemClock.elapsedRealtime();
        boolean turn = now - aaTurnAt >= 7500;
        if (turn) { aaTurnAt = now; aaTurn++; }
        List<CarCard.Item> all = aaItems();
        CarCard.Item top = aaHead(all, aaTurn);
        if (top != null) all.remove(top);   // ya se lee arriba
        // los que ya casi vencen avisan arriba; si ahí hay algo mal, se turnan en los cuadros
        if (!aaHeadBusy) for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).key.startsWith("maint!")) all.remove(i);
        // con pocos datos (sin escáner) quedaría un cuadro vacío
        if (all.size() < CarCard.TILES && MazdaCar.live(0x02) && MazdaCar.doors >= 0) aaAdd(all, "doors", "Puertas", (MazdaCar.doors & MazdaCar.ANY) == 0 ? "Cerradas" : "Abiertas", 0);
        aaCarCard.show(all, turn && (rotate || aaHeadBusy));   // con algo mal arriba, los vencimientos solo caben por turnos abajo
    }

    /** El renglón de arriba: lo que está mal se queda hasta que se resuelva; si no, se turnan «Todo en orden» y lo que está por vencer; a la derecha, el viaje. Devuelve el dato que no hay que repetir abajo. */
    private CarCard.Item aaHead(List<CarCard.Item> all, int turn) {
        int d = MazdaCar.live(0x02) ? MazdaCar.doors : -1, level = 0;
        boolean can = CarProfile.has(m, CarProfile.CAN);   // sin ella, arriba va el nombre del carro y el viaje, en los cuadros
        String st = Prestado.on(m) ? I18n.t("Carro prestado") : !can ? m.prefs.getString("car_name", CarProfile.NAMES[CarProfile.current(m)]) : I18n.t(d >= 0 && MazdaCar.live(0x11) && !Float.isNaN(MazdaCar.coolant) ? "Todo en orden" : "Esperando los datos del carro");
        CarCard.Item worst = null, used = null;
        List<CarCard.Item> soon = new ArrayList<CarCard.Item>();
        for (CarCard.Item i : all) {
            if (i.key.startsWith("maint!")) soon.add(i);
            else if (i.level > (worst == null ? 0 : worst.level)) worst = i;
        }
        boolean open = d >= 0 && (d & MazdaCar.ANY) != 0;
        int dl = !open ? 0 : m.currentKmh() > 5 ? 2 : 1;
        if (open && (worst == null || worst.level <= dl)) { st = ((d & MazdaCar.DRIVER) != 0 && (MazdaCar.flags & MazdaCar.LIGHTS) != 0 && dl == 1 ? I18n.t("Luces encendidas") + " · " : "") + aaDoorsText(d); level = dl; }
        else if (worst != null) { st = worst.head != null ? worst.head : worst.label + ": " + worst.value; level = worst.level; used = worst; }
        else if (!soon.isEmpty() && turn % (soon.size() + 1) > 0) {
            CarCard.Item o = soon.get(turn % (soon.size() + 1) - 1);
            st = o.label + (o.level > 0 ? ": " : " " + I18n.t("en") + " ") + o.value;
            level = o.level;
        }
        aaHeadBusy = open || worst != null;
        String tr = "";
        float km = CarTrip.km();
        int min = CarTrip.minutes();
        if (km >= 0.5f && can) tr = fmtTrip(km) + " · " + hours(min);
        aaCarCard.head(st, level, level > 0 && st.length() > 34 ? "" : tr);   // un aviso largo usa todo el renglón
        return used == null || "motor".equals(used.key) || "fuel".equals(used.key) ? null : used;   // la temperatura conserva su cuadro
    }

    private static String aaDoorsText(int d) {
        if ((d & MazdaCar.ANY) == MazdaCar.TRUNK) return I18n.t("Baúl abierto");
        String t = MazdaCar.doorsText();
        int i = t.indexOf(": ");
        if (i < 0) return I18n.t("Alguna puerta abierta");
        return I18n.t(t.indexOf(',') > 0 ? "Puertas abiertas" : "Puerta abierta") + t.substring(i);
    }

    private String fmtTrip(float km) {
        float v = m.toUnit(km);
        return (v < 100 ? String.format(I18n.loc, "%.1f", v) : String.valueOf(Math.round(v))) + " " + m.unit();
    }

    /** El dato del escáner es de ahora (los lentos se leen de vez en cuando). */
    static boolean aaFresh(Obd.Sensor o) { return Obd.running() && o.has() && SystemClock.elapsedRealtime() - o.at < 120000; }

    /** Lo que vale la pena tener presente: los tres primeros quedan fijos y lo demás rota. Solo entra lo que el carro sí informa. */
    private List<CarCard.Item> aaItems() {
        List<CarCard.Item> l = new ArrayList<CarCard.Item>();
        boolean can = CarProfile.has(m, CarProfile.CAN);
        if (can) canItems(l); else tripItems(l);
        boolean fuel = aaFresh(Obd.FUEL);
        float l100 = l100();
        if (fuel && l100 > 0 && CarProfile.tank(m) > 0) aaAdd(l, "auto", "Autonomía", "≈ " + aaRange(l100), 0);
        String maint = "—";
        try { maint = aaMaint(l); } catch (Throwable ignored) { }
        if (!can) aaAdd(l, "maint", "Mantenimientos", maint, 0);
        float box = Obd.running() ? MazdaGearbox.celsius() : Float.NaN;
        if (!Float.isNaN(box)) aaAdd(l, "box", "Caja automática", Math.round(box) + " °C", 0);
        if (MazdaCar.live(0x02) && MazdaCar.flags >= 0) aaAdd(l, "lights", "Luces", (MazdaCar.flags & MazdaCar.LIGHTS) != 0 ? "Encendidas" : "Apagadas", 0);
        if (aaFresh(Obd.INTAKE)) aaAdd(l, Obd.INTAKE.key, Obd.INTAKE.label, Obd.INTAKE.full(), Obd.INTAKE.level);
        if (fuel) aaAdd(l, "fuel", Obd.FUEL.label, Obd.FUEL.full(), Obd.FUEL.level);
        if (aaFresh(Obd.VOLT) && Obd.VOLT.value >= 6) aaAdd(l, "volt", Obd.VOLT.label, Obd.VOLT.full(), Obd.VOLT.level);
        for (CarCard.Item i : l) if (i.level > 0 && "volt".equals(i.key)) i.head = I18n.t(Obd.VOLT.value < 13 ? "Batería baja" : "La batería carga de más") + ": " + i.value;
        if (!Obd.running()) return l;
        List<String> codes = Obd.dtcs;
        if (Obd.mil || !codes.isEmpty()) {
            aaAdd(l, "dtc", "Falla del motor", codes.isEmpty() ? "Revisar" : codes.get(0), 1);
            // qué es, no solo el código
            String es = codes.isEmpty() ? null : DtcInfo.get(m, codes.get(0)).es;
            if (es != null) l.get(l.size() - 1).head = codes.get(0) + ": " + I18n.t(es);
        }
        for (Obd.Sensor o : Obd.ALL)
            if (o.level > 0 && o != Obd.COOLANT && o != Obd.VOLT && o != Obd.FUEL && o != Obd.INTAKE && aaFresh(o)) {
                aaAdd(l, o.key, o == Obd.STFT || o == Obd.LTFT ? o.value > 0 ? "Mezcla pobre" : "Mezcla rica" : o.label, o.full(), o.level);
                String say = aaPlain(o);
                if (say != null) l.get(l.size() - 1).head = I18n.t(say);
            }
        return l;
    }

    /** Lo que informa la caja CAN. */
    private void canItems(List<CarCard.Item> l) {
        // desde 105 °C, en ámbar: más de lo normal en este motor (medido: 88 a 100 °C)
        boolean hot = MazdaCar.coolant >= 105 && MazdaCar.live(0x11);   // se pregunta cada minuto; NaN da falso
        int ml = aaFresh(Obd.COOLANT) && Obd.COOLANT.level == Obd.CRIT ? 2 : hot ? 1 : 0;
        String c = MazdaCar.coolantText();
        aaAdd(l, "motor", "Motor", c.startsWith("Sin") ? "—" : c, ml);
        // el del viaje, solo después de compararlo con el tablero; mientras tanto, el acumulado que informa el carro
        String trip = m.prefs.contains("cx5_trip_cal") ? m.carInfo.tripFuelText() : "Sin", avg = MazdaCar.fuelText(m.carInfo.unit());
        if (!trip.startsWith("Sin")) aaAdd(l, "viaje", "Consumo del viaje", trip, 0);
        else aaAdd(l, "consumo", "Consumo promedio", avg.startsWith("Sin") ? "—" : avg, 0);
    }

    /** Sin caja CAN: el viaje, que lo cuenta la app, y lo del motor si está el escáner. Con «Mantenimientos» llenan siempre los cuatro cuadros. */
    private void tripItems(List<CarCard.Item> l) {
        if (aaFresh(Obd.COOLANT)) aaAdd(l, "motor", "Motor", Obd.COOLANT.full(), Obd.COOLANT.level);
        String trip = m.carInfo.tripFuelText();
        if (!trip.startsWith("Sin")) aaAdd(l, "viaje", "Consumo del viaje", trip, 0);
        float km = CarTrip.km();
        int min = km > 0 ? CarTrip.minutes() : 0;
        aaAdd(l, "trip_km", "Distancia del viaje", fmtTrip(km), 0);
        aaAdd(l, "trip_min", "Tiempo de viaje", hours(min), 0);
        aaAdd(l, "trip_avg", "Velocidad promedio", min < 2 ? "—" : Math.round(m.toUnit(km) * 60 / min) + " " + (m.useMph() ? "mph" : "km/h"), 0);
    }

    private static String hours(int min) { return min >= 60 ? min / 60 + " h " + min % 60 + " min" : min + " min"; }

    /** Los datos de mecánico, dichos para quien maneja. */
    private static String aaPlain(Obd.Sensor o) {
        if (o == Obd.STFT || o == Obd.LTFT) return o.value > 0 ? "Mezcla pobre: le falta gasolina o le entra aire de más" : "Mezcla rica: está gastando gasolina de más";
        if (o == Obd.LOAD) return "El motor va muy exigido";
        if (o == Obd.RPM) return "Revoluciones muy altas";
        return null;
    }

    /** Aproximada, con el consumo acumulado: la autonomía se redondea a 10 para no prometer más de lo que se sabe. */
    private float l100() { return CarProfile.has(m, CarProfile.CAN) ? MazdaCar.live(0x0B) ? MazdaCar.avgFuel : Float.NaN : Obd.tripKm() >= 10 ? m.carInfo.tripL100() : Float.NaN; }

    /** En kilómetros, hacia abajo de a 10; -1 si no se sabe. */
    int rangeKm() {
        float l = l100();
        return aaFresh(Obd.FUEL) && l > 0 && CarProfile.tank(m) > 0 ? (int) (Obd.FUEL.value * CarProfile.tank(m) / l / 10) * 10 : -1;
    }

    private int aaRangeShown;
    /** Aproximada: se redondea a 10 y no cambia por el vaivén de la gasolina en el tanque. */
    private String aaRange(float l100) {
        float v = m.toUnit(Obd.FUEL.value * CarProfile.tank(m) / l100);
        if (v < 50) aaRangeShown = (int) (v / 10) * 10;   // con poca gasolina, siempre hacia abajo y sin margen
        else if (Math.abs(v - aaRangeShown) > 12) aaRangeShown = Math.round(v / 10) * 10;
        return I18n.integer(aaRangeShown) + " " + m.unit();
    }

    private static void aaAdd(List<CarCard.Item> l, String key, String label, String value, int level) {
        l.add(new CarCard.Item(key, I18n.t(label), I18n.t(value), level));
    }

    /**
     * Los vencimientos que ya casi tocan, el más cercano primero, con el aceite entre ellos: falta un mes o 1.000 km; si se hace
     * seguido, el último 10 %. Los demás no salen (pedido del dueño: que sean alertas).
     * Devuelve cómo van en general; «—» = no hay ninguno.
     */
    private String aaMaint(List<CarCard.Item> l) {
        if (Prestado.on(m)) return "—";   // los papeles y el servicio son cosa del dueño
        List<Object[]> due = due();
        for (Object[] o : due) if ((Boolean) o[4]) l.add(new CarCard.Item("maint!" + o[1], (String) o[2], (String) o[3], (Double) o[0] <= 0 ? 1 : 0));
        if (due.isEmpty()) return "—";
        boolean near = false;
        for (Object[] o : due) near |= (Boolean) o[4];
        return (Double) due.get(0)[0] <= 0 ? "Vencido" : near ? "Pronto" : "Al día";
    }

    /** El aceite y los mantenimientos, del más cercano al más lejano. */
    List<Object[]> due() {
        final List<Object[]> due = new ArrayList<Object[]>();   // {qué tan cerca, clave, nombre, lo que falta, ya casi}
        if (m.oilOn()) {
            float left = m.oilNextKm() - m.odoKm();
            due.add(new Object[]{(double) (left / Math.max(1, m.prefs.getFloat("oil_interval_km", 5000))), "oil", I18n.t("Cambio de aceite"),
                left <= 0 ? I18n.t("¡Ya toca!") : m.fmtDist(left), left < 1000});
        }
        int n = 0;
        for (org.json.JSONObject o : m.maint()) {
            double km = o.optDouble("km", 0);
            if (m.taskDays(o) <= 0 && !(km > 0 && m.prefs.contains("odo_base_km"))) { n++; continue; }   // va por kilómetros y no se sabe el del tablero: no hay qué contar
            boolean near = m.taskDays(o) > 0 && m.taskDaysLeft(o) <= Math.min(30, m.taskDays(o) * 0.1) || km > 0 && m.prefs.contains("odo_base_km") && m.taskKmLeft(o) < 1000;
            String t = o.optString("t", ""), name = o.optString("n", "").length() > 0 ? m.taskName(o)
                : "insurance".equals(t) ? "SOAT" : "inspection".equals(t) ? I18n.t("Revisión técnica") : m.taskName(o);
            due.add(new Object[]{m.taskFrac(o), "m" + n++, name, m.taskLeftText(o), near});
        }
        java.util.Collections.sort(due, new java.util.Comparator<Object[]>() { public int compare(Object[] a, Object[] b) { return Double.compare((Double) a[0], (Double) b[0]); } });
        return due;
    }

    /** Refresca la tarjeta cada 4 s mientras se ve, y le vuelve a preguntar al carro cada minuto (solo lectura). */
    final Runnable aaCx5Tick = new Runnable() { public void run() {
        m.h.removeCallbacks(this);
        if (aaCarCard == null || !m.resumed || m.isFinishing() || !(m.premium && Prem.aauto())) return;
        long now = SystemClock.elapsedRealtime();
        boolean ask = now - aaCx5Asked > 60000;
        if (ask) { aaCx5Asked = now; MazdaCar.ask(); }
        if (!ask || MazdaCar.live(0x02) || MazdaCar.doors < 0) aaCx5Paint();   // vencido y recién preguntado: esperar la respuesta, no vaciar la tarjeta
        m.h.postDelayed(this, ask ? 1200 : 4000);   // lo recién contestado, sin esperar 4 s: al volver de otra app lo de antes ya venció
    }};
}
