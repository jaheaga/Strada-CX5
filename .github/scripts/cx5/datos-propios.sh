#!/bin/bash
# «Datos propios» con el auto simulado: se importan las listas del Mazda, se ven, el que pase su límite se ve y no suena, y el motor sigue contestando.
# Uso: datos-propios.sh APK SALIDA   Con varios emuladores, ANDROID_SERIAL dice en cuál. Emulador «default» de 1920x720. BORRA la app. Las capturas hay que mirarlas.
case "$(adb shell getprop ro.hardware | tr -d '\r')" in ranchu|goldfish) ;; *) echo "Esto BORRA la app: solo en un emulador"; exit 1;; esac
APK=$1; OUT=$2; mkdir -p "$OUT"; R=$OUT/propios.txt; : > "$R"; L=$(cd "$(dirname "$0")/../../.." && pwd)/docs/datos-mazda-cx5
APT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1); P=$("$APT/aapt2" dump packagename "$APK"); A=$P/com.stradaos.launcher.Main
mira() { [ "$1" = 0 ] && echo "BIEN  | $2" | tee -a "$R" || echo "FALLA | $2" | tee -a "$R"; }
hook() { adb shell am start -n "$A" --es prueba "'$1'" >/dev/null 2>&1; sleep "$2"; }
foto() { adb exec-out screencap -p > "$OUT/$1.png"; }
ultimo() { adb logcat -d -s StradaCaso:I | tr -d '\r' | grep -a "propio $1" | tail -1; }
info() { local i; for i in 1 2 3 4 5 6 7 8; do hook propio-info 2; D=$(ultimo info); echo "$D" | grep -qE "$1" && return 0; done; return 1; }
lista() { adb push "$L/$1" /data/local/tmp/l.csv >/dev/null; adb shell chmod 644 /data/local/tmp/l.csv; adb shell run-as "$P" sh -c "'cp /data/local/tmp/l.csv files/l.csv'"; hook "propio-csv:/data/data/$P/files/l.csv" 3; }
atras() { adb shell input keyevent 4; sleep 2; }
adb shell wm density 240; adb uninstall "$P" >/dev/null 2>&1; adb install -r -g "$APK" | tail -1; adb shell cmd package set-home-activity "$A" >/dev/null
adb shell am start -n "$A" >/dev/null; sleep 14; hook saltar 12; hook idioma:es 6; adb logcat -c; hook tema:oscuro 7; hook obd-demo 15
hook obd-ajustes:obd_own 4; foto 1-vacia
lista 1-bateria-motor-caja.csv; foto 2-importada; ultimo importar | grep -q 'ok=12 escriben=0 malos=0 repetidos=0 encendidos=true'; mira $? "la primera lista entra completa y encendida ($(ultimo importar | grep -o 'ok=.*'))"; atras
lista 2-llantas-y-freno.csv; ultimo importar | grep -q 'ok=9 escriben=0 malos=0 repetidos=0 encendidos=false'; mira $? "la segunda entra apagada: hasta 12 a la vez"; atras
info 'guardados=21 pausa=false.*estado=vivo'; mira $? "un auto que no tiene esos datos sigue vivo y sin pausa ($(echo "$D" | grep -o 'guardados.*'))"
[ -n "$D" ] && ! echo "$D" | grep -oE '· [^=]+=[^ ]+' | head -12 | grep -qE '=-?[0-9]'; mira $? "y los que no contesta quedan sin número"
hook obd-ajustes:obd_own 4; foto 3-listas; adb shell input swipe 1100 620 1100 120 500; sleep 2; foto 4-listas-abajo
hook tema:claro 7; hook diseno:letra-3 6; hook obd-ajustes:obd_own 4; foto 5-claro-letra
hook propio-borrar 3; hook propio-ejemplos 3; atras; info '=[0-9]+ °C.*estado=vivo'; mira $? "los de ejemplo contestan de otros computadores y el motor sigue vivo"
hook diseno:letra-1 5; hook tema:oscuro 7; hook obd-ajustes:obd_own 4; foto 6-ejemplos; hook obd-panel 5; foto 7-panel; atras
ID=$(adb shell run-as "$P" cat shared_prefs/launcher.xml | tr -d '\r' | grep obd_own | sed 's/&quot;/"/g' | grep -oE '"id":"[0-9a-z]+"' | head -1 | cut -d'"' -f4)
adb logcat -c; hook "propio-aviso:$ID:1" 10; info '![12].*estado=vivo'; mira $? "con un límite puesto a mano, la alerta sale (nivel en el dato)"; hook inicio 3; foto 8-alerta
adb shell run-as "$P" cat shared_prefs/launcher.xml > "$OUT/ajustes.xml"; [ -s "$OUT/ajustes.xml" ] && ! grep -q 'name="obd_voice" value="true"' "$OUT/ajustes.xml"; mira $? "y el sonido de las alertas sigue apagado (que calle de verdad lo prueba escaner-jvm.sh)"
hook propio-pausa 2; info 'pausa=true.*estado=vivo'; mira $? "en pausa, el motor sigue"; hook obd-ajustes:obd_own 4; foto 9-pausa
! adb logcat -d -b crash | grep -q "Process: $P"; mira $? "ningún cierre inesperado"
echo "bien $(grep -c ^BIEN "$R") · fallas $(grep -c ^FALLA "$R")" | tee -a "$R"; [ "$(grep -c ^FALLA "$R")" = 0 ]
