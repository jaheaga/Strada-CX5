# La pestaña del panel del celular no puede quitarle toques a la barra de apps. Se carga desde recorrido.sh, con el inicio a la vista.
# Como la unidad del dueño: «Pantalla del celular» encendida y la pestaña puesta de antes; al arrancar se quita una sola vez.
hook pref:link_on=true 2; hook pref:link_handle=true 2; hook pref:link_tab_mig= 2
# arranca de cero y espera a que el inicio esté armado
arranca() { adb shell am force-stop $P; sleep 1; hook vistas-en:960,300 14; adb shell input keyevent HOME; sleep 5; }
# espera a que la app conteste: con otra app delante tarda más
bajo() { local i; adb logcat -c; hook "vistas-en:$1,$2" 0; for i in $(seq 1 30); do adb logcat -d -s StradaVistas:I | grep -q DecorView && break; sleep 0.3; done; sleep 0.3; adb logcat -d -s StradaVistas:I | tr -d '\r'; }
borde() { local y n=0 mal=""; for y in $(seq 70 30 700); do for x in 2 30; do n=$((n+1)); bajo $x $y > $PROPIA/borde.txt; grep -q DecorView $PROPIA/borde.txt || mal="$mal $x,$y:sin-dato"; grep -qE 'Handle|PhonePanel' $PROPIA/borde.txt && mal="$mal $x,$y"; done; done
  if [ -z "$mal" ]; then echo "BIEN  | $1 | $n puntos libres"; else echo "FALLA | $1 | tapados:$mal"; fi | tee -a "$R"; }
arranca; foto pestana-inicio 0
borde "sin pestaña sobre la barra"
# un toque cerca del borde en cada botón: nunca sale el panel del celular
for B in Radio:205 Bluetooth:289 Mapa:373 Strada:482 Android:567 Apps:651; do
  toca 14 ${B#*:} 4; F=$(arriba | sed 's/.*u0 //; s/}.*//'); bajo 960 300 > $PROPIA/panel.txt; foto pestana-${B%:*} 0
  if ! grep -q DecorView $PROPIA/panel.txt; then echo "FALLA | tocar ${B%:*} en el borde | no se pudo mirar la pantalla"; elif grep -q 'PhonePanel' $PROPIA/panel.txt; then echo "FALLA | tocar ${B%:*} en el borde | salió el panel del celular"; else echo "BIEN  | tocar ${B%:*} en el borde no abre el panel del celular | $F"; fi | tee -a "$R"
  hook celular-cerrar 1; adb shell input keyevent HOME; sleep 4
done
hook diseno:letra-3 7; adb shell input keyevent HOME; sleep 4; foto pestana-letra 0; borde "con la letra más grande, sin pestaña sobre la barra"; hook diseno:letra-1 7
# el panel sigue a la mano, desde Ajustes y con el botón «Celular», y dice la verdad sobre StradaOS Link
hook celular-ajustes 4; foto pestana-ajustes 0; pagina "Conexión: se abre el panel y no ofrece la pestaña" "Abrir el panel del celular|Sin probar con StradaAuto" "Pestaña en el borde"
hook celular-panel 5; foto pestana-panel 0; bajo 300 300 | grep -q PhonePanel && echo "BIEN  | el panel del celular sigue abriendo" | tee -a "$R" || echo "FALLA | el panel del celular no abrió" | tee -a "$R"
hook celular-cerrar 2
# hasta dónde llega la pestaña derecha, la del vehículo, sobre la tarjeta de la música: solo se anota
hook pref:obd_on=true 2; arranca; foto pestana-derecha 0; for y in 200 250 265 275 290 350 388 404 445 455 470; do for x in 1870 1879 1885 1900 1915; do bajo $x $y | grep -q 'VehiclePanel.Handle' && echo "$x,$y"; done; done | tr '\n' ' ' > "$OUT/pestana-derecha.txt"
bajo 1900 360 >> "$OUT/pestana-derecha.txt"
hook pref:obd_on= 2; hook pref:link_on=false 2; arranca; vivo "pestaña del celular"
