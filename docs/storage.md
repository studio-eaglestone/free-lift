# Storage

FreeLift keeps user data on the device. There is no server, no account, and no background network access. The app declares network permissions only for user-requested language pack searches and downloads from GitHub. This document explains how the app stores data, the modern Android storage options that were reviewed, and the encryption options considered.

## Current implementation

### Workout database

Workout data is stored in a private SQLite database: `freelift.db` in the app's `databases/` folder. FreeLift uses Android's built-in SQLite API through `SQLiteOpenHelper` (`data/AppDataStore.kt`).

- Write-ahead logging (WAL) and foreign keys are enabled.
- Each save runs in one transaction.
- Only changed sessions and programs are written. A new workout is a small insert, not a rewrite of all history.
- Sessions are read newest first (`finished_at DESC`) with an index.

| Table | Contents |
| --- | --- |
| `meta` | One JSON row with small app state: profile, onboarding flag, active program, active workout, progress, goals, schedule, cycle, recovery block, per-exercise increment overrides, and seen badges. Encoded by `AppDataCodec`. |
| `sessions` | One row per finished workout: id, day index, day title, start and finish time, and a recovery-week flag (`recovery_week`, added in database version 2). |
| `session_entries` | One row per exercise in a session: exercise id, name, type, weight, sets, reps, failure and deload flags, next weight and next target. Foreign key to `sessions` with `ON DELETE CASCADE`. |
| `custom_programs` | User-made program templates by id. |

Small settings stay in `SharedPreferences`: `settings_prefs` (unit, rest time, warm-up, workout feedback switches, reminder, rest timer state, periodic recovery weeks, failure rule, per-workout increase, cycle start weight mode, next-cycle increase) and `language_prefs` (selected locale).

### Language pack cache

Downloaded language packs and the cached remote language list use a separate private SQLite database: `language_packs.db` in the app's `databases/` folder (`i18n/LanguagePackStore.kt`, `SQLiteOpenHelper`, WAL, version 2). The app avoids Room here too. The version 2 upgrade drops and recreates the disposable cache tables, so v1 cached rows are discarded.

| Table | Contents |
| --- | --- |
| `catalogue` | Last successful GitHub listing: locale, file name, Git blob SHA, size, and listing time |
| `catalogue_templates` | Template metadata for each listed pack: locale, template id, file name, Git blob SHA, and size |
| `meta` | Small key-value metadata; currently `last_checked_at` in epoch milliseconds |
| `downloads` | Downloaded packs keyed by locale: file name, SHA, byte size, raw JSON text, and download time |
| `downloaded_templates` | Downloaded single-language built-in templates keyed by locale and template id: file name, SHA, byte size, raw text, and download time |

- Bundled packs and templates in the APK (`language-pack/en/`, `language-pack/ko/`) are always authoritative; a remote file cannot replace a bundled locale.
- A catalogue refresh replaces `catalogue` and `catalogue_templates` and updates `last_checked_at` in one transaction. A download or update writes the pack row and all five template rows with its download time in one transaction and is reparsed from storage before it becomes active. Deleting a pack deletes its template rows in the same transaction. If a stored download or one of its templates fails validation on load, the app logs it, skips it, and deletes the stored pack.
- Downloaded packs are cache, not user data. Backup export/import do not include them; the **Remove** action in the language picker deletes a downloaded pack and its templates. Removing the active pack returns the app to **Follow system language**; custom programs are unchanged. **Reset app data** clears downloaded packs, their templates, the cached GitHub language list, and the selected language, returning to bundled packs and **Follow system language**.
- Validation before saving or activating a remote pack checks the exact five-template file set, JSON 256 KiB and template 32 KiB size caps, strict UTF-8, listed sizes and Git blob SHA-1, strict `parseLanguagePack` schema (the v1 `templates` field is ignored), locale/folder/file identity, bundled-locale collision, exercise name/alias conflicts, placeholder parity against bundled English, template parsing, structural equality with the English template, and no Hangul in non-Korean templates. Storage format details are in [languages.md](languages.md) and [remote-language-packs-v2.md](remote-language-packs-v2.md).

### Migration from the old store

Older versions stored all workout data as one JSON string in the `workout_data` SharedPreferences file. On load, `AppDataStore` checks for that value. If the database is empty, the JSON is decoded, cleaned of legacy brand text by `LegacyBrandCleanup`, and written to the database in one transaction. The old key is removed after a successful migration. Old backup files go through the same decoder and cleanup on import.

### Backups and imports

