package com.stradaos.launcher;

import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.os.SystemClock;
import android.util.Log;

/**
 * Fork: el botón del celular entra directo a CarPlay o Android Auto, sin pasar por el menú de ZLINK (pedido del dueño, 1 ene. 2027).
 * ZLINK 6.0.47 trae una pantalla para cada uno, pero apagada: la prende él mismo o la unidad. Aquí solo se mira si está prendida; nunca se
 * prende. Si no se puede abrir, o se cierra sola enseguida, se abre ZLINK como siempre: un toque no queda sin hacer nada.
 */
final class ZlinkDirecto {
    static final String PKG = "com.zjinnova.zlink";
    private static final String SCREENS = "com.zjinnova.android.zlink.features.launcher.";
    private static final long AGAIN = 800, CHECK = 1500;

    private final Main m;
    private long at = -AGAIN;

    ZlinkDirecto(Main m) { this.m = m; }

    static String screen(int kind) {
        return SCREENS + (kind == CelularTipo.IPHONE ? "CarPlayActivity" : kind == CelularTipo.ANDROID ? "AutoActivity" : "CarPlayAutoActivity");
    }

    /** false: ZLINK no está o no abre de ninguna forma. */
    boolean open(int kind) {
        long now = SystemClock.uptimeMillis();
        if (now - at < AGAIN) return true;   // el segundo de dos toques seguidos: ya se está abriendo
        m.h.removeCallbacks(check);
        String name = screen(kind), why = state(name);
        if (why == null) why = start(name);
        boolean direct = why == null;
        say(name, direct ? "directo" : "ZLINK como siempre: " + why);
        if (!direct && !m.launchPkg(PKG)) return false;
        at = now;
        if (direct) m.h.postDelayed(check, CHECK);
        return true;
    }

    /** null si se puede abrir; si no, por qué. Como está ahora, que puede ser distinto de lo que dice su manifiesto. */
    private String state(String name) {
        PackageManager pm = m.getPackageManager();
        ComponentName c = new ComponentName(PKG, name);
        try {
            ActivityInfo i = pm.getActivityInfo(c, 0);   // solo la encuentra si está prendida
            return i.exported ? null : "no es para otras apps";
        } catch (PackageManager.NameNotFoundException off) {
            try { pm.getActivityInfo(c, PackageManager.GET_DISABLED_COMPONENTS); return "está apagada"; }
            catch (PackageManager.NameNotFoundException none) { return "no existe"; }
        } catch (RuntimeException e) { return e.getClass().getSimpleName(); }
    }

    private String start(String name) {
        try {
            m.startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(new ComponentName(PKG, name))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            return null;
        } catch (RuntimeException e) { return e.getClass().getSimpleName(); }
    }

    /** Se pidió y StradaAuto sigue delante: no abrió, o se cerró sola. */
    private final Runnable check = new Runnable() { public void run() {
        if (!m.resumed || m.isFinishing()) return;
        Log.i("StradaZlink", "no se quedó abierta: ZLINK como siempre");
        m.launchPkg(PKG);
    } };

    void stop() { m.h.removeCallbacks(check); }

    private static void say(String name, String how) { Log.i("StradaZlink", name.substring(SCREENS.length()) + ": " + how); }
}
