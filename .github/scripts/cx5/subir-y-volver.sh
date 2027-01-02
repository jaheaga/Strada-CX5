#!/usr/bin/env bash
# Ensayo de instalar una versión encima de la otra y de volver atrás sin perder nada, con compilaciones release y una llave de prueba.
# Uso: subir-y-volver.sh SERIE CARPETA_APK SALIDA raiz|usuario VIEJA NUEVA VUELTA CALLER      ej.: … raiz 236 239 240 38
# En CARPETA_APK van, firmados todos con la MISMA llave de prueba: a<código>.apk (StradaAuto), c<código>.apk (StradaCaller) y sim.apk (com.tw.bt de build.sh; el simulador de
# StradaCaller no sirve: trae un proveedor con el nombre del de StradaAuto y Android no deja tener los dos).
# CALLER_NUEVA y CALLER_VUELTA (ej.: 40 y 41): también se sube y se devuelve StradaCaller, a la vez que la otra.
# BOTON_VIEJA=true: la vieja ya trae el botón del celular (de la 241 en adelante).
# De la 252 en adelante la barra es otra: entre una de antes y una de esas, los botones se ven distintos.
# VUELTA_ES=258: qué versión es la vuelta, si no es la misma de partida.
# PUERTAS=true: con la voz de «Puerta o baúl abierto» prendida por la persona, que debe conservarse.
# VUELTA es la versión vieja tal cual, con un código mayor que la nueva: la unidad es «user» y puede rechazar un código menor.
# raiz: emulador «default»; pone ajustes de ejemplo y los compara uno por uno. usuario: emulador «google_apis_playstore», tipo user como la unidad;
# ahí no se pueden leer los ajustes ni instalar el simulador. BORRA las dos apps del emulador.
set -u; export ANDROID_SERIAL=$1; . "$(dirname "$0")/solo-emulador.sh"; V=$2; O=$3; MODO=$4; VIEJA=$5 NUEVA=$6 VUELTA=$7 CALLER=$8; mkdir -p "$O"; R=$O/resumen.txt; : > "$R"
S=com.stradacx5.launcher; C=com.topwayllamadas.app; M=$S/com.stradaos.launcher.Main; N=0
ok() { local n=$1; shift; if "$@" >/dev/null 2>&1; then echo "BIEN  | $n"; else echo "FALLA | $n"; fi | tee -a "$R"; }
nota() { echo "NOTA  | $*" | tee -a "$R"; }
ui() { adb shell uiautomator dump /sdcard/v.xml >/dev/null 2>&1; adb exec-out cat /sdcard/v.xml; }
hay() { ui | grep -qF -- "$1"; }
toca() { local b; b=$(ui | grep -oE "(text|content-desc)=\"$1\"[^>]*bounds=\"[^\"]*\"" | head -1 | grep -oE 'bounds=.*' | grep -oE '[0-9]+'); [ -n "$b" ] || { nota "no se pudo tocar «$1»"; return 1; }; set -- $b; adb shell input tap $((($1+$3)/2)) $((($2+$4)/2)); sleep "${T:-2}"; }
foto() { N=$((N+1)); adb exec-out screencap -p > "$O/$(printf %02d $N)-$1.png"; }
cod() { adb shell dumpsys package $1 | grep -m1 -oE 'versionCode=[0-9]+' | cut -d= -f2; }
es() { [ "$(cod $1)" = "$2" ]; }
pone() { local s; s=$(adb install $1 "$V/$2.apk" 2>&1 | tr -d '\r' | tail -1); echo "$2 ($1): $s" >> "$O/instalar.log"; [ "$s" = Success ] || { echo "   $2: $s"; return 1; }; }
abre() { adb shell am force-stop $S; adb shell input keyevent HOME; sleep 9; }
# lo que no debe cambiar, para comparar antes y después
retrato() { {
  for p in $S $C; do adb shell dumpsys package $p | grep -E 'firstInstallTime|permission.*granted=true' | sed "s/^ */$p /" | sort -u; adb shell cmd appops get $p SYSTEM_ALERT_WINDOW | head -1 | sed "s/;.*//;s/^/$p /"; done
  adb shell settings get secure enabled_notification_listeners; adb shell cmd package resolve-activity --brief -c android.intent.category.HOME -a android.intent.action.MAIN | tail -1; } | tr -d '\r' > "$O/$1.fijo"
  [ $MODO = raiz ] || return 0
  for f in $S:launcher $C:ajustes; do adb exec-out cat /data/data/${f%%:*}/shared_prefs/${f##*:}.xml > "$O/$1.${f##*:}.xml"; done
  adb shell "cd /data/data; find $S $C -type f | grep -v -e /cache/ -e /code_cache/ | sort" | tr -d '\r' > "$O/$1.archivos"; }
igual() { # igual ETAPA: contra la etapa «antes»
  diff "$O/antes.fijo" "$O/$1.fijo" > "$O/$1.dif"
  # la 1.2.0 no tenía el permiso con que StradaAuto y StradaCaller se hablan: ganarlo es lo esperado, y nada más
  [ $VIEJA -gt 207 ] || sed -i -E '/^> com\.(stradacx5\.launcher com\.topwayllamadas\.app\.permission\.VIGILAR|topwayllamadas\.app com\.stradacx5\.launcher\.permission\.TEMA): granted=true$/d; /^[0-9,]+a[0-9,]+$/d' "$O/$1.dif"
  ok "$1: permisos, avisos, encima de otras apps y pantalla de inicio" [ ! -s "$O/$1.dif" ]
  [ $MODO = raiz ] || return 0
  for x in launcher ajustes; do python3 - "$O/antes.$x.xml" "$O/$1.$x.xml" "$x" > "$O/$1.$x.dif" <<'P'
import sys,xml.etree.ElementTree as E
def l(p):
    d={}
    for e in E.parse(p).getroot(): d[e.get('name')]=(e.tag,e.get('value') if e.get('value') is not None else (e.text or ''),tuple(sorted(x.text or '' for x in e)))
    return d
a,b=l(sys.argv[1]),l(sys.argv[2])
for k in a:
    if k not in b: print('SE PERDIÓ',k,a[k])
    elif a[k]!=b[k]: print('CAMBIÓ',k,a[k][1][:80],'→',b[k][1][:80])
for k in b:
    if k not in a: print('nuevo',k,b[k][1][:60])
P
  done
  ok "$1: el general de «Alertas con sonido» no se enciende solo" bash -c "! grep -q 'voces_on' '$O/$1.launcher.xml'"
  ok "$1: no se perdió ningún ajuste" bash -c "! grep -q 'SE PERDIÓ' '$O/$1.launcher.dif' '$O/$1.ajustes.dif'"
  for k in cx5_radio_favs aa_dock name lang premium_theme oil_last_km places theme obd_voice obd_alert_intake obd_alert_volt cx5_al_door road_alerts nav_voice welcome_voice ra_how oil_interval_km odo_base_km; do ok "$1: sigue igual «$k»" bash -c "! grep -qE '(SE PERDIÓ|CAMBIÓ) $k ' '$O/$1.launcher.dif'"; done
  for k in contactos volante colores fotos; do ok "$1: StradaCaller, sigue igual «$k»" bash -c "! grep -qE '(SE PERDIÓ|CAMBIÓ) $k ' '$O/$1.ajustes.dif'"; done; }
vive() { ok "$1: StradaAuto abierta" bash -c "adb shell pidof $S"; ok "$1: StradaCaller abre" bash -c "adb shell am start -W -n $C/.Principal | grep -q 'Status: ok'"; sleep 3; foto "$1-caller"; ok "$1: StradaCaller viva" bash -c "adb shell pidof $C"
  adb shell input keyevent HOME; sleep 3; foto "$1-auto"; adb logcat -d -s AndroidRuntime:E | grep -A12 FATAL > "$O/$1.cierres"; ok "$1: ningún cierre" [ ! -s "$O/$1.cierres" ]; adb logcat -c; }
etapa() { abre; vive "$1"; retrato "$1"; igual "$1"; }

nota "Android $(adb shell getprop ro.build.version.release | tr -d '\r'), tipo $(adb shell getprop ro.build.type | tr -d '\r'), ro.debuggable=$(adb shell getprop ro.debuggable | tr -d '\r')"
[ $MODO = raiz ] && { adb root >/dev/null; sleep 3; adb wait-for-device; }
for p in $S $C com.tw.bt; do adb uninstall $p >/dev/null 2>&1; done; adb shell wm density 240; adb logcat -c
pone "-r -g" a$VIEJA; pone -r sim; ok "partida: la app de Bluetooth simulada" bash -c "adb shell pm path com.tw.bt"; pone "-r -g" c$CALLER; ok "partida: $VIEJA y $CALLER" bash -c "[ $(cod $S) = $VIEJA ] && [ $(cod $C) = $CALLER ]"
if [ $MODO = raiz ]; then
  printf '%s' '<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><boolean name="nav_voice" value="false"/><boolean name="welcome_voice" value="true"/><int name="ra_how" value="2"/><boolean name="setup_done" value="true"/><string name="premium_theme">aauto</string><string name="map_home">com.waze</string><string name="theme">dark</string><string name="lang">es</string><string name="name">Prueba</string><int name="cx5_fuel" value="1"/><string name="cx5_radio_favs">[[8810,"Una"],[9550,"Dos"],[10110,"Tres"]]</string><string name="aa_dock">[["fn:radio",""],["fn:bt","Azul"],["fn:settings",""]]</string><boolean name="oil_on" value="true"/><float name="odo_base_km" value="50000.0"/><float name="oil_last_km" value="43500.0"/><float name="oil_interval_km" value="10000.0"/><boolean name="obd_voice" value="false"/><boolean name="obd_alert_intake" value="false"/><boolean name="obd_alert_volt" value="false"/><boolean name="cx5_al_door" value="'${PUERTAS:-false}'"/><boolean name="road_alerts" value="false"/></map>' > "$O/launcher.xml"
  printf '%s' '<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><boolean name="encendida" value="true"/><boolean name="contactos" value="true"/><boolean name="volante" value="false"/><int name="colores" value="2"/><boolean name="fotos" value="false"/><boolean name="diagnostico" value="true"/></map>' > "$O/ajustes.xml"
  for f in $S:launcher $C:ajustes; do p=${f%%:*}; adb shell am force-stop $p; adb push "$O/${f##*:}.xml" /data/local/tmp/x.xml >/dev/null; u=$(adb shell stat -c %u /data/data/$p | tr -d '\r'); adb shell "mkdir -p /data/data/$p/shared_prefs; cp /data/local/tmp/x.xml /data/data/$p/shared_prefs/${f##*:}.xml; chown -R $u:$u /data/data/$p/shared_prefs; chmod 771 /data/data/$p/shared_prefs; restorecon -R /data/data/$p"; done
fi
adb shell cmd package set-home-activity $M >/dev/null; for p in $S $C; do adb shell appops set $p SYSTEM_ALERT_WINDOW allow; done
adb shell cmd notification allow_listener $S/com.stradaos.launcher.MediaListener
abre; [ $MODO = usuario ] && { T=3 toca Español; T=4 toca Después; }
adb shell am start -n $C/.Principal >/dev/null; sleep 3; abre; vive partida; retrato antes; cat "$O/antes.fijo"

ok "sube a $NUEVA" pone -r a$NUEVA; ok "quedó $NUEVA" es $S $NUEVA
[ -z "${CALLER_NUEVA:-}" ] || { ok "sube StradaCaller a $CALLER_NUEVA" pone -r c$CALLER_NUEVA; ok "quedó $CALLER_NUEVA" es $C $CALLER_NUEVA; }; etapa sube-$NUEVA
ok "vuelta: $VIEJA como $VUELTA" pone -r a$VUELTA; ok "quedó $VUELTA" es $S $VUELTA
[ -z "${CALLER_VUELTA:-}" ] || { ok "vuelta de StradaCaller: $CALLER como $CALLER_VUELTA" pone -r c$CALLER_VUELTA; ok "quedó $CALLER_VUELTA" es $C $CALLER_VUELTA; }; etapa vuelta-$VUELTA
# la barra con NavRadio+, como en el carro: el botón del celular toma su puesto, y la versión vieja la vuelve a mostrar. Pide radio.apk y zlink.apk
# (build.sh); las capturas hay que mirarlas
if [ $MODO = raiz ] && [ -f "$V/radio.apk" ] && [ -f "$V/zlink.apk" ]; then
  # el primer puesto de la barra, en dos capturas
  puesto() { python3 - "$O"/*-$1.png "$O"/*-$2.png $3 <<'Q'
import sys
from PIL import Image, ImageChops
a,b=(Image.open(p).convert('L').crop((4,165,68,250)) for p in sys.argv[1:3])
n=sum(ImageChops.difference(a,b).histogram()[40:]); print(n); sys.exit((n<60)!=(sys.argv[3]=='igual'))
Q
  }
  X=/data/data/$S/shared_prefs/launcher.xml; lista() { adb shell cat $X | grep '"aa_dock"' | tr -d '\\'; }
  pone "-r -d" a$NUEVA && pone -r radio && pone -r zlink; ok "barra: quedó $NUEVA" es $S $NUEVA; ok "barra: NavRadio+ y ZLINK simuladas" bash -c "adb shell pm path com.navimods.radio && adb shell pm path com.zjinnova.zlink"; adb shell am force-stop $S
  adb shell "sed -i -e '/name=\"aa_dock\"/d' -e '/aa_celular_puesto/d' -e 's#</map>#<string name=\"dock_0\">app:com.navimods.radio/falso.A</string></map>#' $X"
  adb shell am broadcast -f 32 -n com.tw.bt/falso.R -a falso.CELULAR --es n "''" --es m "''" >/dev/null; abre; foto barra-sin-celular; ok "barra: sin celular, NavRadio+ sigue" bash -c "! adb shell cat $X | grep -q fn:celular"
  adb shell am broadcast -f 32 -n com.tw.bt/falso.R -a falso.CELULAR --es n "'Galaxy de Prueba'" --es m "00:00:0C:01:02:03" >/dev/null; adb shell am broadcast -a com.android.bt.connected >/dev/null; sleep 9; foto barra-con-celular
  ok "barra: el puesto cambia a la vista" puesto barra-sin-celular barra-con-celular distinto; L=$(lista); ok "barra: con celular, el botón toma su puesto" grep -q 'app:com.navimods.radio/falso.A&quot;,&quot;&quot;,&quot;fn:celular' <<< "$L"
  pone -r a$VUELTA; ok "barra: quedó $VUELTA" es $S $VUELTA; abre; foto barra-vuelta; if [ "${BOTON_VIEJA:-}" = true ]; then ok "barra: la versión vieja también muestra el botón" puesto barra-con-celular barra-vuelta $([ ${VUELTA_ES:-$VIEJA} -lt 252 ] && [ $NUEVA -ge 252 ] && echo distinto || echo igual); else ok "barra: la versión vieja muestra NavRadio+" puesto barra-sin-celular barra-vuelta igual; fi; ok "barra: al volver, la lista sigue igual" [ "$(lista)" = "$L" ]
  pone "-r -d" a$NUEVA; ok "barra: quedó $NUEVA otra vez" es $S $NUEVA; abre; sleep 5; foto barra-sube-otra-vez; ok "barra: y la nueva, el botón" puesto barra-con-celular barra-sube-otra-vez igual; ok "barra: y al subir otra vez" [ "$(lista)" = "$L" ]
elif [ $MODO = raiz ]; then nota "barra: SIN PROBAR, faltan radio.apk y zlink.apk en $V"
fi
echo "bien $(grep -c ^BIEN "$R") · fallas $(grep -c ^FALLA "$R")" | tee -a "$R"
[ "$(grep -c ^FALLA "$R")" = 0 ]
