# Localized language packs and program templates (v2 design)

Status: **implemented** (2026-12-20).

This document revises the v1 remote language pack design in [remote-language-packs.md](remote-language-packs.md). The v1 network, consent, validation, cache, and removal rules stay in force unless this document changes them.

## Problem

The v1 app bundles English (`en`), Korean (`ko`), and Vietnamese (`vi`). It also keeps one `workout-template/*.txt` file for each built-in program with all languages in the same file. Angle-bracket placeholders below stand for translated text:

```text
// Base 5×5
// <localized format comment>
name: [ko] <localized name> | [en] Base 5×5 | [vi] <localized name>
description: [ko] ... | [en] ... | [vi] ...
## [ko] <localized day title> | [en] Workout A | [vi] <localized day title>
```

When a user selects Vietnamese and taps **Copy and edit** on a built-in program, the editor receives that raw file. The user sees Korean comments, Korean text first, and `[ko] | [en] | [vi]` tags instead of a Vietnamese template. This is the reported bug.

The v1 optional `templates` object inside a language pack JSON also only replaced names, descriptions, and day titles. It could not localize comments or custom exercise lines for the editor, and it duplicated template text in two places.

The app should also not ship a bundled language the user did not choose. The requested direction is:

- Keep only English and Korean as bundled defaults in the APK.
- Put each language in `language-pack/<locale>/`.
- Download the language JSON and its localized built-in templates together.
- Switch built-in programs automatically when the language changes or a pack is downloaded, updated, or removed.
- Never overwrite custom programs.

## Goals

1. The bundled APK contains only `en` and `ko` language packs and templates.
2. Every language folder has the same shape:

```text
language-pack/
├── en/
│   ├── en.json
│   └── workout-template/
│       ├── base-5x5.txt
│       ├── base-5x5-plus.txt
│       ├── beginner-linear-5x5.txt
│       ├── push-pull-legs.txt
│       └── upper-lower-4-day.txt
├── ko/
│   ├── ko.json
│   └── workout-template/
│       └── ... (same five files)
└── vi/
    ├── vi.json
    └── workout-template/
        └── ... (same five files)
```

3. Every built-in template file is single-language text. It contains no `[ko] | [en] | [vi]` multi-language parts. Comments and program text are in that file's language.
4. The editor's **Copy and edit** action for a built-in program shows the clean template for the active language. The user never sees another language mixed into it.
5. Downloading a language pack downloads `<locale>.json` and all five localized templates as one pack. Updating and removal apply to the whole pack.
6. Built-in programs follow the active language automatically. Custom programs are stored user text and are never modified by a language change, pack download, update, or removal.
7. The existing offline-first, explicit-consent, GitHub-only, no-background-traffic, no-account, and no-developer-server rules remain unchanged.

## Research

### Listing nested folders on GitHub

The v1 listing used the Contents API for one flat `language-pack/` folder. With one folder per language, the Contents API would need one request for `language-pack/`, one for each locale folder, and one for each `workout-template/` folder — `2N + 1` API requests for `N` languages. Unauthenticated GitHub REST requests share a limit of 60 per hour per IP address.

The Git Trees API with `recursive=1` returns the whole tree in one request:

`GET https://api.github.com/repos/studio-eaglestone/free-lift/git/trees/main?recursive=1`

Each blob entry includes `path`, `type`, `sha` (Git blob SHA), and `size`. The response includes `truncated`; GitHub limits a recursive tree to 100,000 entries or 7 MB, and says to fetch subtrees when `truncated` is true. FreeLift's tree is far smaller. Using one recursive request keeps one online search at one API request, preserves the 60/hour budget, and gives the SHA and size needed for every pack and template file.

Raw files still come from `raw.githubusercontent.com`, not the REST API. Raw downloads do not consume the REST API primary limit. Fixed raw URLs remain:

- `https://raw.githubusercontent.com/studio-eaglestone/free-lift/main/language-pack/<locale>/<locale>.json`
- `https://raw.githubusercontent.com/studio-eaglestone/free-lift/main/language-pack/<locale>/workout-template/<template-id>.txt`

### Android and localization guidance

Android's localization guidance separates localized content from core app code, keeps a complete default (English) resource set for fallback, and validates that translated resources are complete instead of relying on silent fallback. It also recommends stable keys separate from display text.