Backup export writes a JSON file to a location chosen with Android's document picker. Import reads only the file chosen by the user. Backup files are plain JSON and are not encrypted by FreeLift; keep them in a safe place.

A FreeLift JSON backup contains workout data (history, progress, active workout, profile, schedule, goals, custom programs, per-exercise increment overrides, and recovery block) plus user settings: selected language or **Follow system language**, weight unit, default rest time, warm-up display, workout reminder enabled and time, rest timer sound, celebration animation, planned recovery weeks, failure rule, per-workout increase, cycle start weight mode, next-cycle increase, and cycle increase amount. Downloaded language packs and templates remain cache and are not included. On import, a saved explicit language is restored only when that pack is installed on the device; otherwise the app follows the system language. Importing an older backup without settings or language fields restores its workout data and keeps the current settings and language. Importing a FreeLift backup replaces the current saved data and settings; importing history from another app merges sessions by id.

## Modern Android storage options reviewed

| Option | Best for | Notes |
| --- | --- | --- |
| `SharedPreferences` | Small key-value settings | Simple but synchronous and rewrites the whole file. It is no longer the recommended choice for new code. FreeLift keeps only small settings here. |
| Preferences DataStore | Small key-value settings | Replacement for SharedPreferences. Asynchronous with coroutines and Flow, atomic read-modify-write, and no blocking main-thread reads. Needs the `androidx.datastore` dependency. |
| Typed DataStore | One typed settings or state object | Uses a serializer (for example Proto or JSON) with migrations. |
| Room (SQLite) | Structured, queryable records | Android's recommended database layer over SQLite. Compile-time query checks, entities and DAOs, and versioned migrations. Needs the Room and KSP dependencies. |
| `SQLiteOpenHelper` (SQLite) | Structured records with no extra dependency | Built into Android. Full SQL control; schema migrations are written by hand. |
| Files / MediaStore | Large files, exports, media | Use app-private files for internal data and the Storage Access Framework for user-chosen documents. |

### Decision

Workout history is a growing list of structured records. FreeLift moved it from one SharedPreferences JSON string to SQLite because SQLite gives transactions, indexed queries, and incremental writes. The app uses the built-in `SQLiteOpenHelper` instead of Room to keep the build simple and avoid adding libraries or build plugins. The language pack catalogue and downloads use the same built-in helper approach in a separate database so the disposable cache stays separate from workout history. Schemas are versioned (`DATABASE_VERSION`) so later versions can add migrations. Moving settings from SharedPreferences to DataStore is a possible later cleanup; it does not affect workout records.

## Encryption options reviewed

| Option | What it gives | Status |
| --- | --- | --- |
| Android file-based encryption (FBE) | Encryption managed by Android. All devices launching with Android 10 or newer must use it. App data is encrypted at rest with device and user keys. | Active by default on modern devices. |
| App-private storage sandbox | Normal apps cannot read another app's private database or preferences. | Used for `freelift.db`, `language_packs.db`, and SharedPreferences. |
| Jetpack Security `EncryptedSharedPreferences` / `EncryptedFile` | Keystore-backed encrypted preferences and files. | Not used. All `security-crypto` APIs were deprecated in version 1.1.0 and the library has no further releases. |
| SQLCipher for Android | Transparent AES-256 encryption of the SQLite database file. Integrates with Room or a support helper factory. The app must manage the passphrase. | Not enabled. SQLCipher is a third-party native library. It adds native binaries and app size, which conflicts with keeping FreeLift free of extra libraries. |
| Android Keystore with AES-GCM | Non-exportable keys in the Keystore. The recommended cipher is `AES/GCM/NoPadding`. | Could wrap a random SQLCipher passphrase or encrypt selected values. Not needed for the current app-private SQLite file, which is protected by FBE. |

### Possible future hardening

If the threat model later needs protection on rooted devices or against extracted files, the clean path is SQLCipher for Android with a random per-install passphrase wrapped by an Android Keystore AES-GCM key. The wrapped passphrase would live in app-private storage. Another option is optional passphrase encryption for backup JSON files. Neither is implemented now.

## References

- [Android data and file storage overview](https://developer.android.com/guide/topics/data)
- [Save data in a local database using Room](https://developer.android.com/training/data-storage/room)
- [Jetpack DataStore](https://developer.android.com/topic/libraries/architecture/datastore)
- [Android cryptography](https://developer.android.com/privacy-and-security/cryptography)
- [Android Keystore system](https://developer.android.com/privacy-and-security/keystore)
- [Android file-based encryption](https://source.android.com/docs/security/features/encryption/file-based)
- [SQLCipher for Android](https://github.com/sqlcipher/sqlcipher-android)
