#!/usr/bin/env bash
# La prueba completa, en un computador propio: compila, abre un emulador limpio, corre el recorrido y deja resultado y capturas.
# Uso: probar.sh auto CARPETA          StradaAuto: pruebas de lógica y recorrido completo (más de una hora)
#      probar.sh caller CARPETA        StradaCaller: lo mismo (unos 45 minutos)
#      probar.sh conjunta CALLER AUTO  las dos apps juntas (unos 10 minutos)
# CARPETA es la rama ya bajada. Se prueba lo que haya ahí, esté o no en un commit. Los emuladores se crean con emuladores.sh.
# Con AVD=strada-carro PUERTO=5590 usa otro emulador. OJO: el que use queda borrado, como recién creado.
# Termina en 0 solo si no hubo ninguna falla. Todo queda en STRADA_SALIDA (~/stradaauto-pruebas)/<cuál>-<commit>-<hora>/
# ANDROID_HOME dice dónde está el SDK. PRUEBA_JKS, si se quiere, la llave de prueba con la que se firman las dos apps en la conjunta.
set -u
export ANDROID_HOME=${ANDROID_HOME:-$HOME/Android/Sdk} LC_ALL=C.UTF-8; export ANDROID_SDK_ROOT=$ANDROID_HOME PATH=$ANDROID_HOME/platform-tools:$PATH
SALIDA_DIR=${STRADA_SALIDA:-$HOME/stradaauto-pruebas}
AVD=${AVD:-strada-carro2}; PUERTO=${PUERTO:-5596}; export ANDROID_SERIAL=emulator-$PUERTO
QUE=${1:-}; DIR=${2:-}; AUTO=${3:-}
muere() { echo "NO SE PUDO | $*" >&2; exit 2; }
case $QUE in auto|caller) ;; conjunta) [ -x "$AUTO/gradlew" ] || muere "falta la carpeta de StradaAuto";; *) sed -n 2,9p "$0"; exit 2;; esac
[ -x "$DIR/gradlew" ] || muere "no hay proyecto en «$DIR»"
DIR=$(cd "$DIR" && pwd); [ -n "$AUTO" ] && AUTO=$(cd "$AUTO" && pwd)

