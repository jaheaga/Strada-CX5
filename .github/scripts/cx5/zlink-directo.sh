#!/usr/bin/env bash
# El botón del celular entra directo a CarPlay o Android Auto si esa pantalla de ZLINK está prendida; si no, abre ZLINK como siempre.
# Uso: zlink-directo.sh APK CARPETA_DE_APPS SALIDA   En la carpeta, además, zlink-no.apk y zlink-cerradas.apk (build.sh con ZLINK_PANTALLAS). BORRA la app.
. "$(dirname "$0")/solo-emulador.sh"
APK=$1 APPS=$2 OUT=$3; mkdir -p "$OUT"; R=$OUT/resumen.txt; : > "$R"; P=com.stradacx5.launcher.debug; A=$P/com.stradaos.launcher.Main; Z=com.zjinnova.zlink; F=com.zjinnova.android.zlink.features.launcher
mkdir -p "$OUT/apps"; cp "$APPS"/com.*.apk "$OUT/apps/"; TODAS=$APPS; APPS=$OUT/apps; . "$(dirname "$0")/como-el-carro.sh"
adb logcat -G 8M; LOG=$OUT/registro.txt; adb logcat -v time > "$LOG" & LP=$!; trap 'kill $LP 2>/dev/null' EXIT
mira() { [ "$1" = 0 ] && echo "BIEN  | $2" | tee -a "$R" || echo "FALLA | $2" | tee -a "$R"; }
foto() { adb exec-out screencap -p > "$OUT/$1.png"; }
es() { adb shell am broadcast -f 32 -n com.tw.bt/falso.R -a falso.CELULAR --es n "'$1'" --es m "'$2'" >/dev/null; adb shell am broadcast -a com.android.bt.connected >/dev/null; sleep 7; }
# al inicio y con la ventana de Waze ya puesta; HOME mientras ella se abre la deja a pantalla completa, por eso se espera
mapa() { local i; for i in $(seq 24); do adb shell dumpsys window windows | grep -q StradaEsquina && return 0; sleep .5; done; return 1; }
casa() { adb shell input keyevent HOME; sleep 5; mapa || { adb shell input keyevent HOME; sleep 5; mapa; }; sleep 1; }
lugar() { adb logcat -c; hook boton-celular 7; C=$(adb logcat -d -s StradaCelular:I | tr -d '\r' | grep -o 'toque=[0-9,]*' | tail -1 | sed 's/toque=//;s/,/ /'); casa; }
# toca: lo que se pidió abrir, en orden, sin repetir la lectura: «Auto» (directo), «ZLINK» (el de siempre)
toca() { casa; local d=$(($(wc -l < "$LOG")+1)); adb shell "input tap $C${2:+; input tap $C}"; sleep "${1:-5}"; tail -n +$d "$LOG" | tr -d '\r' > "$OUT/toque.txt"; ABRIO=$(grep -a 'START u0' "$OUT/toque.txt" | grep -oE "cmp=$Z/[A-Za-z0-9_.]+" | sed "s#.*launcher\.##; s#.*falso.A#ZLINK#" | tr '\n' ' ' | sed 's/ $//'); DIJO=$(grep -ao 'StradaZlink.*' "$OUT/toque.txt" | sed 's/^[^:]*: //' | tr '\n' ';'); ENCIMA=$(adb shell dumpsys activity activities | tr -d '\r' | grep -m1 -E 'topResumedActivity|mResumedActivity' | grep -o 'com[^ ]*'); }
abre() { [ "$ABRIO" = "$1" ] && echo "$DIJO" | grep -q "$2"; mira $? "$3 | abrió «$ABRIO» | $DIJO"; }
prende() { adb shell pm enable $Z/$F.$1 >/dev/null; }
apaga() { adb shell pm disable $Z/$F.$1 >/dev/null; }
adb shell settings put system zlink_cierra 0; adb shell settings put system zlink_lento 0; adb shell am start -n $A >/dev/null; sleep 14; hook saltar 8
es "iPhone de prueba" ""; lugar
toca; abre ZLINK "está apagada" "apagada en el manifiesto: ZLINK de siempre"
for n in CarPlayActivity AutoActivity CarPlayAutoActivity; do prende $n; done
toca; abre CarPlayActivity "directo" "iPhone: directo a CarPlay"; echo "$ENCIMA" | grep -q "^$Z/"; mira $? "y ahí se queda | $ENCIMA"; foto 1-carplay
casa; adb shell dumpsys activity activities | tr -d '\r' | grep -m1 -E 'topResumedActivity|mResumedActivity' | grep -qE "$P|com.waze"; mira $? "el botón de inicio vuelve a StradaAuto"; adb shell dumpsys window windows | grep -q StradaEsquina; mira $? "y vuelve la ventana del mapa"; foto 2-vuelve
toca; abre CarPlayActivity directo "otra vez, con esa pantalla ya abierta por detrás"; echo "$ENCIMA" | grep -q "^$Z/"; mira $? "y pasa adelante | $ENCIMA"
casa; d=$(($(wc -l < "$LOG")+1)); adb shell "input tap $C; sleep 3; input keyevent BACK"; sleep 5; tail -n +$d "$LOG" > "$OUT/atras.txt"; [ "$(grep -a 'START u0' "$OUT/atras.txt" | grep -c "cmp=$Z/")" = 1 ] && grep -aq 'StradaAuto volvió' "$OUT/atras.txt"; mira $? "«Atrás» después de ver CarPlay vuelve a StradaAuto y no abre el menú | $(grep -ao 'StradaZlink.*' "$OUT/atras.txt" | tr '\r\n' '  ')"
toca 5 dos; [ "$(echo $ABRIO | tr ' ' '\n' | sort -u)" = CarPlayActivity ]; mira $? "dos toques: solo CarPlay | $ABRIO | $DIJO"; echo "$ENCIMA" | grep -q "^$Z/"; mira $? "y queda abierta"
# ZLINK recién muerto y lento, con la ventana de Waze puesta: el respaldo no pone el menú encima
lento() { casa; adb shell dumpsys window windows | grep -q StradaEsquina; mira $? "($1) la ventana del mapa estaba puesta"; adb shell am force-stop $Z; adb shell settings put system zlink_lento 4; }
lento "ZLINK lento"; toca 9; [ "$ABRIO" = CarPlayActivity ]; mira $? "ZLINK recién muerto, tarda 4 s: solo CarPlay, sin menú encima | $ABRIO | $DIJO"; echo "$ENCIMA" | grep -q "^$Z/.*CarPlay"; mira $? "y queda CarPlay delante | $ENCIMA"
lento "toques casi juntos"; d=$(($(wc -l < "$LOG")+1)); adb shell "input tap $C & input tap $C; wait"; sleep 9; tail -n +$d "$LOG" > "$OUT/juntos.txt"; [ "$(grep -a 'START u0' "$OUT/juntos.txt" | grep -c "cmp=$Z/")" = 1 ]; mira $? "dos toques casi juntos: se pide una sola vez | $(grep -ao 'StradaZlink.*' "$OUT/juntos.txt" | tr '\r\n' '  ')"
# se va a otra app, o al inicio, antes de 1,5 s
lento "otra app"; d=$(($(wc -l < "$LOG")+1)); adb shell "input tap $C; sleep 0.4; am start -n com.navimods.radio/falso.A >/dev/null"; sleep 9; tail -n +$d "$LOG" > "$OUT/otra.txt"; [ "$(grep -a 'START u0' "$OUT/otra.txt" | grep -c "cmp=$Z/")" = 1 ]; mira $? "se fue a otra app enseguida: no se abre ZLINK después | $(grep -a 'START u0' "$OUT/otra.txt" | grep -o 'cmp=[^ ]*' | tr '\n' ' ')"
adb shell settings put system zlink_lento 0
casa; es "Galaxy de prueba" ""; lugar; toca; abre AutoActivity directo "Android: directo a Android Auto"
casa; es "Cel" DA:A1:19:0A:0B:0C; lugar; toca; abre CarPlayAutoActivity directo "sin saber cuál: la de los dos"
apaga CarPlayAutoActivity; toca; abre ZLINK "está apagada" "se apagó después: ZLINK de siempre"; prende CarPlayAutoActivity
adb shell am force-stop $Z; adb shell settings put system zlink_cierra 1; toca 6; abre "CarPlayAutoActivity ZLINK" "se cerró sola" "se cierra sola: abre ZLINK"; adb shell settings put system zlink_cierra 0
lento "frío y se cierra"; adb shell settings put system zlink_cierra 1; toca 10; abre "CarPlayAutoActivity ZLINK" "se cerró sola" "ZLINK recién muerto, tarda 4 s y se cierra sin mostrarse: abre ZLINK"; adb shell settings put system zlink_cierra 0; adb shell settings put system zlink_lento 0
adb uninstall $Z >/dev/null; adb install -r -g "$TODAS/zlink-cerradas.apk" >/dev/null; for n in CarPlayActivity AutoActivity CarPlayAutoActivity; do prende $n; done; toca; abre ZLINK "no es para otras apps" "no exported: ZLINK de siempre"
adb uninstall $Z >/dev/null; adb install -r -g "$TODAS/zlink-no.apk" >/dev/null; toca; abre ZLINK "no existe" "un ZLINK sin esas pantallas: el de siempre"
# lo escogido en Ajustes manda
adb uninstall $Z >/dev/null; adb install -r -g "$APPS/$Z.apk" >/dev/null; for n in CarPlayActivity AutoActivity CarPlayAutoActivity; do prende $n; done
casa; es "Galaxy de prueba" ""; adb shell am force-stop $P; adb exec-out run-as $P cat shared_prefs/launcher.xml | sed 's#</map>#<string name="aa">com.navimods.radio/falso.A</string></map>#' > $OUT/p.xml; adb push $OUT/p.xml /data/local/tmp/p.xml >/dev/null; adb shell run-as $P cp /data/local/tmp/p.xml shared_prefs/launcher.xml
adb shell am start -n $A >/dev/null; sleep 16; lugar; toca; [ -z "$ABRIO$DIJO" ] && grep -aq 'START u0.*com.navimods.radio' "$OUT/toque.txt"; mira $? "la app escogida en Ajustes manda | $ENCIMA"
adb shell run-as $P cp /data/local/tmp/l.xml shared_prefs/launcher.xml; adb shell am force-stop $P; adb shell am start -n $A >/dev/null; sleep 16; lugar
casa; d=$(($(wc -l < "$LOG")+1)); adb shell "input tap $C; sleep 0.4; input keyevent HOME"; sleep 6; tail -n +$d "$LOG" > "$OUT/inicio.txt"; [ "$(grep -a 'START u0' "$OUT/inicio.txt" | grep -c "cmp=$Z/")" = 1 ]; mira $? "volvió al inicio enseguida: no se abre ZLINK después | $(grep -ao 'StradaZlink.*' "$OUT/inicio.txt" | tr '\r\n' '  ')"
! grep -a 'StradaZlink' "$LOG" | grep -qaiE 'prueba|galaxy|iphone|0A:0B'; mira $? "el registro no dice nada del celular"
! grep -aqE "FATAL EXCEPTION|ANR in $P" "$LOG"; mira $? "ningún cierre inesperado"
echo "bien $(grep -c ^BIEN "$R") · fallas $(grep -c ^FALLA "$R")"
