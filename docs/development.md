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

The debug APK is written to `app/build/outputs/apk/debug/`. Debug builds use application ID `com.studioeaglestone.freelift.debug`, app name `FreeLift Debug`, and version name suffix `-debug` (for example `0.3.0-debug`). They install beside the release app and use the Android debug signing key.

## Release builds

GitHub Actions builds and publishes releases with [`.github/workflows/release.yml`](../.github/workflows/release.yml). Push a tag that matches `versionName` (for example `v0.1.0`) to start a release. The workflow:

1. Reads `versionName` and `versionCode` from Gradle (`:app:printVersion`).
2. Checks that a tag push matches `versionName`.
3. Runs the unit tests and builds the signed release APK with the keystore stored in GitHub Actions secrets.
4. Verifies the APK signature with `apksigner` and checks the package name, version, and permissions with `aapt2`. The release APK must contain the required permissions (`VIBRATE`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `INTERNET`, `ACCESS_NETWORK_STATE`) and may only add AndroidX Core's app-scoped `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` signature permission. Any other permission fails the build.
5. Writes `FreeLift-v<version>.apk` and `FreeLift-v<version>.apk.sha256`.
6. A separate release job creates a GitHub Release and attaches both files. It runs when a matching `v*` tag is pushed, or when the manual workflow run has **Publish this build as a GitHub Release** enabled on the default branch. A manual publish creates tag `v<version>` at the tested commit. If the tag or release already exists, the job fails with a clear message. The build job requires `.change-log/CHANGELOG-<version>.md` (for example `.change-log/CHANGELOG-0.1.1.md` for `v0.1.1`). For a `x.y.0` version, it also accepts `.change-log/CHANGELOG-<major>.<minor>.md` (for example `.change-log/CHANGELOG-0.1.md` for `v0.1.0`). It never publishes generated notes. Tags starting with `v0.` are marked as pre-releases.

Bump `appVersionName` and `appVersionCode` in `app/build.gradle.kts` before you push a tag. The workflow fails if the tag does not match `versionName`.

Add or update `.change-log/CHANGELOG-<version>.md` before you publish. For a `x.y.0` version, `.change-log/CHANGELOG-<major>.<minor>.md` is also accepted; for example, `v0.3.0` uses `.change-log/CHANGELOG-0.3.md`. Patch versions such as `v0.3.1` require an exact `.change-log/CHANGELOG-0.3.1.md` file. Keep links in that file as full URLs so they also work in the GitHub Release body. Describe only the changes in that version; do not add later features to an older file.

**Never write release notes in a new or free-form format.** Use the same release-note layout for every version. Start by copying [`.change-log/TEMPLATE.md`](../.change-log/TEMPLATE.md) to `.change-log/CHANGELOG-<version>.md`, then fill it in. AI agents must follow [`.agents/skills/feelift-release-notes/SKILL.md`](../.agents/skills/feelift-release-notes/SKILL.md) before editing any release note.

- Start with a centered header: version title, status line, a download button that links to the tag's APK, links to the APK, SHA-256 checksum, install guide, and user manual, and a **Versions** line that links to the other releases and the all-releases page.
- Keep a short summary and the install note visible below the header.
- Put the full details in `## Release details` as separate `<details>` accordions, one per category: `✨ New features`, `🐛 Bug fixes`, `⚙️ Improvements`, `🔒 Privacy and permissions`, `📝 Documentation and tooling`, and `📌 Not included`. Add only the categories that apply.
- Keep `## Before you update` outside the accordions so users see it without opening anything.
- Use full URLs with the exact version tag for APK, checksum, and version links.
- Copy the same body to the published GitHub Release with `gh release edit v<version> --notes-file .change-log/CHANGELOG-<version>.md`.

`ReleaseNotesTest` runs with `./gradlew :app:testDebugUnitTest`. It checks every `.change-log/CHANGELOG-*.md` file for the template header, status line, download and checksum links, Versions line, summary, install note, section order, details categories and their order, Links line, License line, and leftover template placeholders. It also fails when the current `appVersionName` has no matching changelog file. The release workflow fails when the notes file is missing, so always run the unit tests before you push a version tag.

To test the release build without publishing, run the workflow manually: GitHub Actions > Release APK > Run workflow. `workflow_dispatch` runs the tests, signing, and checks, then uploads the APK and checksum as workflow artifacts. It does not create a GitHub Release unless **Publish this build as a GitHub Release** is enabled on the default branch.

To publish a release from GitHub, run the workflow manually on `main` with **Publish this build as a GitHub Release** enabled. The workflow verifies the APK, creates tag `v<version>` at that commit, and publishes the GitHub Release with the matching changelog file as its body. Pushing a matching `v<version>` tag also triggers the release job.

### Signing key

Create one release keystore and keep it outside the repository. Back it up in at least two safe places. If you lose it, you cannot update the app with the same signing identity.

```bash
keytool -genkeypair -v \
  -keystore freelift-release.jks \
  -alias freelift \
  -keyalg RSA -keysize 4096 -validity 10000
```

Add these repository secrets in GitHub under Settings > Secrets and variables > Actions:

| Secret | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Base64 of the keystore file (`base64 freelift-release.jks \| tr -d '\n'`) |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Key alias, for example `freelift` |
| `ANDROID_KEY_PASSWORD` | Key password |

For a local signed release build, create `keystore.properties` in the repository root. It is git-ignored.

```properties
storeFile=/absolute/path/to/freelift-release.jks
storePassword=...
keyAlias=freelift
keyPassword=...
```

Then run:

```bash
./gradlew :app:assembleRelease :app:testDebugUnitTest
```

