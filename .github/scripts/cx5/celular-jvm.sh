#!/usr/bin/env bash
# Android o iPhone, por el nombre y el fabricante: CelularTipo con las listas de verdad. Los nombres y direcciones son inventados.
set -eu
root=$(cd "${1:-.}" && pwd); classes=$root/app/build/intermediates/javac/debug/compileDebugJavaWithJavac/classes
test -d "$classes" || { echo "falta compilar"; exit 1; }
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
cat > "$tmp/Prueba.java" <<'JAVA'
package com.stradaos.launcher;
import java.nio.file.*;
public class Prueba {
    static int bad;
    static CelularTipo t;
    static void is(int want, String name, String address) {
        int got = t.of(name, address);
        if (got != want) { bad++; System.out.println("FALLA | «" + name + "» " + address + ": " + got + ", se esperaba " + want); }
    }
    public static void main(String[] a) throws Exception {
        byte[] ip = Files.readAllBytes(Paths.get(a[0], "iphone.bin")), an = Files.readAllBytes(Paths.get(a[0], "android.bin"));
        t = new CelularTipo(ip, an);
        int A = CelularTipo.ANDROID, I = CelularTipo.IPHONE, U = CelularTipo.UNKNOWN;
        String apple = hex(ip, 0) + "010203", apple2 = hex(ip, ip.length / 3 - 1) + "010203", sam = hex(an, 0) + "010203", sam2 = hex(an, an.length / 3 - 1) + "010203";
        String nobody = "00:00:0C:01:02:03", random = "DA:A1:19:01:02:03";
        is(I, "Cel", apple); is(I, "Cel", apple2); is(A, "Cel", sam); is(A, "Cel", sam2);          // solo el fabricante, los extremos de la lista
        is(I, "Cel", apple.replaceAll("(..)(?=.)", "$1:").toLowerCase());                            // como venga escrita
        is(I, "iPhone de Prueba", nobody); is(A, "Galaxy S99", nobody); is(A, "moto g99", random); is(A, "SM-X999Z", "");   // solo el nombre
        is(I, "iPhone", apple); is(A, "Redmi Note 99", sam);
        is(U, "Galaxy de Prueba", apple); is(U, "iPhone de Prueba", sam);                              // se contradicen
        is(U, "Samsung y iPhone", sam); is(U, "Samsung y iPhone", apple);
        is(U, "Cel", nobody); is(U, "Cel", random); is(U, "", ""); is(U, null, null); is(U, "Cel", "00:00:00:00:00:00"); is(U, "Cel", "no es");
        for (String w : new String[]{"En vivo", "Un poco", "Honor a Prueba", "La moto", "La moto e", "Tecno", "Pixelada"}) is(U, w, nobody);   // palabras, no marcas
        for (byte[] l : new byte[][]{ip, an}) for (int i = 3; i < l.length; i += 3) if (hex(l, i / 3).compareTo(hex(l, i / 3 - 1)) <= 0) { bad++; System.out.println("FALLA | la lista no está en orden"); break; }
        System.out.println(bad == 0 ? "celular: todo bien" : "celular: " + bad + " fallas");
        if (bad > 0) System.exit(1);
    }
    static String hex(byte[] l, int i) { return String.format("%02X%02X%02X", l[i * 3], l[i * 3 + 1], l[i * 3 + 2]); }
}
JAVA
javac -nowarn -cp "$classes" -d "$tmp" "$tmp/Prueba.java"
java -cp "$classes:$tmp" com.stradaos.launcher.Prueba "$root/app/src/main/assets/celular"
