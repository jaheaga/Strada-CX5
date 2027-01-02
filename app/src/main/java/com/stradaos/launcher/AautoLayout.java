package com.stradaos.launcher;

/** Fork: las medidas del tema Aauto: dónde van la barra de apps, el mapa y las tarjetas de música y del carro. Parte del tema de vickoc911 (PR #142). */
final class AautoLayout {
    private final Main main;   // no «m»: aquí m es el margen

    AautoLayout(Main main) { this.main = main; }

    private boolean aaRailLeft;
    float aaRailX, aaRailY, aaRailW, aaRailH;
    float aaRailTop, aaRailEnd;   // la barra: de dónde a dónde va
    float aaTopX, aaTopY, aaTopW, aaPlX, aaPlY, aaPlW, aaPlH, aaSpX, aaSpY, aaSpW, aaSpH;
    boolean aaMapCard;       // el mapa propio mide lo mismo que la ventana de Waze o Maps
    float aaMapX, aaMapW;    // el espacio entre la barra de apps y las tarjetas; adentro va la ventana
    static final float cbTopH = 38;   // alto de la fila de arriba
    float mapX, mapY, mapW, mapH;     // el mapa; Main los copia a los suyos

    /** Alto de la barra de estado de Android, en píxeles; 0 = no se sabe. */
    int statusBarPx() {
        try {
            int id = main.getResources().getIdentifier("status_bar_height", "dimen", "android");
            return id != 0 ? main.getResources().getDimensionPixelSize(id) : 0;
        } catch (Throwable e) { return 0; }
    }

    /**
     * Aire a cada lado de la ventana del mapa, en dp. Android se queda con los toques a unos 30 dp de la ventana, y ahí solo hay
     * bordes de tarjetas; del lado de la barra de apps se deja más, para que sus íconos respondan (medido en el carro: 16 dp).
     */
    int aaMapPad(boolean left) {
        boolean rail = !main.noDock && aaRailLeft == left, col = main.showPlayer && main.playerLeft == left;
        return rail && !col ? 16 : 5;
    }

