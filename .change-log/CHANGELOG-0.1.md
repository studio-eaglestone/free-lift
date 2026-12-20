# FreeLift 0.1 Pre-release

- **Version:** 0.1.0 (versionCode 1)
- **Status:** Pre-release
- **Platform:** Android 8.0 or newer
- **Package:** `com.studioeaglestone.freelift`

FreeLift is a free, ad-free strength training log for Android. It keeps your program, sets, rest timer, plate calculator, and progress on your phone. There is no account and no ads, and the app makes no network request unless you ask it to search for or download a language pack.

## Download and install

- [Download the latest release](https://github.com/studio-eaglestone/free-lift/releases/latest)
- APK file: `FreeLift-v0.1.0.apk`
- Checksum file: `FreeLift-v0.1.0.apk.sha256`
- [Install guide](https://github.com/studio-eaglestone/free-lift/wiki/Install)
- [English user manual](https://github.com/studio-eaglestone/free-lift/wiki/User-Guide)

FreeLift is installed directly from GitHub Releases, not an app store. Android 8.0 or newer is required. Early `v0.x` releases are marked **Pre-release**; if the release link opens the Releases page, open the newest pre-release.

## What's new in 0.1

This is the first FreeLift pre-release. It includes:

### Workout logging

- One-tap set logging with immediate saving.
- Failed-set handling, including clearing a failure marked by mistake.
- Automatic weight increases when an exercise succeeds, repeated weight after a failure, and a 10% deload after three failed workouts in a row.
- Bodyweight exercises add 1 rep after each success. Timed exercises add 5 seconds.
- A 12-week starter block with 36 workouts, progress tracking, and an optional goal.
- A workout summary with increases, failures, deloads, the next workout, and new badges.
- Finish early with incomplete sets recorded as failed, or cancel a workout without saving its sets.

### Rest timer and calculators

- Automatic rest timer after each working set and warm-up set.
- `+15s` and `−15s` controls, skip rest, extra rest after a failed set, and vibration when the timer ends.
- Optional warm-up sets before working sets.
- Warm-up calculator and plate calculator during a workout. The plate calculator shows plates per side and reports weight that cannot be loaded with the selected plates.

### Programs

- Five built-in programs:
  - Base 5×5
  - Base 5×5 Plus
  - Beginner Linear 5×5
  - Push Pull Legs 3-Day
  - Upper Lower 4-Day
- Custom programs written as text with a syntax guide, copy-and-edit for built-in programs with a clean single-language template for the active language, custom exercises, bodyweight and timed exercises, and language-tagged text for custom programs.
- Program search by program or exercise, with program changes locked after sets or failures are recorded in a workout.

### History and progress

- Progress summary with weekly streak, workouts this week, days together, total workouts, total volume, and goal hits.
- Weekly report with sessions and volume compared with the previous week.
- Goal weights with progress and a goal reached badge.
- Attendance calendar with workout, scheduled, today, and in-progress markers.
- Big 3 total for Squat, Bench Press, and Deadlift.
- Growth graph for each exercise with weight, e1RM, volume, total reps, and total time; 4-week, 6-month, 1-year, and all-time ranges.
- Badges for workouts, streaks, total volume, and goals.
- Recent workouts with search by exercise or date and a detail view for each session.

### Settings, schedules, and reminders

- English and Korean are built in. Other languages, including Vietnamese, can be searched and downloaded from GitHub in the language picker after you confirm, together with their localized built-in program templates. Built-in programs switch automatically with the language; custom programs stay as written.
- kg and lb units.
- Default rest time, warm-up display, and current exercise weights.
- Workout schedule by weekdays or by an interval with rest days between workouts.
- Optional local workout reminder at a chosen time on workout days, skipped after a completed or started workout. Android 13 and newer need notification permission.
- Reminders are restored after the phone restarts.

### First-launch setup

- Welcome screen with a language choice.
- Optional starting weight suggestions based on body weight, age, sex, experience, and optional recent 10-rep weights.
- Skip setup and start with default weights.

### Data and backup

- Local SQLite storage. The app has no server, account, cloud sync, ads, or analytics.
- JSON backup export from Settings.
- Import a FreeLift backup or workout history in CSV or JSON format from another app. FreeLift detects the format and skips duplicate sessions.
- A FreeLift backup replaces the current saved data. Language, weight unit, default rest time, warm-up display, and workout reminder settings are not included in the JSON backup, so set them again after restoring on a new phone.
- Reset app data with multiple confirmations and a countdown.

### Privacy and permissions

- No background network traffic. The app contacts GitHub only after you confirm an online language search or download, and it sends no workout or profile data.
- Permissions are used only for the rest-timer vibration, local workout reminders, restoring reminders after restart, and user-requested language pack downloads (internet and network state).
- FreeLift is not a medical device. Talk to a doctor before you start a program if you have pain or a health condition.

### Documentation

- Updated README and documentation under `docs/` with a concise install section, latest release link, current screenshots, and Wiki links.
- English user manual on the GitHub Wiki: Home, Install, User Guide, and FAQ, with current app screenshots.
- Feature, architecture, storage, development, language, and privacy documents under `docs/`, and third-party notices in `docs/THIRD_PARTY_NOTICES.md`.

## Before you update

This is an early pre-release. Export a JSON backup before you update, and expect changes in later versions. Bug reports and feature requests are welcome through GitHub Issues. Report security problems privately as described in [SECURITY.md](https://github.com/studio-eaglestone/free-lift/blob/main/docs/SECURITY.md).

## Not included

- No account, cloud sync, social feed, ads, analytics, background sync, or developer server.
- No network traffic unless you ask to search for or download a language pack.
- No Health Connect integration.

## Links

- [GitHub repository](https://github.com/studio-eaglestone/free-lift)
- [Latest release](https://github.com/studio-eaglestone/free-lift/releases/latest)
- [GitHub Issues](https://github.com/studio-eaglestone/free-lift/issues)
- [Wiki user manual](https://github.com/studio-eaglestone/free-lift/wiki)
- [Full feature list](https://github.com/studio-eaglestone/free-lift/blob/main/docs/features.md)
- [Privacy details](https://github.com/studio-eaglestone/free-lift/blob/main/docs/privacy.md)

## License

FreeLift is source-available under the PolyForm Strict License 1.0.0. See [LICENSE](https://github.com/studio-eaglestone/free-lift/blob/main/docs/LICENSE). Copyright (C) 2026 studio-eaglestone.
