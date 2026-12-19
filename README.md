<div align="center">

# FreeLift

**A free, ad-free strength training logger for 5×5 strength programs.**

No subscription. No ads. No locked features. Just lift.

[![Buy Me A Coffee](https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png)](https://buymeacoffee.com/studio.eagle.stone)

[Status](#status) · [Why](#why-freelift-exists) · [Features](#features) · [Languages](#languages) · [Roadmap](#roadmap) · [Issues](#issues) · [Privacy](#privacy) · [Support](#support)

</div>

---

## Why FreeLift exists

Lifting a barbell should not come with a paywall.

We got fed up. Almost every popular strength app locks the basics behind a subscription: changing your program, adding an exercise, a rest timer, a plate calculator, progress graphs. The simple act of tracking a workout turned into a monthly bill.

So we are building FreeLift: every feature free, no accounts required, no ads. The goal is simple — **let everyone enjoy lifting, for free.**

## Status

FreeLift is in early development (v0.1.0, Android). The app runs fully on the device and is not ready for a public release yet.

APKs will be published on [GitHub Releases](https://github.com/studio-eaglestone/free-lift/releases).

## Features

- **5 built-in programs**: Base 5×5, Base 5×5 Plus, Beginner Linear 5×5, Upper Lower 4-Day, Push Pull Legs 3-Day
- **Set logging**: mark sets done with a round button; automatic weight increases, failure handling, and deloads
- **Rest timer**: starts after each set; add or subtract 15 seconds; a failed set adds extra rest
- **Warm-ups and plates**: warm-up rows for each exercise, warm-up and plate calculators, kg/lb switch
- **Custom programs**: write and edit a program as text, or convert a text program script
- **Schedule and reminders**: weekday or interval schedule, next workout date, 12-week starter block, local workout reminders
- **History and progress**: per-exercise graphs (weight, e1RM, volume, reps, time), big-three total, weekly report, attendance calendar, streaks, badges, and goal weights
- **Onboarding**: starting weight suggestions from body weight, age, sex, experience, and a recent 10-rep weight
- **Import and backup**: export and import FreeLift JSON backups, or import workout history CSV and JSON exported from other apps
- **Bodyweight and timed exercises**: rep-based bodyweight and time-based movements

Everything above is free. Forever.

## Languages

All app text lives in JSON language packs, not in code.

```
language-pack/
├── ko.json   # Korean
└── en.json   # English
```

- Language packs ship with the app. Each pack is a JSON file.
- You can change the language in Settings.
- `en.json` and `ko.json` have the same keys.
- Use ISO 639-1 two-letter language codes for file names and `locale`: `ko` for Korean, not `kr`.

Language pack format:

```json
{
  "locale": "en",
  "name": "English",
  "strings": {
    "app_name": "FreeLift",
    "nav": {
      "workout": "Workout"
    }
  }
}
```

| Field | Description |
| --- | --- |
| `locale` | ISO 639-1 language code. Same as the file name (`ko`, `en`) |
| `name` | Language name shown in the Settings language list |
| `strings` | Nested keys and translated text. Same keys in every language pack |

Planned for later:

- Settings shows bundled language packs and downloaded language packs
- A missing key falls back to `ko.json`
- The app can download language pack JSON files from GitHub Releases

## Roadmap

FreeLift is in active development. See [ROADMAP.md](ROADMAP.md) for the full follow-up plan, priorities, status, and delivery plan.

Next steps:

- Clean old brand text from saved data and old backups
- Add automated build and test checks on pull requests
- Finish release preparation and publish the APK on GitHub Releases

Recently completed:

- README aligned with the current app
- PolyForm Strict license and community policies added
- Korean language code changed to `ko`

## Issues

FreeLift is owned and maintained only by its author. Nobody else can change the code, documentation, or repository.

- Bug reports and feature requests are accepted through GitHub Issues.
- A Discord community is planned for later.
- Follow the [Code of Conduct](CODE_OF_CONDUCT.md).
- Report security problems privately as described in [SECURITY.md](SECURITY.md).

## Privacy

- Your data is stored on your device. There is no developer server, no account, and no analytics.
- The app declares no internet permission and does not send your data anywhere.
- Backup files and imported history are handled only at your request.
- FreeLift is not a medical device. Talk to a doctor before you start a program if you have pain or a health condition.

## Support

FreeLift is completely free. If it helps you, buy us a coffee.

[![Buy Me A Coffee](https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png)](https://buymeacoffee.com/studio.eagle.stone)

- Link: https://buymeacoffee.com/studio.eagle.stone
- Sponsor button: set in `.github/FUNDING.yml` as `buy_me_a_coffee: studio.eagle.stone`

<img src="assets/bmc_qr.png" alt="Buy Me a Coffee QR code" width="180">

## Trademark notice

FreeLift is an independent app. It is not affiliated with or endorsed by any other strength-training app or program. Third-party names and trademarks belong to their respective owners.

## License

FreeLift is source-available under the PolyForm Strict License 1.0.0. See [LICENSE](LICENSE).

Copyright (C) 2026 studio-eaglestone.

The app is free to use for noncommercial purposes. You cannot change the source code, make new works based on it, or redistribute the source code or the app. The official FreeLift app stays free and ad-free.
