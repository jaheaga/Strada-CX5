# StradaMobile: lo que pide el celular y lo que le cuenta la pantalla. Usa las funciones de movil.sh; todo es inventado.
dile() { : > $PROPIA/antes; wc -l < "$OUT/movil.txt" > $PROPIA/antes; echo "$1" >&7; sleep "${2:-3}"; }
oyo() { tail -n +$(($(cat $PROPIA/antes)+1)) "$OUT/movil.txt" | grep -qE "$1"; }
pidio() { adb logcat -d -s TWSIM:I | tr -d '\r' | grep -qF "destino $1"; }
sim puertas 0; empareja dos "Celular de prueba"; hook ajustes:0 4
# la reversa: sabida N = 0 nadie ha dicho nada
sabida() { adb shell content query --uri content://$P.tema/reversa | tr -d '\r' | grep -q "sabida=$1"; }
ORD=$(wc -l < "$OUT/registro.txt")
espera_por 'oye estado .*"puertas": \[\]' "$OUT/movil.txt" 15; mira $? "el celular recibe cómo está el carro"
# van todos los mantenimientos; en «pronto», con el mismo texto, solo los que la pantalla avisa (los datos inventados están en recorrido.sh)
python3 - "$OUT/movil.txt" <<'PY'
import json, re, sys
e = [l for l in open(sys.argv[1], encoding='utf8') if 'oye estado ' in l][-1]
v = json.loads(e[e.index('{', e.index('oye estado')):])
t, p = v['mantenimientos'], v['pronto']
print('mantenimientos', t, 'pronto', p)
sys.exit(not (len(t) == 4 and len(p) == 1 and p[0] in t and re.match(r'Seguro todo riesgo del carro: \d+ días$', p[0])))
PY
mira $? "de los mantenimientos, dice cuáles están pronto"
sim puertas 128 4; espera_por 'oye estado .*"puertas": \["conductor"\]' "$OUT/movil.txt" 8; mira $? "se abre una puerta y le llega"; sim puertas 0 3
espera_por 'oye musica .*"titulo"' "$OUT/movil.txt" 8; mira $? "le llega la canción"
adb logcat -c; dile 'destino {"lat":4.7,"lon":-74.1,"texto":"Sitio inventado","titulo":"Prueba"}' 5; foto movil-destino 0; pidio 'waze://?ll=4.700000,-74.100000&navigate=yes' && oyo 'oye listo'; mira $? "un destino se abre en Waze"
hook ventana:info 3; [ "$(adb logcat -d -s StradaVentana:I | tr -d '\r' | grep -oE 'abierta=[a-z]+' | tail -1)" = abierta=true ]; mira $? "y Waze sigue en su ventana"
adb logcat -c; dile 'destino {"texto":"Calle inventada 1 # 2-3"}' 5; pidio 'waze://?q=Calle%20inventada%201%20%23%202-3&navigate=yes'; mira $? "una dirección escrita también"
dile 'destino {"lat":400,"lon":2}'; oyo 'oye no .*sin lugar'; mira $? "uno sin lugar se rechaza"
adb logcat -c; sim marcha 1 2; dile 'destino {"lat":4.6,"lon":-74.2,"texto":"x"}' 4; ! pidio 'waze://?ll=4.600000'; mira $? "en reversa no se abre nada"; sim marcha 0 4; pidio 'waze://?ll=4.600000'; mira $? "y al quitarla, sí"
# Android rehace la pantalla mientras un destino espera: sigue en la nueva, y la de antes no se queda guardada
adb logcat -c; sim marcha 1 2; dile 'destino {"lat":4.61,"lon":-74.2,"texto":"x"}' 2; adb shell wm density 239; sleep 8; adb logcat -d -s StradaMovil:I | grep -q 'sigue en la pantalla nueva' && ! pidio 'waze://?ll=4.610000'; X=$?
sim marcha 0 4; [ $X = 0 ] && pidio 'waze://?ll=4.610000'; mira $? "se rehace la pantalla y el destino que esperaba se abre en la nueva"; adb shell wm density 240; sleep 6; espera_por 'oye estado' "$OUT/movil.txt" 5
vol() { adb shell cmd media_session volume --stream 3 --get 2>/dev/null | grep -oE 'volume is [0-9]+' | grep -oE '[0-9]+'; }
V=$(vol); dile 'volumen {"paso":-1}'; W=$(vol); [ -n "$V" ] && [ "$W" = $((V-1)) ]; mira $? "volumen: un paso menos"; dile 'volumen {"paso":1}'; dile 'volumen {"paso":50}'; oyo 'oye no .*ilegible' && [ "$(vol)" = "$V" ]; mira $? "volumen: solo de a un paso"
adb logcat -c; dile 'musica {"orden":"siguiente"}'; oyo 'oye listo' && adb logcat -d -s TWSIM:I | grep -q 'llega al celular: 25'; mira $? "música: siguiente"
dile 'reunion {"app":"Zoom","titulo":"Reunión inventada","activa":true}'; adb logcat -c; hook movil-info 2; adb logcat -d -s StradaMovil:I | grep -q 'reunión \[1, Zoom, Reunión inventada\]'; mira $? "el nombre de la reunión queda para StradaCaller"
[ "$(adb shell content query --uri content://$P.tema/reunion --projection activa:app | tr -d '\r' | head -1)" = 'Row: 0 activa=1, app=Zoom' ]; mira $? "de la reunión se pueden pedir solo algunas columnas"
dile 'mensaje {"id":"1","app":"x","de":"y","texto":"z"}'; oyo 'oye no .*todavia no'; mira $? "lo que falta lo dice"; dile 'archivo {"id":"1","nombre":"../../x.apk","tamano":3,"sha256":"0","parte":0,"partes":1,"datos":"AAAA"}'; oyo 'oye no .*apagada'; mira $? "todavía no recibe archivos, y lo dice"
dile 'seguros {"abrir":true}'; ! oyo 'oye (listo|no) '; X=$?; dile 'carro {"orden":"luces"}'; [ $X = 0 ] && ! oyo 'oye (listo|no) '; mira $? "una orden inventada al carro se ignora"
hook movil-andar 2; hook movil-andar:otro 2; hook movil-andar:otro 2
adb shell input keyevent KEYCODE_SLEEP; sleep 4; grep -q 'oye apagando .*"estado".*"pronto": \["Seguro todo riesgo' "$OUT/movil.txt" && [ "$(grep -c 'oye viaje' "$OUT/movil.txt")" -ge 3 ]; mira $? "al apagarse la pantalla manda los viajes y el estado"; adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 5
# recién encendida la pantalla nadie ha dicho nada de la reversa: se abre de una, sin preguntar
dijo() { [ "$(adb logcat -d -s StradaMovil:I | tr -d '\r' | grep -c "destino: $1")" = "$2" ]; }
adb logcat -c; sabida 0; X=$?; dile 'destino {"lat":4.8,"lon":-74.3,"texto":"Sitio sin saber"}' 3; [ $X = 0 ] && sabida 0 && pidio 'waze://?ll=4.800000' && dijo 'se pregunta' 0; mira $? "sin saber de la reversa se abre de una"; foto movil-sin-saber 0; hook ajustes:0 4
# la cámara a la vista, aunque la unidad no haya dicho nada
adb shell settings put system REVERSE_STATUS_FOR_PROTOCOL 1; sleep 1; adb logcat -c; dile 'destino {"lat":4.83,"lon":-74.3,"texto":"x"}' 5; sabida 0 && ! pidio 'waze://?ll=4.830000'; mira $? "con la cámara a la vista no se abre"
adb shell settings put system REVERSE_STATUS_FOR_PROTOCOL 0; sleep 3; pidio 'waze://?ll=4.830000'; mira $? "y al irse la cámara, sí"; adb shell settings delete system REVERSE_STATUS_FOR_PROTOCOL >/dev/null; hook ajustes:0 4
# más de tres minutos en reversa: pregunta. Por el registro: con la música sonando la pantalla no siempre se deja leer
larga() { adb logcat -c; sim marcha 1 2; dile "destino {\"lat\":$1,\"lon\":-74.3,\"texto\":\"Sitio que esperó\"}" 190; sim marcha 0 3; }
larga 4.81; foto movil-pregunta 0; pagina "después de tres minutos en reversa pregunta" "Destino del celular|Sitio que esperó|Ir ahora|Cancelar"
dijo 'se pregunta' 1; X=$?; sim marcha 1 2; [ $X = 0 ] && dijo 'se quita la pregunta' 1 && ! pidio 'waze://?ll=4.810000'; mira $? "entra la reversa: la pregunta se quita y no se abre nada"; foto movil-pregunta-reversa 0
sim marcha 0 4; dijo 'se pregunta' 2 && ! pidio 'waze://?ll=4.810000'; X=$?; texto "Ir ahora" 4; [ $X = 0 ] && pidio 'waze://?ll=4.810000'; mira $? "y se abre al tocarlo"; hook ajustes:0 4
larga 4.82; dijo 'se pregunta' 1; X=$?; texto Cancelar 2; sim marcha 1 2; sim marcha 0 4; [ $X = 0 ] && dijo 'se pregunta' 1 && ! pidio 'waze://?ll=4.820000'; mira $? "cancelado, ya no se abre ni vuelve a preguntar"
[ "$(grep 'oye viaje' "$OUT/movil.txt" | grep -oE '"id": "[0-9a-f]+"' | sort -u | wc -l)" = 3 ] && grep -q 'oye viaje .*"km": 4.4, "minutos": 12' "$OUT/movil.txt"; mira $? "tres viajes, 4,4 km y 12 min"
hook ajustes:0 4; dile 'prestado {"si":true}' 3; oyo 'oye no .*sin pin'; mira $? "sin ningún PIN no se presta"; dile 'prestado {"si":true,"pin":"12"}' 3; oyo 'oye no .*ilegible'; mira $? "ni con uno de dos números"
dile 'prestado {"si":true,"pin":"24680"}' 6; oyo 'oye listo'; mira $? "con PIN, sí"; adb shell content query --uri content://$P.tema/prestado | tr -d '\r' | grep -qE '^Row: 0 prestado=1, invitado=0, numero=[1-9][0-9]*$'; mira $? "si lo presta el celular, no hay invitado"; foto movil-prestado 0; hook ajustes:1 3; pagina "el celular presta el carro" "El carro está prestado|Terminar con el PIN"
tail -15 "$OUT/movil.txt" | grep -q 'oye estado .*"prestado": true'; mira $? "el celular se entera del préstamo"; dile 'destino {"lat":4.5,"lon":-74.0}'; oyo 'oye no .*prestado'; mira $? "prestado no recibe destinos"
dile 'prestado {}' 3; oyo 'oye no .*ilegible' && adb shell content query --uri content://$P.tema/prestado | grep -q 'prestado=1'; mira $? "sin decir qué se quiere no se termina el préstamo"
hook prestado:andar 2; dile 'prestado {"si":false}' 8; foto movil-devuelto 0; oyo 'oye resumenPrestado .*"km": 12.6, "minutos": 33, "viajes": 2'; mira $? "el celular lo termina y recibe el resumen"; adb shell input keyevent BACK; sleep 2
dile 'prestado {"si":true}' 6; oyo 'oye listo'; mira $? "la segunda vez sirve el PIN guardado"; hook ajustes:1 3; texto "Terminar con el PIN" 3; for k in 2 4 6 8 0 OK; do texto $k 0; done; sleep 6; foto movil-con-pin 0; pagina "lo que prestó el celular también termina con el PIN" "Mientras estuvo prestado"; texto Listo 2
! grep 24680 "$OUT/registro.txt" && ! adb shell run-as $P cat files/fallos.txt 2>/dev/null | grep 24680 && ! adb shell run-as $P cat shared_prefs/prestado.xml | grep 24680; mira $? "el PIN no queda escrito en la pantalla"
! tail -n +$((ORD+1)) "$OUT/registro.txt" | grep 'al carro' | grep -qv 'al carro 0x83'; mira $? "nada de esto le mandó una orden al carro"
pkill -f "$PROPIA/movil-falso.py"; exec 7>&-; sleep 3; adb logcat -c; hook movil-info 2; adb logcat -d -s StradaMovil:I | grep -q 'reunión \[0, , \]'; mira $? "al irse el celular se borra la reunión"
hook ajustes:6 3; adb shell input swipe 1100 600 1100 100 500; sleep 2; texto "Celular de prueba" 3; texto Quitar 4; adb shell am force-stop $P; adb shell run-as $P rm shared_prefs/prestado.xml; hook ajustes:0 12; vivo "funciones de StradaMobile"
