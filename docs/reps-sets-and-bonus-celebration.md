# Reps, Sets, Missed Reps, and Bonus Celebration

Status: **Implemented** (outcome labels, bonus line, two-tier celebration, and uncompleted extra-set removal)

Status date: 2026-12-20

This note answers three user questions and records the research, brainstorm, and a concrete
design for a later implementation:

1. The current per-set input only covers reps inside a set. How do I record more or fewer
   reps or sets than planned?
2. If I fall short in a planned set, for example squats `5, 5, 5, 5, 3` and no more reps,
   is that a failure? How do I record it?
3. If I do more than the planned volume, how can the app celebrate it, for example with
   more paper confetti and a sparkle effect?

This document records the research and design, and the decisions adopted for the implementation.

## Direct answers

| Question | Answer today | Proposed change |
| --- | --- | --- |
| Fewer reps in a set | Tap **Reps** before completing the set, set the actual count, and complete. Tap a done set circle to correct it later. The circle shows the number when it differs from the target. | Show the count inside every set circle (target before, actual after) and add an inline − / + stepper for the next set. Change the below-target hint from "Marked as failed" to "Missed reps · Weight repeats next time" when the failure rule is repeat-and-deload. |
| More reps in a set | Same **Reps** flow with a value above target. The dialog shows "N above target". | Use the same inline stepper with a value above target. Count the extra reps as bonus volume and show them in the summary. |
| Fewer sets than planned | Do not complete the remaining set circles and finish early. The app records the missing sets as failed and does not increase the weight. | Keep the progression result. Show the result as **Incomplete** instead of **Failed**, and explain that the weight repeats. |
| More sets than planned | **+ Add set** appears on the exercise card after all planned sets are done. Extra sets are optional, stored with the session, and never change progression. | Keep. Show planned and extra sets separately in the summary and count extra-set reps as bonus volume. |
| `5, 5, 5, 5, 3` | Recorded as failed because the fifth planned set is below 5 reps. The weight repeats next time; three failures in a row lower it by 10% with the default rule. The summary gets no confetti. | Same progression rule (standard 5×5). Label it **Missed reps** instead of **Failed**. No celebration. |
| More than the planned volume | No special treatment. A successful workout always plays the same 90-particle, 1.6 s burst. A workout with a missed set gets no confetti, even when total reps are high. | Add an **Above plan** line in the summary and a larger celebration with more confetti and a sparkle layer. |

## Current behavior

The per-set work from the previous change already covers most of the input needs:

- `WorkoutEngine.completeSet` records `reps ?: target` per set in `completedReps`
  (`WorkoutEngine.kt:21-46`, default at `WorkoutEngine.kt:35`).
- `WorkoutEngine.setCompletedReps` corrects the reps or seconds of any completed set
  (`WorkoutEngine.kt:49-73`).
- `RepsInputDialog` (`WorkoutScreen.kt:1178`) opens from the **Reps** / **Seconds** button
  beside the docked action (`WorkoutScreen.kt:430-446`) or when a completed set circle is
  tapped (`WorkoutScreen.kt:900-940`). It shows a target hint and a below/above-target line
  (`WorkoutScreen.kt:1245-1266`).
- A completed circle shows the actual number when it differs from the target
  (`WorkoutScreen.kt:1102-1118`).
- `WorkoutEngine.addExtraSet` adds one extra set, up to `MAX_EXTRA_SETS = 10`, only after
  every planned and previously added set is done (`WorkoutEngine.kt:75-87`). The
  **+ Add set** button appears when `completedSets >= totalSets` (`WorkoutScreen.kt:929-940`).
  An added set has no remove action during the workout.
- `WorkoutEngine.finishWorkout` marks an exercise failed when it was marked failed,
  when fewer planned sets were completed, or when any planned set is below the target
  (`WorkoutEngine.kt:156-159`). Extra sets are excluded from `plannedReps` and from the
  failure and progression check, and are stored in `SessionEntry.extraSets`
  (`WorkoutEngine.kt:188-189`).
