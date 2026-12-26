package com.falso.fabrica;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.os.Bundle;
import android.util.Log;
import android.widget.TextView;

/**
 * App de fábrica falsa (solo regresión, 2.56, #141 y #155): una sola app con la radio, el Bluetooth y el ecualizador en
 * pantallas sueltas de la MISMA tarea, dos pantallas bloqueadas, una que crea accesos como MacroDroid y otra que pide
 * fijarlos (Android 8+). Cada pantalla anota en el registro cuándo se crea y cuándo queda al frente.
 */
public class F extends Activity {
    String yo() { return getClass().getSimpleName(); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView t = new TextView(this);
        t.setText(yo());
        t.setTextSize(40);
        t.setTextColor(Color.WHITE);
        t.setBackgroundColor(0xFF000000 | (yo().hashCode() & 0x7F7F7F));
        setContentView(t);
        Log.i("FABRICA", "crea " + yo());
        hacer();
    }

    @Override protected void onResume() {
        super.onResume();
        String m = getIntent() != null ? getIntent().getStringExtra("macro") : null;
        Log.i("FABRICA", "frente " + yo() + (m != null ? " macro=" + m : ""));
    }

    void hacer() { }

    static Bitmap dibujo(int color) {
        Bitmap b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(color);
        new Canvas(b).drawCircle(48, 48, 44, p);
        return b;
    }
}