Applied to FreeLift:

- Each locale has its own folder and its own single-language template files. The app does not resolve language tags inside built-in templates.
- English templates are the complete fallback. If the active language has no template file, the app uses English.
- A downloadable language must contain all five templates. The app rejects an incomplete pack instead of showing a half-translated program.
- Built-in template validation compares the workout structure with the English template. Localized text may change; exercise order, built-in IDs, sets, reps, weights, increments, rest, and schedule may not.
- Non-built-in exercises in built-in programs must keep the same stable IDs across languages so progress and history do not split when the user switches language. The built-in parser maps custom exercise positions to the canonical English template IDs. For example, `custom-plank` stays `custom-plank` in English, Korean, and Vietnamese.

### Remote pack lessons carried over

The v1 research on Firefox, Telegram, Google Translate, Microsoft Translator, Meta apps, and VS Code still applies: local list first, explicit download, metered warnings, tiny packs with no background sync, visible size and time, and an atomic update before activation. A pack update is now detected when the language JSON **or any template file** changes SHA.

## Chosen design

### Repository and APK assets

- All language folders live in the repository under `language-pack/<locale>/`.
- The APK bundles only `language-pack/en/` and `language-pack/ko/`. A Gradle `Sync` task copies those two folders into a generated assets directory during the build; other locale folders stay in the repository for remote download and are not packaged. The standalone root `workout-template/` folder is removed.
- Asset paths inside the APK are `language-pack/<locale>/<locale>.json` and `language-pack/<locale>/workout-template/<id>.txt`.
- Repository tests scan every `language-pack/<locale>/` folder, including remote-only folders such as `vi`, so a publishing mistake fails the build.

### Pack JSON and template files

- The language JSON format stays the same, except the v1 optional `templates` field is removed from the schema and ignored. Template text lives only in the template files.
- Built-in template IDs are fixed: `base-5x5`, `base-5x5-plus`, `beginner-linear-5x5`, `push-pull-legs`, `upper-lower-4-day`.
- Template files keep the existing text syntax (`name:`, `description:`, `schedule:`, `##` days, exercise lines). Built-in exercise IDs or names from any installed pack are allowed. Non-built-in exercise names are written in the file's language.
- Comments in each template file use the file's language and explain the syntax without multi-language tags.
- The parser still understands language-tagged text and legacy `Korean | English | Vietnamese` text for existing custom programs and imports. Built-in template files must not use those mixed-language forms.

### Reading the catalogue with the Git Trees API

- `GitHubLanguagePackRemote.fetchCatalogue()` calls the fixed tree URL `https://api.github.com/repos/studio-eaglestone/free-lift/git/trees/main?recursive=1` with `Accept: application/vnd.github+json`, `User-Agent`, and `X-GitHub-Api-Version`.
- Response limit: 2 MiB. Reject the listing when `truncated` is true, the tree is malformed, or a recognised file has an invalid SHA or size.
- Only blob paths under `language-pack/` are considered. Recognise exactly:
  - `language-pack/<locale>/<locale>.json`
  - `language-pack/<locale>/workout-template/<template-id>.txt` where `<template-id>` is a known built-in template ID.
- Root files from the v1 layout such as `language-pack/en.json`, and unrelated files, are ignored. This keeps online search working before a new layout is merged and avoids breaking the whole list for one stray file.
- Group recognised files by locale. A locale is listed only when it has its JSON file and all five template files. Incomplete or duplicate groups are ignored. A locale that is bundled in the APK is still excluded from remote-only options.
- Each catalogue entry stores the pack SHA and size plus the template SHA and size for all five files. Total display size is the sum of the JSON and template sizes.

### Downloading and validating a pack

Download the JSON file and all five template files from the fixed raw URLs in one user-confirmed operation, sequentially, off the main thread. Store nothing until every file is validated.

Validation order:

