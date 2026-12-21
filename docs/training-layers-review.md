# Training Style, Roadmap Stage, and Program Review

Status: **Review and design proposal** (not implemented)

Status date: 2026-12-21

The app now has three layers that touch how weight goes up:

1. Training styles: Linear 5×5, 5×5 + Planned Deload, 5×5 + Wave Cycle, and CUSTOM.
2. Roadmap stages: Beginner, Intermediate, Advanced.
3. Built-in programs: Base 5×5, Base 5×5 Plus, Beginner Linear 5×5, Madcow 5×5,
   Advanced 5×5 Cycle 5/3/1, Upper Lower 4-Day, and Push Pull Legs 3-Day.

This note answers two questions. First, do these layers work together or are they
copies of the same idea? Second, which rules fit 5×5 best according to original
sources and coaching guidance, and what should change in the app? No app code
changes are made by this document.

## Short answer

The three layers describe different things, so they are not three copies of one
setting:

- A **program** says *what exercises, sets, and reps* happen on each day.
- A **roadmap stage** says *which built-in program is the current step* and how
  often weight goes up: every workout (Beginner), every week (Intermediate), or
  every cycle (Advanced).
- A **training style** changes *optional rules* on top of the program: the failed
  set rule, a planned lighter week, and what weight a new cycle starts from.

They overlap in two places. The app has a preset that adds a planned deload and
wave cycle, on top of programs that may already have their own weekly or cycle
rules. First, the layer boundaries are not enforced, so a user can select a
rule set that matches one program and apply it to another. Second, the program
library repeats the roadmap programs and adds three programs that are not on
the roadmap, without labels that explain where each one fits.

The result is not three synonyms. It is one plan layer (programs), one level
layer (roadmap), and one option layer (training style) that currently can be
combined in ways that conflict.

## What each layer controls in the code

| Layer | Where it is stored | What it changes | Current choices |
| --- | --- | --- | --- |
| Program | Template text (`language-pack/<locale>/workout-template/*.txt`), custom programs in app data | Exercises, sets, reps, starting weights, increments, rest, day load percent, schedule, day count | 7 built-in programs and custom programs |
| Roadmap stage | `AppData.roadmapStage` and `AppData.highestStage` | Which built-in program is active after a confirmed stage change; progress block shown on the roadmap card; next-stage suggestion | Beginner, Intermediate, Advanced |
| Training style | `UserSettings` fields (`progressionSteps`, `failureIncreaseEnabled`, `failureDeloadEnabled`, `periodicDeloadEnabled`, `trainingWeeks`, `deloadWeeks`, `nextCycleIncreaseEnabled`, `cycleIncreaseSteps`, `cycleWeightMode`) | Failed set handling, weight added after a successful workout, duration and load of a planned deload, new-cycle start weight | Linear 5×5, 5×5 + Planned Deload, 5×5 + Wave Cycle, CUSTOM |

The layers connect in three places:

- `roadmapStageProgramId` maps Beginner to `base-5x5`, Intermediate to
  `madcow-5x5`, and Advanced to `advanced-531`.
- `FreeLiftViewModel.changeStage` switches to that program and resets the
  training style to Linear 5×5 (`withPreset(TrainingPreset.BEGINNER_5X5)`) for
  every stage.
- `FreeLiftViewModel.finishWorkout` decides how the finished workout changes
  weight. It uses the program first: `weeklyProgram` is true for Madcow, the
  Advanced program, and custom copies of them. For those programs the engine
  calls `advanceWeekly`, which ignores the "each workout" progression step.
  Other programs use `advance`, which adds the progression step after each
  successful workout.

## Conflicts found in the current app

### 1. Style copy does not match weekly and cycle programs

The style card says "On success: +{increase} each workout" for every program
(`periodization.rule_increase`). This is true for Base 5×5, Base 5×5 Plus,
Beginner Linear 5×5, and custom programs. On Madcow 5×5, the engine adds weight
only on the last day of the week for each lift; on Advanced 5×5 Cycle 5/3/1 it
adds a fixed increment only after the last day of the four-week cycle. The
preset names also say "5×5" and "each workout", while the user may be on a
weekly program. A user cannot tell from the style card that its main rule is
ignored by the active program.

### 2. Changing stage always resets the style to Linear 5×5

Moving from Beginner to Intermediate or Advanced applies
`TrainingPreset.BEGINNER_5X5` in both cases. That means:

