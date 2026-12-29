<img src="app/src/main/res/drawable-xxxhdpi/ic_launcher.png" width="96" height="96" alt="StradaAuto">

# StradaAuto

**Español** · [English](README.en.md)

**StradaAuto es un fork no oficial de [StradaOS](https://github.com/lordnordic-debug/StradaOS)**, la pantalla de inicio libre y sin anuncios para las pantallas Android de los carros. Modifica la app original para que también lea información del carro directamente de la red CAN de un Mazda, por medio de la caja CAN de la pantalla.

> [!IMPORTANT]
> - **La app oficial es StradaOS**, de [lordnordic-debug](https://github.com/lordnordic-debug). Si no tienes un carro y una pantalla como estos, usa esa: [repositorio](https://github.com/lordnordic-debug/StradaOS), [Google Play](https://play.google.com/store/apps/details?id=com.stradaos.launcher) o [stradaos.org](https://stradaos.org/).
> - **StradaAuto no vende nada ni recibe donaciones.** Si te sirve, apoya al proyecto principal: [Ko-fi](https://ko-fi.com/stradaos) o [GitHub Sponsors](https://github.com/sponsors/lordnordic-debug).
> - No está afiliado a StradaOS, a Mazda ni a Topway.

## Para qué existe

1. **Leer el carro.** Mostrar en la pantalla lo que el Mazda ya informa por CAN, sin depender solo del escáner.
2. **Arreglar y devolver.** Corregir aquí las fallas que encuentro usándolo a diario y, si también afectan a StradaOS, reportarlas allá con el arreglo.

## Qué agrega a StradaOS

- **Datos del Mazda por CAN:** puertas, luces, temperatura del motor y consumo, con avisos por voz.
- **Ajustes del carro:** seguros, luces y tablero, solo con el carro detenido. Las ayudas de manejo, como el frenado y el carril, son solo para ver.
- **Fallas de todo el carro** con un escáner OBD-II: dice qué parte es. Solo lee; no borra códigos.
- **Radio de la pantalla Topway:** dial, favoritas y logos de emisoras de Bogotá y la Sabana.
- **Fuente de sonido:** Bluetooth, radio o tu app de música, a un toque.
- **Sonido Bose:** CenterPoint y AudioPilot.
- **Waze o Google Maps** dentro de la pantalla de inicio, y manejo con la perilla.

El detalle de cada versión está en [Releases](https://github.com/jaheaga/StradaAuto/releases). Todo lo demás (mapas, temas, música, escáner) viene de StradaOS.

## En qué carro funciona

Está hecho y probado en **un solo carro**: Mazda CX-5 Grand Touring 2.5 AWD 2019, con pantalla **Topway TS10S** (Android 12) y su caja CAN. En otro carro o pantalla puede no funcionar. Las órdenes al carro solo se habilitan cuando la app reconoce esa caja CAN.

Se instala como cualquier app, con el APK de [Releases](https://github.com/jaheaga/StradaAuto/releases/latest). No está en Google Play.

> [!WARNING]
> Es un proyecto personal, sin garantía. Úsalo bajo tu responsabilidad y no lo manipules mientras conduces.

## Lo que se devuelve a StradaOS

Los reportes y arreglos que sirven para todos se envían al proyecto original. Por ejemplo, que la última canción del Bluetooth no tape a la que está sonando en pantallas Topway ([#162](https://github.com/lordnordic-debug/StradaOS/issues/162)) ya salió en StradaOS 2.57.0. Los demás están en [este listado](https://github.com/lordnordic-debug/StradaOS/issues?q=author%3Ajaheaga).

Dónde reportar una falla:
- **Pasa también en StradaOS:** en [StradaOS](https://github.com/lordnordic-debug/StradaOS/issues).
- **Solo pasa en StradaAuto**, o tiene que ver con el Mazda: no la reportes en StradaOS, porque no es de ellos. Se corrige en este repositorio.

Cómo se trabaja en este repositorio: [ramas](docs/ramas.md) y [reglas](docs/reglas.md).

## Licencia y créditos

[GNU GPL v3.0](LICENSE), la misma de StradaOS. StradaOS lo creó y lo mantiene [lordnordic-debug](https://github.com/lordnordic-debug), con el aporte de [muchas personas](https://github.com/lordnordic-debug/StradaOS#-apoya-el-proyecto).

Este fork también usa ideas y código de [LiteDash](https://github.com/IrvingGuerra/litedash) (GPL-3.0) y datos de [OBDb](https://github.com/OBDb) (CC BY-SA 4.0). Los créditos de mapas, clima y demás componentes están en el [README de StradaOS](https://github.com/lordnordic-debug/StradaOS#-licencia-y-créditos). Los logos de las emisoras son marcas de sus dueños y aquí solo las identifican.

La privacidad se explica en [PRIVACY.md](PRIVACY.md). Buena parte del código de este fork se escribe con ayuda de Claude Code.
