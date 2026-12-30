package com.stradaos.launcher;

/**
 * Fork: los computadores del CX-5 y lo que quieren decir sus fallas; los lee CarFaults. Las direcciones son las que suelen usar Ford y
 * Mazda; en este CX-5 están comprobadas 7E0, 7E1, 726 y 720.
 */
final class MazdaModules {
    private MazdaModules() { }

    static final String[][] LIST = {
        {"760", "Frenos y estabilidad"}, {"7E0", "Motor"}, {"7E1", "Caja automática"}, {"726", "Carrocería"}, {"7B7", "Carrocería trasera"}, {"720", "Tablero"},
        {"730", "Dirección eléctrica"}, {"737", "Airbags"}, {"733", "Aire acondicionado"}, {"736", "Sensores de parqueo"},
        {"764", "Radar delantero"}, {"706", "Cámara delantera"}, {"761", "Tracción AWD"}, {"731", "Llave y encendido"}, {"7A7", "Sonido"},
    };

    /** Qué parte es, dicho con palabras propias a partir del manual de taller del CX-5 2019. ▸ = además deja sin AUTO HOLD, que también exige que el freno de parqueo eléctrico esté sin fallas. */
    static final String[][] KNOWN = {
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
}
