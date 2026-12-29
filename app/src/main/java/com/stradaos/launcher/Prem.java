package com.stradaos.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;

/**
 * Temas premium (2.24): el tema en uso y sus colores. Main pide aquí los colores y el fondo, así Aurora y Cobalto
 * comparten la barra de arriba, «Solo mapa», las transiciones y la barra de apps.
 */
final class Prem {
    private Prem() { }

    static final String[] IDS = {Aurora.ID, Cobalto.ID, Arco.ID, Faro.ID, Carbono.ID, Cards.ID, Cockpit.ID, Mirage.ID, Cristal.ID, Halo.ID, Aauto.ID};
    static String style = Aurora.ID;

    static boolean known(String id) { return Aurora.ID.equals(id) || Cobalto.ID.equals(id) || Faro.ID.equals(id) || Carbono.ID.equals(id) || Cards.ID.equals(id) || Cockpit.ID.equals(id) || Mirage.ID.equals(id) || Cristal.ID.equals(id) || Halo.ID.equals(id) || Arco.ID.equals(id) || Aauto.ID.equals(id); }

    /** Temas premium que se regalan a todos (lanzamiento de la 2.24). Los que vengan después se desbloquean con una donación (Fase 3). */
    static boolean free(String id) { return Aurora.ID.equals(id) || Cobalto.ID.equals(id) || Arco.ID.equals(id) || Aauto.ID.equals(id); }   // 2.55: Arco también es gratis; fork: Aauto
    /** Cuántos temas se desbloquean con donación. Con dos o más, la app ofrece sola el paquete de 8 USD por dos temas. */
    static int paidCount() {
        int n = 0;
        for (String id : IDS) if (!free(id)) n++;
        return n;
    }
    /** Solo para las pruebas en el emulador (gancho «paquete:1»): ver el paquete antes de que exista el segundo tema. */
    static boolean forceBundle;
    static boolean bundle() { return forceBundle || paidCount() >= 2; }
    static boolean cob() { return Cobalto.ID.equals(style); }
    static boolean faro() { return Faro.ID.equals(style); }
    static boolean carb() { return Carbono.ID.equals(style); }
    static boolean cards() { return Cards.ID.equals(style); }
    static boolean cockpit() { return Cockpit.ID.equals(style); }
    /** Arco (2.55, #88): el velocímetro en arco que se desliza al mapa; usa las piezas de la familia Faro como Sport Cockpit. */
    static boolean arco() { return Arco.ID.equals(style); }
    /** Mirage Glass (2.46): vidrio sobre un fondo elegido; no es de la familia Faro (arma todo con sus propias piezas). */
    static boolean mirage() { return Mirage.ID.equals(style); }
    /** Cristal (2.53): el mapa a pantalla completa con vidrio líquido encima; también arma todo con sus piezas. */
    static boolean cristal() { return Cristal.ID.equals(style); }
    /** Halo (2.57): fondo de degradado, velocímetro de aro y dos apps a la vez; también arma todo con sus piezas. */
    static boolean halo() { return Halo.ID.equals(style); }
    /** Faro, Carbono, Premium Cards y Sport Cockpit comparten el mapa limpio y las piezas de las tarjetas. */
    /** Fork: Aauto, estilo Android Auto (tema de vickoc911, PR #142 de StradaOS). */
    static boolean aauto() { return Aauto.ID.equals(style); }
    static boolean faroFam() { return faro() || carb() || cards() || cockpit() || arco() || aauto(); }
    /** Solo Aurora tiene «Solo mapa» (Cobalto y Faro son fijos). */
    static boolean mapOnlyOk() { return Aurora.ID.equals(style); }

