package com.falso.fabrica;

import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.util.Log;

/** Android 8+: «Agregar a la pantalla de inicio». */
public class FijarActivity extends F {
    @Override void hacer() {
        if (Build.VERSION.SDK_INT < 26) return;
        ShortcutManager m = (ShortcutManager) getSystemService("shortcut");
        Log.i("FABRICA", "se puede fijar: " + m.isRequestPinShortcutSupported());
        ShortcutInfo s = new ShortcutInfo.Builder(this, "garaje").setShortLabel("Garaje").setIcon(Icon.createWithBitmap(dibujo(0xFFE8590C)))
            .setIntent(new Intent(Intent.ACTION_VIEW).setClass(this, MacroActivity.class).putExtra("macro", "Garaje")).build();
        Log.i("FABRICA", "pedido: " + m.requestPinShortcut(s, null));
    }
}
