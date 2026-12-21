# Guidance and level system design

Status: implemented (P0 and the program cleanup; see section 11).

This document designs an RPG-like guidance layer for FreeLift:

- show the user a direction: what to do next and why;
- show a strength level (beginner, intermediate, advanced) based on logged lifts and body data;
- show how far the next level is;
- keep the program editor available for users who want their own plan;
- remove or merge UI that does not serve this goal;
- fit everything into the current four tabs: Workout, Programs, History, Settings.

The app stays local-first, offline-friendly, and free of accounts, ads and leaderboards.

## 1. What research says

### 1.1 Strength standards are comparisons, not one universal scale

"Beginner / intermediate / advanced" has no single scientific definition. The main published standards use different methods:

| Source | What its levels mean | Limit |
|---|---|---|
| [Strength Level](https://strengthlevel.com/strength-standards) | Community-submitted lifts, compared by exercise, sex, bodyweight and age. In 2026 it cites 195,513,376 lifts from 27,893,268 users. | Logging population, not a representative sample of all adults. |
| [ExRx / Lon Kilgore performance standards](https://exrx.net/Testing/Weightlifting/StrengthStandards) | Performance targets by sex and bodyweight. ExRx describes Novice as up to several months of training, Intermediate as up to a couple of years, Advanced as multiple years. | Broad training-time descriptions; values are performance benchmarks, and ExRx says they "should not be confused with strength norms". Technique rules apply (for example squat below parallel). |
| [Symmetric Strength standards](https://symmetricstrength.com/standards) | A formula converts lifts to an implied total and applies Wilks-based, sex-specific and age adjustments. | Formula model, not sampled percentiles. |

Source-specific reference values (1RM, male):

| Lift | ExRx 18–39, 82 kg (181 lb): Novice → Intermediate → Advanced | Strength Level male 180 lb: Beginner → Novice → Intermediate → Advanced |
|---|---|---|
| Squat | 100 → 122 → 168 kg (220 → 270 → 370 lb) | 169 → 228 → 298 → 377 lb |
| Bench press | 75 → 91 → 125 kg (165 → 200 → 275 lb) | — |
| Deadlift | 125 → 143 → 200 kg (275 → 315 → 440 lb) | 201 → 268 → 348 → 438 lb |
| Overhead press | 50 → 64 → 75 kg (110 → 140 → 165 lb) | — |

Female ExRx values are about 60% of male values at the same bodyweight (for example squat 148 lb: 65/120/140/185/230 lb for male 100/190/230/315/410 lb). Age bands lower the values for older adults.

What this means for the product:

- Never call a level "top X%" unless the cited source establishes that percentile.
- Show the standard, its inputs and that the value is an estimate.
- Do not use body composition (BMI, waist, body fat) in the level. The [CDC](https://www.cdc.gov/bmi/about/index.html) states BMI does not distinguish fat, muscle and bone. Height is not needed for a strength comparison and is not collected.
- Changing bodyweight changes the comparison, not the person's history. Say this in the UI.

### 1.2 Strength level and training stage are different things

- A standards rank compares an estimated 1RM against bodyweight, sex and age.
- A training stage describes how a person progresses: session to session (novice), weekly (intermediate), or in blocks/cycles (advanced). The [ACSM position stand (2009)](https://pubmed.ncbi.nlm.nih.gov/19204579/) describes novice, intermediate and advanced training status and recommends different loading and frequency; it is a coaching heuristic, not a cutoff rule.
- A 2017 paper notes that strength alone "cannot separate those who are 'trained' from those who are 'untrained'" and recommends training time and modality as primary criteria ([Buckner et al., 2017](https://onlinelibrary.wiley.com/doi/10.1002/mus.25461)).
- FreeLift already has a roadmap with three stages (beginner 5×5, Madcow, advanced cycle). The roadmap intro already says the stage "is not a strength grade".

The design keeps both, but separates their names and roles:

| Concept | Korean name | Question it answers | Where it lives |
|---|---|---|---|
| Strength level | 근력 레벨 (초급자 / 중급자 / 상급자) | "How strong am I now, and how far is the next level?" | Guide card on Workout, Level card on History, level detail |
| Roadmap stage | 진행 단계 (1단계 입문 · 2단계 매주 · 3단계 주기) | "How often should I add weight, and with which program?" | Roadmap on Programs, one line on Workout guide card |
| Program | 프로그램 | "Which exercises, sets and reps today?" | Programs (including edit) |

### 1.3 Guideline and safety evidence

- [WHO 2020](https://iris.who.int/server/api/core/bitstreams/faa83413-d89e-4be9-bb01-b24671aef7ca/content): adults should do muscle-strengthening activity on two or more days per week. A 5×5 plan exceeds this minimum; it is not the only valid plan.
- ACSM (2009): for novices, about 8–12RM loads; increase load by 2–10% when the person can do one or two reps beyond the target; 2–3 sessions per week for novices, 3–5 minutes rest for heavy sets.
- "Three failures then −10%" is a StrongLifts rule, not a universal threshold.
- Ordinary sets should not require failure. Leave reps in reserve. The app already records failures; it should not push users to chase level by training through pain.
- Stop for sharp pain, dizziness or unusual symptoms; an app cannot give medical clearance. Show a short safety note in the level detail and keep the onboarding note for minors.

### 1.4 Gamification that helps and does not pressure

- Self-determination theory: competence, autonomy and relatedness support motivation. Achievement mechanics can support competence ([sport-app study, 2020](https://www.emerald.com/insight/content/doi/10.1108/ejmbe-09-2019-0163/full/html)), but rigid streaks can hurt autonomy and enjoyment ([review, 2024](https://academic.oup.com/iwc/article/38/3/394/7670669)).
- Runners reported exercising when they did not want to just to keep a streak ([JAMS, 2023](https://link.springer.com/article/10.1007/s11747-023-00944-4)). Competition gamification raised stress in a fitness-app experiment ([2024](https://www.emerald.com/insight/content/doi/10.1108/k-03-2024-0792/full/html)). More gamification features are not automatically better ([Frontiers, 2025](https://www.frontiersin.org/journals/psychology/articles/10.3389/fpsyg.2025.1671543/full)).
- Design rules: reward controllable actions (completed sessions, deloads, returning after a break, personal records), use weekly consistency rather than unbroken daily streaks, never remove a level or XP, no leaderboards, and keep the mechanics small.

## 2. What the app has today

### 2.1 Data

- `UserProfile`: age, sex, bodyweight, height (stored but always 0; never asked), experience, recent 10RM lifts. Collected in onboarding only. There is no way to edit it later.
- Profile is stored and backed up (`AppDataCodec`, backup codec). No schema change is needed for age, sex and bodyweight.
- `HistoryStats.estimateOneRepMax`: Epley, `weight × (1 + reps / 30)`. Used for the chart metric and Big 3.
- `StartingWeightCalculator`: suggests starting weights from bodyweight, experience, sex and age factors.
- Failure rules: linear 5×5 adds weight after success and lowers a lift by 10% after 3 consecutive failures; weekly/cycle programs use weekly logic.

### 2.2 Screens

| Tab | Current content | Problem for the new goal |
|---|---|---|
| Workout (before start) | Week strip, compact Roadmap card, starter Cycle card, Periodization card, next-workout header, exercise preview cards | Too many stacked guide cards; none shows a strength level; roadmap and training rules are split across cards. |
| Workout (during) | Sets, rest timer, warm-up and plate calculators | Good as is. No new UI needed. |
| Programs | Roadmap card, active program card, day cards, periodization/preset section, browse, editor | Editing is present and good. Stage rule text and preset lists are long and can contradict the active program (see `docs/training-layers-review.md`). |
| History | Hero stats, Big 3 card, weekly report, graph preview, goals, calendar, badges, session list | Seven cards before the session list. Badges, Big 3 and hero stats overlap with a level surface. |
| Settings | Language, units, rest, feedback, warm-up, schedule, plate calculator, reminder, weights, backup, reset | No profile section, so body data cannot change after onboarding. |

## 3. Level model

One module, `StrengthLevel`, produces:

- rank: beginner / intermediate / advanced (초급자 / 중급자 / 상급자);
- overall progress toward the next rank (0–100%);
- one row per lift: best estimated 1RM, current strength ratio, progress, and kilograms to the next rank;
- evidence flag: estimate from starting weights, recorded, or not enough data.

### 3.1 Lifts and evidence

- Four lifts: squat, bench press, deadlift, overhead press. The barbell row and custom exercises are not in the level.
- Evidence per lift: best successful work set in history. Exclude failed entries. Cap reps at 10 in the Epley estimate (`min(reps, 10)`), because higher reps inflate the estimate.
- A lift with no successful recorded set does not count as zero until the user has started recording. Excluded lifts are left out of the average. Rank needs at least two lifts with evidence.
- First run (no history yet): use the current working weights (from onboarding or later edits) and mark the result "예상" (estimate). Each lift switches to "기록" (recorded) after its first successful set.
- The level never decays: use the lifetime best estimated 1RM per lift. A break does not lower the level.

### 3.2 Thresholds (proposal)

Baseline: male, age 18–39, multiplier of bodyweight for an estimated 1RM. Values are rounded from the ExRx 18–39 tables above at about 82 kg.

| Lift | Intermediate threshold | Advanced threshold |
|---|---:|---:|
| Squat | 1.50 × bodyweight | 2.00 × bodyweight |
| Bench press | 1.10 × bodyweight | 1.40 × bodyweight |
| Deadlift | 1.75 × bodyweight | 2.40 × bodyweight |
| Overhead press | 0.70 × bodyweight | 0.90 × bodyweight |

Modifiers (multiply the thresholds):

| Modifier | Value |
|---|---|
| Sex: male / female / unspecified | 1.00 / 0.60 / 0.80 |
| Age 14–17 | 0.80 (plus a growth-stage note; no weight-chasing CTA) |
| Age 18–39 | 1.00 |
| Age 40–49 | 0.90 |
| Age 50–59 | 0.80 |
| Age 60–69 | 0.70 |
| Age 70+ | 0.60 |

Notes:

- Female value 0.60 follows the ExRx female/male ratio. It intentionally differs from the onboarding starting-weight factor (0.65); starting weights and level standards are separate products.
- Age bands are a product choice informed by ExRx age tables and Symmetric Strength's age adjustment. They adjust the comparison, not a prediction of what a person must lift. Revisit them after user testing.
- These are not medical thresholds and must be presented as "this app's comparison standard, based on public strength tables".

### 3.3 Formula

For each lift `i` with bodyweight `BW` and modifiers `k = sex × age`:

```
r_i = e1rm_i / BW
m_i = r_i / (mid_i × k)       // 1.0 = intermediate standard for this lift
a_i = r_i / (adv_i × k)       // 1.0 = advanced standard for this lift
M = mean(m_i over lifts with evidence)
A = mean(a_i over lifts with evidence)
```

Rank and progress:

- `M < 1`: Beginner (초급자). Progress to intermediate = `M`.
- `M ≥ 1` and `A < 1`: Intermediate (중급자). Progress to advanced = `A`.
- `A ≥ 1`: Advanced (상급자). Top rank; progress shows 100% and the detail shows per-lift bars.

Kilograms to the next rank per lift = `nextThreshold × BW × k − e1rm_i` (positive only).

Example: male, 30 years, 80 kg, estimated 1RMs squat 85, bench 65, deadlift 120, press 42 kg.

- `m` = 0.71, 0.74, 0.86, 0.75; `M` = 0.76 → Beginner, 76% to Intermediate.
- Next thresholds: squat 120 kg (+35), bench 88 kg (+23), deadlift 140 kg (+20), press 56 kg (+14).
- UI text: "중급자까지 76% · 가장 가까운 종목 데드리프트 20 kg 남음".

Using the mean of all lifts (not the weakest lift) prevents one lagging or untrained lift from blocking progress. Per-lift rows still show the gap.

### 3.4 Intensity and body data

- Intensity per lift = current working weight ÷ best e1RM, shown as a percent in the detail ("내 최대의 78%"). This is derived data, with no extra input.
- Do not add RPE/RIR entry in v1. It would add a per-set interaction and can feel like grading. The failure rules already exist.
- Bodyweight, age and sex affect only the comparison. When they change, show: "비교 기준이 바뀌었어요. 운동 기록은 그대로예요."
- Height: do not ask for it and do not use it. The stored 0.0 field stays only for backup compatibility.
- If age is under 18, add the note: "성장기에는 가벼운 무게로 자세부터 익혀요. 레벨보다 꾸준함이 중요해요."

## 4. Guidance rules

The app gives one clear direction instead of many options:

1. **Guide card (Workout tab)** combines level, roadmap stage and current cycle status in one card:
   - line 1: rank badge, "초급자 · 중급자까지 76%", progress bar;
   - line 2: "진행 단계: 입문 5×5 · 이번 주 2/3회" or "12주 주기 9/36회" or "디로드 주";
   - line 3: one short guideline, for example "오늘은 A 운동 · 무게를 올리지 않고 자세를 확인해요" or "같은 종목이 3번 막혔어요. 로드맵을 볼까요?".
   - tap: open the level detail. A secondary text button opens the roadmap.
2. **Link between level and stage, never automatic**: when the level and the current stage disagree (for example Intermediate level on Stage 1, or a stall after a reset), the roadmap card shows one suggestion line with a button. Changing the stage still needs confirmation, as today. Level never changes the program by itself.
3. **Custom programs keep guidance**: if the active program is user-made, the guide card still shows level from the four lifts and says "직접 만든 프로그램이에요. 레벨은 4대 종목 기록으로 올라가요." Edit and copy-edit remain unchanged.
4. **Deload and rest count as progress**: a planned deload week, a reactive deload, or returning after a missed week earns a positive guide line. Never show "레벨이 내려갔어요".
5. **Level-up**: when the computed rank rises, reuse the existing celebration and summary dialog with one new line ("레벨 업: 초급자 → 중급자"). Store `highestRank` only for this (so a profile change that lowers the comparison does not trigger a second level-up later without a real gain). Show `highestRank` as "최고 레벨" in the detail if it differs from the current rank.
6. **Badges stay** as a "배지 5/12 ›" link on the level card that opens a vertical badge dialog. They are not a second progression system on the History screen, and the level details dialog no longer lists them.
7. No annual XP reset, no streaks that break on rest, no leaderboard, no social sharing, no notification that pushes a workout for level progress.

## 5. Screen design for the four tabs

### 5.1 Workout (운동)

Before start:

```
[ Week strip ]
[ Guide card ]                         one card, tap → level detail
  (badge) 초급자          중급자까지 76%
  ▓▓▓▓▓▓▓▓░░░░░░░░
  진행 단계: 입문 5×5 · 이번 주 2/3회   로드맵 ›
  오늘은 무게를 조금 올려요.
[ 오늘 운동 / 다음 운동 header ]
[ Exercise preview cards ]              unchanged
[ 운동 시작 ]
```

- Remove the compact Roadmap card, Cycle card and Periodization card from this tab. Their full content is in Programs; only one status line remains in the guide card. This cuts four stacked cards to one.
- During a workout: unchanged. No level bar, no XP popups between sets.
- Workout summary: unchanged except the level-up line when a rank rises.

### 5.2 Programs (프로그램)

Keep the roadmap and editing here, since this is the "plan" tab.

- Top: Roadmap card (full), with one added line "내 레벨: 초급자 → 입문 단계가 잘 맞아요" or a suggestion when they differ.
- Active program card: name, "진행 중", meta, buttons **복사해서 편집** (built-in) or **편집** (custom) and **삭제** (custom). Keep as is.
- A single collapsible row **진행 규칙** replaces the long preset section: shows only the rule that applies to the active program, with "변경" opening the existing sheet. Presets that do not apply to the active program are hidden in the sheet (see `docs/training-layers-review.md` P0 items).
- Day cards: unchanged.
- Browse list: three groups with a subtitle — "5×5 로드맵" (Base 5×5, Madcow 5×5, Advanced 5×5 Cycle), "5×5 변형" (Base 5×5 Plus, Beginner Linear 5×5, Planned Deload, Wave), "분할·직접 만든 프로그램". Each row shows a status label: "입문 단계", "중급 단계", "상급 단계" or "내 프로그램".
- Level is not duplicated here beyond the one line in the Roadmap card.

### 5.3 History (기록)

Replace three top cards with one Level card:

```
[ Level card ]                         tap → level detail
  (badge) 중급자          상급자까지 42%
  ▓▓▓▓▓▓▓▓▓▓░░░░░░░
  스쿼트   122 kg  ·  내 최대의 82%    상급까지 38 kg
  벤치     88 kg   ·  내 최대의 80%    상급까지 24 kg
  데드리프트 150 kg ·  내 최대의 85%   상급까지 42 kg
  오버헤드 프레스 62 kg · 내 최대의 79% 상급까지 14 kg
  운동 42회 · 이번 주 2/3 · 누적 38톤     배지 5/12 ›
[ Weekly report ]
[ Graph preview ]                      Big 3 graph stays in the chart selector
[ Goals ]
[ Calendar ]
[ Session list ]
```

- Remove the separate Hero card, Big 3 card and Badges card. Their data is merged into the Level card (session count, streak, volume, badge count) or still reachable in charts (Big 3).
- The Level card is the only new visual element in the app. Keep it one card with four plain rows; no new chart type.

### 5.4 Level detail (dialog or full-height sheet)

Opened from the guide card or the History Level card:

- rank title and progress to the next rank;
- evidence source: "기록 기준" or "예상(시작 무게 기준)"; if fewer than two lifts have data: "기록이 더 필요해요" with a two-item checklist;
- four lift rows: estimated 1RM, best set, intensity %, kg to next rank;
- "최고 레벨: 중급자" when it differs from the current rank;
- badge count link;
- standard disclosure and limits: "성인 남성 18–39세·몸무게 배수 기준 × 성별 × 나이 조정. 공개 근력 기준표를 참고한 이 앱의 비교 기준이에요. 추정 1RM 기준이라 실제 최대 무게와 다를 수 있어요."
- minor note when age is under 18; safety note: "통증이나 어지럼증이 있으면 운동을 멈추고 의료진과 상담하세요."
- **내 정보 수정** button.

### 5.5 Settings (설정)

Add one section near the top, after units:

- **내 정보**: age, sex, bodyweight (sex and age shown with the same options as onboarding; bodyweight editable). Description: "레벨과 시작 무게에 쓰여요. 기기에만 저장됩니다."
- On save: store the profile, recalculate level immediately, and show "비교 기준이 바뀌었어요. 기록은 그대로예요."
- Existing sections stay unchanged. Do not add a separate "가이드" settings section; the guide needs no toggle. Height is not added.

### 5.6 Onboarding

- Keep four questions (experience, sex, bodyweight, age) and the result step.
- Result step: add one line under "나의 경로": "시작 레벨(예상): 초급자". No new question and no level wall before the first workout.

## 6. What is removed or merged

| Item | Decision | Reason |
|---|---|---|
| Compact Roadmap card on Workout | Merge into Guide card | One direction card, not four. |
| Starter Cycle card on Workout | Merge one status line into Guide card | Full 12-week path stays in the roadmap detail. |
| Periodization card on Workout | Move status line to Guide card; controls stay in Programs | Removes repeated controls and long text from the start screen. |
| Hero stats card on History | Merge into Level card footer | Session count, weekly target and volume remain visible once. |
| Big 3 card on History | Remove; keep Big 3 in the chart selector | Removes duplicate strength numbers next to the level. |
| Badges card on History | Move to a link on the Level card (count → vertical badge dialog) | One progression system, less pressure and fewer cards. |
| Preset list on Programs | Collapse to one "진행 규칙" row with active rule only | Long rule text contradicted non-linear programs. |
| Profile editing in onboarding only | Add "내 정보" in Settings | Body data must be correctable for a bodyweight-based level. |

New UI added: one Guide card, one Level card, one level detail, one Settings section, one onboarding result line.

## 7. Strings

All user-visible text goes to `language-pack/{en,ko,vi}/<locale>.json` with the same keys and markers. Korean examples:

| Key | Korean example |
|---|---|
| `level.title` | 근력 레벨 |
| `level.rank_beginner` / `_intermediate` / `_advanced` | 초급자 / 중급자 / 상급자 |
| `level.next_progress` | {rank}까지 {percent}% |
| `level.top_rank` | 최고 단계예요 |
| `level.next_kg` | {next}까지 {weight} 남음 |
| `level.nearest_lift` | 가장 가까운 종목 {exercise} · {weight} 남음 |
| `level.based_on_records` | 기록 기준 |
| `level.based_on_start` | 예상 · 시작 무게 기준 |
| `level.need_data` | 기록이 더 필요해요 |
| `level.intensity` | 내 최대의 {percent}% |
| `level.best_set` | 최고 세트 {weight} × {reps}회 |
| `level.reference_link` | 계산 방법과 한계 보기 |
| `level.age_minor_note` | 성장기에는 가벼운 무게로 자세부터 익혀요. |
| `level.safety_note` | 통증이나 어지럼증이 있으면 운동을 멈추고 의료진과 상담하세요. |
| `level.profile_changed` | 비교 기준이 바뀌었어요. 기록은 그대로예요. |
| `level.level_up` | 레벨 업: {from} → {to} |
| `level.custom_program_note` | 직접 만든 프로그램이에요. 레벨은 4대 종목 기록으로 올라가요. |
| `level.stage_match` | 내 레벨: {rank} · {stage} 단계가 잘 맞아요 |
| `guide.card_progress` | {rank} · {next}까지 {percent}% |
| `guide.deload_week` | 이번 주는 디로드 주예요 |
| `guide.cycle_progress` | {weeks}주 주기 {done}/{total}회 |
| `guide.week_progress` | 이번 주 {done}/{target}회 |
| `guide.stall_suggestion` | 무게가 막혔어요. 다음 단계를 볼까요? |
| `settings.profile` | 내 정보 |
| `settings.profile_description` | 레벨과 시작 무게에 쓰여요. 기기에만 저장됩니다. |
| `settings.profile_save` | 저장 |
| `onboarding.start_level` | 시작 레벨(예상): {rank} |

Roadmap stage labels change to "1단계 · 입문", "2단계 · 매주", "3단계 · 주기" in Korean ("Stage 1 Beginner", "Stage 2 Weekly", "Stage 3 Cycle" in English) so "레벨" owns beginner/intermediate/advanced. Existing program names stay.

## 8. Implementation plan

### 8.1 Core

- New `core/StrengthLevel.kt`:
  - `enum class LevelRank { BEGINNER, INTERMEDIATE, ADVANCED }`
  - `data class LiftLevel(...)`, `data class StrengthLevel(rank, progress, lifts, evidence, highestRank, nextRank)`
  - `object LevelCalculator` with a pure `evaluate(profile, evidences, highestRank)`; thresholds and modifiers as named constants.
  - `ProfileFactors.forAge(age)` and `forSex(sex)` shared constants.
- New `HistoryStats.bestLiftEvidence(data)`: for the four lifts, return the best successful entry, e1RM with `estimateOneRepMax(weight, min(reps, 10))`, current working weight.
- ViewModel: `strengthLevel` (recomputed from data, profile, settings weights), `updateProfile(age, sex, bodyweightKg)`, level-up detection after `finishWorkout` and profile change, persisted `highestRank` (with default so old backups decode). No profile schema change.
- Existing onboarding `recentLiftsKg` and starting weights feed the "estimate" state.

### 8.2 UI

- New `ui/LevelUi.kt`: `GuideCard`, `LevelCard`, `LevelDetailDialog`, `LevelProgressBar`.
- `WorkoutScreen.kt`: replace the three cards with `GuideCard`.
- `HistoryScreen.kt`: replace hero, Big 3 and badges cards with `LevelCard`; keep chart Big 3.
- `ProgramsScreen.kt`: add match line to Roadmap card; collapse rules; group browse.
- `SettingsScreen.kt`: add profile section.
- `OnboardingScreen.kt`: add start-level line.
- `MainActivity.kt`: no new tab; pass level state and callbacks.

### 8.3 Tests

- `LevelCalculatorTest`: beginner/intermediate/advanced boundaries; sex and age modifiers; under-18 note; missing lifts are excluded; fewer than two lifts → insufficient; estimate vs recorded; lifetime-best does not decay; changing bodyweight changes comparison but not stored history; highest rank is kept.
- `HistoryStatsTest`: e1RM cap at 10 reps; failed sets excluded; best set chosen correctly.
- String tests cover new keys in en/ko/vi.
- Existing tests for onboarding, backup round trip and settings must stay green. Run `:app:testDebugUnitTest :app:assembleDebug`.

## 9. Rollout

- **P0**: level calculation and tests; Profile "내 정보" in Settings; Guide card on Workout replacing the three cards; Level card on History replacing hero, Big 3 and badges cards; level detail with standard disclosure.
- **P1**: roadmap match suggestion; group browse list; collapse "진행 규칙"; hide non-applicable presets (with the training-layers fixes); level-up line in summary.
- **P2**: tune thresholds with real user feedback; add per-lift "closest lift" hint; consider a single optional "운동 어땠어요?" choice (easy / right / hard) if intensity data proves useful, never required.

## 10. Open questions

- Threshold calibration: the baseline multipliers are rounded from public tables, not fitted to FreeLift users. Keep them in one constants block for later tuning.
- Unspecified sex uses 0.80. It is a neutral middle value; document it in the detail so users are not surprised.
- Whether an advanced user should see a fourth "elite" milestone later. Not in this design; the user asked for three levels.
- Existing users have `heightCm = 0` and no editable profile: after the update, the profile section starts from onboarding values and works without migration.

## Sources

- ACSM position stand (2009): https://pubmed.ncbi.nlm.nih.gov/19204579/
- Buckner et al. (2017): https://onlinelibrary.wiley.com/doi/10.1002/mus.25461
- CDC, About BMI: https://www.cdc.gov/bmi/about/index.html
- ExRx strength standards (squat, bench, deadlift, press): https://exrx.net/Testing/Weightlifting/StrengthStandards
- Strength Level standards: https://strengthlevel.com/strength-standards
- Symmetric Strength standards: https://symmetricstrength.com/standards
- WHO physical activity guidelines (2020): https://iris.who.int/server/api/core/bitstreams/faa83413-d89e-4be9-bb01-b24671aef7ca/content
- Sport-app gamification and self-determination (2020): https://www.emerald.com/insight/content/doi/10.1108/ejmbe-09-2019-0163/full/html
- Gamification and motivation review (2024): https://academic.oup.com/iwc/article/38/3/394/7670669
- Streak behavior study (2023): https://link.springer.com/article/10.1007/s11747-023-00944-4
- Competition gamification experiment (2024): https://www.emerald.com/insight/content/doi/10.1108/k-03-2024-0792/full/html
- Gamification feature overload (2025): https://www.frontiersin.org/journals/psychology/articles/10.3389/fpsyg.2025.1671543/full
- Training layer review in this repo: `docs/training-layers-review.md`


## 11. What shipped

- `core/StrengthLevel.kt`: bodyweight-relative level with sex and age modifiers, per-lift progress, kilograms to the next level, estimate vs recorded evidence, and a highest level that never decreases.
- `HistoryStats.liftEvidence`: best successful set per main lift, reps capped at 10 for the Epley estimate.
- Settings: new "My info" section edits age, sex and bodyweight.
- Workout tab: the compact roadmap card, starter cycle card and periodization card were replaced by one guide card.
- History tab: the hero, Big 3 and badges cards were replaced by one level card with a badge count link that opens a vertical badge dialog; the Big 3 chart choice stays in the graph.
- Programs tab: the long training style section was removed from the active program page; the roadmap card shows one level line.
- Built-in programs: removed Base 5×5 Plus, Beginner Linear 5×5, Upper Lower 4-Day and Push Pull Legs. Only Base 5×5, Madcow 5×5 and Advanced 5×5 Cycle remain; user programs stay editable.
- Onboarding result shows the starting level estimate; the workout summary shows a level-up line.

## How the level is calculated

The app links to [level-calculation.md](level-calculation.md) for the full method and limits. Summary:

- Thresholds are rounded public strength tables (ExRx, male ages 18-39), multiplied by sex (male 1.0, female 0.6, unspecified 0.8) and age (18-39 1.0, 40s 0.9, 50s 0.8, 60s 0.7, 70+ 0.6).
- Each lift uses the best successful set: estimated 1RM = weight x (1 + reps / 30), reps capped at 10. Divide by bodyweight and compare with the adjusted threshold. The level is the average over lifts with records.
- The percent is progress toward the next threshold. It is not a population percentile.
- Limits: 3-8% or more error from high reps or poor form; public tables differ by 10-25%; missing lifts are omitted; a lifetime best is used, so a break does not lower the level; bodyweight changes alter the comparison.

## Research notes on 1RM testing

Direct 1RM testing is not an everyday test. It is a short maximal test, normally done at the end of a training block when rested.

- **Estimation from reps:** Reynolds et al. (2006, JSCR) found 5RM data gave the best 1RM prediction and recommended no more than 10 reps for linear equations. Submaximal estimates get less accurate as reps rise; sets of 1-6 reps are the usual range.
- **Test procedure (ACSM/NSCA):** warm up with 5-10 light reps, then 3-5 reps at a higher load; rest 2-4 minutes; make 3-5 single attempts, adding about 2.5-5 kg (upper body) or 5-10 kg (lower body) after a success and removing the same after a miss. ACI NSW (2022) gives the same structure and ends the test after two misses at the same weight.
- **Reliability:** Grgic et al. (2020, Sports Medicine - Open) reviewed 32 studies. Tested 1RM repeats well in trained lifters (median variation about 4.2%), but needs practice. Novices can improve fast from technique and testing experience, so a single test may not show their true max.
- **When to test:** trained lifters commonly test every 8-16 weeks at the end of a block, after a lighter week, one or two lifts per session (practitioner consensus; not a fixed rule in ACSM/NSCA). Competitive lifters test more often around meets.
- **Novices and safety:** ACSM/NSCA guidance uses a multiple-rep test or estimate for people new to training instead of a direct 1RM. Skip maximal testing with uncontrolled blood pressure, heart conditions, osteoporosis, current injury, or without a spotter/safety arms. This app never asks for a true 1RM; it estimates from normal successful sets.

