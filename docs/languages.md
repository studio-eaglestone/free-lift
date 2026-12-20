# Languages

FreeLift ships with Korean (`ko`), English (`en`), and Vietnamese (`vi`). App text is stored in JSON language packs under [`language-pack/`](../language-pack/). A few fixed labels, such as the author name and fallback program titles, stay in code.

```text
language-pack/
├── ko.json   # Korean
├── en.json   # English
└── vi.json   # Vietnamese
```

The files are bundled into the APK as assets. One process-wide `LanguageRepository` reads every `*.json` file in the asset root, indexes each pack by its `locale`, and loads validated downloaded packs and the cached GitHub catalogue from `language_packs.db`. It exposes the merged packs, exercise catalog, catalogue, downloads, and last-checked time as an observable `StateFlow<LanguagePackState>` shared by the UI, ViewModel, and reminder receiver.

## Adding a language

Adding a language needs no Kotlin changes:

1. Copy `en.json` to `<locale>.json`, for example `pt-BR.json` or `ja.json`. The file name must match the `locale` field.
2. Change `locale`, `name`, and `englishName`. Translate the `strings` values, the `exerciseAliases` entries, and optional `templates` text for built-in programs.
3. Optional: add `| [locale] ...` parts to the files in [`workout-template/`](../workout-template/) and update `editor.help` and `editor.sample` in the new pack.
4. Run `./gradlew :app:testDebugUnitTest assembleDebug`. Tests discover every JSON file in `language-pack/` automatically.

