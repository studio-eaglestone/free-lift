# Beginner Roadmap, Clickable Terms, and Text Editor Sharing

Status: **Design proposal** (not implemented)

Status date: 2026-12-21

This note is the implementation plan for two related pieces of work:

1. A beginner-to-advanced **5×5 Strength roadmap** built into the app. A complete
   beginner follows the app's route, understands it in plain language, and receives a
   clear next step when progress stalls.
2. **ProgramEditor and clipboard changes** so advanced users can change their setup in
   text and move that text between users with copy and paste only.

All user-facing text lives in the language packs under
`language-pack/<locale>/<locale>.json`. No user-facing sentence is added to Kotlin
code. Adding a language must stay a translation-only task.

No app code is changed by this document.

## Decisions at a glance

| Area | Decision |
| --- | --- |
| Product identity | **5×5 Strength from first bar to advanced cycle.** The roadmap has three stages: **초보 5×5**, **중급 5×5**, **상급 5×5** (English: Beginner 5×5, Intermediate 5×5, Advanced 5×5). |
| Stage meaning | A stage is the rule set for how weight goes up and when a lighter week comes. It is not a strength grade. The app says this in plain words wherever stages are introduced. |
| v1 stage mapping | **Beginner 5×5** = current beginner preset (no planned deload). **Intermediate 5×5** = current 5×5 + planned deload preset. **Advanced 5×5** = current wave preset (planned deload + cycle start reset + cycle increase). A custom rule set shows as **Custom** (사용자 설정). |
| Stage honesty limit | In v1 all three stages still increase weight every workout. The roadmap copy must not claim that Intermediate raises weight weekly. The text describes what each stage really does in v1 and names the later upgrade (weekly increase) as a future plan. See "Stage content" below. |
| Onboarding | After onboarding, every user starts on **Beginner 5×5**. The result step shows the route and a link to the full roadmap before **Start with these weights**. Skipping onboarding also uses Beginner 5×5. |
| Workout tab | Before a workout, one compact **roadmap card** under the week strip shows the current stage, the next goal of that stage, and a link to the roadmap. It is hidden while a workout is active, matching the existing workout UX rule that the active screen stays focused. |
| Clickable terms | Any user-facing sentence can mark a term as `{term_<id>}`. The renderer draws it as a primary-colored underlined link. Tapping it opens a scrollable term dialog with a short definition and a longer body. All term text lives in `strings.glossary.<id>`. |
| Stall signal | Pure logic reads workout history. An exercise is stalled when its current working weight repeats in 3 or more consecutive non-deload sessions and at least one of those sessions failed. The roadmap card shows one inline hint and opens a next-stage dialog. There is no separate dismiss state and no new network or account. |
| Stage change | A stage change applies only the rule bundle through the existing `withPreset` path. Workout history, current weights, progress, goals, increments, and custom programs stay unchanged. The change is blocked during an active workout. After the change, a snackbar offers **Undo**. |
| Badges | Add history-derived badges **First deload** and **First new cycle**, plus stage-reached badges **Intermediate 5×5** and **Advanced 5×5**. The reached stage is stored in `AppData` so a badge stays earned after the user goes back to an earlier stage. |
| Editor copy | Program detail and editor get **Copy text**, **Paste**, and **Copy portable text**. Copy puts plain text on the clipboard. Paste fills the editor text after confirmation and validates it. Clipboard is read or written only on an explicit tap. |
| Paste-new entry | The program browse screen gets **Add from text**. It opens the editor with clipboard text, shows the existing error list and a rules preview, and never activates a program automatically. |
| Text rules block | Optional header lines before the first day: `format`, `unit`, `increase`, `failure`, `deload`, `cycle`. Saving a valid rules block applies its rules to the training style after the preview. Templates without a rules block behave exactly as today. |
| Share scope | Clipboard copy and paste only. No share links, QR codes, accounts, cloud sync, or analytics. |
| New persistence | One new `AppData` field: `highestStage`. It is written to the existing app-data JSON and backup codec with a default so old data and backups load unchanged. No database migration is needed. |

## Research and prior decisions

The research is in `docs/periodization.md` and the earlier review notes in this
repository. The points that drive this plan are:

- A beginner can add weight every workout. An intermediate lifter usually adds weight
  weekly (Madcow 5×5, Texas Method), and an advanced lifter adds weight per cycle or
  month with planned deloads (for example, 5/3/1). The stage is defined by progression
  speed, not by an absolute weight.
- A deload week is a lighter training week, not a rest week. The app already uses
  "deload" and explains it in plain language.
- "Wave 5×5" is not a single official program name. Bill Starr and Madcow 5×5 use
  heavy, light, and medium days with wave loading. The app's current wave preset is an
  app-defined combination (planned deload plus cycle start reset). Labeling the stages
  as Beginner, Intermediate, and Advanced removes the program-name conflict. The help
  dialog must still say that the app's Advanced 5×5 is an app combination.
- The existing planned-deload logic covers a lighter week at 90% weight and 3 sets, a
  cycle start reset, and a cycle increase. The existing failure logic covers repeat,
  stop after three failures and drop 10%, or increase anyway.
- Existing custom program text already supports names, descriptions, schedules, days,
  exercises, sets by reps, bodyweight and timed fields, increments, rest, and built-in
  exercise IDs across languages. The editor already shows line-numbered errors and
  **Save** / **Save and start**.

## Current code map

