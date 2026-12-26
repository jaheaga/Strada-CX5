package com.acloud.newinterface;

import android.os.Parcel;
import android.os.Parcelable;

/** Solo para la regresión (2.56.1, Jeffer): el objeto que la «Música» de fábrica NWD mete en cada aviso (13 datos, en este orden). */
public class MusicBean implements Parcelable {
    public String titulo, artista, ruta;
    public int describeContents() { return 0; }
    public void writeToParcel(Parcel p, int f) {
        p.writeString("77"); p.writeString(ruta); p.writeString("1000"); p.writeString(artista); p.writeString("5");
        p.writeString(titulo); p.writeString(titulo); p.writeString("200000"); p.writeInt(0); p.writeString("Album");
        p.writeString("/storage/usb"); p.writeString("xybb"); p.writeString("xybb");
    }
    public static final Parcelable.Creator<MusicBean> CREATOR = new Parcelable.Creator<MusicBean>() {
        public MusicBean createFromParcel(Parcel p) { return new MusicBean(); }
        public MusicBean[] newArray(int n) { return new MusicBean[n]; }
    };
}
