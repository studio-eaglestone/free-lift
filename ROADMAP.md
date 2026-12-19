# FreeLift Roadmap and Follow-up Plan

This file records the follow-up work after the brand-name cleanup and the documentation update.

Status date: 2026-12-19

## Priorities and status

| # | Item | Priority | Status |
| --- | --- | --- | --- |
| 1 | Clean legacy brand text from saved data | High | Planned |
| 2 | Align README with the current app | High | Done |
| 3 | Release preparation and legal documents | High to medium | Partly done |
| 4 | Automated checks (CI) | Medium | Planned |
| 5 | Repository cleanup | Medium | Planned |
| 6 | Data stability tests | Medium | Planned |
| 7 | Feature ideas for after release | Medium, after release | Planned |
| 8 | Feedback policy (issues only) | Low | Done |

## Delivery plan

After pull request #1 is merged into `main`, each numbered item gets its own branch from `main` and its own pull request against `main`.

Only the author can change the code, documentation, or repository. Bug reports and feature requests are accepted through GitHub Issues.

- Use one branch per item. Examples: `fix/saved-brand-cleanup`, `ci/add-github-actions`, `chore/repo-cleanup`.
- Keep each pull request focused on one item.
- Write all commit messages and pull request titles and descriptions in English.
- Run `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest` before you open a pull request.
- Update this file when an item starts or finishes.

## 1. Clean legacy brand text from saved data

**Priority:** High

**Status:** Planned

Some existing users have program descriptions and imported backup data that still contain an old third-party app name. The code uses generic labels now, but saved user data is not changed. The test emulator has one example: a program description from an old script still shows the old app name.

Tasks:

- Add a one-time migration on app data load. Replace known legacy brand text in stored program descriptions and related saved fields with generic text.
- Apply the same cleanup when importing old FreeLift JSON backups and history files from other apps.
- Keep the original format-detection keys in importers so old files still load.
- Do not change unrelated user-written text, such as custom exercise names.
- Add tests for the migration and old backup import.

Done when: old saved data and old backups show generic text, old files still import, and tests cover the migration.

## 2. Align README with the current app

**Priority:** High

**Status:** Done

The README now uses a short homepage layout with the logo, a feature summary, and links to `docs/`. Detailed feature, architecture, development, language, and privacy notes live under `docs/`. The language section points to `language-pack/`.

Follow-up: keep the README and `docs/` in sync with each future pull request. Add screenshots after item 1 and CI/release badges after item 4 and the first release.

## 3. Release preparation and legal documents

**Priority:** High to medium

**Status:** Partly done

Done:

- Added the PolyForm Strict License 1.0.0 `LICENSE`: free to use for noncommercial purposes, no changes, and no redistribution.
- Added `SECURITY.md` and `CODE_OF_CONDUCT.md`.
- Added a privacy document and a neutral trademark notice to the README.
- Changed the Korean language code from `kr` to `ko` and migrated saved language settings.
- Documented the English rule for commit messages and pull requests.

Remaining:

- Create a release signing key. Keep the keystore and passwords out of the repository. The `.gitignore` already covers common key and password files.
- Bump `versionCode` and `versionName` for each release.
- Build and check the release build.
- Enable private vulnerability reporting in the GitHub repository settings.
- Add repository topics such as `android`, `strength-training`, `workout-tracker`, `kotlin`, and `jetpack-compose`.
- Publish the APK on GitHub Releases when the app is ready.
- Review the privacy document before the first public release.
- Add third-party license notices for the included libraries.

## 4. Automated checks (CI)

**Priority:** Medium

**Status:** Planned

Tasks:

- Add a GitHub Actions workflow for pull requests and pushes to `main`.
- Set up JDK 21.
- Run `./gradlew :app:compileDebugKotlin :app:testDebugUnitTest`.
- Keep the language pack key parity test in the workflow. It already exists.

Done when: CI runs on new pull requests and blocks broken builds or failing tests.

## 5. Repository cleanup

**Priority:** Medium

**Status:** Planned

Tasks:

- Logo added as `assets/logo.png` and used for the launcher icon (legacy, round, adaptive), README hero, in-app header, onboarding, settings footer, and notification large icon.
- Remove or ignore the local `.import-test/` folder.
- Check that `.gitignore` covers local configuration, build outputs, signing keys, and keystores.

Done when: the working tree is clean after a normal build and test run.

## 6. Data stability tests

**Priority:** Medium

**Status:** Planned

Tasks:

- Add tests for JSON backup export and import.
- Add a test for a backup that contains an old program ID.
- Add tests for cleaning legacy brand text from saved data.
- Combine this item with item 1 when possible.

Done when: old backups, current backups, and migrated data are covered by automated tests.

## 7. Feature ideas for after release

**Priority:** Medium, after release

**Status:** Planned

Ideas:

- **Notification reliability:** check the notification permission flow and reminder behavior after reboot and in battery saver mode. Reminder restore after reboot already exists.
- **Accessibility and large text:** check that workout screens stay usable with large font settings, since users check the app during a workout.
- **Longer-term features:** home screen widget, Health Connect, and downloadable language packs. Evaluate each against the rule that the app has no developer server. If a feature handles health data, update `SECURITY.md` and the privacy documents at the same time.

## 8. Feedback policy (issues only)

**Priority:** Low

**Status:** Done

FreeLift is owned and maintained only by its author. Nobody else can change the code, documentation, or repository. See the README for how to send bug reports and feature requests. A Discord community is planned for later. `CODE_OF_CONDUCT.md` and `SECURITY.md` are in place.
