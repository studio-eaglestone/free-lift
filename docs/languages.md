# Languages

FreeLift bundles only English (`en`) and Korean (`ko`) in the APK. Other languages, including Vietnamese (`vi`), live in the repository under [`language-pack/<locale>/`](../language-pack/) and are downloaded as a language pack when the user chooses them. A pack contains the app text JSON and all five localized built-in program templates.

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
│   └── workout-template/  (same five files)
└── vi/
    ├── vi.json
    └── workout-template/  (same five files)
```

`app/build.gradle.kts` copies only `language-pack/en/` and `language-pack/ko/` into generated APK assets during the build. Remote-only folders stay in the repository and are not packaged. Tests still scan every `language-pack/<locale>/` folder so a publishing mistake fails the build.

One process-wide `LanguageRepository` reads the bundled assets, validates downloaded packs and templates from `language_packs.db`, and loads the cached GitHub catalogue. It exposes the merged packs, exercise catalog, bundled and downloaded templates, catalogue, downloads, and last-checked time as an observable `StateFlow<LanguagePackState>` shared by the UI, ViewModel, and reminder receiver.

## Adding a language

Adding a language needs no Kotlin changes:

1. Create `language-pack/<locale>/` with `<locale>.json`, for example `pt-BR/pt-BR.json` or `ja/ja.json`. The JSON file name must match its `locale` field.
2. Change `locale`, `name`, and `englishName`. Translate the `strings` values and the `exerciseAliases` entries. Do not add a `templates` field; template text lives only in template files.
3. Create `language-pack/<locale>/workout-template/` and add all built-in templates: `base-5x5.txt`, `base-5x5-plus.txt`, `beginner-linear-5x5.txt`, `madcow-5x5.txt`, `advanced-531.txt`, `push-pull-legs.txt`, and `upper-lower-4-day.txt`. Write each file in that language only. Match the English template's schedule, day order, exercise order, built-in IDs, sets, reps, weights, increments, rest times, and day load percents. Use the language's own comments and custom exercise names.
4. Run `./gradlew :app:testDebugUnitTest assembleDebug`. Tests discover every folder in `language-pack/` automatically and check the pack, all built-in templates, structure, and language purity.

To publish a language without an APK release, add the complete folder to `language-pack/` on `main`. It appears after the next online search and is validated on the device before use. Until the pack is downloaded, the language is not listed in the picker and the app uses English for that phone language.

## Choosing a language

The language picker follows the pattern used by Android per-app language settings and Google Account language settings:

- On first launch, the app follows the phone language. Locale tags follow BCP 47: an exact tag match wins, then the base language, then the closest pack with the same language, preferring the matching or likely script and region. For example, phone language `pt` selects a `pt-BR` pack, `zh-Hant-TW` selects `zh-Hant`, and `zh-TW` or `zh-HK` selects `zh-Hant` over `zh-Hans`.
- When the phone language has no matching pack, the app uses English (`en`).
- The language row in Settings and the language button on the welcome screen open the same searchable picker.
- **Follow system language** is the first option. It clears the saved choice and follows the phone language again. When the phone language is not supported, the app uses English.
- The picker opens with local data only: bundled packs, downloaded packs, and the previously cached remote catalogue. It shows **Last checked** when a catalogue is cached. Each row shows its native name, locale code, status (**Built in**, **Downloaded**, **Not downloaded**, **Update available**, or **No longer in the online list**), and its size and download time when downloaded. The total size includes the JSON and all built-in templates. The list is sorted by native name.
- Search filters this local list by native name, English name (`englishName` field), or locale code, with or without Vietnamese accents (for example `tieng viet` or `vietnamese`). Remote-only entries use Android's `Locale` display names until their pack is downloaded.
- Choosing a downloaded or bundled row switches the language immediately. Choosing a remote-only row opens a download confirmation dialog after the connectivity check. The dialog says that the pack and its built-in program templates are downloaded from GitHub and saved on this device.
- Choosing any language switches built-in programs to that language's template automatically. Custom programs are never changed.
- Android 13 and newer have a system per-app language screen for apps that declare Android locales. FreeLift stores its text in its own JSON packs, so it does not appear in that system screen. Its own choice lives in `language_prefs` (`locale` key); when the key is absent, the app follows the system language and updates when the phone language changes.

## Online search, download, update, and remove

- **No hidden traffic:** opening the picker or the app sends no network request. The picker has a **Search for more languages** button. After tapping it, the app checks for a validated internet connection and shows an offline message if none exists. Otherwise it shows a confirmation dialog that names GitHub and warns that mobile data may be used when the connection is metered (`NET_CAPABILITY_NOT_METERED` is absent). No workout or profile data is sent.
- **Catalogue listing:** on confirmation, the app requests the fixed Git Trees URL `https://api.github.com/repos/studio-eaglestone/free-lift/git/trees/main?recursive=1`. It recognises only `language-pack/<locale>/<locale>.json` and `language-pack/<locale>/workout-template/<template-id>.txt` for the built-in template IDs. A locale is listed only when its JSON and all built-in templates exist. Root v1 files such as `language-pack/vi.json`, unrelated files, incomplete folders, and duplicate groups are ignored. A response with `truncated: true`, a bad SHA, or a bad size is rejected. The listing stores the pack SHA and size plus every template SHA and size, and replaces `catalogue` and `last_checked_at` in one SQLite transaction. Bundled locales stay built in. Failures keep the previous catalogue and timestamp; GitHub rate limits show the reset time and are never retried automatically.
- **Download:** the dialog shows the approximate total size, says the pack and its built-in program templates are saved on this device, and adds the mobile-data warning when metered. On confirmation the app downloads `<locale>.json` and all built-in templates from fixed raw URLs under `https://raw.githubusercontent.com/studio-eaglestone/free-lift/main/language-pack/<locale>/`. Nothing is saved until every file passes validation: exact file set, size caps (JSON 256 KiB, template 32 KiB), listed sizes, strict UTF-8, Git blob SHA-1, strict `parseLanguagePack` schema without `templates`, locale/file-name identity, exercise name/alias conflicts, placeholder parity against bundled English, template parsing, structural equality with the English template, and no Hangul in templates for non-Korean locales. The pack row and all template rows are saved in one SQLite transaction, reparsed from storage, then activated. A failure keeps the previous language and state.
- **Update:** after a catalogue refresh, a downloaded pack shows **Update available** when the JSON SHA or any template SHA differs from the stored pack. Updating uses the same confirmation, download, validation, and replace flow; an update that changes workout structure or adds Hangul to a non-Korean template is rejected and the old pack stays active.
- **Remove:** confirm removal, then delete the stored template rows and pack row in one transaction. Bundled packs cannot be removed. If the removed pack was active, the app clears the saved locale and returns to **Follow system language**; built-in programs fall back to bundled English templates and custom programs stay unchanged. If a downloaded locale disappears from the remote list, it stays usable and is marked **No longer in the online list** until removed.
- **Downloaded packs are cache:** they are not included in backups. **Reset app data** clears downloaded packs, their templates, and the cached language list, and returns to **Follow system language**. Validation and network rules are shared with [remote-language-packs-v2.md](remote-language-packs-v2.md) and [storage.md](storage.md).

