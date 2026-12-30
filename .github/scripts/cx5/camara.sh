# La cámara frontal contra una de mentira en este equipo (10.0.2.2 para el emulador). Se carga desde recorrido.sh.
# Prueba el reproductor de Android 12 de verdad; no dice nada de lo que hará la VIOFO ni del decodificador de la TS10S.
C=/tmp/camara; mkdir -p $C; ( cd $C && curl -sSL -o m.tgz https://github.com/bluenviron/mediamtx/releases/download/v1.23.0/mediamtx_v1.23.0_linux_amd64.tar.gz \
  && echo "cd82c51ba450f2a495a54e3a2780c63cfe06fc2686ef453171b71759f1c30bbc  m.tgz" | sha256sum -c - && tar xzf m.tgz mediamtx ) || echo "FALLA | cámara: no se pudo preparar la de mentira" | tee -a "$R"
command -v ffmpeg >/dev/null || sudo apt-get install -y -qq ffmpeg >/dev/null 2>&1
printf 'rtspAddress: :554\nrtpAddress: :8000\nrtcpAddress: :8001\nrtmp: no\nhls: no\nwebrtc: no\nsrt: no\npaths:\n  all_others:\n' > $C/m.yml
prende() { sudo $C/mediamtx $C/m.yml > "$OUT/camara-servidor-$1.txt" 2>&1 & sleep 2
  ffmpeg -loglevel error -re -f lavfi -i testsrc2=size=1280x720:rate=25 -c:v lib$1 -preset ultrafast -pix_fmt yuv420p -g 25 -b:v 2M -f rtsp -rtsp_transport tcp rtsp://127.0.0.1:554/xxx.mov > "$OUT/camara-video-$1.txt" 2>&1 & sleep 5; }
apaga() { sudo pkill mediamtx; pkill ffmpeg; sleep 2; }
cam() { adb logcat -d -s StradaCamara:I | tr -d '\r' | grep -oE "$1" | tail -1; }
hook video-vel:0 2; adb logcat -c; hook camara 14; foto camara-no-esta 0; pagina "sin cámara lo dice y ayuda" "No encuentro la cámara|Wi-Fi Station|Buscar otra vez|Escribir la dirección"
adb shell input keyevent BACK; sleep 2; hook ajustes:6 3; adb shell input swipe 1100 600 1100 200 600; sleep 2; foto camara-ajustes 0; pagina "Conexión trae la cámara frontal" "Ver la cámara|Dirección de la cámara"; hook ajustes:0 2
for V in x264 x265; do
  prende $V; adb logcat -c; hook camara 1; for i in $(seq 1 45); do [ -n "$(cam 'primera imagen.*')" ] && break; sleep 1; done; sleep 3; foto camara-$V 0
  L=$(cam 'primera imagen.*'); [ -n "$L" ] && echo "BIEN  | cámara $V: la encontró sola y se ve | $L" | tee -a "$R" || echo "FALLA | cámara $V: sin imagen | $(cam 'sin imagen.*|contesta.*')" | tee -a "$R"
  if [ $V = x264 ]; then
    [ -z "$(cam cerrada)" ] || echo "FALLA | cámara: se cerró sola estando quieto" | tee -a "$R"
    adb logcat -c
    hook video-vel:12 3; foto camara-andando 0; cerrada() { cam 'se cierra: .*|no abre: .*' | grep -q "$1"; }
    cerrada "carro quieto" && [ "$(cam cerrada)" = cerrada ] && echo "BIEN  | cámara: se cierra al andar" | tee -a "$R" || echo "FALLA | cámara: sigue abierta andando" | tee -a "$R"
    adb logcat -c; hook camara 3; cerrada "no abre: La cámara solo" && echo "BIEN  | cámara: andando no abre" | tee -a "$R" || echo "FALLA | cámara: abrió andando" | tee -a "$R"
    hook video-vel:nan 2; adb logcat -c; hook camara 3; cerrada "no se sabe" && echo "BIEN  | cámara: sin velocidad no abre" | tee -a "$R" || echo "FALLA | cámara: abrió sin saber la velocidad" | tee -a "$R"
    hook video-vel:0 2; hook camara 12; adb logcat -c; adb shell am broadcast -a cx5.sim --ei marcha 1 >/dev/null; sleep 3; foto camara-reversa 0
    cerrada "se cierra: En reversa" && echo "BIEN  | cámara: en reversa se cierra" | tee -a "$R" || echo "FALLA | cámara: sigue abierta en reversa" | tee -a "$R"
    adb shell am broadcast -a cx5.sim --ei marcha 0 >/dev/null; sleep 3
  else adb shell input keyevent BACK; sleep 2; fi
  apaga
done
hook camara 14; foto camara-se-fue 0; pagina "si ya no está, la vuelve a buscar y lo dice" "No encuentro la cámara"; adb shell input keyevent BACK; sleep 2
hook tema:claro 7; hook diseno:letra-3 6; hook camara 14; foto camara-claro-letra 0; adb shell input keyevent BACK; sleep 1; hook diseno:letra-1 6; hook tema:oscuro 7
hook video-vel:x 2; for k in camara_ip camara_path camara_last; do hook pref:$k= 2; done; vivo "cámara frontal"
