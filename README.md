<div align="center">

<img src="assets/logo.png" alt="FreeLift logo" width="140">

# FreeLift

**Simple 5×5 strength logging. Free for everyone.**

A free, ad-free strength training log for 5×5 and barbell programs.
No account. No ads. No internet permission.

[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![License: PolyForm Strict 1.0.0](https://img.shields.io/badge/License-PolyForm_Strict_1.0.0-blue)](LICENSE)
[![No internet permission](https://img.shields.io/badge/Internet-no_permission-lightgrey)](docs/privacy.md)

[Roadmap](ROADMAP.md) · [Install](#install) · [Docs](#docs) · [Issues](#issues) · [Support](#support) · [License](#license)

</div>

---

## Why FreeLift exists

We believe strength training should be simple and open to everyone.

FreeLift brings the basics together in one free app: your program, your exercises, a rest timer, a plate calculator, and progress graphs. There are no accounts and no ads, and your records stay on your device.

The goal is simple — **let everyone enjoy lifting, for free.**

## Status

FreeLift is in early development (v0.1.0, Android 8.0+). The app runs fully on the device and is not ready for a public release yet.

APKs will be published on [GitHub Releases](https://github.com/studio-eaglestone/free-lift/releases). GitHub Actions builds, signs, and publishes the APK when a `v*` tag is pushed.

## Install

When a release is available, install FreeLift directly from GitHub Releases, not an app store.

1. On your Android phone, open the [Releases](https://github.com/studio-eaglestone/free-lift/releases) page.
2. Open the newest release. Early `v0.x` releases are marked **Pre-release**.
3. Download `FreeLift-v<version>.apk`.
4. Open the downloaded APK. If Android blocks the install, allow **Install unknown apps** for the app that opened it (your browser or file manager).
5. Tap **Install**. Android 8.0 or newer is required.

The release also includes `FreeLift-v<version>.apk.sha256` so you can check the downloaded APK's SHA-256 hash.

If you installed a debug build before, export a backup first, uninstall the debug app, and then install the release APK. Debug and release builds use different signing keys and cannot overwrite each other.

## Features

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
