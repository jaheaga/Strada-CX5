#!/usr/bin/env bash
# Tocar Waze o Maps en su ventana no corre la pantalla: el inicio se arma siempre con todo el alto y la ventana queda en su sitio.
# Uso: franja.sh APK CARPETA_DE_APPS SALIDA
. "$(dirname "$0")/solo-emulador.sh"
APK=$1 APPS=$2 OUT=$3; mkdir -p "$OUT"; R=$OUT/resumen.txt; P=com.stradacx5.launcher.debug; A=$P/com.stradaos.launcher.Main
. "$(dirname "$0")/como-el-carro.sh"
adb shell am start -n $A >/dev/null; sleep 14
hook saltar 10
N=0
foto() { sleep "${2:-1}"; N=$((N+1)); adb exec-out screencap -p > "$OUT/$(printf %02d $N)-$1.png"; echo "== $1"; }
grep() { command grep -a "$@"; }
# Tocar el mapa y que la pantalla se rearme (cambio claro/oscuro, letra, Inicio): Android recortaba la franja de su barra y todo
# quedaba más abajo y más pequeño, con la ventana de Waze corrida (1 ene. 2027). Depende del momento: se repite cada caso.
adb logcat -G 4M; adb logcat -c
corto() { adb shell input tap 700 450; sleep ${1:-3}; }
largo() { adb shell input swipe 700 450 700 450 1500; sleep ${1:-3}; }
# bien NOMBRE [x]: la ventana de Waze en su sitio y el inicio armado con todo el alto, ahora y en todo lo que pasó desde la vez anterior.
# Si cambió el tema o la letra tuvo que armarse otra vez; con x no se exige.
bien() { local b a n; b=$(adb shell dumpsys activity activities | tr -d '\r' | grep -A12 'com.waze' | grep -m1 -oE 'mBounds=Rect\([^)]*\)'); adb logcat -d -s StradaCristal:I StradaVentana:I > "$OUT/x.txt"; adb logcat -c; cat "$OUT/x.txt" >> "$OUT/franja.txt"
  a=$(grep -oE 'armar [0-9x]+' "$OUT/x.txt" | sort | uniq -c | tr -s ' \n' ' '); n=$(grep armar "$OUT/x.txt" | grep -vc 1920x720); [ -n "$a" ] || [ "$2" = x ] || a=" no se armó" n=1
  if [ "$b" = "mBounds=Rect(100, 59 - 1292, 708)" ] && [ $n = 0 ]; then echo "BIEN  | $1 |$a" >> "$R"; else echo "FALLA | $1 | $b |$a" | tee -a "$R"; foto "falla-$1" 0; fi; }
noche() { adb shell cmd uimode night $1 >/dev/null; sleep ${2:-9}; }
adb shell cmd uimode night yes >/dev/null; hook tema:sistema 9; bien "tema del sistema, oscuro"
for v in 1 2 3; do
  corto; noche no;  bien "amanece tras un toque corto, $v"; foto amanece-$v 0
  largo; noche yes; bien "anochece tras un toque sostenido, $v"; foto anochece-$v 0
  corto 0; noche no; bien "cambia en pleno toque, $v"; noche yes; bien "cambia sin tocar, $v"
  corto; adb shell input keyevent 3; sleep 8; bien "Inicio tras tocar el mapa, $v" x
done
for t in 3 1 3 1; do corto; hook diseno:letra-$t 9; bien "letra $t tras un toque corto"; largo; hook diseno:letra-$((4-t)) 9; bien "letra $((4-t)) tras un toque sostenido"; done
hook diseno:letra-1 9; adb logcat -c
# las barras siguen su curso en lo demás
corto; adb shell input tap 46 648; sleep 4; foto cajon 0; adb shell input keyevent 4; sleep 7; bien "el cajón y volver" x
hook ajustes:1 4; noche no 5; foto ajustes 0; adb shell input keyevent 3; sleep 9; bien "cambia con los Ajustes abiertos y volver"
adb shell am start -n com.tw.bt/falso.A >/dev/null; sleep 3; noche yes 5; adb shell input keyevent 3; sleep 9; bien "cambia detrás de otra app y volver"; foto final 0
adb logcat -d -b crash > "$OUT/cierres.txt"; grep -q "$P" "$OUT/cierres.txt" && echo "FALLA | hubo un cierre inesperado" | tee -a "$R" || echo "BIEN  | ningún cierre inesperado" >> "$R"
rm -f "$OUT/x.txt"; cat "$R"; echo "bien $(grep -c ^BIEN "$R") · fallas $(grep -c ^FALLA "$R")"
! grep -q ^FALLA "$R"