## JSON format

Placeholders in angle brackets stand for text in the target language.

```json
{
  "locale": "xx",
  "name": "<language name in that language>",
  "englishName": "Example Language",
  "exerciseAliases": {
    "bench": ["<localized bench name>", "Bench Press"]
  },
  "strings": {
    "app_name": "FreeLift",
    "exercise": {
      "bench": "<localized bench name>"
    },
    "nav": {
      "workout": "<localized Workout>"
    }
  }
}
```

| Field | Description |
| --- | --- |
| `locale` | BCP 47 language tag. Short language codes (`ko`, `en`, `vi`) are preferred; region or script tags (`pt-BR`, `zh-Hant`) work too. Must match the folder and file name (`pt-BR/pt-BR.json` has `"pt-BR"`) |
| `name` | Native language name shown in the picker |
| `englishName` | English language name used for search (`Korean`, `English`, `Vietnamese`) |
| `exerciseAliases` | Optional map of built-in exercise ID to extra names (`exerciseAliases.<id>` arrays). Display names stay in `strings.exercise.<id>` |
| `strings` | Nested keys and translated text. Nested objects are flattened to dot keys such as `nav.workout` |

The v1 optional `templates` field is no longer part of the format. The parser ignores it and template text comes only from the locale's `workout-template/` files.

## Rules

