package com.stradaos.launcher;

import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Fork: lo que traen las páginas del carro (CarPages): el estado, el consumo del viaje, las fallas, las llantas y los avisos por voz.
 * Se crea una vez con la pantalla (`Main`); aquí solo están sus filas, sus diálogos y sus preferencias.
 */
final class CarInfo {
    private final Main m;

    CarInfo(Main m) { this.m = m; }

    /** La unidad de consumo escogida o, si no se ha tocado, la de este carro. */
    int unit() { return m.prefs.getInt("cx5_fuel", CarProfile.fuelUnit(m)); }

    /** Se supo o se escogió qué carro es: cambian la tarjeta del inicio y los menús. */
    void profileChanged() {
        m.rebuild();
        if (m.settingsView == null) return;
        if (m.settingsSub != null && CarPages.title(m.settingsSub) != null) CarPages.open(m, m.settingsSub);
        else m.showSettings(m.settingsCat);
    }

    void statePage(LinearLayout body) {
        LinearLayout a = m.section(body, "Estado");
        boolean can = CarProfile.has(m, CarProfile.CAN);
        cx5FuelTv = cx5TempTv = cx5DoorsTv = null;
        if (can) {
            m.row(a, "Consumo promedio", "El del tablero: acumulado, no es de cada viaje", MazdaCar.fuelText(unit()), null);
            cx5FuelTv = lastValue(a);
        }
        m.row(a, "Consumo de este viaje", can ? "Desde que se enciende el carro, con el escáner. Para ajustarlo: pon en cero el promedio del tablero al salir y, al llegar, toca aquí y escribe lo que marca"
            : "Lo calcula el escáner. Para ajustarlo: pon en cero el promedio del tablero al salir y, al llegar, toca aquí y escribe lo que marca",
            cx5TripRow(), new Runnable() { public void run() { cx5TripCal(); } });
        cx5TripTv = valueOf(a);
        m.segmented(a, "Unidad de consumo", "Galón de 3,785 litros, el de Colombia", CarFuel.UNITS, unit(), new Main.IntCb() { public void on(int i) {
            m.prefs.edit().putInt("cx5_fuel", i).apply(); m.showSettings(m.settingsCat);
        }});
        if (CarProfile.card(m)) m.toggle(a, "Rotar los datos de la tarjeta", "El último cuadro va pasando por los vencimientos, la batería, el combustible y lo demás que informe el carro. Si algo está mal, se queda a la vista",
            m.prefs.getBoolean("cx5_rotate", true), new Main.IntCb() { public void on(int i) { m.prefs.edit().putBoolean("cx5_rotate", i == 1).apply(); }});
        if (!can) return;
        m.row(a, "Temperatura del motor", "Lo informa el carro", MazdaCar.coolantText(), null);
        cx5TempTv = lastValue(a);
        m.row(a, "Puertas y baúl", null, MazdaCar.doorsText(), null);
        cx5DoorsTv = lastValue(a);
        m.row(a, "Conexión con el carro", MazdaCar.report(), "Actualizar", new Runnable() { public void run() { MazdaCar.ask(); cx5Later(2700); } });
    }

    void scanPage(LinearLayout body) {
        LinearLayout a = m.section(body, "Escáner");
        m.row(a, "Fallas de todo el carro", "Frenos, carrocería, dirección y demás, con el escáner y el carro detenido. Solo lee, no borra nada", null, new Runnable() { public void run() { carFaults(); } });
        final String lastFaults = m.prefs.getString("car_faults", "");
        if (lastFaults.length() > 0) m.row(a, "Última lectura de fallas", lastFaults.substring(0, Math.max(0, lastFaults.indexOf('\n'))), "Ver", new Runnable() { public void run() {
            new TB(m, Main.dlg()).setTitle("Fallas de todo el carro").setMessage(lastFaults).setPositiveButton("OK", null).show(); } });
        m.row(a, "Presión de llantas", "Prueba: le pregunta al carro con el escáner. Solo lee", null, new Runnable() { public void run() { cx5Tires(); } });
    }

    void voicePage(LinearLayout body) {
        LinearLayout v = m.section(body, "Avisos por voz");
        cx5Alert(v, "Puerta o baúl abierto", "Al andar, mientras StradaAuto está en pantalla", CarAlerts.DOOR);
        cx5Alert(v, "Freno de mano puesto", "Al andar · sin comprobar todavía", CarAlerts.BRAKE);
        cx5Alert(v, "Cinturones", "Al andar · sin comprobar todavía", CarAlerts.BELT);
        cx5Alert(v, "Luces encendidas", "Al abrir la puerta del conductor, aunque el motor siga encendido", CarAlerts.LIGHTS);
        m.row(v, "Probar la voz", "No reemplazan los avisos del tablero", null, new Runnable() { public void run() { if (!CarAlerts.speak(m, "Los avisos por voz están listos")) m.toast("Falta un motor de voz en la pantalla"); } });
    }

    private void cx5Alert(LinearLayout card, String title, String sub, final String key) {
        m.toggle(card, title, sub, CarAlerts.on(m.prefs, key), new Main.IntCb() { public void on(int i) { m.prefs.edit().putBoolean(key, i == 1).apply(); m.showSettings(m.settingsCat); } });
    }

    /**
     * Consumo desde que se encendió el carro. El carro no lo informa por el CAN: lo calcula el escáner con el motor, y se
     * corrige con el factor «cx5_trip_cal» que sale de comparar un viaje con el tablero.
     */
    String tripFuelText() {
        return CarFuel.text(tripL100(), unit());
    }

