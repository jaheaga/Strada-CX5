package com.visualframe.nwdmusic;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.acloud.newinterface.MusicBean;

/**
 * Solo para la regresión (2.56.1, Jeffer): manda los avisos como MediaPlaybackService.notifyChange de la «Música» NWD.
 * am broadcast -f 32 -n PAQUETE/com.visualframe.nwdmusic.Mando --es titulo T --es artista A --ei suena 1 [--es ruta R] [--ei vacio 1]
 * «vacio 1» = el objeto va en null, como el primer aviso al arrancar (el único que StradaOS recibía).
 */
public class Mando extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Intent n = new Intent("com.android.music.metachanged");
        n.addFlags(0x01000000);
        boolean vacio = i.getIntExtra("vacio", 0) == 1;
        MusicBean b = null;
        if (!vacio) {
            b = new MusicBean();
            b.titulo = i.getStringExtra("titulo");
            b.artista = i.getStringExtra("artista");
            b.ruta = i.hasExtra("ruta") ? i.getStringExtra("ruta") : "/storage/usb/" + b.titulo;
        }
        n.putExtra("playmode", 2);
        n.putExtra("id", b);
        n.putExtra("artist", vacio ? null : i.getStringExtra("artista"));
        n.putExtra("album", vacio ? null : "Album");
        n.putExtra("track", i.getStringExtra("titulo"));
        n.putExtra("playing", i.getIntExtra("suena", 0) == 1);
        n.putExtra("cur_index", 1);
        c.sendBroadcast(n);
    }
}