- Every bundled language pack must have the same keys as the other bundled packs as `strings`. `LanguagePackTest` enforces this and rejects empty values. Downloaded packs may include fewer keys (for example when the app adds new strings later); a missing key falls back to bundled English (`en`).
- Use ISO 639-1 codes: `ko` for Korean, not `kr`. `kr` is the code for Kanuri.
- The saved setting `kr` from older versions is migrated to `ko` when the app starts.
- Non-Korean packs and templates must not contain Hangul. Repository tests check every `language-pack/<locale>/` folder, including remote-only locales, and remote validation rejects Hangul in a non-Korean downloaded template.
- Built-in exercise names, aliases, and display labels live in language packs, not in Kotlin code. The built-in library has the five main lifts (`squat`, `bench`, `row`, `ohp`, `deadlift`) and the accessory lifts used by the built-in templates (`sit-up`, `dip`, `plank`, `incline-bench`, `pull-up`, `db-bench`, `db-row`, `skullcrusher`, `barbell-curl`, `calf-raise`, `pallof-press`, `power-clean`, `db-shoulder-press`, `incline-db-press`, `lateral-raise`, `triceps-pushdown`, `lat-pulldown`, `face-pull`, `db-curl`, `romanian-deadlift`, `leg-press`, `leg-curl`, `leg-extension`). A built-in exercise is recognized by its stable ID or by its display name and aliases in any installed language. The lookup merges every pack and compares keys after NFC normalization, lowercase, and single spaces; Vietnamese tone marks are kept.
- IDs take priority over names. If two packs declare the same name for different exercises, packs are checked in sorted locale order and the first match wins; `LanguagePackTest` rejects such conflicts, and remote validation rejects conflicts with bundled or other downloaded packs.
- Every `exerciseAliases` entry must be a non-empty array of non-empty strings for a known exercise ID.
- Each library exercise has one equipment code (`barbell`, `dumbbell`, `machine`, `cable`, `bodyweight`, `other`) and one main muscle code (`legs`, `chest`, `back`, `shoulders`, `arms`, `core`) in Kotlin. Their labels live in the packs as `strings.exercise.equipment.<code>` and `strings.exercise.muscle.<code>`. Bundled packs keep the same keys as the other packs; `LanguagePackTest` checks every library exercise and label.
- `parseLanguagePack` rejects malformed packs: missing `locale`/`name`/`strings`, blank string values, non-string values, empty or blank aliases, and unknown exercise IDs. At runtime the app logs and skips a bad bundled pack or stored download. Tests reject duplicate locales and a folder or file name that does not match `locale`.
- Placeholders use braces, for example `{seconds}`, and are replaced by `AppStrings.format`. Remote pack validation requires the set of placeholder names in every shared string key to match bundled English exactly.

## Program templates

Each locale has one single-language template for each built-in program. A template file contains no `[ko] | [en] | [vi]` mixed-language parts and no language tags in `name:`, `description:`, or `##` day lines:

```text
// <localized program name>
// <localized format comment>
name: <localized program name>
description: <localized program description>
schedule: mon,wed,fri

# Week 1
## <localized day title>
squat / 5x5 / 20kg
bench / 5x5 / 20kg
row / 5x5 / 30kg
```

- Built-in templates are parsed with `parseBuiltIn`. A non-built-in exercise in a built-in program keeps the same ID in every language by aligning its day and position with the canonical English template.
- `LanguageRepository.builtInTemplatesFor(locale)` resolves the active locale's template set and falls back to bundled English per template ID. English templates are always bundled.
- **Copy and edit** on a built-in program opens the editor with the active language's clean template, including comments. **Create a program** uses the localized `editor.sample`.
- Custom programs are stored user text and are never overlaid, translated, or changed by a language switch, pack download, update, or removal.
- The parser still understands language-tagged text (`[locale] ... | ...`) and legacy `Korean | English | Vietnamese` parts for existing custom programs and imports. Do not use those forms in built-in template files.
- Input grammar tokens stay fixed for every language and are not translated in language packs: `bw`/`bodyweight` (legacy Korean bodyweight token), `kg`/`lb`, `s`/`sec`/`m` (legacy Korean seconds token), weekday names in `schedule:` (`mon`, `wed`, `fri`, and so on), and `auto` for the default increment.
- Custom and imported IDs keep Unicode letters, digits, and combining marks (NFC normalization, lowercase, other runs become `-`), so names in Japanese, Arabic, or other scripts stay distinct and keep the same ID in every language.
- Dates and month labels on the history screen use the selected locale's CLDR pattern from `DateFormat.getBestDateTimePattern`; there is no per-language date code.

## Remote downloads

Remote language packs and bundled templates are implemented as design v2. English and Korean are bundled; other languages are downloaded with their five single-language templates, and built-in programs switch automatically when the language or pack changes. See [remote-language-packs-v2.md](remote-language-packs-v2.md) for the full design, validation order, and privacy boundaries, and [remote-language-packs.md](remote-language-packs.md) for the v1 background.
