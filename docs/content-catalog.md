# Content Catalogue

Achievements and extra 5×5 programs are data, not app code. They ship in `content/catalog.json` inside the APK, and the same file on GitHub `main` is the update source.

## File format

- Top-level fields: `schema` (must be `1`), `version` (positive integer, increased with every release), `achievements`, and `programs`.
- Each achievement has `id`, `metric`, `target`, `title`, and `description`. Text maps hold `ko`, `en`, and `vi` values. Each metric is one of `sessions`, `streak_weeks`, `volume_kg`, `big3_total_kg`, `goal_reached`, `reactive_deload`, `planned_deload`, or `stage_rank`. Progress is clamped to the target.
- `big3_total_kg` is the sum of the best successful working-set weights for squat, bench press, and deadlift across history, in kilograms, rounded down.
- Each program has `id`, `level` (`beginner`, `intermediate`, or `advanced`), `progression` (`linear`, `weekly`, or `cycle`), `recommendedWeeks`, `fit`, and `template`. `template` maps `ko`, `en`, and `vi` to text lines that parse with `ProgramTemplateParser`. Non-English templates must keep the same structure as English. Each template is at most 32 KiB, and non-Korean templates must not contain Hangul. No template may contain locale tags.
- IDs must start with a lowercase letter or digit and may contain lowercase letters, digits, `_`, and `-`. Program IDs must not clash with built-in IDs.

## Bundled catalogue

- 20 achievements: `first_workout`, `sessions_10/50/100/300`, `streak_4/12/52`, `volume_1t/10t/100t`, `goal_reached`, `first_reactive_deload`, `first_planned_deload`, `stage_intermediate`, `stage_advanced`, and `big3_200/300/400/500`.
- 5 programs:
  - Beginner: StrongLifts 5×5 (`stronglifts-5x5`), Ice Cream Fitness 5×5 (`icf-5x5`).
  - Intermediate: Texas Method (`texas-method`), Bill Starr 5×5 (`bill-starr-5x5`).
  - Advanced: Bill Starr Advanced 5×5 (`bill-starr-advanced-5x5`).

## Update flow

1. After onboarding, the app checks the fixed GitHub raw URL once every 6 hours, only on a validated, unmetered connection. It sends no user data.
2. If the remote file has a higher `version` and differs from the declined version, the app validates it and shows a dialog with the achievement count, program count, and size.
3. Nothing is downloaded until the user taps **Download**. The app then installs the already-validated catalogue atomically in `content_prefs` and refreshes achievements and program lists.
4. **Later** suppresses that version until a newer version appears. If an installed update becomes invalid on load, the app falls back to the bundled catalogue.
5. **Reset app data** clears the installed update, last check time, and declined version.

A bad remote file is rejected and never replaces a valid catalogue. Failed checks are logged only and never show an error dialog.
