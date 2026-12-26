#!/bin/bash
# Capturas para la ficha de StradaOS Link en Google Play: StradaOS mostrando el celular (Link simulado que transmite
# ficha-link/link-<idioma>-<v|h>.h264, una navegación neutra). 6:41 p. m., carro detenido. Lo llama capturas.sh con MODO=link.
PKG=com.stradaos.launcher.debug; ACT=$PKG/com.stradaos.launcher.Main; OUT=$PWD/capturas; mkdir -p $OUT; HERE=$(cd "$(dirname "$0")"; pwd)
espera() { adb wait-for-device; for i in $(seq 1 100); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break; sleep 3; done; sleep 12; }
hora() { adb shell date 122218412026.05 >/dev/null 2>&1; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null 2>&1; }
shot() { adb shell screencap -p /data/local/tmp/s.png && adb pull /data/local/tmp/s.png "$OUT/$1.png" >/dev/null; echo "captura $1"; }
go() { adb shell am start -n $ACT --es prueba "$1" >/dev/null; sleep "${2:-5}"; }
espera
adb shell settings put secure immersive_mode_confirmations confirmed
adb root; sleep 4; adb wait-for-device
adb shell sysctl -w net.ipv6.conf.all.disable_ipv6=1 >/dev/null 2>&1; adb shell sysctl -w net.ipv6.conf.default.disable_ipv6=1 >/dev/null 2>&1
adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0
adb shell cmd time_zone_detector set_auto_detection_enabled false >/dev/null 2>&1; adb shell setprop persist.sys.timezone America/Bogota; adb shell cmd alarm set-timezone America/Bogota >/dev/null 2>&1
hora; adb shell date
adb shell wm size 2048x1200; adb shell wm density 320; sleep 6
adb install -r -g prueba.apk | tail -1
adb shell input keyevent 82
( while true; do adb emu geo fix -75.5680 6.2442 1495 8 0 >/dev/null 2>&1; sleep 2; done ) & GEO=$!
adb shell am start -n $ACT --es prueba saltar >/dev/null; sleep 20
if [ -s colombia.map ]; then adb push colombia.map /sdcard/Download/colombia.map | tail -1; go mapa-archivo:/sdcard/Download/colombia.map 8; fi
go idioma:es 8; go unidad:kmh 4; go tema:oscuro 6; go pref:hide_navbar=true 4; go pref:nav_app=internal 4; go demo-aceite 4; go demo-mant 4
go pref:link_on=true 6
song() { go pista-demo:Night_Drive 3; }
adb forward tcp:47322 tcp:47322
echo 1 > /tmp/toque; echo 1 > /tmp/giro
PRIMERA=1
for L in es en; do
  go idioma:$L 9; echo v > /tmp/ctl
  N="Mi celular"; [ $L = en ] && N="My phone"
  LINK_V=$HERE/ficha-link/link-$L-v.h264 LINK_H=$HERE/ficha-link/link-$L-h.h264 LINK_TAM=704x1536 LINK_NOMBRE="$N" \
    python3 -u $HERE/link-falso.py 127.0.0.1 47322 /tmp/ctl /tmp/toque /tmp/giro > $OUT/link-$L.txt 2>&1 & LF=$!
  sleep 10
  if [ $PRIMERA = 1 ]; then go celular-panel 5; shot $L-aviso; adb shell input keyevent 4; sleep 2; go celular-cerrar 3; PRIMERA=0; fi
  for M in oscuro claro; do
    go tema:$M 8
    for t in arco mirage; do
      go tema-premium:$t 10
      for k in v h; do
        echo $k > /tmp/ctl; sleep 4; go inicio 3; song; hora
        [ $t = arco ] && { go celular-panel 7; shot $L-arco-$M-panel-$k; go celular-ampliar:1 6; shot $L-arco-$M-grande-$k; go celular-ampliar:0 4; go celular-cerrar 3; } \
          || { sleep 7; shot $L-mirage-$M-$k; }
      done
    done
  done
  echo bye > /tmp/ctl; sleep 4; kill $LF 2>/dev/null
done
kill $GEO; adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" | tail -40 > $OUT/registro.txt; ls $OUT; exit 0
