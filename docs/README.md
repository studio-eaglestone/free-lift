<div align="center">

<img src="../assets/logo.png" alt="FreeLift logo" width="140">

# FreeLift

**Simple 5×5 strength logging. Free for everyone.**

A free, ad-free strength training log for 5×5 and barbell programs.
No account. No ads. No network unless you search or download a language pack.

[![Download latest APK](https://img.shields.io/badge/Download-Latest_APK-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/studio-eaglestone/free-lift/releases/latest)

[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![License: PolyForm Strict 1.0.0](https://img.shields.io/badge/License-PolyForm_Strict_1.0.0-blue)](LICENSE)
[![Network only for language packs](https://img.shields.io/badge/Network-language_packs_on_request-lightgrey)](privacy.md)

[Install](#install) · [User Manual](https://github.com/studio-eaglestone/free-lift/wiki) · [Roadmap](ROADMAP.md) · [Docs](#docs) · [Issues](#issues) · [Support](#support) · [License](#license)

</div>

---

## Install

**Android 8.0 or newer.** FreeLift is installed directly from GitHub Releases, not an app store.

[Latest APK](https://github.com/studio-eaglestone/free-lift/releases/latest) · [How to install](https://github.com/studio-eaglestone/free-lift/wiki/Install)

### Fix “App not installed as package conflicts with an existing package”

This error means the installed app and the downloaded APK use different signing keys. It usually happens when an older debug build is installed on the phone. Release APKs use the same release signing key for every version, so updates between release versions install normally.

1. Open the installed FreeLift app and export a JSON backup (**Settings > Backup > Export JSON**).
2. Uninstall the old FreeLift app. Uninstalling deletes its local data, so export the backup first.
3. Download the latest `FreeLift-v<version>.apk` from [GitHub Releases](https://github.com/studio-eaglestone/free-lift/releases/latest) and install it.
4. Open FreeLift. On the welcome screen, tap **Skip and start now**. Open **Settings > Backup > Import history** and choose the backup file. Workout history, custom programs, language, weight unit, default rest time, warm-up display, and workout reminder settings are restored. Downloaded language packs are not in the backup; if the saved language pack is not installed, the app follows the system language. Backups from older versions do not contain settings, so importing one keeps the current settings.

Debug builds use application ID `com.studioeaglestone.freelift.debug`, app name `FreeLift Debug`, and version name suffix `-debug`. They install as a separate app and do not block release updates.

## Why FreeLift exists

We believe strength training should be simple and open to everyone.

FreeLift brings the basics together in one free app: your program, your exercises, a rest timer, a plate calculator, and progress graphs. There are no accounts and no ads, and your records stay on your device.

The goal is simple — **let everyone enjoy lifting, for free.**

## Status

FreeLift is in early development (v0.2.0, Android 8.0+). The app runs on your device. It contacts GitHub only when you ask it to search for or download a language pack. Releases before v1.0 are marked **Pre-release**.

## Features

<table align="center">
  <tr>
    <td align="center">
      <img src="screenshots/01-workout.png" width="220" alt="FreeLift workout screen with a completed set and the rest timer running"><br>
      <sub>Log sets and start the rest timer</sub>
    </td>
    <td align="center">
      <img src="screenshots/02-history.png" width="220" alt="FreeLift progress summary with a 6-week streak, 200 kg Big 3 total, and weekly report"><br>
      <sub>See your streak, Big 3 total, and weekly volume</sub>
    </td>
    <td align="center">
      <img src="screenshots/03-programs.png" width="220" alt="FreeLift program list with built-in 5x5 and split programs"><br>
      <sub>Start from 5 built-in programs</sub>
    </td>
  </tr>
</table>

- **Log in one tap:** a big set button, automatic rest timer, and failed-set handling.
- **Progress that adjusts:** automatic weight increases, deloads, and a 12-week starter block.
- **See your growth:** weight, e1RM and volume graphs, Big 3 total, weekly report, attendance calendar, streaks, badges, and goal weights.
- **Start right:** 5 built-in programs and starting weight suggestions from a short setup.
- **Make it yours:** text-based custom programs, per-exercise increments, kg/lb units, warm-up and plate calculators, bodyweight and timed exercises.
- **Keep your data:** local SQLite database, JSON backup export, and history import from CSV or JSON files.
- **Your language:** English and Korean built in; more languages, including Vietnamese, are downloaded with their localized built-in program templates from GitHub in the language picker.
- **No hidden network traffic:** the app contacts GitHub only when you ask to search for or download a language pack. It sends no workout or profile data.

[Full feature list](features.md)

## Languages

English and Korean are built in. Other languages, including Vietnamese, are available from GitHub through the language picker. A language pack contains `language-pack/<locale>/<locale>.json` and single-language built-in program templates under `workout-template/`. **Search for more languages** fetches the list from GitHub after you confirm; downloading a pack gets the text and all five templates together and switches built-in programs automatically. Custom programs are never changed. Downloaded packs are stored on the device and can be removed at any time; removing the active pack returns to **Follow system language**, and unsupported phone languages use English. Adding a complete `language-pack/<locale>/` folder to `main` publishes a language for online search without code changes.

## Privacy

- Your data stays on your device. There is no server, account, ads, analytics, or background network sync.
- No network unless you ask to search for or download a language pack. FreeLift connects only to GitHub and sends no workout or profile data.
- Backup files and imported history are handled only at your request.

[Privacy details](privacy.md). FreeLift is not a medical device. Talk to a doctor before you start a program if you have pain or a health condition.

## Docs

- [User Manual](https://github.com/studio-eaglestone/free-lift/wiki)
- [Changelog 0.2](../.change-log/CHANGELOG-0.2.md)
- [Changelog 0.1](../.change-log/CHANGELOG-0.1.md)
- [Features](features.md)
- [Warm-up review](warmup-review.md)
- [Training blocks and recovery weeks](periodization.md)
- [Celebration and feedback settings](celebration-settings.md)
- [Architecture](architecture.md)
- [Storage](storage.md)
- [Development](development.md)
- [Languages](languages.md)
- [Remote language packs v2](remote-language-packs-v2.md)
- [Remote language packs v1](remote-language-packs.md)
- [Privacy](privacy.md)
- [Third-party notices](THIRD_PARTY_NOTICES.md)
- [Roadmap](ROADMAP.md)

## Issues

FreeLift is owned and maintained only by its author. Nobody else can change the code, documentation, or repository.

The repository is public and GitHub Issues are enabled, so anyone with a GitHub account can open an issue at [GitHub Issues](https://github.com/studio-eaglestone/free-lift/issues).

- Bug reports and feature requests are welcome. For a bug, include the app version, Android version, and steps to reproduce it. Do not include personal data.
- GitHub allows forks and pull requests on a public repository. The author does not merge outside changes; issue reports and ideas are the supported way to contribute.
- A Discord community is planned for later.
- Report security problems privately as described in [SECURITY.md](SECURITY.md), not in a public issue.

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