| Area | File and symbols | Current behavior |
| --- | --- | --- |
| Stages | `data/SettingsStore.kt`: `TrainingPreset`, `UserSettings`, `trainingPreset()`, `withPreset()` | Three presets plus `CUSTOM`. `BEGINNER_5X5`, `DELOAD_8_1`, `WAVE_5X5`. UI labels are `periodization.preset_*`. |
| Onboarding | `ui/OnboardingScreen.kt`: `STEP_EXPERIENCE`, `STEP_RESULT`, `createProfile()`, `showResult()`; `ui/FreeLiftViewModel.kt`: `completeOnboarding()`, `skipOnboarding()` | Experience sets starting weights only. Result step shows exercise weights and **Start with these weights**. No stage copy. |
| Training style UI | `ui/PeriodizationUi.kt`: `PeriodizationProgramSection`, `trainingRuleLines`, `presetLabel`; strings `periodization.style_*`, `periodization.style_help_*`, `periodization.glossary_*` | Preset chips, rule summary, details, and a help dialog with plain language and a small glossary. |
| Workout tab | `ui/WorkoutScreen.kt`: pre-start column (`WeekStrip`, `CycleCard`, `PeriodizationCard`, next workout, preview cards); `ui/CycleUi.kt`: `WeekStrip`, `CycleCard`; `ui/WorkoutPeriodizationCard.kt`: `PeriodizationCard` | Week strip, starter cycle card (default program, deload off), deload strip (deload on), then the workout. |
| Inline links | `ui/WorkoutPeriodizationCard.kt`: `linkedDeloadTitle`, `LinkAnnotation.Clickable`; `settings.periodization_intro_*` dialog | One hardcoded deload word link in the strip title. |
| Achievements | `core/HistoryStats.kt`: `achievements(data, now)`; `ui/HistoryScreen.kt`: `BadgesCard`; `MainActivity.kt`: `newlyUnlockedAchievements`; `ui/WorkoutScreen.kt`: summary badge count | Ten badges derived from sessions, streak, volume, and goals. |
| Workout data | `core/WorkoutState.kt`: `AppData`, `ExerciseProgress(consecutiveFailures)`, `SessionEntry(weightKg, failed, deloaded, nextWeightKg)`, `WorkoutSession(recoveryWeek)`; `core/WorkoutEngine.kt`: `advance()` | Failure streak and history are already stored. A planned deload session is marked `recoveryWeek`. |
| Backup | `core/AppDataCodec.kt`: app-data JSON; `data/BackupSettingsCodec.kt`: settings JSON | App data and settings are saved and restored. Optional fields use defaults. |
| Template parser | `core/ProgramTemplate.kt`: `ProgramTemplateParser.parse`, `parseBuiltIn`, `TemplateError`, `BUILT_IN_TEMPLATE_IDS` | Header keys `name`, `description`, `schedule`; days with `##`; exercise lines. No rules block, no format version, no default unit. |
| Editor | `ui/ProgramsScreen.kt`: `MODE_BROWSE`, `MODE_DETAIL`, `MODE_EDITOR`, `ProgramEditor`, `openEditor`, save handlers; `ui/FreeLiftViewModel.kt`: `saveCustomProgram`, `activateProgram`, `templateText` | Name field, monospace text field, help dialog, errors, save, save and start. Custom program text is stored raw. No clipboard actions. |
| Script import | `core/ProgramScriptImport.kt` | Converts a simple `Squat / 5x5 / 67.5kg` script into a FreeLift template. Keep unchanged. |
| Language packs | `i18n/LanguagePack.kt`: flatten `strings` to dot keys, `AppStrings.get`, `format`; `i18n/RemoteLanguagePack.kt`: `PLACEHOLDER = Regex("\\{([A-Za-z0-9_]+)\\}")`; `LanguagePackTest` | Bundled packs must have equal keys and non-empty values. Remote packs must match English placeholder sets. Missing keys fall back to English. |

## 1. Roadmap model

### 1.1 Stage enum and mapping

Add a pure Kotlin enum in `core` (for example `core/Roadmap.kt`):

```kotlin
enum class RoadmapStage(val rank: Int) {
    BEGINNER(1),
    INTERMEDIATE(2),
    ADVANCED(3),
    CUSTOM(0),
}
```

Derive the current stage from settings:

| `UserSettings.trainingPreset()` | `RoadmapStage` | UI label key |
| --- | --- | --- |
| `BEGINNER_5X5` | `BEGINNER` | `roadmap.stage_beginner` |
| `DELOAD_8_1` | `INTERMEDIATE` | `roadmap.stage_intermediate` |
| `WAVE_5X5` | `ADVANCED` | `roadmap.stage_advanced` |
| `CUSTOM` | `CUSTOM` | `periodization.preset_custom` |

`CUSTOM` means the user changed one rule by hand. The roadmap card shows the custom
label and still links to the roadmap. A custom user can return to a stage at any time.

### 1.2 Stage content (v1)

The stage pages use text only. Each stage card has these parts, all from language
pack keys:

1. **Name** (`roadmap.stage_*`).
2. **For whom** (`roadmap.<stage>_who`): a one-line description of the lifter it fits.
3. **How it works** (`roadmap.<stage>_how`): a plain-language rule summary using the
   current rule values where useful (`{increase}`, `{count}`, `{percent}`,
   `{training}`, `{deload}`, `{load}`, `{sets}`).
4. **Next goal** (`roadmap.<stage>_goal`): what the user is working toward in this
   stage. This same string is used on the Workout tab card.
5. **When to move up** (`roadmap.<stage>_next`): the plain-language stall rule. For
   Advanced, `roadmap.advanced_next` says to keep the cycle going and check recovery,
   sleep, and technique instead of pushing to a fourth stage.
6. **Link to terms**: stage names and rule words are term markers.

English source copy (all keys are translated in the packs):

