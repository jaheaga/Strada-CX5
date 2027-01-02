#!/usr/bin/env bash
# Sin Waze ni Maps en el inicio, o con un diseño que no deja libre la franja de arriba, y otra app en ventana: la barra de Android no
# debe quedar encima de las tarjetas. Uso: sin-mapa.sh APK CARPETA_DE_APPS SALIDA
. "$(dirname "$0")/solo-emulador.sh"
APK=$1 APPS=$2 OUT=$3; mkdir -p "$OUT"; R=$OUT/resumen.txt; : > "$R"; P=com.stradacx5.launcher.debug; A=$P/com.stradaos.launcher.Main; N=0
. "$(dirname "$0")/como-el-carro.sh"
foto() { N=$((N+1)); adb exec-out screencap -p > "$OUT/$(printf %02d $N)-$1.png"; }
# pone MAPA AJUSTES: ajustes de partida, con o sin app de mapa
pone() { adb shell am force-stop $P; adb shell am force-stop com.waze; adb shell am force-stop com.navimods.radio; sed "s#<string name=\"map_home\">com.waze</string>#$1#; s#<string name=\"theme\">dark#<string name=\"theme\">system#; s#</map>#$2</map>#" "$OUT/l.xml" > "$OUT/p.xml"
  adb push "$OUT/p.xml" /data/local/tmp/p.xml >/dev/null; adb shell run-as $P cp /data/local/tmp/p.xml shared_prefs/launcher.xml; adb shell am start -n $A >/dev/null; sleep 16; hook saltar 8; }
W='<string name="map_home">com.waze</string>'
# alto con que se armó el inicio la última vez, y si la barra de Android está a la vista
mide() { adb logcat -d -s StradaCristal:I | tr -d '\r' | grep -oE 'armar [0-9x]+' | tail -1 | cut -d' ' -f2; }
barra() { adb shell dumpsys window windows | tr -d '\r' | grep -A40 'Window{.* StatusBar}' | grep -m1 -oE 'isOnScreen=[a-z]+'; adb shell dumpsys window | tr -d '\r' | grep -m1 mCurrentFocus | grep -oE '[a-z.]+/[A-Za-z.]+'; }
# anota NOMBRE [ALTO]: 661 = Android corrió todo bajo su barra; 720 = el inicio le deja el espacio, o la barra no está
anota() { local a; a=$(mide); [ -z "$2" ] || [ "$a" = "1920x$2" ] && echo "BIEN  | $1 | $a · $(barra | tr '\n' ' ')" >> "$R" || echo "FALLA | $1 | $a, se esperaba 1920x$2" >> "$R"; foto "$1"; }
# NavRadio+ de mentira en una ventana pequeña, para que se vea el inicio detrás
otra() { adb shell am start --windowingMode 5 -n com.navimods.radio/falso.A >/dev/null 2>&1; sleep 3; local t; t=$(adb shell am stack list | tr -d '\r' | grep -m1 navimods | grep -oE 'taskId=[0-9]+' | cut -d= -f2); adb shell am task resize "$t" 300 200 900 600; sleep 2; adb shell input tap 600 450; sleep 4; }
noche() { adb shell cmd uimode night $1 >/dev/null; sleep ${2:-9}; }
# caso NOMBRE MAPA AJUSTES QUÉ_SE_TOCA ALTO_AL_CAMBIAR_EL_TEMA
caso() { noche yes 2; pone "$2" "$3"; anota "$1-antes" 720; $4; anota "$1-tocada"; adb logcat -c; noche no; anota "$1-amanece" $5; cajon "$1"; adb shell input keyevent HOME; sleep 7; anota "$1-inicio" 720; }
# el cajón abierto con la otra ventana todavía ahí: la captura se mira; el botón «Apps» es el último de la barra
cajon() { [ "$1" = sin-barra ] && return; adb shell input tap 45 665; sleep 4; foto "$1-cajon"; adb shell input keyevent 4; sleep 3; }
waze() { adb shell input tap 700 450; sleep 4; }
caso sin-mapa "" "" otra 661
caso sin-musica "$W" '<boolean name="show_player" value="false"/>' waze 720
caso sin-barra "$W" '<string name="dock_mode">none</string>' waze 661
caso con-waze "$W" "" waze 720
adb logcat -d -b crash | grep -q "$P" && echo "FALLA | hubo un cierre inesperado" >> "$R" || echo "BIEN  | ningún cierre inesperado" >> "$R"
cat "$R"; echo "bien $(grep -c ^BIEN "$R") · fallas $(grep -c ^FALLA "$R")"; ! grep -q ^FALLA "$R"
