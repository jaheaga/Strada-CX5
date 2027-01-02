package falso;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/**
 * El celular conectado, como lo cuenta com.tw.bt: contesta GET_PAIR_INFO con SEND_PAIR_INFO. La prueba lo pone con falso.CELULAR:
 * n (nombre), m (dirección), calla (no contesta) y antes (cuántas veces contesta todavía lo de antes).
 */
public class R extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        SharedPreferences p = c.getSharedPreferences("celular", 0);
        if ("falso.CELULAR".equals(i.getAction())) {
            p.edit().putString("n0", p.getString("n", "")).putString("m0", p.getString("m", "")).putString("n", s(i, "n")).putString("m", s(i, "m"))
                .putBoolean("calla", i.hasExtra("calla")).putInt("antes", i.getIntExtra("antes", 0)).commit();
            return;
        }
        if (p.getBoolean("calla", false)) return;
        int old = p.getInt("antes", 0);
        if (old > 0) p.edit().putInt("antes", old - 1).commit();
        String k = old > 0 ? "0" : "";
        c.sendBroadcast(new Intent("com.unisound.intent.action.SEND_PAIR_INFO").putExtra("pairName", p.getString("n" + k, "")).putExtra("pairMac", p.getString("m" + k, "")));
    }

    private static String s(Intent i, String k) { String v = i.getStringExtra(k); return v == null ? "" : v; }
}
