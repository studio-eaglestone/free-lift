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

## Release builds

GitHub Actions builds and publishes releases with [`.github/workflows/release.yml`](../.github/workflows/release.yml). Push a tag that matches `versionName` (for example `v0.1.0`) to start a release. The workflow:

1. Reads `versionName` and `versionCode` from Gradle (`:app:printVersion`).
2. Checks that a tag push matches `versionName`.
3. Runs the unit tests and builds the signed release APK with the keystore stored in GitHub Actions secrets.
4. Verifies the APK signature with `apksigner` and checks the package name, version, and permissions with `aapt2`. The release APK must contain the required permissions (`VIBRATE`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `INTERNET`, `ACCESS_NETWORK_STATE`) and may only add AndroidX Core's app-scoped `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` signature permission. Any other permission fails the build.
5. Writes `FreeLift-v<version>.apk` and `FreeLift-v<version>.apk.sha256`.
6. A separate release job creates a GitHub Release and attaches both files. It runs when a matching `v*` tag is pushed, or when the manual workflow run has **Publish this build as a GitHub Release** enabled on the default branch. A manual publish creates tag `v<version>` at the tested commit. If the tag or release already exists, the job fails with a clear message. If `CHANGELOG-<version>.md` exists and is not empty (for example `CHANGELOG-0.1.1.md` for `v0.1.1`), the job uses that file as the release notes. Otherwise, it checks `CHANGELOG-<major>.<minor>.md` (for example `CHANGELOG-0.1.md` for `v0.1.0`). Otherwise, it uses GitHub's generated notes. Tags starting with `v0.` are marked as pre-releases.

Bump `appVersionName` and `appVersionCode` in `app/build.gradle.kts` before you push a tag. The workflow fails if the tag does not match `versionName`.

Add or update `CHANGELOG-<version>.md` (preferred) or `CHANGELOG-<major>.<minor>.md` before you publish. For `v0.1.0`, `CHANGELOG-0.1.md` is used. Keep links in that file as full URLs so they also work in the GitHub Release body.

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

The signed APK is written to `app/build/outputs/apk/release/app-release.apk`. Without `keystore.properties`, the release build is unsigned. Debug and release APKs use different signing keys, so they cannot overwrite each other; export a JSON backup before you replace a debug build with a release build.

## Automated checks

Automated checks on pull requests are planned in [ROADMAP.md](../ROADMAP.md) item 4. The release workflow runs `:app:testDebugUnitTest` on tag pushes.

## Project layout

```text
app/src/main/java/com/studioeaglestone/freelift/
├── MainActivity.kt
├── core/     pure Kotlin game rules, parsers, stats, calculators
├── data/     SQLite data store, settings, templates, reminders
├── i18n/     language packs, validation, remote client, SQLite cache, snapshot manager
└── ui/       Compose screens, ViewModel, theme
language-pack/      ko.json, en.json, vi.json (bundled as APK assets)
workout-template/   built-in program templates (bundled as APK assets)
```

`app/build.gradle.kts` adds `language-pack/` and `workout-template/` as asset source folders, so files in those folders are packaged in the APK. Unit tests also read these folders directly to check language key parity, exercise alias resolution, and template parsing.

## Tests

- `app/src/test/.../core/` covers workout rules, program parsing and script import, built-in exercise IDs and multilingual names, cycles, history stats, calculators, reminders, rest timer rules, backup decoding, and legacy brand cleanup. `TestExercises` builds the exercise catalog from `language-pack/` for parser and import tests.
- `app/src/test/.../i18n/LanguagePackTest.kt` discovers every pack in `language-pack/` and checks strict parsing, optional `templates` validation, file name and locale agreement, no duplicate locales, key parity, non-empty values, English fallback, placeholder formatting, and that every built-in exercise display name, alias, and ID resolves to the right exercise without conflicts.
- `app/src/test/.../i18n/RemoteLanguagePackTest.kt` covers catalogue parsing, locale/file-name rules, Git blob SHA-1, size/UTF-8/schema/identity/bundled-locale checks, exercise conflict (including existing downloaded packs) and placeholder validation, and language option statuses.
- `app/src/test/.../i18n/LanguagePackRemoteTest.kt` uses a fake transport to cover the GitHub client URL allowlist, manual redirect handling, rate-limit header classification, size limits, and transport failures without calling GitHub.
- `app/src/test/.../i18n/LanguagePackManagerTest.kt` uses an in-memory store and fake remote to cover bundled plus downloaded merge, invalid or conflicting stored rows, catalogue refresh and failures, download validation and storage errors, update success/failure, removal, and exercise catalog rebuilds without calling GitHub.
- `LocaleTagsTest` covers BCP 47 matching, `ExerciseIdsTest` covers Unicode IDs, and `ui/DateFormattingTest` covers CLDR skeleton selection with a test seam. Template tests loop over all bundled locales and an unsupported locale to check English fallback and `templates` overlay behavior.

Run all unit tests with `./gradlew :app:testDebugUnitTest`.

## Repository rules

- All commit messages and pull request titles and descriptions are in English.
- One branch and one pull request per roadmap item. See [ROADMAP.md](../ROADMAP.md).
- Only the author changes the code, documentation, or repository. Bug reports and feature requests go through GitHub Issues.
- Report security problems privately as described in [SECURITY.md](../SECURITY.md).
- The project is source-available under the PolyForm Strict License 1.0.0. See [LICENSE](../LICENSE).
