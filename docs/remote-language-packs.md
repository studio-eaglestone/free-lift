# Remote language packs (design)

Status: **implemented** (remote language packs v1; revised by [remote-language-packs-v2.md](remote-language-packs-v2.md) for the folder layout, bundled-template scope, and template downloads). This document records the approved v1 design and validation rules. See [Implementation status](#implementation-status) for what originally shipped.

## Implementation status

> **Superseded for current behavior:** v2 keeps only `en`/`ko` bundled, stores each locale in `language-pack/<locale>/<locale>.json` plus `workout-template/*.txt`, downloads all five single-language templates with the pack, and switches built-in programs automatically. The v1 `templates` JSON field and root `.json` layout are no longer read. See [remote-language-packs-v2.md](remote-language-packs-v2.md). The items below describe the original v1 release.

- Optional `templates` in pack JSON overlays built-in program names, descriptions, and day titles; template `.txt` files are never downloaded. Custom programs are never overlaid.
- One process-scoped `LanguageRepository` exposes `StateFlow<LanguagePackState>` with merged packs, a fully rebuilt `ExerciseCatalog`, cached catalogue, downloads, and last-checked time. `LanguagePackManager` owns refresh, download/update, and remove operations; every change rebuilds the catalog and publishes a new snapshot.
- `SqliteLanguagePackStore` uses the separate `language_packs.db` (`SQLiteOpenHelper`, WAL, `catalogue`/`meta`/`downloads`). Catalogue updates are one transaction; a download is saved, reparsed from the stored row, then activated. Stored rows that fail validation are logged, skipped, and deleted on load.
- `GitHubLanguagePackRemote` uses `HttpURLConnection` with fixed `main` endpoints (`api.github.com` Contents API and `raw.githubusercontent.com` files), HTTPS host checks, timeouts, byte caps, and rate-limit headers (`x-ratelimit-reset`, `retry-after`). Redirects are followed manually: each target is checked against the HTTPS GitHub host allowlist before the next request. A 403 counts as rate limited only when `x-ratelimit-remaining: 0` or `retry-after` is present. No token, user URL, background sync, or automatic retry exists.
- Validation enforces the 256 KiB cap, strict UTF-8, listed size and Git blob SHA-1, strict `parseLanguagePack` schema including `templates`, locale/file-name identity, no bundled locale replacement, exercise name/alias conflict rejection against bundled and other downloaded packs, and placeholder parity with bundled English.
- The shared picker shows statuses, last-checked date, local search, online-search confirmation, mobile-data warnings, offline and rate-limit errors, download/update/remove dialogs, and closes after selecting or updating the active pack. Removing the active pack returns to **Follow system language**.
- The manifest declares `INTERNET` and `ACCESS_NETWORK_STATE`; the release workflow checks a strict permission allowlist. `ko`, `en`, and `vi` packs include the new strings with key parity. README, docs, and Wiki privacy/network wording were updated.
- Tests: JVM coverage for pack/template parsing, catalogue parsing, validation, manager flows with fake store/remote, the GitHub client with a fake transport (URL allowlist, redirects, 403/429 headers, size caps, errors), and template overlay; emulator checks covered production GitHub search plus a local mock for download, update, removal, hidden locale, offline, metered warnings, rate-limit errors, and invalid pack/update rejection.

## Goal

Let a new language become available without an APK release. Adding `<locale>.json` to `language-pack/` on `main` is the only publishing step. No Kotlin change per language and no developer server.

Keep the FreeLift promises:

- Offline first. Bundled and downloaded packs work without a network.
- No hidden traffic. Contact the network only after the user asks for it.
- No account, analytics, ads, or developer backend.
- All app text stays in data files. English (`en`) remains the fallback for missing keys.

GitHub is already the release and source host, so no backend service is added. Packs still add an external host connection and two normal Android permissions: `INTERNET` and `ACCESS_NETWORK_STATE`. Those changes need clear user consent and updated privacy documents.

## Starting point (before implementation)

- `LanguageRepository` reads every `*.json` file in the APK asset root (`language-pack/*.json`), parses it with strict `parseLanguagePack`, and indexes it by `locale`. It also builds the `ExerciseCatalog` from every pack's display names and aliases.
- `AppStrings` looks up a key in the active pack, then in English, then returns the key.
- `LocaleTags` matches BCP 47 tags against the available pack locales. When no pack matches, the app uses English.
- The language picker is shared by Settings and the welcome screen. It receives a fixed `List<LanguagePack>` and searches native name, English name, and locale code.
- The selected locale is stored in `language_prefs`. When the key is absent, the app follows the system language.
- `freelift.db` is a SQLite database managed with `SQLiteOpenHelper` and WAL. The app deliberately avoids Room. Settings stay in SharedPreferences.
- Built-in program names, descriptions, and day titles come from `workout-template/*.txt` with `[locale]` parts, not from language pack JSON.
- The manifest declares only `VIBRATE`, `POST_NOTIFICATIONS`, and `RECEIVE_BOOT_COMPLETED`. The release workflow checks that the APK does not request `INTERNET`.
- The app is installed from GitHub Releases, not from Google Play.

### Pack state ownership and refresh

Today `LanguageRepository` is created in `MainActivity`, `FreeLiftViewModel`, and `WorkoutReminderReceiver`; `packs` and `exerciseCatalog` are lazy and fixed for each instance. `MainActivity` and `SettingsScreen` cache the language list with `remember`, and `FreeLiftViewModel` reads the exercise catalog once in its constructor. Downloaded packs therefore need one shared owner:

- Keep one process-scoped `LanguageRepository` for the app (a lazily created instance keyed to the application context, since the project has no DI framework). `MainActivity`, `FreeLiftViewModel`, and `WorkoutReminderReceiver` share it.
- Expose read-only state as a Compose-observable snapshot or `StateFlow`: bundled and downloaded packs, the merged exercise catalog, the cached catalogue, downloaded pack metadata, and `last_checked_at`.
- A catalogue refresh updates only the catalogue snapshot.
- A download, update, or removal runs one repository operation: validate, write SQLite in one transaction, reload bundled and downloaded packs, rebuild `Map<String, LanguagePack>`, rebuild `ExerciseCatalog` from scratch with `buildExerciseCatalog(merged.values)`, then publish a new snapshot. Do not patch the catalog incrementally: `ExerciseCatalog` uses first-match `putIfAbsent` over names in exercise order, so a changed alias set must be rebuilt.
- Readers follow the snapshot: the picker lists update, `MainActivity` recomputes strings for the active locale, and `FreeLiftViewModel` reads the current catalog instead of keeping the constructor value. Updating the active pack changes strings immediately. Removing the active pack clears the saved locale, so the app follows the system language. Tests must cover add, update, and remove without an app restart and across repository callers.

## What other apps do

| App | Discovery and download | Consent and network | Storage and updates | Fallback and limits |
| --- | --- | --- | --- | --- |
| Firefox (desktop) | Installed languages are listed first. **Search for more languages…** calls the addons.mozilla.org API for packs compatible with the running version. Adding one downloads a strings-only language pack. | The user starts the search and chooses the language. | Packs are add-ons. Their version must match the browser version; a mismatched pack is disabled or missing after an update. | Broken or incomplete packs caused the "yellow screen of death" in older Firefox, so the feature is off in Nightly. |
| Telegram | `langpack.getLanguages` returns the server-side language list for a platform (native name, language code, optional base pack, string counts). `langpack.getLangPack` returns a versioned pack for a language code or a custom-pack link name; `langpack.getDifference` returns strings changed after a version. Custom packs load from `t.me/setlanguage/...` links. | Listing and download happen inside the app's normal network connection. | Packs are versioned and updated from the server. A base pack fills missing strings. | Requires Telegram's backend, which FreeLift does not have. |
| Google Translate | Offline languages are chosen per language in the app. | The help page tells users to connect to Wi-Fi first. Under Data usage, users choose **Ask before downloading** or **Use Wi-Fi or mobile network**. | Downloaded languages are listed separately with **Update**, **Upgrade**, and **Remove**. | Translation needs the downloaded packs; they work offline after download. |
| Microsoft Translator | Offline languages are picked from an Offline Languages screen. | The download dialog warns that data rates apply and lets the user confirm Wi-Fi or data. | Offline packs have a checkmark and can be deleted. | Offline features are limited to the features that use the packs. |
| Meta apps (Facebook) | Download-on-demand packs load from cloud storage. At startup the app loads the pack for the locale and client version from disk, or downloads it if missing. | Background prefetch downloads the next version before a release. | Packs are per locale and per client version. A stale pack stays usable if the new one is missing, and a background task fetches the new version. | Removing all translations saved 16.6 MB on iOS. Meta notes that bundled packs can be better for apps with few translations or startup sensitivity. FreeLift's packs are only about 20-24 KB each. |
| VS Code | English is built in. Other languages are Marketplace language-pack extensions. VS Code prompts to install the pack for the OS display language. | The prompt offers the install; the extension system handles the download. | Packs are extensions with Marketplace updates and version compatibility. | English strings are always present. |
| Play Asset Delivery (not an app) | On-demand asset packs are downloaded while the app runs. Play handles updates, compression, and delta patches. | Google Play manages downloads. | Requires a Google Play-distributed app bundle and the Play asset delivery library; packs are invalidated and updated with the app. | Not usable for an APK distributed from GitHub Releases. |

### Lessons for FreeLift

1. **Local list first, online list only on request.** Firefox lists installed languages before calling its server. Google and Microsoft put downloads behind an explicit per-language action and a confirmation.
2. **Warn about mobile data.** Android's `NET_CAPABILITY_NOT_METERED` is absent on metered connections. A check based on "Wi-Fi" alone is wrong because a Wi-Fi network can be metered.
3. **Tiny packs do not need background sync.** Meta's packs are 600 KB to 2 MB and tied to each app build. FreeLift's are about 20-24 KB; fetching them at startup would add hidden traffic, battery use, and rate-limit risk for little gain.
4. **Partial packs need fallback and validation.** FreeLift already falls back to English per key, so an older pack shows English for new keys instead of breaking. Still validate every downloaded file before it becomes active.
5. **Version and provenance must be visible.** Use the Git blob SHA of each file as its version. Keep source, size, and download time visible.
6. **A developer server buys features FreeLift does not need.** Telegram's incremental updates need a backend. FreeLift needs a directory listing and small static files, which GitHub already provides.

## Options considered

### Where the list comes from

| Option | How it works | Pros | Cons | Verdict |
| --- | --- | --- | --- | --- |
| A. GitHub Contents API | `GET https://api.github.com/repos/studio-eaglestone/free-lift/contents/language-pack?ref=main` returns a JSON array with `name`, `path`, `sha`, `size`, `download_url`, and `type` for each entry. | Machine-readable API; no extra file; adding a JSON file is enough; returns the blob SHA and size for validation. | Unauthenticated limit is 60 requests per hour per IP; the API can change or be unavailable; download URLs expire and must not be stored. | **Choose this.** |
| B. GitHub HTML tree page | Fetch `https://github.com/studio-eaglestone/free-lift/tree/main/language-pack` and read the page. | Looks like the user-facing folder. | Built for browsers, not clients: large HTML, embedded payloads, layout and locale changes break parsing, and it is not a stable API. | Reject. |
| C. Generated `language-pack/index.json` | A manifest lists locales, names, sizes, and SHAs. Could be generated by CI. | Cheapest to parse; can include native names before download; can be served from `raw.githubusercontent.com` without the API limit. | Adds a second generated file that must stay in sync; a manual new language needs CI or a regeneration step; the user asked for "just add JSON". | Future fallback if the API rate limit becomes a problem. |
| D. Git Trees API | `GET /repos/.../git/trees/main?recursive=1` returns every path in the repository. | One request lists the whole tree with SHAs. | Returns much more data than needed; same API rate limit; listing the folder with the Contents API is simpler. | Not needed. |
| E. jsDelivr mirror | Use the jsDelivr data API or CDN for listing and files. | CDN caching; no GitHub API limit for file downloads. | Adds a third-party host and privacy disclosure; another dependency to trust and monitor. | Not for v1. |

Use the Contents API only to **list** the folder. To download a file, use the `download_url` from a fresh listing immediately, or the fixed raw URL for the same repository, branch, and validated file name (`https://raw.githubusercontent.com/studio-eaglestone/free-lift/main/language-pack/<file>.json`). Do not store `download_url`: GitHub says these URLs expire and are meant for one use.

The app embeds the owner, repository, branch, and folder in code. Users cannot enter a server URL in v1. Send a `User-Agent` header (for example `FreeLift/<version>`) and handle `403`/`429` with `x-ratelimit-reset` and `retry-after` instead of retrying.

Example mapping: `ko` -> `https://raw.githubusercontent.com/studio-eaglestone/free-lift/main/language-pack/ko.json`. The locale is a BCP 47 tag (`ko`), not `kr`.

### When the app uses the network

| Option | Behavior | Verdict |
| --- | --- | --- |
| A. Explicit "Search online" in the language picker | Picker opens with bundled, downloaded, and previously cached remote languages only. A button offers to refresh the list from GitHub after a confirmation. Choosing a not-downloaded language asks to download it. | **Choose this.** |
| B. Auto-refresh when the picker opens | Fetch the list every time the picker opens if the device is online. | Reject: hidden traffic, repeated rate-limit use, and a privacy surprise. |
| C. Startup or periodic background sync | Check on launch or with WorkManager, maybe only on Wi-Fi. | Reject for v1: packs change rarely, missing keys already fall back to English, and it breaks the "no network unless asked" rule. |
| D. Own backend or Play Asset Delivery | Server API like Telegram, or Play-managed asset packs. | Reject: needs a developer server or Google Play distribution. |

### Where packs are stored

| Option | Pros | Cons | Verdict |
| --- | --- | --- | --- |
| Separate SQLite database (`language_packs.db`) using `SQLiteOpenHelper` | Structured catalogue and pack rows, transactions, timestamps, no new dependency, keeps workout data separate. | One more small helper and schema to maintain. | **Choose this.** |
| New tables in `freelift.db` | One database. | Mixes disposable cache with workout history; needs a schema migration on the workout database; clearing the cache touches the main database. | Not needed. |
| Files under `filesDir/language-packs/` plus SharedPreferences metadata | Simple atomic file replace. | Two storage places to keep in sync; less natural for listing and timestamps; SharedPreferences rewrites the whole file for metadata changes. | Viable, but the user asked for a local database and the app already uses SQLite. |
| Room | Less SQL boilerplate. | Adds Room and KSP dependencies, which the project intentionally avoids. | Reject. |

## Chosen direction: local-first, opt-in GitHub language packs

1. **Bundled packs stay authoritative.** Korean, English, and Vietnamese ship in the APK. A remote file cannot replace a bundled locale in v1. This keeps English fallback stable and avoids downgrading a pack that matched the app version. Remote downloads only add locales that are not bundled.
2. **The language picker is the trigger point.** The shared picker in Settings and on the welcome screen lists bundled packs, downloaded packs, and the cached remote catalogue. Search works only on this local data. An explicit **Search online for more languages** button refreshes the remote catalogue; if the search has no local match, offer the same action.
3. **Every network action needs confirmation.** Ask before listing and before downloading or updating. On a metered connection, say that mobile data may be used. Check connectivity first and show a plain message when offline.
4. **Cache the catalogue and packs with timestamps.** Store the last successful check time, each listed file's SHA and size, and each downloaded pack's SHA, bytes, and download time.
5. **Download only the selected language.** Tapping a remote-only language asks "Download <language>?" with the approximate size, validates the file, saves it atomically in the local database, then switches.
6. **Updates are explicit too.** When a refreshed catalogue shows a different SHA for a downloaded pack, mark it **Update available**. Updating asks for confirmation and replaces the pack only after validation succeeds.
7. **Downloaded packs can be removed.** Removing the active pack returns the app to **Follow system language**, which resolves to English when no pack matches.
8. **No background checks, no push, no analytics.** If the user never uses an online action, the app makes no network request.
9. **Built-in program text travels in the pack JSON.** See the next section. Whole `workout-template/*.txt` files are never downloaded: they also define exercises, sets, weights, and progressions, and a translation update must not change the training program.

### Built-in program text

Remote packs translate the UI, built-in exercise names and aliases, and date formatting. Built-in program names, descriptions, and day titles live in `workout-template/*.txt` with `[ko] | [en] | [vi]` tags, so a remote-only language would otherwise show English for them. Before remote downloads ship, extend the pack JSON with an optional `templates` object:

```json
"templates": {
  "base-5x5": {
    "name": "<localized program name>",
    "description": "...",
    "days": ["<localized day title A>", "<localized day title B>"]
  }
}
```

- The keys are built-in template file IDs (`base-5x5`, `base-5x5-plus`, `beginner-linear-5x5`, `upper-lower-4-day`, `push-pull-legs`).
- `name` and `description` are optional non-blank strings. `days` is an optional array of non-blank day titles in file order.
- `ProgramTemplateRepository` / `ProgramTemplateParser` apply pack text to built-in templates for the active locale first, then fall back to the tagged `[locale]` part, then English. Custom programs are never overlaid.
- Missing fields or days are allowed and fall back to the existing template tags, so the field is optional for all packs. The existing bundled packs and template tags keep working unchanged.
- This keeps "one JSON file = one language" true end to end. Validate the optional field with the rest of the pack (keys must be known template IDs, values must have the expected types).

### User flows

**Open the language picker (no network)**

- Show bundled packs (status: built in), downloaded packs (status: downloaded, with size and time), and cached remote-only packs (status: not downloaded / update available). Show "Last checked: <date>" from the cached timestamp using the existing CLDR date helper.
- If the remote list was never checked, only bundled and downloaded packs show.
- Search filters native name, English name, and locale code for all listed entries.
- A remote-only entry has no `name` or `englishName` from the pack yet because listing returns only file names. Derive a provisional native and English name from the locale tag with Android's `Locale` display name, and replace it with the pack's own fields after download.

**Search online (explicit)**

1. User taps **Search online for more languages** (or accepts the same offer after an empty search).
2. Check connectivity with `ConnectivityManager` and `NetworkCapabilities` (this needs `ACCESS_NETWORK_STATE`): require `NET_CAPABILITY_INTERNET` and `NET_CAPABILITY_VALIDATED`. If there is no validated connection, show "No internet connection" and stop. Treat the network as metered unless `NET_CAPABILITY_NOT_METERED` is present.
3. Show a dialog. Title: "Search GitHub for language packs?" Body: "FreeLift will connect to GitHub to check available languages. It does not send your profile or workout data." Add "This may use mobile data." when metered. Buttons: "Search" and "Cancel".
4. On confirm, call the Contents API for `language-pack` on `main` in the background.
5. Filter entries to `type == "file"` and names ending in `.json`. Ignore other files. Normalize and validate each locale from the file name, and reject duplicates.
6. On success, replace the cached catalogue and `last_checked_at` in one transaction and update the picker. If a listed locale is bundled, show it as built in and do not offer a download. If a downloaded locale is now bundled, the bundled pack wins and the downloaded row can be dropped.
7. On failure, keep the previous catalogue and timestamp. Show an error. For a rate limit, show the reset time from the headers; do not retry automatically.

**Download a selected language (explicit)**

1. User taps a language marked not downloaded.
2. Show a dialog. Title: "Download <language>?" Body: "About <size>. This uses the internet." Add "It may use mobile data." when metered. Mention that the pack is saved on this device. Buttons: "Download" and "Cancel".
3. On confirm, fetch the JSON file for the validated file name. Use the fresh listing's `download_url` if it is from this session, otherwise the fixed raw URL for the configured repository, branch, and file name.
4. Validate the file (see below). Store it in the local database in one transaction only after all checks pass.
5. Publish the new pack snapshot (which refreshes the exercise catalog), select the locale, save it to `language_prefs`, and close the picker. On failure, keep the old state, show an error, and stay on the current language.

**Update and remove**

- A catalogue refresh compares each downloaded pack's stored SHA with the listed SHA. If they differ, the row shows **Update available**. Updating uses the same consent, download, validation, and atomic replace flow. A failed update keeps the old pack.
- A downloaded pack can be removed from the picker or the language section in Settings. Confirm removal, then delete its row. If it was active, clear the saved locale so the app follows the system language again. Bundled packs cannot be removed.
- If a previously downloaded locale disappears from the remote list, keep the downloaded copy. Mark it as no longer listed until the user removes it.

### Source and request budget

- Listing: `GET https://api.github.com/repos/studio-eaglestone/free-lift/contents/language-pack?ref=main` with `Accept: application/vnd.github+json`. Each entry provides `name`, `sha` (Git blob SHA), `size`, `type`, and `download_url`.
- GitHub's unauthenticated REST limit is 60 requests per hour per originating IP. FreeLift sends no GitHub token and no secret. One listing request is made per user-requested search, and pack files come from `raw.githubusercontent.com` (not the REST API), so normal use stays far below the limit.
- GitHub returns up to 1,000 entries for a directory. If the response reaches that limit, treat it as a failure instead of showing a partial list.
- Conditional requests with an `ETag` save bandwidth, but GitHub only exempts `304` responses from the primary limit when the request is correctly authorized. FreeLift has no token, so it must still handle the 60/hour limit. Storing an `ETag` is optional.
- Adding a pack to `language-pack/` on `main` publishes it on the next online search. Merging to `main` is the publishing step. Packs are not taken from pull request branches or tags. A pack on another branch does not appear until it is merged.

### Local database

Use a separate `language_packs.db` with `SQLiteOpenHelper` (WAL enabled), version 1. No Room and no new libraries.

```sql
CREATE TABLE catalogue (
    locale TEXT PRIMARY KEY,
    file_name TEXT NOT NULL,
    sha TEXT NOT NULL,
    size_bytes INTEGER NOT NULL,
    listed_at INTEGER NOT NULL
);

CREATE TABLE meta (
    key TEXT PRIMARY KEY,
    value TEXT NOT NULL
);
-- keys: last_checked_at (epoch ms), etag (optional), source_ref

CREATE TABLE downloads (
    locale TEXT PRIMARY KEY,
    file_name TEXT NOT NULL,
    sha TEXT NOT NULL,
    size_bytes INTEGER NOT NULL,
    json TEXT NOT NULL,
    downloaded_at INTEGER NOT NULL
);
```

- `locale` is the normalized BCP 47 tag and `file_name` is the validated `<locale>.json` name. The file name and the JSON `locale` field must match.
- Save `catalogue` and `last_checked_at` in one transaction. Save a download or update and its `downloaded_at` in one transaction.
- Store raw JSON text and parse it again on load. If a stored row fails to parse, log and skip it; the app still starts with bundled packs.
- Downloaded packs are cache, not user data. Backup JSON and history import/export do not include them. **Reset app data** deletes workout data, settings, language selection, and the language cache; the remove action can still delete an individual pack.
- Enforce the pack size cap (for example 256 KiB) before parsing. Actual packs are about 20-24 KB.

### Merge, precedence, and fallback

- `packs` = bundled packs + downloaded packs, with bundled packs winning on duplicate locales.
- `AppStrings` keeps its fallback: active pack key, then bundled English key, then the key itself.
- `LocaleTags` matching runs against all merged locale keys. After a user downloads `ja`, a phone set to `ja-JP` resolves to `ja` when the app follows the system language. Selection, saved locale, and dates work as for bundled packs.
- `ExerciseCatalog` includes display names and aliases from downloaded packs, so custom programs and history import recognize exercise names in the new language.
- A downloaded pack may be missing keys added by a newer app version. Those keys show bundled English until the pack is updated. Do not reject a pack only because it has fewer keys than the current English pack.
- Date and month text comes from Android's CLDR data for the locale, not from the pack. No change is needed for downloaded locales.

### Validation and safety

Validate in this order before saving or activating a remote pack:

1. **Response:** HTTPS success, UTF-8 text, byte size at most 256 KiB and equal to the listed `size` when known.
2. **Integrity:** when the listing has a `sha`, compute the Git blob SHA-1 (`sha1("blob " + size + "\0" + bytes)`) and require a match. A mismatch means `main` moved between listing and download; ask the user to search online again.
3. **Schema:** run the existing strict `parseLanguagePack` plus validation for the optional `templates` field. Reject missing `locale`/`name`/`strings`, blank values, non-string values, empty aliases, unknown template IDs, and malformed `templates`.
4. **Identity:** the normalized `locale` must equal the file name without `.json`, and the locale must not be bundled. Reject duplicate or malformed tags.
5. **Exercise names and aliases:** reject a pack that would change the meaning of a name. Build the lookup for bundled packs. Every `exerciseAliases` key must be a known built-in exercise ID. For each display name (`strings.exercise.<id>`) and alias, normalize with `ExerciseCatalog.normalizeKey`; reject if the key is a stable exercise ID or a bundled name/alias for a different exercise, or if one pack assigns the same key to two different exercises. This matches the conflict rule that `LanguagePackTest` enforces for bundled packs.
6. **Format safety:** for every string key shared with the bundled English pack, the set of `{placeholder}` names must match English. This prevents a missing `{seconds}` or `{weight}` from breaking a formatted message.
7. **Activation:** write to SQLite in one transaction, reparse from the stored row, then publish the new pack snapshot. Never expose a half-updated pack list.

Security and privacy boundaries:

- Packs are data only. The app never executes downloaded code, loads HTML, or opens a WebView for pack content.
- Only `api.github.com` and `raw.githubusercontent.com` (and GitHub's HTTPS redirect targets) are contacted. Cleartext HTTP is not allowed. There is no user-supplied URL, GitHub login, cookie, or access token in the app.
- The repository owner controls `main`, the same trust as the release APK. There is no separate pack signature in v1. TLS plus the blob SHA proves the file matches what GitHub listed; it does not protect against a compromised repository account.
- GitHub sees the user's IP address, request time, and `User-Agent` when the user uses an online action. The app sends no workout data, profile, contacts, device ID, or account. GitHub's own privacy policy applies to those requests.
- No analytics or crash reporting are added.

### Permission, privacy, and release changes (implemented)

- Added `INTERNET` and `ACCESS_NETWORK_STATE`. `ConnectivityManager.getActiveNetwork()` and `getNetworkCapabilities()` require `ACCESS_NETWORK_STATE`. Both are normal permissions with no runtime prompt, so the in-app consent dialogs are the user's control.
- Updated `.github/workflows/release.yml` with a strict permission allowlist: `VIBRATE`, `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `INTERNET`, and `ACCESS_NETWORK_STATE` are allowed and required; AndroidX Core's app-scoped `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` is also allowed; any other permission fails the build. Both `uses-permission` and `uses-permission-sdk-23` entries are checked.
- Updated the "no internet permission" statements in `docs/README.md`, `docs/privacy.md`, `docs/features.md`, `docs/architecture.md`, `docs/storage.md`, `docs/development.md`, `docs/SECURITY.md`, `.change-log/CHANGELOG-0.1.md`, and all 12 Wiki pages. The accurate promise is: "No network unless you ask to search or download a language pack. FreeLift connects only to GitHub and sends no workout or profile data."
- Updated `docs/languages.md` with the download flow and the difference between bundled and downloaded packs.
- Added UI strings to the bundled packs (`ko`, `en`, `vi`) for buttons, dialogs, statuses, and errors. All three packs stay at key parity.
- Used `HttpURLConnection` (built into Android), `org.json` (already used), and coroutines. No OkHttp, Ktor, Room, or WorkManager was added for v1. Network calls run off the main thread.

### UI text (shipped strings)

The strings live in the language packs; the table lists the English values.

| Place | English text |
| --- | --- |
| Picker action | Search for more languages |
| Status | Built in / Downloaded / Not downloaded / Update available / No longer in the online list |
| Last checked | Last checked: {date} |
| Update action | Update |
| Remove dialog title | Remove downloaded language? |
| Remove dialog body | FreeLift will delete the downloaded {language} pack. You can download it again later. |
| Offline error | You are offline. Connect to the internet and try again. |
| Rate limit error | GitHub is limiting requests right now. Try again after {time}. |
| Other failure | Could not reach GitHub. Try again later. |
| List up to date | No new languages were found. |
| List changed | {count} new languages found. |

## Limitations and follow-ups

- **Bundled packs are not updated remotely.** Korean, English, and Vietnamese stay as shipped in the APK. Fixing a typo in those packs still needs an app release. Letting a remote pack override a bundled locale would be a later, explicit feature with a "Remove update" path and a fallback chain to the bundled copy; it is not in v1.
- **GitHub dependency and rate limit.** Online search depends on GitHub's API and on `main` being reachable. The 60/hour unauthenticated limit is shared by all requests from the user's IP. Explicit, user-started checks make this unlikely to matter. If it does, the next step is a small generated `language-pack/index.json` served from a raw URL or CDN, not an embedded GitHub token.
- **Publishing on `main`.** Any pack merged to `main` is live for the next online search. Treat merging a pack as publishing. Bundled-pack tests still run on the repository's bundled files; a new remote-only pack is validated on the device before use. If staging is needed later, serve packs from a dedicated branch and change the ref in code.

## Implementation plan (completed)

All four steps below are implemented and tested; the list is kept for history.

1. **Pack format and data layer:** add optional `templates` support to the pack parser and built-in template overlay; add `LanguagePackStore` (`language_packs.db`), catalogue/download loading, bundled + downloaded merge, the single shared repository snapshot, and full catalog rebuild on change. Add JVM tests with fake data.
2. **Remote client:** add listing and file download with HTTPS host allowlist, size cap, timeout, rate-limit and error mapping, and all validation checks. Inject a transport so unit tests never call GitHub. Test size/SHA mismatch, bad JSON, locale mismatch, bundled collision, alias collision, template validation, placeholder mismatch, missing keys with English fallback, non-JSON entries, and HTTP errors.
3. **UI and consent:** extend the shared language picker with statuses, online search, download/update/remove dialogs, progress, error messages, and "last checked". Refresh strings, dates, and the exercise catalog after changes. Test on the emulator: airplane mode, unmetered network, metered network prompt, failed download, update with a changed pack, removal of the active pack.
4. **Permission and documents:** update the manifest (`INTERNET`, `ACCESS_NETWORK_STATE`), the release workflow allowlist check, README, docs, Wiki, and all three bundled language packs. Verify the signed release workflow still passes.

## References

- GitHub REST API, repository contents: <https://docs.github.com/en/rest/repos/contents>
- GitHub REST API, rate limits: <https://docs.github.com/en/rest/using-the-rest-api/rate-limits-for-the-rest-api>
- GitHub REST API, best practices: <https://docs.github.com/en/rest/using-the-rest-api/best-practices-for-using-the-rest-api>
- Mozilla L10n, Firefox language pack FAQs: <https://mozilla-l10n.github.io/documentation/products/firefox_desktop/firefox_l10n_faqs.html>
- Mozilla L10n blog, changing the language of Firefox: <https://blog.mozilla.org/l10n/2019/04/02/changing-the-language-of-firefox-directly-from-the-browser/>
- Telegram API, `langpack.getLanguages`: <https://core.telegram.org/method/langpack.getLanguages>
- Telegram API, `langpack.getLangPack`: <https://core.telegram.org/method/langpack.getLangPack>
- Telegram API, `langpack.getDifference`: <https://core.telegram.org/method/langpack.getDifference>
- Telegram API, `langPackLanguage`: <https://core.telegram.org/constructor/langPackLanguage>
- Google Translate Help, download languages to use offline: <https://support.google.com/translate/answer/6142473>
- Microsoft Translator, Android offline packs FAQ: <https://www.microsoft.com/en-us/translator/help/android>
- Meta Engineering, language packs: <https://engineering.fb.com/2022/05/09/android/language-packs>
- Android Developers, Play Asset Delivery: <https://developer.android.com/guide/playcore/asset-delivery>
- Android Developers, `NetworkCapabilities`: <https://developer.android.com/reference/android/net/NetworkCapabilities>
- VS Code, display language: <https://code.visualstudio.com/docs/configure/locales>