Bundled packs are authoritative and add no code per language. To publish a remote-only language without an APK release, add the same `<locale>.json` to `language-pack/` on `main`. It appears after the next online search and is validated on the device before use (see [Remote downloads](#remote-downloads) and [remote-language-packs.md](remote-language-packs.md)).

Until a template has a `templates` overlay or a part for the new language, the app shows the English part. Until the new pack is bundled or downloaded, the language picker does not list the language and the app uses English for that phone language.

## Choosing a language

The language picker follows the pattern used by Android per-app language settings and Google Account language settings:

- On first launch, the app follows the phone language. Locale tags follow BCP 47: an exact tag match wins, then the base language, then the closest pack with the same language, preferring the matching or likely script and region. For example, phone language `pt` selects a `pt-BR` pack, `zh-Hant-TW` selects `zh-Hant`, and `zh-TW` or `zh-HK` selects `zh-Hant` over `zh-Hans`.
- When the phone language has no matching pack, the app uses English (`en`).
- The language row in Settings and the language button on the welcome screen open the same searchable picker.
- **Follow system language** is the first option. It clears the saved choice and follows the phone language again. When the phone language is not supported, the app uses English.
- The picker opens with local data only: bundled packs, downloaded packs, and the previously cached remote catalogue. It shows **Last checked** when a catalogue is cached. Each row shows its native name, locale code, status (**Built in**, **Downloaded**, **Not downloaded**, **Update available**, or **No longer in the online list**), and its size and download time when downloaded. The list is sorted by native name.
- Search filters this local list by native name, English name (`englishName` field), or locale code, with or without Vietnamese accents (for example `tieng viet` or `vietnamese`). Remote-only entries use Android's `Locale` display names until their pack is downloaded.
- Choosing a downloaded or bundled row switches the language immediately. Choosing a remote-only row opens a download confirmation dialog after the connectivity check.
- Android 13 and newer have a system per-app language screen for apps that declare Android locales. FreeLift stores its text in its own JSON packs, so it does not appear in that system screen. Its own choice lives in `language_prefs` (`locale` key); when the key is absent, the app follows the system language and updates when the phone language changes.

## Online search, download, update, and remove

- **No hidden traffic:** opening the picker or the app sends no network request. The picker has a **Search for more languages** button. After tapping it, the app checks for a validated internet connection and shows an offline message if none exists. Otherwise it shows a confirmation dialog that names GitHub and warns that mobile data may be used when the connection is metered (`NET_CAPABILITY_NOT_METERED` is absent). No workout or profile data is sent.
- **Catalogue listing:** on confirmation, the app requests `language-pack` on `main` through the GitHub Contents API (`https://api.github.com/repos/studio-eaglestone/free-lift/contents/language-pack?ref=main`), keeps only `.json` files with valid locale names, rejects duplicates, and stores the listing and `last_checked_at` in one SQLite transaction. Bundled locales stay built in. If a downloaded locale becomes bundled, the bundled pack wins and the downloaded row is dropped. Failures keep the previous catalogue and timestamp; GitHub rate limits show the reset time and are never retried automatically.
- **Download:** the dialog shows the approximate size, says the pack is saved on this device, and adds the mobile-data warning when metered. On confirmation the app downloads the fixed raw URL `https://raw.githubusercontent.com/studio-eaglestone/free-lift/main/language-pack/<fileName>.json` (stored `download_url` values are never used). The file is validated, saved in `language_packs.db`, reparsed from the stored row, then activated and selected. Failures keep the previous language and state.
- **Update:** after a catalogue refresh, a downloaded pack whose stored SHA differs from the listed SHA shows **Update available**. Updating uses the same confirmation, download, validation, and replace flow; a failed update keeps the old pack.
- **Remove:** confirm removal, then delete the downloaded row. Bundled packs cannot be removed. If the removed pack was active, the app clears the saved locale and returns to **Follow system language**. If a downloaded locale disappears from the remote list, it stays usable and is marked **No longer in the online list** until removed.
- **Downloaded packs are cache:** they are not included in backups or cleared by Reset app data. Validation checks the 256 KiB cap, UTF-8, listed size and Git blob SHA-1, strict schema, locale/file-name identity, bundled-locale and exercise name/alias conflicts (against bundled and other downloaded packs), and `{placeholder}` parity against bundled English. Redirects stay on GitHub HTTPS hosts and are checked before each request. Storage details are in [storage.md](storage.md).

## Format

```json
{
  "locale": "vi",
  "name": "Tiếng Việt",
  "englishName": "Vietnamese",
  "exerciseAliases": {
    "bench": ["Đẩy ngực", "Bench Press"]
  },
  "templates": {
    "base-5x5": {
      "name": "5×5 cơ bản",
      "description": "Chương trình 5×5",
      "days": ["Buổi A", "Buổi B"]
    }
  },
  "strings": {
    "app_name": "FreeLift",
    "exercise": {
      "bench": "Đẩy ngực"
    },
    "nav": {
      "workout": "Buổi tập"
    }
  }
}
```

| Field | Description |
| --- | --- |
| `locale` | BCP 47 language tag. Short language codes (`ko`, `en`, `vi`) are preferred; region or script tags (`pt-BR`, `zh-Hant`) work too. Must match the file name (`ko.json` has `"ko"`) |
| `name` | Native language name shown in the picker |
| `englishName` | English language name used for search (`Korean`, `English`, `Vietnamese`) |
| `exerciseAliases` | Optional map of built-in exercise ID to extra names (`exerciseAliases.<id>` arrays). Display names stay in `strings.exercise.<id>` |
| `templates` | Optional map of built-in template ID (`base-5x5`, `base-5x5-plus`, `beginner-linear-5x5`, `upper-lower-4-day`, `push-pull-legs`) to `name`, `description`, and `days` day-title overrides |
| `strings` | Nested keys and translated text. Nested objects are flattened to dot keys such as `nav.workout` |

## Rules

- Every bundled language pack must have the same keys as the other bundled packs as `strings`. `LanguagePackTest` enforces this and rejects empty values. Downloaded packs may include fewer keys (for example when the app adds new strings later); a missing key falls back to bundled English (`en`).
- Use ISO 639-1 codes: `ko` for Korean, not `kr`. `kr` is the code for Kanuri.
- The saved setting `kr` from older versions is migrated to `ko` when the app starts.
- Non-Korean packs must not contain Korean text. `LanguagePackTest` checks every bundled pack whose language is not `ko`, including exercise aliases and template overlay text.
- Built-in exercise names and aliases live in language packs, not in Kotlin code. A built-in exercise is recognized by its stable ID (`squat`, `bench`, `row`, `ohp`, `deadlift`) or by its display name and aliases in any bundled language. The lookup merges every pack and compares keys after NFC normalization, lowercase, and single spaces; Vietnamese tone marks are kept.
- IDs take priority over names. If two packs declare the same name for different exercises, packs are checked in sorted locale order and the first match wins; `LanguagePackTest` rejects such conflicts in bundled packs.
- Every `exerciseAliases` entry must be a non-empty array of non-empty strings for a known exercise ID.
- `parseLanguagePack` rejects malformed packs: missing `locale`/`name`/`strings`, blank string values, non-string values, empty or blank aliases, unknown template IDs, extra or wrong-typed template fields, and blank template days. At runtime the app logs and skips a bad bundled pack or stored download. Tests reject duplicate locales and a file name that does not match `locale`.
- Placeholders use braces, for example `{seconds}`, and are replaced by `AppStrings.format`. Remote pack validation requires the set of placeholder names in every shared string key to match bundled English exactly.

## Program templates

Built-in program templates use language-tagged parts separated by `|`:

```text
name: [ko] 기본 5×5 | [en] Base 5×5 | [vi] 5×5 cơ bản
description: [ko] 주 3회, 운동 A와 B를 번갈아 진행합니다. | [en] Three workouts a week, alternating workout A and B. | [vi] 3 buổi mỗi tuần, xen kẽ buổi A và B.
## [ko] 운동 A | [en] Workout A | [vi] Buổi A
squat / 5x5 / 20kg
[ko] 싯업 | [en] Sit-Up | [vi] Gập bụng / 3x8 / bw
```

- Each part starts with a BCP 47 locale tag in brackets, such as `[en]`, `[pt-BR]`, or `[zh-Hant]`.
- The parser uses the current language when a part matches, then the English part, then the first non-empty tagged part. A new language only needs more `| [locale] ...` data in the template; the parser does not change. For built-in templates, a language pack's `templates` overlay is applied first (its name, description, and day titles win when present), and missing fields or days fall back to the tagged `[locale]`/English template text. Custom programs are never overlaid.
- Older untagged custom programs in `Korean | English | Vietnamese` order still work: Korean reads the first part, English the second, Vietnamese the third, and other languages fall back to English, then Korean. Do not use untagged parts for new languages.
- Input grammar tokens stay fixed for every language and are not translated in language packs: `bw`/`bodyweight` (legacy `맨몸`), `kg`/`lb`, `s`/`sec`/`m` (legacy `초`), weekday names in `schedule:` (`mon`, `wed`, `fri`, and so on), and `auto` for the default increment.
- Built-in exercises can be written by stable ID (`squat`, `bench`, `row`, `ohp`, `deadlift`) or by any name or alias from any bundled language pack. Built-in templates use IDs so they parse in every language.
- Custom exercises use the `[en]` part for a stable ID when it exists, otherwise the first non-empty part. Custom and imported IDs keep Unicode letters, digits, and combining marks (NFC normalization, lowercase, other runs become `-`), so names in Japanese, Arabic, or other scripts stay distinct and keep the same ID in every language.
- Dates and month labels on the history screen use the selected locale's CLDR pattern from `DateFormat.getBestDateTimePattern`; there is no per-language date code.

## Remote downloads

Remote language packs are implemented (v1). The picker lists bundled, downloaded, and cached remote-only packs; online search, download, update, and remove are explicit actions with confirmation dialogs and mobile-data warnings. Bundled packs (`ko`, `en`, `vi`) stay authoritative and cannot be replaced by a remote file. Downloaded packs live in the language pack cache `language_packs.db` and work offline like bundled packs. Whole `workout-template/*.txt` files are never downloaded; only the optional data-only `templates` field is read from a pack. See [remote-language-packs.md](remote-language-packs.md) for the full design, validation order, and privacy boundaries.
