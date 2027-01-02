#!/bin/bash
# Recorre StradaAuto en un emulador puesto como la TS10S (1920x720, 240 ppp, Android 12) y guarda capturas y comprobaciones.
# Uso: recorrido.sh APK CARPETA_DE_APPS SALIDA
adb wait-for-device; . "$(dirname "$0")/solo-emulador.sh"
APK=$1; APPS=$2; OUT=$3; mkdir -p "$OUT"; R=$OUT/resumen.txt; : > "$R"
# carpeta de esta corrida: con varias a la vez, una en /tmp le cambiaba a otra el lugar del GPS (1 ene. 2027)
PROPIA=$(mktemp -d); cp "$(dirname "$0")/movil-falso.py" "$PROPIA/"; trap 'rm -rf "$PROPIA"' EXIT
P=com.stradacx5.launcher.debug; A=$P/com.stradaos.launcher.Main; N=0
espera() { adb wait-for-device; for i in $(seq 1 80); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 3; done; sleep 8; }
foto() { sleep "${2:-1}"; N=$((N+1)); adb exec-out screencap -p > "$OUT/$(printf %02d $N)-$1.png"; echo "== $1"; }
hook() { adb shell am start -n $A --es prueba "$1" >/dev/null 2>&1; sleep "${2:-3}"; }
# un byte raro en el registro y grep lo toma por binario: diría «coincide» sin mostrar el renglón, o nada
grep() { command grep -a "$@"; }
toca() { adb shell input tap $1 $2; sleep "${3:-2}"; }
sim() { adb shell am broadcast -a cx5.sim --ei $1 $2 >/dev/null; sleep "${3:-1}"; }
# los botones de la barra, contados desde abajo (uiautomator no los ve: el foco lo tiene la ventana del mapa). La app dice a qué altura quedaron
boton() { local y; adb logcat -c; hook boton-celular 2; y=$(adb logcat -d -s StradaCelular:I | tr -d '\r' | grep -o 'botones=[0-9,]*' | tail -1 | sed 's/.*=//' | awk -F, -v n=$1 '{print $(NF-n+1)}'); echo "45 ${y:-0}"; }
barra() { ANDROID=$(boton 2); STRADA=$(boton 3); BLUETOOTH=$(boton 5); echo "barra: $BLUETOOTH · $STRADA · $ANDROID"; }
arriba() { adb shell dumpsys window | tr -d '\r' | grep -m1 mCurrentFocus; }
pista() { adb logcat -c; adb shell am start -n $A --es prueba pista-visible >/dev/null 2>&1; sleep 2; adb logcat -d -s StradaPista:I | tr -d '\r' | grep -o '«.*' | tail -1; }
ve() { local p; p=$(pista); if echo "$p" | grep -qE "$1"; then echo "BIEN  | $2 | $p"; else echo "FALLA | $2 | $p (se esperaba $1)"; fi | tee -a "$R"; }
# pasa al mapa propio y cuenta las horas de arriba a la izquierda: la de Strada y la de la barra de Android nunca van juntas.
# Vale lo que anota ese mismo gancho; otro gancho después haría que Android quitara su barra y la falla no se vería.
# Al irse la barra, la hora propia puede tardar hasta 1,5 s (BarWatch mira cada tanto): vale si el registro dice que salió en menos de 2 s y ahí siguió.
hora() { local l e v; adb logcat -c; hook ventana:cambiar 6; l=$(adb logcat -d -v epoch -s StradaVentana:I | tr -d '\r'); e=$(echo "$l" | grep -oE 'abierta=[a-z]+|horas=[0-9]' | tail -2 | tr '\n' ' ')
  v=$(echo "$l" | LC_ALL=C awk '/horas=0/{t=$1} t && /hora propia: se esconde/{v="se volvió a esconder"} t && /hora propia: se muestra/{d=$1-t; v=(d<2 ? "salió" : "tardó") sprintf(" a los %.1f s",d)} END{print v}')
  case "$e$v" in "abierta=false horas=1 "|"abierta=false horas=0 salió a los "*) echo "BIEN  | $1 | $e$v";; *) echo "FALLA | $1 | $e$v";; esac | tee -a "$R"; }
