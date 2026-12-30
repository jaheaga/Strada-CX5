#!/bin/bash
# 2.57: el tema Halo en el emulador. Fotos del tema limpio (día, tarde y noche), con el mapa, con una y dos apps, en vertical y sus
# ajustes; y comprueba con dumpsys que cada app quede en su hueco. $1 = API, $2 = carpeta de salida
API=${1%%.*}; OUT=$2; mkdir -p "$OUT"
P=com.stradaos.launcher.debug; ACT=$P/com.stradaos.launcher.Main
espera() { adb wait-for-device; for i in $(seq 1 100); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break; sleep 3; done; sleep 12; }
foto() {
  timeout 20 adb shell screencap -p /data/local/tmp/s.png </dev/null && adb pull /data/local/tmp/s.png "$OUT/$1.png" >/dev/null 2>&1
  if [ "$API" -lt 18 ]; then   # en Android 4.2 «screencap» sale en negro: la captura del emulador
    rm -rf /tmp/e; mkdir -p /tmp/e; adb emu screenrecord screenshot /tmp/e >/dev/null 2>&1; sleep 1; f=$(ls -t /tmp/e/*.png 2>/dev/null | head -1); [ -n "$f" ] && cp "$f" "$OUT/$1.png"
  fi
  echo "foto $1"
}
casa() { adb shell am start -a android.intent.action.MAIN -c android.intent.category.HOME -n $ACT >/dev/null; sleep "${1:-4}"; }
go() { timeout 25 adb shell am start -n $ACT --es prueba "'$1'" >/dev/null; sleep "${2:-4}"; }
toca() {   # $1 texto o descripción exacta, $2 espera
  timeout 40 adb shell uiautomator dump /data/local/tmp/ui.xml >/dev/null 2>&1; adb pull /data/local/tmp/ui.xml /tmp/ui.xml >/dev/null 2>&1
  local xy=$(python3 - "$1" <<'PY'
import re,sys
t=open('/tmp/ui.xml',encoding='utf-8').read(); q=sys.argv[1]
for n in re.findall(r'<node [^>]*>',t):
    a=dict(re.findall(r'([\w-]+)="([^"]*)"',n))
    if a.get('text','').strip()==q or a.get('content-desc','').strip()==q or q.endswith('*') and a.get('text','').startswith(q[:-1]):
        x=list(map(int,re.findall(r'-?\d+',a['bounds']))); print((x[0]+x[2])//2,(x[1]+x[3])//2); break
PY
)
  rm -f /tmp/ui.xml; [ -z "$xy" ] && { echo "FALLA | no se encontró «$1»" | tee -a "$OUT/resumen.txt"; return 1; }
  adb shell input tap $xy; sleep "${2:-4}"
}
espera
if [ "$API" -ge 28 ]; then
  adb shell settings put global enable_freeform_support 1; adb shell settings put global force_resizable_activities 1; adb shell settings put global hide_error_dialogs 1
  adb shell settings put secure immersive_mode_confirmations confirmed
  adb root; sleep 3; adb reboot; sleep 10; espera; adb root; sleep 4; adb wait-for-device
fi
[ "$API" -ge 18 ] && { adb shell wm size ${TAM:-1024x600}; adb shell wm density ${DPI:-160}; sleep 4; }
G=""; [ "$API" -ge 23 ] && G=-g
adb install -r $G app-prueba.apk | tail -1
adb shell input keyevent 82; adb logcat -c
adb logcat -v time > "$OUT/logcat.txt" & RC=$!
( while true; do adb emu geo fix -75.5680 6.2442 1495 8 26 >/dev/null 2>&1; sleep 2; done ) & GEO=$!
APPS=()
if [ "$API" -ge 28 ]; then
  for a in com.google.android.apps.maps com.google.android.deskclock com.android.deskclock com.google.android.calendar com.android.calendar com.google.android.contacts com.android.settings; do
    [ "$API" = 29 ] && [ $a = com.google.android.apps.maps ] && continue
    adb shell cmd package resolve-activity --brief -c android.intent.category.LAUNCHER $a 2>/dev/null | grep -q "$a/" && APPS+=($a)
  done
fi
P1=${APPS[0]}; P2=${APPS[1]}; echo "apps: $P1 y $P2" | tee "$OUT/resumen.txt"
marco() { timeout 25 adb shell dumpsys window windows | tr -d '\r' | grep -A60 "Window #.*$1/" | awk '/Window #/ && n++ {exit} {print}' | grep -oE "(mFrame|[^a-zA-Z]frame)=(Rect\()?\[?[0-9-]+, ?[0-9-]+[^ ]*( - [0-9-]+, [0-9-]+)?" | head -1 | sed 's/Rect(//; s/ - /,/' | grep -oE "[0-9-]+" | head -4 | tr '\n' ' '; }
MINH=$((220*${DPI:-160}/160))
mira() {   # $1 nombre, $2 cuáles deben verse
  adb logcat -c; go halo:info 3
  local v=BIEN d=""
  for k in 1 2; do
    local a=$P1; [ $k = 2 ] && a=$P2
    local m=$(marco $a) q=$(adb logcat -d -s StradaHalo:I | tr -d '\r' | grep "estado .* $a " | tail -1 | grep -oE "\[[0-9-]+,[0-9-]+\]\[[0-9-]+,[0-9-]+\]" | grep -oE "[0-9-]+" | tr '\n' ' ')
    local r=$(python3 -c "
m='$m'.split(); q='$q'.split(); quiere='$k' in '$2'
cerca=len(m)==4 and len(q)==4 and all(abs(int(q[i])-int(m[i]))<=20 for i in (0,2)) and (all(abs(int(q[i])-int(m[i]))<=20 for i in (1,3)) or abs(int(m[3])-int(m[1])-$MINH)<=10)
ancho=${ANCHO:-1024}
fuera=len(m)<4 or int(m[0])>=ancho//2 and int(m[2])>ancho or int(m[0])<=0 and int(m[2])>=ancho
print('bien' if (cerca if quiere else fuera or not cerca) else 'mal')")
    [ "$r" = mal ] && v=FALLA; d="$d · app$k $r hueco[$q] está[$m]"
  done
  echo "$v | $1 (deben verse: $2)$d" | tee -a "$OUT/resumen.txt"
}
# escondidas: lo dice el registro («listo 1=no 2=no»), sin mandarle nada a StradaOS (cerraría Ajustes)
nada() { local l=$(grep "StradaHalo.*listo" "$OUT/logcat.txt" | tail -1); local v=FALLA; echo "$l" | grep -q "1=no 2=no" && v=BIEN; echo "$v | $1 (deben verse: 0) · ${l##*: }" | tee -a "$OUT/resumen.txt"; foto $1; }
adb shell am start -n $ACT --es prueba saltar >/dev/null; sleep 14
go idioma:es 6; go unidad:kmh 3; go tema:oscuro 4; go demo-aceite 3; go demo-mant 3; go pref:nav_app=internal 3
go tema-premium:halo 9; go inicio 3; go pista-demo:Night_Drive 3; go vel:88 4
if [ "$RAPIDO" != true ]; then
go hora-demo:21:20 4; foto 01-limpio-noche
go hora-demo:17:45 6; go vel:119 4; foto 02-limpio-tarde
go tema:claro 8; go pista-demo:Night_Drive 2; go vel:119 4; foto 03-limpio-dia
go tema:oscuro 8; go hora-demo:21:20 5; go pista-demo:Night_Drive 2; go vel:64 3
go halo:rueda 3; foto 04-rueda
go halo:ver=0 8; go vel:64 3; foto 05-mapa
go halo:elegir=1 5; foto 06-elegir; go halo:cerrar 3
go tema:claro 8; go vel:64 3; foto 07-mapa-dia; go halo:elegir=0 5; foto 08-elegir-dia; go halo:cerrar 3; go tema:oscuro 8
if [ -n "$P2" ]; then
  go halo:b=$P2 9; go vel:72 2; mira 09-mapa-y-app 2; foto 09-mapa-y-app
  go halo:a=$P1 10; mira 10-dos-apps 12; foto 10-dos-apps
  go halo:orden 7; mira 11-una-sobre-otra 12; foto 11-una-sobre-otra; go halo:orden 7
  go halo:lado 7; mira 12-lado 12; foto 12-lado; go halo:lado 7
  go halo:ver=0 7; mira 13-sin-1 2; foto 13-sin-1; go halo:ver=0 7
  go halo:dos 6; nada 14-limpio
  go halo:dos 8; mira 15-dos 12
  go halo:elegir=0 5; nada 16-elegir-con-apps; go halo:cerrar 6; mira 17-cerrar 12
  go ajustes:2 6; nada 18-ajustes; casa 7; mira 19-inicio 12
  go tema:claro 10; go vel:72 3; mira 20-dia 12; foto 20-dia; go tema:oscuro 9
fi
fi
go halo:info 2; go ajustes:11 7; foto 21-personalizacion; casa 5
# r2: la tarjeta de Halo en la galería (el modo de la pantalla y el otro), los seis fondos y los ajustes desde la barra
for m in 1 1:halo; do
  go pestana-temas:$m 7; for i in 1 2 3 4 5 6; do adb shell input swipe 600 520 600 120 $([ "$API" -ge 18 ] && echo 500); sleep 1; done; sleep 1; foto 23-galeria-${m#1:}; casa 4
done
[ -n "$P2" ] && [ "$RAPIDO" != true ] && go halo:dos 6
go hora-demo:12:30 7; go vel:64 3; foto 24-oscuro-mediodia
go tema:claro 8; go vel:64 3; foto 25-claro-mediodia
go hora-demo:17:30 7; go vel:64 3; foto 26-claro-tarde
go hora-demo:21:20 7; go vel:64 3; foto 27-claro-noche
go tema:oscuro 8; go hora-demo:21:20 5
if [ "$API" -ge 28 ]; then
  go halo:info 1; go vel:0 5
  toca "Ajustes de StradaAuto" 5 && { foto 28-engranaje; adb shell dumpsys window | tr -d '\r' | grep -m1 mCurrentFocus | grep -q $P && echo "BIEN | el engranaje abre los ajustes de StradaOS" | tee -a "$OUT/resumen.txt" || echo "FALLA | el engranaje salió de StradaOS" | tee -a "$OUT/resumen.txt"; }
  casa 5
  go elegir:3 5; foto 29-boton
  toca "★  Funciones de StradaAuto*" 4; adb shell input swipe 500 420 500 120 600; sleep 1; adb shell input swipe 500 420 500 120 600; sleep 2; foto 29-funciones
  toca "Ajustes de StradaAuto" 6; foto 29-boton-guardado; go pref:dock_3= 5
fi
[ -n "$P2" ] && go halo:dos 9
if [ "$RAPIDO" != true ]; then
if [ "$API" -ge 18 ]; then
  adb shell wm size ${TAMV:-600x1024}; sleep 14; go vel:72 3; foto 30-vertical; [ -n "$P2" ] && ANCHO=${TAMV%%x*} mira 30-vertical 12
  go halo:dos 7; go vel:72 3; foto 31-vertical-limpio
  go halo:ver=1 9; go vel:72 3; foto 32-vertical-una
  adb shell wm size ${TAM:-1024x600}; sleep 12
fi
if [ "$API" = 34 ]; then
  for t in 1280x720:240 1920x720:200 2000x1200:320 1024x768:160; do
    adb shell wm size ${t%%:*}; adb shell wm density ${t##*:}; sleep 14; go vel:72 3; foto 40-${t%%:*}-una; go halo:dos 7; go vel:72 3; foto 41-${t%%:*}-limpio; go halo:dos 9; foto 42-${t%%:*}-dos
  done
fi
fi
# r4: el reproductor de videos en una tarjeta (solo, con el mapa, con una app, en grande, andando, escondido y en vertical)
suena() { grep "StradaHalo.*video" "$OUT/logcat.txt" | tail -1; }
if [ -z "$TAM" ]; then
  adb shell mkdir -p /sdcard/Movies >/dev/null 2>&1; adb push .github/scripts/prueba-video.mp4 /sdcard/Movies/prueba-stradaos.mp4 >/dev/null 2>&1
  go halo:info 4; grep "StradaHalo.*estado" "$OUT/logcat.txt" | tail -2 | grep -q "a la vista" && go halo:dos 8
  go halo:a=map 7; go video-vel:0 2; go halo:b=video 12; foto 70-mapa-video; go video-controles 2; foto 71-controles
  go halo:lado 9; foto 72-lado; go halo:lado 9
  go halo:orden 9; go video-controles 2; foto 73-una-sobre-otra; go halo:orden 9
  go halo:ver=0 10; foto 74-video-solo-en-tarjeta
  go video-modo:1 5; foto 75-solo-video; go video-modo:2 5; foto 76-completo; go video-modo:0 5; foto 77-vuelve
  go video-vel:40 4; foto 78-andando; go video-vel:0 7
  go tema:claro 12; foto 79-claro; go tema:oscuro 10
  go halo:ver=1 7; foto 80-escondido; go halo:info 2
  go halo:ver=1 10; foto 81-otra-vez
  if [ -n "$P2" ]; then go halo:a=$P2 12; foto 82-app-y-video; go video-modo:2 7; foto 83-app-y-completo; go video-modo:0 9; foto 84-app-y-video-vuelve; go halo:a=map 9; fi
  if [ "$API" -ge 18 ]; then adb shell wm size 600x1024; sleep 15; foto 85-vertical; adb shell wm size 1024x600; sleep 13; fi
  go halo:elegir=1 4; foto 86-elegir; go halo:cerrar 3
  go halo:b=com.android.settings 8; go halo:dos 8; go halo:info 2; foto 87-sin-video
  grep -E "StradaHalo.*video" "$OUT/logcat.txt" | tail -40 > "$OUT/video.txt"
fi
# r3: la tarjeta del mantenimiento con el toque sostenido y la barrita que se arrastra
desliza() { adb shell input swipe $1 $2 $3 $4 $([ "$API" -ge 18 ] && echo $5); sleep "${6:-2}"; }
if [ -z "$TAM" ]; then
  go halo:info 4; grep "StradaHalo.*estado" "$OUT/logcat.txt" | tail -2 | grep -q "a la vista" && go halo:dos 8
  go demo-mant 6; foto 50-rueda
  desliza 1006 95 1006 215 900; foto 51-barrita-abajo
  desliza 1006 215 1006 60 900; foto 52-barrita-arriba
  desliza 900 200 900 125 500; foto 53-numeros
  if [ "$API" -ge 18 ]; then desliza 900 165 900 165 900 3; else go halo:rueda-menu 3; fi; foto 54-tarjeta; adb shell input keyevent 4; sleep 2
  go demo-mant-toca 8; foto 55-toca; adb shell input keyevent 4; sleep 2   # sale solo el aviso del inicio: se cierra
  if [ "$API" -ge 18 ]; then desliza 900 165 900 165 900 3; else go halo:rueda-menu 3; fi; foto 56-ya-toca
  if [ "$API" -ge 28 ]; then
    toca "Aún no" 2; go halo:rueda-menu 3; toca "Ajustar" 3; foto 57-ajustar; adb shell input keyevent 4; sleep 2
    go halo:rueda-menu 3; toca "Ya lo hice" 3; foto 58-hecho; adb shell input keyevent 4; sleep 2
    for i in en de ar; do go idioma:$i 7; foto 60-$i; go halo:elegir=1 4; foto 60-$i-elegir; go halo:cerrar 3; go ajustes:11 6; foto 60-$i-ajustes; casa 4; done; go idioma:es 6
  fi
fi
kill $RC $GEO
grep -E "FATAL EXCEPTION|AndroidRuntime.*(Exception|Error|at com.strada)|Prueba «" "$OUT/logcat.txt" | grep -v "D/AndroidRuntime" | head -40 > "$OUT/cierres.txt"
grep -E "StradaHalo" "$OUT/logcat.txt" > "$OUT/halo.txt"; rm "$OUT/logcat.txt"
[ -s "$OUT/cierres.txt" ] && { echo "CIERRES:"; head -20 "$OUT/cierres.txt"; }
exit 0
