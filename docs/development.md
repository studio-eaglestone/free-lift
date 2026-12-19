# Development

## Requirements

- JDK 21 (the project compiles with Java 17 target)
- Android SDK with API 36 installed
- Android Studio or the Gradle wrapper

`local.properties` holds the local Android SDK path. It is git-ignored and must not be committed.

## Build and test

From the repository root:

```bash
./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
```

Build a debug APK:

```bash
./gradlew :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`.

There is no CI workflow yet. Automated checks on pull requests are planned in [ROADMAP.md](../ROADMAP.md) item 4.

## Project layout

```text
app/src/main/java/com/studioeaglestone/freelift/
├── MainActivity.kt
├── core/     pure Kotlin game rules, parsers, stats, calculators
├── data/     SQLite data store, settings, templates, reminders
├── i18n/     language packs and string lookup
└── ui/       Compose screens, ViewModel, theme
language-pack/      ko.json, en.json (bundled as APK assets)
workout-template/   built-in program templates (bundled as APK assets)
```

`app/build.gradle.kts` adds `language-pack/` and `workout-template/` as asset source folders, so files in those folders are packaged in the APK. Unit tests also read these folders directly to check language key parity and template parsing.

## Tests

- `app/src/test/.../core/` covers workout rules, program parsing and script import, cycles, history stats, calculators, reminders, rest timer rules, backup decoding, and legacy brand cleanup.
- `app/src/test/.../i18n/LanguagePackTest.kt` checks that all language packs have the same keys, that values are not empty, that missing keys fall back to Korean, and that placeholders format correctly.

Run all unit tests with `./gradlew :app:testDebugUnitTest`.

## Repository rules

- All commit messages and pull request titles and descriptions are in English.
- One branch and one pull request per roadmap item. See [ROADMAP.md](../ROADMAP.md).
- Only the author changes the code, documentation, or repository. Bug reports and feature requests go through GitHub Issues.
- Report security problems privately as described in [SECURITY.md](../SECURITY.md).
- The project is source-available under the PolyForm Strict License 1.0.0. See [LICENSE](../LICENSE).
