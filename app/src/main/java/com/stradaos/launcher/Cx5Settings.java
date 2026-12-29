package com.stradaos.launcher;

import android.os.SystemClock;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Fork: la página «Mi CX-5» de los ajustes: el estado del carro, el consumo del viaje, las fallas, las llantas y los avisos por voz.
 * Se crea una vez con la pantalla (`Main`); aquí solo están sus filas, sus diálogos y sus preferencias.
 */
final class Cx5Settings {
    private final Main m;

    Cx5Settings(Main m) { this.m = m; }

    void catCx5(LinearLayout body) {
        LinearLayout a = m.section(body, "Estado");
        m.row(a, "Consumo promedio", "El del tablero: acumulado, no es de cada viaje", Cx5Car.fuelText(m.prefs.getInt("cx5_fuel", 0)), null);
        cx5FuelTv = lastValue(a);
        m.row(a, "Consumo de este viaje", "Desde que se enciende el carro, con el escáner. Para ajustarlo: pon en cero el promedio del tablero al salir y, al llegar, toca aquí y escribe lo que marca",
            cx5TripRow(), new Runnable() { public void run() { cx5TripCal(); } });
        cx5TripTv = valueOf(a);
        m.segmented(a, "Unidad de consumo", "Galón de 3,785 litros, el de Colombia", Cx5Car.FUEL_UNITS, m.prefs.getInt("cx5_fuel", 0), new Main.IntCb() { public void on(int i) {
            m.prefs.edit().putInt("cx5_fuel", i).apply(); m.showSettings(m.settingsCat);
        }});
        m.toggle(a, "Rotar los datos de la tarjeta", "El último cuadro va pasando por los vencimientos, la batería, el combustible y lo demás que informe el carro. Si algo está mal, se queda a la vista",
            m.prefs.getBoolean("cx5_rotate", true), new Main.IntCb() { public void on(int i) { m.prefs.edit().putBoolean("cx5_rotate", i == 1).apply(); }});
        m.row(a, "Temperatura del motor", "Lo informa el carro", Cx5Car.coolantText(), null);
        cx5TempTv = lastValue(a);
        m.row(a, "Puertas y baúl", null, Cx5Car.doorsText(), null);
        cx5DoorsTv = lastValue(a);
        m.row(a, "Conexión con el carro", Cx5Car.report(), "Actualizar", new Runnable() { public void run() { Cx5Car.ask(); cx5Later(2700); } });

        m.row(a, "Fallas de todo el carro", "Frenos, carrocería, dirección y demás, con el escáner y el carro detenido. Solo lee, no borra nada", null, new Runnable() { public void run() { carFaults(); } });
        final String lastFaults = m.prefs.getString("car_faults", "");
        if (lastFaults.length() > 0) m.row(a, "Última lectura de fallas", lastFaults.substring(0, Math.max(0, lastFaults.indexOf('\n'))), "Ver", new Runnable() { public void run() {
            new TB(m, Main.dlg()).setTitle("Fallas de todo el carro").setMessage(lastFaults).setPositiveButton("OK", null).show(); } });
        m.row(a, "Presión de llantas", "Prueba: le pregunta al carro con el escáner. Solo lee", null, new Runnable() { public void run() { cx5Tires(); } });

        LinearLayout v = m.section(body, "Avisos por voz");
        cx5Alert(v, "Puerta o baúl abierto", "Al andar, mientras Strada CX-5 está en pantalla", Cx5Alerts.DOOR);
        cx5Alert(v, "Freno de mano puesto", "Al andar · sin comprobar todavía", Cx5Alerts.BRAKE);
        cx5Alert(v, "Cinturones", "Al andar · sin comprobar todavía", Cx5Alerts.BELT);
        cx5Alert(v, "Luces encendidas", "Al abrir la puerta del conductor, aunque el motor siga encendido", Cx5Alerts.LIGHTS);
        m.row(v, "Probar la voz", "No reemplazan los avisos del tablero", null, new Runnable() { public void run() { if (!Cx5Alerts.speak(m, "Los avisos de Mi CX-5 están listos")) m.toast("Falta un motor de voz en la pantalla"); } });
    }

    private void cx5Alert(LinearLayout card, String title, String sub, final String key) {
        m.toggle(card, title, sub, Cx5Alerts.on(m.prefs, key), new Main.IntCb() { public void on(int i) { m.prefs.edit().putBoolean(key, i == 1).apply(); m.showSettings(m.settingsCat); } });
    }

    /**
     * Consumo desde que se encendió el carro. El carro no lo informa por el CAN: lo calcula el escáner con el motor, y se
     * corrige con el factor «cx5_trip_cal» que sale de comparar un viaje con el tablero.
     */
    String tripFuelText() {
        float v = Obd.running() && Obd.AVG.has() && Obd.tripFresh() ? Obd.AVG.value * m.prefs.getFloat("cx5_trip_cal", 1f) : Float.NaN;
        return Cx5Car.fuelText(v, m.prefs.getInt("cx5_fuel", 0));
    }

    private String cx5TripRow() { return tripFuelText() + (m.prefs.contains("cx5_trip_cal") || !Obd.AVG.has() ? "" : " · sin ajustar"); }

