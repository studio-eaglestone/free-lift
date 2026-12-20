# Architecture

FreeLift is a single-module Android app written in Kotlin with Jetpack Compose and Material 3. It has no backend or external services. Its only network use is the opt-in language pack client for GitHub.

## Overview

```text
MainActivity
  └─ FreeLiftApp (Compose UI: onboarding, 4 tabs, summary dialog)
       ├─ WorkoutScreen / ProgramsScreen / HistoryScreen / SettingsScreen / OnboardingScreen
       ├─ LanguageRepository (process-wide singleton, StateFlow snapshot)
       │    ├─ bundled language-pack assets + LanguagePackManager
       │    ├─ SqliteLanguagePackStore (language_packs.db)
       │    └─ GitHubLanguagePackRemote (opt-in, HttpURLConnection)
       └─ FreeLiftViewModel
            ├─ core/   pure Kotlin rules: programs, workout engine, stats, import, calculators
            ├─ data/   SQLite workout store, settings, template assets, local reminders
            └─ i18n/   language packs, validation, remote client, cache
```

## Packages

| Package | Files | Role |
| --- | --- | --- |
| root | `MainActivity.kt` | Entry point, Compose root, top bar, bottom navigation, onboarding gate, summary dialog |
| `ui` | `FreeLiftViewModel.kt`, `WorkoutScreen.kt`, `ProgramsScreen.kt`, `HistoryScreen.kt`, `SettingsScreen.kt`, `OnboardingScreen.kt`, `LanguagePicker.kt`, `CycleUi.kt`, `DateFormatting.kt`, `DayLabels.kt`, `theme/Theme.kt` | Screens, state holder, shared searchable language picker, CLDR date formatting, Material 3 theme |
| `core` | `Program.kt`, `ExerciseCatalog.kt`, `ExerciseIds.kt`, `LocaleTags.kt`, `ProgramTemplate.kt`, `ProgramScriptImport.kt`, `WorkoutEngine.kt`, `WorkoutState.kt`, `WorkoutSchedule.kt`, `WorkoutImport.kt`, `ReminderSchedule.kt`, `RestTimerRules.kt`, `Cycle.kt`, `HistoryStats.kt`, `StartingWeightCalculator.kt`, `Calculator.kt`, `WeightUnit.kt`, `AppDataCodec.kt`, `Profile.kt` | Pure logic: program parsing, locale tags, Unicode IDs, workout rules, import, stats, calculations, JSON codec |
| `data` | `AppDataStore.kt`, `SettingsStore.kt`, `ProgramTemplateRepository.kt`, `ReminderScheduler.kt`, `WorkoutReminderReceiver.kt`, `ReminderBootReceiver.kt`, `RestNotifier.kt` | SQLite workout store, settings, bundled templates, alarms and notifications |
| `i18n` | `LanguagePack.kt`, `LanguageRepository.kt`, `RemoteLanguagePack.kt`, `LanguagePackRemote.kt`, `LanguagePackStore.kt`, `LanguagePackManager.kt` | Language pack parsing (including optional template text), BCP 47 locale selection, English fallback, exercise name/alias catalog, GitHub catalogue/download client, validation (size, UTF-8, Git blob SHA-1, schema, conflicts, placeholders), SQLite cache, observable snapshot |

## Data flow