| Stage | For whom | How it works (v1 truth) | Next goal | When to move up |
| --- | --- | --- | --- | --- |
| Beginner 5×5 | Someone new to barbell training, or returning after a long break. | Train A/B three times a week. Add {increase} after each successful workout. If a set fails, repeat the same weight. After {count} failures in a row, that exercise drops {percent}%. | Finish 12 weeks without a long break and keep adding weight. | When an exercise stays at the same weight for 3 or more workouts and you have failed at that weight, a planned deload week is the next step. |
| Intermediate 5×5 | Someone who adds weight every workout but wants a planned lighter week and a new cycle. | Same 5×5 progression, plus a planned deload. Train {training} weeks, then {deload} week at {load}% weight and {sets} sets. After the deload, the next cycle starts. | Finish a training cycle, complete the first planned deload, and start the next cycle cleanly. | When stalling repeats across cycles even with planned deloads. In this version Advanced 5×5 adds a cycle start weight and a cycle increase. A weekly-increase program is planned for a later version. |
| Advanced 5×5 | Someone who wants each cycle to build and reset in a wave. | Planned deload plus a wave reset. Train {training} weeks, deload for {deload} week at {load}% weight and {sets} sets, then start the next cycle at the cycle start weight plus {increase}. | Complete one full wave and start the next wave with a higher base weight. | No fourth stage in this version. If progress stalls, check sleep, food, rest, and technique, and keep running full cycles. |

The Intermediate and Advanced cards include one extra line, `roadmap.v1_note`:
"This version changes the deload and cycle rules. A weekly-increase program is planned
for a later version." This avoids a false claim that Intermediate already adds weight
weekly. Remove that line when weekly progression is implemented.

The app does not have a fixed strength number (kg or lb) for any stage. Say this once in
the roadmap intro (`roadmap.intro`):

"Stages are not strength grades. They describe how weight goes up and when a lighter
week comes."

### 1.3 Roadmap detail screen

A full-screen scrollable dialog (`RoadmapDialog`) is opened from the Workout roadmap
card and from the Programs roadmap card. It works from both tabs and has a state that
survives configuration changes. No new navigation framework is needed; use the existing
dialog pattern or a full-screen `Dialog`.

Layout top to bottom:

```text
Close (X)                     5×5 Strength roadmap

[intro paragraph]
[Current stage line: "You are here: Beginner 5×5 · 5th week"]

● Beginner 5×5                        You are here
  For whom ...
  How it works ...
  Next goal ...
  When to move up ...
  [Start this stage]              (hidden for the current stage)

○ Intermediate 5×5
  ... same parts ...

○ Advanced 5×5
  ... same parts ...
```

Behavior:

- The current stage card has a primary outline and the `roadmap.current_stage` label.
- Non-current stage cards show **Start this stage** (`roadmap.start_stage`). It is
  disabled while a workout is active, with `programs.locked_active_workout` shown.
- Tapping **Start this stage** opens a confirmation dialog (section 3.3).
- Terms inside every paragraph are clickable and open the term dialog (section 2).
- The dialog is text-first. No illustrations are needed. Long text scrolls; title bar
  stays reachable.

### 1.4 Where the roadmap appears

| Location | Component | Content |
| --- | --- | --- |
| Onboarding result | `OnboardingStageCard` inside `STEP_RESULT` | Route name (`onboarding.stage_route`: "Your route: Beginner 5×5"), one-line rule (`roadmap.beginner_how`), two text buttons: **What is Beginner 5×5?** (term/stage dialog) and **See full roadmap**. |
| Workout tab, before a workout | `RoadmapCard` under `WeekStrip` | Current stage, next goal, one inline stall hint when present, and **Roadmap ›** link. |
| Programs tab top | `RoadmapCard` (wide variant) above **Current program** | Current stage, three small stage names with the current one highlighted, and **Roadmap ›**. |
| Programs › Training style | Existing `PeriodizationProgramSection` | Preset chip labels use stage names. The help dialog becomes the same plain-language text as the stage cards plus terms. |

`RoadmapCard` does not duplicate the existing `CycleCard` or `PeriodizationCard`
countdown, and it does not show full rules. It is shown only when
`data.activeWorkout == null`.

## 2. Clickable terms (glossary)

### 2.1 Language pack shape

Add glossary entries under `strings.glossary.<id>`:

```json
"glossary": {
  "deload": {
    "term": "디로드 (Deload)",
    "short": "무게와 세트를 줄이는 가벼운 훈련 주예요. 쉬는 주가 아니에요.",
    "body": "보통 8주 훈련 후 1주 동안 합니다. 무게는 평소의 90%, 세트는 3개로 줄여요. 끝나면 원래 무게로 돌아가요."
  },
  "cycle": {
    "term": "주기",
    "short": "디로드가 끝난 뒤 새로 시작하는 훈련 묶음이에요.",
    "body": "..."
  }
}
```

Required keys per glossary id: `term`, `short`, `body`. Optional: `related` (a
comma-separated list of glossary ids, rendered as links in the dialog).

Initial v1 ids:

| id | English term | Used by |
| --- | --- | --- |
| `5x5` | 5×5 | roadmap intro, style help, editor help |
| `set` | Set | style help, roadmap |
| `rep` | Rep | style help, roadmap |
| `increase` | Increase | stage rules |
| `deload` | Deload | stage rules, strip |
| `planned_deload` | Planned deload | stage rules |
| `cycle` | Cycle | stage rules, roadmap |
| `cycle_start` | Cycle start weight | Advanced rules |
| `wave` | Wave | Advanced rules, style help |
| `stall` | Stall | stall hint |
| `ramp` | Ramp sets (future syntax) | editor help |
| `top_set` | Top set (future syntax) | editor help |

`ramp` and `top_set` may be added when the future syntax lands; keep the list in sync
with the syntax that ships.

### 2.2 Term markers in sentences

Inside any `strings` value, write `{term_<id>}` where the term should link:

```json
"roadmap_beginner_how": "운동마다 성공하면 +{increase}. 실패하면 같은 무게로 다시 하고, {count}번 연속 실패하면 그 종목만 {percent}% 줄여요."
```

- The marker is matched by the existing remote placeholder regex
  `\{([A-Za-z0-9_]+)\}`. Remote language packs must use the same marker set as English,
  so a new language cannot silently drop a term link.
- At render time the marker is replaced with `glossary.<id>.term`. The renderer does
  not use raw text from Kotlin.
- Use markers only for glossary words, not for formatting or variables. Variables keep
  the existing `{increase}` style and are filled by `AppStrings.format` first.
