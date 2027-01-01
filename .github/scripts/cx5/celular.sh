#!/bin/bash
# El botón de Android Auto / CarPlay de la barra: qué dice con cada celular, cuándo entra y sale y que nada se corra bajo el dedo ni la
# perilla, de dónde sale su logo, qué abre y qué queda guardado.
# Uso: celular.sh APK CARPETA_DE_APPS SALIDA   (las apps: build.sh CARPETA "com.zjinnova.zlink ZLINK"). Emulador limpio de 1920x720;
# con varios, ANDROID_SERIAL dice en cuál. BORRA la app. Los celulares son inventados y los avisos, los de com.tw.bt.
# Las capturas hay que mirarlas. Que la unidad mande de verdad el nombre y la dirección solo se ve en el carro.
. "$(dirname "$0")/solo-emulador.sh"
APK=$1; APPS=$2; OUT=$3; mkdir -p "$OUT"; R=$OUT/resumen.txt; : > "$R"; D=$(cd "$(dirname "$0")/../../.." && pwd)
APT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1); P=$("$APT/aapt2" dump packagename "$APK"); A=$P/com.stradaos.launcher.Main
mira() { [ "$1" = 0 ] && echo "BIEN  | $2" | tee -a "$R" || echo "FALLA | $2" | tee -a "$R"; }
hook() { adb shell am start -n "$A" --es prueba "'$1'" >/dev/null 2>&1; sleep "${2:-3}"; }
foto() { sleep 1; adb exec-out screencap -p > "$OUT/$1.png"; }
# la app de Bluetooth simulada (R.java) contesta lo que se le ponga; «avisa» es lo que manda la de fábrica cuando algo cambia
pone() { local n=$1 m=$2; shift 2; adb shell am broadcast -f 32 -n com.tw.bt/falso.R -a falso.CELULAR --es n "'$n'" --es m "'$m'" "$@" >/dev/null; }
avisa() { adb shell am broadcast -a com.android.bt.$1 >/dev/null; }
es() { pone "$1" "$2"; avisa connected; sleep 6; }
ui() { local i; for i in 1 2 3 4 5 6; do adb shell "rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml" >/dev/null 2>&1; adb exec-out cat /sdcard/u.xml > "$OUT/u.xml" 2>/dev/null; grep -q "$1" "$OUT/u.xml" && return 0; sleep 1; done; return 1; }
# el inicio no lo lee uiautomator (el mapa se mueve): lo cuenta la app
estado() { local i n; n=$(grep -ac StradaCelular "$LOG"); S=; hook boton-celular 1; for i in 1 2 3 4 5 6 7 8; do [ "$(grep -ac StradaCelular "$LOG")" -gt "$n" ] && { S=$(grep -a StradaCelular "$LOG" | tr -d '\r' | tail -1 | grep -ao '«.*'); break; }; sleep 1; done; }
# al entrar o salir el celular los demás no cambian de tamaño y todos quedan centrados
campo() { echo "$S" | grep -o "$1=[^ ]*" | tail -1 | cut -d= -f2; }
centrados() { local l=$(campo lado) a=$(campo aire); : "${LADO:=$l}"; [ -n "$l" ] && [ "$l" = "$LADO" ] && echo "$a" | awk -F, '{d=$1-$2; exit !(NF==2 && $1>=0 && $2>=0 && d<=3 && d>=-3)}'; mira $? "$1: centrados y del mismo tamaño (lado $l, aire $a)"; case "$S" in *CORTADO*|"") false;; esac; mira $? "$1: el nombre no sale cortado"; }
dice() { estado; case "$S" in "«$1»"*) true;; *) false;; esac; mira $? "$2: dice «$1» | $S"; centrados "$2"; }
vacio() { local i; for i in 1 2 3 4; do estado; case "$S" in "«»"*) break;; esac; sleep 3; done; dice "" "$1"; }
# la simulada se cierra sola: se cuenta que el toque la haya abierto, una vez
abiertas() { grep -aE "START u0.*cmp=com.zjinnova.zlink" "$LOG" | wc -l; }
abrio() { [ "$(abiertas)" = $((ANTES + 1)) ]; }
toca() { estado; ANTES=$(abiertas); local c=${S#*toque=}; c=${c%% *}; adb shell input tap ${c/,/ }; sleep 4; }
marca() { python3 -c 'import sys; b=open(sys.argv[1],"rb").read(); print(":".join("%02X"%x for x in b[300:303])+":0A:0B:0C")' "$D/app/src/main/assets/celular/$1.bin"; }
APPLE=$(marca iphone); OTRO=$(marca android); NADIE=00:00:0C:0A:0B:0C; AZAR=DA:A1:19:0A:0B:0C

adb root >/dev/null; sleep 3; adb wait-for-device; adb shell wm size 1920x720; adb shell wm density 240
for p in com.google.android.projection.gearhead com.tw.bt com.tw.service com.navimods.radio com.google.android.apps.youtube.music com.zjinnova.zlink; do adb uninstall $p >/dev/null 2>&1; adb install -r -g "$APPS/$p.apk" | grep -q Success || echo "FALLA | no se instaló $p" | tee -a "$R"; done;
adb uninstall "$P" >/dev/null 2>&1; adb install -r -g "$APK" | tail -1; adb shell cmd package set-home-activity "$A" >/dev/null; adb shell settings put system MCUID 558
# como en el carro: NavRadio+ puesta en la barra, sin lista propia todavía
cat > "$OUT/ajustes.xml" <<'X'
<?xml version="1.0" encoding="utf-8" standalone="yes" ?>
<map><boolean name="setup_done" value="true"/><string name="premium_theme">aauto</string><string name="lang">es</string><string name="dock_0">app:com.navimods.radio/falso.A</string></map>
X
U=$(adb shell stat -c %u /data/data/$P | tr -d '\r'); adb shell mkdir -p /data/data/$P/shared_prefs; adb push "$OUT/ajustes.xml" /data/data/$P/shared_prefs/launcher.xml >/dev/null; adb shell chown -R $U:$U /data/data/$P/shared_prefs; adb shell restorecon -R /data/data/$P
LOG=$OUT/registro.txt; adb logcat -c; adb logcat -v threadtime > "$LOG" & LP=$!; trap 'kill $LP 2>/dev/null' EXIT
barra() { adb shell cat /data/data/$P/shared_prefs/launcher.xml > "$OUT/despues.xml"; }
pone "" "" --ez calla true; adb shell am start -n "$A" >/dev/null; sleep 14; hook saltar 8; hook tema:oscuro 6
barra; ! grep -q 'fn:celular' "$OUT/despues.xml"; mira $? "si la unidad no contesta, NavRadio+ se queda"; foto 0-no-contesta
pone "" ""; avisa connected; sleep 6; barra; ! grep -q 'fn:celular' "$OUT/despues.xml"; mira $? "ni se quita mientras no haya un celular"
es "Cel de Prueba" 00:00:0C:0A:0B:0C; sleep 2; es "" ""
barra; grep 'aa_dock"' "$OUT/despues.xml" | tr -d '\\' | grep -q 'app:com.navimods.radio/falso.A&quot;,&quot;&quot;,&quot;fn:celular'; mira $? "toma el puesto de NavRadio+, y una versión anterior todavía la encuentra"
adb shell pm path com.navimods.radio | grep -q package; mira $? "y sigue instalada"
vacio "sin celular"; foto 1-sin-celular
es "Cel de Prueba" $OTRO; dice "Android Auto" "marca de Android"; foto 2-android
es "Cel de Prueba" $APPLE; dice "CarPlay" "dirección de Apple"; foto 3-iphone
es "Galaxy de Prueba" $AZAR; dice "Android Auto" "por el nombre"
es "Galaxy de Prueba" $APPLE; dice "Android Auto o CarPlay" "nombre y marca se contradicen"
es "Cel de Prueba" $AZAR; dice "Android Auto o CarPlay" "dirección al azar"
es "Galaxy de Prueba" ""; dice "Android Auto" "sin dirección, por el nombre"; es "Cel de Prueba" "no es"; dice "Android Auto o CarPlay" "dirección que no se entiende"
es "Cel de Prueba" $NADIE; dice "Android Auto o CarPlay" "marca que no está en la lista"; foto 4-los-dos
toca; abrio; mira $? "con la duda abre ZLINK"
adb shell am start -n "$A" >/dev/null; sleep 4; es "Cel de Prueba" $OTRO; toca; abrio; mira $? "Android Auto abre ZLINK sin preguntar"
adb shell am start -n "$A" >/dev/null; sleep 4; for i in 1 2 3 4 5 6; do avisa disconnected; done; sleep 7; dice "Android Auto" "avisos repetidos con el celular puesto"
pone "" "" --ei antes 1; avisa disconnected; sleep 6; vacio "se fue, y al principio contesta el de antes"; sleep 5
pone "Cel de Prueba" $APPLE --ei antes 1; avisa connected; sleep 5; dice "CarPlay" "se conectó, y al principio contesta vacío"; sleep 5
pone "" "" --ez calla true; avisa disconnected; sleep 9; vacio "se fue y no contesta"
es "Cel de Prueba" $OTRO; sleep 5; adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 3; pone "Cel de Prueba" $APPLE; avisa connected; sleep 4
adb shell am start -n "$A" >/dev/null; sleep 4; dice "CarPlay" "cambió de celular con otra app encima"; sleep 5
adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 3; pone "Cel de Prueba" $OTRO --ei antes 1; avisa connected; sleep 1; adb shell am start -n "$A" >/dev/null; sleep 6; dice "Android Auto" "al volver contesta primero el de antes"; sleep 5
adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 3; pone "" "" --ez calla true; avisa disconnected; sleep 1; adb shell am start -n "$A" >/dev/null; sleep 9; vacio "se fue con otra app encima y no contesta"
# cuándo entra y sale. «nada» mira cada segundo, N segundos, que los botones sigan donde estaban
donde() { estado; campo botones; }
nada() { local i a=$1 b; for i in $(seq $2); do b=$(donde); [ "$b" = "$a" ] || return 1; done; }
llega() { local i b; for i in $(seq $2); do b=$(donde); [ -n "$b" ] && [ "$b" != "$1" ] && return 0; done; return 1; }
es "" ""; vacio "sin celular, otra vez"; B0=$(donde)
pone "Cel de Prueba" $OTRO; avisa connected; sleep .8; pone "" ""; avisa disconnected; nada "$B0" 6; mira $? "se conecta menos de 2 s: no entra"
pone "Cel de Prueba" $OTRO; avisa connected; llega "$B0" 7; mira $? "conectado, entra"; sleep 4; B1=$(donde)
pone "" ""; avisa disconnected; sleep 5; pone "Cel de Prueba" $OTRO; avisa connected; nada "$B1" 12; mira $? "el Bluetooth parpadea 5 s: nada se mueve"
pone "" ""; avisa disconnected; nada "$B1" 4; mira $? "se fue: todavía no sale"; llega "$B1" 14; mira $? "se fue de verdad: sale"; sleep 4
# aquí no se le pregunta a la app, que eso la interrumpe: se cuentan las veces que dijo que se movió
veces() { grep -ac 'StradaBarra.*el celular' "$LOG"; }
V=$(veces); adb shell input swipe 45 300 45 300 9000 & sleep 1; pone "Cel de Prueba" $OTRO; avisa connected; sleep 7; [ $(veces) = $V ]; mira $? "con el dedo en la barra no entra"; wait $!; sleep 1.5; [ $(veces) = $V ]; mira $? "ni apenas lo levanta"; adb shell input keyevent BACK; sleep 5; [ $(veces) = $((V+1)) ]; mira $? "después sí"
adb shell am start -n "$A" >/dev/null; sleep 5; V=$(veces); pone "" ""; avisa disconnected; for i in 1 2 3 4 5 6 7 8; do adb shell input keyevent DPAD_DOWN; sleep .3; adb shell input keyevent DPAD_UP; sleep 1.7; done
foto perilla; [ $(veces) = $V ]; mira $? "con la perilla en la barra no sale"; sleep 14; [ $(veces) = $((V+1)) ]; mira $? "después sí"
# el dedo ya iba en camino: se toca apenas se corren, y ese toque no abre nada
adb shell input swipe 45 620 45 620 50; adb shell input keyevent HOME; sleep 5; B0=$(donde); Y=$(echo $B0 | awk -F, '{print $(NF-1)}'); n=$(grep -ac "START u0" "$LOG"); c=$(grep -ac "venía en camino: no cuenta" "$LOG"); adb logcat -c
pone "Cel de Prueba" $OTRO; adb shell "am broadcast -a com.android.bt.connected >/dev/null; logcat -s StradaBarra:I | while read l; do case \"\$l\" in *'entra el celular'*) input tap 45 $Y; break;; esac; done" & T=$!; sleep 9; kill $T 2>/dev/null
[ "$(grep -ac "venía en camino: no cuenta" "$LOG")" -gt $c ] && [ "$(grep -ac "START u0" "$LOG")" = $n ]; mira $? "un toque justo cuando se corren no abre nada"
# sin celular, al volver a arrancar: los cinco centrados, sin hueco y sin que vuelva NavRadio+
pone "" ""; avisa disconnected; sleep 16; B0=$(donde); adb shell am force-stop $P; adb shell am start -n "$A" >/dev/null; sleep 16; vacio "arranca sin celular"; [ "$(donde | tr ',' '\n' | wc -l)" = 5 ] && [ "$(donde)" = "$B0" ]; mira $? "arranca sin celular: los cinco en el mismo sitio"; es "Cel de Prueba" $OTRO
# de dónde sale el logo. Nada de esto es el de verdad
logo() { estado; [ "$(campo logo)" = "$1" ]; mira $? "$2: logo de «$1» | $(campo logo)"; }
logo app "Android Auto, con su app"; es "Cel de Prueba" $APPLE; logo zlink "CarPlay, sin archivo"; foto logo-zlink
F=/sdcard/Android/data/$P/files/carplay.png; python3 - "$OUT" <<'PY'
import sys,zlib,struct
def png(f,w,h,row):
    c=lambda t,d: struct.pack('>I',len(d))+t+d+struct.pack('>I',zlib.crc32(t+d))
    z=zlib.compressobj(9); d=b''.join(z.compress(row) for _ in range(h))+z.flush()
    open(sys.argv[1]+'/'+f,'wb').write(b'\x89PNG\r\n\x1a\n'+c(b'IHDR',struct.pack('>IIBBBBB',w,h,8,2,0,0,0))+c(b'IDAT',d)+c(b'IEND',b''))
png('bueno.png',256,256,b'\0'+b'\xff\x8c\x00'*256); png('enorme.png',12000,12000,b'\0'+b'\x10\x80\x40'*12000)
b=open(sys.argv[1]+'/bueno.png','rb').read(); open(sys.argv[1]+'/roto.png','wb').write(b[:60]+bytes(200)); open(sys.argv[1]+'/pesado.png','wb').write(b+bytes(6000000)); open(sys.argv[1]+'/texto.png','w').write('no es una imagen')
PY
# queda igual que con «adb push» en la unidad, sin root: de «shell» (con root, adb le pone otra etiqueta y la app no lo puede leer)
archivo() { adb push "$OUT/$1.png" /data/local/tmp/cp.png >/dev/null; adb shell chmod 644 /data/local/tmp/cp.png; adb shell su shell cp /data/local/tmp/cp.png $F; }
echo "enorme: $(stat -c %s "$OUT/enorme.png") bytes"
for c in bueno:archivo roto:zlink enorme:zlink pesado:zlink texto:zlink bueno:archivo; do archivo ${c%:*}; es "Cel de Prueba" $OTRO; es "Cel de Prueba" $APPLE; logo ${c#*:} "CarPlay, archivo ${c%:*}"; done; foto logo-archivo
archivo enorme; adb shell am force-stop $P; adb shell am start -n "$A" >/dev/null; sleep 12; es "Cel de Prueba" $APPLE; logo zlink "arranca con un archivo enorme"
adb shell rm $F; adb uninstall com.google.android.projection.gearhead >/dev/null; adb uninstall com.zjinnova.zlink >/dev/null; adb shell am force-stop $P; adb shell am start -n "$A" >/dev/null; sleep 12
es "Cel de Prueba" $APPLE; logo nuestro "CarPlay, sin archivo ni ZLINK"; foto logo-nuestro-carplay; es "Cel de Prueba" $OTRO; logo nuestro "Android Auto, sin su app"; foto logo-nuestro-android
for p in com.google.android.projection.gearhead com.zjinnova.zlink; do adb install -r -g "$APPS/$p.apk" >/dev/null; done; adb shell am start -n "$A" >/dev/null; sleep 5
# letra grande y tema claro
es "Cel de Prueba" $NADIE; hook tema:claro 8; foto 5-los-dos-claro; es "Cel de Prueba" $OTRO; foto 6-android-claro
hook diseno:letra-3 8; LADO=; dice "Android Auto" "letra grande"; foto 7-android-letra-claro; es "Cel de Prueba" $NADIE; dice "Android Auto o CarPlay" "letra grande"; foto 8-los-dos-letra-claro; es "Cel de Prueba" $APPLE; foto 9-iphone-letra-claro; hook tema:oscuro 8; es "Cel de Prueba" $NADIE; foto 10-los-dos-letra-oscuro; hook diseno:letra-1 8
# corregirlo en Ajustes, y que lo recuerde sin guardar nombre ni dirección
hook ajustes:4 5; adb shell input swipe 1100 600 1100 330 600; sleep 2; ui 'Celular conectado'; mira $? "Ajustes deja corregirlo"; foto 11-ajustes
c=$(python3 -c 'import re,sys
for n in re.findall(r"<node [^>]+>",open(sys.argv[1],encoding="utf8").read()):
    if re.search(r" text=\"iPhone ?\"",n): b=list(map(int,re.findall(r"\d+",re.search(r"bounds=\"([^\"]+)",n).group(1)))); print((b[0]+b[2])//2,(b[1]+b[3])//2); break' "$OUT/u.xml"); adb shell input tap $c; sleep 3; foto 12-ajustes-escogido
adb shell am force-stop $P; sleep 1; adb shell am start -n "$A" >/dev/null; sleep 12; LADO=; es "Cel de Prueba" $NADIE; dice "CarPlay" "lo corregido se recuerda al volver a arrancar"
F=$(adb shell find /data/data/$P -name celulares | tr -d '\r'); case "$F" in */no_backup/*) true;; *) false;; esac; mira $? "lo recordado queda fuera de la copia de Android"
adb shell grep -rilE "'Cel de Prueba|0A:?0B:?0C'" /data/data/$P | tr -d '\r' > "$OUT/guardado.txt"; [ ! -s "$OUT/guardado.txt" ]; mira $? "no guarda el nombre ni la dirección"
# lo que escribió la app en toda la prueba, con cada proceso que tuvo
awk -v p="$P" 'index($0,"Start proc ") && index($0,p) {split($0,a,"Start proc "); split(a[2],b,":"); print b[1]}' "$LOG" | sort -u > "$OUT/procesos.txt"; awk 'NR==FNR {p[$1]; next} $3 in p' "$OUT/procesos.txt" "$LOG" > "$OUT/registro-app.txt"
[ "$(grep -ac StradaCelular "$OUT/registro-app.txt")" -gt 10 ] && ! grep -qaiE '(Cel|Galaxy) de Prueba|0A:?0B:?0C' "$OUT/registro-app.txt"; mira $? "ni salen en el registro"
! adb logcat -d -b crash | grep -q "$P"; mira $? "ningún cierre inesperado"
echo "bien $(grep -c ^BIEN "$R") · fallas $(grep -c ^FALLA "$R")"
