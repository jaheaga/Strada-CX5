package com.stradaos.launcher;

import android.content.Context;

/** Fork: la reunión que dice el celular (Meet, Zoom…), para que StradaCaller le ponga nombre a esa «llamada». Solo en memoria. */
final class MovilReunion {
    private MovilReunion() { }

    private static String app = "", title = "";
    private static boolean on;

    static synchronized void set(Context c, boolean active, String a, String t) {
        a = active ? brief(a) : "";
        if (!active) t = "";
        if (on == active && app.equals(a) && title.equals(t)) return;
        on = active; app = a; title = t;
        TemaProvider.meetingChanged(c);
    }

    /** Corto, para la barra: el celular manda el nombre completo de la app («Microsoft Teams», «Google Meet», «Zoom Workplace»). */
    static String brief(String a) {
        for (String s : new String[]{"Teams", "Meet", "Zoom"}) for (String w : a.split("\\s+")) if (w.equalsIgnoreCase(s)) return s;   // la palabra entera: «Zoom Cloud Meetings» no es Meet
        return a;
    }

    /** activa (1 o 0), app, titulo. */
    static synchronized Object[] row() { return new Object[]{on ? 1 : 0, app, title}; }
}
