#!/bin/bash
# El final del viaje no se pierde al apagar el carro. Repite lo que hace la unidad (30 dic. 2026): DO_SHUTDOWN y ACC_OFF, medio segundo
# después cierra todas las apps a la fuerza, StradaAuto renace, a los diez segundos DO_SLEEP y otro cierre. Con otra app a pantalla completa.
# Uso: viajes.sh APK SALIDA   Con varios emuladores, ANDROID_SERIAL dice en cuál. Emulador «default» de 1920x720. BORRA la app.
# No probado aquí: que la señal le llegue de verdad a la app en la unidad.
. "$(dirname "$0")/solo-emulador.sh"
APK=$1; OUT=$2; mkdir -p "$OUT"; R=$OUT/viajes.txt; : > "$R"; HERE=$(cd "$(dirname "$0")" && pwd)
APT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1); P=$("$APT/aapt2" dump packagename "$APK"); A=$P/com.stradaos.launcher.Main
FIFO=$OUT/movil.fifo; CEL=$OUT/movil.txt
mira() { [ "$1" = 0 ] && echo "BIEN  | $2 | $3" | tee -a "$R" || echo "FALLA | $2 | $3" | tee -a "$R"; }
hook() { adb shell am start -n "$A" --es prueba "'$1'" >/dev/null 2>&1; sleep "${2:-3}"; }
espera_por() { local i; for i in $(seq 1 "${3:-30}"); do grep -aqE "$1" "$2" 2>/dev/null && return 0; sleep 1; done; return 1; }
dato() { adb shell "run-as $P cat shared_prefs/$1.xml" 2>/dev/null | tr -d '\r' | python3 -I -c '
import html,re,sys
t=html.unescape(sys.stdin.read()); k=sys.argv[1]
m=re.search(r"name=\"%s\" value=\"([^\"]*)\""%k,t) or re.search(r"name=\"%s\">(.*?)</string>"%k,t,re.S); print(m.group(1) if m else "")' "$2"; }
viaje() { dato movil_viajes ahora | python3 -I -c 'import json,sys; t=sys.stdin.read().strip(); print(json.loads(t)[sys.argv[1]] if t else "")' "$1"; }
mayor() { python3 -I -c 'import sys; a,b=[float(x or 0) for x in sys.argv[1:3]]; sys.exit(not a>b)' "$1" "$2"; }
otra() { adb shell am start -W -a android.settings.SETTINGS -f 0x10008000 >/dev/null; sleep 2; }
celular() { rm -f "$FIFO"; mkfifo "$FIFO"; python3 "$HERE/movil-falso.py" "$QR" "Celular de prueba" < "$FIFO" > "$CEL" 2>&1 & FALSO=$!; exec 7> "$FIFO"; }
# los dos cierres con los tiempos del registro, en una sola orden para que adb no los corra
apaga() { adb logcat -c; adb shell "am broadcast -a com.unisound.intent.action.DO_SHUTDOWN >/dev/null; am broadcast -a com.unisound.intent.action.ACC_OFF >/dev/null; sleep 0.4; am force-stop $P; ${1:-true}; sleep 9.6; am broadcast -a com.unisound.intent.action.DO_SLEEP >/dev/null; sleep 0.4; am force-stop $P; input keyevent KEYCODE_SLEEP"; }
prende() { adb shell "input keyevent KEYCODE_WAKEUP; wm dismiss-keyguard; am start -n $A" >/dev/null; sleep "${1:-12}"; }

# otro ensayo puede tener ocupado el puerto del celular: con MOVIL_PUERTO=47631 este usa el suyo, desviándolo dentro del emulador
if [ -n "$MOVIL_PUERTO" ]; then adb root >/dev/null; sleep 4; adb wait-for-device; adb shell "iptables -t nat -F OUTPUT; iptables -t nat -A OUTPUT -p tcp --dport 47630 -j DNAT --to-destination 10.0.2.2:$MOVIL_PUERTO" || { echo "FALLA | no se pudo desviar el puerto" | tee -a "$R"; exit 1; }; fi
adb uninstall "$P" >/dev/null 2>&1; adb install -r -g "$APK" | tail -1; adb shell cmd package set-home-activity "$A" >/dev/null
adb shell am start -n "$A" >/dev/null; sleep 14; hook saltar 12; hook idioma:es 5; hook tema:cristal 8
hook ajustes:6 3; hook movil-qr 3; adb exec-out screencap -p > "$OUT/qr.png"; QR=$(zbarimg -q --raw "$OUT/qr.png" | head -1)
celular; espera_por 'oye hola' "$CEL"; mira $? "el celular de mentira queda conectado"
adb shell input keyevent BACK; sleep 2   # después: cerrar la ventana antes cancela el emparejamiento
hook pref:obd_speed_demo=true 2; hook obd-demo 25; hook ajustes:0 10

adb shell input keyevent HOME; sleep 25; M0=$(dato launcher car_trip_m); mayor "$M0" 0; mira $? "a la vista, el viaje se va sumando" "$M0 m"
otra; sleep 45; adb shell dumpsys activity activities | grep -m1 -E 'topResumedActivity|mResumedActivity' >> "$OUT/pasos.txt"; M1=$(dato launcher car_trip_m); mayor "$M1" "$M0"; mira $? "con otra app a pantalla completa se sigue guardando" "$M0 → $M1 m"
ID=$(viaje id); V1=$(viaje m); sleep 12; T0=$(date +%s); apaga
adb logcat -d -s StradaViaje:I | tr -d '\r' > "$OUT/apagado.txt"; [ "$(grep -c 'apagado: guardado' "$OUT/apagado.txt")" = 1 ]; mira $? "oye el apagado una sola vez y alcanza a guardar" "$(grep -o 'guardado en.*' "$OUT/apagado.txt" | head -1)"
M2=$(dato launcher car_trip_m); mayor "$M2" "$M1"; mira $? "quedó guardado hasta el momento de apagar" "$M1 → $M2 m"
V2=$(viaje m); [ -n "$ID" ] && [ "$(viaje id)" = "$ID" ] && mayor "$V2" "$V1"; mira $? "el viaje del celular también, y es el mismo" "$V1 → $V2 m"
[ "$(grep -ac 'oye apagando' "$CEL")" = 1 ]; mira $? "se despide del celular una sola vez" "$(grep -ac 'oye apagando' "$CEL")"
grep -a 'oye viaje' "$CEL" | grep -q "$ID"; mira $? "y le manda el viaje antes de cerrarse"
prende 15; otra; sleep 40; [ "$(viaje id)" = "$ID" ] && mayor "$(viaje m)" "$V2"; mira $? "al volver a encender a los segundos sigue el mismo viaje" "$V2 → $(viaje m) m"

# sin celular al apagar: el viaje quieto se le cuenta apenas se conecta, sin esperar a que empiece otro
adb shell input keyevent HOME; hook obd-off 3; kill $FALSO 2>/dev/null; exec 7>&-; sleep 5; apaga; F=$(viaje fin); sleep 200
celular; prende 20; espera_por 'oye hola' "$CEL" 90; sleep 6; grep -a 'oye viaje' "$CEL" | grep -q "$ID"; mira $? "el viaje que no salió al apagar llega al conectar" "$F"
# la señal de «pantalla apagada» que llega al despertar no es una despedida
D=$(grep -ac 'oye apagando' "$CEL"); [ "$D" = 0 ]; mira $? "al despertar no se despide" "$D"
adb shell input keyevent KEYCODE_SLEEP; espera_por 'oye apagando' "$CEL" 8; mira $? "en las unidades que sí apagan la pantalla, se despide como antes"; adb shell input keyevent KEYCODE_WAKEUP
adb logcat -d -b crash | grep -a "Process: $P" > "$OUT/cierres.txt"; [ ! -s "$OUT/cierres.txt" ]; mira $? "ningún cierre inesperado"
kill $FALSO 2>/dev/null; exec 7>&-; rm -f "$FIFO"
echo "bien $(grep -c ^BIEN "$R") · fallas $(grep -c ^FALLA "$R")" | tee -a "$R"
[ "$(grep -c ^FALLA "$R")" = 0 ]
