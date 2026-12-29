package com.stradaos.launcher;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

/**
 * Fork: le dice a StradaCaller si se está viendo el tema claro (1) o el oscuro (0), para que las dos apps salgan iguales.
 * content://[paquete].tema/claro, una fila con la columna «claro». No entrega nada más, no se puede escribir y solo la leen
 * apps firmadas con la misma llave (permiso [paquete].permission.TEMA). Avisa con notifyChange cuando cambia.
 */
public class TemaProvider extends ContentProvider {
    private static final String COLUMN = "claro", FILE = "tema";

    /** Lo llama Main cada vez que decide el tema. Se guarda para contestar bien aunque la pantalla no se haya abierto. */
    static void shown(Context c, boolean light) {
        SharedPreferences p = c.getSharedPreferences(FILE, 0);
        int now = light ? 1 : 0;
        if (p.getInt(COLUMN, -1) == now) return;
        p.edit().putInt(COLUMN, now).apply();
        try { c.getContentResolver().notifyChange(Uri.parse("content://" + c.getPackageName() + ".tema/" + COLUMN), null); }
        catch (Throwable ignored) { }   // sin nadie escuchando, el tema cambia igual
    }

    @Override public boolean onCreate() { return true; }

    @Override public Cursor query(Uri u, String[] projection, String where, String[] args, String order) {
        if (u.getPathSegments().size() != 1 || !COLUMN.equals(u.getLastPathSegment())) return null;
        MatrixCursor r = new MatrixCursor(new String[]{COLUMN}, 1);
        r.addRow(new Object[]{getContext().getSharedPreferences(FILE, 0).getInt(COLUMN, 0)});   // de fábrica, oscuro
        r.setNotificationUri(getContext().getContentResolver(), u);
        return r;
    }

    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
