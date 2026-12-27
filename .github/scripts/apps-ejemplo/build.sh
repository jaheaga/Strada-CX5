#!/bin/bash
# App inventada para las capturas de promoción. Uso: build.sh SALIDA.apk PAQUETE NOMBRE DIBUJO.png ICONO.png COLOR
set -e
OUTAPK=$1; PKGN=$2; NOM=$3; IMG=$4; ICO=$5; COL=$6; D=$(cd "$(dirname "$0")" && pwd)
SDK=${ANDROID_HOME:-$ANDROID_SDK_ROOT}; BT=$(ls -d $SDK/build-tools/* | sort -V | tail -1); JAR=$(ls -d $SDK/platforms/android-* | sort -V | tail -1)/android.jar
W=$(mktemp -d); mkdir -p $W/c $W/dex $W/res/drawable-nodpi $W/res/values $W/assets; cp "$IMG" $W/assets/v.png; cp "$ICO" $W/res/drawable-nodpi/ic.png
echo "<resources><style name=\"T\" parent=\"@android:style/Theme.Material.NoActionBar\"><item name=\"android:colorPrimary\">$COL</item><item name=\"android:colorPrimaryDark\">$COL</item><item name=\"android:windowBackground\">@android:color/black</item></style></resources>" > $W/res/values/v.xml
cat > $W/AndroidManifest.xml <<X
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.ejemplo.app" android:versionCode="1" android:versionName="1"><uses-sdk android:minSdkVersion="24" android:targetSdkVersion="30"/>
<application android:label="$NOM" android:icon="@drawable/ic" android:theme="@style/T" android:resizeableActivity="true"><activity android:name="com.ejemplo.app.A" android:exported="true"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity></application></manifest>
X
javac -source 8 -target 8 -nowarn -bootclasspath $JAR -d $W/c $D/A.java 2>&1 | grep -v "^warning\|^Note\|^[0-9]* warn" || true
$BT/d8 --min-api 24 --lib $JAR --output $W/dex $(find $W/c -name '*.class'); $BT/aapt2 compile --dir $W/res -o $W/r.zip
$BT/aapt2 link -o $W/a.apk -I $JAR --manifest $W/AndroidManifest.xml --rename-manifest-package $PKGN -A $W/assets $W/r.zip
(cd $W/dex && zip -q $W/a.apk classes.dex)
keytool -genkeypair -keystore $W/k.jks -storepass ejemplo -keypass ejemplo -alias a -keyalg RSA -keysize 2048 -validity 3650 -dname CN=ejemplo 2>/dev/null
$BT/zipalign -f 4 $W/a.apk $W/b.apk; $BT/apksigner sign --ks $W/k.jks --ks-pass pass:ejemplo --out "$OUTAPK" $W/b.apk; echo "app de ejemplo: $PKGN ($NOM)"
