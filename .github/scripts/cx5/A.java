package falso;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.View;

/** Pantalla de las apps simuladas: un mapa dibujado (com.waze), una radio (NavRadio+) o nada, solo enciende la música. */
public class A extends Activity {
    /** A dónde le piden ir al mapa simulado. */
    private void asked(Intent i) { if (i != null && i.getData() != null) android.util.Log.i("TWSIM", "destino " + i.getDataString()); }

    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); asked(i); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        asked(getIntent());
        final boolean map = "com.waze".equals(getPackageName());
        if (!map) startForegroundService(new Intent(this, S.class));
        if ("com.navimods.radio".equals(getPackageName())) sendBroadcast(new Intent("cx5.sim").putExtra("fuente", 1));
        else if (!map && !"com.google.android.apps.youtube.music".equals(getPackageName())) { finish(); return; }
        setContentView(new View(this) { @Override protected void onDraw(Canvas c) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            int w = getWidth(), h = getHeight();
            c.drawColor(map ? 0xFFE8EAE6 : 0xFF0B1A20);
            p.setStrokeWidth(14);
            p.setColor(map ? 0xFFB9BEC6 : 0xFF17323C);
            for (int x = 60; x < w + h; x += 150) c.drawLine(x, 0, x - h / 3f, h, p);
            for (int y = 50; y < h; y += 120) c.drawLine(0, y, w, y + 40, p);
            p.setColor(map ? 0xFF30343A : 0xFFFFFFFF);
            p.setTextSize(44);
            c.drawText(map ? "MAPA SIMULADO " + w + "x" + h : "APP SIMULADA " + getPackageName(), 40, h / 2f, p);
            // los bordes, para ver si algo los tapa
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(4);
            p.setColor(0xFFE53935);
            c.drawRect(2, 2, w - 2, h - 2, p);
        }
        @Override public boolean onTouchEvent(android.view.MotionEvent e) {
            if (map && e.getAction() == android.view.MotionEvent.ACTION_DOWN) android.util.Log.i("TWSIM", "mapa tocado");
            return true;
        } });
    }
}
