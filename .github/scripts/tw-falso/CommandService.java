package com.tw.service.xt;

import android.app.Service;
import android.content.Intent;
import android.os.Binder;
import android.os.IBinder;
import android.os.Parcel;
import android.util.Log;

/**
 * 2.55.2 (Phil Gable), solo para la regresión: imita el servicio de comandos de las pantallas TW / Topway
 * (com.tw.service.xt/.CommandService, interfaz com.tw.service.xt.aidl.ITWCommandAidl). Anota en el registro (etiqueta
 * TWFALSO) cada botón que le llega: 23 = play/pausa, 24 = anterior, 25 = siguiente. Con «build.sh SALIDA.apk com.tw.bt»
 * la misma app hace de la app Bluetooth de la TW (StradaOS solo mira que com.tw.bt esté instalada).
 */
public class CommandService extends Service {
    @Override public IBinder onBind(Intent i) {
        Log.i("TWFALSO", getPackageName() + ": onBind");
        return new Binder() {
            @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws android.os.RemoteException {
                if (code >= 23 && code <= 25) {
                    data.enforceInterface("com.tw.service.xt.aidl.ITWCommandAidl");
                    Log.i("TWFALSO", getPackageName() + ": boton " + code);
                    if (reply != null) reply.writeNoException();
                    return true;
                }
                return super.onTransact(code, data, reply, flags);
            }
        };
    }
}
