# Workout Tab Clarity and Plate Calculator Equipment UX

Status: **Design proposal** (not implemented)

Status date: 2026-12-20

This note designs three related changes to the Workout tab:

1. Clearer wording and information for the planned lighter week now called
   "Periodic recovery week" / "주기적 회복 주".
2. A first screen where **Start workout** does not require scrolling.
3. A plate calculator that uses the user's own bar and plate inventory, with a clear
   equipment setup flow.

It records the web research, the current behavior, and a concrete UI and copy design
for a later implementation. No app code changes are made by this document.

## Decisions at a glance

| Area | Recommendation |
| --- | --- |
| Lighter week name (EN) | **Deload week** / **Planned deload**. Not "recovery week" as the main label. |
| Lighter week name (KO) | **디로드 주** / **계획된 디로드**. Add the plain explanation "가볍게 회복하는 주". Avoid "회복 주" as the main label. |
| Training-card headline | State the next milestone, not the mode: **Deload in 15 workouts · ~4 weeks**. |
| Early-start action | Move off the main card into **Details**. Rename to **End cycle early and start deload** / **사이클 일찍 끝내고 디로드 시작**, with a confirmation that states what is skipped. |
| Weekly goal | Move to the Week strip header: **This week 0/4 · 6 days left**. Do not repeat it in the cycle card. |
| Rules summary | Remove the compact rule line from the Workout tab. Keep the plain-language rules in Programs and the expanded cycle details. |
| Start button | Dock **Start workout** in a bottom action bar above the app navigation bar while no workout is active. Remove the in-list Start button. |
| Plate calculator | Result-first bottom sheet, prefilled with the working weight. Add a **My equipment** editor for bars, pairs per side, and custom plates. |
| Impossible target | Never silently round. Show **Exact**, or the closest load below and above target with the difference. |
| Equipment storage | One profile per unit (kg, lb), saved locally, included in JSON backups, and defaulted to a typical gym so existing behavior is preserved. |

## Current behavior

### Workout tab layout

`WorkoutScreen.kt` puts these items in one vertical scroll column, in this order:

1. `WeekStrip` (week summary and day circles).
2. `PeriodizationCard` (or `CycleCard` when planned deload is off).
3. **Next workout** label and date/day title.
4. One `PreviewExerciseCard` per exercise.
5. The **Start workout** button at the end of the list.

With planned deload on, `PeriodizationCard` shows a large card before **Next workout**:

| Line (current EN / KO) | Problem |
| --- | --- |
| `Periodic recovery week` / `주기적 회복 주` | Names a mode, not the current phase or next event. During a normal training week it reads as if this week is a recovery week. "Periodic" is not how lifters say it. |
| `Block 1` / `1번째 블록` | "Block" competes with "cycle" / "주기" used in the completion message and rules. |
| `This week's goal` with `Training 0/4 · 6 days left` / `이번 주 목표` with `훈련 0/4회 · 6일 남음` | Repeats the week count already in the Week strip header. |
| `0/32 training workouts · recovery in 32 (about 8 weeks left)` / `훈련 0/32회 · 회복 주까지 32회 (약 8주 남음)` | Says the same wait three ways (`0/32`, `32`, `8 weeks`). "Recovery in 32" has no unit after the number. |
| `Success +2.5 kg · 3 fails → −10% · 8+1 wk recovery (90%, 3 sets) · New cycle: pre-recovery weight` | Four unrelated rules compressed into one dense line of abbreviations. It belongs in Programs, not on today's workout screen. |
| `Start recovery week early` / `회복 주 일찍 시작` | Highest-contrast action on the card. "일찍 시작" sounds odd and does not say that the rest of the cycle is skipped. |
| `Start workout` at the bottom | On the provided phone screenshot, the first screen ends inside the third exercise card. The primary action is below the fold and needs a scroll. |

To make room, the card currently ends with a text button, then **Next workout**, three
preview cards, and only then **Start workout**. The user's immediate question at the
top of the tab — "What do I do today?" — is answered last.

### Plate calculator

`WorkoutScreen.kt` opens an `AlertDialog` from the current exercise card during an
active workout. It calls `PlateCalculator.calculate(weightKg, unit)` in
`core/Calculator.kt`.

Current limits:

- The target is fixed to the current working weight. There is no field to try another
  weight.
- The bar is fixed to 20 kg or 45 lb through `WeightMath.barKg(unit)`. There is no
  women's bar, specialty bar, or custom bar.
- Plate sizes are fixed lists (kg: 25, 20, 15, 10, 5, 2.5, 1.25; lb: 45, 35, 25, 10,
  5, 2.5) with **unlimited supply**. The result can ask for plates the user does not
  own.
- The algorithm takes the largest plate that fits, greedily. With limited stock that
  can miss an exact combination. Example: bar 20 kg, target 100 kg (40 kg per side),
  stock 25 kg × 1 pair and 20 kg × 2 pairs. Greedy takes 25 kg and then has no way to
  make the remaining 15 kg; 20 + 20 kg per side is exact.
- Output is text only: bar weight, plates per side, and a leftover error. There is no
  visual bar, no loading order, and no "closest weight" suggestion.
- When the target is below the bar, `PlateCalculator` returns `totalWeightKg` as
  `leftoverKg`. The label `Cannot load: {weight}` / `남는 무게: {weight}` then shows
  the target weight, not an amount left over.
- Result formatting uses `WeightMath.format`, which rounds display weights to the
  2.5 kg / 5 lb step. For example, 47.5 kg with a 20 kg bar uses 10 + 2.5 + 1.25 kg per
  side, but `formatValue(1.25 kg, KG)` rounds to the 2.5 kg step and displays the plate
  as 2.5 kg. A nearest-load result or custom 1.25 kg / 2.5 lb plate can likewise show
  a rounded total that differs from the plates listed. Plate results must use exact
  display formatting, not the progression-step rounder.
- The unit comes from app settings; there is no equipment or inventory entry point
  in Settings or in the calculator.

## Web research: what to call the lighter week

### How communities talk about it

| Language | Common term | Findings |
| --- | --- | --- |
| English | **deload**, **deload week**, **planned deload** | The standard shorthand in lifting communities. Reddit r/Fitness, r/Stronglifts5x5, Starting Strength forums, StrongLifts, and 5/3/1 discussions say "deload" / "deload week". "Recovery week" is understood, but it overlaps with a full rest week or active recovery. |
| Korean | **디로드**, **디로딩**, **디로드 주간** | Korean lifting guides and communities use 디로드/디로딩 as the main term for a planned lighter week. "감량 주" is understandable but can mean a diet/cutting week. "회복 주" is vague and reads like a rest or recovery week. |
| Vietnamese | **deload**, **tuần giảm tải** | Vietnamese fitness articles commonly keep "deload" and explain it as "tuần giảm tải". The current pack uses "tuần hồi phục", which leans toward recovery/rest. A native review is recommended. |

Evidence from research and sports-science sources:

- An international Delphi consensus defines deloading as "a period of reduced training
  stress designed to mitigate physiological and psychological fatigue, promote
  recovery, and enhance preparedness for subsequent training." It notes that
  "restitution/recovery weeks", "unloading weeks", "lighter weeks", and "deloading"
  have all been used for reduced-stress phases, and settles on **deloading** as the
  defined term. Typical use is every 4–6 weeks for about 7 days.
- Cleveland Clinic explicitly separates a **deload week** from a **rest week**: during a
  deload you keep training with less weight and/or fewer sets; a rest week is time off.
- StrongLifts uses "deload" for two different things: the reactive 10% drop after three
  failed sessions, and a planned lighter period. FreeLift has the same split (failure
  rule vs planned deload), so the UI must keep the two labels distinct.
