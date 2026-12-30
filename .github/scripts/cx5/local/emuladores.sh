#!/usr/bin/env bash
# Emuladores para probar StradaAuto en un computador propio. Detalle en EMULADORES.md.
#   carro    Android 12, 1920x720, puerto 5590
#   pruebas  igual al carro, puerto 5596: el que usa probar.sh, que lo borra en cada corrida
#   celular  Android 17, 1080x2640, puerto 5592
# Uso: emuladores.sh crear [cuál] | abrir [cuál] | cerrar [cuál] | ver      (sin decir cuál: carro y celular)
# ANDROID_HOME dice dónde está el SDK; STRADA_SALIDA, dónde quedan los registros.
set -u
S=${ANDROID_HOME:-$HOME/Android/Sdk}; export ANDROID_SDK_ROOT=$S ANDROID_HOME=$S
AVDS=${ANDROID_AVD_HOME:-$HOME/.android/avd}; SALIDA=${STRADA_SALIDA:-$HOME/stradaauto-pruebas}
AVDM=$S/cmdline-tools/latest/bin/avdmanager; ADB=$S/platform-tools/adb
[ -x "$ADB" ] || { echo "no está el SDK de Android en «$S»: poner ANDROID_HOME" >&2; exit 2; }

puerto() { case $1 in carro) echo 5590;; celular) echo 5592;; pruebas) echo 5596;; *) echo "carro, pruebas o celular" >&2; return 1;; esac; }
nombre() { case $1 in pruebas) echo strada-carro2;; *) echo "strada-$1";; esac; }
poner() { local f=$AVDS/$1/config.ini k=${2%%=*}; grep -v "^$k *=" "$f" > "$f.n"; echo "$2" >> "$f.n"; mv "$f.n" "$f"; }

crear() {
  local n a x img; n=$(nombre "$1"); a=$n.avd; shift
  [ ! -d "$AVDS/$a" ] || { echo "$n ya existe: no se cambia"; return; }
  img=$1; shift
  echo no | "$AVDM" create avd -n "$n" -k "$img" ${PERFIL:+-d "$PERFIL"} || return 1
  for x in "$@" hw.ramSize=4096 hw.cpu.ncore=4 disk.dataPartition.size=6G showDeviceFrame=no; do poner "$a" "$x"; done
}
crear_uno() {
  case $1 in
    # sin perfil de celular, que le pone muesca y barra de botones
    carro|pruebas) PERFIL='' crear "$1" "system-images;android-31;default;x86_64" hw.lcd.width=1920 hw.lcd.height=720 hw.lcd.density=160 \
      hw.mainKeys=yes hw.dPad=no hw.trackBall=no vm.heapSize=228M hw.initialOrientation=landscape skin.name=1920x720 skin.path=1920x720;;
    celular) PERFIL=pixel_5 crear celular "system-images;android-37.0;default;x86_64" hw.lcd.width=1080 hw.lcd.height=2640 hw.lcd.density=420 \
      skin.name=1080x2640 skin.path=1080x2640 hw.camera.back=virtualscene;;
  esac
}
abrir() {
  local p x=; p=$(puerto "$1"); [ "$1" = celular ] && x=-writable-system   # ver EMULADORES.md
  "$ADB" devices | grep -q "^emulator-$p" && { echo "$1 ya está abierto"; return; }
  [ -d "$AVDS/$(nombre "$1").avd" ] || { echo "$1 no existe: emuladores.sh crear $1" >&2; return 1; }
  mkdir -p "$SALIDA"
  nohup "$S/emulator/emulator" -avd "$(nombre "$1")" -port "$p" -no-window -gpu swiftshader_indirect -no-snapshot -noaudio -no-boot-anim $x > "$SALIDA/$1.log" 2>&1 &
  echo "$1: emulator-$p"
}
ver() {
  local s=emulator-$(puerto "$1")
  "$ADB" devices | grep -q "^$s" || { echo "$1 $s: cerrado"; return; }
  echo "$1 $s: Android $("$ADB" -s "$s" shell getprop ro.build.version.release | tr -d '\r'), listo=$("$ADB" -s "$s" shell getprop sys.boot_completed | tr -d '\r'), $("$ADB" -s "$s" shell wm size | tail -1 | tr -d '\r')"
}

[ -z "${2:-}" ] || puerto "$2" >/dev/null || exit 2
case ${1:-ver} in
  crear)  for e in ${2:-carro celular}; do crear_uno "$e" || exit 1; done;;
  abrir)  for e in ${2:-carro celular}; do abrir "$e"; done;;
  cerrar) for e in ${2:-carro celular}; do "$ADB" -s "emulator-$(puerto "$e")" emu kill; done;;
  ver)    for e in carro pruebas celular; do ver "$e"; done;;
  *)      sed -n 2,7p "$0"; exit 2;;
esac
