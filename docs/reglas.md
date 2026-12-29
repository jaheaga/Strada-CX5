# Reglas de StradaAuto

Complementan [CONTRIBUTING.md](../CONTRIBUTING.md) y [ramas.md](ramas.md). Valen para lo que agrega este fork.

## Código
- Cada función vive en su propio archivo; en `Main.java` quedan solo ganchos cortos. Un archivo del fork que pase de unas 350 líneas se parte por función.
- No duplicar: antes de escribir un ayudante se busca si ya existe. Se une solo lo que es de verdad igual.
- No se mueve ni se reformatea código de StradaOS: complicaría traer sus versiones.
- API 16 con `SDK_INT`, Java 8 sin lambdas, textos por `I18n` y sin dependencias nuevas.
- Un refactor no cambia comportamiento, y va en su propia rama.

## Carro
- Al carro solo salen las órdenes de `MazdaOptions.allowed()` y las del Bose. Nunca frenado, punto ciego, carril, límite, luces altas ni restablecer; el código `0x14`, jamás.
- Qué carro es y qué tiene lo dice `CarProfile`; lo propio de un carro pregunta ahí (`has`). Sin la caja 558, o si el VIN dice otra marca, no sale nada hacia el carro; escogerlo a mano nunca lo permite.
- Del VIN solo se guarda la marca. Lo común a los carros va en archivos `Car*`; lo del Mazda, en `Mazda*`.
- Los ajustes se cambian solo con el carro detenido, uno a la vez, y se muestra lo que confirma el carro.
- Nada se dibuja encima de la cámara de reversa.
- Lo que no se ha comprobado en el carro lo dice, en la pantalla o en el PR.

## Pantalla
- Se entiende de un vistazo y nada queda escondido en toques sostenidos.
- 48 dp o más por botón. No se mueven bajo el dedo: el espacio de los avisos está reservado.
- Todo se puede usar con la perilla.
- Contraste de 4,5 en texto y 3 en íconos, en oscuro y en claro. La letra grande no corta palabras ni datos.
- Sin dato, «—»; nunca uno inventado ni viejo. Un dato, en un solo sitio.
- El rojo, para lo elegido, lo principal y lo grave.

## Antes de unir a `cx5`
- [ ] Una sola cosa por PR: qué cambia, cómo se probó y qué falta probar en el carro.
- [ ] Compilación y emulador en verde, con el resumen leído y las capturas miradas en oscuro y en claro.
- [ ] Una prueba nueva en `.github/scripts/cx5/recorrido.sh` para lo que cambió. No se quitan ni se aflojan comprobaciones para que pase.
- [ ] Revisión hecha por alguien distinto de quien lo escribió, sin fallas pendientes.
- [ ] Sin llaves, claves, registros, placas, VIN, teléfonos ni ubicaciones.
