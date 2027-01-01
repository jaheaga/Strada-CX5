#!/usr/bin/env bash
# La estrella de la radio: un toque la pone y otro la quita, «Deshacer» la devuelve a su puesto y nunca deshace otra cosa.
# Uso: estrella.sh APK CARPETA_DE_APPS SALIDA   BORRA la app. Las capturas hay que mirarlas.
. "$(dirname "$0")/solo-emulador.sh"
APK=$1 APPS=$2 OUT=$3; mkdir -p "$OUT"; R=$OUT/resumen.txt; : > "$R"; P=com.stradacx5.launcher.debug; A=$P/com.stradaos.launcher.Main
. "$(dirname "$0")/como-el-carro.sh"
# tres guardadas con la versión anterior; suena la del medio
python3 - "$OUT/l.xml" <<'PY'
import sys; f=sys.argv[1]; s=open(f).read(); open(f,'w').write(s.replace('</map>','<string name="cx5_radio_favs">[[10090,&quot;Caracol&quot;],[10190,&quot;Inventada&quot;],[10290,&quot;Tropicana&quot;]]</string></map>'))
PY
adb push $OUT/l.xml /data/local/tmp/l.xml >/dev/null; adb shell run-as $P cp /data/local/tmp/l.xml shared_prefs/launcher.xml
mira() { [ "$1" = 0 ] && echo "BIEN  | $2" | tee -a "$R" || echo "FALLA | $2" | tee -a "$R"; }
toca() { adb shell input tap $1 $2; sleep "${3:-1}"; }
foto() { adb exec-out screencap -p > "$OUT/$1.png"; }
favs() { adb shell run-as $P cat shared_prefs/launcher.xml | tr -d '\r' | grep -o 'cx5_radio_favs">[^<]*' | grep -oE '\[[0-9]{3,5},' | tr -d '[,' | tr '\n' ' ' | sed 's/ $//'; }
son() { local f=$(favs); [ "$f" = "$1" ]; mira $? "$2 | $f"; }
T="10090 10190 10290"; ESTRELLA="1867 95"; DESHACER="1840 173"
adb shell am start -n $A >/dev/null; sleep 14; hook saltar 8; hook diseno:letra-3 8
toca 1433 94 7; toca 1491 303 4; son "$T" "las que ya tenía siguen"; foto 1-llena
toca $ESTRELLA; son "10090 10290" "un toque la quita"; foto 2-deshacer; toca $DESHACER; son "$T" "Deshacer la devuelve a su puesto"; foto 3-devuelta
toca $ESTRELLA; toca $ESTRELLA; son "$T" "la estrella otra vez también"
adb logcat -c; toca $ESTRELLA 6.4; son "10090 10290" "la quita"; toca $DESHACER; foto 4-vacia; son "10090 10290" "pasados unos segundos ya no hay Deshacer"; ! adb logcat -d | grep -q 'START u0'; mira $? "y el toque que llega tarde no abre nada"
toca $ESTRELLA; son "10090 10290 10190" "ponerla después: queda de última"; foto 5-puesta
# cambia de emisora con Deshacer a la vista: no puede deshacer otra cosa
toca $ESTRELLA; toca 1375 303 4; foto 6-otra-emisora; son "10090 10290" "cambió de emisora: no cambió nada"
toca $ESTRELLA; son "10290" "quita la que suena ahora"; toca 1359 94 3; foto 7-otra-fuente; toca 1433 94 4; foto 8-vuelve; son "10290" "cambió de fuente: tampoco"
# toda la zona: las esquinas de los 114 px
for c in "1805 64" "1908 64" "1805 168" "1906 166"; do a=$(favs); toca ${c% *} ${c#* } 9; b=$(favs); [ "$a" != "$b" ]; mira $? "responde en $c"; done
a=$(favs); toca 1763 95 4; b=$(favs); [ "$a" = "$b" ]; mira $? "AM no toca la estrella"; foto 9-am; toca $ESTRELLA; foto 10-am-favorita; toca $ESTRELLA 7; toca 1696 95 4
# con la perilla: se recorre hasta la estrella y se oprime
a=$(favs); n=0; for i in $(seq 40); do adb shell input keyevent DPAD_RIGHT; adb logcat -c; hook boton-celular .7; adb logcat -d -s StradaCelular:I | tail -1 | grep -qE 'perilla=(Agregar|Quitar)' && { n=1; break; }; done; foto 11-perilla; adb shell input keyevent DPAD_CENTER; sleep 1; b=$(favs); [ $n = 1 ] && [ "$a" != "$b" ]; mira $? "la perilla llega a la estrella y la oprime"
hook tema:claro 9; toca 1433 94 5; foto 12-claro; toca $ESTRELLA; foto 13-claro-tocada
hook diseno:letra-1 8; toca $ESTRELLA; toca $ESTRELLA; foto 14-letra-normal
adb logcat -d -b crash > $OUT/cierres.txt; ! grep -q "$P" $OUT/cierres.txt; mira $? "ningún cierre inesperado"
echo "bien $(grep -c ^BIEN "$R") · fallas $(grep -c ^FALLA "$R")"
