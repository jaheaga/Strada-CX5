package com.stradaos.launcher;

import android.os.Handler;
import android.util.Log;

import java.lang.reflect.Method;

/** Fork: una conexión con el firmware de las pantallas Topway (android.tw.john.TWUtil, solo existe en ellas). */
final class TwLink {
    private final String tag;
    private final Object util;
    private final Method write2, write3;

    private TwLink(String tag, Object util) throws Exception {
        this.tag = tag;
        this.util = util;
        write2 = util.getClass().getMethod("write", int.class, int.class);
        write3 = util.getClass().getMethod("write", int.class, int.class, int.class);
    }

    /** Se abre y recibe esos mensajes en «handler»; null = no se pudo (queda en el registro). */
    static TwLink open(String tag, String name, Handler handler, int... codes) { return openAs(0, tag, name, handler, codes); }

    /** Igual, presentándose con el número de una fuente (1 = la radio); 0 = sin número. */
    static TwLink openAs(int id, String tag, String name, Handler handler, int... codes) {
        try {
            Class<?> u = Class.forName("android.tw.john.TWUtil");
            Object t = id == 0 ? u.getConstructor().newInstance() : u.getConstructor(int.class).newInstance(id);
            Class<?> k = t.getClass();
            TwLink link = new TwLink(tag, t);
            short[] c = new short[codes.length];
            for (int i = 0; i < c.length; i++) c[i] = (short) codes[i];
            Object r = k.getMethod("open", short[].class).invoke(t, new Object[]{c});
            if (r instanceof Integer && (Integer) r != 0) { Log.w(tag, "no se pudo abrir: " + r); return null; }
            k.getMethod("addHandler", String.class, Handler.class).invoke(t, name, handler);
            k.getMethod("start").invoke(t);
            return link;
        } catch (Throwable e) {
            Log.w(tag, "no disponible: " + (e.getCause() != null ? e.getCause() : e));
            return null;
        }
    }

    void write(int what, int a) { send(write2, what, a); }
    /** Lo que contesta el firmware; null = no devolvió nada o falló. */
    Object write(int what, int a, int b) { return send(write3, what, a, b); }

    private Object send(Method m, Object... args) {
        try { return m.invoke(util, args); }
        catch (Throwable e) { Log.w(tag, "enviar: " + (e.getCause() != null ? e.getCause() : e)); return null; }
    }
}
