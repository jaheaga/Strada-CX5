package com.stradaos.launcher;

import android.util.Log;

import java.util.ArrayList;
import java.util.List;

/**
 * Fork: los ganchos de prueba de lo nuestro (am start … --es prueba …). Main los llama solo en la versión de pruebas; los que comparten
 * algo con los de StradaOS siguen allá.
 */
final class CarHooks {
    private CarHooks() { }

    /** true si la página de Ajustes que se está viendo tiene que seguir abierta con este gancho. */
    static boolean keeps(Main m, String v) { return m.settingsCat == Main.C_CAR && (v.startsWith("carro-ver:") || v.matches("carro:[0-9]+,[0-9]+,[0-9]+")); }

    /** true si era uno de estos. */
    static boolean run(Main m, String v) {
        if (v.startsWith("obd-repite:")) Elm.Demo.repeat = v.endsWith("1");               // el escáner repite lo último
        else if (v.startsWith("obd-aire:")) Elm.Demo.air = Integer.parseInt(v.substring(9));   // qué tan caliente va el aire de admisión
        else if (v.startsWith("obd-dato:")) { for (Obd.Sensor x : Obd.ALL) if (x.key.equals(v.substring(9))) Log.i("StradaOBD", "dato " + x.key + ": " + x.full() + ", nivel " + x.level); }
        else if (v.startsWith("vin:")) CarProfile.heard(m, v.substring(4));                // uno inventado, como si lo leyera el escáner
        else if (v.startsWith("estilo-musica:")) { m.prefs.edit().putInt("aa_media_style", Integer.parseInt(v.substring(14))).apply(); m.rebuild(); }
        else if ("fallas".equals(v)) { CarPages.open(m, CarPages.SCAN); m.carInfo.carFaults(); }
        else if (v.matches("carro:[0-9]+,[0-9]+,[0-9]+")) { int[] q = ints(v.substring(6)); m.carSettings.carSet(q[0], q[1], q[2]); }
        else if ("tarjeta-carro".equals(v)) Log.i("Cx5Car", "tarjeta en pantalla: " + (m.carCardData.aaCarCard == null ? "foto" : m.carCardData.aaCarCard.text()));
        else if (v.startsWith("carro-ver:")) {                                             // lo que dice la página de esa opción
            int[] q = ints(v.substring(10));
            Log.i("Cx5Car", "opción en pantalla: " + MazdaOptions.choice(q[0], q[1]) + "|" + CarSets.note(q[0], q[1]));
        } else if (v.startsWith("barra:")) {                                               // barra:fn:radio,fn:files=Documentos,app:paquete/Actividad
            List<String[]> l = new ArrayList<String[]>();
            for (String b : v.substring(6).split(",")) l.add(new String[]{b.split("=")[0], b.contains("=") ? b.split("=")[1] : ""});
            m.dockList.aaDockSave(l, null);
        } else if ("movil-qr".equals(v)) MovilPage.pair(m);
        else if (v.startsWith("movil-andar")) {   // movil-andar | movil-andar:otro (empieza otro viaje)
            for (int i = 0; i < 4; i++) MovilViajes.rode(1100, 180000, i == 0 && v.endsWith("otro"), MovilConexion.connected(), System.currentTimeMillis() + i);
        } else if ("movil-info".equals(v)) Log.i("StradaMovil", "reunión " + java.util.Arrays.toString(MovilReunion.row()));
        else if (v.startsWith("movil-reunion:")) {                                         // movil-reunion:Google Meet=título, como si lo dijera el celular; vacío, terminó
            String[] q = v.substring(14).split("=", 2);
            MovilReunion.set(m, q[0].length() > 0, q[0], q.length > 1 ? q[1] : "");
        } else if (v.startsWith("prestado:")) PrestadoPage.test(m, v.substring(9));
        else return false;
        return true;
    }

    private static int[] ints(String s) {
        String[] q = s.split(",");
        int[] n = new int[q.length];
        for (int i = 0; i < n.length; i++) n[i] = Integer.parseInt(q[i]);
        return n;
    }
}
