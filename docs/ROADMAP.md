# FreeLift Roadmap and Follow-up Plan

This file records the follow-up work after the brand-name cleanup and the documentation update.

Status date: 2026-12-20

## Priorities and status

| # | Item | Priority | Status |
| --- | --- | --- | --- |
| 1 | Clean legacy brand text from saved data | High | Done |
| 2 | Align README with the current app | High | Done |
| 3 | Release preparation and legal documents | High to medium | Partly done |
| 4 | Automated checks (CI) | Medium | Planned |
| 5 | Repository cleanup | Medium | Planned |
| 6 | Data stability tests | Medium | Planned |
| 7 | Feature ideas for after release | Medium, after release | Planned |
| 8 | Feedback policy (issues only) | Low | Done |
| 9 | Remote language packs | Medium | Done |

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

**Status:** Done

Some existing users have program descriptions and imported backup data that still contain an old third-party app name. The old saved data also showed a Korean-only description in the English UI.

Done:

- `LegacyBrandCleanup` cleans saved custom programs and history day titles on load, on save in the program editor, and on backup or history import. The old generated description becomes a bilingual generic description.
- Old `workout_data` SharedPreferences data is migrated one time into the new SQLite database (`freelift.db`) and the old value is removed. See [storage.md](storage.md).
- Old backup format keys are unchanged, so old backups still import.
- Custom exercise names are left unchanged.
- Tests cover the cleanup, old backup decode, built-in template language checks, and English language pack text checks.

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
- Added `SECURITY.md`.
- Added a privacy document and a neutral trademark notice to the README.
- Changed the Korean language code from `kr` to `ko` and migrated saved language settings.
- Documented the English rule for commit messages and pull requests.
- Added release signing configuration in `app/build.gradle.kts`. It reads the git-ignored `keystore.properties` file when present.
- Added a GitHub Actions release workflow (`.github/workflows/release.yml`) that runs tests, builds and signs the release APK, verifies the signature and APK metadata (package, version, and a strict permission allowlist), writes a SHA-256 checksum, and creates a GitHub Release when a `v*` tag is pushed. Tags starting with `v0.` are marked as pre-releases. A manual `workflow_dispatch` run builds and uploads the artifacts without creating a release; enabling its publish option on the default branch creates tag `v<version>` and publishes the GitHub Release with the matching changelog file.
- Added a concise README install section with the latest release link and the Wiki install guide, a three-screenshot Features gallery, Wiki user manual links, and the Powered by Freebuff footer.
- Added the English Wiki user manual (Home, Install, User Guide, and FAQ) with current app screenshots.
- Created the release signing key outside the repository and added the four GitHub Actions signing secrets. A manual `workflow_dispatch` run of the release workflow succeeded.
- Added `.change-log/CHANGELOG-0.1.md` with the v0.1.0 pre-release notes. The release workflow uses `.change-log/CHANGELOG-<version>.md` or `.change-log/CHANGELOG-<major>.<minor>.md` as the GitHub Release body when the file exists.
- Added third-party license notices for the included AndroidX and Kotlin libraries in `THIRD_PARTY_NOTICES.md`.
- Prepared the v0.2.0 pre-release: bumped `versionName` to `0.2.0` and `versionCode` to 2, added `.change-log/CHANGELOG-0.2.md`, and included downloadable language packs with localized built-in program templates.
- Prepared the v0.3.0 pre-release: bumped `versionName` to `0.3.0` and `versionCode` to 3, added `.change-log/CHANGELOG-0.3.md`, and included training style presets, recovery cycles, workout feedback, history editing, and best Big 3 record.
- Updated the repository and Wiki documents and refreshed all app screenshots for v0.3.0, including the Workout tab, History tab with best Big 3, Programs tab with the Training style card, Workout complete summary with confetti, Settings with Workout feedback, and the English, Korean, and Vietnamese language pickers.

Remaining:

- Confirm the release keystore and passwords are backed up in at least two safe places outside the repository.
- Test the signed release APK on a clean device. Debug and release APKs use different keys, so they cannot overwrite each other; export a JSON backup before removing the debug app.
- Review `privacy.md` and make sure it matches the current app (no cloud sync, no Health Connect). Decide whether to link the repository document or publish a separate public page. Decide the public contact email.
- Enable private vulnerability reporting in the GitHub repository settings.
- Add repository topics such as `android`, `strength-training`, `workout-tracker`, `kotlin`, and `jetpack-compose`.
- Publish the APK and SHA-256 checksum on GitHub Releases when the app is ready.
- Status: user testing is running on the debug build.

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
- Moved repository documents into `docs/` and release notes into `.change-log/`; neither is packaged in the APK or release artifacts.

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
- **Longer-term features:** home screen widget and Health Connect. Evaluate each against the rule that the app has no developer server. Downloadable language packs are done as item 9. If a feature handles health data, update `SECURITY.md` and the privacy documents at the same time.

## 8. Feedback policy (issues only)

**Priority:** Low

**Status:** Done

FreeLift is owned and maintained only by its author. Nobody else can change the code, documentation, or repository. See the README for how to send bug reports and feature requests. A Discord community is planned for later. `SECURITY.md` is in place.

## 9. Remote language packs

**Priority:** Medium

**Status:** Done

Implemented the local-first remote language pack framework. The current v2 design in [remote-language-packs-v2.md](remote-language-packs-v2.md) revises the original [v1 design](remote-language-packs.md):

- Only English (`en`) and Korean (`ko`) are bundled in the APK. Remote-only languages live under `language-pack/<locale>/<locale>.json` with five single-language built-in templates under `workout-template/`; the old root JSON files and mixed-language root `workout-template/` were removed.
- Downloading, updating, or removing a pack applies the JSON and all five templates together. Built-in programs switch automatically with the language; custom programs are never changed.
- The GitHub listing uses one recursive Git Trees API request; template files are fetched from fixed raw URLs. Validation checks file completeness, size caps, UTF-8, Git blob SHA-1, schema, template parsing, structural equality with English, Hangul purity for non-Korean locales, and stable custom exercise IDs.
- One process-wide `LanguageRepository` exposes an observable snapshot. Downloaded packs, templates, and the cached catalogue live in the separate `language_packs.db` SQLite database (version 2).
- Remote files keep HTTPS host checks, rate-limit headers, size and Git blob SHA-1 checks, and a reparse before activation. No background sync, analytics, or developer server exists.
- Privacy, storage, architecture, feature, language, development, README, security, and Wiki documents were updated. Repository and Wiki screenshots were refreshed from the final debug APK, including English, Korean, and downloaded Vietnamese language pickers.
