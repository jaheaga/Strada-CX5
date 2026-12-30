# Ramas de StradaAuto

- `cx5`: la principal. Solo recibe pull requests revisados y con la compilación y el emulador en verde, corridos en un
  computador propio: GitHub solo compila lo que se publica.
- `feat/<área>-…`, `fix/<área>-…`, `refactor/…`, `chore/…`: una sola cosa por rama; se borran al unirlas. Áreas: carro, radio, sonido, tema, mapa, perilla.
- `hotfix/…`: sale de la última etiqueta, solo si falla una versión publicada y `cx5` ya tiene cosas sin probar en el carro.
- `sync/upstream-X.Y.Z`: trae los cambios de StradaOS con un merge, antes de cada etiqueta.
- `aporte/…`: sale de `upstream/main` con lo que se ofrece a StradaOS. Nunca se une a `cx5`.
- `prueba/…`: `cx5` más las ramas que se prueban juntas en el carro. Desechable: los arreglos van a su rama.

Las ramas no cambian `versionCode`, `versionName` ni las notas de versión: eso se hace al preparar el APK para el carro. Cada área vive en sus
propios archivos y deja en `Main.java` solo ganchos cortos. La etiqueta `vX.Y.Z` se pone sobre `cx5` después de la prueba en el carro.

Lo demás, en [reglas.md](reglas.md).
