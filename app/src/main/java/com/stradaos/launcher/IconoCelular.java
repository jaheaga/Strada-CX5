package com.stradaos.launcher;

import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ImageDecoder;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import java.io.File;

/**
 * Fork: el logo del botón de Android Auto o CarPlay. StradaAuto no trae ninguno de los dos: se leen de la unidad. El de Android Auto, de su
 * app; el de CarPlay, de un archivo que se pone a mano (FILE, en la carpeta de StradaAuto: Android/data/…/files) y, si no está, del dibujo
 * que trae ZLINK. Si falta o no sirve, null: el botón lleva nuestro dibujo.
 */
final class IconoCelular {
    static final String FILE = "carplay.png";
    private static final String AUTO = "com.google.android.projection.gearhead", ZLINK = "com.zjinnova.zlink";
    /** Más grande que esto no se abre: no es un ícono, y podría dejar la pantalla sin memoria. */
    static final long MAX_BYTES = 1 << 20;
    static final int MAX_SIDE = 1024, MIN_SIDE = 16;

    private final Main m;
    private Bitmap auto, carplay;
    private String carplayKey = "";
    private int px;
    String from = "";   // de dónde salió el último (pruebas)

    IconoCelular(Main m) { this.m = m; }

    static boolean fits(long bytes, int w, int h) { return bytes > 0 && bytes <= MAX_BYTES && w >= MIN_SIDE && h >= MIN_SIDE && w <= MAX_SIDE && h <= MAX_SIDE; }

    /** La barra se va a armar otra vez: pudo cambiar el tamaño, o instalarse la app. */
    void forget() {
        auto = null; carplay = null; carplayKey = "";
        if (dir == null) try { dir = m.getExternalFilesDir(null); } catch (Throwable ignored) { }   // la crea: por adb no se puede, solo poner el archivo
    }

    private File dir;

    Bitmap of(int kind, int size) {
        if (size <= 0) return null;
        if (size != px || dir == null) { forget(); px = size; }
        from = "nuestro";
        try {
            if (kind == CelularTipo.ANDROID) { if (auto == null) auto = auto(); if (auto != null) from = "app"; return auto; }
            if (kind == CelularTipo.IPHONE) return carplay();
        } catch (Throwable ignored) { from = "nuestro"; }   // OutOfMemoryError también
        return null;
    }

    private Bitmap auto() throws PackageManager.NameNotFoundException {
        Drawable d = m.getPackageManager().getApplicationIcon(AUTO);
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        if (Main.SDK >= 26 && d instanceof AdaptiveIconDrawable) {
            // fondo y dibujo vienen más grandes que lo que se ve, para que cada pantalla los recorte a su forma: aquí, redondos
            AdaptiveIconDrawable a = (AdaptiveIconDrawable) d;
            int over = Math.round(px * AdaptiveIconDrawable.getExtraInsetFraction());
            Bitmap sq = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
            Canvas q = new Canvas(sq);
            for (Drawable l : new Drawable[]{a.getBackground(), a.getForeground()}) if (l != null) { l.setBounds(-over, -over, px + over, px + over); l.draw(q); }
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShader(new BitmapShader(sq, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
            c.drawCircle(px / 2f, px / 2f, px / 2f, p);
            return b;
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0xFF2E3947);
        c.drawCircle(px / 2f, px / 2f, px / 2f, p);
        draw(c, d, 0.67f);
        return b;
    }

    private Bitmap carplay() {
        File f = new File(dir, FILE);
        String key = f.isFile() ? f.length() + "|" + f.lastModified() : "no";
        if (!key.equals(carplayKey)) {
            carplayKey = key;
            carplay = null;
            try { carplay = file(f); } catch (Throwable ignored) { }
            fromFile = carplay != null;
            if (carplay == null) carplay = zlink();
        }
        if (carplay != null) from = fromFile ? "archivo" : "zlink";
        return carplay;
    }

    private boolean fromFile;

    private Bitmap file(final File f) throws java.io.IOException {
        if (!f.isFile() || f.length() > MAX_BYTES) return null;
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        if (!fits(f.length(), o.outWidth, o.outHeight)) return null;
        o.inJustDecodeBounds = false;
        o.inScaled = false;
        // BitmapFactory da por buena una imagen a medias; ImageDecoder no: si está dañada, falla y se usa la de ZLINK
        Bitmap b = Main.SDK >= 28 ? whole(f) : BitmapFactory.decodeFile(f.getPath(), o);
        return b == null ? null : alone(new BitmapDrawable(m.getResources(), b));
    }

    @android.annotation.TargetApi(28)
    private static Bitmap whole(File f) throws java.io.IOException {
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(f), new ImageDecoder.OnHeaderDecodedListener() {
            @Override public void onHeaderDecoded(ImageDecoder d, ImageDecoder.ImageInfo i, ImageDecoder.Source s) { d.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE); }
        });
    }

    private Bitmap zlink() {
        try {
            Resources r = m.getPackageManager().getResourcesForApplication(ZLINK);
            for (String n : new String[]{"drawable/launcher_ic_cp", "mipmap/icon_vs_to_carplay", "drawable/icon_vs_to_carplay"}) {
                int id = r.getIdentifier(n, null, ZLINK);
                if (id != 0) try { return alone(r.getDrawable(id)); } catch (Throwable ignored) { }
            }
        } catch (Throwable ignored) { }
        return null;
    }

    /** Es cuadrado de esquinas redondas: va solo, sin disco, y un poco más chico para que pese igual que los redondos. */
    private Bitmap alone(Drawable d) {
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        draw(new Canvas(b), d, 0.9f);
        return b;
    }

    /** Entero y sin deformar, en el centro. */
    private void draw(Canvas c, Drawable d, float part) {
        float w = Math.max(1, d.getIntrinsicWidth()), h = Math.max(1, d.getIntrinsicHeight()), k = px * part / Math.max(w, h);
        int x = Math.round((px - w * k) / 2f), y = Math.round((px - h * k) / 2f);
        d.setBounds(x, y, x + Math.round(w * k), y + Math.round(h * k));
        d.setFilterBitmap(true);
        d.draw(c);
    }
}
