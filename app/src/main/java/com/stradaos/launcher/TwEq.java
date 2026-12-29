package com.stradaos.launcher;

import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.util.Log;

import java.util.Locale;

/**
 * Fork: el sonido de las pantallas Topway, SOLO para leer. Se pregunta con 255, como lo hacen la radio de fábrica y NavRadio+:
 * 0x010A trae la versión del controlador y 0x0203 el volumen. 0x0101, los ajustes del ecualizador, solo se escucha: que 255 sea ahí una
 * pregunta no se ha visto en ninguna app de esta pantalla. No se manda ningún cambio: cada chip lleva sus
 * propios números, y uno equivocado puede dañar los parlantes. Que ese mensaje dice el chip se supo por el proyecto
 * https://github.com/StqltHD/topway-ak7604-dsp (TS18); en la TS10S está sin comprobar.
 */
final class TwEq {
    private TwEq() { }

    private static final int MSG_EQ = 0x0101, MSG_VERSION = 0x010A, MSG_VOLUME = 0x0203, ASK = 0xFF;

    private static TwLink link;
    private static boolean failed;
    /** Lo que informó la unidad; «» o -1 = nada todavía. */
    static String version = "";
    static int volume = -1, volumeMax = -1;
    private static String raw = "";
    /** Se llama en el hilo principal cuando llega algo nuevo. */
    static Runnable onChange;

    static void ask() {
        if (link == null && !failed && Tw.present) failed = (link = TwLink.open("TwEq", "sonido", handler, MSG_EQ, MSG_VERSION, MSG_VOLUME)) == null;
        if (link == null) return;
        link.write(MSG_VERSION, ASK);
        link.write(MSG_VOLUME, ASK);
    }

    /** El código del chip: la cuarta letra del cuarto grupo de la versión, como la lee la app de fábrica (com.tw.eq); 0 = no se sabe. */
    static char chipCode(String v) {
        String[] p = v.split("-");
        return p.length < 4 || p[3].length() < 4 ? 0 : p[3].charAt(3);
    }

    /** «ROHM», «AK7604» o «código N»; null = no se sabe. */
    static String chip(String v) {
        char k = chipCode(v);
        return k == 0 ? null : k == '6' ? "ROHM" : k == '8' ? "AK7604" : "código " + k;
    }

    private static final Handler handler = new Handler(Looper.getMainLooper()) {
        @Override public void handleMessage(Message m) {
            if (m.what == MSG_VERSION && m.obj instanceof String) {
                String v = ((String) m.obj).trim();
                Log.i("TwEq", "versión " + m.arg1 + " " + m.arg2 + ": " + v);
                if (m.arg1 != 0 || v.equals(version)) return;
                version = v;
            } else if (m.what == MSG_VOLUME) {
                int max = m.arg2 & 0x7FFFFFFF;   // el bit más alto es otra señal: 0x8000001E es un máximo de 30
                if (m.arg1 == volume && max == volumeMax) return;
                volume = m.arg1;
                volumeMax = max;
                Log.i("TwEq", "volumen " + volume + " de " + volumeMax);
            } else if (m.what == MSG_EQ && m.obj instanceof byte[]) {
                StringBuilder o = new StringBuilder();
                for (byte b : (byte[]) m.obj) o.append(String.format(Locale.US, "%02X ", b & 0xFF));
                if (o.toString().equals(raw)) return;
                raw = o.toString();
                Log.i("TwEq", "ajustes " + m.arg1 + " " + m.arg2 + ": " + raw);
            } else return;
            if (onChange != null) onChange.run();
        }
    };
}