- `WorkoutInsights.hasFailure` is true when any entry is failed or has fewer completed sets
  than target sets (`WorkoutInsights.kt:162-165`).
- The summary dialog (`WorkoutScreen.kt:1399`) shows the existing celebration overlay
  (`WorkoutScreen.kt:1448`). The overlay draws 90 rectangles for 1600 ms
  (`Celebration.kt:21-22`, `Celebration.kt:59-108`) and stops when system animators are off
  (`Celebration.kt:66`). The celebration setting and `!hasFailure(session)` gate both the
  overlay and the completion sound (`MainActivity.kt:215-216`).

Gaps found against the user's questions:

- **One word for different outcomes.** A missed rep on the last set, skipping two sets, and
  tapping **Mark as failed** all show "Failed". The progress difference is kept internally,
  but the summary does not explain it.
- **No "Above plan" concept.** The app stores actual reps per set and extra sets, and
  `HistoryStats.repsPerSet` / `totalReps` already use them (`HistoryStats.kt:450-463`), but
  nothing compares the total with the plan.
- **One celebration level.** Exceeding the plan by 10 reps gets the same 90-particle burst
  as hitting the plan exactly.
- **Partial total reps do not count.** Example: `7, 5, 5, 5, 3` has 25 total reps, the same
  as `5×5`, but the 3-rep set still marks the exercise failed and suppresses confetti.

## Research

### How 5×5 programs treat a missed set

| Source | Finding | Consequence for this design |
| --- | --- | --- |
| StrongLifts, "How to Overcome Failure" — https://stronglifts.com/stronglifts-5x5/failure | If you cannot do 5×5 with good form, repeat the same weight next workout. Example given: `5/5/5/3/2` at 205 lb is 20 of 25 reps; repeat 205 lb. It also says that if you fail again but do more total reps at the same weight, "it's important to celebrate that. More reps with the same weight counts as progress too." | A set below target blocks the increase (matches current behavior). Extra reps at the same weight are progress worth showing. |
| StrongLifts Help, "Progression Settings" — https://support.stronglifts.com/article/71-progression | The weight increases only when every set is completed. Doing 3 of 5 sets, skipping an exercise, or missing the target reps on one or more sets all repeat the weight. | Fewer sets and fewer reps share the same progression result: repeat. |
| StrongLifts Help, "How do I log my StrongLifts sets on my phone?" — https://support.stronglifts.com/article/212-log-sets | A failed set is "a set where you did fewer reps than the goal". Tapping the circle repeatedly lowers the logged reps one at a time. | Lowering reps on the set circle is a familiar 5×5 pattern. FreeLift's circle-tap editing matches it, but uses a dialog for exact values. |
| StrongLifts Help, "How to Log Workouts and Sets" — https://support.stronglifts.com/article/63-log-workouts | **Done** logs the target reps; **Failed** logs one rep less; for fewer reps, enter the actual amount. For a skipped set, leave the circle blank and the weight repeats next time. | Leave skipped sets blank and finish early is a standard pattern. No separate "skip" action is required. |
| Starting Strength FAQ (mirror) — https://startingstrengthmirror.fandom.com/wiki/FAQ:The_Program | "If you fail to complete all the reps of all the work sets, you cannot increase the weight in your next workout." Three workouts in a row triggers a minor reset (about 10% in common practice). | Confirms the strict rule: all planned sets at target reps are required to increase. |
| Lift5x5, "Failed a rep on 5x5?" — https://lift5x5.app/blog/failing-reps-5x5 | `5/5/5/5/4` is a failed session for that lift. Keep doing the remaining sets and the other lifts. First miss repeats the weight; third miss in a row deloads 10%. | A missed rep should not stop the workout. Recording the remaining sets is still useful. |
| Hevy, "How to Write Sets and Reps" — https://www.hevyapp.com/features/how-to-write-sets-and-reps | **+ Add Set** can be used freely during a live workout; a set can be removed by swiping left or from the set menu. | Flexible set counts are common in general loggers. FreeLift's planned 5×5 sets are a program prescription, so free set removal needs care. |
| Hevy, "Workout Set Types" — https://www.hevyapp.com/features/workout-set-types | "Failure Set" means a set taken to muscular failure, not a set that missed the rep target. | General loggers separate "went to failure" from "missed reps". FreeLift's **Mark as failed** currently mixes both ideas. |
| Strong Help, "Set Tags" — https://help.strongapp.io/article/166-set-tags | A Failure Set records an additional attempted rep that was not completed; 0 reps is allowed for a failed 1RM attempt. | Treat "reached failure" as an optional tag, separate from "missed planned reps", in a later version. |