- Korean guides describe 디로드 as "전략적 회복 주간" but consistently use the word
  디로드/디로딩 for it, and stress that it is not a complete rest. "회복 주" alone is
  the explanation, not the name people search for.

Conclusion: use **deload** as the name in English, **디로드** in Korean, and
**giảm tải** in Vietnamese, with a short plain-language descriptor nearby. This keeps
the app aligned with community vocabulary while staying clear to a first-time user.

### Recommended vocabulary and copy

User-facing strings only. Internal identifiers (`periodicDeloadEnabled`,
`recoveryWeek`, `DeloadPhase`, backup keys) stay unchanged so saved data and backups do
not need a migration.

| Where | Current (EN / KO) | Proposed EN | Proposed KO |
| --- | --- | --- | --- |
| Workout strip, training phase | `Periodic recovery week` / `주기적 회복 주` | `Deload in {remaining} workouts` + subline `{time} · Cycle {cycle}` | `디로드까지 {remaining}회` + 보조 `{time} · 사이클 {cycle}` |
| Workout strip, deload phase | `Periodic recovery week` / `주기적 회복 주` | `Deload week` + `{done} of {total} done · {load}% weight · {sets} sets` | `디로드 주` + `{total}회 중 {done}회 완료 · 무게 {load}% · {sets}세트` |
| Workout strip, complete | `Recovery week complete...` / `회복 주 완료...` | `Deload complete` + `Next workout starts Cycle {next}` | `디로드 완료` + `다음 운동부터 사이클 {next} 시작` |
| Card/status secondary line | `Block 1` / `1번째 블록` | `Cycle {cycle} · {done}/{total} training workouts done` | `사이클 {cycle} · 훈련 {done}/{total} 완료` |
| Weekly goal | `This week's goal` / `이번 주 목표` | Week strip header: `This week` / `{done}/{target} · {remaining}` | `이번 주` / `{done}/{target} · {remaining}` |
| Settings / Programs switch | `Planned recovery week` / `계획된 회복 주` | `Planned deload week` | `계획된 디로드 주` |
| Programs preset | `5×5 + recovery week` / `5×5 + 회복 주` | `5×5 + deload week` | `5×5 + 디로드 주` |
| Deload is not rest | `This is not a rest week...` / `쉬는 주가 아니라...` | `A lighter training week, not a rest week. Use {load}% weight and {sets} sets.` | `쉬는 주가 아니라 가볍게 훈련하는 주예요. 평소 무게의 {load}%, {sets}세트로 진행합니다.` |
| Early-start action | `Start recovery week early` / `회복 주 일찍 시작` | `End cycle early and start deload` | `사이클 일찍 끝내고 디로드 시작` |
| Early-start dialog title | `Start recovery week now?` / `지금 회복 주를 시작할까요?` | `Start deload now?` | `지금 디로드 주를 시작할까요?` |
| Early-start dialog body | `...the current training block ends here...` | `You have completed {done} of {total} training workouts. The remaining {remaining} will be skipped, and your next {deloadTotal} workouts use {load}% weight and {sets} sets. Cycle {next} starts after that.` | `훈련 {total}회 중 {done}회를 마쳤어요. 남은 {remaining}회는 건너뛰고, 다음 {deloadTotal}회는 평소 무게의 {load}%, {sets}세트로 진행합니다. 그다음 사이클 {next}가 시작됩니다.` |
| Dialog buttons | `Start recovery week` / `회복 주 시작`, `Cancel` / `취소` | `Start deload` / `Keep training` | `디로드 시작` / `계속 훈련` |
| Settings description | `...Also called a deload. ... take a recovery week...` | `Train for several weeks, then do a deload week with lighter weights and fewer sets. A deload week is a training week, not a rest week. Turn off to use normal 5×5.` | `여러 주 훈련한 뒤 무게와 세트를 줄여 디로드 주를 진행합니다. 쉬는 주가 아니라 가볍게 훈련하는 주예요. 끄면 기존 5×5를 그대로 진행합니다.` |
| Intro dialog title/body | `How recovery weeks work` / `회복 주 이용 방법` | `How deload weeks work`: `A deload week is a lighter training week, not a rest week. After {training} training weeks, you do {deload} deload week(s) at {load}% of your normal weight and fewer sets, for example {sets} sets instead of 5. Your normal weights return after the deload.` | `디로드 주 사용 방법`: `디로드 주는 쉬는 주가 아니라 무게와 세트를 줄여 훈련하는 주예요. 훈련 {training}주 후 {deload}주 동안 평소 무게의 {load}%, 세트는 5세트 대신 {sets}세트처럼 줄여서 합니다. 디로드 주가 끝나면 평소 무게로 이어집니다.` |
| Programs rules | `Train {training} weeks, then {deload} recovery week(s)...` / `{training}주 훈련 후 {deload}주 회복...` | `Train {training} weeks, then a {deload}-week deload · {load}% weight · {sets} sets` | `{training}주 훈련 후 {deload}주 디로드 · 무게 {load}% · 세트 {sets}개` |

Additional copy rules:

- **Always include the unit** in training-progress copy: "Deload in 32 workouts", not
  "recovery in 32".
- **Never call both mechanisms "deload" on the same screen.** The failure rule is a
  reactive weight reset: EN `−10% after 3 failed workouts`, KO `3회 연속 실패 시 10%
  감량`. Reserve "deload week" / "디로드 주" for the planned lighter week.
- Use **Cycle** / **사이클** everywhere in the UI. Do not mix "Block 1", "new cycle",
  and "1번째 블록".
- The first time a user turns the feature on, explain "deload" in plain words in the
  intro dialog. After that, the daily strip can use the community term without
  repeating the definition.

## Workout tab redesign

### What information belongs where

The top of the Workout tab answers one question: **"What is today's workout and how do
I start it?"** Cycle status is useful context, but it must not push today's workout and
Start action off the screen.

| Information | New location | Reason |
| --- | --- | --- |
| Weekly goal and days left | Week strip header | It describes this calendar week, next to the day circles that already show progress. |
| Today's workout, weights, Start action | First screen; Start docked at bottom | This is the primary task. |
| Cycle progress and countdown to deload | One compact two-line strip under the week strip | Answers "where am I and what comes next?" without a full rulebook. |
| Current deload status and reduced load | Same strip, emphasized during the deload phase; short banner during an active deload workout | The user needs to know why today's weights are lighter. |
| Full rules (success increase, failure rule, deload prescription, next cycle) | Programs tab and the expanded cycle details | Reference information, not a daily decision. |
| End cycle early | Inside expanded details, behind confirmation | Rare, consequential action. Must not be the most visible item on the card. |

### State 1: training phase (compact strip)

Show one tappable surface (about two lines + progress bar), not a full card:

```
┌──────────────────────────────────────────────┐
│ Deload in 15 workouts · ~4 weeks      Details│
│ Cycle 1 · 17/32 training workouts done       │
│ ████████████████░░░░░░░░░░░░░░░░░░░░░         │
└──────────────────────────────────────────────┘
```

Korean:

```
디로드까지 15회 · 약 4주                    자세히
사이클 1 · 훈련 17/32 완료
```

- Headline uses the remaining training sessions from `status.trainingRemaining` and the
  existing estimated time label. The number is always followed by a noun in English
  (`workouts`) and by a counter in Korean (`회`).
- The progress bar shows `trainingCompleted / trainingTarget`. The count line states
  what the bar means.
- The whole strip opens the expanded details. Tap target is the full width of the
  strip (at least 48 dp high).
