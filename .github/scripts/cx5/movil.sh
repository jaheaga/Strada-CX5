# StradaMobile: emparejar leyendo el QR de la captura, como lo haría un celular, y soltarlo. Se carga desde recorrido.sh.
sudo apt-get install -y -qq zbar-tools >/dev/null 2>&1; python3 -c 'import cryptography' 2>/dev/null || pip3 install -q --break-system-packages cryptography
mira() { [ "$1" = 0 ] && echo "BIEN  | $2" | tee -a "$R" || echo "FALLA | $2 | $(tail -2 "$OUT/movil.txt" 2>/dev/null | tr '\n' ' ')" | tee -a "$R"; }
espera_por() { local i; for i in $(seq 1 "${3:-30}"); do grep -qE "$1" "$2" 2>/dev/null && return 0; sleep 1; done; return 1; }
# muestra el QR, lo lee de la foto y arranca el celular de mentira con lo leído
# lo último que dice la ventana del código
avisa() { adb logcat -d -s StradaMovil:I | tr -d '\r' | grep -o 'aviso del código: .*' | tail -1 | grep -qF "aviso del código: $1"; }
# un celular que contesta y cuelga sin saludar: no ha permitido esta red, o borró el emparejamiento
cuelga() { python3 -c 'import socket
s=socket.socket(); s.setsockopt(1,2,1); s.bind(("0.0.0.0",47630)); s.listen(5)
while True: s.accept()[0].close()' & CIERRA=$!; }
empareja() { hook ajustes:6 3; hook movil-qr 3; foto "movil-qr-$1" 0; QR=$(zbarimg -q --raw "$(ls "$OUT"/*-movil-qr-"$1".png | tail -1)" | head -1)
  echo "$QR" | grep -qE '^stradamobile://emparejar\?v=1&id=[0-9a-f]{16}&k=[A-Za-z0-9_-]{43}&n=.+'; mira $? "$1: el código se lee de la pantalla"
  pkill -f "$PROPIA/movil-falso.py"; rm -f $PROPIA/movil.fifo; mkfifo $PROPIA/movil.fifo; python3 "$PROPIA/movil-falso.py" "$QR" "$2" < $PROPIA/movil.fifo > "$OUT/movil.txt" 2>&1 & exec 7> $PROPIA/movil.fifo
  espera_por 'oye hola' "$OUT/movil.txt"; mira $? "$1: el celular queda conectado"; sleep 3; }
hook ajustes:6 3; adb shell input swipe 1100 600 1100 100 500; sleep 2; foto movil-vacio 0; pagina "Conexión trae StradaMobile" "Agregar un celular"
empareja uno "Celular de prueba"
adb shell input swipe 1100 600 1100 100 500; sleep 2; foto movil-conectado 0; pagina "el celular sale con su nombre y conectado" "Celular de prueba|Conectado|Quitar"
# las claves, en la carpeta que Android no copia
adb shell run-as $P cat no_backup/movil.json | grep -q '"k":' && ! adb shell run-as $P ls shared_prefs | grep -q '^movil'; mira $? "las claves quedan fuera de la copia de Android"
pkill -f "$PROPIA/movil-falso.py"; sleep 3; hook ajustes:6 2; adb shell input swipe 1100 600 1100 100 500; sleep 1; pagina "al irse deja de decir conectado" "Celular de prueba|La última vez" "Conectado|no aceptó"
cuelga; sleep 40; hook ajustes:6 2; adb shell input swipe 1100 600 1100 100 500; sleep 1; foto movil-no-acepta 0; pagina "si el celular ya no lo conoce, dice qué hacer" "El celular no aceptó esta pantalla|Celular de prueba"
# aparece solo: tiene que ir después de los botones, o los correría
ui | python3 -c 'import re,sys; t=sys.stdin.read(); y=lambda s: int(re.search(r"text=\"%s\"[^>]*bounds=\"\[\d+,(\d+)"%s,t).group(1)); sys.exit(not y("Quitar")<y("Agregar un celular")<y("El celular no aceptó esta pantalla"))'; mira $? "ese aviso sale debajo de los botones"
hook diseno:letra-3 6; hook ajustes:6 2; adb shell input swipe 1100 600 1100 100 500; sleep 1; foto movil-no-acepta-letra 0; hook diseno:letra-1 6; kill $CIERRA; sleep 1
rm -f $PROPIA/movil.fifo; mkfifo $PROPIA/movil.fifo; python3 "$PROPIA/movil-falso.py" "$QR" "Celular de prueba" < $PROPIA/movil.fifo > "$OUT/movil.txt" 2>&1 & exec 7> $PROPIA/movil.fifo
espera_por 'oye hola' "$OUT/movil.txt" 70; mira $? "al volver se conecta solo, sin otro código"
hook ajustes:6 3; adb shell input swipe 1100 600 1100 100 500; sleep 2; texto "Celular de prueba" 3; foto movil-quitar 0; texto Quitar 4; hook ajustes:6 2; adb shell input swipe 1100 600 1100 100 500; sleep 1; pagina "quitado: ya no está" "Agregar un celular" "Celular de prueba"
: > "$OUT/movil.txt"; hook ajustes:0 12; ! grep -q 'oye hola' "$OUT/movil.txt"; mira $? "quitado: no vuelve a conectarse"
hook tema:claro 7; hook diseno:letra-3 6; hook ajustes:6 3; hook movil-qr 3; foto movil-qr-claro-letra 0; adb shell input keyevent BACK; hook diseno:letra-1 6; hook tema:oscuro 7
adb logcat -c; hook ajustes:6 3; hook movil-qr 3; foto movil-qr-viejo 0; QR=$(zbarimg -q --raw "$(ls "$OUT"/*-movil-qr-viejo.png | tail -1)" | head -1); pkill -f "$PROPIA/movil-falso.py"; python3 "$PROPIA/movil-falso.py" "$QR" "Celular viejo" --sin-ec < /dev/null > "$OUT/movil-viejo.txt" 2>&1 & sleep 9
foto movil-actualiza 0; avisa "Actualiza StradaMobile en el celular"; mira $? "a un StradaMobile viejo le pide actualizarse"; adb shell input keyevent BACK; sleep 1
adb logcat -c; hook ajustes:6 3; hook movil-qr 2; pkill -f "$PROPIA/movil-falso.py"; cuelga; sleep 8; foto movil-mira 0; avisa "Mira el celular"; mira $? "si el celular cuelga sin saludar, dice que lo miren"; kill $CIERRA; adb shell input keyevent BACK; sleep 1
pkill -f "$PROPIA/movil-falso.py"; exec 7>&-; vivo "StradaMobile"
# una copia de Android de verdad, con el celular emparejado. No se cuenta: depende del emulador. Queda en copia-android.txt
copia_android() { adb shell bmgr enable true; adb shell bmgr transport com.android.localtransport/.LocalTransport; timeout 90 adb shell bmgr backupnow $P; adb shell bmgr enable false
  adb shell 'su 0 sh -c "for f in \$(find /data/data/com.android.localtransport /data/user_de/0/com.android.localtransport -type f 2>/dev/null | grep '$P'); do echo \"== \$f\"; tar tf \$f 2>/dev/null; done"'; }