- Test rule: for every `{term_<id>}` found in any bundled pack, English must have
  `glossary.<id>.term`, `glossary.<id>.short`, and `glossary.<id>.body`, all non-blank.

### 2.3 Rendering and interaction

Add a `ui/GlossaryText.kt` with:

- `GlossaryText(text, strings, onTermClick, ...)`: parses the already-formatted text,
  builds an `AnnotatedString`, and applies `LinkAnnotation.Clickable` with the primary
  color, semibold weight, and underline. Reuse the style from `linkedDeloadTitle` in
  `WorkoutPeriodizationCard.kt`. One text can contain several links.
- `GlossaryDialog(termId, strings, onDismiss, onRelatedClick)`: shows `term` as the
  title, `short` as the first paragraph, `body` as the second, optional related terms
  as links, and one **Got it** button. It scrolls when the text is long. This matches
  the existing style help dialog style.
- Touch target: the link itself is text-sized, so add at least 8 dp vertical spacing
  around paragraph lines that contain links, and keep full-width rows tappable where a
  term is the only action. Do not use links for the only path to critical actions; every
  link also has a button or card path to the same place.
- TalkBack: the link is announced as a link. The dialog opens with the term title.
- Back closes the dialog and returns to the same scroll position.
- Replace the custom `linkedDeloadTitle` call with `GlossaryText` where practical. The
  existing deload intro dialog (`settings.periodization_intro_*`) keeps its calculated
  current numbers; term dialogs show general definitions.

### 2.4 Language pack rule for new languages

`docs/languages.md` already defines adding a language as a JSON translation plus
templates. This plan keeps that rule:

- Add new keys to `en`, `ko`, and `vi` together. `LanguagePackTest` enforces equal key
  sets, non-empty values, and placeholder parity for remote packs.
- Never hardcode labels, inline link positions, or glossary definitions in Kotlin.
  Kotlin knows only stable ids (`deload`, `cycle`, ...) and key names.
- Adding a term to a new sentence means adding `{term_<id>}` to the sentence and the
  `glossary.<id>.*` keys to the pack. No UI code change is needed.

## 3. Beginner guidance features

### 3.1 Onboarding stage recommendation

Change `OnboardingScreen`:

- Keep the four questions and starting-weight math unchanged.
- In `STEP_RESULT`, above the weight list, add `OnboardingStageCard`:
  - Title: `onboarding.stage_route` with `{stage}` = `roadmap.stage_beginner`.
  - Body: `roadmap.beginner_how` with the same values as the roadmap.
  - Text link: `onboarding.stage_learn_more` opens the Beginner glossary/roadmap
    explanation; `onboarding.stage_roadmap` opens `RoadmapDialog`.
  - The goal is clear: every user, including a complete beginner, starts on
    Beginner 5×5.
- The experience answer still changes starting weights. It does not change the starting
  stage in v1. Add one muted line for `Experience.REGULAR`:
  `onboarding.stage_regular_hint`: "Already training regularly? You can switch stage
  later in Programs › Roadmap." with a link to the roadmap.
- In `FreeLiftViewModel.completeOnboarding`, explicitly apply
  `settings.withPreset(TrainingPreset.BEGINNER_5X5)` and save settings so the first
  session is always the beginner rule set, even if settings came from an older install
  or backup. Keep `activeProgramId = DEFAULT_PROGRAM_ID`, progress, and cycle creation
  as they are.
- `skipOnboarding` also applies the beginner preset and saves it, so a skipped
  onboarding matches the normal path.
- Skip for existing users: `onboardingDone == true` must not reset their stage.
  This only runs while onboarding is not yet done.

### 3.2 Workout tab roadmap card

Add `ui/RoadmapCard.kt` and render it in `WorkoutScreen.kt` inside the pre-start column
right after `WeekStrip`, before `CycleCard` and `PeriodizationCard`.

Fields:

| Line | Source | Notes |
| --- | --- | --- |
| Header left | `roadmap.card_title` ("5×5 roadmap") small label | Muted. |
| Header right | `roadmap.card_stage` with `{stage}` | Primary color. Current stage label. |
| Goal line | Stage next-goal key | Body text. Uses `GlossaryText` so stage names and terms link. |
| Stall hint | `roadmap.stall_hint` when detected | One line, primary/error-tinted text, tappable; hidden otherwise. |
| Action | `roadmap.open` ("Roadmap ›") | Opens `RoadmapDialog`. Full card also opens it, except when the stall hint is tapped. |

Rules:

- Show only when `active == null` (before a workout). Do not show during an active
  workout, rest, or the summary.
- For `RoadmapStage.CUSTOM`: header shows `periodization.preset_custom`, goal line
  shows `roadmap.custom_goal` ("You changed a rule by hand. Open the roadmap to see the
  stages again."), no stall hint.
- Works for all programs. The stage rules are app-wide; the card does not claim the
  current program is a 5×5 program.
- Keep the existing `CycleCard`/`PeriodizationCard` beneath it. The roadmap card adds
  stage and next goal, not cycle counts.

### 3.3 Stall detection and next-stage proposal

Add pure logic and tests in `core/Roadmap.kt` (or `RoadmapAdvisor.kt`).

Data inputs: `AppData.history` (newest first), `AppData.progress`, the active
`WorkoutProgram`, `UserSettings`, `now`.

Definition for one weighted exercise:

1. Consider only sessions where `recoveryWeek == false`.
2. Consider only entries for a weighted exercise (`WEIGHT_REPS`) that belongs to the
   current active program.
3. Take the exercise's current working weight (`data.weightFor(exercise)` for the
   active program's exercise id, normalized to the current unit when comparing —
   weights in history are stored in kg).
4. Walk the newest sessions backwards. Count consecutive entries whose `weightKg`
   equals the current working weight (within 0.001 kg). Stop at the first entry with a
   different weight.
