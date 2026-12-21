# Configurable Training Blocks and Deload Weeks

Status: **Implemented** (fixed 90% load and set reduction; advanced per-block percent controls deferred; custom period input and the weekly goal line added 2026-12-20; controls moved to the Programs tab with block status, per-workout increase, recovery banner, and calendar grouping added 2026-12-20; training style presets, plain-language rules, a three-way failure rule, and wave cycle weights added 2026-12-20; Workout UX copy, compact deload strip, docked workout actions, rest next-action line, summary stats, and editable equipment profiles with the result-first plate calculator added 2026-12-20).

Status date: 2026-12-20

> UI note (2026-12-20): User-facing copy now uses **deload** ("planned deload", "deload week") instead of recovery week, and the weekly goal line lives in the Week strip header. The Workout tab shows a compact deload strip with expandable details instead of the older weekly-goal card. Historical research notes below keep the original working title and vocabulary. Stored field and backup names (`recoveryWeek`, `periodicDeloadEnabled`) do not change.
>
> UI note (2026-12-21): The deload word in the strip title (`periodization.term`) is an underlined inline link (`LinkAnnotation`) that opens the same plain-language explanation dialog as the first-time intro in Programs. People who do not know the term can tap it without expanding the details.
>
> UI note (2026-12-21, roadmap): Training style labels now avoid stage names: **Linear 5×5**, **5×5 + planned deload**, and **5×5 + wave cycle**. Training styles change failure, deload, and cycle rules; they are not the roadmap stages. The Beginner, Intermediate, and Advanced stages live in `AppData.roadmapStage` and the 5×5 roadmap card/dialog. Keywords in the style help dialog use the shared `glossary.*` entries and open definition dialogs. See [beginner-roadmap-and-editor.md](beginner-roadmap-and-editor.md).

## Goal

Let the user run a repeating strength block such as **8 training weeks + 1 recovery week**, with both
lengths configurable, and turn this on or off in the Programs tab. When it is on, the app should
explain the current block and the upcoming recovery week automatically.

The user asked for web research and brainstorming first. This document records the research,
options, and a recommended design for a later implementation.

## Research summary

| Topic | What the sources support |
| --- | --- |
| Block length | Periodization reviews often use 4 ± 2-week blocks, commonly 3 loading weeks + 1 unloading week. A configurable range of 4–8 training weeks is reasonable. |
| Deload frequency | Preplanned deloads are commonly every 4–8 weeks and last about 5–7 days. Expert consensus leans toward every 4–6 weeks for about 7 days, with wide individual variation. |
| Deload volume | Coaches commonly reduce volume by about 30–50%. The NSCA practical guide suggests about 25–45% for low recovery needs, 40–60% for moderate needs, and more for high needs. |
| Deload load | A common choice is about 10% less load while keeping the same exercises and technique focus. Volume reduction is the more universal element. |
| Exercise choice | Keep the main lifts and reduce sets/reps or accessories. Do not introduce many unfamiliar exercises during a recovery week. |
| Evidence limits | Most deload guidance is expert opinion or coaching surveys, not controlled trials. No trial establishes 8 training weeks + 1 recovery week as the best 5×5 schedule. |
| 5×5 precedent | StrongLifts uses a reactive per-exercise deload after three failed sessions (about −10%). Starting Strength-style guidance also uses repeated-attempt resets. Those are different from a planned recovery week. |
| 5/3/1 precedent | The classic 5/3/1 deload uses a light fourth week (5 reps at 40/50/60% of training max). That is a percentage-based template, not a natural 5×5 rule. |

Recommendation: present the feature as a **planned recovery week**, not a full rest week.
Default to **8 training weeks + 1 recovery week** because the user asked for it, while allowing
**4–8 training weeks** and **1–2 recovery weeks**. State clearly that this is a practical plan, not
a proven optimum.

## Default recovery-week prescription

For each weighted exercise, use the last normal working weight and show:

- **Load:** 90% of the normal working weight, rounded to the selected unit's plate step.
- **Sets:** 3 working sets instead of 5 (or 60% of the program's sets, rounded up).
- **Reps:** same as the normal program.
- **Progression:** freeze increments for the week.
- **Effort:** stop short of failure. Do not count a planned recovery week as a failure streak.
- **After the week:** return to the pre-recovery working weights and resume normal progression.

Volume load drops by about 46% (`1 − 0.90 × 3/5`), inside the commonly reported 30–50% volume
reduction range, and load drops by 10%. For programs that already use 1–3 sets per exercise, reduce
sets by at least one or use 90% load only, so the recovery week does not become harder than a
normal week.

A planned recovery week must not permanently reduce the user's working weights. Store a snapshot
of the pre-recovery weights. Keep the reactive failure deload (three misses → −10%) as a separate
rule.

## Counting and guidance

Count **completed sessions**, not calendar weeks. This avoids skipping a recovery week or starting a
new block early when a workout is missed.

- Training target = `trainingWeeks × sessionsPerWeek` from the active schedule.
- Recovery target = `recoveryWeeks × sessionsPerWeek`.
- Example with three sessions a week and 8 + 1 weeks: **24 normal workouts + 3 recovery workouts**.
- A missed workout is not counted. The block does not auto-advance.
- Show the block number and session progress, for example: **Block 2 · 18/24 completed**.
- Show upcoming recovery week guidance on the Workout tab and in the workout summary.
- Inside a recovery week, show a clear banner: **Recovery week 1/3 · 90% of normal weight, 3 sets only**.
- After the last recovery workout, show: **Recovery week complete. Your normal weights continue from the next workout.**

## Program tab settings and status

Add a **Periodic recovery weeks** card to the Programs tab, under the active program card. The periodic
recovery controls moved here from Settings; Settings keeps only the failure-increase switch.
Labels:

- **Periodic recovery weeks** `[on/off]`
  - Description: "Also called a deload. Train for several weeks, then take a recovery week with lighter weights and fewer sets. Turn off to use normal 5×5."
  - When turned on for the first time, show a short explanation dialog with the current training
    length, recovery length, and the 90% / 3-set example.
- **Training period:** chips 4–8 weeks (default 8) plus a **Custom** chip for any value from 1 to 24 weeks.
- **Recovery period:** chips 1–2 weeks (default 1) plus a **Custom** chip for any value from 1 to 8 weeks.
- **Increase each workout:** − / + stepper (`progressionSteps`, default 1, range 1..10; each step is 2.5 kg
  or 5 lb). It sets the increase added after every workout for all weighted exercises, and it is
  the same amount used when **Increase weight after a failure** is on in Settings.
- Optional advanced control: recovery load (`90%` default) and set reduction (`60%` default).

### Training style card, presets, and wave cycles

Default training stays the beginner 5×5 linear progression: add the workout increase after a
successful workout, repeat after a failure, and deload that lift by 10% after three failures in a
row. A planned recovery week is optional and off by default.

The Programs tab card is titled **Training style**. It shows three preset chips, a
plain-language **My program rules** box, and a collapsible **Change rules** area:

- **Beginner 5×5** — planned recovery week off, failure rule −10% after three failures, no cycle increase.
- **5×5 + recovery week** — 8 training weeks + 1 recovery week; after recovery, continue from the
  pre-recovery weight.
- **Wave 5×5** — 8 + 1 recovery week, failure rule −10% after three failures, and each new cycle
  returns to the cycle start weight plus the cycle increase (2.5 kg or 5 lb by default).
- **Custom** — shown only when any rule differs from the presets. Every control stays editable;
  presets only apply a starting bundle.

The rule box reads like a text program and updates as settings change, for example:

> - On success: +2.5 kg each workout
> - On failure: repeat weight · −10% after 3 failures in a row
> - Train 8 weeks, then 1 recovery week · 90% weight · 3 sets
> - New cycle after recovery: cycle start weight +2.5 kg

The **When a set fails** selector has three modes and replaces the old failure switch in
Settings:

- **−10% after 3 failures** (`failureIncreaseEnabled = false`, `failureDeloadEnabled = true`, default):
  repeat the same weight; three failures in a row deload that exercise by 10%.
- **Repeat same weight** (`failureDeloadEnabled = false`): repeat the same weight; no automatic deload.
- **Increase instead** (`failureIncreaseEnabled = true`): a failed exercise adds the workout increase.

**Planned recovery week** is its own switch and is independent of the failure rule.
Turning it on shows the block status, training and recovery length chips, cycle start date, cycle
start weight mode, and next-cycle increase controls.

**New cycle start weight** chooses how the new cycle starts after a recovery
week (`cycleWeightMode`):

- **Continue from pre-recovery weight** (`previous`, default): keep the pre-recovery working weight.
- **Back to cycle start weight** (`cycle_start`, wave): return to the weight that started the
  finished cycle. This is the progressive wave pattern found in the 5×5/5-3-1 style: each wave
  starts a little higher than the previous wave's start.

`DeloadBlock.startWeightsKg` stores the starting weights of the block. It is captured when the
block is created, when the cycle start date is changed (the first session weight for each exercise
from that day), and when a new block starts. Older blocks without stored values fall back to the
first non-recovery session weights since the block start. When the next cycle begins, each weighted
exercise uses `base + cycle increase`, failure streaks reset, and the new block records its own
start weights. A **Next cycle example** line previews the result (for example, `Squat 60 → 62.5 kg`).

On the Workout tab, planned deload weeks show a compact two-line deload strip (countdown and progress
during training, completed count during deload) with expandable details. The full rule box stays in
the Programs tab. While planned deload weeks are on, the 12-week starter block card is hidden on the
Workout tab and its line is omitted from the workout summary, because the deload strip is the current
cycle tracker; turning planned deload weeks off shows the 12-week starter block again. During a deload
workout a short banner shows the completed count, reduced load, and reduced set count.

### Cycle start date and next cycle increase

- **Cycle start date:** the status panel shows the cycle start date with a **Change** button. It opens a
date picker dialog (dates up to today). Applying a date stores it as `DeloadBlock.startedAt`
(local midnight), resets the block to the training phase, and recounts the finished training
sessions since that day as the current cycle's progress. Recovery sessions are not counted.
- **Increase weight next cycle:** a switch in the card (`nextCycleIncreaseEnabled`, default off). When it is
  on, starting the first workout after a finished recovery week adds the **Cycle increase** amount
  (`cycleIncreaseSteps`, default 1, range 1..10, 2.5 kg or 5 lb per step) to every weighted
  exercise's working weight and resets failure streaks.

### Block status in the Program tab

While the option is on, the Programs tab card shows:

- **Training phase:** **Recovery in N workouts · about M weeks left** (M is estimated from the weekly schedule),
  a block progress bar, and the training session count.
- **Recovery phase:** **You are in a recovery week**, the recovery progress bar, remaining recovery
  sessions and estimated time, and the note that it is not a rest week.
- **Last workout target weights:** the date and the weights of the latest finished session.

On the Workout tab, during a recovery week the banner and card show **You are in a recovery week** with
the 90% load and reduced sets. Recovery weeks never block training: the user can still start and
finish a normal workout.

### Calendar

- Past days since the first workout with no session show as **Rest day** with a neutral dot.
- A finished recovery-week session stores `recoveryWeek = true`. The calendar draws those days in
  the recovery color, joins recovery days in the same week under one rounded group background, adds
  **Recovery week** to the legend, and shows the recovery count in the month summary.

### Custom period input

- The last chip in each row is **Custom**. It opens a small number dialog with the
  allowed range shown under the field. The Apply button is enabled only for a valid number.
- When a custom value is active, that last chip is selected and shows the value (for example
  `12 weeks`) instead of the label.
- Changing a period still applies to the current block (`reconcile`). A shorter training period
  that is already satisfied moves the block to its recovery week.

### Week goal and remaining days (UX design)

> Superseded (2026-12-20): the weekly goal line now lives in the Week strip header
> (`This week` / `{done}/{target} · {remaining}`) and is not repeated in the deload card.

The user asked for this week's training goal and the days left when recovery weeks are enabled,
and suggested the program card. Three places were compared:

| Option | Place | Pros | Cons |
| --- | --- | --- | --- |
| A | Week strip header at the top of the Workout tab | Always visible and matches the day circles | Already shows done/target; not tied to recovery weeks |
| B | 12-week starter block card (`CycleCard`) | Already has a "This week" line | Only for the starter block; mixes the 12-week countdown with the weekly goal |
| C | Recovery weeks card (`PeriodizationCard`) | Appears only when the feature is on, sits under the week strip, and covers training and recovery weeks | Hidden during a training workout (only the recovery banner shows) |

Decision: **Option C**, the program/recovery card the user pointed to. A compact row at the top of
`PeriodizationCard` shows **This week's goal** on the left and the weekly line on the right:

- Training phase: `Training 1/3 · 2 days left`
- Recovery phase: `Recovery 1/3 · 2 days left`
- The same line is added under the recovery banner during a recovery workout.

The weekly count uses the current calendar week (Monday–Sunday), the same count as the week
strip. Days left count the days after today until Sunday; Sunday shows `Ends today`.
While planned recovery weeks are on, the 12-week starter block card is hidden on the Workout tab,
so the recovery card is the only cycle and weekly-goal tracker. Turning planned recovery weeks off
shows the 12-week starter block again.

Changing a length mid-block should not delete history. Apply the new length carefully: clamp the
remaining sessions in the current block, or state that the new length starts with the next block.
That decision must be explicit in the UI.

## Edge cases

- **Missed sessions:** do not count them and do not double up workouts. Show a gentle overdue note.
- **Week or more off:** show a separate "light return" suggestion (for example −10% for one session)
  distinct from a planned recovery week. Do not reset the block.
- **Start recovery early:** offer an explicit secondary action with confirmation. Allowed only during
  the training phase. It ends the current block and starts a new block after recovery.
- **Settings turned off mid-block:** hide the recovery guidance and resume normal 5×5 behavior.
  Keep logged history unchanged.
- **Existing 12-week starter block:** the app already shows a 12-week / 36-workout starter block.
  Decide whether the new feature replaces that card, layers on top as a separate "periodic recovery
  week" setting, or only appears after the starter block. Recommended first step: keep the starter
  block and add recovery-week state separately, then review the two cards together for clarity.

## Data model draft

Settings (persisted in `settings_prefs`, included in JSON backups and cleared by Reset app data):

```text
periodicDeloadEnabled: Boolean = false
trainingWeeks: Int = 8          // 1..24 (presets 4..8)
deloadWeeks: Int = 1            // 1..8 (presets 1..2)
progressionSteps: Int = 1       // 1..10 steps of 2.5 kg or 5 lb
failureIncreaseEnabled: Boolean = false
failureDeloadEnabled: Boolean = true   // false repeats weight with no -10%
nextCycleIncreaseEnabled: Boolean = false
cycleIncreaseSteps: Int = 1     // 1..10 steps of 2.5 kg or 5 lb
cycleWeightMode: String = "previous"   // "previous" | "cycle_start"
deloadLoadPercent: Int = 90
deloadSetPercent: Int = 60
```

Each finished `WorkoutSession` also stores `recoveryWeek: Boolean` so the calendar can group
recovery days. In `freelift.db` version 2 this is the `recovery_week` column on `sessions`.

Workout data (persisted in `AppData` / `freelift.db` meta JSON):

```text
deloadBlock: {
  blockNumber: Int
  phase: "training" | "deload" | "complete"
  startedAt: Long
  completedTrainingSessions: Int
  completedDeloadSessions: Int
  baseWeightsKg: Map<exerciseId, Double>
  startWeightsKg: Map<exerciseId, Double>  // wave base for the next cycle
  early: Boolean
}
```

A pure `PeriodizationCalculator` can own the block arithmetic and be unit tested without Android.
`WorkoutEngine` can read the effective working weight and set count for the current phase, or the
ViewModel can pass an effective program to the existing engine. Keep the recovery-week override
separate from `progress` so the user's normal working weights remain easy to restore.

## Implementation phases

1. Add pure calculations, settings, backup/reset support, and unit tests.
2. Add the Settings section and first-time explanation dialog.
3. Add Workout tab/recovery banner and summary guidance.
4. Add block progress card, missed-session handling, and early-start action.
5. Review interaction with the existing 12-week starter block and update docs.

## Open questions

- Should the default be off or on? The request asks for an opt-in toggle, so default **off** is
  safest until the user enables it.
- Should weeks be counted by completed sessions only, or also advance automatically after a very
  long break? Recommended: completed sessions only, with a separate return-after-break prompt.
- Should the feature apply to all programs or only 5×5-style programs? Recommended: weighted
  exercises in any program, using the same 90% / set-reduction rule.
- Should the user be able to set recovery load per exercise? Not in the first version.

## Sources

- NSCA, "A Practical Guide to Deloading" — https://www.nsca.com/globalassets/certification/rscc/2026-renewal/scj--practical-guide-to-deloading.pdf
- Sports Medicine – Open, Delphi consensus on deloading — https://link.springer.com/article/10.1186/s40798-023-00633-0
- Sports Medicine – Open, athlete deload survey — https://link.springer.com/article/10.1186/s40798-024-00691-y
- Frontiers in Sports and Active Living, coach deload survey — https://www.frontiersin.org/journals/sports-and-active-living/articles/10.3389/fspor.2022.1073223/full
- "The Science and Practice of Periodization" — https://instituteofmotion.com/wp-content/uploads/2021/01/The_Science_and_Practice_of_Periodization.pdf
- NSCA JSCR, "Periodization and Block Periodization in Sports" — https://journals.lww.com/nsca-jscr/fulltext/2021/08000/Periodization_and_Block_Periodization_in_Sports_.39.aspx
- Coleman et al., PeerJ 2024, one-week training cessation trial — https://peerj.com/articles/16777
- Sports Medicine meta-analysis of periodization — https://link.springer.com/article/10.1007/s40279-021-01636-1
- ACSM position stand on progression models — https://journals.lww.com/acsm-msse/Fulltext/2009/03000/Progress_Models_in_Resistance_Training_for.26.aspx
- StrongLifts Support, progression and reactive deload — https://support.stronglifts.com/article/71-progression
- Starting Strength forum discussion of resets — https://startingstrength.com/resources/forum/general-q-and-a/92760-advanced-novice-transition-failure-10-deload-happens.html
- JimWendler.com, 5/3/1 deload references — https://jimwendler.com/blogs/jimwendler-com/101077382-boring-but-big
- Symmetric Strength, 5/3/1 deload summary — https://symmetricstrength.com/programs/wendler-531

## 2026-12-21 update: program cycles, 1RM records, higher-start option

- **Cycle per program:** built-in recommended cycles are Base 5×5 = 12 weeks, Madcow 5×5 = 8 weeks, Advanced 5×5 Cycle = 4 weeks (the template's own 4-week cycle). These are shown on program cards, detail, and the active program card, with the research basis written in this doc. The recommended cycle is shown on program cards, detail and the active program card. In the Programs tab the user picks 8, 12 or 16 weeks, or enters a custom number (1–24). The value is stored per program (`programTrainingWeeks`), so switching programs keeps each program's cycle.
- **Basis:** planned deloads are commonly placed every 4–8 weeks for about 5–7 days (NSCA practical guide, 2025; Deloading Delphi consensus, 2023; coach survey 2022; athlete survey mean every 5.6 weeks, 2024). The classic 5/3/1 template uses a 4-week cycle with a light fourth week (Wendler). A 2024 PeerJ trial (n = 50 resistance-trained adults, 9-week program) found a 1-week training cessation at the midpoint lowered lower-body strength measures and did not improve hypertrophy, power or endurance. Only the Advanced 4-week cycle comes directly from its program template; the Base 12-week and Madcow 8-week values are app defaults based on the existing 12-week starter block and the 4–8 week deload evidence, not on a trial that proves them best. A deload is a practical planning choice, not a proven requirement.
- **Deload ("rest") week toggle:** the planned deload switch is now visible on the Programs tab together with the cycle controls. When it is on, the Workout tab shows a schedule line under the week strip: sessions left until the deload week, then "this week is a rest (deload) week" during the deload, then "rest week done, next workout starts the new cycle". The deload week automatically follows the last training week of the cycle once its sessions are complete.
- **After-deload start weight:** three choices, stored as `cycleWeightMode`:
  - `PREVIOUS` (default, per research): keep the pre-deload working weight and resume normal progression.
  - `CYCLE_START`: return to the weight that started the finished cycle (wave), plus the optional cycle increase.
  - `HIGHER`: start higher than the previous cycle start by a user-entered amount (`cycleIncreaseKg`). The default is twice the smallest owned plate (for example 2.5 kg with a 1.25 kg pair, or 5 lb with 2.5 lb plates).
- **1RM records:** new SQLite table `one_rep_max` (`exercise_id`, `weight_kg`, `source`, `updated_at`), also included in JSON backups as `oneRepMaxes`.
  - The `1RM 자동 계산` switch defaults on. After each finished workout the best successful weighted set of that session is saved with source `estimate` using Epley `weight × (1 + reps / 30)`, reps capped at 10. Failed sets are ignored; lifts missing from that workout keep their old record. Deload (rest) week workouts are skipped so lighter weights do not lower the saved records.
  - When the switch is off, a **현재 1RM 입력** button opens a simple dialog for the four main lifts. Saved values use source `user_input`.
  - The Programs card explains the method and the 3–8% estimate error. The level card stays separate and still uses its own lifetime-best calculation.

### Sources

- NSCA, A Practical Approach to Deloading (2025): https://www.nsca.com/globalassets/certification/rscc/2026-renewal/scj--practical-guide-to-deloading.pdf
- Deloading Delphi consensus, Sports Medicine - Open (2023): https://link.springer.com/article/10.1186/s40798-023-00633-0
- Deloading practices survey, Sports Medicine - Open (2024): https://link.springer.com/article/10.1186/s40798-024-00691-y
- PeerJ, one-week deload during a 9-week program (2024): https://peerj.com/articles/16777
- Reynolds et al., prediction of 1RM from repetitions (2006): https://journals.lww.com/nsca-jscr/abstract/2006/08000/prediction_of_one_repetition_maximum_strength_from.20.aspx

