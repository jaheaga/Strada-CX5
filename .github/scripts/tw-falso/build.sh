#!/bin/bash
# Compila la app falsa del servicio de comandos TW com.tw.service.xt (solo regresión, 2.55.2, Phil). Uso: build.sh SALIDA.apk [PAQUETE]  (PAQUETE: com.tw.bt = la app Bluetooth de la TW)
set -e
OUTAPK=$1; PKGN=$2; D=$(cd "$(dirname "$0")" && pwd)
SDK=${ANDROID_HOME:-$ANDROID_SDK_ROOT}; BT=$(ls -d $SDK/build-tools/* | sort -V | tail -1)
JAR=$(ls -d $SDK/platforms/android-* | sort -V | tail -1)/android.jar
W=$(mktemp -d); mkdir -p $W/c $W/dex
javac -source 8 -target 8 -nowarn -bootclasspath $JAR -d $W/c $D/CommandService.java 2>&1 | grep -v "^warning\|^Note" || true
$BT/d8 --min-api 21 --lib $JAR --output $W/dex $(find $W/c -name '*.class')
$BT/aapt2 link -o $W/a.apk -I $JAR --manifest $D/AndroidManifest.xml ${PKGN:+--rename-manifest-package $PKGN}
(cd $W/dex && zip -q $W/a.apk classes.dex)
keytool -genkeypair -keystore $W/k.jks -storepass twfalso -keypass twfalso -alias a -keyalg RSA -keysize 2048 -validity 3650 -dname CN=tw 2>/dev/null
$BT/zipalign -f 4 $W/a.apk $W/b.apk
$BT/apksigner sign --ks $W/k.jks --ks-pass pass:twfalso --min-sdk-version 21 --out "$OUTAPK" $W/b.apk
echo "app falsa TW: $OUTAPK"