    static String name(String id) { return Aauto.ID.equals(id) ? "Aauto" : Halo.ID.equals(id) ? "Halo" : Arco.ID.equals(id) ? "Arco" : Cobalto.ID.equals(id) ? "Cobalto" : Faro.ID.equals(id) ? "Faro" : Carbono.ID.equals(id) ? "Carbono" : Cards.ID.equals(id) ? "Premium Cards" : Cockpit.ID.equals(id) ? "Sport Cockpit" : Mirage.ID.equals(id) ? "Mirage Glass" : Cristal.ID.equals(id) ? "Cristal" : "Aurora"; }
    static String desc(String id) {
        if (Aauto.ID.equals(id))
            return "Al estilo de Android Auto: la barra de apps a un lado con la fecha, el mapa grande y, al otro lado, la música con la carátula completa y la tarjeta de tu vehículo.";
        if (Halo.ID.equals(id))
            return "Dos apps a la vez, cada una en su tarjeta: desde la barra eliges cuál va en cada lado, las muestras, las escondes, las cambias de lado o las pones una sobre otra. En una tarjeta también puedes poner el mapa de StradaOS o los videos de tu memoria. Sin tarjetas queda un tablero limpio: el velocímetro de aro iluminado con tu color, la hora en puntos, los datos de tu viaje o del motor, tus mantenimientos y la música, sobre un degradado que cambia de día, de tarde y de noche. Las apps en tarjetas necesitan Android 9 o más nuevo con ventanas libres; en las demás pantallas, las tarjetas muestran el mapa y los videos de StradaOS.";
        if (Arco.ID.equals(id))
            return "Un velocímetro grande en arco con tu color de acento: al acelerar deja una estela de luz y cada 20 km/h suelta un anillo. Deslízalo a un lado y el mapa se abre en círculo; el velocímetro queda chico encima, en la esquina que quieras y del tamaño que quieras. Debajo, tus mantenimientos (los más próximos primero, con flechas) y el reproductor con la carátula y la línea de tiempo en ola. A la derecha, Android Auto y CarPlay, el volumen y la foto de tu vehículo. Una sola barra de apps a un costado.";
        if (Cristal.ID.equals(id))
            return "El mapa a pantalla completa con vidrio líquido encima. Un panel grande con cinco pestañas: el reproductor con la carátula grande y la línea de tiempo en ola, tus mantenimientos, el clima, doce accesos a tus apps y la velocidad con los datos del motor. Pásalo de lado o escóndelo con el dedo y todo se reacomoda. Abajo, un velocímetro de rayas con el límite de la vía, y a un costado la barra de apps con la hora. En Android 9 o más nuevo también puedes ver Waze, Google Maps u otra app en el lugar del mapa.";
        if (Mirage.ID.equals(id))
            return "Tarjetas de vidrio sobre el fondo de pantalla que elijas (9 incluidos o una imagen tuya). La ventana del celular de StradaOS Link va a un costado y, sin celular, muestra el mapa en vivo. La hora, el clima, el velocímetro en sus tres estilos y el reproductor con la carátula detrás del vidrio. Toca sostenido un espacio libre del fondo para cambiarlo.";
        if (Cockpit.ID.equals(id))
            return "Un tablero en píldora con tu color de acento: el velocímetro deportivo y el mapa redondos con el logo al medio, y la hora, el clima y la fecha en su pestaña. Desliza la píldora para agrandar el mapa o ver un video. Abajo, el reproductor con la carátula redonda y tus próximos mantenimientos (cámbialos de lado). La barra de apps va a un costado o abajo.";
        if (Cards.ID.equals(id))
            return "Tarjetas sobrias en tres columnas con tu color de acento: el reproductor alto con la carátula grande (se esconde hacia un lado y el mapa se agranda), el mapa con la ciudad, la hora en grande, el clima de los próximos días y el próximo mantenimiento con tres accesos a tus apps. La barra de apps va abajo o a un costado.";
        if (Carbono.ID.equals(id))
            return "Tarjetas limpias sobre un fondo carbón con textura y una luz suave desde abajo (o gris perla en claro). Tu vehículo en grande con el velocímetro y los dos mantenimientos más cercanos, el mapa con el reproductor y el clima flotando encima, y una barra de apps tipo píldora.";
        if (Faro.ID.equals(id))
            return "Fondo carbón (o perla en claro) con un haz de luz diagonal. A la izquierda, el velocímetro y un carro visto desde arriba que enciende los faros de noche; en el centro, el mapa integrado al fondo; a la derecha, el clima por horas y tus próximos mantenimientos, con el reproductor y la barra de apps debajo.";
        return Cobalto.ID.equals(id)
            ? "Azul noche en tres columnas: el mapa se difumina hasta el reproductor de carátula redonda, y tu vehículo muestra el velocímetro arriba, su foto en el medio y el mantenimiento abajo. La temperatura va sobre el mapa."
            : "Fondo con un arco de color difuminado y granulado, tarjetas translúcidas, la hora en grande con música, vehículo y clima arriba, el mapa a lo ancho y una barra tipo píldora. El botón «Solo mapa» agranda el mapa.";
    }

