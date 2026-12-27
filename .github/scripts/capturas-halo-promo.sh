#!/bin/bash
# Capturas para el anuncio de fin de año (2.57, Halo): dos apps a la vez (inventadas), mapa + video con el carro quieto. es/en.
# Lo llama capturas.sh con MODO=halo-promo (usa el APK del Release «prueba-halo»).
D=$(dirname "$0"); PKG=com.stradaos.launcher.debug; ACT=$PKG/com.stradaos.launcher.Main; OUT=capturas; mkdir -p $OUT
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
A=$D/apps-ejemplo
[ "$MODO" = halo-promo-video ] || for L in es en; do
  [ $L = es ] && { N="Navegación"; M="Música"; } || { N="Navigation"; M="Music"; }
  for T in oscuro claro; do
    [ $T = oscuro ] && { CN="#17202B"; CM="#15101F"; } || { CN="#E9EDF1"; CM="#F4F1FA"; }
    bash $A/build.sh /tmp/n.apk com.ejemplo.nav.$L$T "$N" $A/nav-$L-$T.png $A/ico-nav.png "$CN" && adb install -r /tmp/n.apk | tail -1
    bash $A/build.sh /tmp/m.apk com.ejemplo.mus.$L$T "$M" $A/mus-$L-$T.png $A/ico-mus.png "$CM" && adb install -r /tmp/m.apk | tail -1
  done
done
adb shell input keyevent 82
( while true; do adb emu geo fix -75.5680 6.2442 1495 8 26 >/dev/null 2>&1; sleep 2; done ) & GEO=$!
adb shell mkdir -p /sdcard/Movies; adb push .github/scripts/promo-video.mp4 "/sdcard/Movies/Atardecer.mp4" | tail -1
adb shell am start -n $ACT --es prueba saltar >/dev/null; sleep 20
if [ -s colombia.map ]; then adb push colombia.map /sdcard/Download/colombia.map | tail -1; go mapa-archivo:/sdcard/Download/colombia.map 8; fi
go idioma:es 8; go tema:oscuro 6; go pref:hide_navbar=true 4; go pref:nav_app=internal 4; go demo-aceite 4; go demo-mant 4
go tema-premium:halo 12
listo() { go pista-demo:Night_Drive 3; go vel:$1 3; go video-vel:0 2; sleep 8; }
# halo-promo-video: solo mapa + video, con el carro quieto (el GPS del emulador sin velocidad)
if [ "$MODO" = halo-promo-video ]; then
  kill $GEO; ( while true; do adb emu geo fix -75.5680 6.2442 1495 8 0 >/dev/null 2>&1; sleep 2; done ) & GEO=$!
  for L in es en; do
    [ $L = es ] && go unidad:kmh 4 || go unidad:mph 4
    go idioma:$L 9; go halo:a=map 9; go halo:b=video 12
    go hora-demo:17:40 5; go tema:oscuro 10; go pista-demo:Night_Drive 10; shot $L-video-tarde
    go hora-demo:21:20 5; go tema:oscuro 10; go pista-demo:Night_Drive 10; shot $L-video-oscuro
  done
  kill $GEO; echo > $OUT/registro.txt; ls $OUT; exit 0
fi
for L in es en; do
  [ $L = es ] && { go unidad:kmh 4; V=48; } || { go unidad:mph 4; V=48; }
  go idioma:$L 9; go hora-demo:21:20 5; go tema:oscuro 8
  go halo:a=com.ejemplo.nav.${L}oscuro 14; go halo:b=com.ejemplo.mus.${L}oscuro 16; listo $V; shot $L-apps-oscuro
  adb shell wm size 1200x2048; sleep 18; listo $V; shot $L-v-apps-oscuro; adb shell wm size 2048x1200; sleep 16
  go halo:a=map 9; listo $V; shot $L-mapa-musica
  go halo:b=video 12; listo 0; shot $L-video-oscuro
  go halo:dos 8; listo $V; shot $L-inicio-oscuro; go halo:dos 9
  go hora-demo:17:40 5; go tema:oscuro 8; listo 0; shot $L-video-tarde
  go halo:b=com.ejemplo.mus.${L}oscuro 14; listo $V; shot $L-mapa-musica-tarde
  go hora-demo:9:20 5; go tema:claro 8; go halo:a=com.ejemplo.nav.${L}claro 14; go halo:b=com.ejemplo.mus.${L}claro 14; listo $V; shot $L-apps-claro
  go halo:a=map 9; go halo:b=video 12; listo 0; shot $L-video-claro
done
kill $GEO; adb logcat -d | grep -E "FATAL EXCEPTION|AndroidRuntime" | tail -40 > $OUT/registro.txt; ls $OUT; exit 0
