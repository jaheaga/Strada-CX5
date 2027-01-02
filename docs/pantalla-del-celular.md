# Pantalla del celular: qué habla la app del celular

Sale solo de nuestro código (GPL): `Link.java`, `LinkServer.java`, `LinkDecoder.java` y el celular simulado `.github/scripts/link-falso.py`. StradaOS Link es cerrada y su licencia prohíbe descompilarla; no se abrió.

## ¿Se conecta StradaOS Link con StradaAuto?

- **De nuestro lado no hay impedimento.** Quien se identifica es el celular: firma un número al azar y la pantalla lo revisa con la llave pública oficial, que sigue igual en `Link.java`. La pantalla no manda ninguna firma, ni su paquete, ni su versión.
- **Lo que la app alcanza a ver de la pantalla:** la versión del protocolo (1), el tamaño, lo que sabe hacer, un número al azar por arranque y el nombre. El nombre es lo único que cambió: antes «StradaOS», ahora «StradaAuto».
- **No se sabe** si la app revisa ese nombre. `link/README.md` dice «solo se empareja con StradaOS oficial» y en el protocolo no se ve con qué lo haría. Falta probarlo con un celular.

## Lo que tendría que hacer una app propia

1. **Buscar la pantalla:** UDP 47321, texto UTF-8 separado por saltos de línea. Manda `SOSL / 1 / PROBE` por difusión, o espera el aviso de cada 2 s: `SOSL / 1 / HERE / puerto / nombre / id`.
2. **Conectarse:** TCP 47322; la pantalla es el servidor y atiende un solo celular. Cada mensaje: tipo (1 byte), largo (4, big endian) y datos; 4 MB como máximo. Si pasan 9 s sin recibir nada, la pantalla corta.
3. **Saludo:** recibe `CHALLENGE` (versión, 32 bytes al azar, ancho y alto, nombre, capacidades) y responde `AUTH` (versión, versión de la app, nombre del celular, firma, capacidades). La firma es SHA256withRSA sobre `SOSL1` + los 32 bytes + el nombre del celular. Llega `WELCOME`, o `REJECT` con el motivo: 1 firma, 2 versión, 3 ocupada.
4. **Video:** H.264 en Annex B. `CONFIG` (ancho, alto, SPS y PPS) y luego `FRAME` (bandera de cuadro clave, tiempo en µs, cuadro). Un `CONFIG` nuevo cada vez que gire o cambie de tamaño.
5. **Obedecer:** `VIEW` (0 = no mandar video), `KEYFRAME` (mandar un cuadro clave), `FPS` (30, 24, 20 o 15) y `DEC_FAIL` (bajar el tamaño).
6. **Seguir vivo:** contestar cada `PING` con un `PONG` con los mismos 8 bytes. `BYE` termina.
7. **Opcional, tocar el celular desde la pantalla:** anunciar `CAP_TOUCH`, informar con `CTRL` y ejecutar `TOUCH` y `KEY`. Para girarlo: `CAP_ROTATE`, `ORIENT` y `ROTATE`.

El sonido no va por aquí: sigue por el Bluetooth.

**Lo que habría que decidir antes:** hoy la pantalla solo acepta la llave de StradaOS Link. Una app nuestra necesitaría su propia llave, y StradaAuto tendría que aceptarla además de la oficial. No se ha hecho nada de esto.