Limits: these are program rules, help pages, and product docs. They show what experienced
5×5 lifters expect and what popular apps do. They do not prove that a label or animation
changes training results.

### Feedback, celebration, and motion

| Source | Finding | Use in this design |
| --- | --- | --- |
| Sports Medicine 2023 systematic review of feedback in resistance training (cited in `workout-ux-review.md`) | Feedback improved motivation, perceived effort, and acute output; visual feedback was stronger than verbal. | A short visual celebration after a successful session is reasonable. It should stay finite and optional. |
| StrongLifts failure guide — https://stronglifts.com/stronglifts-5x5/failure | More total reps at the same weight is progress worth celebrating. | Base the bonus on actual reps and sets beyond the plan, and show the number. |
| WCAG 2.3.3 Animation from Interactions — https://www.w3.org/WAI/WCAG22/Understanding/animation-from-interactions | Motion animation triggered by interaction can be disabled unless essential. | Keep the existing animation switch and system reduced-motion gate for every celebration tier. |
| WCAG 2.3.1 Three Flashes — https://www.w3.org/WAI/WCAG22/quickref/ | No more than three flashes in any one second. | Sparkles fade and twinkle slowly; no strobe or strong full-screen flashes. |
| WCAG 2.2.2 Pause, Stop, Hide — https://www.w3.org/WAI/WCAG22/quickref/ | Moving content that starts automatically and lasts over five seconds needs a stop control. | Keep each burst under 3 seconds and stop it when the dialog closes or the app leaves the screen. |
| Android accessibility, Remove animations — https://support.google.com/accessibility/android/answer/11183305 | The system setting disables motion animations. | Continue to skip confetti when `ValueAnimator.areAnimatorsEnabled()` is false. Show the bonus text without motion. |

## Brainstorm: options and tradeoffs

### 1. Recording reps that differ from the target

| Option | Evidence | Effect | Risk | Recommendation |
| --- | --- | --- | --- | --- |
| **A1. Keep the optional dialog (current)** | StrongLifts lets users lower reps from the set circle; gym usability research favors one-tap completion. | Normal sets stay one tap. Above/below-target sets take one extra dialog. | The **Reps** button is small and may be missed. | **Choose.** Clarify the dialog hint and the summary. |
| A2. Always-visible reps stepper per set | Hevy shows rep values per set in a table. | Exact entry for every set. | Adds a row and taps to every set; conflicts with the simple 5×5 flow. | Reject for the default flow. |
| A3. Long-press a set circle to edit reps | None found in the reviewed apps. | No new button. | Hard to discover and difficult with TalkBack and sweaty hands. | Reject. |

### 2. More or fewer sets than planned

| Option | Evidence | Effect | Risk | Recommendation |
| --- | --- | --- | --- | --- |
| **B1. Keep + Add set after the plan; fewer sets = finish early (current)** | StrongLifts: leave skipped sets blank; repeat the weight. | Planned sets stay stable; extra sets are deliberate. | The summary calls missing sets "Failed". An accidentally added set cannot be removed before it is done. | **Choose** with the label change below and an optional remove for an uncompleted extra set. |
| B2. Add and remove sets freely at any time | Hevy and Strong allow free add/remove. | Maximum flexibility. | A 5×5 plan becomes editable by accident; progress rules need a separate "was this planned?" flag. | Reject for planned sets. Allow removing only an added, uncompleted set. |
| B3. "Do fewer sets today" button that lowers the plan | No 5×5 precedent found. | Looks less like a failure. | Contradicts the program rule; the weight still must not increase, so it only renames the outcome. | Reject. Use the **Incomplete** label instead. |

