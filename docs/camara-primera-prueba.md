# Cámara VIOFO: primera prueba con la de verdad

En el emulador nunca se vio imagen. El reproductor de Android 12 se conecta por TCP, le llega video y se queda «preparando». No se sabe por qué, ni si pasa igual con la cámara. Por eso primero va VLC, y nuestra pantalla después.

Todo con el carro **quieto y en parqueo**.

## 1. Preparar
1. En la A119 Mini 2, mantener REC y Wi-Fi hasta que entre a **Wi-Fi Station**, en el punto de acceso del celular.
2. Conectar la unidad al mismo punto de acceso.
3. Anotar la dirección (IP) que muestra la pantalla de la cámara.

## 2. VLC en el celular
VLC › Red › abrir, en este orden, hasta que una dé imagen:
1. `rtsp://IP`
2. `rtsp://IP/xxx.mov`

Esperar 40 segundos en cada una.

Anotar:
- Cuál dirección sirvió.
- El códec y el tamaño: con el video andando, en la información de pistas (H.264 o H.265).
- Cuánto tardó la primera imagen.
- El retraso: mover la mano delante de la cámara y contar los segundos.
- Si la cámara **sigue grabando** mientras se mira.

**Si ninguna da imagen, parar aquí.** El problema es la cámara o la red, no StradaAuto. Un celular que comparte internet puede no dejar que los aparatos conectados se vean entre ellos. Que sirva en el celular tampoco asegura que sirva en la unidad: eso lo dice el paso 3.

## 3. VLC en la unidad
Instalar VLC en la unidad solo con permiso del dueño. Abrir la dirección que sirvió y anotar lo mismo.

- Sirve en el celular y no en la unidad: el punto de acceso no deja que se vean entre ellos, o la unidad no puede con ese códec. Anotar el mensaje de VLC y parar.
- Da imagen: seguir.

## 4. Nuestra pantalla
1. Cerrar VLC.
2. Poner **música** del celular y dejarla sonando.
3. Ajustes › Conexión › Cámara frontal › Ver la cámara. Esperar 40 segundos.
4. Anotar: si hubo imagen, cuánto tardó, y si la **música se cortó**.
5. Con imagen: poner reversa. La nuestra se tiene que cerrar y verse la de atrás.

Si hay conexión ADB, guardar el registro de esos 40 segundos (`StradaCamara`, `NuPlayer`, `RTSPSource`, `ARTPConnection`). Lleva la dirección de la cámara: no se publica.

## Cuándo parar
- La música se corta o sale «La cámara tumbó el reproductor de Android»: **no repetir**. A la segunda vez, la cámara queda apagada sola.
- La cámara deja de grabar mientras se mira: no usarla así.
- VLC da imagen en la unidad y la nuestra no, en dos intentos: parar. La salida sería un lector de video propio, que es un trabajo más grande y se decide con el dueño.

No sirve para dar reversa ni para mirarla andando: el video llega tarde.