5. A **stall** is true when that count is 3 or more, and at least one of those counted
   entries has `failed == true`.

Stage proposal:

| Current stage | Stall found | Proposal |
| --- | --- | --- |
| `BEGINNER` | yes | Suggest `INTERMEDIATE`. Dialog explains the planned deload week and that records stay. |
| `INTERMEDIATE` | yes | Suggest `ADVANCED`. Dialog explains the cycle start reset and cycle increase, and the weekly-increase note. |
| `ADVANCED` | yes | No stage change. Dialog gives `roadmap.advanced_stall_title` / `roadmap.advanced_stall_body` advice: keep full cycles, check sleep/food/rest/technique. |
| `CUSTOM` | any | No stall hint. |

- Only show the hint for the first stalled exercise in program day order, and mention
  its display name: `roadmap.stall_hint` with `{exercise}`. Example: "Squat stalled:
  same weight for 3 workouts. See the next step ›".
- No new dismiss state is stored. The hint is data-driven and goes away when the
  exercise's weight changes or a deload resets the block. A user who ignores it sees the
  same useful status, not a popup.
- Tapping the hint or opening the road map's locked next stage opens
  `StageChangeDialog`:

```text
Move to Intermediate 5×5?
You are here: Beginner 5×5
[What changes] [What stays the same]
- Rules: planned deload 8 weeks + 1 week, 90% weight, 3 sets
- Records, current weights, goals, increments: stay the same
- You can move back at any time
[Keep current stage]   [Move to Intermediate 5×5]
```

- **What changes** is built from the target preset's rules using the existing
  `trainingRuleLines` phrasing, not a second hand-written list.
- **Move** calls `applyTrainingPreset(target)` and shows a confirmation snackbar with
  **Undo** (`roadmap.undo_stage_change`, action `common.undo` or `roadmap.undo`).
  Undo restores the previous `UserSettings` style fields. `highestStage` and badges are
  not reduced on undo.
- Blocked while `data.activeWorkout` has completed sets or failed marks, with the
  existing `programs.locked_active_workout` text.
- Preserve everything else: `AppData.progress`, `history`, `goalWeightsKg`,
  `incrementOverridesKg`, `customPrograms`, active program id, schedule, and
  `deloadBlock`.

### 3.4 Stage change and settings behavior

`applyTrainingPreset` already writes the preset through `settingsStore.save` and
`update(reconciled(data))`. Extend it:

```kotlin
fun applyTrainingPreset(preset: TrainingPreset) {
    if (preset == TrainingPreset.CUSTOM) return
    val updated = settings.withPreset(preset)
    settingsStore.save(updated)
    settings = updated
    val stage = preset.toRoadmapStage()
    val newHighest = maxOf(data.highestStage.rank, stage.rank)
    update(reconciled(data.copy(highestStage = RoadmapStage.fromRank(newHighest))))
}
```

- Changing one rule in the detailed style controls (`setTrainingWeeks`, failure mode,
  cycle mode, etc.) already turns the derived preset into `CUSTOM`. That behavior
  stays.
- The Training style card chips are relabeled to stage names via language pack keys:
  `periodization.preset_beginner` = Beginner 5×5, `periodization.preset_deload` =
  Intermediate 5×5, `periodization.preset_wave` = Advanced 5×5. The style description
  and help dialog are updated to match the roadmap copy. Internal enum names and
  stored settings keys do not change.
- Programs roadmap card at top of the active program screen opens the same
  `RoadmapDialog`.

### 3.5 Badges and celebration

Extend `HistoryStats.achievements` with these ids (keep existing order and add the new
ones after the existing group, or group them before the volume badges consistently):

| id | Title / description keys | Unlocked when |
| --- | --- | --- |
| `first_deload` | `history.badge_first_deload_title/desc` | History has at least one session with `recoveryWeek == true`. |
| `first_new_cycle` | `history.badge_first_new_cycle_title/desc` | History has a normal (non-recovery) session older than at least one recovery-week session. This means the user finished a deload and trained in the next cycle. |
| `stage_intermediate` | `history.badge_stage_intermediate_title/desc` | `data.highestStage.rank >= RoadmapStage.INTERMEDIATE.rank`. |
| `stage_advanced` | `history.badge_stage_advanced_title/desc` | `data.highestStage.rank >= RoadmapStage.ADVANCED.rank`. |

- The IDs are stable ASCII identifiers.
- Achievements are derived live for display; `seenAchievements` continues to control the
  "new badge" summary and existing celebration behavior.
- `highestStage` is set in `applyTrainingPreset` (and in onboarding to `BEGINNER`). It
  never goes down when the user moves back or undoes a change. That keeps earned stage
  badges.
- Stage-up feedback: after a successful stage change, show a brief snackbar
  (`roadmap.stage_changed` with `{stage}`). Badge unlock is reported in the next workout
  summary through the existing `newlyUnlockedAchievements` flow. Do not add confetti to
  the settings action; keep the existing confetti rule for workout completion.
- Existing badge UI in `HistoryScreen` renders the new items with no layout change;
  long titles wrap or ellipsize per the existing badge cell rules.

### 3.6 Safety and reversibility checklist

- Stage change touches only `UserSettings` rule fields and `AppData.highestStage`.
- History, weights, goals, increments, active program, schedule, equipment, and custom
  programs are unchanged.
- Blocked during an active workout with recorded sets or failures.
- Confirmation states what changes and what stays.
- Snackbar Undo restores previous rules.
- Moving back to Beginner/Intermediate is always possible from the roadmap or the
  style chips.
- Backups: `highestStage` is written in app-data JSON. Decoding missing or unknown values
  falls back to `BEGINNER`. No SQLite schema change.
- No network, no account, no analytics.

## 4. ProgramEditor and clipboard changes

### 4.1 Scope and language