### 3. What "failed" should mean for progression and copy

| Option | Evidence | Effect | Risk | Recommendation |
| --- | --- | --- | --- | --- |
| C1. Keep one binary **Failed** label (current) | Matches StrongLifts and Starting Strength. | Simple state and rules. | A 3-rep last set and a skipped half-workout look the same; the word feels harsh. | Keep for progression, not for all copy. |
| **C2. Derived outcome labels, same progression** | StrongLifts separates done, failed reps, and skipped sets in help docs; Hevy separates failure sets from missed reps. | Show **Missed reps** when all planned sets are done but one or more are below target; **Incomplete** when planned sets are missing; **Failed** only for a manual failure mark. All three still count as failed for progression. | More copy and more summary states. No data migration: all three are derived from existing fields. | **Choose.** |
| C3. Missed reps do not count as failure for the 3-failure deload | No program supports this. | Weight repeats but the failure streak does not grow. | A lifter can stall for months without the configured deload ever firing. | Reject. |
| C4. Total reps can compensate (`7, 5, 5, 5, 3` = 25, count as success) | Not standard 5×5; StrongLifts requires 5 reps on every set. | Rewards uneven sets as a full success. | Changes the program rule and auto-progression; could push weight up after a hard grind. | Reject for built-in 5×5. Keep as a possible custom-program option later. |

### 4. Detecting "more than the plan"

Definitions use only stored data:

- `plannedReps = targetSets × targetReps` (planned sets only).
- `actualReps = sum(repsPerSet)` including extra sets.
- `bonusReps = actualReps - plannedReps`.
- For timed exercises the same formula uses seconds. For weighted exercises
  `bonusVolumeKg = bonusReps × weightKg`.
- Session bonus is the sum over all entries.

| Option | Effect | Risk | Recommendation |
| --- | --- | --- | --- |
| **D1. Bonus only when the session has no failure** | A clean workout that exceeds the plan gets the bonus. `7, 5, 5, 5, 3` gets no celebration because the 3-rep set missed. | Extra reps on a mostly failed session are not recognized. | **Choose.** Matches the existing rule that a failed workout does not get a celebration. |
| D2. Also show a muted "more total reps" note on failed sessions | Recognizes progress like StrongLifts suggests. | Could feel like reward for a failed workout; adds another summary state. | Defer; show the recorded per-set reps (already implemented) and let the user judge. |

### 5. Celebration tiers

| Option | Effect | Risk | Recommendation |
| --- | --- | --- | --- |
| **E1. Two tiers: Met plan and Above plan** | Met plan keeps the current 90-rectangle, 1.6 s burst. Above plan adds more confetti, a sparkle layer, and a longer burst, plus a summary line with the exact extra reps and volume. | More particles cost some frame time. | **Choose.** Matches the request with one clear extra level. |
| E2. Three tiers adding a rare "Big day" | `Above plan` plus a stronger tier when extra work is at least one full planned set (for example 5 or more extra reps, or one extra set). | Thresholds need tuning; a rarer tier may feel arbitrary. | Optional later; leave the threshold as a constant. |
| E3. Random celebration variants | Variety. | Inconsistent; harder to test; unexpected motion. | Reject. Keep tiers tied to actual results. |

## Recommended design

### Recording flow

1. **Normal set:** tap **Complete set** once. The target reps are saved. No new controls.
2. **Different reps:** tap **Reps** beside the docked action (or **Seconds** for timed
   exercises), change the value, then tap **Complete set · N reps**. The dialog already
   shows target, below-target, and above-target hints.
3. **Correct a set:** tap the completed circle, change the value, and save. The circle shows
   the actual number when it differs from the target; below-target numbers use the error
   color.
4. **Fewer sets:** leave the remaining circles empty and use **Finish early**. The
   confirmation states that missing sets are recorded and the weight will not increase.
   No extra "skip" action is needed.
