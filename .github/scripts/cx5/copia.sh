#!/bin/bash
# La copia de seguridad en un emulador, con toques de verdad: la automática, la completa con contraseña, restaurar, limpiar y prestado.
# Uso: copia.sh APK SALIDA   Después, copia-vieja.sh comprueba que las versiones viejas rechacen las copias que quedan en SALIDA.
# Con varios emuladores abiertos, ANDROID_SERIAL dice en cuál. Necesita uno «default» de 1920x720 (usa «su»). BORRA la app y /sdcard/StradaOS.
. "$(dirname "$0")/solo-emulador.sh"
APK=$1; OUT=$2; mkdir -p "$OUT"; R=$OUT/copia.txt; : > "$R"; HERE=$(cd "$(dirname "$0")" && pwd)
APT=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1); pon() { P=$("$APT/aapt2" dump packagename "$1"); A=$P/com.stradaos.launcher.Main; }
mira() { if [ "$1" = 0 ]; then echo "BIEN  | $2" | tee -a "$R"; else echo "FALLA | $2" | tee -a "$R"; foto "falla-$((++M))"; fi; }
hook() { adb shell am start -n "$A" --es prueba "'$1'" >/dev/null 2>&1; sleep "${2:-3}"; }
foto() { adb exec-out screencap -p > "$OUT/$1.png"; }
arbol() { adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb exec-out cat /sdcard/u.xml > "$OUT/u.xml"; }
donde() { arbol; python3 -I - "$OUT/u.xml" "$1" <<'P'
import re, sys, xml.etree.ElementTree as E
t = sys.argv[2]; n = list(E.parse(sys.argv[1]).iter('node'))
c = [x for x in n if x.get('text') == t] or [x for x in n if t in x.get('text') or t in x.get('content-desc')]
if not c: sys.exit(1)
a = list(map(int, re.findall(r'\d+', c[0].get('bounds')))); print((a[0] + a[2]) // 2, (a[1] + a[3]) // 2)
P
}
toca() { local p i; for i in 1 2 3 4; do p=$(donde "$1") && break; sleep 1; done; [ -n "$p" ] || { echo "no está: $1" >> "$OUT/pasos.txt"; return 1; }; adb shell input tap $p; sleep "${2:-2}"; }
hay() { local i; for i in $(seq "${2:-5}"); do donde "$1" >/dev/null 2>&1 && return 0; sleep 1; done; return 1; }
prefs() { adb shell "su 0 cat /data/data/$P/shared_prefs/launcher.xml" | tr -d '\r'; }
# lo que no se mueve solo: sin relojes, kilómetros ni lo que anota la copia
quieto() { prefs | grep -vE 'name="(odo_gps_m|backup_|last_|sun_|city_|opens|upd_|app_used|obd_|vias|weather|map_dl|enjoy|first_use|bt_|car_trip|theme_last|map_win)' | sort; }
trae() { prefs | grep -q "$1"; }
propias() { adb shell "su 0 find /data/media/0 -name 'StradaOS-backup*'" 2>/dev/null | tr -d '\r' | sort; }
lee() { adb shell "su 0 cat '$1'" | tr -d '\r'; }
sistema() { hook ajustes:9 5; }
instala() { pon "$1"; adb uninstall "$P" >/dev/null 2>&1; adb install -r -g "$1" 2>&1 | tail -1; adb shell cmd package set-home-activity "$A" >/dev/null; adb shell am start -n "$A" >/dev/null; sleep 14; hook saltar 12; for i in 1 2 3; do hook idioma:es 5; trae 'name="lang">es' && break; done; }
escribe() { adb shell input text "$1"; sleep 1; }
CLAVE=perro.azul.42

adb shell rm -rf /sdcard/StradaOS /sdcard/Download/StradaOS '/sdcard/Download/StradaOS-backup-completa*' '/sdcard/Documents/StradaOS-backup-completa*'; adb logcat -c
instala "$APK"
for k in user_name=PERSONA car_name=APODO car_tag=PLACA99 city_manual=CIUDAD tomtom_key=CLAVETT dock_1=app:com.android.settings/.Settings dock_1_name=NOMBREBOTON; do hook "pref:$k" 2; done
hook 'pref:maint=[{"n":"NOMBRETALLER","km":10000,"mo":12,"ic":"build","ld":'$(date +%s)'000,"lkm":999999}]' 2
hook video-vel:60 1; antes=$(propias | xargs -n1 basename 2>/dev/null; propias | while read -r f; do lee "$f" | md5sum; done)
hook pref:accent_prueba=1 1; hook pref:map_theme=dark 2; hook video-vel:60 40
[ "$antes" = "$(propias | xargs -n1 basename 2>/dev/null; propias | while read -r f; do lee "$f" | md5sum; done)" ]; mira $? "andando no se copia, aunque algo cambie"
hook video-vel:0 25; F=$(propias | grep ajustes | tail -1); [ -n "$F" ] && lee "$F" > "$OUT/automatica.json"; grep -q '"map_theme":{"t":"s","v":"dark"}' "$OUT/automatica.json"; mira $? "al detenerse se copia sola"
! grep -qE 'PERSONA|APODO|PLACA99|CIUDAD|CLAVETT|NOMBRE' "$OUT/automatica.json" && grep -q '"format":2' "$OUT/automatica.json"; mira $? "la automática no lleva nombres, placa, ciudad ni claves"
[ "$(propias | wc -l)" = 1 ]; mira $? "hay una sola, y ya no se escribe la de antes, que llevaba todo"

hook prestado:7391 6; hook prestado:fin=7391 6; adb shell input keyevent 4; sleep 1; adb shell "su 0 cat /data/data/$P/shared_prefs/prestado.xml" | grep -oE 'name="(pin|salt)">[^<]+' | cut -d'>' -f2 | tr -d '\r' > "$OUT/pin.txt"

# las de antes, para limpiar
python3 -I - "$OUT" <<'P'
import json, sys
for n, name, t in (('auto', 'VIEJA1', 1766850720000), ('2026-12-25-1854', 'VIEJA2', 1766706840000), ('2026-12-20-1630', 'VIEJA3', 1766266200000)):
    json.dump({'app': 'StradaOS', 'format': 1, 'version': '1.2.0', 'created': t, 'prefs': {'user_name': {'t': 's', 'v': name}, 'lang': {'t': 's', 'v': 'es'}, 'nav_home': {'t': 's', 'v': 'x'}}}, open(f'{sys.argv[1]}/StradaOS-backup-{n}.json', 'w'))
P
adb shell mkdir -p /sdcard/StradaOS; for n in auto 2026-12-25-1854 2026-12-20-1630; do adb push "$OUT/StradaOS-backup-$n.json" /sdcard/StradaOS/ >/dev/null; done
sistema; sleep 2; hay "Hay 3 con tu nombre"; mira $? "dice que hay 3 viejas a la vista"; foto 1-ajustes

# la completa
toca "Hacer una copia completa" 3; foto 2-contrasena
hay "Guardar la copia"; mira $? "pide la contraseña y los botones se ven con el teclado abierto"
escribe corta; toca "Guardar la copia" 1; hay "Guardar la copia"; mira $? "una corta no se acepta"; foto 2-corta
escribe .azul.42; toca "Escríbela otra vez" 1; escribe otra; toca "Guardar la copia" 1; hay "No coincide"; mira $? "si no coinciden, lo dice"; foto 3-no-coincide
toca Cancelar 2; toca "Hacer una copia completa" 3; escribe $CLAVE; toca "Mostrar" 1; hay "$CLAVE"; mira $? "«Mostrar» la deja ver"
toca "Escríbela otra vez" 1; escribe $CLAVE; foto 4-lista; T0=$(date +%s%N); toca "Guardar la copia" 0
hay "Dónde guardar" 40; mira $? "la protege y pregunta dónde guardarla"; echo "NOTA  | protegerla tardó menos de $((($(date +%s%N) - T0) / 1000000)) ms (con la búsqueda en pantalla)" | tee -a "$R"; foto 5-donde
hay "Se borra si desinstalas" 1 && [ "$(donde "Elegir otra carpeta" | cut -d' ' -f2)" -lt "$(donde "Memoria de la pantalla" | cut -d' ' -f2)" ]; mira $? "primero otra carpeta, y la memoria de la pantalla dice que se borra al desinstalar"
toca "Memoria de la pantalla" 4; foto 6-guardada; hay "Copia guardada"; mira $? "se guarda y dice dónde"; toca OK 2
C=$(propias | grep completa | tail -1); lee "$C" > "$OUT/completa.json"; [ -s "$OUT/completa.json" ] && ! grep -qE 'PERSONA|APODO|PLACA99|CIUDAD|NOMBRE|user_name|'$CLAVE "$OUT/completa.json"; mira $? "la completa no deja ver nada por fuera"
python3 -I "$HERE/copia-abre.py" "$OUT/completa.json" "$CLAVE" > "$OUT/completa-abierta.json"; grep -q PERSONA "$OUT/completa-abierta.json" && grep -q NOMBRETALLER "$OUT/completa-abierta.json"; mira $? "otro programa, con cifrado estándar y la contraseña, la abre y trae todo"
[ "$(wc -l < "$OUT/pin.txt")" = 2 ] && [ -s "$OUT/completa-abierta.json" ] && ! grep -qFf "$OUT/pin.txt" "$OUT/completa-abierta.json"; mira $? "y no trae el PIN del préstamo, que sí estaba puesto"

# restaurar la automática en la misma pantalla
hook pref:backup_auto=false 2; hook pref:user_name=DESPUES 2; hook pref:map_theme=light 2; hook video-vel:60 1; sistema
toca "Restaurar una copia" 2; hay "Solo con el carro detenido" 1; hay "Elige la copia" 2 && no=1 || no=0; mira $no "andando no se restaura"; hook video-vel:0 1; sistema
toca "Restaurar una copia" 5; foto 7-lista; toca "automática" 4 ; foto 8-restaurar; hay "No cambian"; mira $? "dice qué vuelve y qué no cambia"
toca Restaurar 8; prefs > "$OUT/despues.xml"; grep -q '"map_theme">dark' "$OUT/despues.xml" && grep -q DESPUES "$OUT/despues.xml" && grep -q NOMBRETALLER "$OUT/despues.xml" && grep -q NOMBREBOTON "$OUT/despues.xml"; mira $? "vuelven los ajustes; nombre, mantenimiento y botón siguen con el suyo"

# en una restablecida
adb push "$OUT/automatica.json" /sdcard/StradaOS/StradaOS-backup-ajustes-2026-12-29-aaaaaaaa.json >/dev/null; adb push "$OUT/completa.json" /sdcard/StradaOS/StradaOS-backup-completa-2026-12-30-1000.json >/dev/null
instala "$APK"; hook video-vel:0 1; hook pref:backup_auto=false 12; adb shell "su 0 rm -rf /data/media/0/Android/data/$P/files"
sistema; toca "Restaurar una copia" 5; toca "automática" 4; toca Restaurar 6; foto 9-sin-nombre
hay "Otro mantenimiento"; mira $? "restablecida: dice por qué sale «Otro mantenimiento»"; toca OK 2; trae 'Otro mantenimiento' && ! trae PERSONA; mira $? "y vuelve sin el nombre"
sistema; toca "Restaurar una copia" 5; toca completa 4; foto 10-abrir; antes=$(quieto); escribe noesesta.99; toca "Abrir la copia" 1; hay "Esa no es la contraseña" 20; mira $? "con otra contraseña no abre y lo dice"; foto 11-no-es
[ "$antes" = "$(quieto)" ]; mira $? "y no cambió nada"
escribe $CLAVE; toca "Abrir la copia" 1; hay "¿Restaurar esta copia?" 20; mira $? "con la buena abre"; foto 12-completa; toca Restaurar 8
trae PERSONA && trae PLACA99 && trae NOMBRETALLER && trae CIUDAD; mira $? "la completa devuelve nombre, placa, ciudad y el mantenimiento con su nombre"

# las viejas siguen sirviendo, y limpiar
sistema; toca "Restaurar una copia" 5; toca "20 dic 2026" 4 || toca "20 dic" 4; toca Restaurar 8; trae VIEJA3; mira $? "una copia de antes se restaura como siempre"
hook idioma:es 3; sistema; toca "Copias viejas sin protección" 5; foto 13-limpiar; B=$(donde Borrar); toca "Borrar" 1; hay "25 dic" && [ -n "$B" ] && [ "$(adb shell ls /sdcard/StradaOS | grep -cvE 'ajustes|completa')" = 3 ]; mira $? "sin marcar nada no se borra"
toca "(automática)" 1; toca "25 dic" 1; foto 14-marcadas; hay "Borrar 2 copias"; mira $? "dice cuántas"
adb shell "input tap $B; input tap $B"; sleep 3; foto 15-doble; ! hay "Volver sin borrar" 1 && ! hay "Quedaron copias sin borrar" 1 && [ "$(adb shell ls /sdcard/StradaOS | grep -cvE 'ajustes|completa')" = 3 ]; mira $? "un doble toque en Borrar no borra"
borra2() { sistema; toca "Copias viejas sin protección" 5; toca "(automática)" 1; toca "25 dic" 1; toca "Borrar 2 copias" 2; foto "$1"; toca "Sí, borrar" 4; }
# desde Android 10 no se pueden borrar las que no hizo esta instalación: lo dice y siguen ahí
borra2 16-seguro; foto 17-no-deja; hay "Quedaron copias sin borrar" && [ "$(adb shell ls /sdcard/StradaOS | grep -cvE 'ajustes|completa')" = 3 ]; mira $? "si Android no deja borrarlas, lo dice y siguen ahí"; toca OK 2
D=/sdcard/Android/data/$P/files; adb shell "mkdir -p $D; for f in auto 2026-12-25-1854 2026-12-20-1630; do cp /sdcard/StradaOS/StradaOS-backup-\$f.json $D/; rm /sdcard/StradaOS/StradaOS-backup-\$f.json; done"
antes=$(propias); borra2 18-seguro; foto 19-borradas
[ "$(comm -23 <(echo "$antes") <(propias) | xargs -n1 basename | sort | tr '\n' ' ')" = "StradaOS-backup-2026-12-25-1854.json StradaOS-backup-auto.json " ]; mira $? "las que sí puede: se borran las dos marcadas y nada más"

# prestado
hook prestado:4071 6; hook pref:backup_auto=true 1; n=$(propias; propias | while read -r f; do lee "$f" | md5sum; done); hook pref:map_theme=light 25; [ "$n" = "$(propias; propias | while read -r f; do lee "$f" | md5sum; done)" ]; mira $? "prestado no se copia"
hook "copia-abrir:/sdcard/StradaOS/StradaOS-backup-ajustes-2026-12-29-aaaaaaaa.json" 4; trae '"map_theme">light'; mira $? "prestado no se restaura"
sistema; ! hay "Copia de seguridad" 2; mira $? "prestado no se ven las copias"; hook prestado:fin=4071 5; toca Listo 2

# en otra carpeta, con el selector de Android, y desinstalar: esa se queda y la de la memoria de la pantalla se va
completa() { sistema; toca "Hacer una copia completa" 5; escribe $CLAVE; toca "Escríbela otra vez" 1; escribe $CLAVE; toca "Guardar la copia" 1; hay "Dónde guardar" 40; }
completa; toca "Memoria de la pantalla" 4; toca OK 2; completa; toca "Elegir otra carpeta" 6; foto 20-selector; toca SAVE 6; foto 21-otra
otras() { adb shell 'find /sdcard/Download /sdcard/Documents -name "StradaOS-backup-completa*"' 2>/dev/null | tr -d '\r'; }
[ "$(otras | wc -l)" = 1 ] && lee "$(otras)" > "$OUT/otra.json" && python3 -I "$HERE/copia-abre.py" "$OUT/otra.json" "$CLAVE" > "$OUT/otra-abierta.json" && [ -s "$OUT/otra-abierta.json" ]; mira $? "en otra carpeta queda entera y se abre con la contraseña"
adb logcat -d | grep -E 'FATAL EXCEPTION|ANR in' > "$OUT/caidas.txt"; [ ! -s "$OUT/caidas.txt" ]; mira $? "ninguna caída"
D=/data/media/0/Android/data/$P/files; antes=$(adb shell "su 0 ls $D" | grep -c StradaOS-backup-completa); adb uninstall "$P" >/dev/null; sleep 3
[ "$antes" -gt 0 ] && ! adb shell "su 0 ls $D" 2>/dev/null | grep -q StradaOS-backup && [ "$(otras | wc -l)" = 1 ]; mira $? "al desinstalar se va la de la memoria de la pantalla y la otra sigue"
echo "bien $(grep -c '^BIEN' "$R") · fallas $(grep -c '^FALLA' "$R")"; ! grep -q '^FALLA' "$R"
