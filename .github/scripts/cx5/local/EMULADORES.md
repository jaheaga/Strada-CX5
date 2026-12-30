# Pruebas y emuladores en un computador propio

GitHub solo compila lo que se publica. Las pruebas se corren así, en Linux con aceleración KVM:

```sh
export ANDROID_HOME=…            # el SDK, con cmdline-tools, platform-tools, emulator, build-tools, platforms y las imágenes de abajo
./emuladores.sh crear pruebas    # una sola vez
./probar.sh auto CARPETA         # StradaAuto: pruebas de lógica y recorrido completo, más de una hora
```

Las ramas con StradaMobile necesitan además `zbarimg` (en Ubuntu, el paquete `zbar-tools`) y el módulo `cryptography` de Python. `probar.sh` revisa que estén antes de empezar.

`probar.sh` compila lo que haya en CARPETA, abre un emulador **que borra antes**, corre el recorrido y deja `resultado.txt`, `recorrido.log` y `capturas/` en `~/stradaauto-pruebas` (o en `STRADA_SALIDA`). Sale bien solo si no hubo ninguna falla; las capturas hay que mirarlas. Pide 12 GB de memoria libres. Con `caller` y `conjunta` prueba StradaCaller, que está en otro repositorio.

Imágenes: `system-images;android-31;default;x86_64` para el carro y `system-images;android-37.0;default;x86_64` para el celular.

| Cuál | Android | Pantalla | Puerto |
|---|---|---|---|
| `carro` | 12 | 1920x720 | 5590 |
| `pruebas` | 12 | igual al carro | 5596 |
| `celular` | 17 | 1080x2640 | 5592 |

Se manejan con `emuladores.sh crear|abrir|cerrar|ver`. Con varios abiertos, siempre `adb -s emulator-…`, y nunca `adb kill-server`, que corta las demás pruebas.

## Carro: sin barra de botones ni muesca

Los recorridos tocan puntos fijos de una pantalla de 1920x720 completa. Con un perfil de celular, como el del Pixel 5, salen la barra de botones de Android y una franja negra, los toques caen en otro sitio y casi todo «falla». Por eso se crea sin perfil, con `hw.mainKeys=yes` y densidad 160; las pruebas ponen la de la unidad (`wm density 240`).

**Comprobar:** `adb -s emulator-5590 shell dumpsys window | grep -oE "ITYPE_(STATUS|NAVIGATION)_BAR frame=.*"` muestra la barra de estado (STATUS) y ninguna NAVIGATION.

**Si uno creado con ese perfil sigue con la franja**, quitarla y reiniciarlo:
`adb -s emulator-5590 shell "cmd overlay disable com.android.internal.emulation.pixel_5; cmd overlay disable com.android.systemui.emulation.pixel_5"`

## Celular: las miniaturas van apagadas

Al salir de cualquier app, Android guarda una miniatura de la ventana. Con esta imagen y el emulador 36.6.11 eso tumba el sistema: `Assertion failed: !rcEnc->featureInfo()->hasReadColorBufferDma`, en `system_server`. Es del emulador, no de las apps.

Se arregla con un paquete fijo, `/product/overlay/sinminiaturas.apk`, que pone `config_disableTaskSnapshots` en verdadero. En «Recientes» las apps salen sin foto; lo demás queda igual. Vive en la capa escribible del sistema, así que después de ponerlo el celular **siempre** se abre con `-writable-system`, como hace `emuladores.sh abrir celular`.

Hay que ponerlo al crear el celular y cada vez que se borre con `-wipe-data`:

1. Hacer el paquete, en una carpeta vacía, con `B=$ANDROID_HOME/build-tools/36.0.0`:

   ```sh
   mkdir -p res/values
   echo '<resources><bool name="config_disableTaskSnapshots">true</bool></resources>' > res/values/c.xml
   echo '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="local.sinminiaturas"><application android:hasCode="false"/><overlay android:targetPackage="android" android:isStatic="true" android:priority="99"/></manifest>' > AndroidManifest.xml
   $B/aapt2 compile --dir res -o r.zip
   $B/aapt2 link -o u.apk -I $ANDROID_HOME/platforms/android-36/android.jar --manifest AndroidManifest.xml --min-sdk-version 30 --target-sdk-version 34 r.zip
   $B/zipalign -f 4 u.apk sinminiaturas.apk
   keytool -genkeypair -keystore k.jks -storepass prueba -keypass prueba -alias a -keyalg RSA -dname CN=prueba
   $B/apksigner sign --ks k.jks --ks-pass pass:prueba sinminiaturas.apk
   ```

2. Abrirlo con `emuladores.sh abrir celular` y esperar a que arranque. Luego, con `A="adb -s emulator-5592"`:

   ```sh
   $A root; $A remount; $A reboot        # la primera vez pide reiniciar; esperar a que arranque
   $A root; $A remount
   $A push sinminiaturas.apk /product/overlay/
   $A shell "chmod 644 /product/overlay/sinminiaturas.apk; sync"; $A reboot
   ```

**Comprobar:** `adb -s emulator-5592 shell cmd overlay lookup android android:bool/config_disableTaskSnapshots` debe decir `true`.

**Capturas:** `adb exec-out screencap` falla por lo mismo. Sirve `adb -s emulator-5592 emu screenrecord screenshot CARPETA`.

**Cámara, sin resolver:** en un emulador la cámara simulada quedó en negro tras abrirla una vez, y en una copia igual funcionó. Para probar la cámara, usar un emulador recién creado o un celular real.
