# Languages

FreeLift ships with Korean and English. App text is stored in JSON language packs under [`language-pack/`](../language-pack/). A few fixed labels, such as the author name and fallback program titles, stay in code.

```text
language-pack/
├── ko.json   # Korean
└── en.json   # English
```

The files are bundled into the APK as assets. `LanguageRepository` reads every `*.json` file in the asset root and indexes each pack by its `locale`.

## Format

```json
{
  "locale": "en",
  "name": "English",
  "strings": {
    "app_name": "FreeLift",
    "nav": {
      "workout": "Workout"
    }
  }
}
```

| Field | Description |
| --- | --- |
| `locale` | ISO 639-1 two-letter language code. Same as the file name (`ko`, `en`) |
| `name` | Language name shown in the Settings and welcome language lists |
| `strings` | Nested keys and translated text. Nested objects are flattened to dot keys such as `nav.workout` |

## Rules

- Every language pack must have the same keys as the other packs as `strings`. `LanguagePackTest` enforces this and rejects empty values.
- A missing key falls back to Korean (`ko`).
- Use ISO 639-1 codes: `ko` for Korean, not `kr`. `kr` is the code for Kanuri.
- The saved setting `kr` from older versions is migrated to `ko` when the app starts.
- On first launch, the app uses the device language if a matching pack exists. Otherwise it falls back to `ko`.
- Placeholders use braces, for example `{seconds}`, and are replaced by `AppStrings.format`.

## Planned

Downloadable language packs and a pack picker that lists bundled and downloaded packs are ideas listed in [ROADMAP.md](../ROADMAP.md) item 7. They are not implemented.
