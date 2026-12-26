package com.falso.fabrica;

/** Lo que abre un acceso creado por otra app. Se cierra al dejar de verse, como las que ejecutan una macro. */
public class MacroActivity extends F {
    @Override protected void onStop() { super.onStop(); finish(); }
}
