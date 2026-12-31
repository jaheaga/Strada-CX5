#!/usr/bin/env bash
# Prueba cruzada: nuestra conexión contra el núcleo de StradaMobile, y su pantalla de mentira contra nuestro celular de mentira.
# Uso: movil-cruce.sh REPO_DE_STRADAMOBILE [REF]     REF: origin/alfa si no se dice. No toca ese repositorio: saca una copia.
# Desde «pronto» necesita StradaMobile alfa-16 (d3f3d1f) o posterior: con la 14 o antes no compila.
# Necesita CLASES (lo que deja comprobar_java.sh), SDK_JAR, java y python3 con cryptography. No va en GitHub Actions: ese repositorio es
# privado. Lo que baja queda en CACHE para la próxima vez.
set -eu
here=$(cd "$(dirname "$0")" && pwd); repo=$1; ref=${2:-origin/alfa}
: "${CLASES:?}" "${SDK_JAR:?}"; cache=${CACHE:-${TMPDIR:-/tmp}/movil-cruce}; mkdir -p "$cache"
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
baja() { [ -f "$cache/$1" ] || curl -sSfL -o "$cache/$1" "$2"; echo "$3  $cache/$1" | sha256sum -c - >/dev/null || { rm -f "$cache/$1"; echo "$1 no es el esperado"; exit 1; }; }
M=https://repo1.maven.org/maven2
baja kotlinc.zip https://github.com/JetBrains/kotlin/releases/download/v2.2.20/kotlin-compiler-2.2.20.zip 81f0264c9073b5cbbdb3ff8418cf2c5dac076879fc156fa1a6462f5a5acc4420
baja json.jar $M/org/json/json/20240303/json-20240303.jar 3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed
baja corrutinas.jar $M/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.10.2/kotlinx-coroutines-core-jvm-1.10.2.jar 5ca175b38df331fd64155b35cd8cae1251fa9ee369709b36d42e0a288ccce3fd
baja serie.jar $M/org/jetbrains/kotlinx/kotlinx-serialization-core-jvm/1.9.0/kotlinx-serialization-core-jvm-1.9.0.jar 1f0afa172110e45a7231ef1b44ae8fd84c1ebaff96f3fc3ad68ef8c48120b59c
baja serie-json.jar $M/org/jetbrains/kotlinx/kotlinx-serialization-json-jvm/1.9.0/kotlinx-serialization-json-jvm-1.9.0.jar d94cc34cae39246a1af74fda63f9c4812ce12216ef641d5fa3bbbb539a6922d8
[ -d "$cache/kotlinc" ] || unzip -qo "$cache/kotlinc.zip" -d "$cache"
echo "StradaMobile $(git -C "$repo" log -1 --format='%h %s' "$ref")"
git -C "$repo" archive "$ref" nucleo/src/commonMain nucleo/src/jvmMain simulador/src/main | tar x -C "$tmp"
libs="$cache/corrutinas.jar:$cache/serie.jar:$cache/serie-json.jar"
kt() { java -Xmx700m -cp "$cache/kotlinc/lib/kotlin-compiler.jar" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -jvm-target 17 -Xplugin="$cache/kotlinc/lib/kotlinx-serialization-compiler-plugin.jar" "$@" 2>&1 | grep -E '(^|: )error:' || true; }
cd "$tmp"
common=$(find nucleo/src/commonMain -name '*.kt' | tr '\n' ',')
kt -Xmulti-platform -Xcommon-sources="${common%,}" -Xexpect-actual-classes -opt-in=kotlin.io.encoding.ExperimentalEncodingApi -cp "$libs" -d nucleo.jar $(find nucleo/src -name '*.kt')
test -f nucleo.jar || { echo "el núcleo de StradaMobile no compila aquí"; exit 1; }
# lo de Android que usa nuestra conexión
sed -n '/^cat > Context.java/,/^JAVA$/p;/^cat > SystemClock.java/,/^JAVA$/p' "$here/prestado-jvm.sh" | sed 's/new HashMap</new java.util.concurrent.ConcurrentHashMap</; s/final Map<String,Object> put=new java.util.concurrent.ConcurrentHashMap/final Map<String,Object> put=new HashMap/' > stubs.sh; bash stubs.sh
printf 'package com.stradaos.launcher;\nclass Guard {static void log(String s){System.out.println("  "+s);}}\n' > Guard.java
all="$tmp/out:$CLASES:$tmp/nucleo.jar:$libs:$cache/json.jar:$SDK_JAR"
javac -cp "$all" -d out ./*.java
kt -Xfriend-paths="$tmp/nucleo.jar" -cp "$all" -d cruce.jar "$here/movil-cruce.kt" $(find simulador/src/main -name '*DeMentira.kt')
test -f cruce.jar || { echo "la prueba cruzada no compila contra esa versión"; exit 1; }
uno() { java -Xmx200m -cp "cruce.jar:$all:$cache/kotlinc/lib/kotlin-stdlib.jar" com.stradaos.launcher.Movil_cruceKt "$here/movil-falso.py" "$1"; }
mal=0
uno todo || mal=1
uno clave || mal=1
uno viajes || mal=1
echo "== 75 segundos de silencio, cada caso por su lado"
uno nucleo-quieto > a.txt & A=$!; B=0; uno --callado > b.txt || B=1; wait $A || mal=1; [ $B = 0 ] || mal=1; uno --viejo > c.txt || mal=1
grep -hE '^(BIEN|FALLA)' a.txt b.txt c.txt
exit $mal