# un solo recorrido por emulador; y de cada app uno solo a la vez, porque los guiones usan archivos fijos en /tmp
mkdir -p "$SALIDA_DIR" || muere "no se puede escribir en $SALIDA_DIR"
TURNOS=/tmp/stradaauto-turnos-$(id -u); mkdir -p "$TURNOS"   # fijo: el puerto y los archivos de /tmp son de todo el equipo
adb start-server >/dev/null 2>&1                             # antes de los turnos, para que adb no se quede con ellos
exec 9>"$TURNOS/$PUERTO"; flock -n 9 || muere "ya hay una prueba en $ANDROID_SERIAL"
[ $QUE = conjunta ] || { exec 8>"$TURNOS/$QUE"; flock -n 8 || muere "ya hay un recorrido de $QUE corriendo"; }
propio() { # nunca cerrar un emulador que no sea el de las pruebas
  ! adb devices | grep -q "^$ANDROID_SERIAL" || [ "$(adb emu avd name 2>/dev/null | head -1 | tr -d '\r')" = "$AVD" ] || muere "en $ANDROID_SERIAL hay otro emulador, que no es $AVD: no se toca"
}
propio
# lo que usa la parte de StradaMobile: sin eso falla al final, después de una hora
if [ $QUE = auto ] && grep -qs zbarimg "$DIR"/.github/scripts/cx5/*.sh; then
  command -v zbarimg >/dev/null || muere "falta zbarimg, que lee los códigos QR (en Ubuntu, el paquete zbar-tools)"
  python3 -c 'import cryptography' 2>/dev/null || muere "falta el módulo cryptography de Python"
fi
[ "$(awk '/MemAvailable/{print int($2/1048576)}' /proc/meminfo)" -ge 12 ] || muere "hay menos de 12 GB de memoria libres (4 del emulador y 8 de reserva)"

SHA=$(git -C "$DIR" rev-parse --short=8 HEAD); [ -z "$(git -C "$DIR" status --porcelain)" ] || SHA=$SHA-con-cambios
OUT=$SALIDA_DIR/$QUE-$SHA-$(date +%m%d-%H%M); mkdir -p "$OUT/capturas"; T=$(mktemp -d)
echo "$QUE $SHA${AUTO:+ con StradaAuto $(git -C "$AUTO" rev-parse --short=8 HEAD)} en $AVD ($ANDROID_SERIAL)" | tee "$OUT/que.txt"; echo "$OUT"

ABIERTO=
cierra() { [ -n "$ABIERTO" ] && adb -s "$ANDROID_SERIAL" emu kill >/dev/null 2>&1; rm -rf "$T"; }
trap cierra EXIT
paso() { local n=$1; shift; echo "== $n"; ( "$@" ) > "$OUT/$n.log" 2>&1 || { tail -25 "$OUT/$n.log"; muere "falló «$n» (ver $OUT/$n.log)"; }; }

compila_auto() { cd "$1" && rm -f app/build/outputs/apk/debug/*.apk && ./gradlew --no-daemon assembleDebug && cp "$(ls app/build/outputs/apk/debug/*.apk | head -1)" "$T/auto.apk"; }
compila_caller() {
  cd "$1" || return 1; local t=(:app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :simulador:assembleDebug)
  [ -d camara ] && t+=(:camara:assembleDebug); rm -f {app,simulador,camara}/build/outputs/apk/debug/*.apk; ./gradlew --no-daemon "${t[@]}" || return 1
  mkdir -p "$T/apks" && cp app/build/outputs/apk/debug/*.apk "$T/apks/llamadas-debug.apk" && cp simulador/build/outputs/apk/debug/*.apk "$T/apks/simulador.apk" || return 1
  [ ! -d camara ] || cp camara/build/outputs/apk/debug/*.apk "$T/apks/camara.apk"
}
abre() {
  local i; if adb devices | grep -q "^$ANDROID_SERIAL"; then
    adb emu kill; for i in $(seq 30); do adb devices | grep -q "^$ANDROID_SERIAL" || break; sleep 1; done; sleep 2
    ! adb devices | grep -q "^$ANDROID_SERIAL" || { echo "$ANDROID_SERIAL no se cerró"; return 1; }
  fi
  # el 9>&- y el 8>&-: que el emulador no se quede con el turno si esto se corta
  nohup "$ANDROID_HOME/emulator/emulator" -avd "$AVD" -port "$PUERTO" -wipe-data -no-window -gpu swiftshader_indirect -no-snapshot -noaudio -no-boot-anim > "$OUT/emulador.log" 2>&1 8>&- 9>&- &
  for i in $(seq 90); do sleep 2; [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; done
  [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] || return 1
  sleep 8; ! adb shell dumpsys window | grep -q 'ITYPE_NAVIGATION_BAR frame' || { echo "el emulador tiene barra de botones: ver EMULADORES.md"; return 1; }
}

case $QUE in
  auto) paso compilar compila_auto "$DIR"
    for j in "$DIR"/.github/scripts/cx5/*-jvm.sh; do paso "$(basename "$j" .sh)" bash -c 'cd "$1" && bash "$2"' _ "$DIR" "$j"; done
    paso apps-de-prueba bash -c 'cd "$1" && bash .github/scripts/cx5/build.sh "$2"' _ "$DIR" "$T/apps";;
  caller) paso compilar compila_caller "$DIR";;
  conjunta) paso compilar-caller compila_caller "$DIR"; paso compilar-auto compila_auto "$AUTO"
    cp "$DIR"/.github/scripts/{conjunta,recorrido-conjunto}.sh "$T/apks/" || muere "esa rama no trae la prueba conjunta"
    [ -z "${PRUEBA_JKS:-}" ] || cp "$PRUEBA_JKS" "$T/apks/prueba.jks" || muere "no está la llave de prueba «$PRUEBA_JKS»";;
esac
propio; ABIERTO=1; paso abrir-emulador abre

echo "== recorrido (se ve en $OUT/recorrido.log)"
case $QUE in
  auto) ( cd "$DIR" && bash .github/scripts/cx5/recorrido.sh "$T/auto.apk" "$T/apps" "$OUT/capturas" );;
  caller) ( cd "$DIR" && bash .github/scripts/recorrido.sh "$T/apks" "$OUT/capturas" );;
  conjunta) bash "$T/apks/recorrido-conjunto.sh" "$T/auto.apk" "$OUT/capturas";;
esac > "$OUT/recorrido.log" 2>&1
SALIDA=$?
R=$OUT/capturas/resumen.txt; B=$(grep -ac '^BIEN' "$R" 2>/dev/null); F=$(grep -ac '^FALLA' "$R" 2>/dev/null)
grep -a '^FALLA' "$R"; echo "bien ${B:-0} · fallas ${F:-0} · capturas $(ls "$OUT/capturas" | grep -c png) · salida $SALIDA" | tee "$OUT/resultado.txt"; echo "$OUT"
[ "$SALIDA" = 0 ] && [ "${F:-0}" = 0 ] && [ "${B:-0}" -gt 0 ]
