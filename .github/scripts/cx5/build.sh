#!/bin/bash
# Compila las apps simuladas de la CX-5, todas del mismo código y con otro paquete. Uso: build.sh CARPETA ["PAQUETE Nombre" de otra más]
set -e
OUT=$1; mkdir -p "$OUT"; D=$(cd "$(dirname "$0")" && pwd)
SDK=${ANDROID_HOME:-$ANDROID_SDK_ROOT}; BT=$(ls -d $SDK/build-tools/* | sort -V | tail -1); JAR=$(ls -d $SDK/platforms/android-3[0-9] | sort -V | tail -1)/android.jar
W=$(mktemp -d); mkdir -p $W/c $W/dex
javac -source 8 -target 8 -nowarn -bootclasspath $JAR -d $W/c $D/*.java
$BT/d8 --min-api 28 --lib $JAR --output $W/dex $(find $W/c -name '*.class')
keytool -genkeypair -keystore $W/k.jks -storepass simulada -keypass simulada -alias a -keyalg RSA -keysize 2048 -validity 3650 -dname CN=cx5 2>/dev/null
while read -r P L; do
  [ -n "$P" ] || continue
  sed "s/ETIQUETA/$L/" $D/AndroidManifest.xml > $W/AndroidManifest.xml
  # algunas traen un ícono inventado (nunca el logo de verdad: esto es público), en iconos/PAQUETE
  rm -rf $W/a.apk $W/res.zip; I=$D/iconos/$P; [ -d "$I" ] && $BT/aapt2 compile --dir "$I" -o $W/res.zip
  [ -d "$I/mipmap-anydpi-v26" ] && sed -i 's/<application /<application android:icon="@mipmap\/ic" /' $W/AndroidManifest.xml
  $BT/aapt2 link -o $W/a.apk $([ -f $W/res.zip ] && echo $W/res.zip) -I $JAR --manifest $W/AndroidManifest.xml --rename-manifest-package $P --rename-resources-package $P
  (cd $W/dex && zip -q $W/a.apk classes.dex)
  $BT/zipalign -f 4 $W/a.apk $W/b.apk; $BT/apksigner sign --ks $W/k.jks --ks-pass pass:simulada --out "$OUT/$P.apk" $W/b.apk
done <<L
${2:-}
com.waze Waze
com.tw.bt Bluetooth
com.tw.service Servicio
com.tw.service.xt Comandos
com.navimods.radio NavRadio+
com.google.android.projection.gearhead Android Auto
com.google.android.apps.youtube.music YouTube Music
L
ls "$OUT"