- Remove the weekly-goal box, the four-rule summary line, and the early-start button
  from this state.

Expanded details (in place or as a bottom sheet; in place is simplest):

```
Cycle 1 · Training
17 of 32 training workouts done (~4 weeks at 4/week)
Deload: 1 week · 90% weight · 3 sets · same reps
After deload: Cycle 2 starts at pre-deload weights (+2.5 kg)

Rules are in Programs › Training style     [View rules]

End cycle early and start deload                  ›
```

Korean:

```
사이클 1 · 훈련 중
훈련 32회 중 17회 완료 (주 4회 기준 약 4주)
디로드: 1주 · 평소 무게의 90% · 3세트 · 횟수는 그대로
디로드 후: 사이클 2는 디로드 전 무게(+2.5 kg)로 시작

프로그램 탭 › 훈련 방식에서 규칙 보기     [규칙 보기]

사이클 일찍 끝내고 디로드 시작                    ›
```

Lines about cycle weight and cycle increase must be generated from settings, as
`trainingRuleLines` does today: omit the increase when it is off, and use the wave
("cycle start weight") wording when that mode is selected. Do not hardcode "pre-deload
weights".

The early-end row opens the confirmation below. During an active workout or during
the deload phase, hide the row.

```
Title:   Start deload now?
Body:    You have completed 17 of 32 training workouts. The remaining 15 will be
         skipped, and your next 3 workouts use 90% weight and 3 sets. Cycle 2
         starts after that.
Buttons: [Keep training]  [Start deload]
```

"일찍 시작" was odd because the user is not starting something early on a fixed
calendar; they are ending the current cycle early and switching phase. The new action
names both effects, and the dialog states the skipped workout count.

### State 2: deload phase

Inactive (before the first deload workout), keep the same compact strip but switch the
accent color and content:

```
┌──────────────────────────────────────────────┐
│ Deload week                   1 of 3 done     │
│ Not a rest week · 90% weight · 3 sets Details│
│ ██████░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░         │
└──────────────────────────────────────────────┘
```

- Title: `Deload week` / `디로드 주`
- Right label: `{done} of {total} done` / `{total}회 중 {done}회 완료`
- Subline: `Not a rest week · {load}% weight · {sets} sets` / `쉬는 주가 아닙니다 · 무게 {load}% · {sets}세트`

During an active deload workout, keep the existing short banner above the exercise
cards, but use accurate progress wording:

- Banner title: `Deload week` / `디로드 주`
- Banner line: `{done} of {total} done · {load}% weight · {sets} sets only` /
  `{total}회 중 {done}회 완료 · 평소 무게의 {load}%, {sets}세트만`

The current active banner computes `current = deloadCompleted + 1` and displays
`Recovery week {current}/{total}`. That is ambiguous: before the first workout it says
1/3, and after one completed workout it says 2/3 even though two are not done. Use the
completed count and the word "done" (or "Workout {next} of {total}" for the active
session), not a bare fraction.

### State 3: deload complete

One line, no action:

- EN: `Deload complete · Your next workout starts Cycle 2.`
- KO: `디로드 완료 · 다음 운동부터 사이클 2를 시작합니다.`

Keep it as a slim surface so Start workout remains the focus.

### State 4: planned deload is off

Today a small `Training style` card still appears before **Next workout**, showing the
compact rule line. Remove it from the Workout tab. The full training-style card and
plain-language rules already exist in Programs, so the Workout tab can go straight from
the week strip to **Next workout**. If a reminder is wanted, put a text link at the
bottom of the expanded area or in Programs, not a card above today's workout.

### Start workout action

Put **Start workout** in a docked bottom action bar inside the Workout screen, above
the app's bottom navigation bar, while `active == null`:

```
┌──────────────────────────────┐
│  FreeLift                    │
│  ... scrollable content ...  │
│  Row           52.5 kg       │
│──────────────────────────────│  ← reserved bar, opaque surface
│  [      Start workout      ] │  56 dp button + 12 dp padding
└──────────────────────────────┘
│  Workout  Programs  History  Settings │  ← existing NavigationBar
└──────────────────────────────┘
```

Rules:

- **Reserve layout space, do not overlay.** Put the scrollable content and the docked
  bar in a `Column` with the content taking the remaining height, or add bottom padding
  equal to the bar height. Either way, the last exercise card must be able to scroll
  completely above the bar. Do not use a floating bar that hides content.
- Only one Start button: remove the in-list Start button when the docked bar is shown.
- Default height 56 dp with horizontal 16 dp padding, matching the current main
  button. Use `heightIn(min = 56.dp)` so large font scaling can make it taller without
  clipping.
- Bar background uses `surface` or `surfaceContainer` (opaque) with a subtle top
  divider or tonal elevation so scrolling content is clearly separated.
- Keep the existing **Finish workout** button in the list and the rest-timer bar
  overlay in the active-workout state. This design only changes the pre-workout Start
  action. (If the same docked treatment is later applied to Finish, keep the rest timer
  above it.)
- The bottom bar disappears while a workout is active, so it never competes with the
  rest timer.
- Accessibility: the docked bar is in the normal layout, so TalkBack and keyboard focus
  reach every preview card and the button without anything covering focused content.
  The button keeps the visible text **Start workout** / **운동 시작** as its accessible
  label.

Why not other placements:

| Option | Result |
| --- | --- |
| Keep button only at the end of the list | Still below the fold for a 3-exercise day. Rejected. |
| Move Start to the top, under the week strip | Visible at first, but scrolls away while the user checks weights and puts it before the workout context. |
| Floating action button | Smaller target, weaker primary emphasis, can cover exercise content. |
| **Docked bottom bar with reserved space** | Always visible, in the thumb zone, nothing covered. Recommended. |

### First-screen wireframe

Current (360 dp-wide phone, English):

```
FreeLift
This week                         This week 0/4
Mon Tue Wed Thu Fri Sat Sun
 21  22  23  24  25  26  27

┌ Periodic recovery week     Block 1 ┐
│ This week's goal   Training 0/4 ...│
│ ░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░░ │
│ 0/32 training workouts · recovery   │
│ in 32 (about 8 weeks left)          │
│ Success +2.5 kg · 3 fails → −10% ·  │
│ 8+1 wk recovery (90%, 3 sets) · ... │
│ Start recovery week early           │
└─────────────────────────────────────┘

Next workout
Today · Workout A
┌ Squat                       67.5 kg ┐
│ 5 sets × 5 reps                     │
┌ Bench Press                 62.5 kg ┐
│ 5 sets × 5 reps                     │
┌ Barbell Row                 52.5 kg ┐  ← first screen ends
│ 5 sets × 5 reps                     │     around here
[       Start workout       ]           ← below the fold
[ Workout  Programs  History  Settings ]
```

Proposed:

```
FreeLift
This week                    0/4 · 6 days left
Mon Tue Wed Thu Fri Sat Sun
 21  22  23  24  25  26  27

┌ Deload in 15 workouts · ~4 weeks  Details ┐
│ Cycle 1 · 17/32 training workouts done    │
│ ████████████████░░░░░░░░░░░░░░░░░░░░░     │
└───────────────────────────────────────────┘

Next workout
Today · Workout A
┌ Squat                       67.5 kg ┐
│ 5 sets × 5 reps                     │
┌ Bench Press                 62.5 kg ┐
│ 5 sets × 5 reps                     │
┌ Barbell Row                 52.5 kg ┐
│ 5 sets × 5 reps                     │
└─────────────────────────────────────┘
────────────────────────────────────────   ← docked bar
[            Start workout            ]
[ Workout  Programs  History  Settings ]
```