These changes are for all users, not only advanced users. The editor remains a text
field with a name field, help, errors, **Save**, and **Save and start**. Syntax tokens
are fixed English identifiers in every language (`kg`, `lb`, `bw`, `mon`, `increase`,
`deload`, ...). Only labels, help text, previews, errors, and confirmations are in language
packs. Program text is user content and is never translated or modified by a language
change.

### 4.2 Clipboard copy and paste

Use Android clipboard through Compose's `LocalClipboardManager` (or
`ClipboardManager` with `ClipData.newPlainText`). Only read or write in response to a
tap. Never read the clipboard on screen open.

Copy sources:

| Where | Button | Text copied |
| --- | --- | --- |
| Program detail (built-in and custom) | `programs.copy_text` | Built-in: current language's template text from `viewModel.templateText(id, locale)`. Custom: stored raw text. |
| Program detail | `programs.copy_portable` | Portable version (section 4.3). |
| Editor top bar | `editor.copy` | Current editor body text. |

- After copy, show a snackbar (`editor.copied` / `programs.copy_done`). The message
  notes that start weights are in the text and can be shared. The copy does not include
  history, profile, goals, or settings.
- Android 13+ shows its own clipboard preview; the app snackbar still runs.

Paste sources:

| Where | Button | Behavior |
| --- | --- | --- |
| Editor top bar | `editor.paste` | Read clipboard as plain text. If blank, show `editor.clipboard_empty`. If the field has text, show a confirmation to replace it. On confirm, replace the body, clear errors, and run validation/preview. |
| Program browse screen | `programs.paste_new` | Read clipboard. If blank, show `editor.clipboard_empty` and stay. If larger than the size limit, show `editor.too_large`. Otherwise open the editor with the pasted text as body and the `name:` line prefilled in the name field when present. Do not save or activate automatically. |

- Normalize `\uFEFF` BOM at the start and CRLF to LF when pasting. Keep the text
  otherwise unchanged.
- Size and line limits: 32 KiB (32,768 UTF-8 bytes) and 400 lines. Both paste and
  editor save enforce the same limit with `editor.too_large`. The limit matches the
  built-in template cap and prevents accidental giant pastes.
- If the pasted text is a simple script that `ProgramScriptImport` understands, keep
  the existing import behavior on save. No new auto-detection UI.

### 4.3 Portable copy

Portable text makes cross-language sharing work:

- Rewrite each exercise line's first field in the body to the stable built-in ID
  (`squat`, `bench`, `row`, `ohp`, `deadlift`) when the parsed exercise is a built-in
  exercise. Keep the line's sets, reps, weight, increment, rest, and comments.
- Keep custom exercise names as written. They are user content.
- Keep the name, description, schedule, and rules lines. If a custom exercise name is in
  one language, the receiving user still gets that custom exercise; built-in lifts
  connect in every language.
- Keep the template parseable by `ProgramTemplateParser` after rewriting.
- Add a hint line in the editor help: for cross-language sharing, copy portable text.
  The normal `Copy text` stays friendly names for same-language sharing.

### 4.4 Editor UI changes

```text
← Back                 Edit program                 Syntax help

[Program name]

[Copy] [Paste] [Copy portable] [Load example]

┌──────────────────────────────────────────────────────┐
│ format: freelift-1                                   │
│ name: My Wave 5×5                                    │
│ ...                                                  │
└──────────────────────────────────────────────────────┘

Rules in this text
· +2.5 kg each workout
· Repeat weight · −10% after 3 failures in a row
· Train 8 weeks, then 1 week deload · 90% weight · 3 sets
· New cycle: cycle start weight +2.5 kg

[Save]   [Save and start]
```

- Toolbar buttons are ordinary Material `TextButton`s with 48 dp touch targets. Wrap
  them in a `FlowRow` so they fit narrow screens and large fonts.
- The editor text field keeps monospace styling. Disable autocorrect and automatic
  capitalization so tokens such as `kg`, `bw`, `mon`, and `increase` are not changed.
- The rules preview appears only when the parsed text has a rules block and no errors.
  If there is no rules block, show a muted line `editor.no_rules_line`: "No rules lines
  found. Save uses your current training style." This explains precedence without a
  surprise.
- Errors keep the existing line-numbered error card. Rule-line errors use the same card
  and `template.error_line` wrapper.
- **Load example** inserts a localized example from the language pack
  (`editor.example_beginner`, `editor.example_intermediate`, `editor.example_advanced`)
  after replacing confirmation if the body is not empty. The example keys contain full
  templates and are translated per pack.
- The name field and `name:` line conflict rule: if the name field is non-blank, it
  overrides the `name:` line on save (existing `overrideTemplateName`). If the name
  field is blank, keep the `name:` line from the text. A missing name on both returns the
  existing `editor.name_required` error.
- After a successful save, custom program text is stored raw and selected in detail
  view, as today. **Save and start** stays explicit.

### 4.5 Rules block syntax

Extend `ProgramTemplateParser` (new version, backward compatible). New optional header
keys are read only before the first `##` day. Unknown keys and bad values produce
`TemplateError` with the line number.

```text
format: freelift-1
name: My Wave 5×5
description: 8 weeks, then 1 deload week; next cycle starts at cycle start weight +2.5 kg
schedule: mon,wed,fri
unit: kg

# Rules
increase: each_workout +2.5kg
failure: repeat, deload 10% after 3
deload: 8w, 1w, 90% weight, 3 sets
cycle: reset to start +2.5kg

# Days
## Workout A
squat / 5x5 / 67.5kg / +2.5kg / 180s
bench / 5x5 / 62.5kg
row / 5x5 / 52.5kg
```

Grammar decisions:

