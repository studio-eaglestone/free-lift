# Architecture

FreeLift is a single-module Android app written in Kotlin with Jetpack Compose and Material 3. It has no backend or external services. Its only network use is GitHub: the opt-in language pack client and the throttled content catalogue check.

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
| `ui` | `FreeLiftViewModel.kt`, `WorkoutScreen.kt`, `ProgramsScreen.kt`, `HistoryScreen.kt`, `SettingsScreen.kt`, `OnboardingScreen.kt`, `LanguagePicker.kt`, `CycleUi.kt`, `PeriodizationUi.kt`, `Celebration.kt`, `DateFormatting.kt`, `DayLabels.kt`, `theme/Theme.kt` | Screens, state holder, shared searchable language picker, periodic recovery card, confetti overlay, CLDR date formatting, Material 3 theme |
| `core` | `Program.kt`, `ExerciseCatalog.kt`, `ExerciseIds.kt`, `LocaleTags.kt`, `ProgramTemplate.kt`, `ProgramScriptImport.kt`, `WorkoutEngine.kt`, `WorkoutState.kt`, `WorkoutSchedule.kt`, `WorkoutImport.kt`, `ReminderSchedule.kt`, `RestTimerRules.kt`, `Periodization.kt`, `HistoryEditRules.kt`, `Cycle.kt`, `HistoryStats.kt`, `StartingWeightCalculator.kt`, `Calculator.kt`, `WeightUnit.kt`, `AppDataCodec.kt`, `Profile.kt` | Pure logic: program parsing, locale tags, Unicode IDs, workout rules, import, stats, recovery-week block arithmetic, history edit clamps, calculations, JSON codec |
| `data` | `AppDataStore.kt`, `SettingsStore.kt`, `BackupSettingsCodec.kt`, `ProgramTemplateRepository.kt`, `ReminderScheduler.kt`, `WorkoutReminderReceiver.kt`, `ReminderBootReceiver.kt`, `RestNotifier.kt`, `CelebrationSound.kt` | SQLite workout store, settings, backup settings codec, bundled templates, alarms, notifications, rest timer bell, and celebration sound |
| `i18n` | `LanguagePack.kt`, `LanguageRepository.kt`, `RemoteLanguagePack.kt`, `LanguagePackRemote.kt`, `LanguagePackStore.kt`, `LanguagePackManager.kt` | Language pack parsing, BCP 47 locale selection, English fallback, exercise name/alias catalog, bundled/downloaded template resolution, Git Trees catalogue and pack/template download client, validation (size, UTF-8, Git blob SHA-1, schema, conflicts, placeholders, template structure, language purity), SQLite cache, observable snapshot |

## Data flow

1. `MainActivity` gets the process-wide `LanguageRepository` instance and starts the Compose tree. `FreeLiftViewModel` and `WorkoutReminderReceiver` use the same instance.
2. `LanguageRepository` loads bundled `language-pack/<locale>/<locale>.json` and `workout-template/*.txt` assets (only `en` and `ko`), restores the cached remote catalogue, downloaded packs, and downloaded templates from `language_packs.db` (validating stored rows again), and exposes a `StateFlow<LanguagePackState>`. Every change rebuilds the merged pack map, template map, and `ExerciseCatalog` from scratch so program parsing and history import accept built-in exercise IDs and names in any language, including downloaded ones.
3. `FreeLiftViewModel` loads `AppData` and `UserSettings` from local storage, restores a running rest timer, and schedules the next reminder. `ProgramTemplateRepository` parses built-in programs from the active locale's templates (falling back to English per template ID) and aligns non-built-in exercise IDs with the canonical English template. It reads the shared repository whenever it parses programs, so language and pack changes apply without an app restart. Custom programs are parsed from their stored text unchanged.
4. The UI sends actions to the ViewModel or to the shared repository. The ViewModel calls `WorkoutEngine`, `HistoryStats`, `WorkoutImport`, or `CycleMath` and writes the new state through `AppDataStore` or `SettingsStore`. Language picker actions call repository methods; the manager runs network and cache work on `Dispatchers.IO` and publishes a new snapshot only after validation and storage succeed.
5. The ViewModel exposes Compose state. Screens collect repository state and recompose from it.
6. When a workout finishes, the ViewModel exposes the finished session and any new badges so `WorkoutSummaryDialog` can show them.

## Storage

All data is local and private to the app. See [storage.md](storage.md) for the schema, migration, and encryption options.

