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
    private static final long AGAIN = 800, CHECK = 1500, COLD = 10000;

    private final Main m;
    private long at = -AGAIN;
    /** hidden: StradaAuto está en pausa. left: se puso en pausa después del toque, o ya lo estaba: lo que se pidió sí venía. */
    private boolean hidden, left;
    /** Se pidió y todavía no tapó a StradaAuto: si vuelve así, se cerró sin mostrarse. */
    private boolean waiting;

    ZlinkDirecto(Main m) { this.m = m; }

    static String screen(int kind) {
        return SCREENS + (kind == CelularTipo.IPHONE ? "CarPlayActivity" : kind == CelularTipo.ANDROID ? "AutoActivity" : "CarPlayAutoActivity");
    }

    /** false: ZLINK no está o no abre de ninguna forma. */
    boolean open(int kind) {
        long now = SystemClock.uptimeMillis();
        if (now - at < AGAIN) { Log.i("StradaZlink", "otro toque: ya se está abriendo"); return true; }
        m.h.removeCallbacks(check);
        left = hidden;
        String name = screen(kind), why = state(name);
        if (why == null) why = start(name);
        boolean direct = why == null;
        say(name, direct ? "directo" : "ZLINK como siempre: " + why);
        if (!direct && !m.launchPkg(PKG)) return false;
        at = now;
        waiting = direct;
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

    /** StradaAuto se puso en pausa o volvió. No sirve Main.resumed: con Waze en su ventana sigue en true hasta que la otra pantalla termina de
     *  dibujarse, y ZLINK recién muerto tarda más que CHECK. La pausa, en cambio, llega apenas Android acepta abrirla. */
    void hidden(boolean yes) {
        hidden = yes;
        if (yes) left = true;
        else if (left && SystemClock.uptimeMillis() - at < COLD) {
            Log.i("StradaZlink", "StradaAuto volvió a los " + (SystemClock.uptimeMillis() - at) + " ms");
            // ZLINK recién muerto: tardó más que CHECK y se cerró sin mostrarse
            if (waiting && SystemClock.uptimeMillis() - at >= CHECK) { m.h.removeCallbacks(check); m.h.post(check); }
        }
    }

    /** Otra pantalla ya tapó a StradaAuto del todo: lo que se pidió se vio. */
    void covered() { waiting = false; }

    /** La persona volvió al inicio: no se abre nada más. */
    void home() { stop(); }

    /** Se pidió y StradaAuto está delante: no abrió (nunca hubo pausa) o se cerró sola (hubo pausa y volvió). Si está detrás, sea de ZLINK
     *  o de otra app a la que la persona se fue, no se abre nada; en reversa tampoco. */
    private final Runnable check = new Runnable() { public void run() {
        if (hidden || m.isFinishing() || CamaraVista.reverse() == ReversaSabida.ON) return;
        waiting = false;
        Log.i("StradaZlink", (left ? "se cerró sola" : "no abrió") + ": ZLINK como siempre");
        m.launchPkg(PKG);
    } };

    void stop() { waiting = false; m.h.removeCallbacks(check); }

    private static void say(String name, String how) { Log.i("StradaZlink", name.substring(SCREENS.length()) + ": " + how); }
}