| Key | Values | Validation | Maps to |
| --- | --- | --- | --- |
| `format` | `freelift-1` only | Missing is allowed (legacy). Any other value: `template.error.format`. | Version gate. Unknown future versions fail with a clear error instead of being misread. |
| `unit` | `kg` or `lb` | `template.error.unit` otherwise. Missing defaults to `kg`, matching today's unitless weight parsing. | Default unit for weight and increment numbers that omit a unit in this text. The app's display unit setting does not change. |
| `increase` | `each_workout +2.5kg` (or `lb`) | Positive amount, 1 to 10 steps of 2.5 kg / 5 lb in the text unit. Error: `template.error.increase`. | `progressionSteps` after converting to the app unit. v1 accepts only `each_workout`. A future `weekly +2.5%` uses a new error until the engine supports it. |
| `failure` | `repeat, deload 10% after 3`; `repeat`; `increase` | Count 1–10, percent 1–50. Error: `template.error.failure`. | `failureDeloadEnabled` / `failureIncreaseEnabled`, and the failure count if a future engine supports a custom count (v1 count must be 3; other values show `template.error.failure`). |
| `deload` | `8w, 1w, 90% weight, 3 sets` | Training 1–24 weeks, deload 1–8 weeks, load 50–100%, sets 1–10. Error: `template.error.deload`. | `periodicDeloadEnabled = true`, `trainingWeeks`, `deloadWeeks`. v1 load is fixed at 90% and sets at the engine's deload set rule; other valid-looking values that the engine cannot apply must return `template.error.deload` rather than being silently ignored. |
| `cycle` | `previous`; `reset to start`; `reset to start +2.5kg` | Increase amount follows the increase validation. Error: `template.error.cycle`. | `cycleWeightMode` (`PREVIOUS` / `CYCLE_START`) and `nextCycleIncreaseEnabled` + `cycleIncreaseSteps`. |

- A rules line inside a day block (after `##`) is treated as an exercise line and fails
  with the normal exercise format error. Document this in help.
- Comments starting with `//` and `#` headings are ignored as today. The `# Rules` and
  `# Days` headings are comments; keys are what matter.
- Add `ProgramRules` to `TemplateParseResult` (or as an optional field on the program)
  plus a parse-only helper for the editor preview. Built-in templates have no rules
  block and keep the current behavior.

### 4.6 How text rules affect the app (v1 precedence)

Full per-program rule precedence would touch every engine and view-model call site. v1
uses an explicit, predictable apply step instead:

1. Parsing returns the program and the optional `ProgramRules`.
2. The editor preview shows the parsed rules and states: "Saving applies these rules to
   your training style."
3. On **Save** or **Save and start** with a valid rules block, apply the parsed rules to
   `UserSettings` through the same config functions as the UI (`setPeriodicDeloadEnabled`,
   `setTrainingWeeks`, `setDeloadWeeks`, `setFailureMode`, `setProgressionSteps`,
   `setCycleWeightMode`, `setNextCycleIncreaseEnabled`, `setCycleIncreaseSteps`), then
   save settings. Normalize unit conversion to the app unit first.
4. The `Training style` card immediately reflects the new values; it will usually show
   **Custom** unless the values match a stage preset exactly.
5. The stored program text is unchanged. Editing the text and saving again applies the
   changed rules. UI changes after that are allowed and are not overwritten until the
   user saves text with a rules block again.
