package com.stradaos.launcher;

import java.util.List;

/**
 * Fork StradaAuto: qué significa cada opción del carro (perfil CAN 558, archivo CarSettingConfig.xml). Cada línea:
 * título | mensaje | byte | bit bajo | bit alto | valores separados por coma (o «=N» para un número centrado) | código de envío.
 * Solo las que llevan código de envío se pueden cambiar; son de comodidad. Frenado, punto ciego, carril, límite y luces altas
 * no lo llevan a propósito. El 0x14 no se debe usar nunca: en el archivo es a la vez luz ambiental y frenado en ciudad.
 * Comparado con la app de fábrica el 22-dic-2026: limpiaparabrisas, bloqueo, desbloqueo, volumen de punto ciego y tablero
 * proyectado. Lo demás sale del archivo, que se equivoca al menos en Bose. Lo del mensaje 0x0E no está: el carro no responde.
 */
final class MazdaOptions {
    private MazdaOptions() { }

    static final String[] GROUPS = {"Seguros y puertas", "Luces", "Tablero", "Frenado y punto ciego", "Carril", "Límite de velocidad"};

    private static final String[][] T = {
        {
            "Bloqueo automático|09|0|4|6|Apagado,Al arrancar,Al arrancar y abrir al parar,Al salir de Parqueo,Al salir de P y abrir al volver a P|02",
            "Volver a bloquear después de|09|0|0|1|30 (s o min),60 (s o min),90 (s o min)|03",
            "Al desbloquear se abren|09|1|7|7|Todas las puertas,Primero la del conductor|04",
            "Bloqueo al alejarse|09|1|6|6|Apagado,Encendido|05",
            "Volumen al cerrar sin llave|09|0|2|3|Apagado,Bajo,Medio,Alto|01",
            "Limpiaparabrisas automático|09|0|7|7|Apagado,Encendido|00",
        }, {
            "Direccionales de tres destellos|09|1|5|5|Apagado,Encendido|06",
            "Volumen de las direccionales|09|1|4|4|Bajo,Alto|07",
            "Luz interior con puerta abierta|09|1|2|3|10 min,30 min,60 min|08",
            "Luz interior al cerrar|09|1|0|1|7.5 s,15 s,30 s,60 s|09",
            "Aviso de luces encendidas|09|3|6|7|Apagado,Bajo,Alto|0B",
            "Apagado de los faros|09|3|3|5|Apagado,30 s,60 s,90 s,120 s|0C",
            "Sensibilidad de faros automáticos|09|3|0|2|Oscuro,Medio oscuro,Medio,Medio claro,Claro|0D",
            "Faros adaptativos|09|2|7|7|Apagado,Encendido",
            "Control de luces altas|0D|0|6|6|Apagado,Encendido",
            "Luces al llegar a casa|0D|0|3|5|Apagado,30 s,60 s,90 s,120 s|21",
        }, {
            "Tablero proyectado|09|2|5|5|Apagado,Encendido|11",
            "Altura|09|4|0|7|=13",
            "Brillo|09|2|6|6|Automático,Manual|0F",
            "Ajuste de brillo|09|5|0|7|=20",
            "Calibración|09|6|0|7|=2",
            "Navegación en el tablero|09|2|4|4|Apagado,Encendido|12",
            "Reiniciar el promedio con el Trip A|09|2|2|2|Apagado,Encendido|16",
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
    private static final List<String> CHECKED = java.util.Arrays.asList("Bloqueo automático", "Volver a bloquear después de", "Al desbloquear se abren", "Direccionales de tres destellos", "Volumen de las direccionales",
        "Volumen al cerrar sin llave", "Limpiaparabrisas automático", "Altura", "Brillo", "Ajuste de brillo", "Calibración",
        "Navegación en el tablero", "Volumen de punto ciego");

    /** Los grupos desde este son ayudas de manejo: solo para ver, por seguridad. */
    static final int SAFETY = 3;

    /** Nadie lo ha comparado todavía con lo que hace el carro. */
    static boolean checked(int group, int i) { return CHECKED.contains(title(group, i)); }

    static int size(int group) { return T[group].length; }
    static String title(int group, int i) { return T[group][i].split("\\|")[0]; }

    /** Lo último que informó el carro, con «sin comprobar» si nadie lo ha comparado todavía. */
    static String text(int group, int i) {
        String[] p = T[group][i].split("\\|");
        int v = value(p);
        if (v < 0 || MazdaCar.old(message(group, i))) return "Sin confirmar";
        String[] o = p[5].split(",");
        String t = p[5].startsWith("=") ? String.valueOf(v - Integer.parseInt(p[5].substring(1))) : v < o.length ? o[v] : "Valor desconocido (" + v + ")";
        return CHECKED.contains(p[0]) ? t : t + " · sin comprobar";
    }

    /** El nombre del valor actual, sin más. */
    static String choice(int group, int i) {
        String[] o = choices(group, i);
        int v = current(group, i);
        return o == null || v < 0 ? "—" : v < o.length ? o[v] : "Valor desconocido (" + v + ")";
    }

    /** Valor actual, o -1 si el carro no lo ha informado. */
    static int current(int group, int i) { return value(T[group][i].split("\\|")); }

    /** Lo que se puede elegir; null = solo para ver. */
    static String[] choices(int group, int i) {
        String[] p = T[group][i].split("\\|");
        return p.length > 6 ? p[5].split(",") : null;
    }

    /** Mensaje en el que el carro informa esa opción. */
    static int message(int group, int i) { return Integer.parseInt(T[group][i].split("\\|")[1], 16); }

    static int code(int group, int i) {
        String[] p = T[group][i].split("\\|");
        return p.length > 6 ? Integer.parseInt(p[6], 16) : -1;
    }

    /** Única puerta de salida: el código tiene que estar en la tabla como opción que se puede cambiar, con un valor que exista. */
    static boolean allowed(int code, int value) {
        for (String[] g : T) for (String l : g) {
            String[] p = l.split("\\|");
            if (p.length > 6 && Integer.parseInt(p[6], 16) == code) return value >= 0 && value < p[5].split(",").length;
        }
        return false;
    }

    private static int value(String[] p) {
        byte[] d = MazdaCar.settings(Integer.parseInt(p[1], 16));
        int n = Integer.parseInt(p[2]), lo = Integer.parseInt(p[3]), hi = Integer.parseInt(p[4]);
        return d == null || n >= d.length ? -1 : (d[n] & 0xFF) >> lo & (1 << hi - lo + 1) - 1;
    }
}
