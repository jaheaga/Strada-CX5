package com.bt.bc03;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.util.Log;

/**
 * 2.55.1 (#157), solo para la regresión: imita el servicio Bluetooth de fábrica NWD (com.bt.bc03.BTService, interfaz
 * com.bt.BTFeature). Anota en el registro (etiqueta NWDFALSO) cada playControl que le llega: 0 = play/pausa,
 * 2 = siguiente, 3 = anterior. Con «build.sh SALIDA.apk com.nwd.bt.music» la misma app hace de «Musica BT».
 */
public class BTService extends Service {
    @Override public IBinder onBind(Intent i) {
        Log.i("NWDFALSO", getPackageName() + ": onBind " + (i != null ? i.getAction() : null));
        return new Binder() {
            @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws android.os.RemoteException {
                if (code == 23) {
                    data.enforceInterface("com.bt.BTFeature");
                    Log.i("NWDFALSO", getPackageName() + ": playControl " + data.readInt());
                    if (reply != null) { reply.writeNoException(); reply.writeInt(1); }
                    return true;
                }
                return super.onTransact(code, data, reply, flags);
            }
        };
    }
}
