# Architecture

FreeLift is a single-module Android app written in Kotlin with Jetpack Compose and Material 3. It has no backend, no network access, and no external services.

## Overview

```text
MainActivity
  └─ FreeLiftApp (Compose UI: onboarding, 4 tabs, summary dialog)
       ├─ WorkoutScreen / ProgramsScreen / HistoryScreen / SettingsScreen / OnboardingScreen
       └─ FreeLiftViewModel
            ├─ core/   pure Kotlin rules: programs, workout engine, stats, import, calculators
            ├─ data/   SQLite database store, settings, template assets, local reminders
            └─ i18n/   language packs and string lookup
```

## Packages

| Package | Files | Role |
| --- | --- | --- |
| root | `MainActivity.kt` | Entry point, Compose root, top bar, bottom navigation, onboarding gate, summary dialog |
| `ui` | `FreeLiftViewModel.kt`, `WorkoutScreen.kt`, `ProgramsScreen.kt`, `HistoryScreen.kt`, `SettingsScreen.kt`, `OnboardingScreen.kt`, `LanguagePicker.kt`, `CycleUi.kt`, `DateFormatting.kt`, `DayLabels.kt`, `theme/Theme.kt` | Screens, state holder, shared searchable language picker, CLDR date formatting, Material 3 theme |
| `core` | `Program.kt`, `ExerciseCatalog.kt`, `ExerciseIds.kt`, `LocaleTags.kt`, `ProgramTemplate.kt`, `ProgramScriptImport.kt`, `WorkoutEngine.kt`, `WorkoutState.kt`, `WorkoutSchedule.kt`, `WorkoutImport.kt`, `ReminderSchedule.kt`, `RestTimerRules.kt`, `Cycle.kt`, `HistoryStats.kt`, `StartingWeightCalculator.kt`, `Calculator.kt`, `WeightUnit.kt`, `AppDataCodec.kt`, `Profile.kt` | Pure logic: program parsing, locale tags, Unicode IDs, workout rules, import, stats, calculations, JSON codec |
| `data` | `AppDataStore.kt`, `SettingsStore.kt`, `ProgramTemplateRepository.kt`, `ReminderScheduler.kt`, `WorkoutReminderReceiver.kt`, `ReminderBootReceiver.kt`, `RestNotifier.kt` | SQLite workout store, settings, bundled templates, alarms and notifications |
| `i18n` | `LanguagePack.kt`, `LanguageRepository.kt` | Language pack parsing, BCP 47 locale selection, English string fallback, exercise name/alias catalog |

## Data flow

1. `MainActivity` creates `LanguageRepository` and starts the Compose tree.
2. `FreeLiftViewModel` loads `AppData` and `UserSettings` from local storage, restores a running rest timer, and schedules the next reminder. It also builds an `ExerciseCatalog` from every language pack so program parsing and history import accept built-in exercise IDs and names in any language.
3. The UI sends actions to the ViewModel. The ViewModel calls `WorkoutEngine`, `HistoryStats`, `WorkoutImport`, or `CycleMath` and writes the new state through `AppDataStore` or `SettingsStore`.
4. The ViewModel exposes Compose state. Screens recompose from that state.
5. When a workout finishes, the ViewModel exposes the finished session and any new badges so `WorkoutSummaryDialog` can show them.

## Storage

All data is local and private to the app. See [storage.md](storage.md) for the schema, migration, and encryption options.

- `freelift.db` SQLite database (`AppDataStore` with `SQLiteOpenHelper`): `sessions` and `session_entries` hold workout history, `custom_programs` holds user programs, and `meta` holds small app state as JSON (`AppDataCodec`). WAL, foreign keys, transactions, and incremental writes are used.
- `settings_prefs` SharedPreferences: weight unit, default rest time, warm-up display, reminder settings, and rest timer state.
- `language_prefs` SharedPreferences: selected locale. When `locale` is absent, the app follows the system language. The legacy value `kr` is normalized to `ko`.
- Assets: `language-pack/*.json` and `workout-template/*.txt` are linked into APK assets by `app/build.gradle.kts`.

Older versions stored `AppData` as JSON in `workout_data` SharedPreferences. `AppDataStore` moves that data into `freelift.db` once on load and removes the old value.

## Offline rules

- The manifest declares only `VIBRATE`, `POST_NOTIFICATIONS`, and `RECEIVE_BOOT_COMPLETED`. There is no `INTERNET` permission.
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
