<div align="center">

<img src="assets/logo.png" alt="FreeLift logo" width="140">

# FreeLift

**Simple 5×5 strength logging. Free for everyone.**

A free, ad-free strength training log for 5×5 and barbell programs.
No account. No ads. No internet permission.

[![Download latest APK](https://img.shields.io/badge/Download-Latest_APK-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/studio-eaglestone/free-lift/releases/latest)

[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![License: PolyForm Strict 1.0.0](https://img.shields.io/badge/License-PolyForm_Strict_1.0.0-blue)](LICENSE)
[![No internet permission](https://img.shields.io/badge/Internet-no_permission-lightgrey)](docs/privacy.md)

[Install](#install) · [User Manual](https://github.com/studio-eaglestone/free-lift/wiki) · [Roadmap](ROADMAP.md) · [Docs](#docs) · [Issues](#issues) · [Support](#support) · [License](#license)

</div>

---

## Install

**Android 8.0 or newer is required.** FreeLift is installed directly from GitHub Releases, not an app store.

1. On your phone, open the [latest release](https://github.com/studio-eaglestone/free-lift/releases/latest). Early `v0.x` releases are marked **Pre-release**; if the link opens the Releases page, open the newest pre-release.
2. Download `FreeLift-v<version>.apk`.
3. Open the downloaded APK. If Android blocks the install, allow **Install unknown apps** for the app that opened it (your browser or file manager).
4. Tap **Install**.

The release also includes `FreeLift-v<version>.apk.sha256` so you can check the downloaded APK's SHA-256 hash.

## Why FreeLift exists

We believe strength training should be simple and open to everyone.

FreeLift brings the basics together in one free app: your program, your exercises, a rest timer, a plate calculator, and progress graphs. There are no accounts and no ads, and your records stay on your device.

The goal is simple — **let everyone enjoy lifting, for free.**

## Status

FreeLift is in early development (v0.1.0, Android 8.0+). The app runs fully on your device. Releases before v1.0 are marked **Pre-release**.

## Features

<table align="center">
  <tr>
    <td align="center" colspan="2">
      <img src="docs/screenshots/01-workout.png" width="220" alt="FreeLift workout screen with a completed set and the rest timer running"><br>
      <sub>Log sets and start the rest timer</sub>
    </td>
    <td align="center" colspan="2">
      <img src="docs/screenshots/02-history.png" width="220" alt="FreeLift progress summary with a 6-week streak, 200 kg Big 3 total, and weekly report"><br>
      <sub>See your streak, Big 3 total, and weekly volume</sub>
    </td>
    <td align="center" colspan="2">
      <img src="docs/screenshots/03-programs.png" width="220" alt="FreeLift program list with built-in 5x5 and split programs"><br>
      <sub>Start from 5 built-in programs</sub>
    </td>
  </tr>
  <tr>
    <td></td>
    <td align="center" colspan="2">
      <img src="docs/screenshots/04-summary.png" width="220" alt="FreeLift workout complete dialog with increased next weights and the next workout"><br>
      <sub>Finish with clear next weights</sub>
    </td>
    <td align="center" colspan="2">
      <img src="docs/screenshots/05-settings.png" width="220" alt="FreeLift settings screen with Korean and English language options, kg and lb units, rest time, and warm-up settings"><br>
      <sub>Korean and English, kg or lb</sub>
    </td>
    <td></td>
  </tr>
</table>

- **Log in one tap:** a big set button, automatic rest timer, and failed-set handling.
- **Progress that adjusts:** automatic weight increases, deloads, and a 12-week starter block.
- **See your growth:** weight, e1RM and volume graphs, Big 3 total, weekly report, attendance calendar, streaks, badges, and goal weights.
- **Start right:** 5 built-in programs and starting weight suggestions from a short setup.
- **Make it yours:** text-based custom programs, kg/lb units, warm-up and plate calculators, bodyweight and timed exercises.
- **Keep your data:** local SQLite database, JSON backup export, and history import from CSV or JSON files.
- **Your language:** Korean and English.
- **No internet permission:** nothing leaves your phone.

[Full feature list](docs/features.md)

## Languages

Korean and English are supported. Language files are in [`language-pack/`](language-pack/).

## Privacy

- Your data stays on your device. There is no server, account, ads, or analytics.
- The app has no internet permission.
- Backup files and imported history are handled only at your request.

[Privacy details](docs/privacy.md). FreeLift is not a medical device. Talk to a doctor before you start a program if you have pain or a health condition.

## Docs

- [User Manual](https://github.com/studio-eaglestone/free-lift/wiki)
- [Features](docs/features.md)
- [Architecture](docs/architecture.md)
- [Storage](docs/storage.md)
- [Development](docs/development.md)
- [Languages](docs/languages.md)
- [Privacy](docs/privacy.md)
- [Roadmap](ROADMAP.md)

## Issues

FreeLift is owned and maintained only by its author. Nobody else can change the code, documentation, or repository.

- Bug reports and feature requests are accepted through GitHub Issues.
- A Discord community is planned for later.
- Report security problems privately as described in [SECURITY.md](SECURITY.md).

## Support

FreeLift is completely free. If it helps you, buy us a coffee.

[![Buy Me A Coffee](https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png)](https://buymeacoffee.com/studio.eagle.stone)

## Trademark notice

FreeLift is an independent app. It is not affiliated with or endorsed by any other strength-training app or program. Third-party names and trademarks belong to their respective owners.

## License

FreeLift is source-available under the PolyForm Strict License 1.0.0. See [LICENSE](LICENSE).

Copyright (C) 2026 studio-eaglestone.

The app is free to use for noncommercial purposes. You cannot change the source code, make new works based on it, or redistribute the source code or the app. The official FreeLift app stays free and ad-free.

---

<div align="center">

Powered by [Freebuff](https://freebuff.com/)

</div>
