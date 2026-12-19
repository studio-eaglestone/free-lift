# Languages

FreeLift ships with Korean (`ko`), English (`en`), and Vietnamese (`vi`). App text is stored in JSON language packs under [`language-pack/`](../language-pack/). A few fixed labels, such as the author name and fallback program titles, stay in code.

```text
language-pack/
├── ko.json   # Korean
├── en.json   # English
└── vi.json   # Vietnamese
```

The files are bundled into the APK as assets. `LanguageRepository` reads every `*.json` file in the asset root and indexes each pack by its `locale`.

## Adding a language

Adding a language needs no Kotlin changes:

1. Copy `en.json` to `<locale>.json`, for example `pt-BR.json` or `ja.json`. The file name must match the `locale` field.
2. Change `locale`, `name`, and `englishName`. Translate the `strings` values and the `exerciseAliases` entries.
3. Optional: add `| [locale] ...` parts to the files in [`workout-template/`](../workout-template/) and update `editor.help` and `editor.sample` in the new pack.
4. Run `./gradlew :app:testDebugUnitTest assembleDebug`. Tests discover every JSON file in `language-pack/` automatically.

Until a template has a part for the new language, the app shows the English part. Until the new pack is added, the language picker does not list the language and the app uses English for that phone language.

## Choosing a language

The language picker follows the pattern used by Android per-app language settings and Google Account language settings:

- On first launch, the app follows the phone language. Locale tags follow BCP 47: an exact tag match wins, then the base language, then the closest pack with the same language, preferring the matching or likely script and region. For example, phone language `pt` selects a `pt-BR` pack, `zh-Hant-TW` selects `zh-Hant`, and `zh-TW` or `zh-HK` selects `zh-Hant` over `zh-Hans`.
- When the phone language has no matching pack, the app uses English (`en`).
- The language row in Settings and the language button on the welcome screen open a searchable picker.
- **Follow system language** is the first option. It clears the saved choice and follows the phone language again. When the phone language is not supported, the app uses English.
- Each language is shown with its native name (`한국어`, `English`, `Tiếng Việt`) and its locale code. The list is sorted by native name. Search matches the native name, the English name (`englishName` field), and the locale code, with or without Vietnamese accents (for example `tieng viet` or `vietnamese`). The same picker works when more languages are added.
- Android 13 and newer have a system per-app language screen for apps that declare Android locales. FreeLift stores its text in its own JSON packs, so it does not appear in that system screen. Its own choice lives in `language_prefs` (`locale` key); when the key is absent, the app follows the system language and updates when the phone language changes.

## Format

```json
{
  "locale": "vi",
  "name": "Tiếng Việt",
  "englishName": "Vietnamese",
  "exerciseAliases": {
    "bench": ["Đẩy ngực", "Bench Press"]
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
| `strings` | Nested keys and translated text. Nested objects are flattened to dot keys such as `nav.workout` |

## Rules

- Every language pack must have the same keys as the other packs as `strings`. `LanguagePackTest` enforces this and rejects empty values.
- A missing key falls back to English (`en`).
- Use ISO 639-1 codes: `ko` for Korean, not `kr`. `kr` is the code for Kanuri.
- The saved setting `kr` from older versions is migrated to `ko` when the app starts.
- Non-Korean packs must not contain Korean text. `LanguagePackTest` checks every pack whose language is not `ko`, including exercise aliases.
- Built-in exercise names and aliases live in language packs, not in Kotlin code. A built-in exercise is recognized by its stable ID (`squat`, `bench`, `row`, `ohp`, `deadlift`) or by its display name and aliases in any bundled language. The lookup merges every pack and compares keys after NFC normalization, lowercase, and single spaces; Vietnamese tone marks are kept.
- IDs take priority over names. If two packs declare the same name for different exercises, packs are checked in sorted locale order and the first match wins; `LanguagePackTest` rejects such conflicts in bundled packs.
- Every `exerciseAliases` entry must be a non-empty array of non-empty strings for a known exercise ID.
- `parseLanguagePack` rejects malformed packs: missing `locale`/`name`/`strings`, blank string values, non-string values, and empty or blank aliases. At runtime the app logs and skips a bad pack. Tests reject duplicate locales and a file name that does not match `locale`.
- Placeholders use braces, for example `{seconds}`, and are replaced by `AppStrings.format`.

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
- The parser uses the current language when a part matches, then the English part, then the first non-empty tagged part. A new language only needs more `| [locale] ...` data in the template; the parser does not change.
- Older untagged custom programs in `Korean | English | Vietnamese` order still work: Korean reads the first part, English the second, Vietnamese the third, and other languages fall back to English, then Korean. Do not use untagged parts for new languages.
- Input grammar tokens stay fixed for every language and are not translated in language packs: `bw`/`bodyweight` (legacy `맨몸`), `kg`/`lb`, `s`/`sec`/`m` (legacy `초`), weekday names in `schedule:` (`mon`, `wed`, `fri`, and so on), and `auto` for the default increment.
- Built-in exercises can be written by stable ID (`squat`, `bench`, `row`, `ohp`, `deadlift`) or by any name or alias from any bundled language pack. Built-in templates use IDs so they parse in every language.
- Custom exercises use the `[en]` part for a stable ID when it exists, otherwise the first non-empty part. Custom and imported IDs keep Unicode letters, digits, and combining marks (NFC normalization, lowercase, other runs become `-`), so names in Japanese, Arabic, or other scripts stay distinct and keep the same ID in every language.
- Dates and month labels on the history screen use the selected locale's CLDR pattern from `DateFormat.getBestDateTimePattern`; there is no per-language date code.

## Planned

Downloadable language packs are listed in [ROADMAP.md](../ROADMAP.md) item 7. They are not implemented. The proposed design is in [remote-language-packs.md](remote-language-packs.md): local-first, opt-in downloads from GitHub, a local SQLite cache, and explicit consent before any network use.
