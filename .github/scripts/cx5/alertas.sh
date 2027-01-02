#!/bin/bash
# La página de alertas y las alertas de verdad, con el carro simulado (se calienta y se queda sin carga): deben verse y no sonar.
# Uso: alertas.sh APK SALIDA   Con varios emuladores, ANDROID_SERIAL dice en cuál. Emulador «default» de 1920x720. Tarda unos 6 minutos. BORRA la app.
# Las capturas hay que mirarlas. Que de verdad no suene solo se oye en el carro: aquí se mira el registro; la lógica la prueba escaner-jvm.sh.
. "$(dirname "$0")/solo-emulador.sh"
APK=$1; OUT=$2; mkdir -p "$OUT"; R=$OUT/alertas.txt; : > "$R"
APT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1); P=$("$APT/aapt2" dump packagename "$APK"); A=$P/com.stradaos.launcher.Main
mira() { [ "$1" = 0 ] && echo "BIEN  | $2" | tee -a "$R" || echo "FALLA | $2" | tee -a "$R"; }
hook() { adb shell am start -n "$A" --es prueba "'$1'" >/dev/null 2>&1; sleep "$2"; }
foto() { adb exec-out screencap -p > "$OUT/$1.png"; }
baja() { adb shell input swipe 1100 620 1100 120 500; sleep 2; }
# con el carro simulado la página se mueve y a veces no se deja leer: se borra lo anterior, para no leer una vieja, y se insiste
lee() { local i; for i in 1 2 3 4 5 6; do adb shell "rm -f /sdcard/u.xml; uiautomator dump /sdcard/u.xml" >/dev/null 2>&1; adb exec-out cat /sdcard/u.xml > "$OUT/u.xml" 2>/dev/null; grep -q "$1" "$OUT/u.xml" && return 0; sleep 1; done; }
dice() { adb logcat -d -s StradaOBD:I | tr -d '\r' | grep -a 'aviso: ' ; }
adb shell wm density 240; adb uninstall "$P" >/dev/null 2>&1; adb install -r -g "$APK" | tail -1; adb shell cmd package set-home-activity "$A" >/dev/null
adb shell am start -n "$A" >/dev/null; sleep 14; hook saltar 12; hook idioma:es 6; adb logcat -c; hook pref:obd_alert_intake=true 3; hook obd-aire:85 1; hook obd-demo 15
hook tema:oscuro 7; hook obd-ajustes:obd_alerts 4; foto 1-oscuro; baja; foto 2-oscuro-abajo
lee 'Aceite del motor'; grep -q 'Aceite del motor' "$OUT/u.xml" && ! grep -q 'Aire de admisi' "$OUT/u.xml"; mira $? "«Cuándo avisa cada dato» no trae el aire de admisión, ni con la preferencia de antes encendida"
hook obd-dato:intake 2; D=$(adb logcat -d -s StradaOBD:I | tr -d '\r' | grep -o 'dato intake.*' | tail -1); [ "$D" = "dato intake: 85 °C, nivel 0" ]; mira $? "con el aire a 85 °C, el dato se ve y no tiene nivel de alerta ($D)"
hook tema:claro 7; hook obd-ajustes:obd_alerts 4; foto 3-claro; hook diseno:letra-3 6; hook obd-ajustes:obd_alerts 4; foto 4-claro-letra
hook tema:oscuro 7; hook obd-ajustes:obd_alerts 4; foto 5-oscuro-letra; baja; foto 6-oscuro-letra-abajo
for i in $(seq 24); do dice | grep -q 'Voltaje bajo' && break; sleep 15; done; dice > "$OUT/avisos.txt"; foto 7-alerta
grep -q 'Motor sobrecalentado' "$OUT/avisos.txt"; mira $? "avisa del motor sobrecalentado"
grep -q 'Voltaje bajo' "$OUT/avisos.txt"; mira $? "avisa de la batería que no carga"
! grep -qi 'admisi' "$OUT/avisos.txt"; mira $? "del aire de admisión no avisa, a 85 °C"
adb logcat -d | grep -aiE 'ToneGenerator|TextToSpeech.*speak|AudioTrack.*start' > "$OUT/sonido.txt"; [ ! -s "$OUT/sonido.txt" ]; mira $? "ni voz ni pitido en el registro"
! adb logcat -d -b crash | grep -q "Process: $P"; mira $? "ningún cierre inesperado"
echo "bien $(grep -c ^BIEN "$R") · fallas $(grep -c ^FALLA "$R")" | tee -a "$R"; [ "$(grep -c ^FALLA "$R")" = 0 ]
