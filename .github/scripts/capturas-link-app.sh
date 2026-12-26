#!/bin/bash
# La app StradaOS Link (link/StradaOS-Link.apk) a 1080x2340, en español e inglés: inicio, pantalla encontrada y
# transmitiendo, con StradaOS Prueba de receptor en el mismo emulador. Lo llama capturas.sh con MODO=link-app.
ACT=com.stradaos.launcher.debug/com.stradaos.launcher.Main; P=com.stradaos.link; L=$P/.MainActivity; OUT=$PWD/capturas; mkdir -p $OUT
adb wait-for-device; for i in $(seq 1 100); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break; sleep 3; done; sleep 12
pip3 install -q pillow >/dev/null 2>&1 || pip3 install -q --break-system-packages pillow >/dev/null 2>&1
adb root; sleep 4; adb wait-for-device
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell wm size 1080x2340; adb shell wm density 420; sleep 6
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural; sleep 4
adb shell input keyevent 82
for a in prueba.apk link/StradaOS-Link.apk; do adb install -r -g $a | tail -1; done
adb shell dumpsys package $P | grep versionName | tee $OUT/version.txt
adb shell touch /data/local/tmp/stradaos-link-prueba; adb shell appops set $P PROJECT_MEDIA allow; adb shell appops set $P SYSTEM_ALERT_WINDOW allow
adb shell settings put secure enabled_accessibility_services $P/$P.TouchService; adb shell settings put secure accessibility_enabled 1
adb shell settings put global sysui_demo_allowed 1
demo() { d="adb shell am broadcast -a com.android.systemui.demo -e command"; $d enter; $d clock -e hhmm 0641; $d battery -e level 100 -e plugged false; $d network -e wifi show -e level 4 -e fully true; $d network -e mobile hide; $d notifications -e visible false; $d status -e location hide -e cast hide -e bluetooth hide; } >/dev/null 2>&1
shot() { demo; sleep 2; adb exec-out screencap -p > "$OUT/$1.png"; echo "captura $1"; }
adb shell am start -n $ACT --es prueba saltar >/dev/null; sleep 25
adb shell am start -n $ACT --es prueba pref:link_on=true >/dev/null; sleep 6
for C in es-CO en-US; do
  I=${C%-*}; adb shell am force-stop $P; adb shell cmd locale set-app-locales $P --user 0 --locales $C; sleep 2
  adb shell am start -n $L >/dev/null; sleep 6; shot $I-inicio
  # el botón redondo blanco del interruptor «Comenzar»: se busca en la captura y se desliza
  XY=$(python3 - "$OUT/$I-inicio.png" <<'PY'
import sys
from PIL import Image
im=Image.open(sys.argv[1]).convert('RGB');w,h=im.size
ys=[y for y in range(int(h*.7),h-40) if all(c>240 for c in im.getpixel((int(w*.075),y)))]
print((ys[0]+ys[-1])//2 if len(ys)>20 else int(h*.89))
PY
)
  echo "$I deslizar en y=$XY" >> $OUT/version.txt; adb shell input swipe 95 $XY 1030 $XY 500; sleep 12; shot $I-encontrada
  adb shell am start -n $L --es probar 127.0.0.1 >/dev/null; sleep 10
  adb shell am start -n $ACT --es prueba celular-panel >/dev/null; sleep 6; adb shell am start -n $L >/dev/null; sleep 3; shot $I-transmitiendo
  adb shell am start -n $L --es probar detener >/dev/null; sleep 6; shot $I-detenido
done
adb logcat -d | grep -E "FATAL EXCEPTION" -A12 | tail -40 > $OUT/registro.txt; ls $OUT; exit 0