5. **Extra set:** after all planned sets are done, tap **+ Add set**. Complete it like any
   other set. It starts the rest timer if no rest is running. Extra sets never turn a
   failed or incomplete exercise into a success for progression.
6. **Remove an added set (optional):** offer a small remove action for an added set that is
   not completed yet. Planned sets cannot be removed. This is a small follow-up, not a
   blocker for the bonus work.

### Outcome labels and progression

Keep the stored `failed` flag and every progression rule unchanged. Derive a display
outcome in core code:

| Outcome | Condition | Progression | Celebration |
| --- | --- | --- | --- |
| **Met plan** | Not failed, all planned sets done, every planned set at or above target | Normal increase | Existing burst |
| **Above plan** | Met plan and `bonusReps > 0` (or bonus seconds for timed) | Normal increase | Larger burst with sparkles + bonus line |
| **Missed reps** | Not manually failed, all planned sets done, one or more planned sets below target | Treated as failed: repeat weight, failure streak grows, deload applies with the configured rule | None; summary shows planned vs actual reps |
| **Incomplete** | Fewer planned sets completed than `targetSets` | Treated as failed | None |
| **Marked failed** | User tapped **Mark as failed** | Treated as failed | None |

Notes:

- An exercise with extra sets can still be **Met plan** or **Above plan** when the planned
  sets all met the target. Extra sets alone do not create a failure.
- Extra sets that fall below target do not block success and do not block the bonus; all
  their recorded reps count as bonus reps.
- Recovery-week sessions keep the existing no-celebration and frozen-progression rules.
- Existing history entries without `repsPerSet` fall back to target reps and have zero
  bonus.

### Bonus line in the summary

Show one compact line under the existing duration/volume line when the session is above
plan, for example:

- `Above plan · +7 reps · +472.5 kg volume` (weighted session)
- `Above plan · +2 reps` (bodyweight session)
- `Above plan · +15 seconds` (timed session)
- `5 sets · 1 extra set` (shown per exercise row when extra sets exist)

The line is normal text, always visible even when animations are off. Use exact formatted
numbers: reps as integers; volume with the same formatter as the summary volume; seconds
with the unit. Add keys for all three language packs:

```text
workout.summary_above_plan
workout.summary_bonus_reps
workout.summary_bonus_volume
workout.summary_bonus_seconds
workout.summary_extra_sets
workout.summary_missed_reps
workout.summary_incomplete_sets
workout.summary_planned_actual       (for example "{actual} of {planned} reps")
```

Replace the below-target dialog hint with a repeat-weight explanation that follows the
selected failure rule. Keep the outcome color on the error color, but do not use color
alone: the status label and the next-weight line carry the meaning.

### Celebration behavior

| Property | Met plan (current) | Above plan (new) |
| --- | --- | --- |
| Paper rectangles | 90 | 180 |
| Sparkle particles | 0 | 48 |
| Duration | 1.6 s | 2.4 s |
| Emission | one top spread | top spread plus two side bursts |
| Palette | current 6 colors | current colors plus gold and white sparkles |
| Sound | completion sound once | completion sound once (no new sound asset) |
| Summary | title + stats | title + stats + bonus line |

Sparkle layer:

- Draw small circles or four-point stars in the same Canvas draw phase as the confetti.
- Each sparkle scales in, twinkles with a smooth sine fade at 1.5–2 cycles per second
  maximum, then fades out. Never flash faster than three times per second.
- Keep sparkles small and avoid full-screen brightness changes. Do not cover the dialog
  text or intercept taps.
- Use the same deterministic seed so manual checks are repeatable.
- Stop all animations when the dialog is dismissed, the screen leaves composition, or the
  app is backgrounded.

Gates (all must pass for any motion):

1. No failed or incomplete set (`!WorkoutInsights.hasFailure(session)`).
2. The **Workout celebration animation** setting is on.
3. System animators are enabled (`ValueAnimator.areAnimatorsEnabled()`).

