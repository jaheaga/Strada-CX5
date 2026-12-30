#!/bin/bash
# El botón de Android Auto / CarPlay de la barra: qué dice con cada celular, que los demás no se muevan, qué abre y qué queda guardado.
# Uso: celular.sh APK CARPETA_DE_APPS SALIDA   (las apps: build.sh CARPETA "com.zjinnova.zlink ZLINK"). Emulador limpio de 1920x720;
# con varios, ANDROID_SERIAL dice en cuál. BORRA la app. Los celulares son inventados y los avisos, los de com.tw.bt.
# Las capturas hay que mirarlas. Que la unidad mande de verdad el nombre y la dirección solo se ve en el carro.
APK=$1; APPS=$2; OUT=$3; mkdir -p "$OUT"; R=$OUT/resumen.txt; : > "$R"; D=$(cd "$(dirname "$0")/../../.." && pwd)
APT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1); P=$("$APT/aapt2" dump packagename "$APK"); A=$P/com.stradaos.launcher.Main
mira() { [ "$1" = 0 ] && echo "BIEN  | $2" | tee -a "$R" || echo "FALLA | $2" | tee -a "$R"; }
hook() { adb shell am start -n "$A" --es prueba "'$1'" >/dev/null 2>&1; sleep "${2:-3}"; }
foto() { sleep 1; adb exec-out screencap -p > "$OUT/$1.png"; }
es() { adb shell am broadcast -a com.unisound.intent.action.SEND_PAIR_INFO --es pairName "'$1'" --es pairMac "'$2'" >/dev/null; sleep 2; }
ui() { local i; for i in 1 2 3 4 5 6; do adb shell "rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml" >/dev/null 2>&1; adb exec-out cat /sdcard/u.xml > "$OUT/u.xml" 2>/dev/null; grep -q "$1" "$OUT/u.xml" && return 0; sleep 1; done; return 1; }
# el inicio no lo lee uiautomator (el mapa se mueve): lo cuenta la app
estado() { adb logcat -c -b main; hook celular 1; local i; for i in 1 2 3 4 5 6 7 8; do S=$(adb logcat -d -s StradaCelular:I | tr -d '\r' | grep -ao '«.*' | tail -1); [ -n "$S" ] && break; sleep 1; done; }
quietos() { local s=${S#*sigue=}; s=${s%% *}; : "${SIGUE:=$s}"; [ -n "$s" ] && [ "$s" = "$SIGUE" ]; mira $? "$1: los demás no se mueven ($s)"; case "$S" in *CORTADO*|"") false;; esac; mira $? "$1: el nombre no sale cortado"; }
dice() { estado; case "$S" in "«$1»"*) true;; *) false;; esac; mira $? "$2: dice «$1» | $S"; quietos "$2"; }
vacio() { dice "" "$1"; }
abrio() { adb logcat -d -s ActivityTaskManager:I | grep START | grep -q com.zjinnova.zlink; }
toca() { estado; local c=${S#*toque=}; c=${c%% *}; adb shell input tap ${c/,/ }; sleep 4; }
marca() { python3 -c 'import sys; b=open(sys.argv[1],"rb").read(); print(":".join("%02X"%x for x in b[300:303])+":0A:0B:0C")' "$D/app/src/main/assets/celular/$1.bin"; }
APPLE=$(marca iphone); OTRO=$(marca android); NADIE=00:00:0C:0A:0B:0C; AZAR=DA:A1:19:0A:0B:0C

adb root >/dev/null; sleep 3; adb wait-for-device; adb shell wm size 1920x720; adb shell wm density 240
for p in com.tw.bt com.tw.service com.navimods.radio com.google.android.apps.youtube.music com.zjinnova.zlink; do adb uninstall $p >/dev/null 2>&1; adb install -r -g "$APPS/$p.apk" | grep -q Success || echo "FALLA | no se instaló $p" | tee -a "$R"; done;
adb uninstall "$P" >/dev/null 2>&1; adb install -r -g "$APK" | tail -1; adb shell cmd package set-home-activity "$A" >/dev/null; adb shell settings put system MCUID 558
# como en el carro: NavRadio+ puesta en la barra, sin lista propia todavía
cat > "$OUT/ajustes.xml" <<'X'
<?xml version="1.0" encoding="utf-8" standalone="yes" ?>
<map><boolean name="setup_done" value="true"/><string name="premium_theme">aauto</string><string name="lang">es</string><string name="dock_0">app:com.navimods.radio/falso.A</string></map>
X
U=$(adb shell stat -c %u /data/data/$P | tr -d '\r'); adb shell mkdir -p /data/data/$P/shared_prefs; adb push "$OUT/ajustes.xml" /data/data/$P/shared_prefs/launcher.xml >/dev/null; adb shell chown -R $U:$U /data/data/$P/shared_prefs; adb shell restorecon -R /data/data/$P
adb logcat -c; adb shell am start -n "$A" >/dev/null; sleep 14; hook saltar 8; hook tema:oscuro 6
adb shell cat /data/data/$P/shared_prefs/launcher.xml > "$OUT/despues.xml"; grep 'aa_dock"' "$OUT/despues.xml" | grep -q 'fn:celular'; mira $? "toma el puesto de NavRadio+"
! grep 'aa_dock"' "$OUT/despues.xml" | grep -q navimods; mira $? "NavRadio+ sale de la barra"; adb shell pm path com.navimods.radio | grep -q package; mira $? "y sigue instalada"
vacio "sin celular"; foto 1-sin-celular
es "Cel de Prueba" $OTRO; dice "Android Auto" "marca de Android"; foto 2-android
es "Cel de Prueba" $APPLE; dice "CarPlay" "dirección de Apple"; foto 3-iphone
es "Galaxy de Prueba" $AZAR; dice "Android Auto" "por el nombre"
es "Galaxy de Prueba" $APPLE; dice "Android Auto o CarPlay" "nombre y marca se contradicen"
es "Cel de Prueba" $AZAR; dice "Android Auto o CarPlay" "dirección al azar"
es "Cel de Prueba" $NADIE; dice "Android Auto o CarPlay" "marca que no está en la lista"; foto 4-los-dos
toca; abrio; mira $? "con la duda abre ZLINK"
adb shell am start -n "$A" >/dev/null; sleep 4; es "Cel de Prueba" $OTRO; toca; abrio; mira $? "Android Auto abre ZLINK sin preguntar"
adb shell am start -n "$A" >/dev/null; sleep 4; adb shell am broadcast -a com.android.bt.disconnected >/dev/null; sleep 5; vacio "se fue sin decir más"
# letra grande y tema claro
es "Cel de Prueba" $NADIE; hook tema:claro 8; foto 5-los-dos-claro; es "Cel de Prueba" $OTRO; foto 6-android-claro
hook diseno:letra-3 8; SIGUE=; dice "Android Auto" "letra grande"; foto 7-android-letra-claro; es "Cel de Prueba" $NADIE; dice "Android Auto o CarPlay" "letra grande"; foto 8-los-dos-letra-claro; es "Cel de Prueba" $APPLE; foto 9-iphone-letra-claro; hook tema:oscuro 8; es "Cel de Prueba" $NADIE; foto 10-los-dos-letra-oscuro; hook diseno:letra-1 8
# corregirlo en Ajustes, y que lo recuerde sin guardar nombre ni dirección
hook ajustes:4 5; adb shell input swipe 1100 600 1100 330 600; sleep 2; ui 'Celular conectado'; mira $? "Ajustes deja corregirlo"; foto 11-ajustes
c=$(python3 -c 'import re,sys
for n in re.findall(r"<node [^>]+>",open(sys.argv[1],encoding="utf8").read()):
    if re.search(r" text=\"iPhone ?\"",n): b=list(map(int,re.findall(r"\d+",re.search(r"bounds=\"([^\"]+)",n).group(1)))); print((b[0]+b[2])//2,(b[1]+b[3])//2); break' "$OUT/u.xml"); adb shell input tap $c; sleep 3; foto 12-ajustes-escogido
adb shell am force-stop $P; sleep 1; adb shell am start -n "$A" >/dev/null; sleep 12; SIGUE=; es "Cel de Prueba" $NADIE; dice "CarPlay" "lo corregido se recuerda al volver a arrancar"
F=$(adb shell find /data/data/$P -name celulares | tr -d '\r'); case "$F" in */no_backup/*) true;; *) false;; esac; mira $? "lo recordado queda fuera de la copia de Android"
adb shell grep -rilE "'Cel de Prueba|0A:?0B:?0C'" /data/data/$P | tr -d '\r' > "$OUT/guardado.txt"; [ ! -s "$OUT/guardado.txt" ]; mira $? "no guarda el nombre ni la dirección"
PID=$(adb shell pidof $P | tr -d '\r'); ! adb logcat -d --pid=$PID | grep -qiE 'Cel de Prueba|0A:?0B:?0C'; mira $? "ni salen en el registro"
! adb logcat -d -b crash | grep -q "$P"; mira $? "ningún cierre inesperado"
echo "bien $(grep -c ^BIEN "$R") · fallas $(grep -c ^FALLA "$R")"
