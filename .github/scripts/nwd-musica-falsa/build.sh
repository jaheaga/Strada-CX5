#!/bin/bash
# Compila la «Música» de fábrica NWD falsa com.nwd.android.music.ui (solo regresión, 2.56.1, Jeffer). Uso: build.sh SALIDA.apk [PAQUETE]  (otro PAQUETE = una pantalla que NO tiene esa app)
set -e
OUTAPK=$1; PKGN=$2; D=$(cd "$(dirname "$0")" && pwd)
SDK=${ANDROID_HOME:-$ANDROID_SDK_ROOT}; BT=$(ls -d $SDK/build-tools/* | sort -V | tail -1)
JAR=$(ls -d $SDK/platforms/android-* | sort -V | tail -1)/android.jar
W=$(mktemp -d); mkdir -p $W/c $W/dex
javac -source 8 -target 8 -nowarn -bootclasspath $JAR -d $W/c $D/*.java 2>&1 | grep -v "^warning\|^Note" || true
$BT/d8 --min-api 21 --lib $JAR --output $W/dex $(find $W/c -name '*.class')
$BT/aapt2 link -o $W/a.apk -I $JAR --manifest $D/AndroidManifest.xml ${PKGN:+--rename-manifest-package $PKGN}
(cd $W/dex && zip -q $W/a.apk classes.dex)
keytool -genkeypair -keystore $W/k.jks -storepass nwdmfalso -keypass nwdmfalso -alias a -keyalg RSA -keysize 2048 -validity 3650 -dname CN=nwdm 2>/dev/null
$BT/zipalign -f 4 $W/a.apk $W/b.apk
$BT/apksigner sign --ks $W/k.jks --ks-pass pass:nwdmfalso --min-sdk-version 21 --out "$OUTAPK" $W/b.apk
echo "música NWD falsa: $OUTAPK"
