package falso;

import android.app.Activity;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.TextView;

/** La pantalla de CarPlay o Android Auto del ZLINK simulado. Con «settings put system zlink_cierra 1» se cierra sola, como si no hubiera celular; con «zlink_lento 4» tarda esos segundos en abrir. */
public class Z extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        android.os.SystemClock.sleep(1000L * Settings.System.getInt(getContentResolver(), "zlink_lento", 0));
        if (Settings.System.getInt(getContentResolver(), "zlink_cierra", 0) == 1) { finish(); return; }
        TextView t = new TextView(this);
        t.setText("CELULAR SIMULADO");
        t.setTextSize(40);
        setContentView(t);
    }
}
