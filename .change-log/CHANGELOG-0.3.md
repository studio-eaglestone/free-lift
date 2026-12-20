<div align="center">

# FreeLift v0.3.0

**Pre-release** · Android 8.0+ · `com.studioeaglestone.freelift`

[![Download FreeLift v0.3.0 APK](https://img.shields.io/badge/Download-FreeLift_v0.3.0_APK-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/studio-eaglestone/free-lift/releases/download/v0.3.0/FreeLift-v0.3.0.apk)

[APK file](https://github.com/studio-eaglestone/free-lift/releases/download/v0.3.0/FreeLift-v0.3.0.apk) · [SHA-256 checksum](https://github.com/studio-eaglestone/free-lift/releases/download/v0.3.0/FreeLift-v0.3.0.apk.sha256) · [Install guide](https://github.com/studio-eaglestone/free-lift/wiki/Install) · [User manual](https://github.com/studio-eaglestone/free-lift/wiki/User-Guide)

**Versions:** **v0.3.0 (this release)** · [v0.2.0](https://github.com/studio-eaglestone/free-lift/releases/tag/v0.2.0) · [All releases](https://github.com/studio-eaglestone/free-lift/releases)

</div>

---

FreeLift is a free, ad-free strength training log for Android. Version 0.3 adds training style presets and planned recovery cycles, workout feedback sounds and celebration effects, history editing and deletion, and a best Big 3 record. Backups now include settings, and the workout, rest timer, programs, history, reminders, languages, and backup features from 0.2 stay in place.

> FreeLift is installed directly from GitHub Releases, not an app store. Android 8.0 or newer is required. Early `v0.x` releases are marked **Pre-release**; if the release link opens the Releases page, open the newest pre-release.

## Release details

<details>
<summary><b>✨ New features</b></summary>

#### Training style and recovery cycles

- The Programs tab has a **Training style** card with one-tap presets: **Beginner 5×5**, **5×5 + recovery week**, and **Wave 5×5**. **Custom** appears when any rule differs from the presets. A plain-language rule summary updates as you change settings.
- **Planned recovery weeks:** after 4–8 training weeks (default 8), take 1–2 recovery weeks (default 1). Choose preset chips or enter custom values from 1 to 24 training weeks and 1 to 8 recovery weeks. Recovery workouts use 90% of the working weight and 3 sets instead of 5. Progress is frozen during recovery, and normal weights return afterward. You can also start a recovery week early with confirmation.
- **Block status:** the Programs tab shows the time until the recovery week, a progress bar, training session progress, the last workout's target weights, the current week's goal and days left, and the cycle start date. **Change** opens a date picker that recounts training sessions from the chosen day. The Workout tab shows a recovery banner and the current cycle card during a recovery week.
- **Next cycle increase:** a switch adds a chosen amount (1–10 steps of 2.5 kg or 5 lb) to every weighted exercise when the next cycle starts. Wave cycles start each new cycle from the cycle start weight plus the cycle increase. A preview shows the next cycle weights for each exercise.
- **Failure rules:** choose **−10% after three failures** (default), **repeat the same weight**, or **increase after a failure**. The workout increase is set by the per-workout increase stepper, from 1 to 10 steps of 2.5 kg or 5 lb.
- The 12-week starter block card is hidden on the Workout tab while planned recovery weeks are on, so there is one cycle tracker. It returns when planned recovery weeks are off.
- The attendance calendar marks rest days, joins recovery-week workout days under one color group, adds a recovery-week legend item, and shows the recovery workout count for the month.

#### Workout feedback

- The rest timer now plays a CC0 boxing-bell sound when it ends, in addition to vibration. **Settings > Workout feedback** has a switch for the rest timer sound.
- Finishing a workout shows a short paper-confetti celebration and plays a CC0 cheer sound when the celebration switch is on. Confetti also needs system animations enabled. The cheer sound plays even when system animations are off.

#### History and progress

- Open a past workout from the recent list or calendar to **edit** its weights, target reps or seconds, completed sets, or failed mark, or **delete** it with confirmation and an **Undo** snackbar. Editing and deleting update graphs, records, streaks, calendar, and badges, but do not change current working weights or the next workout order.
- The Big 3 total card now also shows your **best Big 3 total** and the first date you reached it.

#### Programs and progression

- Each weighted exercise's progression increment can be changed directly on the current program page. Per-exercise overrides are saved in workout data and included in backups.

</details>

<details>
<summary><b>🐛 Bug fixes</b></summary>

- Fixed the rest timer **+15s** and **−15s** buttons reverting to the old time within a moment.
- Switching programs now keeps the next workout day instead of resetting to day A. This fixes a case where a custom program showed workout A again after a completed A session.
- Fixed issues found by the new test suite: uppercase weight units such as `45LB` and `+5LB`, the legacy Korean rest unit `초`, UTF-8 BOM at the start of a template, and blank localized day titles.
- Settings chip rows wrap onto new lines so all choices remain on screen on narrow screens and in longer languages.

</details>

<details>
<summary><b>⚙️ Improvements</b></summary>

- The warm-up display setting now includes a source note that explains the warm-up percentages.
- JSON backups now include language, weight unit, default rest time, warm-up display, workout feedback settings, recovery cycle settings, per-workout increase, per-exercise increments, failure rules, and workout reminder settings. Importing a backup restores them. Older backups without settings keep your current settings.
- **Reset app data** now also clears the language selection, downloaded language packs and templates, and the cached online language list.
- Debug builds now use a separate app ID (`com.studioeaglestone.freelift.debug`), the **FreeLift Debug** app name, and a `-debug` version suffix. They can be installed beside the release app and no longer block release updates.
- Stabilized template and language pack tests for Windows CRLF line endings.

</details>

<details>
<summary><b>🔒 Privacy and permissions</b></summary>

- No new Android permissions. The rest timer bell and celebration cheer are bundled local CC0 sounds; the app does not record audio or change system volume.
- JSON backups now include your settings. They stay on your device unless you export or share them.
- **Reset app data** now clears downloaded language packs and templates along with the selected language and cached online language list.

</details>

<details>
<summary><b>📝 Documentation and tooling</b></summary>

- Added a Cucumber-JVM test suite with 280 scenarios covering all five built-in programs in English, Korean, and Vietnamese (including structure equality with English), the custom template syntax, localization, schedules, and text program script import.
- Added design and behavior notes for [periodization](https://github.com/studio-eaglestone/free-lift/blob/main/docs/periodization.md), [failure progression](https://github.com/studio-eaglestone/free-lift/blob/main/docs/failure-progression.md), [history editing](https://github.com/studio-eaglestone/free-lift/blob/main/docs/history-ux.md), [celebration settings](https://github.com/studio-eaglestone/free-lift/blob/main/docs/celebration-settings.md), and the [warm-up review](https://github.com/studio-eaglestone/free-lift/blob/main/docs/warmup-review.md). Updated the feature, architecture, storage, development, and language documents.
- Pull requests are now labeled automatically from their title, branch, and changed files, and review or assignee requests are set automatically.
- The README was simplified with detailed install and troubleshooting guidance moved to the Wiki user manual.

</details>

<details>
<summary><b>📌 Not included</b></summary>

- No account, cloud sync, social feed, ads, analytics, background sync, or developer server.
- No network traffic unless you ask to search for or download a language pack.
- No Health Connect integration.

</details>

## Before you update

This is an early pre-release. Export a JSON backup before you update. Backups now include your settings, but downloaded language packs are cache and are not in the backup: uninstalling the app removes them, and **Reset app data** now deletes them too. Download them again after reinstalling, or choose English or Korean if you need a bundled language offline right away. Older backups from 0.1 and 0.2 import normally; settings that are missing from an older backup keep their current values. If you installed an older debug build under the release package ID, export a backup, uninstall it, install the release APK, and import the backup. Bug reports and feature requests are welcome through GitHub Issues. Report security problems privately as described in [SECURITY.md](https://github.com/studio-eaglestone/free-lift/blob/main/docs/SECURITY.md).

## Links

[GitHub repository](https://github.com/studio-eaglestone/free-lift) · [All releases](https://github.com/studio-eaglestone/free-lift/releases) · [GitHub Issues](https://github.com/studio-eaglestone/free-lift/issues) · [User manual](https://github.com/studio-eaglestone/free-lift/wiki) · [Full feature list](https://github.com/studio-eaglestone/free-lift/blob/main/docs/features.md) · [Privacy details](https://github.com/studio-eaglestone/free-lift/blob/main/docs/privacy.md)

## License

FreeLift is source-available under the PolyForm Strict License 1.0.0. See [LICENSE](https://github.com/studio-eaglestone/free-lift/blob/main/LICENSE). Copyright (C) 2026 studio-eaglestone.
