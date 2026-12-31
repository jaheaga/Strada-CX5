#!/bin/bash
# Una versión vieja de verdad tiene que rechazar las dos copias nuevas sin cambiar nada. Uso: copia-vieja.sh SALIDA APK_VIEJO...
# SALIDA es la carpeta que dejó copia.sh. Las publicadas no aceptan órdenes de prueba: todo va con toques. BORRA la app y /sdcard/StradaOS.
. "$(dirname "$0")/solo-emulador.sh"
OUT=$1; shift; HERE=$(cd "$(dirname "$0")" && pwd); R=$OUT/vieja.txt; : > "$R"
. <(sed -n '/^APT=/,/^CLAVE=/p' "$HERE/copia.sh")
for V in "$@"; do
  N=$(basename "$V" .apk); pon "$V"; adb uninstall "$P" >/dev/null 2>&1; adb install -g "$V" 2>&1 | tail -1; adb shell cmd package set-home-activity "$A" >/dev/null; adb shell am start -n "$A" >/dev/null; sleep 12; adb shell am force-stop "$P"
  U=$(adb shell "su 0 stat -c %u /data/data/$P" | tr -d '\r')
  echo '<map><boolean name="setup_done" value="true"/><string name="lang">es</string><string name="user_name">VIEJO</string></map>' > "$OUT/p.xml"; adb push "$OUT/p.xml" /data/local/tmp/p.xml >/dev/null
  adb shell "su 0 sh -c 'mkdir -p /data/data/$P/shared_prefs; cp /data/local/tmp/p.xml /data/data/$P/shared_prefs/launcher.xml; chown -R $U:$U /data/data/$P/shared_prefs; restorecon -R /data/data/$P'"
  for c in automatica completa; do
    adb shell rm -rf /sdcard/StradaOS; adb shell mkdir -p /sdcard/StradaOS; adb push "$OUT/$c.json" "/sdcard/StradaOS/StradaOS-backup-$c.json" >/dev/null
    adb shell am force-stop "$P"; adb shell am start -n "$A" >/dev/null; sleep 14; adb shell input tap 1870 38; sleep 4; toca Sistema 4
    for i in 1 2 3; do donde "Restaurar una copia" >/dev/null && break; adb shell input swipe 1100 600 1100 300 500; sleep 1; done
    antes=$(quieto); toca "Restaurar una copia" 6; foto "vieja-$N-$c-1"; toca "StradaOS 1.5" 4; foto "vieja-$N-$c-2"; toca Restaurar 4; foto "vieja-$N-$c-3"
    hay "versión más nueva" 3 && trae VIEJO && [ "$antes" = "$(quieto)" ]; mira $? "$N rechaza la $c y no cambia nada"
  done
done
echo "bien $(grep -c '^BIEN' "$R") · fallas $(grep -c '^FALLA' "$R")"; ! grep -q '^FALLA' "$R"