The bonus line and the completion sound follow the existing celebration rule: the sound plays only
when the setting is on and the session has no failure. With system animations off, the
motion is skipped and the bonus line remains.

### Data and storage

No database version change is needed for the recommended design:

- Bonus reps, bonus volume, and outcome labels are derived from `repsPerSet`, `extraSets`,
  `targetSets`, `targetReps`, `weightKg`, `failed`, and `exerciseType`.
- Backups already include `repsPerSet` and `extraSets` (`AppDataCodec.kt:132-140`).
- History editing already keeps per-set reps in sync with set counts
  (`HistoryEditRules.kt:10-33`).

Add pure functions in core for the derived values so UI and tests share one source of truth.

### Edge cases

| Session | Outcome | Bonus | Celebration |
| --- | --- | --- | --- |
| `5, 5, 5, 5, 5` | Met plan | 0 | Current burst |
| `5, 5, 5, 5, 3` | Missed reps | 0 | None; weight repeats |
| `7, 5, 5, 5, 5` | Above plan | +2 reps | Above-plan burst + bonus line |
| `7, 5, 5, 5, 3` | Missed reps | 0 (actual equals plan) | None |
| `5, 5, 5, 5, 5` + one 5-rep extra set | Above plan | +5 reps, 1 extra set | Above-plan burst |
| Five sets with the fifth left blank, finish early | Incomplete | 0 | None |
| All sets at 5, then **Mark as failed** | Marked failed | 0 | None |
| Timed `60, 60, 70` seconds against 60 × 3 | Above plan | +10 seconds | Above-plan burst |
| Bodyweight `8, 8, 10` against 8 × 3 | Above plan | +2 reps | Above-plan burst |
| Old history entry with no `repsPerSet` | Derived from target | 0 | Normal rules |

### Implementation phases

1. **Derived result model:** add outcome and bonus functions in core; tests for every edge
   case in the table above.
2. **Copy and language packs:** add the new keys to English, Korean, and Vietnamese with
   matching placeholders; change the below-target hint and summary status labels; update
   the finish-early confirmation to say that the weight will not increase.
3. **Summary line:** show the bonus line and per-exercise extra-set count in
   `WorkoutSummaryDialog`; keep it visible with animations off.
4. **Celebration tiers:** extend `CelebrationOverlay` with a tier parameter, more
   rectangles, and the sparkle layer. Check reduced motion, TalkBack, dismissal, and
   backgrounding. No new dependency or asset.
5. **Optional follow-ups:** remove an uncompleted added set; a rare **Big day** tier.
6. **Docs and tests:** update `docs/features.md`, existing `WorkoutEngineTest` and
   `HistoryStatsTest`, and add unit tests for bonus detection and outcome labels.

### Checks for the implementation

- Unit tests for the edge-case table and for old records without per-set reps.
- `5, 5, 5, 5, 3` shows **Missed reps**, repeats the weight, and has no confetti.
- **Above plan** shows the exact bonus and plays the larger burst once.
- Failed, incomplete, recovery-week, and manually failed sessions never get a celebration.
- With system animations off or the setting off, no motion is created and the bonus text
  still appears.
- TalkBack reads the summary text; the overlay is not focusable and does not block **Done**.
- No APK size change (no new library or sound).

## Resolved decisions

1. **Missed reps still count as a failure for progression.** Weight repeats, the failure
   streak grows, and the 3-failure deload applies. The summary shows **Missed target**
   instead of the harsher **Failed** for derived outcomes.
2. **Two celebration tiers: Met plan and Above plan.** Above plan uses 180 paper pieces,
   48 sparkles, 2.4 seconds, top and side bursts, gold/white accents, and an **Above plan**
   card with the exact bonus. No rare **Big day** tier was added.
3. **One completion sound only.** Both tiers play the same completion sound once. No new sound
   asset or louder fanfare is used; research favors restraint in repeated gym feedback and
   the existing celebration switch turns both motion and sound off. The settings
   description now states that extra reps show a larger burst with sparkles.
