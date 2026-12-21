# Beginner Roadmap, Clickable Terms, and Text Editor Sharing

Status: **Phases 1–4 implemented. Phase 5 (rules block) is planned.**

Status date: 2026-12-21

Revision 2: the stage mapping is corrected to match the research. Earlier drafts
mapped the app's three existing rule bundles to Beginner, Intermediate, and Advanced
and called planned deload the definition of Intermediate. That was wrong. This
revision separates **stages** (how weight goes up) from **training styles** (the app's
rule bundles), separates **planned deload** (a recovery tool) from stages, cites
sources, and restarts the implementation plan from a shippable Phase 1.

Revision 3: the Advanced stage uses **5/3/1-style cycle only**. A popularity check
(S18–S22) shows that 5/3/1 is the most widely used cycle-based program for
post-novice lifters. Texas Method stays in the research notes as background and is
not built as a second Advanced program.

Revision 4: **the program can be edited from anywhere.** Every main tab has an
**Edit program** action in the top bar. It opens the editor for the active program
from any tab (section 3.9). This is part of Phase 1.

Revision 5: **UI review after Phase 1 removed repeated content.** The roadmap on the
Workout and Programs tabs is now a one-line row (title, current stage, **Roadmap ›**).
The goal, next step, and stage list appear only in the roadmap dialog. The dialog
keeps one **You are here** label (the current stage badge) and no longer repeats the
stage name above the list. Onboarding has one roadmap link; the separate short stage
dialog was removed because it repeated the Beginner card. The style help dialog
states once that styles are not roadmap stages. The top-bar **Edit** action is hidden on
the Programs tab, where editing controls are already on the screen.

Revision 6: **Programs tab overview and quick exercise swap.** The Workout tab stays
minimal, but the Programs tab now shows the active program at a glance: program name,
summary, day cards with exercises and weights, then the secondary browse/create
actions, and finally the Training style card. Each exercise row has a **Swap** action
that opens a picker with the other main lifts and a custom name field. Swapping in a
built-in program saves a copy in My programs and makes it active; swapping in a custom
program edits it in place. History and the weights of other exercises stay. The
template syntax help and built-in template comments now describe one language only;
older custom programs with language tags still parse for compatibility (section 3.10).

Revision 7: **Roadmap bug fix and Phase 2 (Intermediate 5×5).** A user copy of a built-in
program now keeps its source program id in `AppData.customProgramOrigins`, so a copy of
Base 5×5 or Madcow 5×5 stays on the roadmap and Base 5×5 copies keep the starter cycle
card. Phase 2 adds the Madcow 5×5 built-in template (three days, heavy/light/medium,
with an optional day load percent in the exercise line), weekly top-set progression on
each lift's last training day of the week (about 2.5%, at least one increment step),
hold on a miss with a 10% reset after 3 failures in a row, history-based stall detection,
a confirmed stage-change dialog with Undo, and the new deload and stage badges.
Intermediate 5×5 can now be started from the roadmap; Advanced remains Planned.
Revision 8: **Advanced 5×5 Cycle and editor clipboard.** The Advanced stage now starts the
built-in `advanced-531` program: a 16-workout, four-week cycle (85%, 90%, 95%, 60%
deload) for the four main lifts, with the load percent syntax. Each lift's weight goes
up only after its last week of the cycle (5 kg lower lifts, 2.5 kg upper lifts), and a
missed lift holds the weight. The roadmap has no Planned stage left. The editor adds
Copy, Paste, Copy text, Copy portable, and Add from clipboard, with 32 KiB and 400-line
limits and BOM/CRLF normalization. Phase 5 (rules block syntax) remains.
Revision 9: **Advanced stage review.** 5/3/1 trains one main lift per workout and four
different lifts per week, with one session on each of Monday, Tuesday, Thursday, and
Friday; it does not train the same lift every day. The advanced template day titles now
include the day number (`1주 1일 · 스쿼트`) so each lift is clearly a separate day, and
the descriptions state the actual 85/90/95/60% weekly percentages. This is still a
simplified 5/3/1-style cycle: the original per-set percentage wave (65/75/85, 70/80/90,
75/85/95, 40/50/60), AMRAP last sets, and assistance exercises are not implemented yet.

This note plans two related pieces of work:

1. A beginner-to-advanced **5×5 Strength roadmap**. A complete beginner follows the
   app's route, understands it in plain language, and receives a clear next step when
   the current stage stops working.
2. **ProgramEditor and clipboard changes** so advanced users can change setup in text
   and move that text between users with copy and paste only.

All user-facing text lives in the language packs under
`language-pack/<locale>/<locale>.json`. No user-facing sentence is added to Kotlin
code. Adding a language stays a translation-only task.

No app code is changed by this document.

## Decisions at a glance

| Area | Decision |
| --- | --- |
| Product identity | **5×5 Strength from first bar to advanced cycle.** The route has three stages based on how often weight goes up: **Beginner 5×5** (every workout), **Intermediate 5×5** (Madcow-style weekly progression), **Advanced 5×5 cycle** (5/3/1-style cycle). |
| Stage definition | A stage is set by **progression frequency** and the program that supports it, not by strength numbers and not by deload settings. Beginner = add weight every workout. Intermediate = add weight once a week. Advanced = add weight once per cycle or month with percentage-based periodization. |
| Beginner program | StrongLifts-style linear 5×5: three A/B workouts a week, add weight after a successful workout, repeat the weight after a miss, and reduce that lift about 10% after three failed workouts at the same weight. |
| Intermediate program | Madcow 5×5 (Bill Starr 5×5 linear version for intermediate lifters): three days a week, heavy Monday, light Wednesday, medium Friday, ramping sets to a top set, top set up about 2.5% per week. |
| Advanced program | **5/3/1-style four-week cycle only** (the most widely used cycle-based program; S10, S18–S22): training max at 90% of 1RM, weeks of 3×5, 3×3, 5/3/1 with AMRAP last set, a deload week, and a small increase to the training max after each cycle. Texas Method is **not** a second Advanced program in this plan. |
| Planned deload | A **recovery tool**, not a stage definition and not a rest week. It can be used in any stage. Programs also have their own deload or reset rules (StrongLifts reduces 10% after three failed sessions; 5/3/1 has a planned deload week in each cycle; Madcow resets when the lifter stalls). |
| Current three styles | The existing chips are **training styles**, not stages. Labels become **Linear 5×5**, **5×5 + planned deload**, and **5×5 + wave cycle** (English source copy; localized in packs). Remove `Beginner` from the current first chip name. Do not map a stage from `UserSettings.trainingPreset()`. |
| Stage state | Store the user's stage in `AppData.roadmapStage` (default `BEGINNER`) and `AppData.highestStage` for earned stage badges. Changing a training style does not change the stage. Stage changes only happen through a confirmed stage transition that activates the stage's program and rules. |
| Phase 1 scope | Shippable without a new workout engine: glossary terms, clickable term links, the three-stage roadmap text (with Intermediate and Advanced marked as planned until their programs ship), onboarding beginner route, one-line roadmap row on the Workout and Programs tabs, relabeled training-style chips and help text, and a top-bar **Edit program** action on every main tab. |
| Phase 2 scope | Implement Madcow 5×5 (weekly top-set progression, ramping sets, heavy/light/medium days), add stall detection based on history, and allow a confirmed Beginner → Intermediate transition with data preserved and Undo. |
| Phase 3 scope | Implement the 5/3/1-style advanced cycle (training max, percentage waves, AMRAP set, deload week, per-cycle increase) and allow Intermediate → Advanced. No second advanced program. |
| Phase 4 scope | Editor clipboard: copy text, copy portable text, paste, add from text, size limits, confirmations, rules preview and rules block syntax, applied to the existing style settings on save. |
| Share scope | Clipboard copy and paste only. No share links, QR codes, accounts, cloud sync, or analytics. |
| New persistence | `AppData.roadmapStage` and `AppData.highestStage` only. Both are optional fields in the existing app-data JSON and backup codec with defaults, so old data and backups load unchanged. No database migration. |