6. Activating a saved custom program with a rules block applies its rules after a
   confirmation (`programs.rules_apply_title/body`: "Apply this program's text rules to
   your training style?"). Built-in programs and custom programs without a rules block
   do not change settings on activation.
7. `ProgramRules` is not added to `WorkoutProgram` engine logic in v1; the existing
   settings-driven engine stays the single source of runtime behavior. This keeps backup
   and engine behavior stable. A future version may store rules per program if needed.

If the rules block contains values equal to the current settings, saving makes no
change. If validation fails, nothing is saved and no settings change.

### 4.7 Help text and language pack keys

Update the localized `editor.help` long text to cover:

- Existing day and exercise syntax.
- The new header keys with one example each.
- Copy, paste, and portable copy.
- The fixed-token rule: keywords stay English in every language; only comments and
  descriptions are translated.
- Example text per stage for **Load example**.

New language pack keys (add to `en`, `ko`, `vi` together; names may be grouped more
before implementation, but keep one key per visible string):

```text
roadmap.title, roadmap.intro, roadmap.current_stage, roadmap.you_are_here,
roadmap.card_title, roadmap.card_stage, roadmap.open, roadmap.custom_goal,
roadmap.stage_beginner, roadmap.stage_intermediate, roadmap.stage_advanced,
roadmap.beginner_who, roadmap.beginner_how, roadmap.beginner_goal, roadmap.beginner_next,
roadmap.intermediate_who, ..., roadmap.advanced_next, roadmap.v1_note,
roadmap.start_stage, roadmap.locked_active_workout, roadmap.undo_stage_change,
roadmap.stage_changed, roadmap.stall_hint, roadmap.stall_title, roadmap.stall_body,
roadmap.stall_action, roadmap.advanced_stall_title, roadmap.advanced_stall_body,
roadmap.move_title, roadmap.move_changes, roadmap.move_stays,
roadmap.keep_current, roadmap.move_confirm,
onboarding.stage_route, onboarding.stage_learn_more, onboarding.stage_roadmap,
onboarding.stage_regular_hint,
glossary.<id>.term, glossary.<id>.short, glossary.<id>.body, glossary.related, glossary.close,
history.badge_first_deload_title/desc, history.badge_first_new_cycle_title/desc,
history.badge_stage_intermediate_title/desc, history.badge_stage_advanced_title/desc,
programs.copy_text, programs.copy_portable, programs.copy_done, programs.paste_new,
programs.rules_apply_title, programs.rules_apply_body,
editor.copy, editor.paste, editor.copied, editor.pasted, editor.paste_confirm_title,
editor.paste_confirm_body, editor.paste_replace, editor.paste_cancel,
editor.clipboard_empty, editor.too_large, editor.load_example, editor.example_replace,
editor.rules_preview_title, editor.no_rules_line, editor.rules_apply_note,
editor.example_beginner, editor.example_intermediate, editor.example_advanced,
template.error.format, template.error.unit, template.error.increase,
template.error.failure, template.error.deload, template.error.cycle
```

Existing keys to update: `periodization.preset_deload` (Intermediate 5×5),
`periodization.preset_wave` (Advanced 5×5), `periodization.style_description`,
`periodization.style_help_*`, `periodization.glossary_*` (fold into `glossary.*` or keep
the old keys as aliases during migration), `editor.help`, and the `editor.*` strings
that mention syntax.

All placeholders must match English exactly in every pack (`{stage}`, `{increase}`,
`{count}`, `{percent}`, `{training}`, `{deload}`, `{load}`, `{sets}`, `{exercise}`,
`{term_*}`).

## 5. Tests

### JVM unit tests

| File | Coverage |
| --- | --- |
| `core/RoadmapTest.kt` (new) | Preset-to-stage mapping; custom stage; stall detection: fewer than 3 repeats, 3 repeats with no failure, 3 repeats with one failure, deload sessions ignored, weight change resets the count, per-exercise selection in day order; beginner→intermediate and intermediate→advanced proposals; advanced has no next stage; stage change keeps settings mapping. |
| `core/WorkoutStateCodec` / `AppDataCodecTest` | `highestStage` round trip, missing field defaults to `BEGINNER`, invalid value defaults, old backup loads. |
| `core/HistoryStatsTest` | `first_deload`, `first_new_cycle`, `stage_intermediate`, `stage_advanced` unlock conditions and stability after highest stage is reached. |
| `core/ProgramTemplateTest` / `ProgramScriptImportTest` | Existing templates still parse; rules block parses each key; invalid values produce the right `TemplateError` line; format version gate; unit default for unitless values; rules after a day line fail; copy-portable rewrite parses again. |
| `data/BackupSettingsCodecTest` | Applying parsed rules maps to the same `UserSettings` fields as the existing setters and round-trips through backup. |
| `i18n/LanguagePackTest` | Equal key sets, non-empty values, placeholder parity, every `{term_<id>}` has glossary keys in English and in each bundled pack, no Hangul in non-Korean packs. |
| `core/ReleaseNotesTest` | Existing release-note validation stays green. |

Clipboard itself is an Android UI concern; test the pure copy/portable text functions
and manually verify the buttons on the emulator.

### Emulator checks (required after implementation)

1. Fresh install → onboarding → result shows the Beginner 5×5 route → **What is
   Beginner 5×5?** opens a term dialog → **See full roadmap** opens the three stages.
2. Programs tab shows the road map card; the Training style chips show Beginner /
   Intermediate / Advanced; the help dialog terms are clickable.
3. Workout tab shows the roadmap card with the current stage and next goal before a
   workout; it is hidden during an active workout.
4. Seed or complete 3 failed sessions at the same weight for one exercise → hint
   appears → tap → confirmation → move to Intermediate → history, weights, and goals
   stay → Undo appears and restores the rules.
5. Copy a built-in program → paste into a new program → save → same days and names.
   Copy a custom program with a rules block → paste into a new program → preview shows
   rules → save → Training style updates.
6. Paste an invalid rules line → line-numbered error; nothing saves.
7. Check Korean and English; verify no Hangul in the Vietnamese pack tests.

## 6. Implementation order

### Phase 1: Terms, stages, and roadmap UI

- Add `glossary.*` keys and `{term_<id>}` markers to en/ko/vi language packs.
- Add `GlossaryText` and `GlossaryDialog`, and the glossary/marker validation tests.
- Add `RoadmapStage` mapping and language keys for the roadmap; add `RoadmapDialog`.
- Add the onboarding result stage card and apply Beginner 5×5 in
  `completeOnboarding`/`skipOnboarding`.
- Add `RoadmapCard` to the Workout tab and Programs tab; relabel the style chips and
  help dialog; update `docs/features.md` and `docs/periodization.md`.

### Phase 2: Stall advice, stage changes, badges, and safety

- Add `RoadmapAdvisor` stall detection and tests.
- Add the inline stall hint, `StageChangeDialog`, `applyTrainingPreset` with
  `highestStage`, and the Undo snackbar.
- Add `highestStage` to `AppData`, `AppDataCodec`, and backup tests.
- Add the four badges and copy strings; verify the summary new-badge path and History
  badge card.

### Phase 3: Editor clipboard and paste-new

- Add copy buttons on program detail (normal and portable), editor copy/paste
  toolbar, and the **Add from text** entry on program browse.
- Add size/line limits, BOM/CRLF normalization, confirmation dialogs, snackbars, and
  localized strings.
- Add portable-text rewriting and tests.
- Verify on the emulator with built-in and custom programs.

### Phase 4: Rules block in the editor

- Extend `ProgramTemplateParser` with `format`, `unit`, and the rules keys; add
  `ProgramRules`, error keys, and tests.
- Add the editor rules preview, example templates, and save/activate application into
  `UserSettings`; update the help text.
- Update `docs/languages.md` if any template or pack rule is added (for example, the
  default-unit header rule); keep the translation-only language workflow.

## 7. Non-goals for this plan

- No share links, QR codes, community feed, server, accounts, or cloud sync.
- No analytics or remote logging.
- No new intermediate/advanced workout engine (weekly progression, ramp sets, AMRAP,
  percentage-based plans) in these phases. The roadmap copy marks it as planned.
- No new built-in program templates in these phases. Those templates need every locale
  to provide matching files, so they belong to the separate program work.
- No change to existing backup format keys, stored preset enum names, or SQLite schema.
- No redesign of History, Programs search, template import, or the plate calculator.

## 8. Open items to confirm before Phase 4 coding

- Confirm the exact rules-block keywords and error wording with the language packs.
- Confirm whether the `increase: weekly +2.5%` syntax should be rejected with a clear
  "planned for later" message or reserved silently. The plan recommends a clear error.
- Confirm the user-visible stage labels in Korean and English. The plan uses
  Beginner/Intermediate/Advanced 5×5 and 초보/중급/상급 5×5.
