<img src="app/src/main/res/drawable-xxxhdpi/ic_launcher.png" width="96" height="96" alt="StradaAuto">

# StradaAuto

[Español](README.md) · **English**

**StradaAuto is an unofficial fork of [StradaOS](https://github.com/lordnordic-debug/StradaOS)**, the free, ad-free, open-source launcher for Android car screens. It modifies the original app so it can also read vehicle data directly from a Mazda's CAN network, through the head unit's CAN box.

> [!IMPORTANT]
> - **The official app is StradaOS**, by [lordnordic-debug](https://github.com/lordnordic-debug). Unless you have the same car and screen, use that one: [repository](https://github.com/lordnordic-debug/StradaOS), [Google Play](https://play.google.com/store/apps/details?id=com.stradaos.launcher) or [stradaos.org](https://stradaos.org/en/).
> - **StradaAuto sells nothing and takes no donations.** If it helps you, please support the main project: [Ko-fi](https://ko-fi.com/stradaos) or [GitHub Sponsors](https://github.com/sponsors/lordnordic-debug).
> - It is not affiliated with StradaOS, Mazda or Topway.

## Why it exists

1. **Read the car.** Show what the Mazda already reports over CAN, without relying only on an OBD scanner.
2. **Fix and give back.** Fix the bugs I find in daily use here and, when they affect StradaOS too, report them upstream with the fix.

## What it adds to StradaOS

- **Mazda data over CAN:** doors, lights, engine temperature and fuel economy, with voice alerts.
- **Car settings:** locks, lights and dashboard, only while parked. Driver assistance settings, such as braking and lane keeping, are view-only.
- **Fault codes for the whole car** with an OBD-II scanner, saying which part is affected. Read-only; it never clears codes.
- **Topway radio:** dial, favourites and logos for stations around Bogotá, Colombia.
- **Sound source:** Bluetooth, radio or your music app, one tap away.
- **Bose sound:** CenterPoint and AudioPilot.
- **Waze or Google Maps** inside the home screen, and rotary knob control.

See [Releases](https://github.com/jaheaga/StradaAuto/releases) for each version. Everything else (maps, themes, music, scanner) comes from StradaOS.

## Supported car

Built for and tested on **a single car**: a 2019 Mazda CX-5 Grand Touring 2.5 AWD with a **Topway TS10S** screen (Android 12) and its CAN box. It may not work on anything else. Commands to the car are only enabled when the app recognises that CAN box.

It installs like any other app, using the APK from [Releases](https://github.com/jaheaga/StradaAuto/releases/latest). It is not on Google Play.

> [!WARNING]
> This is a personal project with no warranty. Use it at your own risk and don't operate it while driving.

## What goes back to StradaOS

Reports and fixes that help everyone are sent to the original project. For example, stopping the last Bluetooth song from covering the one that is playing on Topway screens ([#162](https://github.com/lordnordic-debug/StradaOS/issues/162)) shipped in StradaOS 2.57.0. The rest are in [this list](https://github.com/lordnordic-debug/StradaOS/issues?q=author%3Ajaheaga).

Where to report a problem:
- **It also happens in StradaOS:** at [StradaOS](https://github.com/lordnordic-debug/StradaOS/issues).
- **It only happens in StradaAuto**, or involves the Mazda: please don't report it to StradaOS, since it isn't theirs. It gets fixed in this repository.

## Licence and credits

[GNU GPL v3.0](LICENSE), the same as StradaOS. StradaOS was created and is maintained by [lordnordic-debug](https://github.com/lordnordic-debug), with help from [many people](https://github.com/lordnordic-debug/StradaOS#-apoya-el-proyecto).

This fork also uses ideas and code from [LiteDash](https://github.com/IrvingGuerra/litedash) (GPL-3.0) and data from [OBDb](https://github.com/OBDb) (CC BY-SA 4.0). Credits for maps, weather and other components are in the [StradaOS README](https://github.com/lordnordic-debug/StradaOS#-licencia-y-créditos). Station logos are trademarks of their owners and are used only to identify them.

See [PRIVACY.md](PRIVACY.md) for privacy. Much of this fork's code is written with help from Claude Code.
