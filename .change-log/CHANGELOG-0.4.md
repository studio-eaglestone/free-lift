<div align="center">

# FreeLift v0.4.0

**Pre-release** · Android 8.0+ · `com.studioeaglestone.freelift`

[![Download FreeLift v0.4.0 APK](https://img.shields.io/badge/Download-FreeLift_v0.4.0_APK-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/studio-eaglestone/free-lift/releases/download/v0.4.0/FreeLift-v0.4.0.apk)

[APK file](https://github.com/studio-eaglestone/free-lift/releases/download/v0.4.0/FreeLift-v0.4.0.apk) · [SHA-256 checksum](https://github.com/studio-eaglestone/free-lift/releases/download/v0.4.0/FreeLift-v0.4.0.apk.sha256) · [Install guide](https://github.com/studio-eaglestone/free-lift/wiki/Install) · [User manual](https://github.com/studio-eaglestone/free-lift/wiki/User-Guide)

**Versions:** **v0.4.0 (this release)** · [v0.3.0](https://github.com/studio-eaglestone/free-lift/releases/tag/v0.3.0) · [All releases](https://github.com/studio-eaglestone/free-lift/releases)

</div>

---

FreeLift is a free, ad-free strength training log for Android. Version 0.4 adds a strength level and 1RM records, per-program cycles and deload choices, a clearer workout screen with per-set reps and extra sets, 20 badges, five extra 5×5 programs, and optional content updates from GitHub. Workouts, history, backups, languages, and reminders from 0.3 stay in place.

> FreeLift is installed directly from GitHub Releases, not an app store. Android 8.0 or newer is required. Early `v0.x` releases are marked **Pre-release**; if the release link opens the Releases page, open the newest pre-release.

## Release details

<details>
<summary><b>✨ New features</b></summary>

#### Content catalogue and extra programs

- `content/catalog.json` adds 20 achievements and five extra 5×5 programs in Korean, English, and Vietnamese: StrongLifts 5×5 and Ice Cream Fitness 5×5 (beginner), Texas Method and Bill Starr 5×5 (intermediate), and Bill Starr Advanced 5×5 (advanced, three weeks of 5×5 volume and three weeks of 3×3 intensity). They appear under **More 5×5 programs** and work like built-in programs for copy, edit, and progression.
- The 20 badges cover sessions, weekly streaks, total volume, goals, deloads, stages, and Big 3 totals of 200, 300, 400, and 500 kg, using the sum of your best successful working-set weights. The badge count on the History level card opens a scrollable badge list.
- After onboarding, the app checks GitHub for a newer catalogue, at most once every 6 hours and only on a validated Wi-Fi connection. If one exists, a dialog shows the achievement count, program count, and size. Nothing downloads until you tap **Download**; **Later** hides that version until a newer one appears. **Reset app data** clears the downloaded catalogue.

#### Strength level and 1RM records

- A strength level (Beginner, Intermediate, Advanced) is estimated from squat, bench press, deadlift, and overhead press relative to bodyweight, adjusted for age and sex. It is advice only, never switches programs, and never goes down.
- The Workout guide card and History level card show the level and progress to the next level. Level details show per-lift remaining kilograms, intensity as a percent of estimated 1RM, and the best set. You can edit age, sex, and bodyweight in Settings.
- 1RM records live in a new `one_rep_max` SQLite table with `estimate` and `user_input` sources. **Auto calculate from last workout** estimates each lift with Epley's formula and skips failed and deload workouts. Turn it off to enter current 1RMs for the four main lifts. Records are included in JSON backups.

#### Program cycles and deload choices

- Each built-in program shows its recommended cycle length (Base 5×5 12 weeks, Madcow 5×5 8 weeks, Advanced 5×5 Cycle 4 weeks). Choose 8, 12, or 16 weeks for the active program, or enter a custom value from 1 to 24 weeks.
- Planned deload weeks now support per-program cycles. After each training cycle, the schedule moves into 1–8 deload weeks at 90% weight with 3 sets instead of 5. When the next cycle starts, keep pre-deload weights (default), return to cycle-start weights, or start higher by an amount that defaults to twice the smallest plate.
- The Programs card shows the cycle start date (changeable with a date picker), cycle progress, and an **Increase weight next cycle** switch with a cycle increase amount. The Workout tab has a compact deload strip, and the underlined **Deload** word opens a plain-language explanation.

#### Workout reps, extra sets, and summary

- Set circles show the target count before a set and your actual count after it. The current exercise card has a − / + stepper for the next set's reps or seconds (5-second steps for timed exercises), and the docked button shows the count it saves.
- Tap a completed set to correct its reps later. After planned sets are done, **+ Add set** adds an optional extra set that does not change progression. **Remove extra set** removes an uncompleted added set, and **Delete** removes a completed extra set from its edit dialog.
- The summary separates **Met plan**, **Above plan**, **Missed target**, **Incomplete**, and **Marked failed** outcomes. Extra reps or sets add an **Above plan** card with bonus reps or seconds and bonus volume, plus a longer confetti burst with sparkles and side bursts.
- During a workout, finished exercise cards collapse into a short summary and open again when tapped. The screen scrolls smoothly to the next exercise when the current exercise changes. Finishing plays the bundled completion sound `celebration.mp3` with confetti, and failed or incomplete workouts skip the celebration.

#### Plate calculator and My equipment

- The plate calculator opens as a bottom sheet with the exact or closest load, a per-side plate diagram and text list, an editable target weight, a bar weight change action, and a link to **My equipment**.
- **My equipment** stores one bar weight and your plate sizes and pairs per side separately for kg and lb. You can remove any plate size and add it again later, or use **Reset to typical gym**. Equipment settings are included in JSON backups.
- Warm-up sets and the lowest working weight now use your saved bar weight for the current unit.

#### Exercise swap and clipboard actions

- Swap an exercise directly on its row in the active program. Search 28 built-in exercises, each with an equipment and main-muscle line such as `Barbell · Chest`, or enter a custom exercise name. In a built-in program the change becomes a copy in My programs; in a custom program it edits in place. Swap is disabled while a workout is active.
- Program detail has **Copy text** and **Copy portable**. The editor has **Copy** and **Paste**, and the program list has **Add from clipboard**. Portable copy uses stable exercise IDs so it works in every language. Pasted text is limited to 32 KiB and 400 lines.

</details>

<details>
<summary><b>🐛 Bug fixes</b></summary>

- Planned workout days for interval schedules now cover the whole week correctly.
- Warm-up sets, rest-panel warm-up targets, and the lowest working weight now use the bar weight saved in My equipment instead of a fixed 20 kg or 45 lb bar.
- Failed or incomplete workouts no longer show confetti or play the completion sound.

</details>

<details>
<summary><b>⚙️ Improvements</b></summary>

- The Workout tab now uses one docked action area for Start workout, Complete set, and Finish workout. The rest panel replaces it and names the next set, warm-up, or exercise with its target.
- The Workout week strip shows the weekly goal and days left, with a **Today workout** heading when the next workout is today. Only the current exercise shows warm-up rows, the `Last:` line, the goal line, and the plate calculator button.
- The built-in list is now Base 5×5, Madcow 5×5, and Advanced 5×5 Cycle 5/3/1. Duplicate and split starter programs were removed, and the separate roadmap screen and recommendation layer were removed; every program is listed directly with a one-line fit note.
- Programs tab shows the active program first with day cards and exercise weights. A copy of a built-in program keeps its source program's progression rule. The top-bar Edit action is hidden on the Programs tab, which has its own edit controls.
- Built-in templates are single-language text with stable exercise IDs. **Copy and edit** shows clean text in the active language, and old custom-slug exercise IDs migrate on load. Built-in exercise names, aliases, equipment, and main-muscle labels are localized in Korean, English, and Vietnamese.
- Training style presets use plain names, and a help dialog explains each style, who it suits, and its glossary terms. Onboarding and deload keywords open plain-language definitions.
- The level detail dialog links to `docs/level-calculation.md` for calculation steps and accuracy limits instead of showing a long inline explanation. Verbose UI copy was shortened in all languages.
- JSON backups include equipment profiles, program cycle choices, per-cycle weight rules, 1RM records, and setup from 0.3. Older backups without the new fields keep current defaults.

</details>

<details>
<summary><b>🔒 Privacy and permissions</b></summary>

- No new Android permissions. The app keeps `VIBRATE`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `INTERNET`, and `ACCESS_NETWORK_STATE`.
- One content check runs at start after onboarding, only on a validated unmetered Wi-Fi connection, at most once every 6 hours. It sends no workout or profile data. Catalogue downloads happen only after you confirm, and declining a version suppresses it until a newer one appears.
- Downloaded content updates are stored in `content_prefs`, separate from workout data. Downloaded content and language packs are cache and are not included in JSON backups; **Reset app data** clears them and returns to the bundled content.
- The rest timer bell stays a bundled CC0 sound, and the completion sound is a bundled local file, `celebration.mp3`. The app does not record audio or change system volume.

</details>

<details>
<summary><b>📝 Documentation and tooling</b></summary>

- Added [content-catalog.md](https://github.com/studio-eaglestone/free-lift/blob/main/docs/content-catalog.md) and [level-calculation.md](https://github.com/studio-eaglestone/free-lift/blob/main/docs/level-calculation.md), and added or updated guidance, exercise selection, training layers, workout UX, plate equipment, periodization, languages, privacy, architecture, and feature documents.
- Added `ReleaseNotesTest` to check every changelog against `.change-log/TEMPLATE.md` and to require notes for the current app version. The release workflow now requires matching release notes, and agent instructions and a project skill document the template rules.
- Added GitHub community standard files: issue forms, a pull request template, code of conduct, contributing guide, and accessibility statement. The license moved to the repository root, and all tracked documentation is English-only.
- Added tests for the content catalogue, strength levels, 1RM records, per-set reps and extra sets, equipment and plate math, weekly summaries, and release notes.

</details>

<details>
<summary><b>📌 Not included</b></summary>

- No account, cloud sync, social feed, ads, analytics, background sync, or developer server.
- No automatic program switching and no separate roadmap screen; the strength level is advice only.
- No Health Connect integration.

</details>

## Before you update

This is an early pre-release. Export a JSON backup before you update. Version 0.4 adds the `one_rep_max` table and new settings for equipment, program cycles, and 1RM records; local data migrates on first launch, and older backups import normally with current defaults for missing fields. If your active program was one of the removed starter programs, the app switches to Base 5×5. Old `roadmapStage` and `highestStage` fields in older backups are ignored. Downloaded content updates and language packs are cache and are not in JSON backups, so download them again after reinstalling or after **Reset app data**. Bug reports and feature requests are welcome through GitHub Issues. Report security problems privately as described in [SECURITY.md](https://github.com/studio-eaglestone/free-lift/blob/main/docs/SECURITY.md).

## Links

[GitHub repository](https://github.com/studio-eaglestone/free-lift) · [All releases](https://github.com/studio-eaglestone/free-lift/releases) · [GitHub Issues](https://github.com/studio-eaglestone/free-lift/issues) · [User manual](https://github.com/studio-eaglestone/free-lift/wiki) · [Full feature list](https://github.com/studio-eaglestone/free-lift/blob/main/docs/features.md) · [Privacy details](https://github.com/studio-eaglestone/free-lift/blob/main/docs/privacy.md)

## License

FreeLift is source-available under the PolyForm Strict License 1.0.0. See [LICENSE](https://github.com/studio-eaglestone/free-lift/blob/main/LICENSE). Copyright (C) 2026 studio-eaglestone.