The week strip keeps its day circles; its top row now carries the weekly count and days
left. The cycle strip takes less vertical space and says one thing clearly. The Start
button is always on screen. The exercise list still scrolls if the user wants to see
every preview card above the docked bar.

### Acceptance criteria

- With planned deload on and a 3-exercise day at default font on a 360×800 dp screen,
  **Start workout** is visible without scrolling.
- With 200% font size, **Start workout** stays visible; preview cards remain fully
  reachable by scrolling, and no focused item is hidden behind the bar.
- No screen on the Workout tab contains "Periodic recovery week", "회복 주 일찍 시작",
  a bare fraction like `회복 주 2/3`, or the phrase `Block 1` mixed with `Cycle`.
- The deload strip shows exactly one countdown (`remaining` workouts + time) in the
  training phase, and one completed count (`done` of `total`) in the deload phase.
- The early-end action is reachable in two steps (Details → action) and its dialog
  names the skipped workout count.

## Plate calculator and equipment setup

### Goals

- Answer the in-workout question in one glance: which plates go on each side for
  today's working weight?
- Use the user's real bar weight and plate quantities, so the app never suggests plates
  the user does not have.
- Make equipment setup discoverable, fast, and safe to change without accidentally
  altering the current workout.
- Stay honest when the target cannot be built: show exact or nearest-below/above
  results, never a silently rounded number.

### Scope

In scope for the first version:

- Editable target weight (defaults to the current working weight), bar selector,
  symmetric two-sided loading, plate inventory by pairs per side, custom bar and custom
  plate size, nearest loadable suggestion, visual + text result.
- **My equipment** editor reachable from the calculator and from Settings.
- Local persistence per unit, plus JSON backup export/import.

Out of scope for the first version (record as later options):

- Collar/clip weight.
- Single-side or machine mode (asymmetric pegs).
- Named per-gym profiles (for example Home and Gym). Start with one profile per unit.
- Writing the calculator's target back to the exercise's working weight.
- A standalone calculator on the Programs tab.

### Entry points and flow

```
Active workout, current exercise
        │  [Plate calculator]
        ▼
Plate calculator bottom sheet (prefilled with working weight)
        │  [Edit equipment]                     [Done] closes
        ▼
My equipment screen / full-height sheet
  - Bars (default bar, add custom bar)
  - Plates (pairs per side, add custom size, reset)
        ▲
        │  Settings › Plate calculator › [Edit equipment]
```

- The exercise card keeps its **Plate calculator** button, so the in-workout path does
  not change. The button can stay where it is today.
- Add a **Plate calculator** section in Settings, under the program section, showing a
  summary such as `Olympic bar 20 kg · 7 plate sizes` / `올림픽 바 20 kg · 플레이트 7종` and
  an **Edit equipment** / **장비 설정** button. This gives a second, more discoverable
  way in while the user is not training.
- The calculator sheet is the quick view. The equipment editor is a separate screen so
  its list and steppers have room and do not nest scrolling inside a sheet.

### Calculator sheet (result first)

Use a modal bottom sheet (`ModalBottomSheet` in Material 3) rather than a centered
alert dialog. The sheet can open at about half height, expand, and scroll internally
when needed. The result is at the top so it stays visible when the numeric keyboard is
open for the target field.

Exact result:

```
┌──────────────────────────────────────────────┐
│                    ───                       │
│ Plate calculator · Squat                     │
│                                              │
│  ✓ EXACT                                     │
│  67.5 kg                                     │
│  Bar 20 kg · 23.75 kg per side               │
│                                              │
│        ▐█▌                                   │
│  ══╪═══▐█▌▐▌▐═╪════  (heaviest near bar)       │
│   20  2.5 1.25                               │
│  Per side: 20 + 2.5 + 1.25 kg                │
│                                              │
│  Target weight                 −  67.5  +    │
│  Includes bar · Working weight 67.5 kg  Reset│
│                                              │
│  Bar    Olympic 20 kg                  Change│
│  Plates 7 sizes · 10 pairs             Edit  │
│         Typical gym setup                    │
│                                              │
│  [                  Done                  ]  │
└──────────────────────────────────────────────┘
```

Closest result when the exact weight is impossible. Example: target 67.5 kg, 20 kg bar,
and the user owns only one 20 kg pair and one 5 kg pair. Per side the target is
23.75 kg; the user can load 20 kg (60 kg total) or 25 kg (70 kg total).

```
┌──────────────────────────────────────────────┐
│ Plate calculator · Squat                     │
│                                              │
│  ! CLOSEST YOU CAN LOAD                      │
│  60 kg   (−7.5 kg below target)              │
│  Bar 20 kg · 20 kg per side                  │
│  Per side: 20 kg                             │
│                                              │
│  [Closest: 60 kg] [Next: 70 kg (+2.5 kg)]    │
│                                              │
│  Target weight                 −  67.5  +    │
│  Includes bar · Working weight 67.5 kg  Reset│
│  ...                                         │
└──────────────────────────────────────────────┘
```

The actual candidates always come from plates the user owns. The interaction is what
matters: a warning-style label, the selected candidate's total and delta, and
selectable chips for below and above.

Components:

1. **Header**: drag handle, title `Plate calculator` / `플레이트 계산기`, exercise name.
2. **Result block** (top):
   - Status label with icon + text: `Exact` / `정확히 맞음` (check icon) or `Closest you can
     load` / `가장 가까운 무게` (warning icon). Icon and text, never color alone.
   - Large total weight.
   - Bar weight and per-side weight line.
   - Plate diagram for one side, heaviest plate nearest the bar/sleeve, smallest
     outside. Each plate is a rounded rectangle with the weight written on it or in a
     label row below. Plate height is proportional to size; color stays within the
     app's Material scheme so light/dark themes and contrast hold. Size and color are
     never the only cue.
   - Always include the text line `Per side: 20 + 2.5 + 1.25 kg` /
     `한쪽: 20 + 2.5 + 1.25 kg` for screen readers, large fonts, and quick checking.
   - When multiple plates of the same size are used, either repeat the plate in the
     diagram or group the text as `20 × 2 + 10 + 2.5 kg`. The diagram repeats them so
     the user can count physical plates.
   - When not exact, show two selectable chips: the nearest load below and the nearest
     load above (if one exists), each with the total and signed difference. Selecting a
     chip updates the diagram and total; the target stays as typed.
3. **Target block**:
   - `Target weight` / `목표 무게` numeric field with `−` and `+` buttons
     (2.5 kg / 5 lb step, or the smallest owned plate step when smaller; typing allows
     any valid value).
   - Helper: `Includes bar` / `바 무게 포함`.
   - A reset link/chip `Working weight 67.5 kg · Reset` / `오늘 운동 무게 67.5 kg · 되돌리기`.
   - Caption when the target differs or always: `Does not change your workout weight` /
     `운동 무게는 바뀌지 않아요`. This is important because the calculator is opened from
     a live workout and users might expect a weight change to apply.
4. **Equipment summary**:
   - `Bar` row with the selected bar name and weight, and `Change` / `변경`.
   - `Plates` row with count summary and `Edit` / `장비 설정`, plus source caption:
     `Typical gym setup` / `일반 헬스장 기준` until the user edits, then `My equipment` /
     `내 장비`.
   - Changing the bar here updates the default bar for the profile (state this
     implicitly by persisting it; reopening uses the same bar). The plate result
     recalculates immediately.
5. **Done** button at the bottom. Changes to the target are temporary; equipment
   changes are saved immediately.

Result states and copy:

| State | Condition | Result block | Copy (EN / KO) |
| --- | --- | --- | --- |
| Exact | Combination equals target | Primary result | `Exact` / `정확히 맞음` |
| Closest | Exact impossible, at least one candidate exists | Warning result + lower/upper chips | `Closest you can load` / `가장 가까운 무게`; `{delta} below target` / `목표보다 {delta} 적음`; `{delta} above target` / `목표보다 {delta} 많음` |
| Bar only | Target equals bar weight | Bar result, no plates | `Bar only — no plates needed` / `바만 사용 — 플레이트가 필요 없어요` |
| Below bar | Target is less than bar weight | Error under the target field; bar weight still shown | `Target is lighter than the {bar} bar.` / `목표 무게가 바 무게({bar})보다 가벼워요.` |
| No plates | All plate counts are 0 pairs | Empty inventory prompt | `No plates in My equipment. Add plates to calculate.` / `내 장비에 플레이트가 없어요. 플레이트를 추가해 주세요.` (button: `Edit equipment` / `장비 설정`) |
| Above max | Target is heavier than bar + all owned plates | Closest lower candidate only | `With your plates, the most you can load is {max}.` / `가진 플레이트로는 최대 {max}까지 올릴 수 있어요.` |
| Many plates | Several plates on one side | No extra state needed | Use the normal result; the plate diagram wraps or scrolls sideways with the per-side count text always shown. |

### My equipment editor

```
┌──────────────────────────────────────────────┐
│ ←  My equipment                      Done    │
│                                              │
│ Unit: kg · change in Settings                │
│                                              │
│ BAR                                          │
│  ◉ Olympic bar                20 kg   Edit   │
│  ○ 15 kg bar                  15 kg   Edit   │
│  + Add bar                                   │
│                                              │
│ PLATES                                       │
│ Pairs you can put on one side.               │
│ 1 pair = 2 plates. The calculator never      │
│ uses more.                                   │
│                                              │
│  25 kg      [−]  2  [+]      2 pairs · 4 plates│
│  20 kg      [−]  2  [+]      2 pairs · 4 plates│
│  15 kg      [−]  1  [+]      1 pair · 2 plates │
│  10 kg      [−]  2  [+]      2 pairs · 4 plates│
│  5 kg       [−]  1  [+]      1 pair · 2 plates │
│  2.5 kg     [−]  1  [+]      1 pair · 2 plates │
│  1.25 kg    [−]  1  [+]      1 pair · 2 plates │
│  + Add plate size                            │
│                                              │
│  Reset to typical gym                        │
│  Saved on this device. Included in backups.  │
└──────────────────────────────────────────────┘
```

Behavior:

- **Unit:** the editor edits the profile for the app's current weight unit. Show
  `Unit: kg · change in Settings` / `단위: kg · 설정에서 변경`. Do not convert a 20 kg bar
  into 44.1 lb when the user switches units; keep a separate profile per unit (see
  Data rules).
- **Bars:** a radio list to choose the default bar, with the weight on the right and
  `Edit` for custom bars. Standard presets: Olympic bar (20 kg / 45 lb) and 15 kg / 35 lb
  bar. `Add bar` opens a small dialog with `Name (optional)` and `Weight` and adds a
  custom bar. There is always at least one bar, and the default bar cannot be deleted
  unless another bar exists. A 0 kg bar is not offered in v1 because the calculator is
  symmetric and a "no bar" mode would imply machine support that is out of scope.
- **Plates:** list standard sizes for the unit (kg: 25, 20, 15, 10, 5, 2.5, 1.25; lb:
  45, 35, 25, 10, 5, 2.5), then any custom sizes sorted heavy to light. Each row has a
  `−` / value / `+` stepper from 0 to 10 pairs, plus a plain-language conversion
  `N pairs · 2N plates`. A count of 0 shows the row dimmed but still editable, meaning
  "not available"; this is easier than a separate enable switch.
- **Add plate size** opens a dialog with `Weight` and `Pairs per side`, validates a
  positive weight and a count from 0 to 10, and rejects a duplicate size (including a
  duplicate of a standard size) with an inline message. Custom sizes can be removed
  with a delete icon; standard sizes are disabled by setting them to 0 pairs.
- **Reset to typical gym** asks for confirmation (`Reset plates and bars to the typical
  gym setup?` / `일반 헬스장 기본 장비로 되돌릴까요?`) and restores the default bar and
  plate counts for the current unit.
- **Saving:** every change saves immediately, like other Settings controls. The top
  **Done** button closes the editor. No separate Save button means no lost edits when
  the user backs out; if desired, show a short confirmation when the editor closes
  after changes.
- **First use:** the calculator opens with the typical gym profile and shows `Typical
  gym setup` next to the Edit action, so a user with limited plates knows to customize
  before trusting the output.

### Default "typical gym" profiles

Each count is **pairs per side**, so 2 pairs = 4 physical plates.

| Unit | Default bar | Default plates (pairs per side) | Max per side | Max total |
| --- | --- | --- | --- | --- |
| kg | Olympic 20 kg | 25 × 2, 20 × 2, 15 × 1, 10 × 2, 5 × 1, 2.5 × 1, 1.25 × 1 | 133.75 kg | 287.5 kg |
| lb | Olympic 45 lb | 45 × 2, 35 × 1, 25 × 2, 10 × 2, 5 × 1, 2.5 × 1 | 202.5 lb | 450 lb |

These defaults cover common 5×5 working weights and match the full standard plate sets
used today, so users who never open My equipment still get a sensible result. They are
not a claim about every gym; the Edit action is directly on the calculator.

### Calculation rules

1. **Target includes the bar.** Subtract the selected bar from the target and divide by
   two to get the per-side target. If target < bar, show the below-bar message. If
   target = bar, show "Bar only".
2. **Bounded by owned pairs.** Only plates with a count above 0 can be used, and each
   size can appear at most its pair count per side. Do not reuse a plate size beyond
   the owned count.
3. **Search, do not greedily take the largest plate.** Use a bounded search over the
   per-side totals (for example dynamic programming on reachable per-side sums, or DFS
   with memoization by plate index and remaining counts). The state space is tiny: at
   most about 10 sizes and 10 pairs, with practical targets below a few hundred kg.
   This finds exact combinations that greedy misses, such as bar 20 kg, target 100 kg
   (40 kg per side), with 25 kg × 1 pair and 20 kg × 2 pairs: the answer is 20 + 20 kg,
   not 25 kg plus an unloadable 15 kg remainder.
4. **Prefer simple loading on ties.** When several combinations give the same total,
   prefer fewer plates, then heavier plates first. Output the per-side list in loading
   order: heaviest nearest the bar, smallest at the sleeve end.
5. **When no exact combination exists,** find two candidates from the same bounded
   search:
   - **Closest below:** the largest loadable total strictly less than the target.
   - **Next above:** the smallest loadable total strictly greater than the target.
   Pick the smaller absolute difference as the selected default. On an equal
   difference, prefer the lower weight (never overshoot by default). If only one
   direction exists (for example the target is above the maximum loadable weight),
   show only that candidate. Do not round the target or hide the difference.
6. **Use exact arithmetic in the display unit.** Do rule math in integer thousandths
   of the profile's display unit (or an equivalent fixed-point representation), not in
   floating-point kg. A 45 lb plate is a nominal 45 lb plate; do not convert it to
   20.411 kg and back. Results show up to two decimals with trailing zeros trimmed
   (for example `67.5 kg`, `70 lb`, `1.25 kg`), using an exact formatter that does not
   snap to the 2.5 kg / 5 lb progression step.