The signed APK is written to `app/build/outputs/apk/release/app-release.apk`. Without `keystore.properties`, the release build is unsigned. Debug and release APKs use different signing keys, so they cannot overwrite each other. Debug builds use application ID `com.studioeaglestone.freelift.debug` and app name `FreeLift Debug`, so they install as a separate app beside the release build.

### Fix an install conflict after a debug build

If a device has an older debug build installed under the release package ID `com.studioeaglestone.freelift`, Android rejects a release update with “App not installed as package conflicts with an existing package”. Release APKs use the same signing key for every version, so updates between release versions install normally. To replace an old debug build:

1. Open the installed app and export a JSON backup (**Settings > Backup > Export JSON**).
2. Uninstall the old app. This deletes its local data.
3. Download `FreeLift-v<version>.apk` from GitHub Releases and install it.
4. Open FreeLift. On the welcome screen, tap **Skip and start now**. Open **Settings > Backup > Import history** and choose the backup file. Workout history, custom programs, language, weight unit, default rest time, warm-up display, workout feedback switches, recovery cycle and failure rules, per-workout increase, per-exercise increments, and workout reminder settings are restored. Downloaded language packs are not in the backup; if the saved language pack is not installed, the app follows the system language. Backups from older versions do not contain settings, so importing one keeps the current settings.

Do not install debug builds on a phone that uses the release app. Use the separate `FreeLift Debug` app for local testing.

## Automated checks

Automated checks on pull requests are planned in [ROADMAP.md](ROADMAP.md) item 4. The release workflow runs `:app:testDebugUnitTest` on tag pushes.

## Project layout

```text
app/src/main/java/com/studioeaglestone/freelift/
├── MainActivity.kt
├── core/     pure Kotlin game rules, parsers, stats, calculators
├── data/     SQLite data store, settings, templates, reminders
├── i18n/     language packs, validation, remote client, SQLite cache, snapshot manager
└── ui/       Compose screens, ViewModel, theme
language-pack/      <locale>/<locale>.json and <locale>/workout-template/*.txt
                    (only en and ko are packaged in the APK; vi and other locales are remote-only)
docs/               documentation, README, roadmap, security policy, notices
LICENSE             PolyForm Strict License 1.0.0
.change-log/        release notes (not packaged in the APK or release artifacts)
```

`app/build.gradle.kts` uses a Gradle `Sync` task to copy only `language-pack/en/` and `language-pack/ko/` into `build/generated/languageAssets`, which is added as the asset source folder for the APK. The root `workout-template/` folder no longer exists. Unit tests read every folder under `language-pack/` directly to check language key parity, exercise alias resolution, template structure, and language purity.

## Tests

- `app/src/test/.../core/` covers workout rules, program parsing and script import, built-in exercise IDs and multilingual names, periodization and failure modes, history editing rules, cycle milestones, history stats including the best Big 3 record, calculators, reminders, rest timer rules, backup decoding, backup settings, legacy brand cleanup, and release note template checks. `TestExercises` builds the exercise catalog from `language-pack/` for parser and import tests. `ReleaseNotesTest` reads `.change-log/` directly.
- `app/src/test/.../cucumber/` and `app/src/test/resources/features/` use Cucumber-JVM (`RunCucumberTest` and `ProgramSteps`) to cover all five built-in programs in English, Korean, and Vietnamese (including structure equality with English), the template syntax, localization, schedule settings, and script import with 280 scenarios.
- `app/src/test/.../i18n/LanguagePackTest.kt` discovers every `<locale>/<locale>.json` pack in `language-pack/` (including remote-only `vi`) and checks strict parsing, file name and locale agreement, no duplicate locales, key parity, non-empty values, English fallback, placeholder formatting, no Hangul in non-Korean packs, and that every built-in exercise display name, alias, and ID resolves to the right exercise without conflicts. Repository template tests check all five single-language templates per locale, no mixed language tags, structure equality with English, and localized names/days.
- `app/src/test/.../i18n/RemoteLanguagePackTest.kt` covers Git Trees catalogue parsing (v1 root files ignored, incomplete folders ignored, truncated response rejected, bad SHA/size rejected), locale/file-name rules, Git blob SHA-1, size/UTF-8/schema/identity/bundled-locale checks, exercise conflict and placeholder validation, template validation (missing/oversize/SHA/Hangul/structural drift), and language option statuses including template-only updates.
- `app/src/test/.../i18n/LanguagePackRemoteTest.kt` uses a fake transport to cover the Git Trees URL and fixed raw URLs for the JSON plus all five templates, URL allowlist, manual redirect handling, rate-limit header classification, size limits, and transport failures without calling GitHub.
- `app/src/test/.../i18n/LanguagePackManagerTest.kt` uses an in-memory store and fake remote to cover bundled plus downloaded merge, invalid or conflicting stored rows and templates, catalogue refresh and failures, download validation and storage errors, atomic save/reparse, template-only update success/failure, removal dropping templates, and exercise/template rebuilds without calling GitHub.
- `LocaleTagsTest` covers BCP 47 matching, `ExerciseIdsTest` covers Unicode IDs, and `ui/DateFormattingTest` covers CLDR skeleton selection with a test seam. Template tests check locale-to-English per-ID fallback, built-in custom exercise ID alignment, and that custom programs keep their saved text.

Run all unit tests with `./gradlew :app:testDebugUnitTest`.

## Repository rules

- All commit messages and pull request titles and descriptions are in English.
- One branch and one pull request per roadmap item. See [ROADMAP.md](ROADMAP.md).
- Only the author changes the code, documentation, or repository. Bug reports and feature requests go through GitHub Issues.
- Report security problems privately as described in [SECURITY.md](SECURITY.md).
- The project is source-available under the PolyForm Strict License 1.0.0. See [LICENSE](../LICENSE).
