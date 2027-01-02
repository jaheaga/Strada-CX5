# «Presté el carro», de punta a punta y con toques de verdad. Se carga desde recorrido.sh; todos los datos son inventados.
# el centro de un ícono de la lista de apps (A-Z, seis por fila), por su nombre: se cuenta entre las que hay instaladas, porque una más corre a las
# demás. No se lee la pantalla: con la canción moviéndose detrás, uiautomator no ve el cajón. Una app que no esté aquí no deja seguir
icono() { adb shell cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER | tr -d '\r' | python3 -c '
import sys
N=dict(x.split("=") for x in "com.android.calendar=Calendario,com.android.camera2=Cámara,com.android.contacts=Contactos,com.android.deskclock=Reloj,com.android.dialer=Teléfono,com.android.gallery3d=Galería,com.android.messaging=Centro de mensajes,com.android.settings=Configuración,com.android.documentsui=Archivos,com.android.quicksearchbox=Search,com.android.stk=TMoble,org.chromium.webview_shell=WebView Browser Tester,com.google.android.apps.youtube.music=YouTube Music,com.google.android.projection.gearhead=Android Auto,com.navimods.radio=NavRadio+,com.tw.bt=Bluetooth,com.tw.service=Servicio,com.tw.service.xt=Comandos,com.waze=Waze,com.zjinnova.zlink=ZLINK".split(","))
p=[l.strip().split("/")[0] for l in sys.stdin if "/" in l and "com.stradacx5" not in l]
if any(x not in N for x in p): sys.exit("sin nombre: "+str([x for x in p if x not in N]))
q=sorted((N[x] for x in p), key=str.lower)
if sys.argv[1] in q: i=q.index(sys.argv[1]); print(round(175+313*(i%6)), 190+129*(i//6))' "$1"; }
dato() { adb logcat -c; hook prestado:info 2; adb logcat -d -s StradaPrestado:I | tr -d '\r' | grep -o 'prestado=.*' | tail -1; }
es() { local d; d=$(dato); echo "$d" | grep -qE "$1" && echo "BIEN  | $2 | $d" | tee -a "$R" || echo "FALLA | $2 | $d" | tee -a "$R"; }
marca() { local k; for k in $(echo "$1" | grep -o .) OK; do texto "$k" 0; done; sleep "${2:-3}"; }
# lo que lee StradaCaller; el número cambia en cada préstamo: N = cualquiera menos 0
prestamo() { local e; e=$(adb shell content query --uri content://$P.tema/prestado | tr -d '\r' | head -1 | sed -E 's/numero=[1-9][0-9]*$/numero=N/'); [ "$e" = "Row: 0 $1" ] && echo "BIEN  | $2 | $e" || echo "FALLA | $2 | $e (se esperaba $1)"; }
cabe() { local x; x=$(ui); echo "$x" | grep -q "$1" && ! echo "$x" | grep -q 'scrollable="true"' && echo "BIEN  | $2" | tee -a "$R" || echo "FALLA | $2 (no está, o hay que desplazarla)" | tee -a "$R"; }
hook pref:user_name=Prueba 2; hook pref:car_tag=ABC123 2
hook "'pref:nav_home=s:{\"n\":\"Casa inventada\",\"la\":4.5,\"lo\":-74.0}'" 2
hook "'pref:nav_recents=s:[{\"n\":\"Sitio inventado\",\"la\":4.6,\"lo\":-74.1}]'" 2; hook "'pref:nav_favs=s:[{\"n\":\"Favorito inventado\",\"la\":4.7,\"lo\":-74.2}]'" 2
es 'prestado=false nombre=6 etiqueta=6 recientes=1 favoritos=1 casa=true' "antes de prestar, todo a la vista"
# lo mismo sin prestar y prestado: sin prestar tiene que abrirse, que es como se sabe que la prueba ve las ventanas
atras() { local i; for i in $(seq 1 $1); do adb shell input keyevent BACK; sleep 1; done; }
menus() { adb logcat -c; hook prestado:menus 3; foto "prestado-menus-$1" 0; adb logcat -d -s StradaPrestado:I | tr -d '\r' | grep -o 'ventanas: .*' | tail -1; atras "$2"; }
cierto() { [ "$1" = "$2" ] && echo "BIEN  | $3 | $1" | tee -a "$R" || echo "FALLA | $3 | $1 (se esperaba $2)" | tee -a "$R"; }
M=$(menus sin 4 | tail -1); cierto "$M" "ventanas: foto abre, escoger foto abre, app de música abre, botón de la barra abre" "sin prestar, los menús que cambian algo se abren"
hook menu-aceite 3; pagina "sin prestar, el menú del aceite se abre" "ambio de aceite"; atras 1
hook cajon 4; C=$(icono Bluetooth); adb shell input swipe ${C:-0 0} ${C:-0 0} 1200; sleep 2; foto prestado-mantener-sin 0; pagina "sin prestar, mantener una app ofrece desinstalarla" "Desinstalar"; atras 2
hook ajustes:1 4; adb shell input swipe 1100 600 1100 250 600; sleep 2; foto prestado-fila 0; pagina "Tu vehículo ofrece «Presté el carro»" "Presté el carro" "El carro está prestado"
texto "Presté el carro" 3; foto prestado-aviso 0; pagina "dice qué no cubre, qué esconde y el PIN" "No cubre las apps recientes|Conecta el otro celular|si lo olvidas"; cabe "No cubre las apps recientes" "el aviso cabe entero"
texto "Ver la lista" 3; foto prestado-lista 0; pagina "la lista completa" "Qué se esconde|los ajustes de Android|Waze, Maps"; texto Volver 3
texto "Escoger el PIN" 3; foto prestado-de-quien 0; pagina "pregunta de quién es el celular conectado" "El celular conectado es de quien|Sí, es de esa persona|toca «No»"; texto No 3; foto prestado-pin 0; marca 4071 2; pagina "pide el PIN dos veces" "Escríbelo otra vez"; marca 4072 2; pagina "si no coinciden, empieza de nuevo" "No coinciden"
marca 4071 2; marca 4071 6; foto prestado-inicio 0
es 'prestado=true nombre=0 etiqueta=0 recientes=0 favoritos=0 casa=false ruta=false' "prestado: nada personal a la vista"
prestamo 'prestado=1, invitado=0, numero=N' "StradaCaller sabe del préstamo, y que el celular no es del invitado" | tee -a "$R"
hook nav-buscar 4; foto prestado-buscar 0; pagina "el buscador abre y no trae los lugares del dueño" "A dónde vamos|Buscar" "inventad|Toca para guardar GPS"; adb shell input keyevent BACK; adb shell input keyevent HOME; sleep 4
M=$(menus si 0 | tail -1); cierto "$M" "ventanas: foto cerrada, escoger foto cerrada, app de música cerrada, botón de la barra cerrada" "prestado, los menús que cambian algo no se abren"
adb logcat -c; hook menu-aceite 3; cierto "$(adb logcat -d -s StradaPrestado:I | tr -d '\r' | grep -oE 'ventana cerrada: Main.oil' | tail -1)" "ventana cerrada: Main.oil" "prestado, el menú del aceite no se abre"
hook cajon 4; C=$(icono Bluetooth); adb logcat -c; adb shell input swipe ${C:-0 0} ${C:-0 0} 1200; sleep 2; foto prestado-mantener 0
cierto "$(adb logcat -d -s StradaPrestado:I | tr -d '\r' | grep -oE 'ventana cerrada: Main\$[0-9]+\.onItemLongClick' | sed 's/\$[0-9]*//' | tail -1)" "ventana cerrada: Main.onItemLongClick" "prestado, mantener una app no ofrece nada"; atras 1
# desde el cajón, buscando el ícono por su nombre: qué es, cómo se llama ahí, qué app es y si se abre. Tiene que ser esa app y no otra
abre() { hook cajon 4; local c n f; c=$(icono "$2"); [ -n "$c" ] || { echo "FALLA | prestado, $1: $4 | no está «$2» en la lista de apps" | tee -a "$R"; return; }
  adb logcat -c; toca $c 3; n=$(adb logcat -d -s StradaPrestado:I | tr -d '\r' | grep -o 'no se abre .*' | tail -1); f=$(arriba | sed 's/.*u0 //; s/}.*//')
  if [ "$4" = no ]; then [ "$n" = "no se abre $3" ] && echo "$f" | grep -q "^$P/"; else [ -z "$n" ] && echo "$f" | grep -q "^$3/"; fi && echo "BIEN  | prestado, $1: $4 | $n $f | toque en $c" | tee -a "$R" || echo "FALLA | prestado, $1: $4 | debía ser $3 | $n $f | toque en $c" | tee -a "$R"; adb shell input keyevent HOME; sleep 3; }
barra; BLUETOOTH=$(boton ${PUESTO_BLUETOOTH:-6}); adb logcat -c; toca $BLUETOOTH 1; foto prestado-bluetooth 0; adb logcat -d -s StradaPrestado:I | grep -q 'no se abre com.tw.bt' && echo "BIEN  | prestado: el botón de la barra no abre la app de Bluetooth" | tee -a "$R" || echo "FALLA | prestado: el botón de Bluetooth la abrió" | tee -a "$R"
hook cajon 4; foto prestado-cajon 0; abre "Bluetooth" "Bluetooth" com.tw.bt no; abre "Archivos" "Archivos" com.android.documentsui no; abre "Mensajes" "Centro de mensajes" com.android.messaging no; abre "Contactos" "Contactos" com.android.contacts no; abre "Galería" "Galería" com.android.gallery3d no; abre "Teléfono" "Teléfono" com.android.dialer no; abre "Navegador" "WebView Browser Tester" org.chromium.webview_shell no; abre "Calendario" "Calendario" com.android.calendar no; abre "Buscador" "Search" com.android.quicksearchbox no; abre "Configuración" "Configuración" com.android.settings no; abre "YouTube Music" "YouTube Music" com.google.android.apps.youtube.music si
adb shell pidof com.tw.bt >/dev/null && echo "BIEN  | prestado: la de Bluetooth sigue trabajando por detrás" >> "$R" || echo "FALLA | prestado: com.tw.bt ya no está" | tee -a "$R"
hook cajon 4; C=$(icono Waze); adb logcat -c; toca ${C:-0 0} 4; adb logcat -d -s StradaVentana:I | grep -q 'abrir com.waze' && echo "BIEN  | prestado: Waze se abre igual" | tee -a "$R" || echo "FALLA | prestado: Waze no abrió | $(arriba)" | tee -a "$R"; adb shell input keyevent HOME; sleep 3
adb logcat -c; toca $ANDROID 2; foto prestado-android 0; adb logcat -d -s StradaPrestado:I | grep -q 'no se abre com.android.settings' && ! arriba | grep -q com.android.settings && echo "BIEN  | prestado: el botón Android no abre los ajustes de Android" | tee -a "$R" || echo "FALLA | prestado: el botón Android | $(arriba)" | tee -a "$R"
toca $STRADA 4; foto prestado-ajustes 0; pagina "el botón Strada solo muestra el préstamo" "El carro está prestado|Terminar con el PIN" "Personalización|Tu nombre|Prueba|ABC123"
for p in 1 2 6 9 10 13 14; do hook ajustes:$p 2; ui > $PROPIA/a.xml; grep -q 'El carro está prestado' $PROPIA/a.xml && ! grep -qE 'Personalización|Copia de seguridad|Tu nombre' $PROPIA/a.xml || echo "FALLA | prestado: la página $p de Ajustes se abrió" | tee -a "$R"; done; echo "BIEN  | prestado: ninguna página de Ajustes se abre por su gancho (las fallas van arriba)" >> "$R"
adb shell am force-stop $P; sleep 1; hook ajustes:1 14; pagina "sigue prestado al volver a encender" "El carro está prestado" "Tu nombre"
hook prestado:andar 2; hook ajustes:1 3; texto "Terminar con el PIN" 3; marca 1111 2; pagina "un PIN malo no lo quita" "Ese no es"
for i in 1 2 3 4; do marca 2222 2; done; foto prestado-espera 0; pagina "a los cinco intentos toca esperar" "Demasiados intentos"; marca 4071 2; pagina "esperando, ni con el bueno" "Demasiados intentos"
texto Cancelar 2; sleep 62; hook ajustes:1 3; texto "Terminar con el PIN" 3; marca 4071 5; foto prestado-resumen 0; pagina "el PIN lo termina y dice cuánto anduvo" "Mientras estuvo prestado|12,6 km|33 min|Viajes: 2"
texto Listo 3; es 'prestado=false nombre=6 etiqueta=6 recientes=1 favoritos=1 casa=true' "al terminar vuelve todo, y no se perdió nada"
hook tema:claro 7; hook diseno:letra-3 6; hook ajustes:1 4; adb shell input swipe 1100 600 1100 250 600; sleep 2; texto "Presté el carro" 3; foto prestado-otra-vez 0; pagina "la segunda vez no pide escoger el PIN" "Prestarlo|Cambiar el PIN"; texto Cancelar 2; hook prestado:otra 7; foto prestado-claro-inicio 0; hook ajustes:1 4; foto prestado-claro-letra 0; texto "Terminar con el PIN" 3; foto prestado-claro-pin 0; marca 4071 5; foto prestado-claro-resumen 0; texto Listo 2
# lo presta el celular con una ventana del dueño a la vista: se cierra
hook nav-buscar 4; pagina "el buscador, con los lugares del dueño" "Favorito inventado"; es 'prestado=false .* abiertas=1$' "una ventana del dueño abierta"; hook prestado:otra 6; foto prestado-ventana-abierta 0; es 'prestado=true .* abiertas=0$' "al prestarlo se cierra lo que estaba abierto"
hook prestado:fin=4071 5; texto Listo 2
# el celular es de quien se lo lleva: vale para ese préstamo y se acaba con él
hook prestado:fila 3; texto Prestarlo 3; texto "Sí, es de esa persona" 6; prestamo 'prestado=1, invitado=1, numero=N' "el celular del invitado no se esconde" | tee -a "$R"
adb shell content query --uri content://$P.tema/prestado --projection invitado | tr -d '\r' | grep -qx 'Row: 0 invitado=1' && echo "BIEN  | se puede pedir una sola columna" | tee -a "$R" || echo "FALLA | no se puede pedir una sola columna" | tee -a "$R"
hook prestado:fin=4071 5; texto Listo 2; prestamo 'prestado=0, invitado=0, numero=0' "al terminar, los dos vuelven a cero" | tee -a "$R"
for T in claro oscuro; do hook tema:$T 7; hook diseno:letra-3 6; hook prestado:fila 3; foto prestado-aviso-xl-$T 0; cabe "No cubre las apps recientes" "letra más grande, $T: el aviso cabe entero"; texto "Ver la lista" 3; foto prestado-lista-xl-$T 0; cabe "Siguen: Waze" "letra más grande, $T: la lista cabe entera"; texto Volver 3; texto Prestarlo 3; foto prestado-de-quien-xl-$T 0; cabe "El celular conectado es de quien" "letra más grande, $T: la pregunta cabe entera"; done
hook diseno:letra-1 6; hook ajustes:1 4; adb shell input swipe 1100 600 1100 250 600; sleep 2; foto prestado-oscuro-fila 0; texto "Presté el carro" 3; foto prestado-oscuro-aviso 0; texto Cancelar 2
hook prestado:otra 7; foto prestado-oscuro-inicio 0; hook ajustes:1 4; foto prestado-oscuro-ajustes 0; texto "Terminar con el PIN" 3; foto prestado-oscuro-pin 0; marca 4071 5; foto prestado-oscuro-resumen 0; texto Listo 2
for k in user_name car_tag nav_home nav_recents nav_favs; do hook pref:$k= 2; done; vivo "Presté el carro"