    /** Aauto: margen de 10, barra lateral al costado (izquierda por defecto) y el resto para el mapa y la columna. */
    void aautoMetrics(float W0, float H, boolean shortVertical) {
        aaMapCard = false;
        float m = 4, gap = 4;

        // Márgenes exclusivos para el dock vertical:
        float dockEdgePad = 2; // Espacio entre el borde de la pantalla y el dock (antes usaba 'm')
        float dockMapGap = 4;  // Espacio entre el dock y el mapa (antes usaba 'gap')
        float aaDockW = Main.RAIL * 0.6f;

        aaRailLeft = !"right".equals(main.prefs.getString("rail_side", "auto"));
        float railW = main.noDock ? 0 : aaDockW;
        float cx0 = aaRailLeft ? dockEdgePad + railW + (main.noDock ? 0 : dockMapGap) : m;
        float cx1 = aaRailLeft ? W0 - m : W0 - dockEdgePad - railW - (main.noDock ? 0 : dockMapGap);

        boolean topRow = main.noDock || !main.showPlayer;
        if (main.vertical) {
            aaTopX = cx0; aaTopY = 8; aaTopW = cx1 - cx0;
            float rowH = shortVertical ? 236 : 296;
            float rowY = H - m - rowH;
            aaPlX = cx0; aaPlY = rowY; aaPlH = rowH;
            if (main.showCar) {
                // La música va al lado elegido y el carro al contrario
                float plW = (cx1 - cx0 - gap) * 0.58f;
                if (main.playerLeft) {
                    aaPlX = cx0; aaPlW = plW;
                    aaSpX = cx0 + plW + gap; aaSpW = cx1 - cx0 - plW - gap;
                } else {
                    aaSpX = cx0; aaSpW = cx1 - cx0 - plW - gap;
                    aaPlX = cx0 + aaSpW + gap; aaPlW = plW;
                }
                aaSpY = rowY; aaSpH = rowH;
            } else {
                aaPlW = cx1 - cx0;
                aaSpX = cx0; aaSpY = rowY; aaSpW = 0; aaSpH = 0;
            }
            mapX = cx0; mapY = topRow ? aaTopY + cbTopH + gap : m; mapW = cx1 - cx0;
            mapH = Math.max(120, rowY - gap - mapY);
        } else {
            // La columna de tarjetas (fila de arriba + música + carro abajo) va al lado elegido en
            // «Reproductor de música» (player_side); el mapa ocupa el resto.
            float rcW = (cx1 - cx0 - gap) * (2f / 6f), rcH = H - 2 * m;
            float rcX = main.playerLeft ? cx0 : cx1 - rcW;
            aaTopX = rcX; aaTopY = m; aaTopW = rcW;
            float carH = main.showCar ? (rcH - gap) / 4f : 0;
            float mediaY = topRow ? m + cbTopH + gap : m;
            // fork (idea del dueño): con Waze o Maps en el inicio, la música empieza a la misma altura que esa ventana y la
            // franja de arriba queda para la hora y los avisos de Android, que si no caen encima de la carátula
            if (!topRow && main.mapAppSet() && MapWin.possible()) mediaY = Math.max(m, statusBarPx() / main.s);
            aaSpX = rcX; aaSpY = H - m - carH; aaSpW = rcW; aaSpH = carH;
            aaPlX = rcX; aaPlY = mediaY; aaPlW = rcW;
            aaPlH = rcH - (mediaY - m) - (main.showCar ? gap + carH : 0);
            float mapL = main.playerLeft ? rcX + rcW + gap : cx0;
            float mapR = main.playerLeft ? cx1 : rcX - gap;
            mapX = aaMapX = mapL; mapY = m; mapW = aaMapW = mapR - mapL; mapH = rcH;
            // fork (idea del dueño): con Waze o Maps elegido, el mapa propio es una tarjeta del mismo tamaño y en el mismo lugar
            // que esa ventana (winHole): al cambiar de uno a otro no se mueve nada, y los íconos de Android no caen encima del buscador
            aaMapCard = !topRow && main.mapAppSet() && MapWin.possible();
            if (aaMapCard) {
                float d = main.getResources().getDisplayMetrics().density / main.s;
                mapX += aaMapPad(true) * d;
                mapW -= (aaMapPad(true) + aaMapPad(false)) * d;
                mapY = Math.max(8 * d, statusBarPx() / main.s);
                mapH = Math.max(120, H - 8 * d - mapY);
                // la tarjeta del carro termina a la par del mapa, con el mismo aire arriba que hay entre el mapa y la música, que no cambia
                if (main.showCar) {
                    aaSpY = aaPlY + aaPlH + gap + 5 * d;
                    aaSpH = mapY + mapH - aaSpY;
                }
            }
        }
        if (!main.noDock) {
            aaRailX = aaRailLeft ? dockEdgePad : W0 - dockEdgePad - aaDockW;
            aaRailY = m; aaRailW = aaDockW; aaRailH = H - 2 * m;
            aaRailTop = aaRailY; aaRailEnd = aaRailY + aaRailH;
            if (aaMapCard) {
                // fork (idea del dueño): la barra va a la altura del mapa; la hora queda afuera, en la franja de los
                // íconos de Android. Más ancha, con el aire que se le deja a la ventana del mapa: quedan 9 entre las dos, como al otro lado
                aaRailTop = mapY; aaRailEnd = mapY + mapH;
                if (aaMapPad(aaRailLeft) > 5) {   // con las otras tarjetas al lado no hay de dónde
                    // en otra pantalla ese aire mide distinto: nunca se mete bajo el mapa
                    aaRailW = aaDockW + Math.max(0, Math.min(14, aaMapPad(aaRailLeft) * main.getResources().getDisplayMetrics().density / main.s - 6));
                    aaRailX = aaRailLeft ? 3 : W0 - 3 - aaRailW;
                }
            }
        }
    }
}