1. **File set:** all five template IDs are present; file names and locale paths match.
2. **Size:** JSON at most 256 KiB; each template at most 32 KiB; each byte size equals the listed catalogue size.
3. **Encoding:** strict UTF-8 for every file.
4. **Integrity:** Git blob SHA-1 of every file equals the catalogue SHA.
5. **Pack schema:** strict `parseLanguagePack` (without `templates`), locale matches file and folder names, locale is not bundled, exercise names and aliases do not conflict with bundled or other downloaded packs, and placeholders match bundled English.
6. **Template syntax:** parse every template with the exercise catalog built from bundled packs, existing downloaded packs, and the new pack. Every template must be valid with non-empty name, descriptions, days, and exercises.
7. **Structure:** compare each template with the bundled English template for the same ID. `schedule`, day count, exercise count and order, built-in exercise IDs, and every exercise's type, sets, reps, starting weight, increment, and rest must match. Name, description, day titles, comments, and custom exercise names may differ.
8. **Language purity:** templates for a non-Korean locale must not contain Hangul. This blocks the reported mixed-language regression at install time.
9. **Storage and activation:** write the pack row and all five template rows in one SQLite transaction, reparse the stored rows, then publish the new snapshot. A failure keeps the old pack and state.

Template updates use the same flow. An update that changes sets, weights, schedule, or another structural field is rejected and the old pack stays active.

### Stable exercise IDs in built-in templates

Built-in exercises (the five main lifts and the accessory lifts in `Exercises.library`) resolve through the exercise catalog in every language.

Other exercises in built-in programs (for example Sit-Up, Plank, Leg Press) are custom exercises whose English IDs come from the English template (`custom-plank`, `custom-sit-up`, and so on). When parsing a built-in template, the app aligns non-built-in exercise IDs by day and exercise position with the canonical English template. The displayed name stays localized; the ID stays stable across languages and template updates.

Custom programs never use this alignment. Their raw text and IDs stay as the user saved them.

### State, editor, and automatic switching

- `LanguagePackState` includes templates by locale from bundled assets and valid downloaded packs.
- `LanguageRepository.builtInTemplatesFor(locale)` resolves the active locale to its template set and falls back to English per template ID. English templates are always bundled.
- `ProgramTemplateRepository` parses built-in programs from the resolved template map and aligns IDs with the English canonical template. It parses custom programs from their stored text exactly as before.
- `ProgramsScreen`, `WorkoutScreen`, and other readers recompute from the shared `LanguagePackState`, so a language switch, download, update, or removal changes built-in program names, descriptions, days, and custom exercise names immediately without an app restart. An active workout keeps the same exercise IDs and progress.
- **Copy and edit** on a built-in program opens the editor with the active-language template text. For a Vietnamese user this is Vietnamese-only text with Vietnamese comments. **Create a program** keeps using the localized `editor.sample`.
- Custom programs are never overwritten or auto-translated. If the active program is custom, changing the language changes only the app UI; the custom program stays as written. Built-in programs still show the localized template.
- Removing an active downloaded language returns to **Follow system language** through the existing picker behavior. Built-in programs then use bundled English templates. A saved locale whose pack is no longer available is cleared on launch, as in v1.

### Local database (`language_packs.db`)

Bump the database to version 2. The cache is disposable, so the upgrade drops the v1 cache tables and recreates them; the user re-downloads packs and searches again.

```sql
CREATE TABLE catalogue (
    locale TEXT PRIMARY KEY,
    file_name TEXT NOT NULL,
    sha TEXT NOT NULL,
    size_bytes INTEGER NOT NULL,
    listed_at INTEGER NOT NULL
);

CREATE TABLE catalogue_templates (
    locale TEXT NOT NULL,
    template_id TEXT NOT NULL,
    file_name TEXT NOT NULL,
    sha TEXT NOT NULL,
    size_bytes INTEGER NOT NULL,
    PRIMARY KEY (locale, template_id)
);

CREATE TABLE meta (
    key TEXT PRIMARY KEY,
    value TEXT NOT NULL
);

CREATE TABLE downloads (
    locale TEXT PRIMARY KEY,
    file_name TEXT NOT NULL,
    sha TEXT NOT NULL,
    size_bytes INTEGER NOT NULL,
    json TEXT NOT NULL,
    downloaded_at INTEGER NOT NULL
);

CREATE TABLE downloaded_templates (
    locale TEXT NOT NULL,
    template_id TEXT NOT NULL,
    file_name TEXT NOT NULL,
    sha TEXT NOT NULL,
    size_bytes INTEGER NOT NULL,
    text TEXT NOT NULL,
    PRIMARY KEY (locale, template_id)
);
```

