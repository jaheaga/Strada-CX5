# La cámara frontal contra una de mentira en este equipo (10.0.2.2 para el emulador). Se carga desde recorrido.sh.
# Prueba nuestra pantalla con el reproductor de Android 12. No dice nada de la VIOFO ni del decodificador de la TS10S, y dos cosas del
# emulador obligan a hacerlo por TCP y con MPEG-4: por UDP, Android 12 divide por cero (ARTPConnection::checkRxBitrate) y en x86 se cae el
# servicio de medios (en ARM, como la unidad, esa división da 0 y sigue); y su decodificador de H.264 y H.265 se queda pegado.
adb shell setprop rtp.transport.TCP true
C=/tmp/camara; mkdir -p $C; ( cd $C && curl -sSL -o m.tgz https://github.com/bluenviron/mediamtx/releases/download/v1.23.0/mediamtx_v1.23.0_linux_amd64.tar.gz \
  && echo "cd82c51ba450f2a495a54e3a2780c63cfe06fc2686ef453171b71759f1c30bbc  m.tgz" | sha256sum -c - && tar xzf m.tgz mediamtx ) || echo "FALLA | cámara: no se pudo preparar la de mentira" | tee -a "$R"
command -v ffmpeg >/dev/null || sudo apt-get install -y -qq ffmpeg >/dev/null 2>&1
printf 'rtspAddress: :554\nrtpAddress: :8000\nrtcpAddress: :8001\nrtmp: no\nhls: no\nwebrtc: no\nsrt: no\npaths:\n  all_others:\n' > $C/m.yml
prende() { sudo $C/mediamtx $C/m.yml > "$OUT/camara-servidor-$1.txt" 2>&1 & sleep 2
  ffmpeg -loglevel error -re -f lavfi -i testsrc2=size=1280x720:rate=25 $2 -pix_fmt yuv420p -g 25 -b:v 2M -f rtsp -rtsp_transport tcp rtsp://127.0.0.1:554/xxx.mov > "$OUT/camara-video-$1.txt" 2>&1 & sleep 5; }
apaga() { sudo pkill mediamtx; pkill ffmpeg; sleep 2; }
cam() { adb logcat -d -s StradaCamara:I | tr -d '\r' | grep -oE "$1" | tail -1; }
hook video-vel:0 2; adb logcat -c; hook camara 14; foto camara-no-esta 0; pagina "sin cámara lo dice y ayuda" "No encuentro la cámara|Wi-Fi Station|Buscar otra vez|Escribir la dirección"
adb shell input keyevent BACK; sleep 2; hook ajustes:6 3; adb shell input swipe 1100 600 1100 200 600; sleep 2; foto camara-ajustes 0; pagina "Conexión trae la cámara frontal" "Ver la cámara|Dirección de la cámara"; hook ajustes:0 2
# las dos que puede traer la cámara: que las encuentre y sepa cuál es
for V in "x264 H.264" "x265 H.265"; do set -- $V; prende $1 "-c:v lib$1 -preset ultrafast"; adb logcat -c; hook camara 12; [ "$(cam 'contesta, .*')" = "contesta, camino /xxx.mov, $2" ] && echo "BIEN  | cámara: la encuentra sola y reconoce $2" | tee -a "$R" || echo "FALLA | cámara $2 | $(cam 'contesta.*|no contestó.*')" | tee -a "$R"; adb shell input keyevent BACK; sleep 2; apaga; done
V=mpeg4; {
  prende $V "-c:v mpeg4"; adb logcat -c; hook camara 1; for i in $(seq 1 45); do [ -n "$(cam 'primera imagen.*')" ] && break; sleep 1; done; sleep 3; foto camara-$V 0
  L=$(cam 'primera imagen.*'); [ -n "$L" ] && echo "BIEN  | cámara $V: la encontró sola y se ve | $L" | tee -a "$R" || echo "FALLA | cámara $V: sin imagen | $(cam 'sin imagen.*|contesta.*')" | tee -a "$R"
  adb logcat -d -v time | grep -iE 'NuPlayer|RTSP|ARTP|ASessionDesc|PacketSource|MediaCodec|CCodec|c2\.|mediaserver|media.codec|Camara' | tail -600 > "$OUT/camara-registro-$V.txt"
  [ -z "$(cam cerrada)" ] || echo "FALLA | cámara: se cerró sola estando quieto" | tee -a "$R"
  adb logcat -c
  hook video-vel:12 3; foto camara-andando 0; cerrada() { cam 'se cierra: .*|no abre: .*' | grep -q "$1"; }
  cerrada "carro quieto" && [ "$(cam cerrada)" = cerrada ] && echo "BIEN  | cámara: se cierra al andar" | tee -a "$R" || echo "FALLA | cámara: sigue abierta andando" | tee -a "$R"
  adb logcat -c; hook camara 3; cerrada "no abre: La cámara solo" && echo "BIEN  | cámara: andando no abre" | tee -a "$R" || echo "FALLA | cámara: abrió andando" | tee -a "$R"
  hook video-vel:nan 2; adb logcat -c; hook camara 3; cerrada "no se sabe" && echo "BIEN  | cámara: sin velocidad no abre" | tee -a "$R" || echo "FALLA | cámara: abrió sin saber la velocidad" | tee -a "$R"
  hook video-vel:0 2; hook camara 12; adb logcat -c; adb shell am broadcast -a cx5.sim --ei marcha 1 >/dev/null; sleep 3; foto camara-reversa 0
  cerrada "se cierra: En reversa" && echo "BIEN  | cámara: en reversa se cierra" | tee -a "$R" || echo "FALLA | cámara: sigue abierta en reversa" | tee -a "$R"
  adb shell am broadcast -a cx5.sim --ei marcha 0 >/dev/null; sleep 3
  apaga
}
# si se cae el servicio de medios: se cierra, no insiste, y a la segunda queda apagada
adb logcat -c; hook camara 3; hook camara-cae 3; foto camara-cae-1 0; pagina "se cayó el reproductor: lo dice y se cierra" "La cámara tumbó el reproductor de Android|no se vuelve a abrir sola"; [ "$(adb logcat -d -s StradaCamara:I | grep -c abierta)" = 1 ] && echo "BIEN  | cámara: no se reabre sola" | tee -a "$R" || echo "FALLA | cámara: se reabrió" | tee -a "$R"; texto Entendido 2
hook camara 3; hook camara-cae 3; foto camara-cae-2 0; pagina "a la segunda queda apagada" "La cámara queda apagada"; texto Entendido 2
adb logcat -c; hook camara 3; cerrada "no abre: La cámara está apagada" && echo "BIEN  | cámara apagada: el botón no la abre" | tee -a "$R" || echo "FALLA | cámara: abrió estando apagada" | tee -a "$R"
hook ajustes:6 3; adb shell input swipe 1100 600 1100 200 600; sleep 2; foto camara-apagada 0; pagina "Ajustes dice por qué se apagó" "Se apagó sola" "Ver la cámara"; texto "Usar la cámara frontal" 3; pagina "el dueño la vuelve a encender" "Ver la cámara" "Se apagó sola"
hook camara 14; foto camara-se-fue 0; pagina "si ya no está, la vuelve a buscar y lo dice" "No encuentro la cámara"; adb shell input keyevent BACK; sleep 2
hook tema:claro 7; hook diseno:letra-3 6; hook camara 14; foto camara-claro-letra 0; adb shell input keyevent BACK; sleep 1; hook diseno:letra-1 6; hook tema:oscuro 7
hook video-vel:x 2; for k in camara_ip camara_path camara_last; do hook pref:$k= 2; done; vivo "cámara frontal"
