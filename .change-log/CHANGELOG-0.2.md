<div align="center">

# FreeLift v0.2.0

**Pre-release** · Android 8.0+ · `com.studioeaglestone.freelift`

[![Download FreeLift v0.2.0 APK](https://img.shields.io/badge/Download-FreeLift_v0.2.0_APK-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://github.com/studio-eaglestone/free-lift/releases/download/v0.2.0/FreeLift-v0.2.0.apk)

[APK file](https://github.com/studio-eaglestone/free-lift/releases/download/v0.2.0/FreeLift-v0.2.0.apk) · [SHA-256 checksum](https://github.com/studio-eaglestone/free-lift/releases/download/v0.2.0/FreeLift-v0.2.0.apk.sha256) · [Install guide](https://github.com/studio-eaglestone/free-lift/wiki/Install) · [User manual](https://github.com/studio-eaglestone/free-lift/wiki/User-Guide)

**Versions:** **v0.2.0 (this release)** · [v0.1.0](https://github.com/studio-eaglestone/free-lift/releases/tag/v0.1.0) · [All releases](https://github.com/studio-eaglestone/free-lift/releases)

</div>

---

FreeLift is a free, ad-free strength training log for Android. Version 0.2 adds downloadable languages with localized built-in program templates, clean single-language editing templates, and stable exercise names across languages. The workout, rest timer, programs, history, reminders, and backup features from 0.1 stay in place.

> FreeLift is installed directly from GitHub Releases, not an app store. Android 8.0 or newer is required. Early `v0.x` releases are marked **Pre-release**; if the release link opens the Releases page, open the newest pre-release.

## Release details

<details>
<summary><b>✨ New features</b></summary>

#### Downloadable language packs

- English and Korean are built in. Other languages, starting with Vietnamese (`vi`), can be searched and downloaded from GitHub in the language picker after you confirm. A language pack is remote-only; it does not increase the APK size.
- The language picker is available on the welcome screen and in **Settings > Language**. It supports local search by native name, English name, or locale code; **Follow system language**; native language names; locale codes; and the row statuses **Built in**, **Downloaded**, **Not downloaded**, **Update available**, and **No longer in the online list**.
- **Search for more languages** asks for confirmation, checks the connection first, warns when mobile data is metered, and connects only to GitHub. Failures keep the previous cached list, and GitHub rate limits show the reset time. The app has no background traffic, account, ads, or analytics.
- A pack downloads the language JSON and all five localized built-in program templates together: Base 5×5, Base 5×5 Plus, Beginner Linear 5×5, Push Pull Legs 3-Day, and Upper Lower 4-Day.
- Before saving a pack, the app checks the exact file set, size limits, UTF-8 text, Git blob SHA-1, pack schema, placeholders, exercise names and aliases, template syntax, structural equality with English (schedule, days, exercise order, sets, reps, weights, increments, rest), and no Korean text outside Korean packs. The pack is saved in one transaction and activated only after validation.
- Built-in programs switch automatically to the selected language's templates. Custom programs are never changed by a language switch, download, update, or removal.
- Updates appear when the language JSON or any template changes. A changed pack goes through the same validation and keeps the old pack if validation fails.
- Removing a downloaded pack deletes its text and templates. Removing the active pack returns to **Follow system language** and English templates for the built-in programs. Bundled English and Korean cannot be removed or replaced.
- Downloaded packs are cache in a separate local database. JSON backup export/import and **Reset app data** do not include or delete them. Use **Remove** in the language picker to delete a downloaded pack and its templates. Uninstalling the app removes them.

</details>

<details>
<summary><b>⚙️ Improvements</b></summary>

#### Single-language templates and the program editor

- **Copy and edit** on a built-in program now opens a clean template in the active language, including comments and custom exercise names in that language. Built-in template files no longer mix Korean, English, and Vietnamese text or use language tags.
- Built-in exercises keep stable IDs (`squat`, `bench`, `row`, `ohp`, `deadlift`) in every language. Other exercises in built-in programs keep the same stable ID by position even when their display name is translated.
- Exercise display names and aliases now live in language packs instead of Kotlin code. The app recognizes an exercise by its stable ID or by a name or alias from any installed language, without splitting progress or history when the language changes.
- Custom exercises support Unicode names and keep stable IDs across languages. Existing language-tagged custom programs and older `Korean | English | Vietnamese` text still parse.
- Dates and month labels on the history screens use the selected language's date patterns.
- Adding a language is data-only: add `language-pack/<locale>/<locale>.json` and its five templates. No Kotlin changes or app release are needed; a complete folder on `main` appears after the next online search.

</details>

<details>
<summary><b>🔒 Privacy and permissions</b></summary>

- The app adds the `INTERNET` and `ACCESS_NETWORK_STATE` permissions only for user-requested language searches and downloads. It connects only to GitHub over HTTPS and sends no workout or profile data.
- The APK bundles only the English and Korean language packs and templates. Other languages stay in the repository and are downloaded when chosen.
- Custom programs, workout history, and existing backup files are unchanged. The language cache uses a new database version; old language cache rows are cleared on upgrade.

</details>

<details>
<summary><b>📝 Documentation and tooling</b></summary>

- Repository documents moved to `docs/` and release notes moved to `.change-log/`. The release workflow rejects an APK that packages dot-folders or repository documents.
- README, feature, architecture, storage, language, privacy, and development documents were updated for downloadable language packs and localized templates.
- English, Korean, and Vietnamese Wiki manuals were updated, and repository and Wiki screenshots were refreshed from the app, including English, Korean, and downloaded Vietnamese language pickers.
- Added the `feelift-add-language` project skill for adding future downloadable languages from a clean `main` branch through pull request creation.

</details>

<details>
<summary><b>📌 Not included</b></summary>

- No account, cloud sync, social feed, ads, analytics, background sync, or developer server.
- No network traffic unless you ask to search for or download a language pack.
- No Health Connect integration.

</details>

## Before you update

This is an early pre-release. Export a JSON backup before you update. Downloaded language packs are cache: uninstalling the app removes them, and **Reset app data** keeps them. Use **Remove** in the language picker to delete a downloaded pack, and download it again after reinstalling, or choose English or Korean if you need a bundled language offline right away. Language, weight unit, default rest time, warm-up display, and workout reminder settings are not in the JSON backup, so set them again on a new phone. Bug reports and feature requests are welcome through GitHub Issues. Report security problems privately as described in [SECURITY.md](https://github.com/studio-eaglestone/free-lift/blob/main/docs/SECURITY.md).

## Links

[GitHub repository](https://github.com/studio-eaglestone/free-lift) · [All releases](https://github.com/studio-eaglestone/free-lift/releases) · [GitHub Issues](https://github.com/studio-eaglestone/free-lift/issues) · [User manual](https://github.com/studio-eaglestone/free-lift/wiki) · [Full feature list](https://github.com/studio-eaglestone/free-lift/blob/main/docs/features.md) · [Privacy details](https://github.com/studio-eaglestone/free-lift/blob/main/docs/privacy.md)

## License

FreeLift is source-available under the PolyForm Strict License 1.0.0. See [LICENSE](https://github.com/studio-eaglestone/free-lift/blob/main/docs/LICENSE). Copyright (C) 2026 studio-eaglestone.
