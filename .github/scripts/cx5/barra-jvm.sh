#!/usr/bin/env bash
# La barra de Aauto: cuándo entra y sale el botón del celular, cuándo se pueden correr los demás y qué archivo se acepta como logo.
set -eu
root=$(cd "${1:-.}" && pwd); classes=$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes
test -d "$classes" || { echo "falta compilar"; exit 1; }
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
sdk=$(ls -d "${ANDROID_HOME:-$HOME/android-sdk}"/platforms/android-3[0-9] | sort -V | tail -1)/android.jar
cat > "$tmp/Prueba.java" <<'JAVA'
package com.stradaos.launcher;
public class Prueba {
    static int bad;
    static void is(boolean ok, String what) { if (!ok) { bad++; System.out.println("FALLA | " + what); } }
    public static void main(String[] a) {
        is(BotonCelular.left(true, 0) == 2000 && BotonCelular.left(true, 1999) == 1 && BotonCelular.left(true, 2000) == 0, "entra a los 2 s");
        is(BotonCelular.left(false, 0) == 10000 && BotonCelular.left(false, 9999) == 1 && BotonCelular.left(false, 50000) == 0, "sale a los 10 s");
        is(BarraQuieta.free(false, 3000, 3000), "nadie la usa");
        is(!BarraQuieta.free(true, 60000, 60000), "con el dedo puesto");
        is(!BarraQuieta.free(false, 2999, 60000) && !BarraQuieta.free(false, 60000, 2999), "menos de 3 s después del dedo o de la perilla");
        is(BarraQuieta.late(0) && BarraQuieta.late(399) && !BarraQuieta.late(400), "el toque que venía en camino");
        is(IconoCelular.fits(20000, 512, 512) && IconoCelular.fits(1 << 20, 1024, 16), "un logo normal");
        is(!IconoCelular.fits(0, 512, 512) && !IconoCelular.fits((1 << 20) + 1, 512, 512), "vacío o muy pesado");
        is(!IconoCelular.fits(20000, 1025, 512) && !IconoCelular.fits(20000, 512, 30000) && !IconoCelular.fits(20000, 15, 512) && !IconoCelular.fits(20000, -1, -1), "enorme, diminuto o dañado");
        System.out.println(bad == 0 ? "barra: todo bien" : "barra: " + bad + " fallas");
        if (bad > 0) System.exit(1);
    }
}
JAVA
javac -nowarn -cp "$classes:$sdk" -d "$tmp" "$tmp/Prueba.java"
java -cp "$classes:$tmp:$sdk" com.stradaos.launcher.Prueba