# el mapa propio mide lo mismo que la ventana de Waze o Maps (se perdona 1 px de redondeo)
tarjeta() { adb logcat -d -s StradaVentana:I | tr -d '\r' | grep 'estado quiere' | tail -1 | python3 -c '
import re,sys
t=sys.stdin.read(); q=[[int(x) for x in re.findall(r"\d+",m)] for m in re.findall(r"(?:mapa|hueco)=(\[\S+)",t)]
ok=len(q)==2 and len(q[0])==4 and all(abs(a-b)<=1 for a,b in zip(*q))
print(("BIEN " if ok else "FALLA")+" | '"$1"' | mapa y ventana: "+str(q))' | tee -a "$R"; }
# lo que se lee en la pantalla. pagina: qué se comprueba, qué debe verse (separado por |) y qué no
ui() { adb shell rm -f /data/local/tmp/ui.xml; adb shell uiautomator dump /data/local/tmp/ui.xml >/dev/null 2>&1; adb exec-out cat /data/local/tmp/ui.xml 2>/dev/null; }
pagina() { ui | { python3 -c '
import re,sys
t=re.findall(r" text=\"([^\"]+)\"",sys.stdin.read()); si,no=[[x for x in a.split("|") if x] for a in (sys.argv+[""])[2:4]]
mal=["falta «%s»"%x for x in si if not any(x in y for y in t)]+["sobra «%s»"%x for x in no if any(x in y for y in t)]
print(("FALLA" if mal else "BIEN ")+" | "+sys.argv[1]+" | "+(", ".join(mal) if mal else "se ve "+", ".join(si)))' "$@" || echo "FALLA | $1 | la comprobación misma se dañó"; } | tee -a "$R"; }
# toca el renglón que dice exactamente eso
texto() { local c; c=$(ui | python3 -c '
import re,sys
for n in re.findall(r"<node [^>]+>",sys.stdin.read()):
    b=re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"",n)
    if " text=\"%s\""%sys.argv[1] in n and b:
        x,y,z,w=map(int,b.groups()); print((x+z)//2,(y+w)//2); break' "$1"); [ -n "$c" ] && toca $c "${2:-3}" || echo "FALLA | no se encontró «$1» para tocarlo" | tee -a "$R"; }
vivo() { adb shell pidof $P >/dev/null && echo "BIEN  | sigue abierta: $1" >> "$R" || echo "FALLA | SE CERRÓ: $1" | tee -a "$R"; }

espera; adb root; sleep 4; adb wait-for-device
adb shell setprop persist.sys.locale es-CO; adb shell setprop persist.sys.timezone America/Bogota
adb shell setprop qemu.hw.mainkeys 1; adb shell setprop persist.sys.language es
# la densidad de fábrica: con «wm density» sola, Android sigue calculando la altura de su barra con la de antes
adb shell setprop qemu.sf.lcd_density 240
adb shell stop; sleep 2; adb shell setprop sys.boot_completed 0; adb shell start; espera
adb shell setprop qemu.hw.mainkeys 1
adb shell wm size 1920x720; adb shell wm density 240; sleep 2
# después de reiniciar Android: lo que se cambia justo antes se pierde
# la barra de estado de la TS10S mide 39 dp (59 px)
for m in status_bar_height status_bar_height_portrait status_bar_height_landscape; do
  adb shell cmd overlay fabricate --target android --name $m android:dimen/$m 0x05 0x2701 && adb shell cmd overlay enable --user 0 com.android.shell:$m
done
adb shell settings put global enable_freeform_support 1; adb shell settings put global force_resizable_activities 1
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell pkill -f com.android.systemui; sleep 10   # que la barra tome su altura
echo "pantalla: $(adb shell dumpsys window displays | tr -d '\r' | grep -oE 'cur=[0-9x]+ app=[0-9x]+' | head -1) · barra: $(adb shell cmd overlay lookup android android:dimen/status_bar_height | tail -1) · franja: $(adb shell dumpsys window | tr -d '\r' | grep -m1 -oE 'type=ITYPE_STATUS_BAR frame=[^ ]+') · ventanas libres: $(adb shell settings get global enable_freeform_support)" | tee -a "$R"
adb shell dumpsys window displays | grep -q 'cur=1920x720' || { echo "FALLA | la pantalla no quedó en 1920x720" | tee -a "$R"; exit 1; }
adb shell dumpsys window | grep -q 'ITYPE_STATUS_BAR frame=\[0,0\]\[1920,59\]' && echo 'BIEN  | la barra mide 59 px, como en el carro' >> "$R" || echo 'FALLA | la barra no mide 59 px: el clima y el mapa no se pueden juzgar' >> "$R"
for f in "$APPS"/*.apk; do echo "$(basename $f): $(adb install -r -g $f | tail -1)"; done
adb install -r -g "$APK" | tail -1
adb shell appops set $P SYSTEM_ALERT_WINDOW allow
adb shell cmd notification allow_listener $P/com.stradaos.launcher.MediaListener
adb shell settings put system MCUID 558
adb shell cmd package set-home-activity $A >/dev/null
printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><boolean name="setup_done" value="true"/><boolean name="cover_online" value="true"/><string name="premium_theme">aauto</string><string name="map_home">com.waze</string><string name="theme">dark</string><string name="lang">es</string><int name="cx5_fuel" value="1"/></map>\n' > $PROPIA/launcher.xml
# vencimientos y un viaje a medias, para la tarjeta del carro (nombres largos y uno por vencer, inventados)
python3 - "$PROPIA/launcher.xml" <<'PY'
import sys,time,json
from xml.sax.saxutils import escape
now=int(time.time()*1000); d=86400000
m=[{"t":"insurance","km":0,"mo":12,"ld":now-20*d},{"t":"inspection","km":0,"mo":12,"ld":now-295*d},{"t":"x","n":"Seguro todo riesgo del carro","km":0,"mo":12,"ld":now-340*d}]
x='<string name="maint">'+escape(json.dumps(m))+'</string><boolean name="oil_on" value="true"/><float name="odo_base_km" value="50000"/><float name="oil_last_km" value="43500"/><float name="oil_interval_km" value="10000"/>'
x+='<float name="car_trip_m" value="12400"/><long name="car_trip_ms" value="1500000"/><long name="car_trip_at" value="%d"/>'%now
s=open(sys.argv[1]).read(); open(sys.argv[1],'w').write(s.replace('</map>',x+'</map>'))
PY
adb push $PROPIA/launcher.xml /data/local/tmp/launcher.xml >/dev/null; adb shell chmod 644 /data/local/tmp/launcher.xml
adb shell run-as $P sh -c "'mkdir -p shared_prefs; cp /data/local/tmp/launcher.xml shared_prefs/launcher.xml'"
echo "-74.08 4.65" > $PROPIA/lugar
( while true; do adb emu geo fix $(cat $PROPIA/lugar) >/dev/null 2>&1; sleep 3; done ) & GEO=$!
adb logcat -v time -s StradaVentana:I StradaMusica:I TwSource:V TwRadio:V RadioLogo:V Cx5Car:V TWSIM:I AndroidRuntime:E > "$OUT/registro.txt" & LOG=$!

adb shell am start -n com.google.android.apps.youtube.music/falso.A >/dev/null; sleep 2
adb shell am start -n com.tw.bt/falso.A >/dev/null; sleep 2
adb shell am start -n $A >/dev/null; sleep 14
sim fuente 8 2
hook ventana:info 3
adb logcat -d -s StradaVentana:I | grep -q 'estado .*abierta=true' && echo 'BIEN  | el mapa simulado abrió en su ventana' >> "$R" || echo 'FALLA | el mapa simulado no abrió en su ventana' >> "$R"
for MODO in oscuro claro; do
  hook tema:$MODO 7; barra
  foto $MODO-inicio; ve "Rikarena|LiSA|larguísimo.* suena" "$MODO: canción del celular"
  toca 1608 468; ve "pausa" "$MODO: pausa del celular"; toca 1608 468; ve "suena" "$MODO: reanuda el celular"
  toca 1812 475; toca 1812 475; foto $MODO-titulo-largo; toca 1812 475
  toca 1433 94 6; foto $MODO-radio; ve "FM.*twr / Radio.*suena" "$MODO: la tarjeta es de la radio"
  # favoritas: en oscuro se guardan las cinco; en claro ya están
  [ $MODO = oscuro ] && toca 1867 95 1
  for i in 1 2 3 4 5; do
    toca 1812 475 8; [ $MODO = oscuro ] && [ $i -lt 5 ] && toca 1867 95 1; foto $MODO-emisora-$i 0
    pista | grep -q '102.9 FM' && ve 'Tropicana' "$MODO: Tropicana con su nombre completo"
  done
  O=$(adb shell cat /sdcard/Android/data/$P/files/emisoras-oidas.txt 2>/dev/null | tr -d '\r'); echo "$O" | grep -q 'CARACOL' && echo "BIEN  | $MODO: anota lo que mandan las emisoras | $(echo "$O" | tr '\t\n' ' ;' | cut -c1-140)" | tee -a "$R" || echo "FALLA | $MODO: no anotó las emisoras | $O" | tee -a "$R"
  # Ecualizador: la unidad simulada empieza como la de verdad, en Rock y un paso adelante. «eq» compara lo que dice la página;
  # «ordenes», todo lo que salió hacia el ecualizador sin contar las preguntas (255)
  eq() { local e; e=$(adb logcat -d -s TwEq:I | tr -d '\r' | grep 'en pantalla: ' | tail -1 | sed 's/.*en pantalla: //'); [ "$e" = "$1" ] && echo "BIEN  | $MODO: $2 | $e" || echo "FALLA | $MODO: $2 | $e (se esperaba $1)"; }
  ordenes() { local e; e=$(adb logcat -d -s TWSIM:V | tr -d '\r' | grep -o 'orden 0x101 .*' | grep -v '0x101 255 0' | sed 's/orden 0x101 //' | tr '\n' ';'); [ "$e" = "$1" ] && echo "BIEN  | $MODO: $2 | órdenes: ${e:-ninguna}" || echo "FALLA | $MODO: $2 | órdenes: $e (se esperaba ${1:-ninguna})"; }
  hook video-vel:0 2; sim eqperfil 10; adb logcat -c; hook ajustes:13 5; foto $MODO-ecualizador 0
  { eq 'Rock|Centrado|Delante 1|' "el ecualizador sale como lo dice la unidad"; ordenes '' "abrir la página no manda nada"; } | tee -a "$R"
  adb logcat -d -s TWSIM:V | grep -q 'orden 0x101 255 0' && echo "BIEN  | $MODO: la página sí preguntó cómo está" >> "$R" || echo "FALLA | $MODO: la página no preguntó cómo está" >> "$R"
  pagina "$MODO: perfiles y aviso" "Ecualizador|Plano|Metal|Suena: Rock|StradaAuto" "Personalizado"
  texto Plano 3; foto $MODO-ecualizador-plano 0; { eq 'Plano|Centrado|Delante 1|' "cambia a Plano y la unidad lo confirma"; ordenes '0 6;' "un toque, una orden"; } | tee -a "$R"
  sim eqmudo 1; adb logcat -c; texto Rock 0; foto $MODO-ecualizador-mudo 3; { eq 'Plano|Centrado|Delante 1|La pantalla no lo confirmó' "avisa si la unidad no lo confirma"; ordenes '0 10;' "no insiste con la orden"; } | tee -a "$R"
  sim eqmudo 0; texto Rock 3; eq 'Rock|Centrado|Delante 1|' "vuelve a Rock" | tee -a "$R"
  # el balance queda más abajo
  adb logcat -c; adb shell input swipe 1100 600 1100 250 600; sleep 2; texto Derecha 3; { eq 'Rock|Derecha 1|Delante 1|' "balance: un paso a la derecha"; ordenes '43 10;' "un paso, una orden"; } | tee -a "$R"; foto $MODO-balance 0
  texto Izquierda 3; eq 'Rock|Centrado|Delante 1|' "balance: un paso de vuelta" | tee -a "$R"
  texto Detrás 3; eq 'Rock|Centrado|Centrado|' "balance: un paso atrás" | tee -a "$R"
  adb logcat -c; texto Centrar 3; ordenes '' "ya centrado no manda nada" | tee -a "$R"; texto Delante 3; ordenes '42 8;' "balance: un paso adelante" | tee -a "$R"
  # andando, y sin saber la velocidad, no se cambia
  for v in 30 nan; do hook video-vel:$v 2; hook ajustes:13 4; adb logcat -c; texto Plano 3; ordenes '' "velocidad $v: no manda nada" | tee -a "$R"; done
  # el perfil hecho en la app de fábrica: se avisa antes de dejarlo
  hook video-vel:0 2; sim eqperfil 1; adb logcat -c; hook ajustes:13 4; eq 'Personalizado|Centrado|Delante 1|Curva aproximada' "perfil propio de fábrica" | tee -a "$R"
  texto Rock 2; foto $MODO-ecualizador-propio 0; pagina "$MODO: avisa antes de dejar el perfil propio" "¿Salir de «Personalizado»?|no puede volver a ponerlo" ""; ordenes '' "sin aceptar no manda nada" | tee -a "$R"
  texto Cancelar 2; ordenes '' "cancelar no manda nada" | tee -a "$R"; texto Rock 2; texto Cambiar 3; { eq 'Rock|Centrado|Delante 1|' "al aceptar, cambia"; ordenes '0 10;' "y manda una sola orden"; } | tee -a "$R"
  adb logcat -d -s TWSIM:V | grep -q 'ORDEN PELIGROSA' && echo "FALLA | $MODO: salió una orden peligrosa al ecualizador" | tee -a "$R"
  # con la letra más grande no se corta ningún nombre (se mira en la captura)
  hook diseno:letra-3 6; hook ajustes:13 4; foto $MODO-ecualizador-letra 0; adb shell input swipe 1100 600 1100 250 600; foto $MODO-balance-letra 2; hook diseno:letra-1 6
  hook ajustes:0 2; hook video-vel:x 2
  # Sonido: el Bose muestra lo que contesta el carro, y lo dice cuando no contesta
  bose() { local e; e=$(adb logcat -d -s Cx5Car:I | tr -d '\r' | grep "Bose en pantalla, $1" | tail -1 | sed 's/.*: //'); [ "$e" = "$2" ] && echo "BIEN  | $3 | $1: $e" || echo "FALLA | $3 | $1: $e (se esperaba $2)"; }
  adb logcat -c; hook ajustes:13 5; adb shell input swipe 1100 600 1100 100 400; adb shell input swipe 1100 600 1100 100 400; foto $MODO-sonido 2; { bose CenterPoint Encendido "$MODO: el Bose sale como lo dice el carro"; bose AudioPilot Encendido "$MODO: el Bose sale como lo dice el carro"; } | tee -a "$R"
  texto CenterPoint 3; foto $MODO-sonido-centerpoint 0; { bose CenterPoint Apagado "$MODO: apaga CenterPoint"; bose AudioPilot Encendido "$MODO: sin tocar AudioPilot"; } | tee -a "$R"
  sim mudo 1; texto CenterPoint 5; foto $MODO-sonido-mudo 0; bose CenterPoint 'El carro no lo confirmó' "$MODO: avisa si el carro no contesta" | tee -a "$R"
  sim mudo 0; texto CenterPoint 4; bose CenterPoint Encendido "$MODO: vuelve a encender CenterPoint" | tee -a "$R"; hook ajustes:0 3
  # Ajustes del carro: «Bloqueo al alejarse» (0,3) se enciende, se apaga y, si el carro no contesta, lo dice y no cambia; andando no se puede
  opc() { local e; adb logcat -c; hook carro-ver:$1 2; e=$(adb logcat -d -s Cx5Car:I | tr -d '\r' | grep 'opción en pantalla' | tail -1 | sed 's/.*pantalla: //'); [ "$e" = "$2" ] && echo "BIEN  | $MODO: $3 | $e" || echo "FALLA | $MODO: $3 | $e (se esperaba $2)"; }
  hook video-vel:0 2; hook ajustes:14 5; foto $MODO-carro 0; opc 0,3 'Encendido|null' "el carro dice cómo está" | tee -a "$R"
  hook carro:0,3,0 4; opc 0,3 'Apagado|null' "cambia una opción y el carro la confirma" | tee -a "$R"
  sim mudo 1; hook carro:0,3,1 1; opc 0,3 'Apagado|Esperando al carro…' "no la da por hecha" | tee -a "$R"; sleep 3; foto $MODO-carro-mudo 0; opc 0,3 'Apagado|El carro no lo confirmó' "avisa si el carro no contesta" | tee -a "$R"
  # Comprobar el aviso que se dibujó, además del estado interno del carro.
  adb shell rm -f /data/local/tmp/cx5-aviso.xml
  adb shell uiautomator dump /data/local/tmp/cx5-aviso.xml >/dev/null
  adb exec-out cat /data/local/tmp/cx5-aviso.xml > "$OUT/$MODO-aviso.xml"
  if grep -q "Bloqueo al alejarse" "$OUT/$MODO-aviso.xml" && grep -q "El carro no lo confirmó" "$OUT/$MODO-aviso.xml"; then
    echo "BIEN  | $MODO: aviso de falta de confirmación visible" >> "$R"
  else
    echo "FALLA | $MODO: aviso ausente en la página del carro" >> "$R"
  fi
  sim mudo 0; hook carro:0,3,1 4; opc 0,3 'Encendido|null' "vuelve a encenderla" | tee -a "$R"
  hook video-vel:30 2; hook carro:0,3,0 4; opc 0,3 'Encendido|null' "andando no la cambia" | tee -a "$R"
  hook video-vel:nan 2; hook carro:0,3,0 4; opc 0,3 'Encendido|null' "sin saber la velocidad tampoco" | tee -a "$R"; hook video-vel:x 2
  hook ajustes:14 4; adb shell input swipe 1100 600 1100 100 400; foto $MODO-carro-2 2; adb shell input swipe 1100 600 1100 100 400; adb shell input swipe 1100 600 1100 100 400; foto $MODO-carro-3 2; hook ajustes:0 3
  toca 1491 303 4; ve '101.9 FM' "$MODO: la segunda favorita va a su dial"; foto $MODO-favorita 0
  # el volante: a la emisora que sigue en el dial y de vuelta
  A1=$(pista); sim tecla 19 5; A2=$(pista); sim tecla 21 5; A3=$(pista)
  [ -n "$A1" ] && [ "$A1" != "$A2" ] && [ "${A1%%FM*}" = "${A3%%FM*}" ] && echo "BIEN  | $MODO: el volante busca la emisora que sigue | ${A1%%FM*} → ${A2%%FM*} → ${A3%%FM*}" | tee -a "$R" || echo "FALLA | $MODO: el volante | $A1 → $A2 → $A3" | tee -a "$R"
  toca 1763 95 4; ve '810 AM' "$MODO: cambia a AM"; foto $MODO-am 0
  toca 1375 303 5; ve '100.9 FM' "$MODO: de AM a una favorita de FM"
  [ $MODO = claro ] && { toca 1867 95 2; foto $MODO-quitada 0; toca 1867 95 1; }
  toca 1608 468; ve "twr / Radio · pausa" "$MODO: radio en pausa"; toca 1608 468; ve "twr / Radio · suena" "$MODO: radio reanudada"
  adb shell am start -n com.navimods.radio/falso.A >/dev/null; sleep 3; adb shell input keyevent HOME; sleep 6
  foto $MODO-con-navradio; ve "FM.*twr / Radio" "$MODO: con NavRadio+ sigue siendo la emisora"
  toca 1812 475 7; ve "FM.*twr / Radio" "$MODO: siguiente con NavRadio+"
  adb shell am force-stop com.navimods.radio
  # una emisora que no manda su nombre: el logo sale por el dial y el lugar (Blu Radio Bogotá)
  sim dial 8990 16; foto $MODO-sin-nombre 0; ve '89.9 FM.*carátula sí' "$MODO: logo sin nombre, por dial y ubicación"
  sim dial 10390 6; foto $MODO-la-x 0; ve '103.9 FM.*La X.*carátula sí' "$MODO: nombre y logo de Bogotá solo con el dial"
  if [ $MODO = oscuro ]; then
    # todas las de Bogotá, para mirar logos y colores; y las de Zipaquirá estando allá (la app mira dónde está cada minuto)
    for d in 8890 8990 9040 9090 9190 9240 9290 9340 9390 9490 9590 9690 9740 9790 9850 9910 9990 10040 10090 10190 10290 10390 10440 10490 10540 10590 10690 10790; do sim dial $d 2; foto logo-$d 0; done
    ve '107.9 FM.*Minuto de Dios.*carátula sí' "la lista de Bogotá pone nombre y logo"
    echo "-74.00 5.02" > $PROPIA/lugar; sleep 66
    for d in 10740 9630 10340 10640 9950 8830; do sim dial $d 2; foto zipa-$d 0; done; sim dial 10740 2; ve '107.4 FM.*Catedral.*carátula sí' "en Zipaquirá, 107.4 es Catedral Stereo"
    echo "-74.22 4.58" > $PROPIA/lugar; sleep 66; sim dial 9000 2; sim dial 10740 2; ve '107.4 FM.*Radio Rumbo' "en Soacha, 107.4 es Radio Rumbo"
    echo "-74.08 4.65" > $PROPIA/lugar
  fi
  # la tercera fuente: una app de la pantalla
  adb shell am broadcast -a falso.app --ei suena 1 >/dev/null; sleep 4; foto $MODO-app 0; ve 'Vale la Pena.*suena' "$MODO: la app de la pantalla en la tarjeta"
  adb logcat -c; toca 1433 94 4; adb logcat -d -s TWSIM:I | grep -q 'app de música: pausa' && echo "BIEN  | $MODO: al pasar a la radio se pausa la app" >> "$R" || echo "FALLA | $MODO: la app siguió sonando debajo de la radio" >> "$R"
  ve 'twr / Radio.*suena' "$MODO: de la app a la radio"
  # un aviso de la app con la radio ya puesta: la tarjeta no se puede quedar en la app en pausa (falló una vez, 29 dic. 2026)
  adb shell am broadcast -a falso.app --ei tarde 1 >/dev/null; sleep 2; adb shell am broadcast -a falso.app --ei tarde 0 >/dev/null; sleep 3; ve 'twr / Radio.*suena' "$MODO: tras un aviso de la app, vuelve la radio"
  # StradaOS 2.60 deja fijar una app en la tarjeta: en Topway no puede ganarle a la fuente que se escogió
  hook fuente:com.google.android.apps.youtube.music 6; ve 'twr / Radio.*suena' "$MODO: con una app fijada, la radio escogida se queda"
  toca 1359 94 6; ve 'Te Voy hacer Falta.*Bluetooth' "$MODO: con una app fijada, el celular escogido se queda"; hook fuente: 4; toca 1433 94 5
  toca 1507 94 4; ve 'Vale la Pena.*suena' "$MODO: de la radio a la app con el selector"; foto $MODO-app-otra-vez 0
  # cerrada del todo: el botón sigue ahí, la abre, la hace sonar y vuelve a Strada
  toca 1358 94 4; adb shell am force-stop com.google.android.apps.youtube.music; sleep 4; foto $MODO-app-cerrada 0
  # se mira antes que nada: «ve» trae a Strada al frente y taparía la falla. Arriba puede estar Waze, que es su ventana
  toca 1507 94 9; adb exec-out screencap -p > /dev/null; T=$(adb shell dumpsys activity activities | tr -d '\r' | grep -m1 -E 'ResumedActivity[:=]')
  foto $MODO-app-arranca 0
  adb logcat -d -s TWSIM:I | grep -q 'app de música: suena' && ! echo "$T" | grep -q youtube && [ -n "$T" ] && echo "BIEN  | $MODO: vuelve a Strada después de arrancar la app" | tee -a "$R" || echo "FALLA | $MODO: no volvió a Strada: $T" | tee -a "$R"
  ve 'Vale la Pena.*suena' "$MODO: la app cerrada arranca desde el selector"
  toca 1358 94 5; foto $MODO-vuelve-bt; ve "Bluetooth" "$MODO: vuelve la canción del celular"
  sim puertas 128; foto $MODO-puerta; sim puertas 0
  toca $STRADA 3; foto $MODO-boton-strada 0
  adb shell uiautomator dump /data/local/tmp/ui.xml >/dev/null 2>&1; adb shell cat /data/local/tmp/ui.xml | grep -q 'Volver al inicio' && echo "BIEN  | $MODO: el botón Strada abre los ajustes de Strada" >> "$R" || echo "FALLA | $MODO: el botón Strada no abrió sus ajustes" >> "$R"
  adb shell input keyevent BACK; sleep 3
  adb logcat -b all -c; toca $ANDROID 3; sleep 2
  # a veces este toque no abre nada y no se sabe por qué: si pasa, queda todo guardado
  arriba | grep -q settings || { adb logcat -b all -d > "$OUT/boton-android-$MODO.txt"; { adb shell dumpsys window windows; adb shell dumpsys activity activities; adb shell dumpsys input; } > "$OUT/boton-android-$MODO-estado.txt"; }
  foto $MODO-boton-android 0
  arriba | grep -q settings && echo "BIEN  | $MODO: el botón Android abre los ajustes de Android" >> "$R" || echo "FALLA | $MODO: el botón Android abrió $(arriba)" >> "$R"
  # al volver de otra app: las fotos son del momento en que la hora propia se encimaba con el botón Atrás; ya quieto, queda una sola
  adb logcat -c; adb shell input keyevent HOME; for i in 1 2 3 4; do foto $MODO-volviendo-$i 0; done; sleep 4
  # con el mapa en su ventana, la barra de Android se queda: la hora propia no puede asomar ni un instante
  adb logcat -d -s StradaVentana:I | tr -d '\r' > /tmp/vuelta.txt; if ! grep -q 'abrir com.waze' /tmp/vuelta.txt; then echo "FALLA | $MODO: al volver no se vio abrir el mapa, y la hora no se puede juzgar" | tee -a "$R"
  elif grep -q 'hora propia: se muestra' /tmp/vuelta.txt; then echo "FALLA | $MODO: la hora propia asomó al volver de otra app" | tee -a "$R"; else echo "BIEN  | $MODO: la hora propia no asoma al volver de otra app" | tee -a "$R"; fi
  adb logcat -c; hook ventana:info 3; adb logcat -d -s StradaVentana:I | tr -d '\r' > /tmp/vuelta.txt; H=$(grep -oE 'horas=[0-9]' /tmp/vuelta.txt | tail -1)
  if grep -q 'abrir com.waze' /tmp/vuelta.txt && ! grep -q 'hora propia: se muestra' /tmp/vuelta.txt; then echo "BIEN  | $MODO: la hora propia no asoma al reabrir la ventana del mapa" | tee -a "$R"; else echo "FALLA | $MODO: al reabrir la ventana del mapa asomó la hora propia, o no se vio abrir" | tee -a "$R"; fi
  [ "$H" = horas=1 ] && echo "BIEN  | $MODO: una sola hora al volver de otra app" | tee -a "$R" || echo "FALLA | $MODO: al volver de otra app, $H" | tee -a "$R"
  for i in 1 2 3 4 5; do toca $STRADA 3; adb shell input keyevent BACK; sleep 2; done; foto $MODO-tras-ajustes; vivo "$MODO: Ajustes 5 veces"
  for p in 1 2 3 4 5 6 7 8 9 11 12 15; do hook ajustes:$p 3; foto $MODO-ajustes-$p 0; done
  hook ajustes:9 3; pagina "$MODO: Sistema llama a la app por su nombre" "Launcher predeterminado|Abrir StradaAuto al encender" "StradaOS ✓|Abrir StradaOS"
  # las páginas del carro están dentro de «Tu vehículo»: se abren desde su fila y Atrás o «‹ Tu vehículo» vuelven allá
  FILAS="Estado y consumo|Revisión con escáner|Puertas, freno de mano, cinturones y luces"; VOLVER="‹  Tu vehículo"
  hook ajustes:1 4; foto $MODO-vehiculo 0; pagina "$MODO: «Tu vehículo» trae las tres páginas del carro" "$FILAS|Ajustes del carro|Sonido" "Mi CX-5|‹"
  pagina "$MODO: reconoce el CX-5 por su caja" "Vehículo|Automático|Se reconoció solo: Mazda CX-5" "No se reconoció"
  texto "Estado y consumo"; foto $MODO-vehiculo-estado 0; pagina "$MODO: Estado y consumo" "$VOLVER|Consumo promedio|Unidad de consumo" "Escáner OBD-II|Monitor del motor|Probar la voz"
  adb shell input keyevent BACK; sleep 3; foto $MODO-vehiculo-atras 0; pagina "$MODO: Atrás vuelve a «Tu vehículo»" "$FILAS" "‹"
  texto "Revisión con escáner"; foto $MODO-vehiculo-escaner 0; pagina "$MODO: Revisión con escáner" "$VOLVER|Fallas de todo el carro|Presión de llantas" "Escáner OBD-II|Monitor del motor|Unidad de consumo"
  texto "$VOLVER"; pagina "$MODO: «‹ Tu vehículo» vuelve" "$FILAS" "‹"
  texto "Puertas, freno de mano, cinturones y luces"; foto $MODO-vehiculo-voz 0; pagina "$MODO: Alertas con sonido" "Dejar que suenen|Puerta o baúl abierto|Freno de mano puesto|La voz de navegación se maneja en Mapa y clima" "‹|Voz de navegación|Unidad de consumo"
  ui | python3 -c 'import re,sys; d=re.findall(r"content-desc=\"([^\"]+: (?:encendido|apagado))\"",sys.stdin.read()); print(("BIEN " if len(d)>4 and not [x for x in d if x.endswith("encendido")] else "FALLA")+" | '"$MODO"': las alertas con sonido vienen apagadas | "+str(d))' | tee -a "$R"
  adb shell input keyevent BACK; sleep 3; pagina "$MODO: de los avisos también se vuelve" "$FILAS" "‹"
  hook ajustes:12 4; pagina "$MODO: el gancho 12 abre Estado y consumo" "$VOLVER|Consumo promedio" "Escáner OBD-II"
  hook fallas 4; pagina "$MODO: el gancho de fallas abre la revisión" "$VOLVER|Fallas de todo el carro" "Escáner OBD-II"
  hook ajustes:0 3; toca 1607 630 3; foto $MODO-tarjeta-carro 0; pagina "$MODO: la tarjeta del inicio abre Estado y consumo" "$VOLVER|Consumo promedio" "Escáner OBD-II"
  hook ajustes:0 3; adb logcat -c; hook cajon 4; foto $MODO-cajon
  # el título y los botones empiezan debajo de los 59 px de la barra de Android; lo dice la app: con la canción moviéndose detrás, uiautomator no ve el cajón
  C=$(adb logcat -d -s StradaVentana:I | tr -d '\r' | grep -oE 'cajon=[0-9]+/[0-9]+' | tail -1); Y=${C#cajon=}
  if [ -n "$C" ] && [ "${Y%/*}" -ge 59 ] && [ "${Y#*/}" -ge 59 ]; then echo "BIEN  | $MODO: el cajón no queda debajo de la barra | $C" | tee -a "$R"
  else echo "FALLA | $MODO: el cajón no queda debajo de la barra | ${C:-no se vio el cajón}" | tee -a "$R"; fi
  adb shell input keyevent BACK; sleep 2
  hora "$MODO: una sola hora con el mapa propio"; tarjeta "$MODO: el mapa propio mide lo mismo que la app del mapa"; foto $MODO-mapa-propio; hook ventana:cambiar 6
  vivo "$MODO: final"
done
# la barra con más botones (el del mapa se suma solo): de una app, de nombre largo y con nombre propio; con 8 se desliza
B=fn:radio,fn:bt,app:com.google.android.apps.youtube.music/falso.A
hook barra:$B 6; hook tema:claro 7; foto barra-4-claro; hook tema:oscuro 7; foto barra-4
hook barra:$B,fn:cam 6; foto barra-5
hook barra:$B,fn:aa,fn:files=Documentos 6; foto barra-6
hook barra:$B,fn:aa,fn:files=Documentos,fn:web,fn:nav_work 6; foto barra-8
# el otro estilo de la tarjeta de música, en claro y oscuro, con el celular y con la radio; y que al salir y volver siga viva
hook barra:$B 6
for MODO in claro oscuro; do
  hook tema:$MODO 7; hook estilo-musica:1 7; toca 1359 94 6; foto estilo1-$MODO-celular 0; ve "suena" "estilo 1, $MODO: la música del celular"
  toca 1433 94 6; foto estilo1-$MODO-radio 0; ve "FM.*twr / Radio" "estilo 1, $MODO: la radio"
  adb shell am start -a android.settings.SETTINGS >/dev/null 2>&1; sleep 4; adb shell input keyevent HOME; sleep 5; foto estilo1-$MODO-volver 0; ve "FM.*twr / Radio" "estilo 1, $MODO: sigue al volver"
done
hook barra:$B,fn:aa,fn:files=Documentos,fn:web,fn:nav_work 6   # otra vez la de 8, para la foto sin nombres
hook estilo-musica:0 7; toca 1359 94 6; foto estilo0-de-vuelta 0; ve "suena" "de vuelta al estilo de siempre"; vivo "cambio de estilo de la música"
hook diseno:sinnombres 6; foto barra-sin-nombres; vivo "barra con más botones"
# el escáner que repite lo último que dijo (CX-5 con el motor apagado, 29 dic. 2026): no puede verse como dato en vivo
panel() { local e; e=$(adb logcat -d -s StradaOBD:I | tr -d '\r' | grep -o 'panel: .*' | tail -1); echo "$e" | grep -qE "$1" && echo "BIEN  | $2 | $e" || echo "FALLA | $2 | $e (se esperaba $1)"; }
adb logcat -c; hook obd-demo 25; hook obd-panel 4; panel 'En vivo.*rpm [0-9]' "con datos que cambian, en vivo" | tee -a "$R"
hook obd-repite:1 50; foto escaner-repite 0; panel 'Motor apagado o escáner sin datos nuevos.*rpm —' "el escáner repite: lo dice y no lo muestra en vivo" | tee -a "$R"
adb logcat -d -s StradaOBD:I | grep -q 'repite lo mismo.*0C=' && echo "BIEN  | anota las respuestas repetidas" | tee -a "$R" || echo "FALLA | no anotó las respuestas repetidas" | tee -a "$R"
hook obd-repite:0 15; foto escaner-vuelve 0; panel 'En vivo' "el escáner vuelve solo" | tee -a "$R"
adb shell input keyevent BACK; sleep 2; hook obd-off 3
# com.tw.bt dice «pausa» con la música sonando (carro, 29 dic. 2026). 1: el tiempo sigue llegando. 2: tampoco llega, como tras un dictado
miente() { adb shell am broadcast -a falso.tecla --ei miente $1 --ei audio ${2:-1} >/dev/null; sleep "${3:-3}"; }
sim fuente 8 3; miente 0 1 3; ve "suena" "la canción del celular, sonando"
ve "suena.*tiempo \[[0-9]+:[0-9]+\]" "con el tiempo sabido, dice por dónde va"; miente 1 1 8; for i in 1 2 3; do ve "suena" "la sesión dice pausa y el tiempo avanza ($i)"; done; foto musica-miente 0
miente 2 0 6; ve "pausa" "sin tiempo y sin audio, en pausa"; miente 2 1 8; ve "pausa" "un sonido corto no la da por sonando"
sleep 20; ve "suena" "sin tiempo, pero el audio sigue"; foto musica-miente-sin-tiempo 0; ve "suena.*tiempo \[\]" "sin saber por dónde va, no muestra tiempos"; miente 2 0 18; ve "pausa" "el audio se calló"
adb shell am broadcast -a com.unisound.intent.action.SEND_CALL_INFO --ei state 2 >/dev/null; miente 2 1 32; ve "pausa" "en una llamada no se da por sonando"
miente 0 1 5; ve "suena" "vuelve lo normal"
# >>> Android Auto o CarPlay por ZLINK: com.tw.bt no cuenta la canción hasta que se la piden (en el carro tardó 50 s, 31 dic. 2026)
zlink() { adb shell am broadcast -a com.zjinnova.zlink --es status $1 --es phoneMode auto_wireless >/dev/null; sleep "${2:-3}"; }
muda() { adb shell am broadcast -a falso.tecla --ei muda $1 --ei audio ${2:-1} >/dev/null; sleep "${3:-3}"; }
pedidos() { local n; sleep $1; n=$(adb logcat -d -s TWSIM:I | grep -c 'le piden la canción'); [ $n -ge 1 ] && [ $n -le $2 ] && echo "BIEN  | $3 | $n" >> "$R" || echo "FALLA | $3 | $n (de 1 a $2)" | tee -a "$R"; }
sim fuente 8 3; zlink DISCONNECT 12; muda 99 1 12; ve '«null»' "sin canción y sin ZLINK no se inventa nada"
sleep 11; adb logcat -c; zlink MAIN_AUDIO_START 0; pedidos 14 3 "a com.tw.bt se le pide la canción hasta tres veces, no sin parar"; ve 'Música del celular.*suena' "suena por ZLINK y no se sabe qué canción"; foto zlink-sin-cancion 0
adb shell am broadcast -a falso.tecla --ei audio 0 >/dev/null; sleep 18; ve 'Música del celular.*pausa' "se calló: queda en pausa"; zlink DISCONNECT 6; ve '«null».*pausa' "se desconectó ZLINK: no queda nada pegado"; foto zlink-desconectado 0
zlink CONNECTED 12; muda 0 1 8; adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 12; adb shell am start -n $A >/dev/null; sleep 5; ve 'Te Voy hacer Falta.*suena|Crossing Field.*suena|título larguísimo.*suena' "al volver al inicio, la canción sale en 5 s"
zlink DISCONNECT 5; ve 'Te Voy hacer Falta.*suena|Crossing Field.*suena|título larguísimo.*suena' "se va ZLINK y la canción sigue por Bluetooth"
# <<<
# lo que lee StradaCaller: el tema y la reversa, que se olvida al apagar la pantalla
tema() { local e; e=$(adb shell content query --uri content://$P.tema/$1 | tr -d '\r' | head -1); [ "$e" = "Row: 0 $2" ] && echo "BIEN  | $3 | $e" || echo "FALLA | $3 | $e (se esperaba $2)"; }
hook tema:claro 7; tema claro claro=1 "StradaCaller lee el tema claro" | tee -a "$R"; hook tema:oscuro 7; tema claro claro=0 "StradaCaller lee el tema oscuro" | tee -a "$R"
sim marcha 1 2; tema reversa 'sabida=1, reversa=1' "la reversa puesta se cuenta" | tee -a "$R"; sim marcha 0 2; tema reversa 'sabida=1, reversa=0' "la reversa quitada se cuenta" | tee -a "$R"
adb shell input keyevent 223; sleep 4; sim marcha 0 1; tema reversa 'sabida=0, reversa=0' "un aviso atrasado con la pantalla apagada no se cree" | tee -a "$R"; adb shell input keyevent 224; sleep 2; adb shell wm dismiss-keyguard; sleep 4; tema reversa 'sabida=0, reversa=0' "tras apagar la pantalla, la reversa no se sabe" | tee -a "$R"
adb shell content query --uri content://$P.tema/otra 2>&1 | grep -q 'Row:' && echo "FALLA | el tema entrega algo más" | tee -a "$R"
vivo "pantalla apagada y encendida"
# Una unidad sin caja CAN: no se reconoce el carro, no se le manda nada y solo se ve lo que hay. «al carro» lo anota la unidad simulada
reinicia() { adb shell am force-stop $P; sleep 1; [ -n "$1" ] && adb shell settings put system MCUID $1 || adb shell settings delete system MCUID >/dev/null; adb shell am start -n $A >/dev/null; sleep 14; }
cuadros() { local e; adb logcat -c; hook tarjeta-carro 2; e=$(adb logcat -d -s Cx5Car:I | tr -d '\r' | grep 'tarjeta en pantalla: ' | tail -1 | sed 's/.*en pantalla: //'); echo "$e" | grep -qE "$1" && ! echo "$e" | grep -qE 'vacío|Puertas|Luces' && echo "BIEN  | $2 | $e" || echo "FALLA | $2 | $e (se esperaba $1)"; }
escoge() { hook ajustes:1 4; texto "Vehículo" 2; texto "$1" 4; }
nada() { local e; e=$(tail -n +$DESDE "$OUT/registro.txt" | grep -c 'al carro'); [ "$e" = 0 ] && echo "BIEN  | $1 | nada" || echo "FALLA | $1 | $e envíos"; }
grep -q 'al carro 0x84' "$OUT/registro.txt" && echo "BIEN  | con la caja 558 sí se anotan las órdenes al carro" >> "$R" || echo "FALLA | la unidad simulada no anota las órdenes al carro" >> "$R"
hook barra:$B 6; reinicia; DESDE=$(($(wc -l < "$OUT/registro.txt")+1))
foto sin-caja-inicio 0; cuadros '^foto$' "sin caja: el inicio lleva la foto del carro, como en StradaOS" | tee -a "$R"
SOBRA="Revisión con escáner|Puertas, freno de mano|Ajustes del carro|Sonido|Se reconoció solo"
hook ajustes:1 4; foto sin-caja-vehiculo 0; pagina "sin caja: «Tu vehículo» solo trae lo que hay" "Vehículo|Automático|No se reconoció solo|Estado y consumo" "$SOBRA"
for p in 13 14; do hook ajustes:$p 4; pagina "sin caja: la página $p no se abre" "Estado y consumo" "$SOBRA|Bose|Bloqueo"; done
hook fallas 4; pagina "sin caja: no hay revisión de computadores" "Estado y consumo" "Fallas de todo el carro"
for C in "Renault Logan" "Mazda CX-5" "Otro"; do
  escoge "$C"; foto "sin-caja-${C// /-}" 0; pagina "a mano, $C: los menús siguen sin aparecer" "$C|No se reconoció solo|Estado y consumo" "$SOBRA"
  hook ajustes:12 4; foto "sin-caja-${C// /-}-estado" 0; pagina "a mano, $C: Estado y consumo sin datos del carro" "Consumo de este viaje|Unidad de consumo" "Consumo promedio|Puertas y baúl|Conexión con el carro"
  hook video-vel:0 2; hook carro:0,3,0 3; hook ajustes:0 3; sim puertas 128 2
  [ "$C" = Otro ] && Q='^foto$' || Q='Distancia del viaje: .*Tiempo de viaje: .*Velocidad promedio: .*Mantenimientos: [A-Z]'
  cuadros "$Q" "a mano, $C: la tarjeta del inicio sin huecos" | tee -a "$R"; foto "sin-caja-${C// /-}-inicio" 0; sim puertas 0; hook video-vel:x 1
  vivo "a mano, $C"
done
escoge "Renault Logan"; hook tema:claro 7; foto sin-caja-logan-claro 0; hook diseno:letra-3 6; foto sin-caja-logan-letra 0; cuadros 'Mantenimientos: [A-Z]' "Logan con la letra grande" | tee -a "$R"; hook diseno:letra-1 6
nada "sin la caja 558 no salió nada hacia el carro, ni escogiendo el CX-5 a mano" | tee -a "$R"
# otra vez el CX-5, con el Logan todavía escogido: manda la caja
DESDE=$(($(wc -l < "$OUT/registro.txt")+1)); reinicia 558; hook ajustes:1 4; foto de-vuelta-cx5 0; pagina "con la caja, el CX-5 vuelve completo" "$FILAS|Ajustes del carro|Sonido|Se reconoció solo: Mazda CX-5" "No se reconoció"
tail -n +$DESDE "$OUT/registro.txt" | grep -q 'al carro 0x83' && echo "BIEN  | con la caja vuelve a preguntarle al carro" >> "$R" || echo "FALLA | con la caja no le preguntó al carro" >> "$R"
escoge "Automático"; vivo "perfil del carro"
# el escáner quedó en el carro de al lado (VIN inventado de un Renault): se frena, se dice por qué y hay cómo volver
CONFLICTO="no coinciden|Este es mi carro"
hook vin:9FBXX00X0X0000001 5; hook ajustes:1 4; foto escaner-ajeno 0; pagina "el VIN dice otra marca: lo dice y ofrece volver" "$CONFLICTO" "Ajustes del carro|Revisión con escáner"
DESDE=$(($(wc -l < "$OUT/registro.txt")+1)); texto "Este es mi carro" 6; foto escaner-ajeno-vuelve 0; pagina "«Este es mi carro» devuelve los menús" "$FILAS|Ajustes del carro|Sonido|Se reconoció solo: Mazda CX-5" "$CONFLICTO"
tail -n +$DESDE "$OUT/registro.txt" | grep -q 'al carro 0x83' && echo "BIEN  | y le pregunta al carro enseguida" >> "$R" || echo "FALLA | al volver no le preguntó al carro" >> "$R"
hook ajustes:0 3
. "$(dirname "$0")/pestana.sh"
. "$(dirname "$0")/movil.sh"
. "$(dirname "$0")/movil-funciones.sh"
. "$(dirname "$0")/prestado.sh"
# Solo datos de demostración del emulador. Debe ser lo último porque cambia la configuración.
hook copia-prueba 7
adb shell "run-as $P cat files/fallos.txt" | grep 'PRUEBA copia:' | tail -1 > "$OUT/copia.txt"
if grep -q 'PRUEBA copia: ok=true' "$OUT/copia.txt"; then
  echo "BIEN  | copia: guardar y restaurar las preferencias" >> "$R"
else
  echo "FALLA | copia: no se verificó la restauración" >> "$R"
fi
[ "$(type -t copia_android)" = function ] && copia_android > "$OUT/copia-android.txt" 2>&1
kill -0 "$LOG" || echo "FALLA | se cortó el registro de cierres" >> "$R"
grep -A12 'AndroidRuntime.*FATAL EXCEPTION' "$OUT/registro.txt" > "$OUT/cierres.txt"; # uiautomator, con lo que se lee la pantalla, a veces se cae solo: Android lo anota sin «Process:», que sí llevan las apps. Queda en cierres.txt
python3 -c '
import re,sys
t=re.split(r"(?m)^(?=.*FATAL EXCEPTION)",open(sys.argv[1],encoding="utf8",errors="replace").read())
sys.exit(any("FATAL EXCEPTION" in b and not ("FATAL EXCEPTION: UiAutomation" in b and "Process:" not in b) for b in t))' "$OUT/cierres.txt" || echo "FALLA | hubo cierres" >> "$R"
kill $GEO $LOG; adb shell dumpsys window > "$OUT/ventanas.txt"
python3 "$(dirname "$0")/comprobaciones.py" "$R" > "$OUT/faltan.txt" || echo "FALLA | no se pudo revisar la lista de comprobaciones" >> "$R"; cat "$OUT/faltan.txt" >> "$R"
echo; cat "$R"; echo "bien $(grep -c '^BIEN' "$R") · fallas $(grep -c '^FALLA' "$R")"
# en rojo si algo falló o si no llegó a comprobar nada: antes salía en verde siempre
grep -q '^BIEN' "$R" && ! grep -q '^FALLA' "$R"