- `replaceCatalogue` replaces the catalogue and template metadata rows and `last_checked_at` in one transaction.
- `saveDownload` replaces the pack row and all five template rows in one transaction.
- `deleteDownload` deletes the template rows and pack row in one transaction. Deleting a pack deletes its templates; there is no half-removed state.
- On load, a stored download with a missing or invalid template is logged, skipped, and deleted. Downloaded packs and templates remain cache only: not in backups, and **Reset app data** removes downloads, their templates, the cached catalogue, and metadata.

### Picker and UI text

- Picker rows keep the same statuses, sizes, and dialogs. The size includes the JSON and template files. `Update available` now appears when the JSON SHA or any template SHA differs from the stored pack.
- Download, update, and remove dialog bodies mention the built-in program templates as part of the language pack.
- Downloading or updating the active language refreshes the built-in programs immediately. Removing the active language returns to follow-system behavior.

### Migration and compatibility

- The v1 `templates` field in pack JSON is no longer parsed or applied. Cached v1 downloads and catalogue rows are dropped by the database version 2 upgrade.
- If a saved locale was bundled in v1 but is remote-only in v2 (for example Vietnamese on a debug build), startup finds no matching pack and follows the system language until the user downloads it.
- Existing custom programs, workouts, history, and exercise IDs are unchanged.

## Testing plan

- **Repository data tests:** every `language-pack/<locale>/` folder has a matching pack and all five templates; key parity across repository packs; non-Korean packs and templates contain no Hangul; built-in template files contain no multi-language tags; every template parses and matches the English structure; localized templates have localized names, descriptions, and day titles.
- **Template parsing tests:** built-in custom exercise IDs stay stable across languages; canonical alignment rejects or ignores mismatched shapes; custom programs keep their saved text and legacy language tags still work.
- **Remote client tests:** Git Trees parsing (old root files ignored, incomplete folders ignored, truncated response rejected, bad SHA/size rejected), fixed raw URLs per file, redirect allowlist, rate-limit headers, size caps, and failure when any template download fails.
- **Validation and manager tests:** missing template, oversize template, SHA/size mismatch, Hangul in a non-Korean template, structural drift (weight, sets, schedule, exercise order, built-in ID), placeholder/alias conflicts, atomic save/reparse, template-only update detected, removal drops templates, invalid stored template dropped on load, state templates rebuilt without restart.
- **Emulator tests (verified with a local mock v2 repository):** fresh install shows only English and Korean offline; downloading Vietnamese (JSON plus five templates) switches the onboarding preview and built-in programs to Vietnamese; **Copy and edit** shows the Vietnamese-only template with Vietnamese comments; saving and starting a custom copy then switching to English keeps the custom program text unchanged while built-in programs return to English; removing the active Vietnamese pack returns to **Follow system language** and keeps the custom program unchanged. Invalid structure, Hangul in a non-Korean template, incomplete packs, and offline/metered/rate-limit behavior are covered by JVM tests; production GitHub online search remains empty until the v2 layout is merged to `main`.
- **Build check:** the debug APK contains assets only for `en` and `ko`, not `vi` or other remote-only folders.

## Limitations

- Downloading whole built-in templates means the repository owner controls localized template text, the same trust as the app release. Structural validation prevents translation updates from changing training parameters; it cannot detect a wrong but structurally valid exercise translation.
- Custom programs copied from a localized built-in program freeze that language's text. They are not auto-translated; the user can edit them.
- A remote-only language has no local built-in template until its pack is downloaded, so built-in programs show English until then. This matches the bundled English fallback.
- Online search requires the v2 folder layout on `main`. On the old v1 layout, search succeeds with an empty remote list.

## References

- [GitHub REST API, Git trees](https://docs.github.com/en/rest/git/trees?apiVersion=2022-11-28)
- [GitHub REST API, rate limits](https://docs.github.com/en/rest/using-the-rest-api/rate-limits-for-the-rest-api)
- [GitHub REST API, best practices](https://docs.github.com/en/rest/using-the-rest-api/best-practices-for-using-the-rest-api)
- [Android Developers, Localize your app](https://developer.android.com/topic/architecture/views/resources/localization-views)
- [Android Developers, Language and locale resolution overview](https://developer.android.com/guide/topics/resources/multilingual-support)
- [Android Developers, Localization checklist](https://developer.android.com/guide/topics/resources/localization)
- [remote-language-packs.md](remote-language-packs.md) (v1 design and research)