## Research and sources

### Evidence standard

The program rules below come from the original program articles or official program
pages wherever possible. These are coach and community standards, not controlled
trials that prove one program is best. This document does not claim that a stage
program is superior to another. Where research is peer-reviewed or consensus-based
(for example, deload frequency and meaning), the source is marked as such. The deload
evidence itself is mixed (see 1.4).

All sources were checked on 2026-12-21. "Read in full or targeted section" means the
page was opened and the cited section was read. "Search result" means only a search
excerpt was available; use it only as supporting context.

### Sources checked directly

| # | Source | Type | What it supports |
| --- | --- | --- | --- |
| S1 | StrongLifts, [5×5 Workout Program: Quick Start Guide](https://stronglifts.com/stronglifts-5x5/workout-program) | Official program page | A/B workouts three times a week; add weight after completing all sets and reps; repeat the weight after a failed exercise. |
| S2 | StrongLifts, [How to Progress on StrongLifts 5×5](https://stronglifts.com/stronglifts-5x5/progress) | Official program page | Add weight when all sets are completed; add weight every workout at the start, later smaller or less often. |
| S3 | StrongLifts, [How to Overcome Failure](https://stronglifts.com/stronglifts-5x5/failure) | Official program page | Repeat the weight after a miss; after three failed workouts at the same weight, reduce about 10% and build back up. |
| S4 | StrongLifts Support, [How do I change my increments and deload settings?](https://support.stronglifts.com/article/71-increments) | Official support article | Default increment every workout; default deload 10% after three failed sessions in a row. |
| S5 | Madcow 5×5, [Bill Starr 5x5: Linear Version for Intermediate Lifters](http://violentzen.com/MadCow/5x5_Program/Linear_5x5.htm) (mirror of the original write-up) | Original program write-up (mirror) | "Designed with the intermediate lifter in mind"; weekly linear progress; ramping to a top set of 5; heavy Monday, light Wednesday, medium/PR Friday; Friday triple at 2.5% above Monday top set becomes next Monday's top set; hold weight on a miss; reset when stalled; explicitly not a beginner program. Also links to an Advanced Periodized 5x5. |
| S6 | StrongLifts, [Madcow 5×5 Workout Guide](https://stronglifts.com/madcow-5x5/workout-guide) | Program guide | Heavy, light, medium days; three days a week; compound 5×5 lifts. |
| S7 | Lift5x5, [Madcow 5x5 program](https://lift5x5.app/programs/madcow-5x5) | Program reference | Explicit weekly 2.5% increase; ramp percentages; Monday heavy, Wednesday light, Friday PR day; for lifters who ran out of session-to-session progress. |
| S8 | Lift5x5, [Texas Method](https://lift5x5.app/programs/texas-method) | Program reference | Three days: Monday volume 5×5 at 90%, Wednesday recovery, Friday intensity 1×5; presses alternate; Friday success adds one increment; miss rules; for lifters who can no longer add weight every session; when weekly progression ends, slower programs such as 5/3/1 are the next step. |
| S9 | RPE Training, [Texas Method Calculator](https://rpetraining.com/texas-method) | Coaching tool page | Volume/recovery/intensity weights; the later move to triples, doubles, singles, and the three-week wave. |
| S10 | Jim Wendler, [5/3/1: How to Build Pure Strength](https://t-nation.com/t/5-3-1-how-to-build-pure-strength/281694), T-Nation, 2009 | Original program article by the author | Each cycle is four weeks: week 1 3×5, week 2 3×3, week 3 3×5/3/1, week 4 deload; percentages of 90% of 1RM; last set taken for max reps (5+, 3+, 1+); deload week is 40/50/60%; after a cycle add 5 lb to upper-body lifts and 10 lb to squat and deadlift; slow monthly progression. |
| S11 | Sports Medicine - Open, [Integrating Deloading into Strength and Physique Sports Training Programmes: An International Delphi Consensus Approach](https://sportsmedicine-open.springeropen.com/articles/10.1186/s40798-023-00633-0), 2023 | Peer-reviewed consensus | Deloading is "a period of reduced training stress designed to mitigate physiological and psychological fatigue, promote recovery, and enhance preparedness for subsequent training"; commonly every 4–6 weeks for about 7 days, with wide variation. |
| S12 | NSCA Strength and Conditioning Journal, [A Practical Approach to Deloading: Recommendations and Practical Applications](https://journals.lww.com/nsca-scj/abstract/9900/a_practical_approach_to_deloading__recommendations.203.aspx), 2025 | Peer-reviewed practical guide | Deloading reduces training demand to manage fatigue and recovery; commonly planned every 4–8 weeks; also used reactively. |
| S13 | Sports Medicine - Open, [Deloading Practices in Strength and Physique Sports: A Cross-sectional Survey](https://sportsmedicine-open.springeropen.com/articles/10.1186/s40798-024-00691-y), 2024 | Peer-reviewed survey (n=246) | Typical deload 6.4 ± 1.7 days, every 5.6 ± 2.3 weeks; mostly proactive/pre-planned or combined with autoregulation; used when performance stalls. |
| S14 | Frontiers in Sports and Active Living, [Coaches' perceptions, practices and experiences of deloading](https://www.frontiersin.org/journals/sports-and-active-living/articles/10.3389/fspor.2022.1073223/full), 2022 | Peer-reviewed qualitative study | Deloading is a periodic, intentional reduction for fatigue management and recovery; typically 5–7 days every 4–6 weeks, highly variable; not universally considered necessary for progress. |
| S15 | Cleveland Clinic, [Why You Should Have a Deload Week](https://health.clevelandclinic.org/deload-week), 2024 | Clinical patient education | A deload week is not a rest week; training continues with reduced intensity or volume. |
| S16 | PeerJ, [Gaining more from doing less? The effects of a one-week deload period during supervised resistance training](https://peerj.com/articles/16777), 2024 | Peer-reviewed trial | A one-week deload produced no appreciable differences in lower-body muscle size, local endurance, and power; the traditional continuing group showed greater isometric and dynamic lower-body strength. Evidence for deload benefit is mixed. |
| S17 | Lift5x5, [When to stop 5x5 and switch programs](https://lift5x5.app/blog/when-to-stop-5x5) | Program blog (secondary) | Intermediate means you can no longer add weight every session; the right time is after deloads stop working; switch one step at a time. |
| S18 | EliteFTS (Dave Tate), [20 Most Popular Training Methods of 2015](https://elitefts.com/blogs/training/20-most-popular-training-methods-of-2015) | Site poll, 2015 | 5/3/1 ranked **#1** most used training method. The author notes that EliteFTS readers and Jim Wendler's history with the site may bias the poll. Texas Method is not in the top 10 shown. |
| S19 | Lift Vault, [Lift Vault 2019 Awards: Most Popular Lifting Programs](https://liftvault.com/programs/popular-programs-2019) | Download counts, 2019 | **Classic Wendler 5/3/1 was the #1 most downloaded program** on the site, and the nSuns 5/3/1 variant was #2. The page says 5/3/1 inspired nSuns and GZCL. Texas Method is not in the list. |
| S20 | Outlift, [The Most Popular Forms of Exercise (According to Google)](https://outlift.com/most-popular-exercise-routines/) | Google Trends analysis, 2020 | Starting Strength, StrongLifts 5×5, and 5/3/1 are the three most popular strength programs by search interest. 5/3/1 has stayed "immensely popular" and is especially popular among more advanced lifters. |
| S21 | BarBend, [Jim Wendler's 5/3/1 Vs. StrongLifts 5 x 5 Vs. Starting Strength](https://barbend.com/5-3-1-vs-stronglifts-vs-starting-strength) | Program comparison, 2018 | StrongLifts and Starting Strength are often the first programs for beginners; 5/3/1 often comes next when the lifter becomes intermediate. |
| S22 | Lift5x5, [Texas Method vs 5/3/1: which intermediate program?](https://lift5x5.app/blog/texas-method-vs-531) | Program comparison, 2026 | States a common order: 5×5 until every-session increases stop, a weekly program such as Texas Method or Madcow 5×5, then a monthly program such as 5/3/1. |

### Supporting sources from search results (context only)

| Source | Context |
| --- | --- |
| [5×5 program variants overview](https://ironcoaching.app/blog/5x5-workout-program) | Describes StrongLifts 5×5 and Bill Starr/Madcow 5×5 heavy/light/medium wave loading. |
| [Bill Starr and the 5×5 training template](http://optimumsportsperformance.com/blog/bill-starr-and-the-5x5-training-template) | Original Bill Starr 5×5: three days, heavy/light/medium intensity schemes, ramping sets. |
| [After 5×5: Texas Method vs Madcow vs 5/3/1](https://easyreps.app/blog-posts/after-5x5-intermediate-programs-texas-method-madcow) | Compares intermediate choices; run a program 8–12 weeks before switching. |
| [Jim Wendler, 5/3/1 Named Most Popular Strength Training Program](https://www.jimwendler.com/blogs/jimwendler-com/101084934-5-3-1-tops-the-list-most-popular-programs), 2015 | The author's own post about the EliteFTS #1 result (S18). Promotional; use only as context. |
| [Reddit r/effectivefitness, Most popular workout programs people are running in 2026](https://www.reddit.com/r/effectivefitness/comments/1tilam5/most_popular_workout_programs_people_are_running) | User post that names nSuns 5/3/1 and 5/3/1 variants as widely run in 2026. Not measured data. |
| [StrongLifts Madcow FAQ](https://stronglifts.com/madcow-5x5/faq) | Heavy/light/medium and double progression description for Madcow. |
| ACSM, [Progression Models in Resistance Training for Healthy Adults](https://journals.lww.com/acsm-msse/Fulltext/2009/03000/Progression_Models_in_Resistance_Training_for.26.aspx), 2009 | Position stand excerpt: intermediate roughly 6 months of consistent training, advanced years; periodized loading for trained lifters. Used only as general background, not for a specific app rule. |

### Why 5/3/1 is the Advanced program

The user asked to follow whichever advanced program is most widely used. The
popularity evidence points to 5/3/1:

- It was **#1 in the EliteFTS 2015 poll** of most used training methods (S18).
- **Classic Wendler 5/3/1 was the #1 most downloaded program** on Lift Vault in 2019,
  and the nSuns 5/3/1 variant was #2 (S19).
- It is one of the **three most popular strength programs by search interest**, next
  to Starting Strength and StrongLifts 5×5 (S20).
- Guides commonly describe **5/3/1 as the next step** after beginner programs when
  weekly increases stop (S21, S22).
- Texas Method appears as a popular intermediate choice too (S8, S9), but the sources
  above place 5/3/1 higher in use and describe it as the long-term, cycle-based
  program. The plan therefore ships **one** Advanced program: 5/3/1-style.

Limits of this evidence: polls, downloads, and search interest measure attention,
not a census of gyms. The EliteFTS poll has a stated site bias (S18). Popularity does
not prove that 5/3/1 is better than Texas Method or any other program.

### Evidence limits

- The stage programs are coach-authored standards (StrongLifts, Bill Starr/Madcow,
  Texas Method, 5/3/1). There is no controlled trial proving that Madcow is the best
  intermediate 5×5 or 5/3/1 is the best advanced cycle. The app ships the documented
  rules faithfully and does not claim superiority.
- Popularity evidence (S18–S22) is based on polls, downloads, and search interest,
  not measured program usage. It supports choosing 5/3/1 as the single most widely
  known cycle program, not a claim that it is the best.
- Deload research is mostly expert consensus and survey data, with one trial showing
  mixed strength outcomes. The app presents deload as a fatigue-management tool and
  says so in plain language. It does not claim a deload always increases strength.
- The "when to move up" rule is a practical guideline. The app gives a suggestion, not
  an automatic switch.

## 1. Stages and training styles

### 1.1 Stages (progression frequency)

| Stage | UI name (English source / Korean) | Definition | Program and source | How weight goes up | What ends the stage |
| --- | --- | --- | --- | --- | --- |
| Beginner | Beginner 5×5 / 초보 5×5 | Can add weight every workout | StrongLifts-style linear 5×5 (S1–S4), already close to the app's default | After each successful workout by the set increment; repeat on a miss; −10% after three failed workouts in a row on that lift | Same lift stalls repeatedly even after the reactive deload and sleep, food, and technique are handled (S3, S17) |
| Intermediate | Intermediate 5×5 / 중급 5×5 | Weekly progression | Madcow 5×5 (S5–S7) | Top set up about 2.5% each week; Friday triple becomes Monday top set; hold on a miss; reset when stalled | Weekly progression stalls across resets; move to a cycle-based program (S8, S10) |
| Advanced | Advanced 5×5 Cycle / 상급 5×5 주기 | Cycle or monthly progression with percentages | 5/3/1-style four-week cycle (S10; chosen as the most widely used cycle program, S18–S22) | Training max up a small fixed amount after each cycle; weeks change reps and percentage; deload week included in the cycle | No automatic next stage. Keep running full cycles and review recovery and technique |

Stage copy rule: the app says once, in the roadmap intro, that stages are not strength
grades. They describe how often weight goes up.

v1 note for Intermediate and Advanced: the app does not yet contain these programs.
Until Phase 2 and Phase 3 ship, their roadmap cards show the source-based description
and a "Planned" label (`roadmap.planned`) with no start button. Do not give the
existing planned-deload or wave-cycle styles these stage names. Do not derive a stage
from `UserSettings.trainingPreset()`.

### 1.2 Current training styles (kept separate from stages)

The three existing presets are rule bundles that change failure, planned deload, and
cycle start weight. They are not stages. UI labels change to remove stage names:

| Existing preset / internal enum | Current label (ko) | New style label (en source) | What it actually does | Stage? |
| --- | --- | --- | --- | --- |
| `TrainingPreset.BEGINNER_5X5` | 초보 5×5 | **Linear 5×5** | Every-workout increase, repeat on miss, −10% after 3 failures, no planned deload | No. This rules bundle matches the Beginner stage's rule defaults, but it is still a style choice. |
| `TrainingPreset.DELOAD_8_1` | 5×5 + 디로드 주 | **5×5 + planned deload** | Same linear increase plus a planned lighter week (8 weeks + 1, 90% weight, 3 sets); next cycle continues from pre-deload weight | No. Planned deload is a recovery tool. |
| `TrainingPreset.WAVE_5X5` | 웨이브 5×5 | **5×5 + wave cycle** | Planned deload plus next cycle starts from cycle start weight plus the cycle increase | No. This is an app-defined cycle-reset option. |
| `TrainingPreset.CUSTOM` | 사용자 설정 | **Custom** | Any hand-changed rule combination | No |

- Keep internal enum names and stored settings fields unchanged for backup and data
  compatibility.
- Change `periodization.preset_beginner`, `preset_deload`, `preset_wave`, the style
  description, the style help dialog, and the wording that calls these styles
  "Beginner/Intermediate/Advanced". The Intermediate and Advanced names belong to the
  roadmap stages and their real programs only.
- The style help dialog gains a line: "Training styles change how your current
  program handles failures, deloads, and cycles. They are not the roadmap stages."
  (`periodization.style_not_stage`).
- Planned deload is explained as a recovery tool in its own help text and in the
  glossary: lighter training week, not a rest week, used at any stage (S11–S16).

Why the styles are separate: a user on the Intermediate stage could choose "5×5 +
planned deload" as their style or leave it off; a 5/3/1 cycle has its own week-4 deload
built into the program; StrongLifts has a reactive 10% deload rather than a planned
week. Mixing these into one "stage = deload setting" rule is incorrect.

### 1.3 Stage state and program ownership

Add a pure Kotlin enum in `core/Roadmap.kt`:

```kotlin
enum class RoadmapStage(val rank: Int) {
    BEGINNER(1),
    INTERMEDIATE(2),
    ADVANCED(3),
}
```

Add to `AppData`:

```kotlin
val roadmapStage: RoadmapStage = RoadmapStage.BEGINNER,
val highestStage: RoadmapStage = RoadmapStage.BEGINNER,
```

- `roadmapStage` is the user's current place on the route. It changes only through a
  confirmed stage transition (Phase 2 onward). Changing training style, program,
  schedule, or weights does not change it.
- `highestStage` is the highest stage the user has entered. It never decreases. It
  drives stage-reached badges.
- Phase 1 has no stage transition action. New and existing users start at `BEGINNER`
  with `roadmapStage = BEGINNER`. Existing users keep their data and see themselves
  on the Beginner route until Phase 2 adds real transitions.
- Stage program ownership:
  - Beginner stage program: the default built-in `기본 5×5` (Base 5×5) with a
    StrongLifts-style rule set. No new template is needed for Phase 1.
  - Intermediate stage program: new built-in Madcow 5×5 template (Phase 2). Every
    locale must provide the new template file before the built-in list changes; the
    language-pack rules require all locales to carry the same built-in template set.
    To avoid blocking Phase 1, ship the program in the same release as its translated
    templates.
  - Advanced stage program: new 5/3/1-style program with percentage/training-max data
    (Phase 3). It is not a plain fixed-weight template; its program definition needs
    the extended engine described in Phase 3.
- A user can still select any program and any style from the existing screens. The
  roadmap card is shown only when the active program belongs to the roadmap
  (`base-5x5`, later `madcow-5x5`, later the advanced program). For other programs,
  show a muted note in Programs: "This program is outside the 5×5 roadmap. Your stage
  stays as it is." (`roadmap.outside_program`).

### 1.4 Planned deload as a recovery tool

Planned deload is not a stage. The app already has a planned-deload style
(`periodicDeloadEnabled`, training/deload weeks, 90% load, reduced sets). Keep it as
an optional tool available on every stage. The roadmap and style copy must say:

- A deload is a lighter training week, not a rest week (S15).
- Typical use is about a week every 4–6 weeks (consensus) or 4–8 weeks (NSCA guide);
  the app's default 8 + 1 is a practical setting, not a proven optimum (S11–S14).
- StrongLifts uses a reactive 10% reduction after three failed workouts (S3, S4);
  Madcow holds the weight on a miss and resets when stalled (S5); 5/3/1 has a planned
  deload week inside every four-week cycle (S10). Each program keeps its own rule.
- Evidence for a deload improving strength is mixed (S16). Do not promise gains from a
  deload; describe it as fatigue management and recovery.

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

Initial ids:

| id | English term | Used by |
| --- | --- | --- |
| `5x5` | 5×5 | roadmap intro, style help, editor help |
| `set` | Set | style help, roadmap |
| `rep` | Rep | style help, roadmap |
| `increase` | Increase | stage rules |
| `deload` | Deload | stage rules, strip, every stage |
| `planned_deload` | Planned deload | style labels, recovery tool text |
| `reactive_deload` | Reactive deload | Beginner rules |
| `cycle` | Cycle | cycle rules, roadmap |
| `cycle_start` | Cycle start weight | wave style rules |
| `wave` | Wave | wave style, advanced roadmap |
| `training_max` | Training max | advanced roadmap, editor help |
| `amrap` | AMRAP (last set as many reps as possible) | advanced roadmap |
| `ramp` | Ramp sets | intermediate roadmap, editor help |
| `top_set` | Top set | intermediate roadmap, editor help |
| `stall` | Stall | stall hint |
| `stage` | Stage | roadmap intro |

### 2.2 Term markers in sentences

Inside any `strings` value, write `{term_<id>}` where the term should link:

```json
"roadmap_beginner_how": "운동마다 성공하면 +{increase}. 실패하면 같은 무게로 다시 하고, {count}번 연속 실패하면 그 종목만 {percent}% 줄여요."
```

- The marker is matched by the existing remote placeholder regex
  `\{([A-Za-z0-9_]+)\}`. Remote language packs must use the same marker set as
  English, so a new language cannot silently drop a term link.
- At render time the marker is replaced with `glossary.<id>.term`. The renderer does
  not use raw text from Kotlin.
- Variables keep the existing `{increase}` style and are filled by
  `AppStrings.format` first.
- Test rule: for every `{term_<id>}` found in any bundled pack, English must have
  `glossary.<id>.term`, `glossary.<id>.short`, and `glossary.<id>.body`, all non-blank.

### 2.3 Rendering and interaction

Add `ui/GlossaryText.kt` with:

- `GlossaryText(text, strings, onTermClick, ...)`: parses the already-formatted text,
  builds an `AnnotatedString`, and applies `LinkAnnotation.Clickable` with the primary
  color, semibold weight, and underline. Reuse the style from `linkedDeloadTitle` in
  `WorkoutPeriodizationCard.kt`. One text can contain several links.
- `GlossaryDialog(termId, strings, onDismiss, onRelatedClick)`: shows `term` as the
  title, `short` as the first paragraph, `body` as the second, optional related terms
  as links, and one **Got it** button. It scrolls when the text is long.
- Touch target: keep at least 8 dp vertical spacing around lines with links. Do not
  make a link the only path to a critical action.
- TalkBack: the link is announced as a link; the dialog opens with the term title.
- Back closes the dialog and returns to the same scroll position.
- Replace the custom `linkedDeloadTitle` call with `GlossaryText` where practical. The
  existing deload intro dialog (`settings.periodization_intro_*`) keeps its calculated
  current numbers; term dialogs show general definitions.

### 2.4 Language pack rule for new languages

`docs/languages.md` already defines adding a language as a JSON translation plus
templates. This plan keeps that rule:

- Add new keys to `en`, `ko`, and `vi` together. `LanguagePackTest` enforces equal key
  sets, non-empty values, and placeholder parity for remote packs.
- Never hardcode labels, link positions, or glossary definitions in Kotlin. Kotlin
  knows only stable ids (`deload`, `cycle`, ...) and key names.
- Adding a term to a new sentence means adding `{term_<id>}` to the sentence and the
  `glossary.<id>.*` keys to the pack. No UI code change is needed.
- New built-in program templates need one file per locale. For roadmap stage text
  use strings only; do not put the stage rules into templates.

## 3. Beginner guidance features

### 3.1 Onboarding beginner route

Change `OnboardingScreen`:

- Keep the four questions and starting-weight math unchanged.
- In `STEP_RESULT`, above the weight list, add `OnboardingStageCard`:
  - Title: `onboarding.stage_route` with `{stage}` = `roadmap.stage_beginner`.
  - Body: `roadmap.beginner_how` with the same values as the roadmap.
  - Text link: `onboarding.stage_roadmap` opens `RoadmapDialog`. Do not add a second
    short stage dialog; the Beginner card in the roadmap already has the same text.
  - Every new user, including a complete beginner, starts on the Beginner route.
- The experience answer still changes starting weights. It does not change the starting
  stage in v1.
- Add a muted line for `Experience.REGULAR`:
  `onboarding.stage_regular_hint`: "Already training regularly? The roadmap shows when
  a weekly program fits." with a link to the roadmap.
- `FreeLiftViewModel.completeOnboarding`: set `roadmapStage = BEGINNER`,
  `highestStage = BEGINNER`, and apply the default program with the
  `BEGINNER_5X5` rule bundle (`settings.withPreset(TrainingPreset.BEGINNER_5X5)`,
  saved), as today's default. Keep progress and cycle creation unchanged.
- `skipOnboarding` does the same, so a skipped onboarding matches the normal path.
- If `onboardingDone == true`, do not reset the user's stage. This only runs while
  onboarding is not yet done.

### 3.2 Workout tab roadmap card

Add `ui/RoadmapCard.kt` and render it in `WorkoutScreen.kt` inside the pre-start
column right after `WeekStrip`, before `CycleCard` and `PeriodizationCard`. It is shown
only when `data.activeWorkout == null`.

Fields (one compact row, same on both tabs):

| Part | Source | Notes |
| --- | --- | --- |
| Left label | `roadmap.card_title` ("5×5 roadmap") | Muted, followed by " · ". |
| Current stage | Current stage name | Primary color. Phase 1: Beginner 5×5. |
| Action | `roadmap.open` ("Roadmap ›") | Opens `RoadmapDialog`. |

Rules:

- The row shows no goal, no next-step line, and no stage list. Those live in
  `RoadmapDialog` only, so the main screens do not repeat the roadmap text or the
  cycle card's 12-week goal.
- Show only for roadmap programs (`base-5x5` in Phase 1; Madcow and the advanced
  program when added). For other programs, hide the row.
- The card does not duplicate the `CycleCard`/`PeriodizationCard` countdown and does
  not show full rules.
- The card is independent of training style: a Beginner-stage user with "5×5 +
  planned deload" still sees Beginner 5×5 and its stage next goal. The style card
  shows the recovery tool separately.
- Phase 2 adds one inline stall hint line when the transition signal is present
  (section 3.3).

### 3.3 Beginner stage content

All text comes from language pack keys. Rule values are formatted from the current
settings where they can change (`{increase}`, `{count}`, `{percent}`); stage text
must not claim rules the active program does not use.

| Stage | Who | How it works | Next goal | When to move up |
| --- | --- | --- | --- | --- |
| Beginner 5×5 | Someone new to barbell training, or returning after a long break (S1, S17). | Train A/B three times a week. Add {increase} after each successful workout. If a set fails, repeat the same weight. After {count} failed workouts in a row at that weight, that exercise drops {percent}% (S1–S4). | Complete the 12-week starter cycle without long breaks and keep adding weight. | When the same lift keeps stalling even after the reactive deload, with sleep, food, and technique handled, weekly progression is the next step (S5, S17). |
| Intermediate 5×5 | Someone who can no longer add weight every workout (S5, S7). | Madcow 5×5: heavy Monday, light Wednesday, medium Friday. Ramp sets up to one top set; the top set goes up about {percent}% each week; Friday's triple becomes next Monday's top set (S5–S7). | Complete 8–12 weeks of weekly top-set progress with resets only when needed (S5, S7). | When weekly progression runs out across resets, a cycle-based program is next (S8, S10). |
| Advanced 5×5 Cycle | Someone whose weekly progress has stalled and who wants a longer cycle (S8, S10). | 5/3/1-style four-week cycle from a training max of about 90% of 1RM: 3×5, 3×3, 5/3/1 with an AMRAP last set, then a deload week; add a small amount to the training max after each cycle (S10). | Complete full cycles with clean AMRAP sets and a small training-max increase each cycle. | No automatic next stage. Keep running full cycles and review recovery and technique. |

Roadmap intro (`roadmap.intro`): "Stages are not strength grades. They describe how
often weight goes up: every workout, every week, or every cycle."

v1 note on Intermediate and Advanced (`roadmap.planned_note`): "This program is
planned for a later update. The current training styles change failures, deloads, and
cycles; they are not this stage."

### 3.4 Roadmap detail screen

A full-screen scrollable dialog (`RoadmapDialog`) opens from the Workout roadmap card
and the Programs roadmap card. It works from both tabs and survives configuration
changes. Use the existing dialog pattern or a full-screen `Dialog`.

Layout top to bottom:

```text
Close (X)                     5×5 Strength roadmap

[intro paragraph]

● Beginner 5×5                        You are here
  For whom ...
  How it works ...
  Next goal ...
  When to move up ...
  [Start this stage]              (hidden for the current stage or a planned stage)

○ Intermediate 5×5                   Planned
  ... same parts ...
  [Planned for a later update]    (disabled label, Phase 2 adds Start)

○ Advanced 5×5 Cycle                 Planned
  ... same parts ...
```

Behavior:

- The current stage card has a primary outline and the `roadmap.you_are_here` badge.
  That badge is the only "you are here" marker; do not repeat the stage name above
  the list.
- In Phase 1, Intermediate and Advanced show `roadmap.planned` and no start action.
  Phase 2 enables Intermediate; Phase 3 enables Advanced.
- A non-current implemented stage shows **Start this stage**
  (`roadmap.start_stage`), disabled while a workout is active with the existing
  `programs.locked_active_workout` text.
- Tapping **Start this stage** opens the confirmation dialog (section 3.6).
- Terms inside every paragraph are clickable and open the term dialog (section 2).
- The dialog is text-first. No illustrations. Long text scrolls.

### 3.5 Where the roadmap appears

| Location | Component | Content |
| --- | --- | --- |
| Onboarding result | `OnboardingStageCard` inside `STEP_RESULT` | Route name, Beginner rule line, **See full roadmap**. |
| Workout tab, before a workout | `RoadmapCard` under `WeekStrip` | One line: **5×5 roadmap · Beginner 5×5**, **Roadmap ›**. |
| Programs tab top | `RoadmapCard` above **Current program** | One line: **5×5 roadmap · Beginner 5×5**, **Roadmap ›**. |
| Programs › Training style | Existing `PeriodizationProgramSection` | Style chips use style names (not stages); help dialog explains styles and links terms. |

### 3.9 Edit program from any tab (Phase 1)

The user asked that the program can be changed from anywhere. Add an **Edit program**
text action (`programs.edit`) to the top app bar on Workout, History, and Settings.
On the Programs tab the action is hidden because that screen already has its own
**Edit** / **Copy and edit** and **New program** actions.

- Tapping it switches to the Programs tab and opens `ProgramEditor` for the current
  active program.
- For a custom active program, the editor opens that program (same as Programs ›
  Edit). For a built-in active program, the editor opens its localized text as a new
  copy (same as Programs › Copy and edit), so the built-in program is not overwritten.
- After **Save** or **Save and start**, the existing editor flow continues in the
  Programs tab.
- If the editor is already open, the top-bar action keeps the unsaved editor text and
  does not replace it.
- This action is an entry point only. Phase 4 adds clipboard copy and paste to the same
  editor.

### 3.10 Programs tab overview and quick exercise swap (Phase 1 follow-up)

User feedback: the Workout tab should stay minimal, but the Programs tab must show the
active training program at a glance, and changing a few exercises (for example, no
equipment for bench press) must be easy.

**Layout order in `ProgramActive`**

1. Roadmap row (unchanged).
2. Active program card: name, **Active** badge, description, summary line
   `programs.overview_meta` — "{count} days · Next: {next}", and the existing
   **Edit** / **Copy and edit** and **Delete** actions. The duplicate "Current program"
   label was removed because the card already says **Active**.
3. Day cards with the current weights and compact exercise rows.
4. Secondary row: **Find programs** and **Create a program**.
5. **Training style** card (`PeriodizationProgramSection`) last, so rule settings no
   longer push the program itself below the first screen.

**Exercise row**

- Left: exercise name, sets × reps, and for weighted exercises an inline text button
  combining the increment and **Change** (for example "Increment +2.5 kg · Change ›")
  that opens the existing increment dialog.
- Right: current weight and a **Swap** text button (`programs.swap_action`).
- Swap is hidden while a workout is active (`programs.locked_active_workout` is shown
  in the program card). This keeps one rule: during a workout, only logging changes
  the session; lasting plan changes happen outside a workout.

**Swap dialog**

- Title: `programs.swap_title` with the current exercise name.
- Body: `programs.swap_description`; a copy note (`programs.swap_copy_note`) only when
  the active program is built-in.
- Built-in choices: the five catalog lifts (`squat`, `bench`, `row`, `ohp`, `deadlift`)
  except the current exercise and lifts already present on that day. Unusable choices
  are hidden instead of shown disabled.
- Custom choice: a single-line name field (`programs.swap_custom_label`,
  `programs.swap_custom_hint`) and `programs.swap_confirm`.
- Parser errors (for example a duplicate exercise on the same day) appear in the
  dialog; the dialog stays open for a new choice.

**How a swap is saved**

- `ProgramTemplateEditor.replaceExerciseName(text, dayIndex, exerciseIndex, newName)`
  in `core/ProgramTemplate.kt` replaces only the first field of the selected exercise
  line. Sets, reps, starting weight, increment, rest, comments, and indentation stay.
- `FreeLiftViewModel.swapActiveExercise` validates the edited text with
  `ProgramTemplateParser`. For a built-in program it saves a copy in My programs and
  activates it; for a custom program it edits that program in place.
- History is never changed. Progress entries for exercises that remain keep their
  weights. A newly added exercise starts at its template line weight or its existing
  saved weight when the app already knows it.
- Research pattern: Hevy, Strong, Boostcamp, StrongLifts, Liftosaur, and Jefit all put
  the routine or program structure in an overview and offer an exercise swap close to
  the exercise; built-in or coach programs are copied or saved as the user's version
  before lasting changes. FreeLift follows a text-first version of that pattern without
  a drag-and-drop builder.

**Template help language bug**

The editor help (`editor.help` in every pack) and built-in template comments no longer
show `[ko] ... | [en] ...` examples or other-language instructions. The help describes
one language, and built-in exercises use an ID or the name in the current language.
The parser still accepts language tags and legacy untagged multilingual text for old
custom programs and imports, but the editor no longer advertises that syntax.

### 3.6 Stall detection and stage transition (Phase 2 and Phase 3)

Add pure logic and tests in `core/Roadmap.kt` (or `RoadmapAdvisor.kt`).

**History-based stall detection**

Inputs: `AppData.history` (newest first), `AppData.progress`, the active
`WorkoutProgram`, `UserSettings`, `now`.

Definition for one weighted exercise (applies to both Beginner and Intermediate):

1. Consider only sessions where `recoveryWeek == false` and entries for a weighted
   exercise (`WEIGHT_REPS`) that belongs to the current active program.
2. Take the exercise's current working weight (`data.weightFor(exercise)`, stored in
   kg; compare with 0.001 kg tolerance after unit normalization).
3. Walk the newest sessions backwards. Count consecutive entries whose `weightKg`
   equals the current working weight. Stop at the first entry with a different weight.
4. A **stall signal** is true when that count is 3 or more and at least one counted
   entry has `failed == true`.

This follows the practical rule in S3 and S17: repeat the weight, then consider moving
on after deloads stop working. It is a suggestion; the app never switches automatically.

| Current stage | Stall found | Action |
| --- | --- | --- |
| `BEGINNER` | yes (Phase 2) | Show inline hint for the first stalled exercise in program order: `roadmap.stall_hint` with `{exercise}`. Opening it shows `StageChangeDialog` to Intermediate 5×5. |
| `INTERMEDIATE` | yes (Phase 3) | Same hint, proposing Advanced 5×5 Cycle. |
| `ADVANCED` | yes | No next stage. `roadmap.advanced_stall_title/body`: keep running full cycles and check sleep, food, rest, and technique. |
| Before Phase 2/3 programs ship | yes | No hint. Do not suggest a program that is not available. |

**Stage change dialog**

```text
Move to Intermediate 5×5?
You are here: Beginner 5×5
[What changes] [What stays the same]
- Program: Madcow 5×5 (heavy / light / medium days, ramping sets)
- Rules: weekly top-set increase, hold on a miss, reset after a stall
- Records, current weights, goals, increments: stay the same
- You can move back at any time
[Keep current stage]   [Move to Intermediate 5×5]
```

- **What changes** is built from the target stage's program and rules, not a second
  hand-written list.
- **Move** activates the stage program and its rule bundle, sets
  `roadmapStage = target`, updates `highestStage = max(...)`, and shows a snackbar
  with **Undo** (`roadmap.undo_stage_change`, action `common.undo` or `roadmap.undo`).
  Undo restores the previous program, style settings, and `roadmapStage`.
  `highestStage` and badges are not reduced on Undo.
- Blocked while `data.activeWorkout` has completed sets or failed marks, with the
  existing `programs.locked_active_workout` text.
- Preserve everything else: `history`, `goalWeightsKg`, `incrementOverridesKg`,
  `customPrograms`, schedule, equipment, and `deloadBlock`. Current working weights
  are not reset; the new program reuses the same exercise IDs where possible. Any
  exercise without saved progress uses the template default.

### 3.7 Safety and reversibility checklist

- Stage change changes the active program, the stage rule bundle, and
  `roadmapStage`/`highestStage`. It does not touch history, goals, increments, custom
  programs, schedule, or equipment.
- Blocked during an active workout with recorded sets or failures.
- Confirmation states what changes and what stays.
- Snackbar Undo restores previous program, rules, and stage.
- Moving back to an earlier stage is always possible from the roadmap.
- Backups: `roadmapStage` and `highestStage` are written in app-data JSON. Decoding
  missing or unknown values falls back to `BEGINNER`. No SQLite schema change.
- No network, no account, no analytics.

### 3.8 Badges and celebration

Extend `HistoryStats.achievements` with these ids:

| id | Title / description keys | Unlocked when |
| --- | --- | --- |
| `first_reactive_deload` | `history.badge_first_reactive_deload_title/desc` | First session entry with `deloaded == true` (the reactive 10% drop) |
| `first_planned_deload` | `history.badge_first_planned_deload_title/desc` | At least one session with `recoveryWeek == true` |
| `stage_intermediate` | `history.badge_stage_intermediate_title/desc` | `highestStage.rank >= INTERMEDIATE.rank` |
| `stage_advanced` | `history.badge_stage_advanced_title/desc` | `highestStage.rank >= ADVANCED.rank` |

- IDs are stable ASCII identifiers.
- Achievements are derived live; `seenAchievements` continues to control the new-badge
  summary and existing celebration behavior.
- Stage-up feedback is a brief snackbar (`roadmap.stage_changed` with `{stage}`), not
  confetti. Badge unlock appears in the next workout summary through the existing
  `newlyUnlockedAchievements` flow.

## 4. ProgramEditor and clipboard changes

### 4.1 Scope and language

These changes are for all users. The editor remains a text field with a name field,
help, line-numbered errors, **Save**, and **Save and start**. Syntax tokens are fixed
English identifiers in every language (`kg`, `lb`, `bw`, `mon`, `increase`, `deload`,
...). Only labels, help text, previews, errors, and confirmations are in language
packs. Program text is user content and is never translated or modified by a language
change.

### 4.2 Clipboard copy and paste

Use Android clipboard through Compose's `LocalClipboardManager` (or
`ClipboardManager` with `ClipData.newPlainText`). Read or write only after an explicit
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

### 4.3 Portable copy

Portable text makes cross-language sharing work:

- Rewrite each exercise line's first field in the body to the stable built-in ID
  (`squat`, `bench`, `row`, `ohp`, `deadlift`) when the parsed exercise is a built-in
  exercise. Keep the line's sets, reps, weight, increment, rest, and comments.
- Keep custom exercise names as written. They are user content.
- Keep the name, description, schedule, and rules lines.
- Keep the template parseable by `ProgramTemplateParser` after rewriting.
- Add a hint line in the editor help: for cross-language sharing, copy portable text.
  Normal **Copy text** stays friendly names for same-language sharing.

### 4.4 Editor UI changes

```text
← Back                 Edit program                 Syntax help

[Program name]

[Copy] [Paste] [Copy portable] [Load example]

┌──────────────────────────────────────────────────────┐
│ format: freelift-1                                   │
│ name: My Intermediate 5×5                            │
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
  found. Save uses your current training style."
- Errors keep the existing line-numbered error card. Rule-line errors use the same card
  and `template.error_line` wrapper.
- **Load example** inserts a localized example from the language pack
  (`editor.example_beginner`, `editor.example_intermediate`, `editor.example_advanced`)
  after replacing confirmation if the body is not empty.
- Name field and `name:` line conflict rule: if the name field is non-blank, it
  overrides the `name:` line on save (existing `overrideTemplateName`). If the name
  field is blank, keep the `name:` line. If both are blank, return the existing
  `editor.name_required` error.
- After a successful save, custom program text is stored raw and selected in detail
  view. **Save and start** stays explicit.

### 4.5 Rules block syntax

Extend `ProgramTemplateParser` (backward compatible). New optional header keys are
read only before the first `##` day. Unknown keys and bad values produce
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
| `format` | `freelift-1` only | Missing is allowed (legacy). Any other value: `template.error.format`. | Version gate. Unknown future versions fail with a clear error. |
| `unit` | `kg` or `lb` | `template.error.unit` otherwise. Missing defaults to `kg`, matching today's unitless weight parsing. | Default unit for weight and increment numbers that omit a unit in this text. The app display unit setting does not change. |
| `increase` | `each_workout +2.5kg` (or `lb`) | Positive amount, 1 to 10 steps of 2.5 kg / 5 lb in the text unit. Error: `template.error.increase`. | `progressionSteps` after converting to the app unit. v1 accepts only `each_workout`. A future `weekly +2.5%` uses a new error until the engine supports it (Phase 2/3 define the real syntax). |
| `failure` | `repeat, deload 10% after 3`; `repeat`; `increase` | Count must be 3 and percent must be 10 in v1 because the engine uses those constants. Error: `template.error.failure`. | `failureDeloadEnabled` / `failureIncreaseEnabled`. |
| `deload` | `8w, 1w, 90% weight, 3 sets` | Training 1–24 weeks, deload 1–8 weeks, load must be 90 and sets must match the engine's deload set rule in v1. Error: `template.error.deload`. | `periodicDeloadEnabled = true`, `trainingWeeks`, `deloadWeeks`. |
| `cycle` | `previous`; `reset to start`; `reset to start +2.5kg` | Increase amount follows the increase validation. Error: `template.error.cycle`. | `cycleWeightMode` (`PREVIOUS` / `CYCLE_START`) and `nextCycleIncreaseEnabled` + `cycleIncreaseSteps`. |

- A rules line inside a day block (after `##`) is treated as an exercise line and fails
  with the normal exercise format error. Document this in help.
- Comments starting with `//` and `#` headings are ignored as today.
- Add `ProgramRules` to `TemplateParseResult` plus a parse-only helper for the editor
  preview. Built-in templates have no rules block and keep the current behavior.
- Do not silently ignore values the current engine cannot apply. Return a clear error.

### 4.6 How text rules affect the app (v1 precedence)

Full per-program rule precedence would touch every engine and view-model call site. v1
uses an explicit, predictable apply step instead:

1. Parsing returns the program and the optional `ProgramRules`.
2. The editor preview shows the parsed rules and states: "Saving applies these rules to
   your training style."
3. On **Save** or **Save and start** with a valid rules block, apply the parsed rules
   to `UserSettings` through the same config functions as the UI (`setPeriodicDeloadEnabled`,
   `setTrainingWeeks`, `setDeloadWeeks`, `setFailureMode`, `setProgressionSteps`,
   `setCycleWeightMode`, `setNextCycleIncreaseEnabled`, `setCycleIncreaseSteps`), then
   save settings. Normalize unit conversion to the app unit first.
4. The `Training style` card immediately reflects the new values; it will usually show
   **Custom** unless the values match a style preset exactly.
5. The stored program text is unchanged. Editing the text and saving again applies the
   changed rules. UI changes after that are allowed and are not overwritten until the
   user saves text with a rules block again.
6. Activating a saved custom program with a rules block applies its rules after a
   confirmation (`programs.rules_apply_title/body`). Built-in programs and custom
   programs without a rules block do not change settings on activation.
7. `ProgramRules` is not added to engine logic in v1; the existing settings-driven
   engine stays the single source of runtime behavior. Phase 2/3 add the new engines
   for weekly and per-cycle programs.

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
roadmap.title, roadmap.intro, roadmap.you_are_here,
roadmap.card_title, roadmap.open, roadmap.outside_program,
roadmap.planned, roadmap.planned_note,
roadmap.stage_beginner, roadmap.stage_intermediate, roadmap.stage_advanced,
roadmap.beginner_who, roadmap.beginner_how, roadmap.beginner_goal, roadmap.beginner_next,
roadmap.intermediate_who, roadmap.intermediate_how, roadmap.intermediate_goal,
roadmap.intermediate_next, roadmap.advanced_who, roadmap.advanced_how,
roadmap.advanced_goal, roadmap.advanced_next,
roadmap.start_stage, roadmap.locked_active_workout, roadmap.undo_stage_change,
roadmap.stage_changed, roadmap.stall_hint, roadmap.advanced_stall_title,
roadmap.advanced_stall_body, roadmap.move_title, roadmap.move_changes,
roadmap.move_stays, roadmap.keep_current, roadmap.move_confirm,
onboarding.stage_route, onboarding.stage_roadmap,
onboarding.stage_regular_hint,
glossary.<id>.term, glossary.<id>.short, glossary.<id>.body, glossary.related, glossary.close,
history.badge_first_reactive_deload_title/desc,
history.badge_first_planned_deload_title/desc,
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

Existing keys to update: `periodization.preset_beginner` (Linear 5×5),
`periodization.preset_deload` (5×5 + planned deload),
`periodization.preset_wave` (5×5 + wave cycle),
`periodization.style_description`, `periodization.style_help_*`,
`periodization.style_not_stage`, `periodization.glossary_*` (fold into `glossary.*`
or keep aliases during migration), `editor.help`, and `editor.*` strings that mention
syntax.

All placeholders must match English exactly in every pack (`{stage}`, `{increase}`,
`{count}`, `{percent}`, `{training}`, `{deload}`, `{load}`, `{sets}`, `{exercise}`,
`{term_*}`).

## 5. Tests

### JVM unit tests

| File | Coverage |
| --- | --- |
| `core/RoadmapTest.kt` (new) | Stage rank and highest-stage update; stage is not derived from style preset; `roadmapStage` and `highestStage` codec defaults; stall detection: fewer than 3 repeats, 3 repeats with no failure, 3 repeats with one failure, deload sessions ignored, weight change resets the count, per-exercise selection in day order; beginner→intermediate and intermediate→advanced proposals; advanced has no next stage; transition blocked while active workout has progress. |
| `AppDataCodecTest` | `roadmapStage` and `highestStage` round trip, missing fields default to `BEGINNER`, invalid values default, old backup loads. |
| `HistoryStatsTest` | `first_reactive_deload`, `first_planned_deload`, `stage_intermediate`, `stage_advanced` unlock conditions and stability after highest stage is reached. |
| `ProgramTemplateTest` / `ProgramScriptImportTest` | Existing templates still parse; rules block parses each key; invalid values produce the right `TemplateError` line; format version gate; unit default for unitless values; rules after a day line fail; copy-portable rewrite parses again. Madcow and 5/3/1 program arithmetic tests are added in Phase 2/3. |
| `BackupSettingsCodecTest` | Applying parsed rules maps to the same `UserSettings` fields as the existing setters and round-trips through backup. |
| `i18n/LanguagePackTest` | Equal key sets, non-empty values, placeholder parity, every `{term_<id>}` has glossary keys in each bundled pack, no Hangul in non-Korean packs. |
| `core/ReleaseNotesTest` | Existing release-note validation stays green. |

Clipboard itself is an Android UI concern; test the pure copy/portable text functions
and manually verify the buttons on the emulator.

### Emulator checks (required after implementation)

1. Fresh install → onboarding → result shows the Beginner 5×5 route → **What is
   Beginner 5×5?** opens a term dialog → **See full roadmap** opens the three stages
   with Intermediate and Advanced marked Planned in Phase 1.
2. Programs tab shows the road map card; the Training style chips show Linear 5×5,
   5×5 + planned deload, and 5×5 + wave cycle (no stage names); the help dialog terms
   are clickable.
3. Workout tab shows the roadmap card with Beginner 5×5 and its next goal before a
   workout; it is hidden during an active workout.
4. Phase 2: seed 3 failed sessions at the same weight for one exercise → hint appears →
   confirmation → move to Intermediate 5×5 → history, weights, and goals stay → Undo
   restores the previous program and rules.
5. Phase 2/3: Madcow weekly top set increases by 2.5% and Friday's triple becomes
   Monday's top set; a missed top set holds the weight. 5/3/1 week percentages and
   AMRAP set match S10; after the deload week the training max increases by one
   increment.
6. Copy a built-in program → paste into a new program → save → same days and names.
   Copy a custom program with a rules block → paste into a new program → preview shows
   rules → save → Training style updates.
7. Paste an invalid rules line → line-numbered error; nothing saves.
8. Check Korean and English; verify no Hangul in the Vietnamese pack tests.

## 6. Implementation order

### Phase 1: Terms, honest roadmap text, and Beginner guidance (shippable alone)

No new workout engine and no new built-in program.

- Language packs: add `glossary.*` entries and `{term_<id>}` markers; add roadmap,
  onboarding, and updated style help keys to `en`, `ko`, `vi`; update the style labels
  so current chips are Linear 5×5 / 5×5 + planned deload / 5×5 + wave cycle, not stage
  names.
- UI: add `GlossaryText` and `GlossaryDialog`; add `RoadmapCard` and `RoadmapDialog`;
  onboarding result stage card; Programs roadmap summary card.
- Logic: add `RoadmapStage`, `AppData.roadmapStage` and `AppData.highestStage` with
  defaults and codec support; onboarding sets Beginner; no transition action yet.
- Roadmap text: Beginner is complete and actionable; Intermediate and Advanced
  describe the source-based programs and show **Planned** with no start button.
- Edit from anywhere: top-bar **Edit program** action on every main tab opens the
  active program in the editor (section 3.9).
- Tests: glossary markers, key parity, codec defaults; update `docs/features.md` and
  `docs/periodization.md`.

### Phase 2: Intermediate 5×5 (Madcow) and Beginner → Intermediate transition

- Program model: add Madcow 5×5 built-in program and its weekly/ramping progression
  rules based on S5–S7. Add the template file in every locale that ships built-in
  templates.
- Engine: weekly top-set target, ramping sets, Friday triple to next Monday top set,
  hold weight on a missed rep, reset rule, heavy/light/medium day structure, and the
  exercises the app supports. Keep the beginner linear engine unchanged.
- Stage logic: add stall detection from history; show the inline hint on the roadmap
  card; add `StageChangeDialog`; set `roadmapStage` and `highestStage`; add Undo and
  the `stage_intermediate` badge.
- Roadmap UI: enable Intermediate start; Beginner's "when to move up" starts pointing
  to the implemented program.
- Tests: Madcow arithmetic and round trip; stall detection; transition and Undo keep
  history, weights, goals, increments, and custom programs.

### Phase 3: Advanced cycle (5/3/1-style) and Intermediate → Advanced transition

- Program model: add an advanced cycle program definition: four core lifts, training
  max (90% of 1RM by default), four-week cycle with the S10 percentages, AMRAP last
  set (5+, 3+, 1+), week-4 deload (40/50/60%), and per-cycle training-max increase
  (5 lb upper / 10 lb lower, converted to the app's unit steps).
- Engine: percentage-of-training-max working weights, AMRAP recording and e1RM, cycle
  counter, deload week, and training-max updates after the cycle. Store training max
  in app data with backup codec support.
- Stage logic: Intermediate → Advanced transition, `stage_advanced` badge, Advanced
  stall advice instead of a next stage.
- Tests: cycle percentages, AMRAP handling, deload week, training-max increase, codec
  round trip, stall advice.

### Phase 4: Editor clipboard and paste-new

- Add copy buttons on program detail (normal and portable), editor copy/paste
  toolbar, and the **Add from text** entry on program browse.
- Add size/line limits, BOM/CRLF normalization, confirmation dialogs, snackbars, and
  localized strings.
- Add portable-text rewriting and tests.
- Verify on the emulator with built-in and custom programs.

### Phase 5: Rules block in the editor

- Extend `ProgramTemplateParser` with `format`, `unit`, and the rules keys; add
  `ProgramRules`, error keys, and tests.
- Add the editor rules preview, example templates, and save/activate application into
  `UserSettings`; update the help text.
- Extend syntax for Phase 2/3 programs (weekly percentage increase, ramp sets,
  percentage waves, AMRAP) when those engines exist; update `editor.help` and example
  keys.
- Update `docs/languages.md` if any template or pack rule changes; keep the
  translation-only language workflow.

## 7. Non-goals for this plan

- No share links, QR codes, community feed, server, accounts, or cloud sync.
- No analytics or remote logging.
- No new program besides Madcow 5×5 and the advanced cycle in the phases above; no
  automatic program switching.
- No change to existing backup format keys or stored style enum names.
- No redesign of History, Programs search, template import, or the plate calculator.

## 8. Open items to confirm before Phase 3 coding

- Confirm the exact rules-block keywords and error wording with the language packs.
- Confirm whether the `increase: weekly +2.5%` syntax should be rejected with a clear
  "planned for later" message until Phase 2. The plan recommends a clear error now,
  then enabling it with the Madcow engine.
- Confirm the user-visible stage labels in Korean and English. The plan uses
  Beginner/Intermediate/Advanced 5×5 and 초보/중급/상급 5×5, and keeps the three existing
  style labels free of stage names.