7. **Result shape.** `PlateResult` should carry enough to render the UI without
   recomputing: status (`EXACT`, `CLOSEST`, `BAR_ONLY`, `BELOW_BAR`, `NO_PLATES`,
   `ABOVE_MAX`), selected total, bar weight, per-side plates in loading order, and
   optional lower/upper candidates. The current `leftoverKg` field is no longer the
   right model for the UI.

Worked examples for tests:

| Target | Bar | Available pairs per side | Expected |
| --- | --- | --- | --- |
| 67.5 kg | 20 kg | default kg profile | Exact: per side 20 + 2.5 + 1.25 kg; total 67.5 kg |
| 100 kg | 20 kg | 25 kg × 1, 20 kg × 2 | Exact: per side 20 + 20 kg; greedy fails here, bounded search succeeds |
| 67.5 kg | 20 kg | 20 kg × 1, 5 kg × 1 | Closest below 60 kg (−7.5 kg); next above 70 kg (+2.5 kg); selected 60 kg |
| 47.5 kg | 20 kg | default kg profile | Per side 10 + 2.5 + 1.25 kg; `1.25` is displayed as `1.25`, not `2.5` |
| 20 kg | 20 kg | any | Bar only, no plates |
| 15 kg | 20 kg | any | Below bar; error message names the 20 kg bar |
| 400 kg | 20 kg | default kg profile | Above max; message shows 287.5 kg maximum |
| 45 lb | 45 lb | default lb profile | Bar only |
| 95 lb | 45 lb | default lb profile | Exact: per side 25 lb; total 95 lb |

### Data, storage, and backup rules

- Keep **one equipment profile per weight unit** (`kg` and `lb`). Each profile holds:
  - the chosen default bar (id),
  - a non-empty list of bars (`id`, optional name, weight in that unit; standard bars
    are seeded as Olympic 20 kg / 45 lb and 15 kg / 35 lb),
  - a list of plate sizes (`weight` in that unit, `pairsPerSide` from 0 to 10; standard
    sizes seeded as in the table above).
  - custom bars and plate sizes are part of the same lists, so no separate code path is
    needed.
- Store profiles with the other settings so they load with `UserSettings` and are
  written by the same save path. A JSON string per unit (encoded/decoded by a small
  codec) is enough; no database migration is needed.
- Sanitize on load: clamp pair counts to 0..10, drop non-positive weights, merge
  duplicate plate weights (keep the larger count), guarantee at least one bar, and
  fall back to the typical profile if decoding fails. A failed decode must not crash or
  block the app.
- Add the equipment profiles to `BackupSettingsCodec` under a new key (for example
  `equipment`). Old backups without the key import with the typical defaults. Backups
  with invalid or missing bars/plates are sanitized by the same rules.
- Do not change existing backup keys or data names (`periodicDeloadEnabled`,
  `recoveryWeek`) when renaming UI copy. Old backups stay compatible.
- No account or network sync. The editor footer says the data is saved on this device
  and included in backups.

### Accessibility and interaction details

- **Bottom sheet:** use a Material 3 modal bottom sheet. Its initial height should show
  the title and the result without scrolling. Content scrolls inside when the font is
  large, the target field raises the keyboard, or the plate diagram is tall. Add a
  visible **Done** button and support Back, so dragging is never required to close.
- **Touch targets:** every stepper, chip, radio row, and button is at least 48×48 dp.
  Label steppers with both the plate size and the action, for example
  `Decrease 20 kg pairs` / `20 kg 플레이트 한 쪽 개수 줄이기`, and expose the current
  value in the label or state description (`2 pairs`).
