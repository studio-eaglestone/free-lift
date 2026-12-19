# Languages

FreeLift ships with Korean (`ko`), English (`en`), and Vietnamese (`vi`). App text is stored in JSON language packs under [`language-pack/`](../language-pack/). A few fixed labels, such as the author name and fallback program titles, stay in code.

```text
language-pack/
├── ko.json   # Korean
├── en.json   # English
└── vi.json   # Vietnamese
```

The files are bundled into the APK as assets. `LanguageRepository` reads every `*.json` file in the asset root and indexes each pack by its `locale`.

## Choosing a language

The language picker follows the pattern used by Android per-app language settings and Google Account language settings:

- On first launch, the app follows the phone language when a matching pack exists. Otherwise it uses Korean.
- The language row in Settings and the language button on the welcome screen open a searchable picker.
- **Follow system language** is the first option. It clears the saved choice and follows the phone language again. When the phone language is not supported, the app uses Korean.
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
| `locale` | ISO 639-1 two-letter language code. Same as the file name (`ko`, `en`, `vi`) |
| `name` | Native language name shown in the picker |
| `englishName` | English language name used for search (`Korean`, `English`, `Vietnamese`) |
| `exerciseAliases` | Optional map of built-in exercise ID to extra names (`exerciseAliases.<id>` arrays). Display names stay in `strings.exercise.<id>` |
| `strings` | Nested keys and translated text. Nested objects are flattened to dot keys such as `nav.workout` |

## Rules

- Every language pack must have the same keys as the other packs as `strings`. `LanguagePackTest` enforces this and rejects empty values.
- A missing key falls back to Korean (`ko`).
- Use ISO 639-1 codes: `ko` for Korean, not `kr`. `kr` is the code for Kanuri.
- The saved setting `kr` from older versions is migrated to `ko` when the app starts.
- Non-Korean packs must not contain Korean text. `LanguagePackTest` checks English and Vietnamese, including exercise aliases.
- Built-in exercise names and aliases live in language packs, not in Kotlin code. A built-in exercise is recognized by its stable ID (`squat`, `bench`, `row`, `ohp`, `deadlift`) or by its display name and aliases in any bundled language. The lookup merges every pack and compares keys after NFC normalization, lowercase, and single spaces; Vietnamese tone marks are kept.
- IDs take priority over names. If two packs declare the same name for different exercises, packs are checked in sorted locale order and the first match wins; `LanguagePackTest` rejects such conflicts in bundled packs.
- Every `exerciseAliases` entry must be a non-empty array of non-empty strings for a known exercise ID.
- Placeholders use braces, for example `{seconds}`, and are replaced by `AppStrings.format`.

## Program templates

Built-in program templates use up to three language parts separated by `|`:

```text
name: 기본 5×5 | Base 5×5 | 5×5 cơ bản
description: 주 3회, 운동 A와 B를 번갈아 진행합니다. | Three workouts a week, alternating workout A and B. | 3 buổi mỗi tuần, xen kẽ buổi A và B.
## 운동 A | Workout A | Buổi A
squat / 5x5 / 20kg
싯업 | Sit-Up | Gập bụng / 3x8 / bw
```

- Order is `Korean | English | Vietnamese`. Two parts (`Korean | English`) still work.
- For Vietnamese, a missing third part falls back to English, then Korean. Older two-part custom programs therefore stay readable.
- Built-in exercises can be written by stable ID (`squat`, `bench`, `row`, `ohp`, `deadlift`) or by any name or alias from any bundled language pack. Built-in templates use IDs so they parse in every language.
- Custom exercises use the English part for a stable ID.
- Date and month labels on the history screen use the selected locale (Korean, English, or Vietnamese).

## Planned

Downloadable language packs and a pack picker that lists bundled and downloaded packs are ideas listed in [ROADMAP.md](../ROADMAP.md) item 7. They are not implemented.
