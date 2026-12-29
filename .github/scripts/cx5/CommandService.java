package com.tw.service.xt;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;

/** El servicio de comandos de la unidad: 23 play/pausa, 24 anterior, 25 siguiente. Se los pasa a la com.tw.bt simulada. */
public class CommandService extends Service {
    @Override public IBinder onBind(Intent i) {
        return new Binder() { @Override protected boolean onTransact(int code, Parcel d, Parcel r, int f) throws android.os.RemoteException {
            if (code < 23 || code > 25) return super.onTransact(code, d, r, f);
            sendBroadcast(new Intent("falso.tecla").putExtra("tecla", code));
            if (r != null) r.writeNoException();
            return true;
        } };
    }
}