- `freelift.db` SQLite database (`AppDataStore` with `SQLiteOpenHelper`): `sessions` and `session_entries` hold workout history, `custom_programs` holds user programs, and `meta` holds small app state as JSON (`AppDataCodec`). WAL, foreign keys, transactions, and incremental writes are used.
- `settings_prefs` SharedPreferences: weight unit, default rest time, warm-up display, workout feedback switches (rest timer sound, celebration), periodic recovery week and failure-rule settings, reminder settings, and rest timer state.
- `language_packs.db` SQLite database (`SqliteLanguagePackStore` with `SQLiteOpenHelper`, WAL, version 2): `catalogue` holds the last fetched GitHub listing, `catalogue_templates` holds template metadata, `meta` holds `last_checked_at`, `downloads` holds validated pack JSON, SHA, size, and download time, and `downloaded_templates` holds validated single-language template text, SHA, and size. It is separate from workout history and is not included in backups. **Reset app data** clears this cache. The version 2 upgrade drops and recreates the disposable cache tables.
- `language_prefs` SharedPreferences: selected locale. When `locale` is absent, the app follows the system language. The legacy value `kr` is normalized to `ko`.
- Assets: `app/build.gradle.kts` copies only `language-pack/en/` and `language-pack/ko/` into generated APK assets (`language-pack/<locale>/<locale>.json` and `language-pack/<locale>/workout-template/*.txt`). Other locale folders stay in the repository for remote download.

Older versions stored `AppData` as JSON in `workout_data` SharedPreferences. `AppDataStore` moves that data into `freelift.db` once on load and removes the old value.

## Network and permission rules

- The manifest declares `VIBRATE`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `INTERNET`, and `ACCESS_NETWORK_STATE`. The release workflow checks a strict allowlist; any unexpected permission fails the build.
- The only request at startup is the content catalogue check after onboarding. It runs on a validated, unmetered connection, is throttled to once every 6 hours, sends no user data, and uses one fixed `raw.githubusercontent.com` URL. A failed check is silent. While browsing the language picker, no network request happens; the picker reads local state only. Online search and download/update each require a user confirmation dialog.
- `ContentRepository` loads the bundled `content/catalog.json` asset and stores the installed version, last check time, and declined version in `content_prefs`. `ContentCatalog` validates schema, version, unique achievement IDs, known metrics, positive targets, localized text, and parses each programme template in all three languages against the English template. `installUpdate` writes the already-fetched catalogue only after consent.
- Before a network action, `AndroidNetworkMonitor` checks `ConnectivityManager` and `NetworkCapabilities` for `NET_CAPABILITY_INTERNET` and `NET_CAPABILITY_VALIDATED`. A missing `NET_CAPABILITY_NOT_METERED` marks the connection as metered and adds a mobile-data warning to the dialog.
- The GitHub client uses one fixed Git Trees API URL on `api.github.com` (`git/trees/main?recursive=1`) for the listing and fixed raw URLs on `raw.githubusercontent.com` for `<locale>.json` and all five `workout-template/*.txt` files. Automatic redirects are disabled; each redirect target is checked against the HTTPS GitHub host allowlist before the next request. No user-supplied URL, token, cookie, or login exists. Requests use `HttpURLConnection` with timeouts and byte caps; there is no GitHub token and no retry loop. A 403 is treated as rate limited only with `x-ratelimit-remaining: 0` or `retry-after`; rate-limit responses expose `x-ratelimit-reset` or `retry-after` to the error message.
- Downloaded packs are data only. The app never executes downloaded code, loads HTML, or opens a WebView for pack content.
- Reminders use `AlarmManager` and a local `BroadcastReceiver`; there is no push service.
- Backups and imports use Android's document picker and are handled in memory. FreeLift JSON backups combine workout data with the `settings_prefs` values and the `language_prefs` selection; downloaded language pack cache is not included.

## Build configuration

| Setting | Value |
| --- | --- |
| Module | Single app module |
| Application ID | `com.studioeaglestone.freelift` |
| `minSdk` / `targetSdk` / `compileSdk` | 26 / 36 / 36 |
| Version | `0.3.0` (`versionCode` 3) |
| Language | Kotlin 2.3.21, Java 17 target |
| UI | Jetpack Compose BOM 2025.11.01, Material 3 |
| Build plugin | Android Gradle Plugin 8.13.2 |