- Moving to Madcow turns off planned deloads, which matches a weekly beginner
  transition.
- Moving to Advanced 5×5 Cycle 5/3/1 also sets Linear 5×5. The 5/3/1-style
  template already has its own fourth week at 60% weight and three sets. If the
  user selected 5×5 + Planned Deload or 5×5 + Wave Cycle before the stage
  change, those settings are removed without saying why. If the user selects
  them again after the stage change, they can be combined with the 5/3/1-style
  template.

### 3. Planned Deload can double up with the 5/3/1-style deload week

The generic planned deload adds a lighter block after 8 training weeks: 90%
weight and fewer sets for one week. The Advanced 5×5 Cycle 5/3/1 template has
its own week 4 at 60% weight with 3×5. The two features count sessions
differently. Combining them on the same program gives two deload rules, and the
generic block count can carry over from a previous program. It also ignores
the program's own cycle length.

### 4. One failure rule is applied to every program

The default failure rule is "repeat the weight, then after 3 failures in a row
reduce that lift by 10%". The engine applies this rule to Madcow and the
Advanced program as well. StrongLifts uses this failure rule for linear 5×5.
Madcow guidance says to hold a missed weight until the target is completed, and
to reset a stuck lift differently. The 5/3/1-style program uses percentages of
a training weight; a 10% cut after three missed sessions does not match that
cycle. The app also lets "Increase even after a failure" and "Repeat with no
deload" be combined with weekly and cycle programs, where they have no clear
meaning.

### 5. Wave Cycle is an app-defined rule

The wave option starts the next cycle from the cycle start weight plus one
increment instead of keeping the last weight. Original StrongLifts, Starting
Strength, Madcow, and Wendler 5/3/1 sources do not define this rule. It is a
valid optional variant for users who want to cycle the load on linear 5×5,
but it is not part of those published programs. On the 5/3/1-style program it
would replace the program's own cycle behavior.

### 6. The programs look duplicated

The Programs tab lists seven built-in programs in one list. Three of them are
the roadmap programs. Three are 5×5 variants: Base 5×5 Plus, Beginner Linear
5×5, and the same five main lifts again in a different set and rep scheme.
Two are split routines (Upper Lower 4-Day, Push Pull Legs 3-Day).

A user sees:

- Roadmap: "Beginner: Base 5×5", "Intermediate: Madcow 5×5", "Advanced:
  Advanced 5×5 Cycle 5/3/1".
- Program browse: Base 5×5, Base 5×5 Plus, Beginner Linear 5×5, Madcow 5×5,
  Advanced 5×5 Cycle 5/3/1, Push Pull Legs 3-Day, Upper Lower 4-Day.
- Training styles: Linear 5×5, 5×5 + Planned Deload, 5×5 + Wave Cycle.

The names "Base 5×5" and "Beginner Linear 5×5" are close, and both alternate
workout A and B with the main lifts. "Base 5×5 Plus" adds workout C with
accessories. Nothing in the browse list says which program belongs to which
roadmap stage or which training style fits it.

## What the original sources say about 5×5

The research checked official or closest primary sources for each program and
one consensus review on deloads. These are coaching and practice sources, not a
controlled comparison of app outcomes.

| Program family | Source | How weight goes up | How a missed rep or stall is handled | Deload |
| --- | --- | --- | --- | --- |
| StrongLifts 5×5 | stronglifts.com progression and failure pages; StrongLifts support settings page | Add weight to a lift after all prescribed sets and reps succeed | Repeat the weight on the next workout. Default setting: three failed sessions in a row on a lift, then reduce that lift by 10% | Optional; the failure reset is separate |
| Starting Strength novice linear progression | Starting Strength white paper; "The Reset"; programs page | Add weight every time you lift, with smaller increments when needed | A reset is a 5–10% reduction with no program change | A reset is reactive, not a scheduled lighter week |
| Madcow 5×5 | Madcow/Bill Starr write-up (violentzen.com) | Weekly progression; a successful lift adds weight once a week | Hold the weight after missed reps until the target is completed; reset a single stuck lift or back up several weeks | Not a fixed "three fails then −10%" rule in the write-up |
| Jim Wendler 5/3/1 | jimwendler.com 5/3/1 beginner and hardgainer articles | Percentages of a conservative training max, with the max raised after a cycle (for example 5 or 10 lb per cycle) | Repeat or use a lighter training max, not add weight every workout | Built-in deload week inside the program |
| Deload timing | Sports Medicine Open 2023 consensus review; Frontiers in Sports and Active Living 2022 coach study | Not a progression method | Not applicable | Common practice is around mesocycles, often every 4–6 weeks, but timing is individual. No single required interval |

