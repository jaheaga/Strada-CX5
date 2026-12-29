#!/bin/bash
# ¿El emulador de Android 14 se cae por Halo, o le pasa con cualquier tema? Abre y cierra lo mismo muchas veces y anota en qué
# vuelta se cae el emulador, si se cae. $1 = tema, $2 = carpeta de salida, $3 = vueltas
T=$1; OUT=$2; N=${3:-40}; mkdir -p "$OUT"
P=com.stradaos.launcher.debug; ACT=$P/com.stradaos.launcher.Main
adb wait-for-device; for i in $(seq 1 100); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break; sleep 3; done; sleep 12
adb shell wm size 1024x600; adb shell wm density 160; sleep 4
adb install -r -g app-prueba.apk | tail -1
adb logcat -v time > "$OUT/logcat.txt" & RC=$!
( while true; do timeout 10 adb emu geo fix -75.5680 6.2442 1495 8 26 >/dev/null 2>&1; sleep 2; done ) & GEO=$!
vivo() { [ "$(timeout 15 adb shell echo si 2>/dev/null | tr -d '\r')" = si ]; }
go() { timeout 25 adb shell am start -n $ACT --es prueba "'$1'" >/dev/null 2>&1; sleep "${2:-2}"; }
fin() { echo "$1" | tee "$OUT/estres.txt"; kill $RC $GEO; tail -400 "$OUT/logcat.txt" > "$OUT/final.txt"; grep -E "FATAL EXCEPTION|at com.strada" "$OUT/logcat.txt" | head -20 >> "$OUT/estres.txt"; rm "$OUT/logcat.txt"; exit 0; }
adb shell am start -n $ACT --es prueba saltar >/dev/null; sleep 14
go idioma:es 6; go unidad:kmh 3; go tema:oscuro 4; go demo-aceite 3; go demo-mant 3
go tema-premium:$T 9; go inicio 3; go pista-demo:Night_Drive 3; go vel:88 4
if [ "$T" = halo ]; then PASOS="halo:elegir=1 halo:cerrar halo:dos halo:a=map halo:lado halo:elegir=0 halo:cerrar halo:lado halo:dos halo:rueda"
else PASOS="cristal:maint cristal:ocultar cristal:mostrar cristal:apps cristal:der+ cristal:car cristal:izq+ cristal:wx ajustes:11 inicio"; fi
for n in $(seq 1 $N); do
  for x in $PASOS; do go $x 2; vivo || { sleep 10; vivo || fin "SE CAYÓ | $T | vuelta $n, paso $x"; }; done
done
fin "BIEN | $T | $N vueltas"
