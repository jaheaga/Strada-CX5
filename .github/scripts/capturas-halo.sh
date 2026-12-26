#!/bin/bash
# Capturas de la 2.57 (dic. 2026) a 2048x1200: el tema Halo en español e inglés, horizontal y vertical. Medellín de ejemplo.
# Lo llama capturas.sh con MODO=halo-257 (usa el APK del Release «prueba-halo»).
PKG=com.stradaos.launcher.debug; ACT=$PKG/com.stradaos.launcher.Main; OUT=capturas; mkdir -p $OUT
espera() { adb wait-for-device; for i in $(seq 1 100); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break; sleep 3; done; sleep 12; }
shot() { adb shell screencap -p /data/local/tmp/s.png && adb pull /data/local/tmp/s.png "$OUT/$1.png" >/dev/null; echo "captura $1"; }
go() { adb shell am start -n $ACT --es prueba "$1" >/dev/null; sleep "${2:-5}"; }
espera
adb shell settings put global enable_freeform_support 1; adb shell settings put global force_resizable_activities 1
adb shell settings put secure immersive_mode_confirmations confirmed
adb root; sleep 3; adb reboot; sleep 10; espera; adb root; sleep 4; adb wait-for-device
adb shell sysctl -w net.ipv6.conf.all.disable_ipv6=1 >/dev/null 2>&1; adb shell sysctl -w net.ipv6.conf.default.disable_ipv6=1 >/dev/null 2>&1
adb shell wm size 2048x1200; adb shell wm density 320; sleep 6
adb install -r -g prueba.apk | tail -1
adb shell input keyevent 82
( while true; do adb emu geo fix -75.5680 6.2442 1495 8 26 >/dev/null 2>&1; sleep 2; done ) & GEO=$!
adb shell mkdir -p /sdcard/Movies; adb push .github/scripts/promo-video.mp4 "/sdcard/Movies/Atardecer.mp4" | tail -1
adb shell am start -n $ACT --es prueba saltar >/dev/null; sleep 20
if [ -s colombia.map ]; then adb push colombia.map /sdcard/Download/colombia.map | tail -1; go mapa-archivo:/sdcard/Download/colombia.map 8; fi
go idioma:es 8; go unidad:kmh 4; go tema:oscuro 6; go pref:hide_navbar=true 4; go pref:nav_app=internal 4; go demo-aceite 4; go demo-mant 4
go tema-premium:halo 12
APP=com.android.deskclock
listo() { go pista-demo:Night_Drive 3; go vel:48 3; go video-vel:0 2; sleep 8; }
for L in es en; do
  go idioma:$L 9; go hora-demo:21:20 5; go tema:oscuro 8; listo; shot $L-inicio-oscuro
  go halo:a=map 7; go halo:b=video 12; listo; shot $L-video-oscuro
  go halo:ver=1 9; listo; shot $L-mapa-oscuro; go halo:ver=1 9
  go halo:b=$APP 14; listo; shot $L-app-oscuro; go halo:b=video 10
  go hora-demo:10:10 5; go tema:claro 8; listo; shot $L-video-claro
  go halo:dos 7; listo; shot $L-inicio-claro
  go hora-demo:17:40 5; go tema:oscuro 8; listo; shot $L-inicio-tarde
  go halo:dos 9; listo; shot $L-video-tarde
  adb shell wm size 1200x2048; sleep 15; listo; shot $L-v-video-tarde
  go hora-demo:21:20 7; listo; shot $L-v-video-oscuro
  adb shell wm size 2048x1200; sleep 13; go halo:dos 7
done
kill $GEO; adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" | tail -40 > $OUT/registro.txt; ls $OUT; exit 0