What this means for the app's 5×5 programs:

| App program | Best matching progression | Recommended training style | Notes |
| --- | --- | --- | --- |
| Base 5×5 (roadmap Beginner) | Add weight after each successful workout for that lift; repeat on failure | **Linear 5×5** | The published StrongLifts failure rule (3 failures → −10%) fits here. A planned deload is optional, not required. |
| Base 5×5 Plus | Same linear rule for the weighted lifts; bodyweight and timed lifts add reps or seconds | **Linear 5×5** | 5×5 + Planned Deload fits better here than on an advanced program because the accessories add volume and the user may train for months without a stall. Keep it opt-in. |
| Beginner Linear 5×5 | Same linear rule; 3×5 and Power Clean are a lighter starting variant | **Linear 5×5** | The name is close to Base 5×5; explain the difference in one line in the program list. |
| Madcow 5×5 (roadmap Intermediate) | Weekly progression with heavy, light, and medium days | Weekly program rules, not "each workout" | Do not apply the planned deload/wave block or the linear "each workout" copy. If the linear 3-failure rule stays available, the app must say it is an override, not the Madcow rule. |
| Advanced 5×5 Cycle 5/3/1 | Four-week percentage cycle with a deload week inside the template | Cycle program rules, not "each workout" | Do not add the generic planned deload on top. Call it "5/3/1-style" or "4-week cycle" in user-facing text; the template is a simplified adaptation without AMRAP sets, training-max rules, or assistance work. |
| Upper Lower 4-Day, Push Pull Legs 3-Day | Linear: add weight after a successful workout | **Linear 5×5** or CUSTOM | These are not on the 5×5 roadmap. Planned deload is optional. |

## Recommendations

These are ordered by value for a 5×5 user. Each item keeps the current simple UI
and does not add a new screen.

### Priority 0: Make the active program set the progression rule

1. **Show which program the style card applies to.** At the top of the style
   card add one line, for example "지금 프로그램: Madcow 5×5 · 매주 무게 올리기"
   (localized in en, ko, vi).
2. **For Madcow and Advanced 5×5 Cycle, replace the three presets with a fixed
   program rule.** Show the presets only for linear programs (Base 5×5, Base
   5×5 Plus, Beginner Linear 5×5, and custom programs). For Madcow show
   "매주 진행" rules; for Advanced show "4주 주기" rules. The rule lines come
   from the program, not from `progressionSteps`.
3. **Fix the rule summary by program.** Do not show "On success: +{increase}
   each workout" under a weekly or cycle program. Use one line per program
   family:
   - Linear: "On success: +{increase} each workout" (current line).
   - Madcow: "On success: add about 2.5% on the last training day of the week".
   - Advanced: "On success: add the program increment after the last day of the
     four-week cycle".
4. **When a roadmap stage change activates a program, set its matching rule
   set.** Beginner keeps Linear 5×5. Intermediate and Advanced turn off
   `periodicDeloadEnabled`, `nextCycleIncreaseEnabled`, and wave mode, and show
   the program's own rule summary. Change the `changeStage` behavior and tests
   so the style snapshot still supports Undo.
