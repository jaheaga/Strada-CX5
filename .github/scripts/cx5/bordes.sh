#!/usr/bin/env bash
# Los botones pegados a la ventana de Waze o Maps responden en todo su ancho, y las franjas que lo logran (BordeVivo) no estorban.
# Uso: bordes.sh APK CARPETA_DE_APPS SALIDA   (en las apps va también una com.zjinnova.zlink simulada)
. "$(dirname "$0")/solo-emulador.sh"
APK=$1 APPS=$2 OUT=$3; mkdir -p "$OUT"; R=$OUT/resumen.txt; P=com.stradacx5.launcher.debug; A=$P/com.stradaos.launcher.Main
espera() { until [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]; do sleep 2; done; sleep 12; }
hook() { adb shell am start -n $A --es prueba "$1" >/dev/null 2>&1; sleep "${2:-3}"; }
adb root >/dev/null; sleep 2; adb wait-for-device
adb shell setprop qemu.sf.lcd_density 240; adb shell stop; sleep 2; adb shell setprop sys.boot_completed 0; adb shell start; espera
adb shell setprop qemu.hw.mainkeys 1; adb shell wm size 1920x720; adb shell wm density 240; sleep 2
for m in status_bar_height status_bar_height_portrait status_bar_height_landscape; do adb shell cmd overlay fabricate --target android --name $m android:dimen/$m 0x05 0x2701; adb shell cmd overlay enable --user 0 com.android.shell:$m; done
adb shell settings put global enable_freeform_support 1; adb shell settings put global force_resizable_activities 1; adb shell settings put secure immersive_mode_confirmations confirmed
adb shell pkill -f com.android.systemui; sleep 10
for a in "$APPS"/*.apk; do adb install -r -g "$a" >/dev/null; done; adb install -r -g "$APK" | tail -1
adb shell appops set $P SYSTEM_ALERT_WINDOW allow; adb shell cmd notification allow_listener $P/com.stradaos.launcher.MediaListener; adb shell settings put system MCUID 558
adb shell cmd package set-home-activity $A >/dev/null
printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><boolean name="setup_done" value="true"/><string name="premium_theme">aauto</string><string name="map_home">com.waze</string><string name="dock_0">app:com.navimods.radio/falso.A</string><string name="theme">dark</string><string name="lang">es</string></map>\n' > $OUT/l.xml
adb push $OUT/l.xml /data/local/tmp/l.xml >/dev/null; adb shell chmod 644 /data/local/tmp/l.xml; adb shell run-as $P sh -c "'mkdir -p shared_prefs; cp /data/local/tmp/l.xml shared_prefs/launcher.xml'"
adb shell am start -n $A >/dev/null; sleep 14
hook saltar 10
adb shell am broadcast -f 32 -n com.tw.bt/falso.R -a falso.CELULAR --es n "'Galaxy de prueba'" --es m "'DA:A1:19:0A:0B:0C'" >/dev/null; adb shell am broadcast -a com.android.bt.connected >/dev/null; sleep 6; adb shell input keyevent HOME; sleep 6; hook boton-celular 3; adb shell input keyevent HOME; sleep 5
N=0
foto() { sleep "${2:-1}"; N=$((N+1)); adb exec-out screencap -p > "$OUT/$(printf %02d $N)-$1.png"; echo "== $1"; }
grep() { command grep -a "$@"; }
sim() { adb shell am broadcast -a cx5.sim --ei $1 $2 >/dev/null; sleep "${3:-1}"; }
arriba() { adb shell dumpsys window | tr -d '\r' | grep -m1 mCurrentFocus; }
# los botones pegados a la ventana de Waze: Android le daba a ella los toques hasta 30 dp por fuera de su borde (31 dic. 2026)
# abre de verdad = se va la ventana del mapa (o sale otra pantalla), no solo que el toque llegue
quieta() { local i; for i in $(seq 24); do adb shell dumpsys window windows | grep -q StradaEsquina && { sleep 1; return 0; }; sleep .5; done; return 1; }
abre() { local i; adb logcat -d -s StradaCelular:I >> $OUT/celular.txt; adb logcat -c; adb shell input tap $1 $2; for i in 1 2 3 4 5 6; do sleep .4; adb shell dumpsys window windows | grep -q StradaEsquina || return 0; adb logcat -d | grep -aq "START u0" && return 0; done; return 1; }
vuelve() { adb shell input keyevent HOME; sleep 1; case $1 in Mapa) hook ventana:cambiar 1;; esac; quieta || { adb shell am start -n $A >/dev/null; quieta; }; }
# borde NOMBRE Y X…: todos los puntos tienen que responder
borde() { local n=$1 y=$2 x no= si=0; shift 2; for x in "$@"; do quieta || { no="$no $x(sin mapa)"; continue; }; if abre $x $y; then si=$((si+1)); vuelve "$n"; else no="$no $x"; fi; done
  [ -z "$no" ] && echo "BIEN  | $n: responde en los $si puntos" >> "$R" || echo "FALLA | $n: no responde en$no" | tee -a "$R"; }
TODOS="8 20 30 41 48 52 56 60 66 70 74 77"
franjas() { local n i; for i in $(seq 12); do n=$(adb shell dumpsys window windows | grep -cE 'Window #.*StradaBorde'); [ $n = $1 ] && break; sleep .5; done; [ $n = $1 ] && echo "BIEN  | franjas: $2" >> "$R" || echo "FALLA | franjas: $2 | hay $n y van $1" | tee -a "$R"; [ $n = $1 ] || { date; adb shell date; adb shell dumpsys activity activities | grep -E "mResumed|Hist|state="; adb logcat -d -b events | grep -E "wm_|input_focus" | tail -60; adb logcat -d -s StradaVentana:I | tail -20; adb shell dumpsys window windows | grep -E "Window #"; } > "$OUT/franjas-falla-$(grep -c ^FALLA "$R").txt" 2>&1; }
riel() { adb exec-out screencap -p > "$OUT/riel-$1.png"; }
# la barra igual que antes; se perdonan 12 niveles de 255, que cambian solos entre una captura y otra
igual() { sleep 2; riel despues; python3 -c 'import sys;from PIL import Image,ImageChops as I;a,b=[Image.open(f).convert("RGB").crop((4,170,78,700)) for f in sys.argv[1:]];sys.exit(max(m for _,m in I.difference(a,b).getextrema())>12)' "$OUT/riel-antes.png" "$OUT/riel-despues.png" && echo "BIEN  | $1: ningún botón queda oprimido" >> "$R" || { echo "FALLA | $1: la barra no quedó como estaba" | tee -a "$R"; foto oprimido 0; }; }
llamada() { adb shell am broadcast -a com.unisound.intent.action.SEND_CALL_INFO --ei state $1 >/dev/null; sleep 1; }
sabida() { local e; e=$(adb shell content query --uri content://$P.tema/reversa | tr -d '\r' | head -1); case "$e" in *"sabida=$1"*) echo "BIEN  | $2 | $e" >> "$R";; *) echo "FALLA | $2 | $e" | tee -a "$R";; esac; }
quieta; sabida 0 "recién encendido no se sabe de la reversa"; franjas 2 "recién encendido, sin saber de la reversa"
borde "Recién encendido, Android Auto" 213 $TODOS; borde "Recién encendido, Apps" 652 $TODOS; borde "Recién encendido, junto a la música" 640 1320 1335
sabida 0 "y al terminar esos toques seguía sin saberse"
sim reversa 1 1; franjas 0 "con la reversa puesta, por el otro aviso (0x020B)"; sim reversa 0 2; quieta; franjas 2 "se quitó, por el otro aviso"
vista() { adb shell settings put system REVERSE_STATUS_FOR_PROTOCOL $1; sleep 1; }
sabida 0 "sigue sin saberse"; vista 1; franjas 0 "con la cámara a la vista y sin aviso de la unidad"; vista 0; quieta; franjas 2 "se fue la cámara"
sim marcha 0 2; franjas 2 "con la reversa quitada, una a cada lado"; F=$(arriba | grep -o "u0 .*")
sim marcha 1 1; franjas 0 "con la reversa puesta no hay"; adb shell input tap 66 652; sleep 2; franjas 0 "y no vuelve por un toque"; sim marcha 0 2; vuelve x; quieta; franjas 2 "se quitó la reversa"
llamada 2; franjas 0 "en una llamada no hay"; llamada 0; sleep 2; franjas 2 "terminó la llamada"
adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 2; franjas 0 "con otra app en pantalla completa"; adb shell input keyevent HOME; quieta; franjas 2 "de vuelta en el inicio"
adb shell am start -n com.navimods.radio/falso.T >/dev/null; sleep 2; franjas 0 "con algo translúcido de otra app delante"; adb shell am force-stop com.navimods.radio; sleep 2; quieta; franjas 2 "se quitó lo translúcido"
llamada 2; franjas 0 "otra llamada"; adb shell am broadcast -a com.android.bt.disconnected >/dev/null; sleep 3; franjas 2 "se fue el celular en plena llamada"; adb shell am broadcast -a com.android.bt.connected >/dev/null; sleep 5
adb shell input keyevent 223; sleep 4; franjas 0 "con la pantalla apagada"; adb shell input keyevent 224; sleep 2; adb shell wm dismiss-keyguard; sleep 3; quieta; franjas 2 "se encendió la pantalla"
hook ajustes:1 2; franjas 0 "con los Ajustes de StradaAuto"; adb shell input keyevent HOME; quieta; franjas 2 "se cerraron los Ajustes"
adb logcat -d -s StradaCelular:I >> $OUT/celular.txt; adb logcat -c; adb shell input tap 66 567; sleep 2; n=$(adb logcat -d | grep -a "START u0" | grep -c "settings"); [ $n = 1 ] && echo "BIEN  | un toque abre una sola vez" >> "$R" || echo "FALLA | un toque abrió $n veces" | tee -a "$R"; vuelve x; quieta
riel antes; adb shell input swipe 66 298 66 640 400; igual "deslizar"
# con el dedo puesto en Apps entra la reversa: ni se abre ni queda oprimido
adb shell input swipe 66 652 66 652 3000 & sleep 1; sim marcha 1 1; wait; sleep 1; sim marcha 0 2; quieta; igual "la reversa entra con el dedo puesto"
adb shell input swipe 66 298 66 298 1500; sleep 1; foto borde-sostener 0; adb shell input keyevent BACK; sleep 1; vuelve x; quieta; igual "sostener"
sleep 11; [ "$(arriba | grep -o "u0 .*")" = "$F" ] && echo "BIEN  | el foco sigue donde estaba" >> "$R" || echo "FALLA | cambió el foco: $F -> $(arriba)" | tee -a "$R"
for x in 101 104 1287 1290; do adb logcat -c; adb shell input tap $x 400; sleep 1; adb logcat -d -s TWSIM:I | grep -q "mapa tocado" && echo "BIEN  | el borde de adentro es del mapa ($x)" >> "$R" || echo "FALLA | el mapa no recibió el toque en $x" | tee -a "$R"; done
borde "Android Auto" 213 $TODOS; borde Bluetooth 298 $TODOS; borde Mapa 382 $TODOS; borde Strada 482 $TODOS; borde Android 567 $TODOS; borde Apps 652 $TODOS
borde "Velocidad, junto a la música" 640 1320 1325 1330 1335 1340 1390
adb shell input swipe 66 652 66 652 2500 & sleep 1; adb exec-out screencap -p > $OUT/tocado-oscuro.png; wait; vuelve x
hook tema:claro 9; adb shell input swipe 66 652 66 652 2500 & sleep 1; adb exec-out screencap -p > $OUT/tocado-claro.png; wait; vuelve x
# StradaOS cree que Waze se abrió a pantalla completa si otra app lo tapa antes de 6 s; por eso los sleep 7
sim marcha 0 1; quieta; sleep 7; adb shell appops set $P SYSTEM_ALERT_WINDOW deny; adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 2; adb shell input keyevent HOME; sleep 5; franjas 0 "sin el permiso"; adb shell appops set $P SYSTEM_ALERT_WINDOW allow
sleep 2; adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 2; adb shell input keyevent HOME; quieta; franjas 2 "vuelve el permiso"
# como lo haría una persona: el botón de agrandar y la X de la ventana (am start no la pasa a pantalla completa si ya está abierta)
modo() { adb shell dumpsys activity activities | grep -m1 -E '\* Task\{.*com.waze' | grep -oE 'mode=[a-z]+'; }
abrir() { hook ventana:cambiar 4; quieta || { hook ventana:cambiar 4; quieta; }; }
sleep 7; adb shell input tap 1195 90; sleep 3; [ "$(modo)" = mode=fullscreen ] && echo "BIEN  | Waze quedó en pantalla completa" >> "$R" || echo "FALLA | Waze no quedó en pantalla completa: $(modo)" | tee -a "$R"; franjas 0 "Waze en pantalla completa"
adb shell input keyevent HOME; quieta; sleep 7; franjas 2 "vuelve de pantalla completa"; adb shell input tap 1258 90; sleep 3; [ -z "$(modo)" ] && echo "BIEN  | la X cerró Waze" >> "$R" || echo "FALLA | la X no cerró Waze" | tee -a "$R"; franjas 0 "se cerró Waze con su X"
abrir; franjas 2 "se abrió Waze otra vez"
# si Waze se cierra de golpe, Android no le avisa a nadie: las franjas siguen hasta el primer toque, que tiene que llegar a su botón
sleep 7; adb shell am force-stop com.waze; sleep 4; adb logcat -d -s StradaCelular:I StradaVentana:I >> $OUT/celular.txt; adb logcat -c; adb shell input tap 66 567; sleep 3; n=$(adb logcat -d | grep "START u0" | grep -c settings)
[ $n = 1 ] && echo "BIEN  | Waze se cerró de golpe: el primer toque abre su botón, una vez" >> "$R" || echo "FALLA | Waze se cerró de golpe y el toque abrió $n veces" | tee -a "$R"; franjas 0 "Waze cerrado de golpe, tras el primer toque"
adb shell input keyevent HOME; quieta || abrir; franjas 2 "Waze otra vez, después del cierre de golpe"
adb shell kill -9 $(adb shell pidof $P); sleep .5; n=$(adb shell dumpsys window windows | grep -cE 'Window #.*StradaBorde'); [ $n = 0 ] && echo "BIEN  | se cerró de golpe y no quedó ninguna franja" >> "$R" || echo "FALLA | se cerró de golpe y quedaron $n" | tee -a "$R"
adb logcat -d -b crash > $OUT/cierres.txt; adb logcat -d -s StradaCelular:I StradaVentana:I > $OUT/ventana.txt
[ -s "$OUT/cierres.txt" ] && grep -q "$P" "$OUT/cierres.txt" && echo "FALLA | hubo un cierre inesperado" | tee -a "$R" || echo "BIEN  | ningún cierre inesperado" >> "$R"
echo "bien $(grep -c ^BIEN "$R") · fallas $(grep -c ^FALLA "$R")"
