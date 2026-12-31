#!/bin/bash
# Lo que Android se lleva en su copia automática, con copias de verdad en un emulador: que «prestado.xml» no salga y lo demás sí.
# Uso: copia-android.sh APK SALIDA [APK_DE_ANTES]
# APK_DE_ANTES: una versión sin la regla, con la misma firma. Con ella se comprueba primero que ahí sí salía (si no, la prueba no ve nada)
# y que restaurar esa copia vieja no toca un préstamo en curso. Hace falta un emulador «default», que deja mirar con «su».
. "$(dirname "$0")/solo-emulador.sh"
APK=$1; OUT=$2; VIEJO=${3:-}; mkdir -p "$OUT"; R=$OUT/copia.txt; : > "$R"
APT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1)/aapt2; P=$($APT dump packagename "$APK"); A=$P/com.stradaos.launcher.Main; API=$(adb shell getprop ro.build.version.sdk | tr -d '\r')
grep() { command grep -a "$@"; }
hook() { adb shell am start -n $A --es prueba "$1" >/dev/null 2>&1; sleep "${2:-4}"; }
mira() { [ "$1" = 0 ] && echo "BIEN  | $2" | tee -a "$R" || echo "FALLA | $2" | tee -a "$R"; }
T=com.android.localtransport/.LocalTransport
# copia NOMBRE: una copia nueva y sus renglones en NOMBRE.txt. Se borra la de antes, para no leer una vieja
copia() { adb shell input keyevent HOME; sleep 2; adb shell bmgr wipe $T $P >/dev/null; adb shell bmgr backupnow $P > "$OUT/$1-bmgr.txt"
  adb shell "su 0 sh -c 'for f in \$(find /data -path \"*localtransport*\" -name $P -type f 2>/dev/null); do cat \$f; done'" > "$OUT/$1.tar"; tar tf "$OUT/$1.tar" > "$OUT/$1.txt" 2>/dev/null; echo "== $1: $(wc -l < "$OUT/$1.txt") archivos, $(tail -1 "$OUT/$1-bmgr.txt" | tr -d '\r')"; }
sale() { grep -q "/sp/$2" "$OUT/$1.txt"; }
estado() { adb shell run-as $P cat shared_prefs/prestado.xml 2>/dev/null | tr -d '\r'; }
presta() { hook "prestado:$1" 6; adb shell input keyevent HOME; sleep 3; }
prepara() { adb uninstall $P >/dev/null 2>&1; adb install -g "$1" >/dev/null || { mira 1 "se instala"; exit 1; }; adb shell am start -n $A >/dev/null; sleep 15; hook pref:user_name=Prueba 4; }
adb shell bmgr enable true >/dev/null; adb shell bmgr transport $T >/dev/null; adb shell settings delete secure backup_local_transport_parameters >/dev/null

$APT dump xmltree --file AndroidManifest.xml "$APK" | grep -E 'fullBackupContent|dataExtractionRules|allowBackup|backupAgent|fullBackupOnly' > "$OUT/manifiesto.txt"; cat "$OUT/manifiesto.txt"
[ "$(grep -cE 'fullBackupContent|dataExtractionRules' "$OUT/manifiesto.txt")" = 2 ] && ! grep -qE 'allowBackup|backupAgent|fullBackupOnly' "$OUT/manifiesto.txt"; mira $? "el manifiesto ya combinado trae las dos reglas y nada más de copias"

if [ -n "$VIEJO" ]; then
  prepara "$VIEJO"; presta 9999; copia antes; sale antes launcher.xml && sale antes prestado.xml; mira $? "la versión de antes: prestado.xml sí sale en la copia"
  hook prestado:fin=9999 5; copia antes-libre; cp "$OUT/antes-libre.tar" "$OUT/vieja.tar"
fi
prepara "$APK"; presta 4071; [ -n "$(estado)" ]; mira $? "hay un préstamo guardado"
copia ahora; sale ahora launcher.xml; mira $? "la copia se hace y trae las preferencias de siempre"; sale ahora launcher.xml && ! sale ahora prestado; mira $? "prestado.xml no sale en la copia"
if [ -n "$VIEJO" ]; then
  a=$(sed 's/.*\/\(sp\|f\|db\|r\|ef\)\//\1\//' "$OUT/antes.txt" | grep -v 'prestado' | sort -u); b=$(sed 's/.*\/\(sp\|f\|db\|r\|ef\)\//\1\//' "$OUT/ahora.txt" | sort -u); diff <(echo "$a") <(echo "$b") > "$OUT/diferencia.txt"; mira $? "todo lo demás se copia igual que antes"
fi
if [ "$API" -ge 31 ]; then
  adb shell settings put secure backup_local_transport_parameters is_device_transfer=true; copia directo; sale directo launcher.xml && ! sale directo prestado; mira $? "tampoco sale al pasar a otro aparato"
  adb shell settings delete secure backup_local_transport_parameters >/dev/null
fi
huella() { grep -oE 'name="pin">[0-9a-f]+' "$1"; }
# restaura NOMBRE: vuelve la última copia y se guarda cómo quedó
restaura() { S=$(adb shell bmgr list sets | tr -d '\r' | grep -oE '^ *[0-9a-f]+' | head -1 | tr -d ' '); adb shell bmgr restore ${S:-1} $P > "$OUT/$1-bmgr.txt" 2>&1; sleep 5; estado > "$OUT/$1.xml"; adb shell run-as $P cat shared_prefs/launcher.xml | grep -q '>Prueba<'; }
if [ -n "$VIEJO" ]; then
  # la copia vieja la hace la versión de antes, sin préstamo y con el PIN 9999
  prepara "$VIEJO"; presta 9999; hook prestado:fin=9999 5; estado > "$OUT/vieja.xml"; copia vieja; sale vieja prestado.xml; mira $? "la copia vieja trae su prestado.xml"
  presta 4071; hook pref:user_name=Despues 4; restaura sin-regla; [ "$(huella "$OUT/sin-regla.xml")" = "$(huella "$OUT/vieja.xml")" ]; mira $? "sin la regla, restaurar traía el PIN viejo"
  adb shell am start -n $A >/dev/null; sleep 8; adb install -r -g "$APK" >/dev/null; adb shell am start -n $A >/dev/null; sleep 12; presta 4071; hook pref:user_name=Despues 4; adb shell input keyevent HOME; sleep 3; estado > "$OUT/en-curso.xml"
  restaura con-regla; mira $? "la copia vieja sí se restauró: volvió el nombre de antes"
  [ -n "$(huella "$OUT/en-curso.xml")" ] && [ "$(huella "$OUT/con-regla.xml")" != "$(huella "$OUT/vieja.xml")" ]; mira $? "con la regla, restaurar no trae el PIN viejo ni su estado"
  # Android borra los datos de la app antes de restaurar: una regla no puede cuidar lo que ya no está. Se anota cómo queda, no se aprueba
  echo "NOTA  | el préstamo en curso, después de restaurar: $([ -s "$OUT/con-regla.xml" ] && cmp -s "$OUT/con-regla.xml" "$OUT/en-curso.xml" && echo sigue igual || echo se perdió, porque Android borra antes los datos de la app)" | tee -a "$R"
fi
adb shell bmgr wipe $T $P >/dev/null; adb shell bmgr enable false >/dev/null; rm -f "$OUT"/*.tar
echo "bien $(grep -c '^BIEN' "$R") · fallas $(grep -c '^FALLA' "$R")"; ! grep -q '^FALLA' "$R"
