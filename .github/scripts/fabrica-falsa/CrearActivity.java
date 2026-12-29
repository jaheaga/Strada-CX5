package com.falso.fabrica;

import android.content.Intent;

/** Como la de MacroDroid: devuelve un acceso con su nombre, su ícono y un dato propio. */
public class CrearActivity extends F {
    @Override void hacer() {
        Intent it = new Intent(Intent.ACTION_VIEW).setClass(this, MacroActivity.class).putExtra("macro", "Luces");
        setResult(RESULT_OK, new Intent().putExtra(Intent.EXTRA_SHORTCUT_INTENT, it).putExtra(Intent.EXTRA_SHORTCUT_NAME, "Luces")
            .putExtra(Intent.EXTRA_SHORTCUT_ICON, dibujo(0xFF00A86B)));
        finish();
    }
}
