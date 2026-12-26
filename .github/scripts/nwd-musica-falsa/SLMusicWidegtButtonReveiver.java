package com.visualframe.nwdmusic;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/** Solo para la regresión (2.56.1): anota (etiqueta NWDMFALSO) cada botón del widget: 0 siguiente, 1 anterior, 2 play/pausa. */
public class SLMusicWidegtButtonReveiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Log.i("NWDMFALSO", c.getPackageName() + ": boton " + i.getIntExtra("extra_button", -1));
    }
}
