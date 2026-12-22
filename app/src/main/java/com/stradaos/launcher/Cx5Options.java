package com.stradaos.launcher;

import java.util.ArrayList;
import java.util.List;

/**
 * Fork Strada CX-5: qué significa cada opción del carro (perfil CAN 558, archivo CarSettingConfig.xml). SOLO PARA VER.
 * Cada línea: título | mensaje | byte | bit bajo | bit alto | valores separados por coma (o «=N» para un número centrado).
 * Comparado con la app de fábrica el 22-dic-2026: limpiaparabrisas, bloqueo, desbloqueo, volumen de punto ciego y tablero
 * proyectado. Lo demás sale del archivo, que se equivoca al menos en Bose. Lo del mensaje 0x0E no está: el carro no responde.
 */
final class Cx5Options {
    private Cx5Options() { }

    static final String[] GROUPS = {"Seguros y puertas", "Luces", "Tablero proyectado", "Frenado y punto ciego", "Carril", "Límite de velocidad"};

    private static final String[][] T = {
        {
            "Bloqueo automático|09|0|4|6|Apagado,Al arrancar,Al arrancar y abrir al parar,Al salir de Parqueo,Al salir de P y abrir al volver a P",
            "Volver a bloquear después de|09|0|0|1|30,60,90",
            "Al desbloquear se abren|09|1|7|7|Todas las puertas,Primero la del conductor",
            "Bloqueo al alejarse|09|1|6|6|Apagado,Encendido",
            "Volumen al cerrar sin llave|09|0|2|3|Apagado,Bajo,Medio,Alto",
            "Limpiaparabrisas automático|09|0|7|7|Apagado,Encendido",
        }, {
            "Direccionales de tres destellos|09|1|5|5|Apagado,Encendido",
            "Volumen de las direccionales|09|1|4|4|Bajo,Alto",
            "Luz interior con puerta abierta|09|1|2|3|10 min,30 min,60 min",
            "Luz interior al cerrar|09|1|0|1|7.5 s,15 s,30 s,60 s",
            "Aviso de luces encendidas|09|3|6|7|Apagado,Bajo,Alto",
            "Apagado de los faros|09|3|3|5|Apagado,30 s,60 s,90 s,120 s",
            "Sensibilidad de faros automáticos|09|3|0|2|Oscuro,Medio oscuro,Medio,Medio claro,Claro",
            "Faros adaptativos|09|2|7|7|Apagado,Encendido",
            "Control de luces altas|0D|0|6|6|Apagado,Encendido",
            "Luces al llegar a casa|0D|0|3|5|Apagado,30 s,60 s,90 s,120 s",
        }, {
            "Tablero proyectado|09|2|5|5|Apagado,Encendido",
            "Altura|09|4|0|7|=13",
            "Brillo|09|2|6|6|Automático,Manual",
            "Ajuste de brillo|09|5|0|7|=20",
            "Calibración|09|6|0|7|=2",
            "Navegación en el tablero|09|2|4|4|Apagado,Encendido",
        }, {
            "Frenado en ciudad (SCBS)|09|2|3|3|Apagado,Encendido",
            "Modo SBS/SCBS|09|7|7|7|Apagado,Encendido",
            "Distancia de aviso SBS/SCBS|09|7|6|6|Cerca,Lejos",
            "Volumen de aviso SBS/SCBS|09|7|4|5|Apagado,Bajo,Alto",
            "Aviso de distancia (DRSS)|09|7|3|3|Apagado,Encendido",
            "Distancia del aviso DRSS|09|7|1|2|Cerca,Media,Lejos",
            "Punto ciego (BSM)|0D|0|7|7|Apagado,Encendido",
            "Volumen de punto ciego|09|2|0|1|Apagado,Bajo,Alto",
        }, {
            "Corrección de carril|0D|0|1|1|Apagado,Encendido",
            "Momento de la corrección|0D|0|0|0|Temprano,Tarde",
            "Sensibilidad|0D|1|6|7|Baja,Media,Alta",
            "Aviso de salida de carril|0D|1|5|5|Apagado,Encendido",
            "Tipo de aviso|0D|1|3|4|Vibración,Pitido,Sonido de vibración",
            "Intensidad del aviso|0D|1|1|2|Baja,Media,Alta",
        }, {
            "Mostrar el límite|0D|2|7|7|Apagado,Encendido",
            "Tipo de aviso|0D|2|5|6|Solo mostrar,Visual,Sonido y visual",
            "Avisar al pasar por|0D|2|3|4|0 km/h,5 km/h,10 km/h",
        },
    };

    /** Lo que se comparó con la app de fábrica; el resto lleva «sin comprobar». */
    private static final List<String> CHECKED = java.util.Arrays.asList("Bloqueo automático", "Volver a bloquear después de", "Al desbloquear se abren",
        "Volumen al cerrar sin llave", "Limpiaparabrisas automático", "Altura", "Brillo", "Ajuste de brillo", "Calibración",
        "Navegación en el tablero", "Volumen de punto ciego");

    /** «Título: valor» de cada opción del grupo, según lo último que informó el carro. */
    static String[] list(int group) {
        List<String> out = new ArrayList<String>();
        for (String l : T[group]) {
            String[] p = l.split("\\|");
            out.add(I18n.t(p[0]) + "\n" + value(p) + (CHECKED.contains(p[0]) ? "" : " · sin comprobar"));
        }
        return out.toArray(new String[0]);
    }

    private static String value(String[] p) {
        byte[] d = Cx5Car.settings(Integer.parseInt(p[1], 16));
        int n = Integer.parseInt(p[2]), lo = Integer.parseInt(p[3]), hi = Integer.parseInt(p[4]);
        if (d == null || n >= d.length) return "Sin confirmar";
        int v = (d[n] & 0xFF) >> lo & (1 << hi - lo + 1) - 1;
        if (p[5].startsWith("=")) return String.valueOf(v - Integer.parseInt(p[5].substring(1)));
        String[] o = p[5].split(",");
        return v < o.length ? o[v] : "Valor desconocido (" + v + ")";
    }
}
