package com.stradaos.launcher;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

/**
 * Fork: le dice a StradaCaller si se está viendo el tema claro (1) o el oscuro (0), para que las dos apps salgan iguales, y si
 * está puesta la reversa, por si su servicio arranca con ella ya puesta.
 * content://[paquete].tema/claro: una fila con «claro». content://[paquete].tema/reversa: una fila con «sabida» y «reversa»
 * (1 o 0; sin saberse, las dos en 0; ver ReversaSabida). content://[paquete].tema/prestado: una fila con «prestado» (1 = esconder
 * contactos, recientes y fotos) y «invitado» (1 = el celular que estaba conectado al prestar es de quien se llevó el carro; sin
 * préstamo, 0) y «numero» (uno distinto en cada préstamo; sin préstamo, 0). Si se piden solo algunas columnas, se dan esas. content://[paquete].tema/reunion: una fila con «activa», «app» y
 * «titulo», lo que dice StradaMobile. No entrega nada más, no se puede escribir y solo la leen apps
 * firmadas con la misma llave (permiso [paquete].permission.TEMA). Avisa con notifyChange cuando cambia.
 */
public class TemaProvider extends ContentProvider {
    private static final String COLUMN = "claro", REVERSE = "reversa", LENT = "prestado", MEETING = "reunion", FILE = "tema";

    /** Lo llama Main cada vez que decide el tema. Se guarda para contestar bien aunque la pantalla no se haya abierto. */
    static void shown(Context c, boolean light) {
        SharedPreferences p = c.getSharedPreferences(FILE, 0);
        int now = light ? 1 : 0;
        if (p.getInt(COLUMN, -1) == now) return;
        p.edit().putInt(COLUMN, now).apply();
        changed(c, COLUMN);
    }

    static void meetingChanged(Context c) { changed(c, MEETING); }

    /** Empezó o terminó «Presté el carro». */
    static void lentChanged(Context c) { changed(c, LENT); }

    static void reverseChanged(Context c) { changed(c, REVERSE); }

    private static void changed(Context c, String path) {
        try { c.getContentResolver().notifyChange(Uri.parse("content://" + c.getPackageName() + ".tema/" + path), null); }
        catch (Throwable ignored) { }   // sin nadie escuchando, todo sigue igual
    }

    @Override public boolean onCreate() { return true; }

    @Override public Cursor query(Uri u, String[] columns, String where, String[] args, String order) {
        if (u.getPathSegments().size() != 1) return null;
        MatrixCursor r;
        if (COLUMN.equals(u.getLastPathSegment())) {
            r = row(columns, new String[]{COLUMN}, new Object[]{getContext().getSharedPreferences(FILE, 0).getInt(COLUMN, 0)});   // de fábrica, oscuro
        } else if (REVERSE.equals(u.getLastPathSegment())) {
            int s = ReversaSabida.state();   // una sola lectura: puede cambiar entre una y otra
            r = row(columns, new String[]{"sabida", REVERSE}, new Object[]{s != ReversaSabida.UNKNOWN ? 1 : 0, s == ReversaSabida.ON ? 1 : 0});
        } else if (LENT.equals(u.getLastPathSegment())) {
            r = row(columns, new String[]{LENT, "invitado", "numero"}, Prestado.row(getContext()));
        } else if (MEETING.equals(u.getLastPathSegment())) {
            r = row(columns, new String[]{"activa", "app", "titulo"}, MovilReunion.row());
        } else return null;
        r.setNotificationUri(getContext().getContentResolver(), u);
        return r;
    }

    /** Una fila con lo que se pidió, en ese orden; sin pedir nada, completa. Una columna que no existe se deja por fuera. */
    private static MatrixCursor row(String[] columns, String[] names, Object[] values) {
        java.util.List<String> all = java.util.Arrays.asList(names), n = new java.util.ArrayList<String>(), ask = columns == null ? all : java.util.Arrays.asList(columns);
        java.util.List<Object> v = new java.util.ArrayList<Object>();
        for (String s : ask) if (all.contains(s)) { n.add(s); v.add(values[all.indexOf(s)]); }
        MatrixCursor r = new MatrixCursor(n.toArray(new String[0]), 1);
        r.addRow(v);
        return r;
    }

    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
