<div align="center">

# FreeLift

**A free, ad-free strength training logger for StrongLifts-style programs.**

No subscription. No ads. No locked features. Just lift.

[![Buy Me A Coffee](https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png)](https://buymeacoffee.com/studio.eagle.stone)

[Status](#status) · [Why](#why-freelift-exists) · [Features](#features) · [Languages](#languages) · [Roadmap](#roadmap) · [Support](#support)

</div>

---

## Why FreeLift exists

Lifting a barbell should not come with a paywall.

We got fed up. Almost every popular strength app locks the basics behind a subscription: changing your program, adding an exercise, a rest timer, a plate calculator, progress graphs. The simple act of tracking a workout turned into a monthly bill.

So we are building FreeLift: every feature free, no accounts required, no ads. The goal is simple — **let everyone enjoy lifting, for free.**

## Status

FreeLift is in the planning stage (v0.1). There is no app code yet.

Design and release documents are kept private during development.

APKs will be published on [GitHub Releases](https://github.com/studio-eaglestone/free-lift/releases).

## Features

- **9 built-in programs**: Stronglifts 5×5, 5×5 Plus, 5×5 Ultra, 5×5 Ultra Max, SL5×5 Intermediate, 5×5 Lite, 5×5 Mini, Madcow 5×5, Quarantine
- **Set logging**: mark sets done with a round button; automatic weight increases and failure handling
- **Rest timer**: rest time adapts to easy, normal, and hard sets
- **Calculators**: warmup calculator, plate calculator, kg/lb switch
- **Custom programs**: write and save your own program as text, like the Liftosaur planner
- **Cloud sync**: sign in with Google and sync to a hidden Google Drive app folder
- **Import your history**: read and write Health Connect, import CSV from other apps
- **Backup**: local storage and JSON export

Everything above is free. Forever.

## Languages

All app text lives in JSON language packs, not in code.

```
language-pack/
├── kr.json   # Korean
└── en.json   # English
```

- Language packs ship with the app. You can add a new language by dropping in a JSON file.
- You can change the language in Settings.
- Later, the app will download language packs from the internet, so new languages arrive without an app update.
- When you add a string, update both `kr.json` and `en.json`. Both files must have the same keys.

Language pack format:

```json
{
  "locale": "en",
  "name": "English",
  "version": 1,
  "strings": {
    "app_name": "FreeLift",
    "settings_title": "Settings",
    "settings_language": "Language"
  }
}
```

| Field | Description |
| --- | --- |
| `locale` | Language code. Same as the file name (`kr`, `en`) |
| `name` | Language name shown in the Settings language list |
| `version` | Language pack version. Increase it when strings change |
| `strings` | Nested keys and translated text. Same keys in every language pack |

Planned for later:

- Settings shows bundled language packs and downloaded language packs
- The app downloads language pack JSON files from GitHub Releases
- A missing key falls back to `kr.json`

## Roadmap

| Stage | Scope |
| --- | --- |
| **P0 (MVP)** | StrongLifts 5×5, set logging, auto increase and failure handling, rest timer, warmup and plate calculators, kg/lb, local storage, JSON export, APK on GitHub Releases |
| **P1** | Google sign-in and Drive sync, the other 8 programs, workout day and rest settings screen, history and stat graphs, language switch in Settings |
| **P2** | Text program planner, Health Connect, CSV import, program simulator, widget, language pack downloads |

## Privacy

- Your data is stored on your device first. The device is the source of truth.
- Drive sync uses only the hidden app folder (`appDataFolder`).
- There is no developer server. There are no accounts and no payments.

## Support

FreeLift is completely free. If it helps you, buy us a coffee.

[![Buy Me A Coffee](https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png)](https://buymeacoffee.com/studio.eagle.stone)

- Link: https://buymeacoffee.com/studio.eagle.stone
- Sponsor button: set in `.github/FUNDING.yml` as `buy_me_a_coffee: studio.eagle.stone`

<img src="assets/bmc_qr.png" alt="Buy Me a Coffee QR code" width="180">

## Trademark notice

StrongLifts™ is a trademark of Stronglifts Ltd. FreeLift is not affiliated with Stronglifts Ltd. We do not use the StrongLifts name, icon, or logo for the app.

## License

To be decided.
