# Se carga con «.»: deja el emulador como la pantalla del carro (1920x720, 240 ppp, barra de 59 px), instala todo y pone ajustes de prueba.
# Necesita APK, APPS, OUT, P y A. BORRA lo que hubiera.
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