5. **Do not let Planned Deload or Wave Cycle apply to Advanced 5×5 Cycle.** Hide
   those options when that program is active, with one explanatory line ("이
   프로그램은 4주째가 이미 디로드 주예요").

### Priority 1: Separate failure policy by program

1. Keep the current repeat weight and 3 failures → −10% rule for linear
   programs. It matches StrongLifts.
2. On Madcow, default to holding the weight on a miss. Do not add a 10% cut
   after three missed sessions unless the user turns on CUSTOM and the UI states
   that it is an override. The Madcow write-up resets a lift separately, but it
   does not define one fixed percentage; the app should not present one as
   Madcow's rule.
3. On Advanced 5×5 Cycle, turn off the automatic failure deload by default.
   Weight changes follow the cycle, not a failure counter.
4. Rename the section from "failure rule" only where needed; keep the wording in
   the language packs, not in Kotlin.

### Priority 1: Group the program list and explain the close names

In Programs › Browse, group the built-in cards with short section titles:

- **5×5 로드맵** (localized): Base 5×5, Madcow 5×5, Advanced 5×5 Cycle 5/3/1.
  Show a small label on each card with its roadmap stage (입문 / 중급 / 상급).
- **5×5 변형**: Base 5×5 Plus, Beginner Linear 5×5.
- **분할 루틴**: Upper Lower 4-Day, Push Pull Legs 3-Day.

On the cards for Base 5×5 and Beginner Linear 5×5, add one short difference
line: Base 5×5 uses 5×5 and is the roadmap beginner program; Beginner Linear 5×5
uses 3×5 plus Power Clean. Keep existing program IDs and data. Do not merge or
delete a built-in program without a migration plan for custom copies.

### Priority 2: Be honest about the deload and the 5/3/1 name

- Keep 5×5 + Planned Deload as an optional preset, but say it is an app preset,
  not a required part of 5×5. Current wording already calls it "planned"; add
  "필요할 때만 고르세요" only if the card becomes crowded.
- Keep the 8+1 block as the app default preset. The consensus review reports
  a common range of 4–6 weeks for mesocycles and says timing is individual; do
  not claim 8+1 is the best interval for everyone.
- In the roadmap and program text, describe Advanced 5×5 Cycle as an adaptation
  of 5/3/1-style loading. The current template uses 85/90/95/60% and
  3×5/3×3/3×1/3×5 without AMRAP or training-max rules. It must not read as
  Wendler's complete program.

### Priority 2: Roadmap transition hint

The app suggests the next stage when one weighted lift stalls for three
sessions at the same weight with a failure. The sources describe the linear to
weekly switch as "when you can no longer recover and add weight between
sessions", not as a fixed test. The stall hint is a reasonable simple trigger;
keep it, but make the next-stage dialog explain that it is a suggestion and
that the user can move back with Undo. Also check the earlier gap: finishing the
12-week block without a stall does not show the hint. Offer the next stage at
that point as well, without switching automatically.

## Proposed training-style card behavior

| Active program | What the card shows |
| --- | --- |
| Base 5×5, Base 5×5 Plus, Beginner Linear 5×5, custom | Program line, the three presets, selected style who/pro/con, rule lines, details as today |
| Madcow 5×5 and its copies | Program line "매주 진행 · 마지막 운동일에 무게 올리기", current weekly rule lines, no preset chips that change progression; failure rule overrides under details only |
| Advanced 5×5 Cycle 5/3/1 and its copies | Program line "4주 주기 · 4주째 디로드", current cycle rule lines, no planned-deload or wave controls |

This removes the conflicting combinations without adding another screen. The
rule logic stays in the engine; the UI stops offering settings that the active
program ignores or contradicts.

## Tests to add with the implementation

- Stage changes apply the matching program family rules and Undo restores the
  previous rules.
- Weekly and advanced programs ignore the linear progression step and show the
  program-specific rule lines.
- Planned deload and wave options are not offered or accepted on Advanced 5×5
  Cycle.
- A modified or copied Madcow program keeps weekly progression and its rule
  lines.
- Program browse grouping shows every built-in program once and keeps the
  existing program IDs.

## Sources

- StrongLifts progression: https://stronglifts.com/stronglifts-5x5/progress
- StrongLifts failure rule: https://stronglifts.com/stronglifts-5x5/failure
- StrongLifts support progression settings:
  https://support.stronglifts.com/article/71-progression
- Starting Strength white paper:
  https://images.startingstrengthgyms.com/StartingStrength_WhitePaper.pdf
- Starting Strength, The Reset:
  https://startingstrength.com/contentfiles/the-reset.pdf
- Starting Strength programs: https://startingstrength.com/get-started/programs
- Starting Strength intermediate programming:
  https://startingstrength.com/article/intermediate-programming-step-1-define-your-goals
- Madcow 5×5 write-up: http://violentzen.com/MadCow/5x5_Program/Linear_5x5.htm
- Jim Wendler 5/3/1 for Beginners:
  https://www.jimwendler.com/blogs/jimwendler-com/5-3-1-for-beginners
- Jim Wendler 5/3/1 for Hardgainers:
  https://www.jimwendler.com/blogs/jimwendler-com/5-3-1-for-hardgainers
- Deload consensus review, Sports Medicine Open 2023:
  https://sportsmedicine-open.springeropen.com/articles/10.1186/s40798-023-00633-0
- Coach interview study on deloads, Frontiers 2022:
  https://www.frontiersin.org/articles/10.3389/fspor.2022.1073223/full