    /** Lo mismo, en litros cada 100 km; NaN = sin dato. */
    float tripL100() { return Obd.running() && Obd.AVG.has() && Obd.tripFresh() ? Obd.AVG.value * m.prefs.getFloat("cx5_trip_cal", 1f) : Float.NaN; }

    private String cx5TripRow() { return tripFuelText() + (m.prefs.contains("cx5_trip_cal") || !Obd.AVG.has() ? "" : " · sin ajustar"); }

    private void cx5TripCal() {
        if (!Obd.running() || !Obd.AVG.has() || Obd.tripKm() < 10) { m.toast("Hace falta un viaje de al menos 10 km con el escáner conectado"); return; }
        if (!m.cx5Stopped()) { m.toast("Con el carro detenido"); return; }
        final int u = unit();
        final float raw = Obd.AVG.value;
        m.askText(I18n.t("Promedio de este mismo viaje según el tablero") + " (" + CarFuel.UNITS[u] + ")", "", new Main.TextCb() { public void on(String x) {
            float v;
            try { v = Float.parseFloat(x.trim().replace(',', '.')); } catch (Throwable e) { m.toast("Escribe un número válido"); return; }
            float k = CarFuel.toL100(v, u) / raw;
            if (Float.isNaN(k) || k < 0.4f || k > 2.5f) { m.toast("Ese número no cuadra con este viaje. Revísalo"); return; }
            m.prefs.edit().putFloat("cx5_trip_cal", k).apply();
            m.toast("Listo");
            m.rebuild();
            if (m.settingsView != null) m.showSettings(m.settingsCat);
        }});
    }

    private CarScan scan;

    void cancelScan() {
        if (scan != null) scan.cancel();
        scan = null;
    }

    void carFaults() { startScan(false); }
    private void cx5Tires() { startScan(true); }

    private void startScan(final boolean tires) {
        if (!CarProfile.has(m, CarProfile.MODULES)) return;
        if (!Obd.running() || !(tires ? Obd.SPEED : Obd.RPM).has()) {
            m.toast(tires ? "Hace falta el escáner conectado y el motor encendido" : "Hace falta el escáner conectado y el carro encendido");
            return;
        }
        if (!m.cx5Stopped()) { m.toast("Con el carro detenido"); return; }
        if (scan != null) return;
        final CarScan job = CarScan.request(tires);
        if (job == null) { m.toast("Esperando al carro…"); return; }
        scan = job;
        m.toast(tires ? "Preguntando al carro…" : "Preguntando a los computadores del carro. La primera vez tarda hasta dos minutos…");
        m.h.postDelayed(new Runnable() { public void run() {
            if (scan != job) return;
            if (!job.finished) {
                if (m.currentKmh() >= 5) job.moving = true;
                if (!job.expired()) { m.h.postDelayed(this, 700); return; }
                job.cancel();
            }
            scan = null;
            String r = job.cancelled ? null : job.result;
            if (!tires && r != null && r.length() > 0) {
                String date = new java.text.SimpleDateFormat("d/MM/yyyy HH:mm", java.util.Locale.US).format(new java.util.Date());
                m.prefs.edit().putString("car_faults", date + "\n\n" + r).apply();
            }
            if (m.isFinishing() || !CarPages.showing(m, CarPages.SCAN)) return;
            if (!tires) m.showSettings(m.settingsCat);
            if (r == null && job.moving) r = I18n.t("Se detuvo porque el carro empezó a andar.");
            if (r == null) r = I18n.t(tires ? "El escáner no respondió. Inténtalo otra vez." : "El escáner no terminó de responder. Inténtalo otra vez.");
            new TB(m, Main.dlg()).setTitle(tires ? "Presión de llantas" : "Fallas de todo el carro").setMessage(r).setPositiveButton("OK", null).show();
        } }, 700);
    }

    /** Estado que se actualiza solo mientras se ve «Estado y consumo» (antes quedaba como estaba al abrir la página). */
    private TextView cx5FuelTv, cx5TempTv, cx5DoorsTv, cx5TripTv;

    void cx5LivePaint() {
        if (!CarPages.showing(m, CarPages.STATE)) return;
        if (cx5FuelTv != null) cx5FuelTv.setText(I18n.t(MazdaCar.fuelText(unit())));
        if (cx5TempTv != null) cx5TempTv.setText(I18n.t(MazdaCar.coolantText()));
        if (cx5TripTv != null) cx5TripTv.setText(I18n.t(cx5TripRow()));
        if (cx5DoorsTv != null) cx5DoorsTv.setText(I18n.t(MazdaCar.doorsText()));
    }

    /** El texto del valor de la última fila de la tarjeta, o null. */
    static TextView lastValue(LinearLayout card) {
        LinearLayout r = lastRow(card);
        View v = r == null ? null : r.getChildAt(r.getChildCount() - 1);
        return v instanceof TextView ? (TextView) v : null;
    }

    /** Lo mismo cuando la fila se toca: el valor va antes de la flecha. */
    private static TextView valueOf(LinearLayout card) {
        LinearLayout r = lastRow(card);
        View v = r != null && r.getChildCount() > 2 ? r.getChildAt(r.getChildCount() - 2) : null;
        return v instanceof TextView ? (TextView) v : null;
    }

    private static LinearLayout lastRow(LinearLayout card) {
        for (int i = card.getChildCount() - 1; i >= 0; i--) if (card.getChildAt(i) instanceof LinearLayout) return (LinearLayout) card.getChildAt(i);
        return null;
    }

    private void cx5Later(long ms) {
        m.h.postDelayed(new Runnable() { public void run() { if (CarPages.showing(m, CarPages.STATE)) m.showSettings(m.settingsCat); } }, ms);
    }
}