4. **Remove an uncompleted extra set.** When an added set is not completed, the exercise
   card shows **Remove extra set**. A completed extra set also gets **Delete** in its edit
   dialog (`delete_set`) and is removed with its recorded reps. Planned sets cannot be
   removed, and **+ Add set** restores an extra set in one tap, so no confirmation dialog
   is needed.
5. **Per-set counts are visible and adjustable in place.** Weakness in the earlier flow:
   set circles showed set numbers (`1 2 3 4 5`), completed circles showed only a check mark,
   and the only way to change reps was the **Reps** button beside the docked action. Now each
   circle shows its count: the target for pending sets and the actual value for completed sets.
   The current exercise card has an inline − / + stepper (same layout as the weight stepper)
   for the next set, the docked button shows the count it saves, and a below/above-target
   hint appears under the stepper. Tapping a completed circle keeps the dialog for correcting
   a saved set. The internal dialog path for an uncompleted set stays available.

## Implementation notes

- `WorkoutInsights.entryOutcome` and `sessionBonus` derive `MET_PLAN`, `ABOVE_PLAN`,
  `MISSED_REPS`, `INCOMPLETE`, and `MARKED_FAILED` from stored reps and sets. Progression
  and stored `failed` flags are unchanged.
- `WorkoutEngine.removeExtraSet` removes only an added, uncompleted set.
  `WorkoutEngine.removeCompletedExtraSet` deletes a completed added set by index, removes
  its recorded reps, and lowers `extraSets` by one; planned sets are rejected. The edit
  dialog shows **Delete** only for completed extra sets (`setIndex >= exercise.sets`).
- `WorkoutSummaryDialog` shows the **Above plan** card with bonus reps or seconds and
  bonus volume. `SummaryEntryRow` shows outcome labels, planned vs actual reps or sets,
  and the completed extra-set count.
- `CelebrationOverlay` takes a `CelebrationTier`. Every tier keeps the celebration-switch,
  failure, and system-animator gates. The bonus card stays visible when motion is off.
- New strings are in English, Korean, and Vietnamese with matching placeholders.
- `ExerciseCard` shows the target count in pending set circles and the actual count in
  completed circles. An inline `− / +` stepper (`value_decrease_a11y` / `value_increase_a11y`)
  edits the next set's value; the value is keyed to the exercise, workout start time, and set
  index so it resets after each completion or a new workout. The docked button uses
  `complete_set_with_reps` / `complete_set_with_seconds` with the current value.
- `ValueDiffHint` is shared by the inline stepper and the edit dialog (`reps_below_target*`,
  `time_below_target*`, `reps_above_target`, `time_above_target`).

## Sources

- StrongLifts failure guide — https://stronglifts.com/stronglifts-5x5/failure
- StrongLifts progression settings — https://support.stronglifts.com/article/71-progression
- StrongLifts logging sets on the phone — https://support.stronglifts.com/article/212-log-sets
- StrongLifts logging workouts and sets — https://support.stronglifts.com/article/63-log-workouts
- Starting Strength FAQ (mirror) — https://startingstrengthmirror.fandom.com/wiki/FAQ:The_Program
- Starting Strength, "The Reset" — https://startingstrength.com/contentfiles/the-reset.pdf
- Lift5x5, failed reps in 5x5 — https://lift5x5.app/blog/failing-reps-5x5
- Hevy, add and remove sets — https://www.hevyapp.com/features/how-to-write-sets-and-reps
- Hevy, workout set types — https://www.hevyapp.com/features/workout-set-types
- Strong, set tags — https://help.strongapp.io/article/166-set-tags
- WCAG 2.3.3 Animation from Interactions — https://www.w3.org/WAI/WCAG22/Understanding/animation-from-interactions
- WCAG 2.2.2 / 2.3.1 quick reference — https://www.w3.org/WAI/WCAG22/quickref/
- Android accessibility, Remove animations — https://support.google.com/accessibility/android/answer/11183305
- `docs/celebration-settings.md` — existing celebration design and settings
- `docs/workout-ux-review.md` — feedback and gym usability research