1. `MainActivity` gets the process-wide `LanguageRepository` instance and starts the Compose tree. `FreeLiftViewModel` and `WorkoutReminderReceiver` use the same instance.
2. `LanguageRepository` loads bundled `language-pack/*.json` assets, restores the cached remote catalogue and downloaded packs from `language_packs.db` (validating stored rows again), and exposes a `StateFlow<LanguagePackState>`. Every change rebuilds the merged pack map and the `ExerciseCatalog` from scratch so program parsing and history import accept built-in exercise IDs and names in any language, including downloaded ones.
3. `FreeLiftViewModel` loads `AppData` and `UserSettings` from local storage, restores a running rest timer, and schedules the next reminder. It reads the current exercise catalog and built-in template overlay text from the shared repository whenever it parses programs, so pack changes apply without an app restart.
4. The UI sends actions to the ViewModel or to the shared repository. The ViewModel calls `WorkoutEngine`, `HistoryStats`, `WorkoutImport`, or `CycleMath` and writes the new state through `AppDataStore` or `SettingsStore`. Language picker actions call repository methods; the manager runs network and cache work on `Dispatchers.IO` and publishes a new snapshot only after validation and storage succeed.
5. The ViewModel exposes Compose state. Screens collect repository state and recompose from it.
6. When a workout finishes, the ViewModel exposes the finished session and any new badges so `WorkoutSummaryDialog` can show them.

## Storage

All data is local and private to the app. See [storage.md](storage.md) for the schema, migration, and encryption options.

- `freelift.db` SQLite database (`AppDataStore` with `SQLiteOpenHelper`): `sessions` and `session_entries` hold workout history, `custom_programs` holds user programs, and `meta` holds small app state as JSON (`AppDataCodec`). WAL, foreign keys, transactions, and incremental writes are used.
- `settings_prefs` SharedPreferences: weight unit, default rest time, warm-up display, reminder settings, and rest timer state.
- `language_packs.db` SQLite database (`SqliteLanguagePackStore` with `SQLiteOpenHelper`, WAL, version 1): `catalogue` holds the last fetched GitHub listing, `meta` holds `last_checked_at`, and `downloads` holds validated remote pack JSON, SHA, size, and download time. It is separate from workout history and is not included in backups or cleared by Reset app data.
- `language_prefs` SharedPreferences: selected locale. When `locale` is absent, the app follows the system language. The legacy value `kr` is normalized to `ko`.
- Assets: `language-pack/*.json` and `workout-template/*.txt` are linked into APK assets by `app/build.gradle.kts`.

Older versions stored `AppData` as JSON in `workout_data` SharedPreferences. `AppDataStore` moves that data into `freelift.db` once on load and removes the old value.

## Network and permission rules

- The manifest declares `VIBRATE`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `INTERNET`, and `ACCESS_NETWORK_STATE`. The release workflow checks a strict allowlist; any unexpected permission fails the build.
- No network request happens on startup, in the background, or while browsing the language picker. The picker reads local state only. Online search and download/update each require a user confirmation dialog.
- Before a network action, `AndroidNetworkMonitor` checks `ConnectivityManager` and `NetworkCapabilities` for `NET_CAPABILITY_INTERNET` and `NET_CAPABILITY_VALIDATED`. A missing `NET_CAPABILITY_NOT_METERED` marks the connection as metered and adds a mobile-data warning to the dialog.
- The GitHub client uses fixed HTTPS URLs for `api.github.com` and `raw.githubusercontent.com` on `main`. Automatic redirects are disabled; each redirect target is checked against the HTTPS GitHub host allowlist before the next request. No user-supplied URL, token, cookie, or login exists. Requests use `HttpURLConnection` with timeouts and byte caps; there is no GitHub token and no retry loop. A 403 is treated as rate limited only with `x-ratelimit-remaining: 0` or `retry-after`; rate-limit responses expose `x-ratelimit-reset` or `retry-after` to the error message.
- Downloaded packs are data only. The app never executes downloaded code, loads HTML, or opens a WebView for pack content.
- Reminders use `AlarmManager` and a local `BroadcastReceiver`; there is no push service.
- Backups and imports use Android's document picker and are handled in memory.

## Build configuration

| Setting | Value |
| --- | --- |
| Module | Single app module |
| Application ID | `com.studioeaglestone.freelift` |
| `minSdk` / `targetSdk` / `compileSdk` | 26 / 36 / 36 |
| Version | `0.1.0` (`versionCode` 1) |
| Language | Kotlin 2.3.21, Java 17 target |
| UI | Jetpack Compose BOM 2025.11.01, Material 3 |
| Build plugin | Android Gradle Plugin 8.13.2 |
