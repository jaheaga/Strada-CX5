#!/bin/bash
# Compila la app de fábrica falsa (solo regresión, 2.56). Uso: build.sh SALIDA.apk
set -e
OUTAPK=$1; D=$(cd "$(dirname "$0")" && pwd)
SDK=${ANDROID_HOME:-$ANDROID_SDK_ROOT}; BT=$(ls -d $SDK/build-tools/* | sort -V | tail -1)
JAR=$(ls -d $SDK/platforms/android-* | sort -V | tail -1)/android.jar
W=$(mktemp -d); mkdir -p $W/c $W/dex
javac -source 8 -target 8 -nowarn -bootclasspath $JAR -d $W/c $D/*.java 2>&1 | grep -v "^warning\|^Note" || true
$BT/d8 --min-api 16 --lib $JAR --output $W/dex $(find $W/c -name '*.class')
$BT/aapt2 link -o $W/a.apk -I $JAR --manifest $D/AndroidManifest.xml
(cd $W/dex && zip -q $W/a.apk classes.dex)
keytool -genkeypair -keystore $W/k.jks -storepass fabrica -keypass fabrica -alias a -keyalg RSA -keysize 2048 -validity 3650 -dname CN=fabrica 2>/dev/null
$BT/zipalign -f 4 $W/a.apk $W/b.apk
$BT/apksigner sign --ks $W/k.jks --ks-pass pass:fabrica --min-sdk-version 16 --out "$OUTAPK" $W/b.apk
echo "app de fábrica falsa: $OUTAPK"