    static int base(boolean l) { return halo() ? Halo.base(l) : cristal() ? Cristal.base(l) : mirage() ? Mirage.base(l) : faroFam() ? Faro.base(l) : cob() ? Cobalto.base(l) : Aurora.base(l); }
    static int glass(boolean l) { return faroFam() ? Faro.glass(l) : cob() ? Cobalto.glassTop(l) : Aurora.glass(l); }
    static int glassEdge(boolean l) { return faroFam() ? Faro.glassEdge(l) : cob() ? Cobalto.glassEdge(l) : Aurora.glassEdge(l); }
    static int pill(boolean l) { return faroFam() ? Faro.pill(l) : cob() ? Cobalto.pill(l) : Aurora.pill(l); }
    static int pillEdge(boolean l) { return faroFam() ? Faro.pillEdge(l) : cob() ? Cobalto.pillEdge(l) : Aurora.pillEdge(l); }
    static int pillIcon(boolean l) { return faroFam() ? Faro.pillIcon(l) : cob() ? Cobalto.pillIcon(l) : Aurora.pillIcon(l); }
    static int soft(boolean l) { return faroFam() ? Faro.soft(l) : cob() ? Cobalto.soft(l) : Aurora.soft(l); }
    static float mapAlpha(boolean l) { return faroFam() ? Faro.mapAlpha(l) : cob() ? Cobalto.mapAlpha(l) : Aurora.mapAlpha(l); }

    private static Bitmap cache;
    private static String cacheKey;

    /** Fondo del tema en uso a media resolución, con grano; se guarda hasta que cambie el tamaño, el modo o el tema. */
    static Bitmap background(int w, int h, boolean light, int accent) {
        if (mirage() && Mirage.app != null) {
            // Mirage Glass: el fondo elegido casi a resolución completa (es lo que más se ve) y su copia desenfocada
            String mk = style + ":" + w + "x" + h + ":" + light + ":" + Mirage.key();
            if (cache != null && !cache.isRecycled() && mk.equals(cacheKey) && Mirage.blur != null) return cache;
            Bitmap mb = Mirage.background(Math.max(64, w), Math.max(64, h), light);
            cache = mb;
            cacheKey = mk;
            return mb;
        }
        if (cristal()) {   // el mapa lo tapa todo: un color liso basta
            String ck = style + ":" + light;
            if (cache != null && !cache.isRecycled() && ck.equals(cacheKey)) return cache;
            cache = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888);
            cache.eraseColor(Cristal.base(light));
            cacheKey = ck;
            return cache;
        }
        int bw = Math.max(64, w / 2), bh = Math.max(64, h / 2);
        String key = style + (halo() ? Halo.tod : 0) + ":" + bw + "x" + bh + ":" + light + ":" + accent + ":" + Cobalto.acc;   // 2.50 (#130)
        if (cache != null && !cache.isRecycled() && key.equals(cacheKey)) return cache;
        Bitmap b;
        try {
            b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
        } catch (Throwable e) {
            b = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
            b.eraseColor(base(light));
            return b;
        }
        Canvas c = new Canvas(b);
        if (halo()) Halo.paint(c, bw, bh, light);
        else if (arco()) Arco.paint(c, bw, bh, light, accent);
        else if (cockpit()) Cockpit.paint(c, bw, bh, light, accent);
        else if (cards()) Cards.paint(c, bw, bh, light, accent);
        else if (aauto()) Aauto.paint(c, bw, bh, light, accent);
        else if (carb()) Carbono.paint(c, bw, bh, light, accent);
        else if (faro()) Faro.paint(c, bw, bh, light, accent);
        else if (cob()) Cobalto.paint(c, bw, bh, light, accent);
        else Aurora.paint(c, bw, bh, light, accent);
        if (arco()) { /* liso */ }
        else if (cockpit()) Aurora.grain(b, Cockpit.grain(light));
        else if (cards()) Aurora.grain(b, Cards.grain(light));
        else if (aauto()) Aurora.grain(b, light ? 4 : 6);
        else if (carb()) Carbono.texture(b, light);
        else if (faro()) Aurora.grain(b, Faro.grain(light)); else Aurora.grain(b, light);
        cache = b;
        cacheKey = key;
        return b;
    }
}