- **One result announcement:** group the status, total, bar line, and per-side list into
  one semantics node so TalkBack reads it once ("Closest you can load. 60 kilograms,
  7.5 kilograms below target. Bar 20 kilograms. Per side: 20 kilograms."). The plate
  drawing is decorative for accessibility once the text list is present. When the
  target changes, announce the new result after the value is committed (IME action,
  focus change, or step button press), not on every digit typed.
- **Not color alone:** exact uses a check icon plus `Exact`; closest uses a warning icon
  plus `Closest you can load` and the signed delta. Plate sizes use height, weight text,
  and outline, not color alone. Check contrast in light and dark themes.
- **Large text:** avoid fixed heights on the result block and equipment rows. The plate
  diagram can shrink or hide above a large font scale, but the status, total, and
  `Per side:` text list must remain. Long lists (many plates) wrap the text line and let
  the sheet scroll.
- **Number entry:** numeric keyboard with a decimal key; accept both `.` and locale
  decimal comma; reject letters, negative values, and more than two decimals. The
  `−` / `+` buttons remain the easiest one-handed path. `Done` submits the field.
- **No accidental workout changes:** the target field only drives the calculator.
  Changing the target, bar, or inventory never edits the active workout's weight,
  sets, or history. The bar selector in the sheet is remembered as the default bar for
  future calculations; equipment edits are immediate.
- **Empty and extreme states:** if every plate count is 0, show the edit prompt rather
  than an empty diagram. If a target is far above the maximum, show the maximum clearly
  and cap the diagram/scroll; never draw dozens of off-screen plates.

### New and changed string keys

Replace the current `plate_*` leftover string with the result-state strings below.
Keep existing keys where the meaning is unchanged (`workout.plate_calculator`,
`workout.plate_bar`, `workout.plate_per_side`). English and Korean are built in;
Vietnamese ships as a downloadable pack, so all three JSON files need the same keys and
the existing key-parity test must stay green. Vietnamese wording below is a starting
point and needs a native check.

| Key (suggested) | English | Korean | Vietnamese (draft) |
| --- | --- | --- | --- |
| `workout.plate_exact` | `Exact` | `정확히 맞음` | `Chính xác` |
| `workout.plate_closest` | `Closest you can load` | `가장 가까운 무게` | `Mức gần nhất có thể lắp` |
| `workout.plate_below_target` | `{delta} below target` | `목표보다 {delta} 적음` | `Thấp hơn mục tiêu {delta}` |
| `workout.plate_above_target` | `{delta} above target` | `목표보다 {delta} 많음` | `Cao hơn mục tiêu {delta}` |
| `workout.plate_bar_only` | `Bar only — no plates needed` | `바만 사용 — 플레이트가 필요 없어요` | `Chỉ dùng đòn — không cần đĩa` |
| `workout.plate_below_bar` | `Target is lighter than the {bar} bar.` | `목표 무게가 바 무게({bar})보다 가벼워요.` | `Mục tiêu nhẹ hơn đòn {bar}.` |
| `workout.plate_no_plates` | `No plates in My equipment. Add plates to calculate.` | `내 장비에 플레이트가 없어요. 플레이트를 추가해 주세요.` | `Chưa có đĩa trong thiết bị của tôi. Hãy thêm đĩa để tính.` |
| `workout.plate_above_max` | `With your plates, the most you can load is {max}.` | `가진 플레이트로는 최대 {max}까지 올릴 수 있어요.` | `Với số đĩa hiện có, mức tối đa là {max}.` |
| `workout.plate_target_label` | `Target weight` | `목표 무게` | `Mức tạ mục tiêu` |
| `workout.plate_includes_bar` | `Includes bar` | `바 무게 포함` | `Đã tính đòn` |
| `workout.plate_working_weight` | `Working weight {weight}` | `오늘 운동 무게 {weight}` | `Mức tạ hôm nay {weight}` |
| `workout.plate_reset_target` | `Reset` | `되돌리기` | `Đặt lại` |
| `workout.plate_no_weight_change` | `Does not change your workout weight` | `운동 무게는 바뀌지 않아요` | `Không thay đổi mức tạ của buổi tập` |
| `workout.plate_total` | `Total {weight}` | `총 {weight}` | `Tổng {weight}` |
| `workout.plate_bar_row` | `Bar` | `바` | `Đòn` |
| `workout.plate_equipment_typical` | `Typical gym setup` | `일반 헬스장 기준` | `Thiết bị phòng gym tiêu chuẩn` |
| `workout.plate_equipment_mine` | `My equipment` | `내 장비` | `Thiết bị của tôi` |
| `workout.plate_edit_equipment` | `Edit equipment` | `장비 설정` | `Cài thiết bị` |
| `equipment.title` | `My equipment` | `내 장비` | `Thiết bị của tôi` |
| `equipment.unit_note` | `Unit: {unit} · change in Settings` | `단위: {unit} · 설정에서 변경` | `Đơn vị: {unit} · đổi trong Cài đặt` |
| `equipment.bars` | `Bar` | `바` | `Đòn` |
| `equipment.add_bar` | `Add bar` | `바 추가` | `Thêm đòn` |
| `equipment.bar_name` | `Name (optional)` | `이름 (선택)` | `Tên (không bắt buộc)` |
| `equipment.weight` | `Weight` | `무게` | `Trọng lượng` |
| `equipment.plates` | `Plates` | `플레이트` | `Đĩa tạ` |
| `equipment.pairs_help` | `Pairs you can put on one side. 1 pair = 2 plates. The calculator never uses more.` | `한쪽에 끼울 수 있는 쌍을 입력하세요. 1쌍 = 플레이트 2장이며, 계산기는 그 이상 사용하지 않아요.` | `Nhập số cặp có thể lắp mỗi bên. 1 cặp = 2 đĩa. Máy tính không dùng quá số này.` |
| `equipment.pairs_summary` | `{pairs} pairs · {plates} plates` | `{pairs}쌍 · {plates}장` | `{pairs} cặp · {plates} đĩa` |
| `equipment.pair_summary_one` | `1 pair · 2 plates` | `1쌍 · 2장` | `1 cặp · 2 đĩa` |
| `equipment.add_plate` | `Add plate size` | `플레이트 추가` | `Thêm cỡ đĩa` |
| `equipment.pairs_per_side` | `Pairs per side` | `한쪽 쌍 수` | `Số cặp mỗi bên` |
| `equipment.remove` | `Remove {weight}` | `{weight} 삭제` | `Xóa {weight}` |
| `equipment.reset` | `Reset to typical gym` | `일반 헬스장 기본 장비로 되돌리기` | `Đặt lại thiết bị phòng gym tiêu chuẩn` |
| `equipment.reset_confirm` | `Reset plates and bars to the typical gym setup?` | `일반 헬스장 기본 장비로 되돌릴까요?` | `Đặt lại đĩa và đòn về thiết bị phòng gym tiêu chuẩn?` |
| `equipment.duplicate_plate` | `This plate size already exists.` | `이미 있는 플레이트 무게예요.` | `Cỡ đĩa này đã có.` |
| `equipment.invalid_value` | `Enter a weight above 0 and up to 2 decimals.` | `0보다 큰 무게를 소수 둘째 자리까지 입력하세요.` | `Nhập trọng lượng lớn hơn 0, tối đa 2 chữ số thập phân.` |
| `equipment.saved_note` | `Saved on this device. Included in backups.` | `기기에 저장되며 백업에 포함됩니다.` | `Lưu trên thiết bị. Có trong bản sao lưu.` |
| `settings.plate_calculator` | `Plate calculator` | `플레이트 계산기` | `Máy tính đĩa tạ` |
| `settings.plate_calculator_summary` | `{bar} · {sizes} plate sizes` | `{bar} · 플레이트 {sizes}종` | `{bar} · {sizes} cỡ đĩa` |

Also update in the three packs: `periodization.*` strings listed in the vocabulary table,
`settings.periodization*` strings, and `periodization.preset_deload`. Remove
`periodization.start_early` and `periodization.start_early_action` or repoint them to
the new labels; do not leave unused recovery-week wording in the packs.

## Implementation plan

No training-engine or data-migration logic is needed for the terminology and layout
changes. Plate equipment is additive and keeps today's default results.

### Phase 1: Copy and terminology

Files: `language-pack/en/en.json`, `language-pack/ko/ko.json`,
`language-pack/vi/vi.json`, and user-facing copy sections in `docs/periodization.md`.

- Rename recovery-week labels to deload wording in all locations (Workout, Programs,
  Settings, intro dialog, summary, rules, confirmations, calendar legend).
- Fix the early-deload dialog to name the skipped workouts and the resulting cycle.
- Replace ambiguous `Recovery week {current}/{total}` with completed-count wording.
- Update the settings description to say plainly that a deload week is a training week,
  not a rest week.
- Keep existing data keys and test fixtures unchanged.

### Phase 2: Workout tab layout

Files: `ui/WorkoutScreen.kt`, `ui/PeriodizationUi.kt` (and a small `WeekStrip` header
change in `WorkoutScreen.kt`).

- Move the weekly count and days left into the Week strip header; remove the duplicate
  weekly-goal box from the cycle card.
- Replace the large training-phase `PeriodizationCard` with the compact two-line strip
  and expandable details. Keep the deload and complete states as compact surfaces.
- Move the early-end action inside expanded details and use the new confirmation copy.
- Remove the compact rule line/card from the Workout tab (both with planned deload on
  and off). Programs keeps the plain-language rules.
- Add the docked bottom action bar with reserved content space for the inactive
  workout state; remove the in-list Start button. Keep the active-workout finish
  button and rest timer unchanged.
- Check the deload active banner uses the completed count and compact copy.
- No changes to `PeriodizationCalculator` rules, targets, or stored data.

### Phase 3: Plate core, data, and backup

Files: `core/Calculator.kt`, `data/SettingsStore.kt`, `data/BackupSettingsCodec.kt`,
`ui/FreeLiftViewModel.kt`, plus new unit tests.

- Add `EquipmentProfile`, `BarOption`, and `PlateStock` models with kg and lb typical
  defaults and sanitization.
- Replace greedy `PlateCalculator.calculate` with the bounded solver and result model
  (exact, closest below/above, bar only, below bar, no plates, above max).
- Use exact display formatting (up to two decimals) instead of `WeightMath.format`'s
  step rounding for plate results and deltas.
- Persist the two profiles in settings; expose view-model state/actions for editing
  equipment, choosing the default bar, and resetting to typical defaults.
- Add equipment to `BackupSettingsCodec`; import old backups with defaults.
- Unit tests: all worked examples above, limited-stock greedy counterexample, odd
  edge values, kg/lb separation, 1.25 kg and 2.5 lb display formatting, solver tie
  breaks, sanitization, backup round-trip, and old-backup fallback.

### Phase 4: Plate UI, settings entry, and polish

Files: `ui/WorkoutScreen.kt` (replace the `AlertDialog` with the bottom sheet), new
`ui/EquipmentUi.kt` (calculator sheet + equipment editor), `ui/SettingsScreen.kt`.

- Build the result-first calculator sheet with target field/steppers, bar selector,
  exact per-side diagram and text list, selectable closest candidates, and equipment
  summary row.
- Build the My equipment editor with bar radio list, custom bar dialog, plate pair
  steppers, add-plate dialog, validation, reset confirmation, and auto-save.
- Add the **Plate calculator** section to Settings with current summary and the same
  editor.
- Add accessibility semantics, large-font layout checks, and the new strings in all
  three packs.
- Update `docs/features.md`, `docs/periodization.md` status, the Wiki user guide
  (English and Korean) and screenshots after implementation.

### Acceptance checklist for the plate calculator

- With default kg equipment, 67.5 kg with a 20 kg bar returns an exact result of
  20 + 2.5 + 1.25 kg per side.
- With only 25 kg × 1 pair and 20 kg × 2 pairs, 100 kg with a 20 kg bar returns
  exact 20 + 20 kg per side.
- With only 20 kg × 1 pair and 5 kg × 1 pair, 67.5 kg with a 20 kg bar shows closest
  60 kg (−7.5 kg) and next 70 kg (+2.5 kg), with 60 kg selected by default.
- A 1.25 kg plate is shown as `1.25 kg`, never rounded to `2.5 kg`.
- Target below the bar says the bar weight; target equal to the bar says bar only.
- Changing equipment updates the result immediately and never changes the active
  workout's working weight.
- Equipment survives an app restart, exports to a backup, imports back, and an old
  backup without equipment loads with typical defaults.
- Switching kg/lb in Settings uses the matching profile without converting plate
  sizes.
- The calculator can be reached from the active exercise and edited from both the
  calculator and Settings.
- TalkBack reads one complete result; the sheet can be operated without dragging and
  without scrolling at default font on a 360×800 dp screen.

## Decisions to confirm before implementation

These are the recommended defaults. None blocks starting Phase 1 once accepted.

1. **Terminology:** English `deload week` / `planned deload`; Korean `디로드 주` /
   `계획된 디로드` with the plain descriptor `가볍게 회복하는 주`; Vietnamese
   `tuần giảm tải` pending a native check. If Korean beginners remain a concern, keep
   the descriptor visible on the Workout strip and in the intro dialog rather than
   reverting the name to `회복 주`.
2. **Cycle vs block:** use `Cycle` / `사이클` in all UI copy so `Block 1` and `새 주기`
   do not collide. Internal code and `docs/periodization.md` can keep "block" as the
   technical term.
3. **Start button scope:** only the pre-workout Start action is docked in Phase 2. The
   in-workout Finish button and rest timer stay as they are.
4. **Calculator target write-back:** the target field is calculator-only in v1. If users
   later want it, add an explicit `Use as working weight` action that respects the
   existing deload weight-adjust lock, not an implicit change.
5. **Equipment profiles:** one profile per unit in v1; named per-gym profiles, collars,
   and single-side/machine mode are later additions.
6. **Default plate counts:** the typical gym table above (kg max 287.5 kg, lb max
   450 lb) is the starting inventory until the user edits it.
7. **Old wording in docs:** once the UI changes, update the user-facing copy sections
   in `docs/periodization.md`; the historical research notes can keep the old working
   title for context.

## Sources

### Terminology and training practice

- Bell et al., "Integrating Deloading into Strength and Physique Sports Training
  Programmes: An International Delphi Consensus Approach" —
  https://pmc.ncbi.nlm.nih.gov/articles/PMC10511399
- Frontiers in Sports and Active Living, survey of coaches on deloading —
  https://www.frontiersin.org/journals/sports-and-active-living/articles/10.3389/fspor.2022.1073223/full
- Cleveland Clinic, "Why You Should Have a Deload Week" (deload week vs rest week) —
  https://health.clevelandclinic.org/deload-week
- StrongLifts Support, "Progression Settings: Increments, Deload, Frequency" —
  https://support.stronglifts.com/article/71-progression
- r/Fitness, "Question about deloads - volume vs intensity" —
  https://www.reddit.com/r/Fitness/comments/70be1j/question_about_deloads_volume_vs_intensity_which/
- r/Stronglifts5x5, "When to deload" —
  https://www.reddit.com/r/Stronglifts5x5/comments/1h4imea/when_to_deload
- Starting Strength Forums, "Frequency of a Deloading week" —
  https://startingstrength.com/resources/forum/general-q-and-a/29963-frequency-deloading-week.html
- StrongFirst Forums, "Active Rest and Deload Weeks" —
  https://www.strongfirst.com/community/threads/active-rest-and-deload-weeks.20957

### Korean and Vietnamese terms

- HAID Glossary, "디로드 주간" — https://haid.app/ko/glossary/deload
- Fight Pain, 디로드 주간 근거 —
  https://fightpain.co.kr/strength/deload-week-evidence
- Workout in Gym, "디로드 주간 vs 완전 휴식 주간" —
  https://workoutingym.com/ko/articles/deload-vs-rest-week-recovery-strategy
- SteelFit, "디로드 주간: 일부러 쉬어가야 더 강해지는 이유" —
  https://smthspecial.com/posts/deload-week-guide
- GymiaFit, "디로드 주" — https://gymia.fit/ko/blog/deload-weeks-explained
- Fit QPX, 디로드 시점과 방법 — https://fit.qpx.kr/knowledge/deload-when-and-how
- Namu Wiki, "웨이트 트레이닝" (디로딩 usage) —
  https://namu.wiki/w/%EC%9B%A8%EC%9D%B4%ED%8A%B8%20%ED%8A%B8%EB%A0%88%EC%9D%B4%EB%8B%9D
- Kim Phu, "Deload là gì? Tuần giảm tải" — https://www.kimphu.com.vn/blogs/deload-la-gi
- GymLab, "Deload là gì" — https://gymlab.vn/deload-la-gi

### Plate calculator equipment patterns

- StrongLifts Support, "How do I use the plate calculator and set my plates?" —
  https://support.stronglifts.com/article/154-plate-calculator
- Hevy Support, "How to use the Plate Calculator, Logging and Adding Custom Plates and
  Bars" —
  https://help.hevyapp.com/hc/en-us/articles/34518876511383-How-to-use-the-Plate-Calculator-Logging-and-Adding-Custom-Plates-and-Bars
- Fitbod Support, "Plate Calculator" —
  https://help.fitbod.me/hc/en-us/articles/360007700013-Plate-Calculator
- Plates, "Plate Calculator" feature page (per-gym inventory, bar presets, quantity
  limits) — https://myplates.app/features/plate-calculator
- Stronger app, "Barbell Weight Calculator" (pairs per side, bar presets, optional
  plate sizes) — https://www.strongermobileapp.com/tools/barbell-weight-calculator
- GymPlate Calc (closest under/over, no silent rounding) — https://gymplatecalc.com/
- LiftGauge, "Barbell Plate Calculator" (bounded inventory, nearest/floor/ceiling
  modes) — https://liftgauge.com/plate-calculator
- Plates, "Plates vs Hevy vs Strong barbell plate calculator comparison" —
  https://useplates.com/blog/plates-vs-hevy-vs-strong-barbell-plate-calculator-comparison

### Mobile layout and accessibility

- Material Design 3, "Bottom sheets – Guidelines" —
  https://m3.material.io/components/bottom-sheets/guidelines
- Material Design 3, "Bottom sheets – Accessibility" —
  https://m3.material.io/components/bottom-sheets/accessibility
- Material Design 3, "Chips – Accessibility" —
  https://m3.material.io/components/chips/accessibility
- Nielsen Norman Group, "Scrolling and Attention" (keep major CTAs above the fold) —
  https://www.nngroup.com/articles/scrolling-and-attention
- UK Government Digital Service, "Sticky elements: functionality and accessibility
  testing" —
  https://technology.blog.gov.uk/2018/05/21/sticky-elements-functionality-and-accessibility-testing
- W3C WAI, "C43: Using CSS scroll-padding to un-obscure content" —
  https://www.w3.org/WAI/WCAG22/Techniques/css/C43
- Barra, "Persistent mobile actions without covering content" (reserved space vs
  overlay) — https://www.barra.ai/blog/persistent-mobile-actions-without-covering-content