    private void cx5TripCal() {
        if (!Obd.running() || !Obd.AVG.has() || Obd.tripKm() < 10) { m.toast("Hace falta un viaje de al menos 10 km con el escáner conectado"); return; }
        if (!m.cx5Stopped()) { m.toast("Con el carro detenido"); return; }
        final int u = m.prefs.getInt("cx5_fuel", 0);
        final float raw = Obd.AVG.value;
        m.askText(I18n.t("Promedio de este mismo viaje según el tablero") + " (" + Cx5Car.FUEL_UNITS[u] + ")", "", new Main.TextCb() { public void on(String x) {
            float v;
            try { v = Float.parseFloat(x.trim().replace(',', '.')); } catch (Throwable e) { m.toast("Escribe un número válido"); return; }
            float k = Cx5Car.toL100(v, u) / raw;
            if (Float.isNaN(k) || k < 0.4f || k > 2.5f) { m.toast("Ese número no cuadra con este viaje. Revísalo"); return; }
            m.prefs.edit().putFloat("cx5_trip_cal", k).apply();
            m.toast("Listo");
            m.rebuild();
            if (m.settingsView != null) m.showSettings(m.settingsCat);
        }});
    }

    private boolean carFaultsAsking;

    /** Las fallas de todos los computadores del carro (CarFaults). */
    void carFaults() {
        if (!Obd.running() || !Obd.RPM.has()) { m.toast("Hace falta el escáner conectado y el carro encendido"); return; }
        if (!m.cx5Stopped()) { m.toast("Con el carro detenido"); return; }
        if (carFaultsAsking) return;
        carFaultsAsking = true;
        CarFaults.request();
        m.toast("Preguntando a los computadores del carro. La primera vez tarda hasta dos minutos…");
        final long t0 = SystemClock.elapsedRealtime();
        m.h.postDelayed(new Runnable() { public void run() {
            String r = CarFaults.result;
            float kmh = m.currentKmh();
            if (!Float.isNaN(kmh) && kmh >= 5) CarFaults.moving = true;   // sin GPS (un sótano) no se sabe, y no es lo mismo que andar
            if (r == null && SystemClock.elapsedRealtime() - t0 < 180000) { m.h.postDelayed(this, 700); return; }
            CarFaults.requested = false;
            carFaultsAsking = false;
            if (r != null) m.prefs.edit().putString("car_faults", new java.text.SimpleDateFormat("d/MM/yyyy HH:mm", java.util.Locale.US).format(new java.util.Date()) + "\n\n" + r).apply();
            if (m.isFinishing() || m.settingsView == null || m.settingsCat != Main.C_CX5) return;
            m.showSettings(m.settingsCat);   // la fila de la última lectura
            new TB(m, Main.dlg()).setTitle("Fallas de todo el carro").setMessage(r != null ? r : I18n.t("El escáner no terminó de responder. Inténtalo otra vez.")).setPositiveButton("OK", null).show();
        } }, 1500);
    }

    private boolean cx5TiresAsking;

    private void cx5Tires() {
        if (!Obd.running() || !Obd.SPEED.has()) { m.toast("Hace falta el escáner conectado y el motor encendido"); return; }
        if (!m.cx5Stopped()) { m.toast("Con el carro detenido"); return; }
        if (cx5TiresAsking) return;
        cx5TiresAsking = true;
        Cx5Tires.request();
        m.toast("Preguntando al carro…");
        final long t0 = SystemClock.elapsedRealtime();
        m.h.postDelayed(new Runnable() { public void run() {
            String r = Cx5Tires.result;
            if (r == null && SystemClock.elapsedRealtime() - t0 < 45000) { m.h.postDelayed(this, 700); return; }
            Cx5Tires.requested = false;
            cx5TiresAsking = false;
            if (m.isFinishing() || m.settingsView == null || m.settingsCat != Main.C_CX5) return;
            new TB(m, Main.dlg()).setTitle("Presión de llantas").setMessage(r != null ? r : I18n.t("El escáner no respondió. Inténtalo otra vez."))
                .setPositiveButton("OK", null).show();
        } }, 1500);
    }

    /** Estado que se actualiza solo mientras se ve Mi CX-5 (antes quedaba como estaba al abrir la página). */
    private TextView cx5FuelTv, cx5TempTv, cx5DoorsTv, cx5TripTv;

    void cx5LivePaint() {
        if (m.settingsView == null || m.settingsCat != Main.C_CX5) return;
        if (cx5FuelTv != null) cx5FuelTv.setText(I18n.t(Cx5Car.fuelText(m.prefs.getInt("cx5_fuel", 0))));
        if (cx5TempTv != null) cx5TempTv.setText(I18n.t(Cx5Car.coolantText()));
        if (cx5TripTv != null) cx5TripTv.setText(I18n.t(cx5TripRow()));
        if (cx5DoorsTv != null) cx5DoorsTv.setText(I18n.t(Cx5Car.doorsText()));
    }

    /** El texto del valor de la última fila de la tarjeta, o null. */
    static TextView lastValue(LinearLayout card) {
        for (int i = card.getChildCount() - 1; i >= 0; i--) {
            if (!(card.getChildAt(i) instanceof LinearLayout)) continue;
            LinearLayout r = (LinearLayout) card.getChildAt(i);
            View v = r.getChildAt(r.getChildCount() - 1);
            return v instanceof TextView ? (TextView) v : null;
        }
        return null;
    }

    /** Lo mismo cuando la fila se toca: el valor va antes de la flecha. */
    private static TextView valueOf(LinearLayout card) {
        for (int i = card.getChildCount() - 1; i >= 0; i--) {
            if (!(card.getChildAt(i) instanceof LinearLayout)) continue;
            LinearLayout r = (LinearLayout) card.getChildAt(i);
            View v = r.getChildCount() > 2 ? r.getChildAt(r.getChildCount() - 2) : null;
            return v instanceof TextView ? (TextView) v : null;
        }
        return null;
    }

    private void cx5Later(long ms) {
        m.h.postDelayed(new Runnable() { public void run() { if (m.settingsView != null && m.settingsCat == Main.C_CX5) m.showSettings(Main.C_CX5); } }, ms);
    }
}
