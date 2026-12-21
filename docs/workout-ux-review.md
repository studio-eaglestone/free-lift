# Workout UX Review: In-Workout Information, Deload Copy, and Plate Equipment

Status: **Design proposal** (not implemented)

Status date: 2026-12-20

This note designs four related parts of the Workout tab and its supporting screens:

1. In-workout information: what data appears before, during, and after a workout, and
   where it helps the user make the next decision.
2. Clearer wording and information for the planned lighter week now called
   "Periodic recovery week".
3. A first screen where **Start workout** does not require scrolling.
4. A plate calculator that uses the user's own bar and plate inventory, with a clear
   equipment setup flow.

It records the web research, the current code behavior, the alternatives considered,
and a concrete UI and copy design for a later implementation. No app code changes are
made by this document.

## Decisions at a glance

| Area | Recommendation |
| --- | --- |
| Core rule | **The Workout tab is a control surface, not a dashboard.** Show data that changes the next action; keep review data in Details, History, and Programs. |
| Previous result | Show one compact `Last:` line from the most recent normal session on preview cards and on the active current exercise. Skip deload sessions. |
| Rest timer | Replace the bottom overlay with a docked rest panel. Show the countdown, the next set or next exercise, ±15s, and Skip. Start no rest timer after the last working set of the workout. |
| Active primary action | One docked action area: **Start workout** before a workout, **Complete set** during a workout, **Finish workout** when all sets are done. The rest panel replaces it during rest. Remove the duplicate in-card Complete set button. Keep **Finish early** at the end of the list with the existing confirmation. |
| Active progress | Show `{done}/{total} sets done` in the active header; remove the starter-cycle summary line while a workout is active. |
| Warm-ups | Show warm-up rows only on the current exercise card. |
| Review data | Graphs, e1RM, Big 3, volume, streaks, calendar, badge collection, and goal management stay in History. The summary reports what changed, the next workout, and any new badges. |
| Live PR | No live PR banner in 5×5 v1. A successful 5×5 workout nearly always sets a weight PR, so a banner would fire constantly. Keep celebration in the summary. |
| Goal and break context | Show `Goal ... to go` only on the current exercise when a goal exists. After 7 or more days off, show the existing light-return hint once on the pre-workout screen for every program. |
| Plate calculator entry | Keep the result-first sheet and move its button next to the weight controls, before failure controls. Do not show inline plate numbers until equipment is confirmed. |
| Lighter week name (EN) | **Deload week** / **Planned deload**. Not "recovery week" as the main label. |
| Lighter week name (other languages) | Use the local lifting-community term for "deload" (see the research below). Add a plain-language descriptor such as "a lighter recovery week". Do not use the literal word for "recovery week" as the main label. |
| Training-card headline | State the next milestone, not the mode: **Deload in 15 workouts · ~4 weeks**. |
| Early-start action | Move off the main card into **Details**. Rename to **End cycle early and start deload**, with a confirmation that states what is skipped. |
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

| Line (current UI in English) | Problem |
| --- | --- |
| `Periodic recovery week` | Names a mode, not the current phase or next event. During a normal training week it reads as if this week is a recovery week. "Periodic" is not how lifters say it. The Korean label repeats the same problem with a literal translation of "periodic recovery week". |
| `Block 1` | "Block" competes with "cycle" used in the completion message and rules. The Korean label says "1st block", so the same screen mixes "block" and "cycle". |
| `This week's goal` with `Training 0/4 · 6 days left` | Repeats the week count already in the Week strip header. |
| `0/32 training workouts · recovery in 32 (about 8 weeks left)` | Says the same wait three ways (`0/32`, `32`, `8 weeks`). "Recovery in 32" has no unit after the number. |
| `Success +2.5 kg · 3 fails → −10% · 8+1 wk recovery (90%, 3 sets) · New cycle: pre-recovery weight` | Four unrelated rules compressed into one dense line of abbreviations. It belongs in Programs, not on today's workout screen. |
| `Start recovery week early` | Highest-contrast action on the card. The wording "start early" sounds odd and does not say that the rest of the cycle is skipped. |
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
  `leftoverKg`. The label `Cannot load: {weight}` then shows the target weight, not an
  amount left over.
- Result formatting uses `WeightMath.format`, which rounds display weights to the
  2.5 kg / 5 lb step. For example, 47.5 kg with a 20 kg bar uses 10 + 2.5 + 1.25 kg per
  side, but `formatValue(1.25 kg, KG)` rounds to the 2.5 kg step and displays the plate
  as 2.5 kg. A nearest-load result or custom 1.25 kg / 2.5 lb plate can likewise show
  a rounded total that differs from the plates listed. Plate results must use exact
  display formatting, not the progression-step rounder.
- The unit comes from app settings; there is no equipment or inventory entry point
  in Settings or in the calculator.

### In-workout information: current gaps

The code review for this document found the following gaps between the data the app
already stores and what the Workout tab shows during a workout:

- **No previous result on the Workout tab.** `SessionEntry` stores the exercise
  weight, completed sets, target sets, target reps, failure flag, and exercise type
  (`WorkoutState.kt:19-32`). `WorkoutSession.recoveryWeek` marks deload sessions
  (`WorkoutState.kt:34-42`), and `WorkoutEngine.finishWorkout` prepends each new
  session to history (`WorkoutEngine.kt:141`). The Workout tab does not read any of
  this for preview or active cards (`WorkoutScreen.kt:432-481`, `483-644`), so a user
  must leave the workout and open History to compare with last time.
- **The active header shows status, not workout progress.** While a workout is
  active, the screen shows a compact `WeekStrip` (`WorkoutScreen.kt:150`), an
  **Workout in progress** row with Cancel (`177-190`), the day title (`192-208`), and
  on the default program the starter-cycle summary `{done}/{total} workouts · ...`
  (`213`). It does not show total working sets completed out of the session total.
- **The rest timer has no next action.** `FreeLiftViewModel.completeSet` starts a rest
  timer after every completed set (`FreeLiftViewModel.kt:371-387`) without checking
  whether any working sets remain, so the final set still triggers rest. The rest bar
  shows only the label, time, ±15s, and Skip (`WorkoutScreen.kt:791-833`). It does not
  say which set, weight, exercise, or warm-up comes next.
- **The rest bar overlays content.** It is aligned to the bottom of the screen (`292-301`)
  while the scroll column adds a fixed 88 dp bottom padding (`135`). At large font
  sizes or with longer controls, content can remain behind the bar.
- **Warm-up rows appear on every active card.** When warm-ups are on, every weighted
  exercise card calls `WarmupCalculator` and renders the warm-up rows (`551-574`),
  even when that exercise is not current; only the touch action is disabled. This
  lengthens every future card and adds choices the user cannot act on yet.
- **The primary in-workout action is inside the card.** **Complete set** (`617-626`),
  **Mark as failed**, and **Plate calculator** sit inside the current exercise card
  after the set circles, weight row, and warm-up rows. The **Finish workout** button
  is at the end of the list (`280-290`). With warm-ups on, the main action can sit
  below the fold on a 360×800 dp phone.
- **Set circles are small and lack labels.** Each set circle is a 40 dp surface with
  only a number or check mark (`741-776`). Android recommends 48×48 dp touch targets,
  and the circle has no content description or state description for TalkBack.
- **Plate calculator entry is below failure controls.** The full-width button is the
  last item on the current card (`632-640`), after **Complete set** and **Mark as
  failed**, instead of next to the weight it calculates.
- **Goal weights never appear during a workout.** Goals are stored in
  `AppData.goalWeightsKg` (`WorkoutState.kt:67`) and edited or shown only in
  History (`HistoryScreen.kt:775-809`, `884`).
- **The light-return hint is tied to planned deloads.** The existing
  `periodization.overdue_hint` is rendered only inside `PeriodizationCard` when
  planned deload is on (`PeriodizationUi.kt:249-254`). Planned deload is off by
  default, so most users never see it after a long break.
- **The summary has no session totals.** `WorkoutSummaryDialog` shows each exercise
  result, the next workout, cycle or deload progress, and new badges
  (`WorkoutScreen.kt:835-976`, `MainActivity.kt:199-223`). Session duration
  (`WorkoutSession.startedAt` and `finishedAt`, `WorkoutState.kt:34-42`) and total
  volume (`HistoryStats.entryVolumeKg`, `HistoryStats.kt:449-453`) are already
  computed elsewhere but are not shown when the user finishes.

## User-centered information model

### Primary user and situation

The primary user follows a linear 5×5 program at a gym. They stand near a rack or bench
with a phone in one hand, often between 60 and 180 seconds of rest. The gym is noisy,
their hands may be full or tired, and they want to return to the bar quickly. They do
not open the app to study charts. They open it to answer one of a few questions:

1. Do I train today, and what is today's workout and weight?
2. What am I doing for this set, and what did I do last time?
3. How long is left in this rest, and what comes next?
4. Did I finish everything, and what changes next time?
5. Outside the workout: am I progressing, and what should I change?

If the screen answers a different question, it is noise for that moment. The Workout
tab is a control surface, not a dashboard. Review data lives in History and Programs.

### Five moments and the information that helps

| Moment | User question | Highest-value information | Information to keep out |
| --- | --- | --- | --- |
| Before the workout | "Do I train today? What am I lifting?" | Next workout date and day; exercise list with sets × reps and working weight; last normal result per exercise; Start action; weekly count; compact deload countdown; return hint after 7+ days off | Full rules, graphs, total volume, badges, cycle start date |
| Current exercise | "What do I lift now, what did I do last time, how many sets are left?" | Current exercise name; today's weight; sets × reps; set progress; last normal result; failure-streak hint when the failure rule is on; warm-up rows for this exercise only; plate calculator entry; goal line if a goal is set | Warm-up rows for future exercises, starter-cycle summary, unrelated rules |
| Rest between sets | "How long is left? What comes next?" | Countdown; failed-set label; next set (set x of y, weight × reps) or next exercise (name and target); ±15s; Skip rest; Finish becomes the action when the last set is done | Charts, cycle history, exercise history list |
| End of workout | "What changed? What is next?" | Per-exercise status and next weight; next workout day; deload or new-cycle note; new badges; one muted line with duration and total volume | Full history, charts, goal management, full rules |
| Outside a workout | "Am I progressing? What should I change?" | Growth graphs, e1RM, Big 3, weekly report, attendance calendar, streak, badges, goals, full rules, equipment settings | None of this needs to stay on the Workout tab |

### Data placement map

| Data the app already stores or derives | Where it helps most | Where it should stay out of the way | Current state in code |
| --- | --- | --- | --- |
| Today's workout day and date | Workout pre-start header | Other tabs | Shown (`WorkoutScreen.kt:192-208`) |
| Exercises, working weight, sets × reps | Workout preview cards and active current card | Repeated as decorative content on other tabs | Shown (`WorkoutScreen.kt:432-481`, `483-644`) |
| Weekly count and days left | Week strip header | Duplicate box inside the cycle card | Shown in both (`CycleUi.kt:45-130`, `PeriodizationUi.kt:173-214`); existing design removes the duplicate |
| Cycle countdown, deload phase, and full rules | Compact strip and Details; full rules in Programs | Active training workout and daily card body | Periodization card (`PeriodizationUi.kt:69-305`); existing design compacts it |
| Last normal result for an exercise | Preview card and active current card, one muted line | Full history list or dates during a set | Not shown on Workout; data exists in `SessionEntry` (`WorkoutState.kt:19-42`) |
| Set target and set progress | Current exercise card and docked action context | Other exercises in detail | Per-card `{done}/{total} sets` (`WorkoutScreen.kt:522-538`); overall total is missing |
| Warm-up sets | Current exercise card only | Future exercise cards | Rendered on every weighted card (`WorkoutScreen.kt:551-574`) |
| Rest countdown and next action | Docked rest panel | Floating overlay or full-screen modal | Timer-only overlay (`WorkoutScreen.kt:292-301`, `791-833`); starts on every set (`FreeLiftViewModel.kt:371-387`) |
| Plate loading result | Result-first sheet opened next to the weight row; equipment editor in the sheet and Settings | Inline plate numbers before equipment is confirmed | Alert dialog from card (`WorkoutScreen.kt:303-352`); button at `632-640` |
| Failure-streak hint | Preview and current card, only when the repeat-and-deload rule is on | When another failure rule is selected | Shown (`WorkoutScreen.kt:221-235`, `537-544`) |
| Total workout progress | Active header (`{done}/{total} sets done`) | Active training dots and starter-cycle summary | Not shown; starter-cycle line appears while active (`WorkoutScreen.kt:213`) |
| Goal weight | Active current card only, if a goal exists for that exercise | Preview cards and full goal dashboard during a workout | Stored (`WorkoutState.kt:67`); UI only in History (`HistoryScreen.kt:775-809`, `884`) |
| Return hint after 7+ days off | Pre-workout screen for every program | Deload-only card and active workout | Only inside deload card (`PeriodizationUi.kt:249-254`) |
| Workout result changes and next workout | Workout summary dialog | During sets | Shown (`WorkoutScreen.kt:835-976`, `MainActivity.kt:199-223`) |
| Session duration and total volume | Summary dialog as one muted line; History detail view | During a set | Data exists (`WorkoutState.kt:34-42`, `HistoryStats.kt:449-453`); not shown in summary |
| Graphs, e1RM, Big 3, weekly report, calendar, streak, badges | History; new badges also appear in the summary | Active and pre-workout Workout tab | Already in History (`HistoryScreen.kt`) |
| Full rules, cycle settings, equipment setup | Programs, Settings, and the equipment editor | Workout daily surface | Rules in Programs; equipment setup proposed in this document |
| Profile (age, sex, body weight) | Onboarding and starting-weight suggestions | Workout screen | Already onboarding-only |

Rules that follow from the model:

- Put a data item on the Workout tab only when it changes the next decision or action.
- Use one visual priority per card: today's target weight is the largest value, progress
  and last result are smaller secondary lines, and hints are muted and conditional.
- Show conditional data only when true: failure streak when the failure rule is on, a
  deload banner during a deload week, a goal line when a goal exists, and the return
  hint after 7 or more days off.
- Never require the user to open History during a workout to know what to lift or what
  they lifted last time.
- Derive all new context from existing local state. No new database column, account,
  or network call is required for this design.

## Research: what helps at the point of action

### Patterns in strength-training loggers

This is a market review of official help centers, feature pages, and independent
reviews. It describes what the products show; it does not prove that a pattern
improves strength or adherence.

| App | What it shows during a workout | What FreeLift should take | Source |
| --- | --- | --- | --- |
| Hevy | A **PREVIOUS** column during a live workout shows the weight and sets or duration from last time; the source can be any workout or the same routine, and tapping a previous value fills the current set. The rest timer is adjustable with ±15s. The Workout header shows elapsed time, volume, and completed sets. A Live Activity shows the next activity, sets done, prescribed weight and reps, and elapsed time. Live PR banners are optional. | Previous result inline at the point of decision; rest control near the workout; optional not-live-only PR feedback. | https://www.hevyapp.com/features/track-exercises ; https://www.hevyapp.com/features/workout-rest-timer ; https://www.hevyapp.com/features/live-pr ; https://www.hevyapp.com/features/live-activity |
| Strong | Independent reviews describe a session table with exercise, previous, weight, reps, and a checkmark. Strong's help center documents the running rest timer in the top-left of the workout screen and deeper History and Records tabs on the exercise detail screen; it does not document the previous column itself. | Put previous and today's target side by side; keep deep history one level away. | https://help.strongapp.io/article/231-rest-timer ; https://help.strongapp.io/article/237-about-exercise-detail ; https://splyt.fit/apps/strong ; https://lifehacker.com/tech/strong-weight-lifting-app-review |
| StrongLifts | Prescriptive set circles with one-tap logging. On Apple Watch, the rest screen shows rest time, the next set's weight and exercise, sets done, and the next plates. StrongLifts starts no rest between warm-up sets or after the last set of an exercise. Previous session values on the phone workout screen could not be verified in official docs. | No rest after the final working set; next-set context during rest; do not copy watch-only plate complexity to the phone. | https://support.stronglifts.com/article/197-apple-watch-rest-timer ; https://support.stronglifts.com/article/39-timer ; https://support.stronglifts.com/article/212-log-sets |
| Fitbod | Past logs and performance are in the Exercise Details screen. The rest timer is near the exercise title and starts after a logged set. The WearOS help page documents automatic scroll to the next exercise after the last set; phone-side control placement is not documented in the same detail. | Keep exercise history available on demand, not permanently on the workout screen. Do not auto-scroll the phone list without evidence. | https://help.fitbod.me/hc/en-us/articles/30721437384215-How-to-Navigate-the-Exercise-Details-Screen ; https://help.fitbod.me/hc/en-us/articles/360006340194-Rest-Timer ; https://help.fitbod.me/hc/en-us/articles/4406074415383-WearOS |
| Jefit | Each set on the log screen is pre-filled with last time's numbers. Each set also shows an estimated 1RM. A live message appears when a personal record is set. The summary shows duration, total volume, sets, PRs, effort rating, and the logged entries. | Last values and summary totals are useful. Leave per-set e1RM and whole-session effort rating out of a beginner 5×5 flow. | https://www.jefit.com/support/faq ; https://www.jefit.com/features/one-rep-max ; https://www.jefit.com/features/log-track |

What this pattern review suggests:

- The strongest shared idea is **previous result beside today's target**, available where the
  set is logged. Hevy, Strong (per reviews), and Jefit all do this; Fitbod keeps it one
  tap away. FreeLift currently asks the user to open History.
- The rest timer is a standard part of the logging loop. StrongLifts and Hevy show
  enough context to know what comes next; FreeLift currently shows only time.
- Review data is not mixed into the set-logging view in these products. Jefit's e1RM
  and PR message are exceptions, and both fit a more flexible logger than linear 5×5.
- Claims for Strong and StrongLifts in the table are weaker where official
  documentation is missing; treat them as market context, not as proof.

### Gym usability and accessibility evidence

| Source | Finding | Consequence for this design |
| --- | --- | --- |
| CHI 2014, "Look at Me, Coach: A Trainer's Critique of Mobile Apps for Weight Training" | A gym app should account for a challenging environment: explicit controls and large targets for use while in motion or holding a device in a difficult position. | Primary actions and rest controls must be large and reachable; do not hide **Complete set** inside a long card. |
| Schildbach and Rukzio, MobileHCI 2010 | Walking increased target selection time by 31%, errors by 23%, and task load by 24% versus standing; 40% larger targets almost fully compensated. | Favor generous touch targets; treat small text links as risky in a gym. This is indirect evidence from walking, not lifting. |
| Ng, 2016 PhD thesis (University of Glasgow) | Touch accuracy while moving was about 57.5%; error rates fell as target diameter grew. | The 48 dp minimum is a floor, not a target for the most important controls. |
| Graphics Interface 2008, one-handed thumb tapping | Non-preferred-hand use was slower and less accurate than preferred-hand use. | Put the main action and rest controls in the lower thumb zone; do not rely on top corners. |
| Android Accessibility Help, touch target size | Interactive targets should be at least 48×48 dp with about 8 dp spacing. | Current 40 dp set circles need larger hit areas and clear labels. |
| Material Design 3 color contrast; WCAG 1.4.1 Use of Color | Text contrast at least 4.5:1 for small text and 3:1 for large text; do not use color alone to convey state. | Pair state colors with text, icons, and check marks; verify light and dark themes. |
| JMIR Aging 2026, co-design study of a muscle-strengthening app | Users valued reminders, progress tracking, and feedback, criticised complexity and poor usability, and noted that manual logging adds burden; the authors suggest logging completed sets rather than every rep. | One-tap **Complete set** and precomputed context fit better than extra input fields. The study is with older adults; apply carefully. |
| Bright Journal of Applied Data Science 2025, user-needs study | Progression tracking was the top-rated need, while users described workout logging flows as cumbersome and history as fragmented. Small sample. | Keep today's target and last result together; do not scatter progress data across tabs. Low-confidence evidence. |
| Pamukkale Journal of Sport Sciences 2025, smartphone use during resistance training | Allowing full smartphone use during a session reduced session volume load by about 10.9% (upper body) and 10.3% (lower body) and lowered enjoyment versus music only. | Reduce interaction and screen reading during sets; keep the active screen glanceable. Indirect and based on one study. |

Limits of this evidence:

- No peer-reviewed study was found on sweat, chalk, or grip fatigue on phone touchscreens.
  The "sweaty hands" argument is design reasoning based on the mobility and touch-target
  studies above.
- No direct study measures glanceability of a workout screen while tired. Contrast and
  target-size guidance are the closest measurable standards.
- The Bright Journal sample is small and the JMIR Aging study is with older adults;
  both are directionally useful, not definitive.

### Feedback, rest, and adherence evidence

| Source | Finding | How this document uses it |
| --- | --- | --- |
| Sports Medicine 2023, systematic review and meta-analysis of feedback in resistance training | Feedback improved acute kinetic and kinematic output, endurance, motivation, and perceived effort; visual feedback was better than verbal feedback (g = 1.11 vs 0.47), and frequent feedback helped acute performance. | Supports clear visual targets and next-set context at the point of action. The studied feedback is mainly performance feedback, not app layout, so this is indirect support. |
| IJBNPA 2024, meta-analysis of feedback on self-monitoring | Interventions with feedback worked better than those without (d = 0.29, 95% CI 0.16-0.43); the best format is unclear. | Showing the user their own result is more useful than more instructions. General physical activity, not lifting. |
| JSCR 2025, RCT of supervised, app-guided, and self-guided resistance training | Adherence was 88.2% supervised, 81.2% app-guided, and 52.2% for a PDF program (n = 79). | An app can support adherence, but it does not prove that any specific chart or screen helps. |
| Frontiers in Sports and Active Living 2026, predictors of long-term resistance-training app adherence | Only 10.1% of beginners were still adherent at 12 months; consistency in the first 28 days was the strongest predictor. | Make the early logging loop simple and reliable. Observational data from one app. |
| JMIR mHealth 2023, survey of physical activity app and wearable use | Users typically use a median of two functions; the most common pattern is self-monitoring plus one other function. | Focus the Workout tab on logging and the next action; do not turn it into an all-purpose dashboard. |
| Grgic et al., Sports Medicine 2017, rest-interval review | Rest longer than 2 minutes appears to help strength in resistance-trained people; 60-120 seconds can suffice for untrained people. | Rest time is exercise- and person-dependent; keep the timer adjustable rather than prescribing one value. |
| de Salles et al., Sports Medicine 2009; Schoenfeld et al., JSCR 2016 | Longer rests (for example 3 minutes versus 1 minute) allowed more repetitions or greater strength and hypertrophy in trained men. | Explains why the timer matters and why a failed set may earn extra rest, as FreeLift already does. |
| Ibbott et al., Perceptual and Motor Skills 2019 | Experienced lifters' self-selected rest still drifted upward across sets while power output declined. | An objective timer plus a next-set cue is reasonable even when users feel ready. |
| Frontiers in Sports and Active Living 2024, rest-interval meta-analysis; PMC 2026 narrative review | Rest above 90 seconds showed little difference in hypertrophy; evidence that apps improve adherence to prescribed rest is limited. | Do not claim the timer changes outcomes. Keep ±15s and Skip so the user can autoregulate. |
| Methods for Regulating and Monitoring Resistance Training (Sports Medicine, PMC7706636) | RPE/RIR and velocity-based methods are practical field methods, but they require extra input or equipment. | Do not add RPE/RIR to this first pass; record it as a later option for autoregulated programs. |

### Design hypotheses to validate

These are hypotheses, not measured results. The app is local-first and has no
analytics, so validation uses moderated sessions with 5 to 8 lifters who already have
workout history, on a debug build and a 360×800 dp phone.

| ID | Hypothesis | How to check it |
| --- | --- | --- |
| H1 | A `Last:` line on preview and current cards lets users compare last time and today without opening History. | Ask "What did you squat last time, and what are you lifting today?" before starting. At least 4 of 5 participants answer correctly in under 5 seconds with no History tap. |
| H2 | A rest panel with next-set context lets users name the next set or exercise without scrolling. | After logging a set, ask "What is next, and with what weight?" Participants answer without scrolling; test both "more sets left" and "next exercise" states. |
| H3 | One docked action area keeps the primary action reachable with one hand and at large font. | At default and 200% font, **Complete set** or **Finish workout** is visible without scrolling; no focused control is hidden; Accessibility Scanner reports no small targets. |
| H4 | Removing review data and future warm-up rows from the active screen reduces scrolling and visual load. | Compare the active screen with the current build on the same 3-exercise day; count scrolls to reach the next action and ask for a 1-10 ease rating. No production A/B test. |
| H5 | Skipping rest after the final working set removes a dead end at the end of the workout. | Time the path from the final set to the summary; the rest panel must not appear and participants must not wait for a timer. |

If a hypothesis fails, change the design option or copy. Do not add more data to the
screen by default.

## Brainstorm: options and tradeoffs

Each table lists the realistic options, the evidence behind them, the expected effect,
the risk, and the recommended choice. Expected effects and risks are hypotheses until
the validation tests above run.

### 1. Where to show the previous result

| Option | Evidence | Expected effect | Risk | Verdict |
| --- | --- | --- | --- | --- |
| History tab only (current) | Hevy, Jefit, and reviews of Strong show previous values inline; data already exists in every session entry. | No new lines on Workout. | The user must leave the workout and scroll history before each exercise. | Rejected. |
| Active current card only | Fits "point of decision" and keeps preview cards minimal. | Helps during work sets, but not while planning the workout. | Pre-workout, the user still cannot compare today's target with last time. | Runner-up. |
| Preview cards + active current card | Hevy and Strong pattern; no extra tap; one muted line. | One-glance progression before and during the workout. | One extra secondary line per preview card; must stay visually quiet. | Recommended. Skip deload sessions and hide when there is no prior session. |
| Separate exercise history sheet | Fitbod and Strong offer deeper history on demand; Hevy puts previous values inline first. | Full history available without leaving the app. | Extra tap exactly when the user is about to lift; too much data for a quick check. | Keep for later, not the primary path. |

### 2. Rest timer surface and content

| Option | Evidence | Expected effect | Risk | Verdict |
| --- | --- | --- | --- | --- |
| Current bottom overlay, timer only, starts after every set | Timer is standard in Strong, Hevy, StrongLifts, Fitbod, and Jefit; StrongLifts shows next-set context. Current code always starts rest (`FreeLiftViewModel.kt:371-387`). | Minimal implementation. | User must remember or scroll for the next set; final set ends in a dead end; overlay covers content at large font. | Rejected. |
| Docked rest panel with timer, next set/exercise, and controls; no rest after the final working set | StrongLifts watch rest screen shows next set and no rest after an exercise's last set; HCI evidence favors large targets and low interaction; rest evidence supports cues but not app-specific outcomes. | Faster return to the right set; no hidden content; clear finish state. | Panel takes vertical space; state-dependent copy must stay correct for warm-ups, failures, deload, and bodyweight or timed exercises. | Recommended. |
| Full-screen or top-left timer only | Strong uses a top-left running timer; full-screen gives maximum readability. | Timer is easy to read. | Hides workout context or moves control out of the thumb zone; more navigation. | Rejected for a phone-first flow. |

### 3. Primary action during an active workout

| Option | Evidence | Expected effect | Risk | Verdict |
| --- | --- | --- | --- | --- |
| Keep **Complete set** inside the current card and **Finish** at the list end (current) | CHI 2014 calls for large explicit controls in a difficult gym environment; current card already holds warm-ups and controls before the button. | No layout change. | Main action can be below the fold; Finish is far away when all sets are done. | Rejected. |
| Move only **Finish** to a docked bar or scroll to the current exercise | Keeps card logging; auto-scroll is documented for Fitbod on WearOS, not phone. | Finish is always visible. | Complete set still depends on scroll; auto-scroll can disorient and disrupt TalkBack focus. | Rejected. |
| One docked action area for Start, Complete set, and Finish; rest panel replaces it during rest | Matches 48 dp guidance, thumb-zone evidence, and the existing Start proposal; removes duplicate controls. | Primary action is always in the same reachable place; card becomes shorter. | Context changes as sets finish; must use explicit labels and not duplicate the action in the card. | Recommended. |

### 4. Warm-up row placement

| Option | Evidence | Expected effect | Risk | Verdict |
| --- | --- | --- | --- | --- |
| Show disabled warm-up rows on every active card (current) | Current code renders them for all weighted cards (`WorkoutScreen.kt:551-574`). | User can see future warm-ups early. | Adds height and inactive choices to every future card; pushes content down. | Rejected. |
| Show warm-up rows only on the current exercise card | Matches one decision at a time; supports the one-tap completed-set flow valued in co-design research. | Shorter list; warm-ups appear when actionable. | User cannot preview the next exercise's warm-ups until it becomes current. | Recommended. |
| Separate warm-up screen or sheet | Keeps cards very short. | Clear focus on warm-ups. | Extra navigation and another screen during every exercise. | Rejected. |

### 5. Plate calculator entry and inline plate numbers

| Option | Evidence | Expected effect | Risk | Verdict |
| --- | --- | --- | --- | --- |
| Keep the full-width **Plate calculator** button after failure controls (current position) | Current code renders it last (`WorkoutScreen.kt:632-640`); Strong and Hevy put plate access near the weight field. | No layout change. | Entry point can be below the fold and is far from the number it uses. | Rejected. |
| Move the button directly under the weight row and keep the result-first sheet | Strong opens plates from the weight field; StrongLifts shows plates with the weight; users need the result at the rack. | Entry point stays close to the weight and above secondary controls; sheet shows diagram and exact per-side list. | One extra tap compared with inline numbers. | Recommended for v1. |
| Always show inline per-side plates on the current card | StrongLifts shows plates during rest; Hevy and Strong make plate calculation an explicit tool. | Zero taps for the plate breakdown. | Default typical-gym equipment can be wrong before the user edits it; adds a long line to every card; nearest-load states get noisy. | Defer until equipment is confirmed; document as a later option. |

### 6. Review data, live PR, and summary totals

| Option | Evidence | Expected effect | Risk | Verdict |
| --- | --- | --- | --- | --- |
| Add charts, e1RM, weekly report, or streak to the active Workout tab | Users value progress tracking (Bright Journal 2025), but use few functions (JMIR mHealth 2023); smartphone use during training reduced volume load in one study. | More motivation data visible. | Distracts from the next set; duplicates History; makes the first screen longer. | Rejected. |
| Keep review data in History; show changes, next workout, new badges, and one duration/volume line in the summary | Matches Jefit summary and feedback evidence; matches existing FreeLift summary role. | Closing feedback without mid-workout clutter. | Volume line can confuse if units or bodyweight-only sessions are handled poorly. | Recommended. Hide volume when it is 0 and show sets instead. |
| Live PR banner during sets | Hevy makes live PR optional; Jefit shows a PR message; StrongLifts uses a star. | Immediate reward on a record. | In linear 5×5 almost every successful weight increase is a record; the banner would fire constantly. | Rejected for v1; revisit for varied rep ranges or accessories. |
| Per-set e1RM on the log screen | Jefit shows it; RPE/RIR and velocity methods are established autoregulation tools. | Extra performance context. | Adds math and another number to read during a set; not needed for the next 5×5 action. | Rejected for v1. |

### 7. Goal, layoff, and elapsed-time context

| Option | Evidence | Expected effect | Risk | Verdict |
| --- | --- | --- | --- | --- |
| Keep goals in History; keep the return hint inside the deload-only card | Current state; goals are already in History, overdue hint only appears with planned deload on. | No extra lines. | Most users never see a return cue; goal progress is hidden while training. | Rejected. |
| Conditional goal line on the current exercise; return hint on pre-workout screen for all programs | Goal weights are user-chosen; feedback research supports showing progress; existing return hint already has copy and a 7-day trigger. | Relevant help only when it applies; no noise for other users. | Two more conditional lines to keep short; goal gap uses working weight, not a promise of future success. | Recommended, low priority after the core active changes. |
| Goal progress on every preview card; always-on elapsed timer | Hevy shows elapsed time and volume; no evidence that a clock helps 5×5 adherence. | More information at a glance. | Clutter and time pressure; goals on all cards duplicate History. | Rejected for v1. Elapsed time may be added later as an option. |

## Web research: what to call the lighter week

### How communities talk about it

| Language | Common term | Findings |
| --- | --- | --- |
| English | **deload**, **deload week**, **planned deload** | The standard shorthand in lifting communities. Reddit r/Fitness, r/Stronglifts5x5, Starting Strength forums, StrongLifts, and 5/3/1 discussions say "deload" / "deload week". "Recovery week" is understood, but it overlaps with a full rest week or active recovery. |
| Korean | **deload** (transliterated as "dirodeu"), **diroding**, **dirodeu week** | Korean lifting guides and communities use the transliterated form of "deload" as the main term for a planned lighter week. The literal word for "weight-reduction week" is understandable but can mean a diet or cutting week. The literal phrase for "recovery week" is vague and reads like a rest or recovery week. |
| Vietnamese | **deload**, local term for a "reduced-load week" | Vietnamese fitness articles commonly keep "deload" and explain it with the local phrase for a reduced-load week. The current pack uses the literal phrase for a recovery week, which leans toward recovery and rest. A native review is recommended. |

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
- Korean guides describe the deload week as a "strategic recovery week" but
  consistently use the transliterated word "deload" (and its variants) for it, and
  stress that it is not a complete rest. The literal "recovery week" phrase is the
  explanation, not the name people search for.

Conclusion: use **deload** as the name in English, the local transliteration or term for
"deload" in Korean, and the local reduced-load term in Vietnamese, with a short
plain-language descriptor nearby. This keeps the app aligned with community vocabulary
while staying clear to a first-time user. Localized copy belongs in the language packs,
not in this English design document.

### Recommended vocabulary and copy

User-facing strings only. Internal identifiers (`periodicDeloadEnabled`,
`recoveryWeek`, `DeloadPhase`, backup keys) stay unchanged so saved data and backups do
not need a migration. The table gives English source copy only. Korean and Vietnamese
packs keep the same keys and use the community terminology described above, with a
short plain-language descriptor where needed.

| Where | Current UI | Proposed UI copy |
| --- | --- | --- |
| Workout strip, training phase | `Periodic recovery week` | `Deload in {remaining} workouts` + subline `{time} · Cycle {cycle}` |
| Workout strip, deload phase | `Periodic recovery week` | `Deload week` + `{done} of {total} done · {load}% weight · {sets} sets` |
| Workout strip, complete | `Recovery week complete...` | `Deload complete` + `Next workout starts Cycle {next}` |
| Card/status secondary line | `Block 1` | `Cycle {cycle} · {done}/{total} training workouts done` |
| Weekly goal | `This week's goal` | Week strip header: `This week` / `{done}/{target} · {remaining}` |
| Settings / Programs switch | `Planned recovery week` | `Planned deload week` |
| Programs preset | `5×5 + recovery week` | `5×5 + deload week` |
| Deload is not rest | `This is not a rest week...` | `A lighter training week, not a rest week. Use {load}% weight and {sets} sets.` |
| Early-start action | `Start recovery week early` | `End cycle early and start deload` |
| Early-start dialog title | `Start recovery week now?` | `Start deload now?` |
| Early-start dialog body | `...the current training block ends here...` | `You have completed {done} of {total} training workouts. The remaining {remaining} will be skipped, and your next {deloadTotal} workouts use {load}% weight and {sets} sets. Cycle {next} starts after that.` |
| Dialog buttons | `Start recovery week` / `Cancel` | `Start deload` / `Keep training` |
| Settings description | `...Also called a deload. ... take a recovery week...` | `Train for several weeks, then do a deload week with lighter weights and fewer sets. A deload week is a training week, not a rest week. Turn off to use normal 5×5.` |
| Intro dialog title/body | `How recovery weeks work` | `How deload weeks work`: `A deload week is a lighter training week, not a rest week. After {training} training weeks, you do {deload} deload week(s) at {load}% of your normal weight and fewer sets, for example {sets} sets instead of 5. Your normal weights return after the deload.` |
| Programs rules | `Train {training} weeks, then {deload} recovery week(s)...` | `Train {training} weeks, then a {deload}-week deload · {load}% weight · {sets} sets` |

Additional copy rules:

- **Always include the unit** in training-progress copy: "Deload in 32 workouts", not
  "recovery in 32".
- **Never call both mechanisms "deload" on the same screen.** The failure rule is a
  reactive weight reset: `−10% after 3 failed workouts`. Reserve "deload week" for the
  planned lighter week.
- Use **Cycle** everywhere in the UI. Do not mix "Block 1", "new cycle", and a literal
  translation of "1st block".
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
| Last normal result per exercise | A muted `Last:` line on each preview card and on the active current card | Lets the user compare today's target with last time without opening History; skip deload sessions. |
| Warm-ups | Active current exercise card only | Future exercises' warm-ups are not actionable yet and add height. |
| Active workout progress | Active header (`{done}/{total} sets done`) | The user needs to know how much of today's session remains. |
| Rest and next action | Docked rest panel or docked complete/finish action | The user decides what to do next during rest; review data does not help there. |

### State 1: training phase (compact strip)

Show one tappable surface (about two lines + progress bar), not a full card:

```
┌──────────────────────────────────────────────┐
│ Deload in 15 workouts · ~4 weeks      Details│
│ Cycle 1 · 17/32 training workouts done       │
│ ████████████████░░░░░░░░░░░░░░░░░░░░░         │
└──────────────────────────────────────────────┘
```

- Headline uses the remaining training sessions from `status.trainingRemaining` and the
  existing estimated time label. The number is always followed by a countable noun
  (`workouts` in English); localized copy keeps the same structure.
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

The earlier "start early" wording was odd because the user is not starting something
early on a fixed calendar; they are ending the current cycle early and switching
phase. The new action names both effects, and the dialog states the skipped workout
count.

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

- Title: `Deload week`
- Right label: `{done} of {total} done`
- Subline: `Not a rest week · {load}% weight · {sets} sets`

During an active deload workout, keep the existing short banner above the exercise
cards, but use accurate progress wording:

- Banner title: `Deload week`
- Banner line: `{done} of {total} done · {load}% weight · {sets} sets only`

The current active banner computes `current = deloadCompleted + 1` and displays
`Recovery week {current}/{total}`. That is ambiguous: before the first workout it says
1/3, and after one completed workout it says 2/3 even though two are not done. Use the
completed count and the word "done" (or "Workout {next} of {total}" for the active
session), not a bare fraction.

### State 3: deload complete

One line, no action:

- `Deload complete · Your next workout starts Cycle 2.`

Keep it as a slim surface so Start workout remains the focus.

### State 4: planned deload is off

Today a small `Training style` card still appears before **Next workout**, showing the
compact rule line. Remove it from the Workout tab. The full training-style card and
plain-language rules already exist in Programs, so the Workout tab can go straight from
the week strip to **Next workout**. If a reminder is wanted, put a text link at the
bottom of the expanded area or in Programs, not a card above today's workout.

### Pre-workout context: last result and return note

Each preview card adds one muted secondary line under the sets × reps line when the
exercise has a previous normal session. Use the same line on the active current card.

- **Source:** the most recent finished session whose `recoveryWeek` is false and whose
  entries include the exercise. Ignore deload sessions so the line compares normal
  training loads. Program and day do not matter because FreeLift stores one working
  weight per exercise.
- **Weighted exercise:** `Last: {weight} · {done}/{total} sets`, for example
  `Last: 65 kg · 5/5 sets`. A failed session shows its actual completion count
  (`Last: 65 kg · 4/5 sets`).
- **Reps or timed exercise:** `Last: {done}/{total} sets · {reps}` or
  `Last: {done}/{total} sets · {seconds}s`, using the stored target value from that
  session.
- **No history:** hide the line. Do not show `No history`.
- **Weight and units:** format with the current unit and exact display formatting, not
  the progression-step rounder. Keep the line `bodySmall` and muted; today's weight on
  the right stays the title-sized number.
- **Filter on load:** when the history is empty or malformed, the helper returns null and
  the card omits the line.

The existing `periodization.overdue_hint` line moves out of `PeriodizationCard` and
appears once on the pre-workout screen when the latest finished session is 7 or more
days old, for every program, not only when planned deload is on. Put it under the
next-workout subline and remove it from `PeriodizationCard` so it appears once. Hide it
while a workout is active. Do not change the user's weights automatically; this is
context only.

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
- This section covers the pre-workout state only. In an active workout, the same
  docked action area shows **Complete set** or **Finish workout**, and the rest panel
  replaces it while resting. See [Active workout information and
  controls](#active-workout-information-and-controls).
- Keep the existing rest timer sound and vibration and the background timer restore;
  only the surface that shows them changes.
- Accessibility: the docked bar is in the normal layout, so TalkBack and keyboard focus
  reach every preview card and the button without anything covering focused content.
  The button keeps the visible text **Start workout** as its accessible label.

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
│ Last: 65 kg · 5/5 sets              │
┌ Bench Press                 62.5 kg ┐
│ 5 sets × 5 reps                     │
│ Last: 60 kg · 5/5 sets              │
┌ Barbell Row                 52.5 kg ┐
│ 5 sets × 5 reps                     │
│ Last: 50 kg · 5/5 sets              │
└─────────────────────────────────────┘
────────────────────────────────────────   ← docked bar
[            Start workout            ]
[ Workout  Programs  History  Settings ]
```

The week strip keeps its day circles; its top row now carries the weekly count and days
left. The cycle strip takes less vertical space and says one thing clearly. Each preview
card shows today's weight as the primary number and last normal performance as a muted
secondary line. The Start button is always on screen. The exercise list still scrolls if
the user wants to see every preview card above the docked bar.

### Acceptance criteria

- With planned deload on and a 3-exercise day at default font on a 360×800 dp screen,
  **Start workout** is visible without scrolling.
- With 200% font size, **Start workout** stays visible; preview cards remain fully
  reachable by scrolling, and no focused item is hidden behind the bar.
- No screen on the Workout tab contains "Periodic recovery week", "Start recovery
  week early", "Start recovery week now?", a bare fraction like `Recovery week 2/3`,
  or the phrase `Block 1` mixed with `Cycle`.
- The deload strip shows exactly one countdown (`remaining` workouts + time) in the
  training phase, and one completed count (`done` of `total`) in the deload phase.
- The early-end action is reachable in two steps (Details → action) and its dialog
  names the skipped workout count.
- Each preview card shows at most one `Last:` line; it uses the latest non-deload session
  containing that exercise, and it is absent for an exercise with no normal history.
- After 7 or more days without a finished workout, the return hint appears once on the
  pre-workout screen for every program and does not appear during an active workout.

## Active workout information and controls

This section defines the in-workout half of the Workout tab. It builds on the pre-workout
layout above and derives every new value from local state that already exists:
`activeWorkout`, `history`, the active program, `goalWeightsKg`, and settings. No schema
change or migration is needed.

### Active header and progress

Replace the compact week strip and the starter-cycle summary while a workout is active
with one compact header:

```
Workout in progress                       Cancel
Workout A · 6/15 sets done

[deload banner appears here only during a deload workout]
```

- **Workout in progress** stays the small status line, with **Cancel workout** and its
  existing confirmation on the right.
- The day title and total set progress share the next line: `Workout A · 6/15 sets done`.
  Count completed working sets across `displayExercises`; the total uses each exercise's
  active set count, so a deload workout correctly shows the reduced total.
- Remove the compact `WeekStrip` and the `cycleActiveSummary` line while a workout is
  active (`WorkoutScreen.kt:150`, `213`). Weekly and cycle progress are pre-workout
  context; the active screen shows progress toward finishing this session.
- Keep the short deload banner during a deload workout so the lighter weights and sets
  are explained. Keep its copy from the deload terminology section.
- Elapsed time is not part of the first version. It appears only in the summary. A
  later option can add it to the active header if user testing asks for it.

### Current exercise card

- **Preview cards** show the `Last:` line described above. **Active cards** show it only
  on the current exercise, not on every future card. When the current exercise changes,
  the next card gets the line and its controls.
- **Warm-up rows** render only on the current exercise card when warm-ups are enabled.
  Future cards omit them. Completed warm-up rows disappear with the exercise when the
  current exercise changes.
- **Goal line:** when `data.goalWeightsKg[exercise.id]` exists and is above the current
  working weight, show one muted line under `Last:`:
  `Goal 100 kg · 7.5 kg to go`. Format the goal and remaining amount in the display
  unit. If the working weight is at or above the goal, omit the line; History already
  shows the reached goal and badge.
- **Set circles:** keep them as a secondary one-tap shortcut, but raise each circle's
  touch target to at least 48×48 dp (the visual circle can stay smaller inside the
  target). Give every circle a label and state for TalkBack, for example
  `Set 3 of 5, done` or `Set 3 of 5, not done`; do not rely on color or a check mark
  alone. Keep the `{done}/{total} sets` header label.
- **Weight row:** keep the `−`, weight, and `+` controls and the existing deload lock.
  Put the **Plate calculator** action directly under the weight row, before failure
  controls, as a compact action instead of the last full-width button on the card.
- **Failure controls:** keep **Mark as failed** / **Clear failure** and the failure
  streak hint on the current card. Keep **Marked as failed** visible when active.
- **Removed from the card:** the full-width **Complete set** button. It moves to the
  docked action area so there is one primary button, not two. The in-list **Finish
  workout** button and the in-list **All sets are done.** text also move out; the bar
  handles both end states.
- **Early finish:** finishing before all sets are done stays possible. Put a muted
  **Finish early** text button at the end of the exercise list while sets remain; it
  opens the existing `Finish this workout?` confirmation that records missing sets as
  failed. When all sets are done, hide it and show **Finish workout** in the docked bar.
- Do not auto-scroll the list when the current exercise changes. The docked action
  context names the next exercise, so the user is never surprised by motion or a
  shifted TalkBack focus.

### Docked action area

One bottom action surface serves the whole Workout screen. It is part of the layout,
not an overlay, and sits above the app navigation bar with reserved space.

| State | Supporting line | Primary button |
| --- | --- | --- |
| No active workout | none | **Start workout** |
| Active, sets remain | `Squat · Set 4 of 5 · 67.5 kg × 5` | **Complete set** |
| Active, resting | Rest panel (see below) | Rest controls |
| Active, all sets done | `All sets are done.` | **Finish workout** |

```
┌────────────────────────────────────────┐
│ Squat · Set 4 of 5 · 67.5 kg × 5       │
│ [            Complete set            ] │
└────────────────────────────────────────┘
```

- The supporting line uses the current exercise, next incomplete set number, and that
  set's target. Weighted exercises show `{weight} × {reps}`; reps exercises show the
  rep target; timed exercises show seconds.
- Tapping **Complete set** calls the same action as the current set circle and updates
  the supporting line, rest panel, and header immediately.
- When all sets are done, the supporting line becomes `All sets are done.` and the
  button becomes **Finish workout**. Tapping it finishes directly with no confirmation,
  as today when all sets are done.
- The button keeps a minimum height of 56 dp and the supporting line can wrap at large
  font sizes. The whole surface grows instead of clipping.
- **Finish early** at the end of the list opens the existing incomplete-workout
  confirmation; incomplete sets are still recorded as failed.

### Rest panel

The rest panel replaces the docked action area while rest is running. It keeps the
current start/stop behavior and the existing sound, vibration, and background restore,
but adds the next action.

```
┌────────────────────────────────────────┐
│ Rest after failed set            2:30  │
│ Next: Set 3 of 5 · Squat · 62.5 kg × 5 │
│ [ −15s ] [ +15s ]           [Skip rest]│
└────────────────────────────────────────┘
```

Rules:

- **When rest starts:** after a working set when at least one working set remains in
  the session. Starting a new set restarts the timer as today; failure still adds the
  failed-set rest and shows `Rest after failed set`.
- **When rest does not start:** after the last working set of the whole workout. Stop
  any running rest if the user completes that last set early; the action area shows
  **Finish workout** immediately.
- **Rest after an exercise's last set:** the timer still runs if more exercises remain;
  the next line names the next exercise and its target, for example
  `Next: Bench Press · 62.5 kg`. For bodyweight or timed exercises show the value label
  instead of a weight.
- **Rest after a warm-up set:** keep the current 60-second warm-up rest. Show the next
  warm-up as `Next: Warm-up 2 of 3 · 47.5 kg × 3`; after the last warm-up show the first
  working set as `Next: Set 1 of 5 · Squat · 62.5 kg × 5`.
- **Next line during working sets:** `Next: Set {set} of {total} · {exercise} · {target}`
  for the current exercise while sets remain. Use the current exercise's active weight
  and target, so deload and adjusted weights are correct.
- **Layout:** reserve the panel height inside the same bottom layout area as the
  action bar; remove the fixed 88 dp padding and bottom overlay. The scroll content
  takes the remaining height, so no card or focused control is covered. Put `−15s`,
  `+15s`, and **Skip rest** in a row that wraps at large font sizes; each control is at
  least 48 dp high.
- **When the timer ends:** the panel disappears and the action bar returns with the
  next set context. Keep the existing end sound/vibration and the restored timer after
  app restart. When restoring, derive the next line from the restored active workout
  state; no new storage field is needed.
- **No full-screen timer:** the rest panel stays in the bottom thumb zone with the
  current high-contrast surface style.

### Workout summary

Keep the existing summary structure: each exercise result (`Increased`, `Failed`,
`Deload`, `Recovery`, `Failed · increased`) with the next weight or target, next workout
day, cycle or deload line, new badges, and **Done**. Add one muted line under the title:

```
Workout complete
42 min · 4,120 kg total volume
Squat                         Increased
Next weight: 70 kg
...
```

- Use session duration from `startedAt`/`finishedAt` and total volume from
  `HistoryStats.sessionVolumeKg`, formatted with the same helpers as History.
- If total volume is 0 (for example a bodyweight or timed-only session), show
  `{minutes} min · {sets} sets` instead of a zero volume.
- Do not add charts, the full history list, goal management, or live PR banners to the
  summary.

### Accessibility and interaction

- **Touch targets:** set circles, rest controls, plate calculator, and action buttons
  are at least 48×48 dp with comfortable spacing. The main action button is at least
  56 dp high; the visual set circle can be smaller only inside a 48 dp hit area.
- **Set circles:** expose `Set {set} of {total}, done` / `not done` as the accessible
  label/state; the visible number or check stays secondary. Keep disabled future-set
  circles out of the focus order or label them clearly as unavailable.
- **Rest panel:** group the panel text so TalkBack reads the remaining time and next
  action in one pass. Label `−15s` and `+15s` for accessibility as "Subtract 15
  seconds" and "Add 15 seconds"; do not announce the countdown every second. Announce
  rest start and timer end once; existing notification, sound, and vibration remain.
- **State changes:** after tapping **Complete set**, do not move focus unexpectedly;
  the new supporting line and rest panel become the next items in reading order. Do
  not rely on color alone for done, failed, deload, or rest states.
- **Large text:** at 200% font, action context, rest next line, and controls wrap or grow
  without hiding content; the content column scrolls fully above the bottom surface.
- **Contrast:** check small text at 4.5:1 and large text/non-text controls at 3:1 in
  light and dark themes.

### Active-state string keys (suggested)

| Key (suggested) | English |
| --- | --- |
| `workout.last_result_weight` | `Last: {weight} · {done}/{total} sets` |
| `workout.last_result_reps` | `Last: {done}/{total} sets · {reps} reps` |
| `workout.last_result_time` | `Last: {done}/{total} sets · {seconds}s` |
| `workout.goal_remaining` | `Goal {goal} · {remaining} to go` |
| `workout.sets_done` | `{done}/{total} sets done` |
| `workout.action_context_weight` | `{exercise} · Set {set} of {total} · {weight} × {reps}` |
| `workout.action_context_value` | `{exercise} · Set {set} of {total} · {target}` |
| `workout.rest_next_set_weight` | `Next: Set {set} of {total} · {exercise} · {weight} × {reps}` |
| `workout.rest_next_set_value` | `Next: Set {set} of {total} · {exercise} · {target}` |
| `workout.rest_next_warmup` | `Next: Warm-up {set} of {total} · {weight} × {reps}` |
| `workout.rest_next_exercise_weight` | `Next: {exercise} · {weight}` |
| `workout.rest_next_exercise_value` | `Next: {exercise} · {target}` |
| `workout.set_a11y_done` | `Set {set} of {total}, done` |
| `workout.set_a11y_pending` | `Set {set} of {total}, not done` |
| `workout.rest_sub_a11y` | `Subtract 15 seconds` |
| `workout.rest_add_a11y` | `Add 15 seconds` |
| `workout.finish_early` | `Finish early` |
| `workout.summary_stats_time_volume` | `{minutes} min · {volume} total volume` |
| `workout.summary_stats_time_sets` | `{minutes} min · {sets} sets` |

Reuse existing keys where the visible text stays the same: `workout.complete_set`,
`workout.finish`, `workout.all_done`, `workout.rest_remaining`,
`workout.rest_after_failed`, `workout.rest_sub`, `workout.rest_add`,
`workout.rest_skip`, `workout.set_progress`, `workout.warmup_title`, and
`workout.plate_calculator`. Add the new keys to `en`, `ko`, and `vi` with the same
placeholders and native review for new localized wording.

### Acceptance criteria for the active workout

- At 360×800 dp and default font on a 3-exercise day, the active header and the docked
  **Complete set** button are visible without scrolling; with warm-ups on, the current
  card does not repeat a second Complete set button.
- At 200% font, the supporting line and rest next line wrap; the primary button and rest
  controls stay reachable; no card, focused control, or last item is hidden behind a
  bottom surface.
- The active screen shows `{done}/{total} sets done`, no compact week strip, and no
  starter-cycle summary line.
- `Last:` shows the latest non-deload result for the exercise and is hidden when no
  normal history exists. Goal line appears only on the current exercise while a goal is
  set and above the working weight.
- Warm-up rows appear only on the current exercise card.
- **Complete set** exists once (docked), **Finish workout** appears in the docked bar
  only when all sets are done, and **Finish early** stays at the end of the list with
  the existing confirmation.
- After a working set with sets remaining, the rest panel names the next set; after an
  exercise's last set with exercises remaining, it names the next exercise; after a
  warm-up, it names the next warm-up or first working set; after the final working set
  of the workout, no rest panel appears and **Finish workout** shows immediately.
- Rest controls adjust or skip the timer; timer end or skip returns the docked action
  bar with the next set context; a running timer is stopped if the final set is
  completed early.
- Set circles have at least a 48 dp hit area and TalkBack labels for set number and
  state; rest controls meet 48 dp and have readable labels; light/dark contrast passes.
- The summary shows duration and total volume (or duration and sets when volume is 0)
  without adding charts or full history.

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

- The current exercise card keeps the **Plate calculator** action and moves it
  directly under the weight row, above failure controls. This keeps the entry point
  next to the number it calculates and visible without scrolling past warm-ups or
  failure controls. Future cards show no plate button; the sheet remains one tap away.
- Add a **Plate calculator** section in Settings, under the program section, showing a
  summary such as `Olympic bar 20 kg · 7 plate sizes` and an **Edit equipment** button. This gives a second, more discoverable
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

1. **Header**: drag handle, title `Plate calculator`, exercise name.
2. **Result block** (top):
   - Status label with icon + text: `Exact` (check icon) or `Closest you can
     load` (warning icon). Icon and text, never color alone.
   - Large total weight.
   - Bar weight and per-side weight line.
   - Plate diagram for one side, heaviest plate nearest the bar/sleeve, smallest
     outside. Each plate is a rounded rectangle with the weight written on it or in a
     label row below. Plate height is proportional to size; color stays within the
     app's Material scheme so light/dark themes and contrast hold. Size and color are
     never the only cue.
   - Always include the text line `Per side: 20 + 2.5 + 1.25 kg` for screen readers,
     large fonts, and quick checking.
   - When multiple plates of the same size are used, either repeat the plate in the
     diagram or group the text as `20 × 2 + 10 + 2.5 kg`. The diagram repeats them so
     the user can count physical plates.
   - When not exact, show two selectable chips: the nearest load below and the nearest
     load above (if one exists), each with the total and signed difference. Selecting a
     chip updates the diagram and total; the target stays as typed.
3. **Target block**:
   - `Target weight` numeric field with `−` and `+` buttons
     (2.5 kg / 5 lb step, or the smallest owned plate step when smaller; typing allows
     any valid value).
   - Helper: `Includes bar`.
   - A reset link/chip `Working weight 67.5 kg · Reset`.
   - Caption when the target differs or always: `Does not change your workout weight`.
     This is important because the calculator is opened from a live workout and users
     might expect a weight change to apply.
4. **Equipment summary**:
   - `Bar` row with the selected bar name and weight, and `Change`.
   - `Plates` row with count summary and `Edit`, plus source caption:
     `Typical gym setup` until the user edits, then `My equipment`.
   - Changing the bar here updates the default bar for the profile (state this
     implicitly by persisting it; reopening uses the same bar). The plate result
     recalculates immediately.
5. **Done** button at the bottom. Changes to the target are temporary; equipment
   changes are saved immediately.

Result states and copy:

| State | Condition | Result block | Copy |
| --- | --- | --- | --- |
| Exact | Combination equals target | Primary result | `Exact` |
| Closest | Exact impossible, at least one candidate exists | Warning result + lower/upper chips | `Closest you can load`; `{delta} below target`; `{delta} above target` |
| Bar only | Target equals bar weight | Bar result, no plates | `Bar only — no plates needed` |
| Below bar | Target is less than bar weight | Error under the target field; bar weight still shown | `Target is lighter than the {bar} bar.` |
| No plates | All plate counts are 0 pairs | Empty inventory prompt | `No plates in My equipment. Add plates to calculate.` (button: `Edit equipment`) |
| Above max | Target is heavier than bar + all owned plates | Closest lower candidate only | `With your plates, the most you can load is {max}.` |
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
  `Unit: kg · change in Settings`. Do not convert a 20 kg bar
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
  gym setup?`) and restores the default bar and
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
  `Decrease 20 kg pairs`, and expose the current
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

### Plate calculator and equipment string keys

Replace the current `plate_*` leftover string with the result-state strings below.
Keep existing keys where the meaning is unchanged (`workout.plate_calculator`,
`workout.plate_bar`, `workout.plate_per_side`). English and Korean are built in;
Vietnamese ships as a downloadable pack, so all three JSON files need the same keys and
the existing key-parity test must stay green. This document lists English source copy
only. Put localized wording in each language pack and get a native review for new
translations.

| Key (suggested) | English |
| --- | --- |
| `workout.plate_exact` | `Exact` |
| `workout.plate_closest` | `Closest you can load` |
| `workout.plate_below_target` | `{delta} below target` |
| `workout.plate_above_target` | `{delta} above target` |
| `workout.plate_bar_only` | `Bar only — no plates needed` |
| `workout.plate_below_bar` | `Target is lighter than the {bar} bar.` |
| `workout.plate_no_plates` | `No plates in My equipment. Add plates to calculate.` |
| `workout.plate_above_max` | `With your plates, the most you can load is {max}.` |
| `workout.plate_target_label` | `Target weight` |
| `workout.plate_includes_bar` | `Includes bar` |
| `workout.plate_working_weight` | `Working weight {weight}` |
| `workout.plate_reset_target` | `Reset` |
| `workout.plate_no_weight_change` | `Does not change your workout weight` |
| `workout.plate_total` | `Total {weight}` |
| `workout.plate_bar_row` | `Bar` |
| `workout.plate_equipment_typical` | `Typical gym setup` |
| `workout.plate_equipment_mine` | `My equipment` |
| `workout.plate_edit_equipment` | `Edit equipment` |
| `equipment.title` | `My equipment` |
| `equipment.unit_note` | `Unit: {unit} · change in Settings` |
| `equipment.bars` | `Bar` |
| `equipment.add_bar` | `Add bar` |
| `equipment.bar_name` | `Name (optional)` |
| `equipment.weight` | `Weight` |
| `equipment.plates` | `Plates` |
| `equipment.pairs_help` | `Pairs you can put on one side. 1 pair = 2 plates. The calculator never uses more.` |
| `equipment.pairs_summary` | `{pairs} pairs · {plates} plates` |
| `equipment.pair_summary_one` | `1 pair · 2 plates` |
| `equipment.add_plate` | `Add plate size` |
| `equipment.pairs_per_side` | `Pairs per side` |
| `equipment.remove` | `Remove {weight}` |
| `equipment.reset` | `Reset to typical gym` |
| `equipment.reset_confirm` | `Reset plates and bars to the typical gym setup?` |
| `equipment.duplicate_plate` | `This plate size already exists.` |
| `equipment.invalid_value` | `Enter a weight above 0 and up to 2 decimals.` |
| `equipment.saved_note` | `Saved on this device. Included in backups.` |
| `settings.plate_calculator` | `Plate calculator` |
| `settings.plate_calculator_summary` | `{bar} · {sizes} plate sizes` |

Also update in the three packs: `periodization.*` strings listed in the vocabulary table,
`settings.periodization*` strings, and `periodization.preset_deload`; add the
pre-workout and active-state keys from the sections above; remove obsolete keys such as
`periodization.start_early` and `periodization.start_early_action` or repoint them to
the new labels. Do not leave unused recovery-week wording in the packs. Keep
`periodization.overdue_hint` on the pre-workout screen and check that its English copy
matches the 7-day return rule. The key-parity test must cover all new keys in `en`,
`ko`, and `vi`.

## Implementation plan

No training-engine or data-migration logic is needed for the terminology, pre-workout,
and active-workout changes. Plate equipment is additive and keeps today's default
results.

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

### Phase 2: Pre-workout layout and context

Files: `ui/WorkoutScreen.kt`, `ui/PeriodizationUi.kt`, `ui/CycleUi.kt` (Week strip
header), and a small pure helper for last-session lookup (for example in
`core/HistoryStats.kt`).

- Move the weekly count and days left into the Week strip header; remove the duplicate
  weekly-goal box from the cycle card.
- Replace the large training-phase `PeriodizationCard` with the compact two-line strip
  and expandable details. Keep the deload and complete states as compact surfaces.
- Move the early-end action inside expanded details and use the new confirmation copy.
- Remove the compact rule line/card from the Workout tab (both with planned deload on
  and off). Programs keeps the plain-language rules.
- Add the docked **Start workout** bar with reserved content space for the inactive
  workout state; remove the in-list Start button.
- Add the muted `Last:` line to preview cards using the latest non-deload session
  containing each exercise; format weighted, reps, and timed entries; hide when none.
- Move the existing `periodization.overdue_hint` out of `PeriodizationCard` to the
  pre-workout screen for all programs when the last finished session is 7+ days old.
- Check the deload active banner uses the completed count and compact copy.
- No changes to `PeriodizationCalculator` rules, targets, or stored data.

### Phase 3: Active workout information and actions

Files: `ui/WorkoutScreen.kt`, `ui/FreeLiftViewModel.kt`, `ui/CycleUi.kt` (pre-workout
only), a pure helper for next-action and last-result logic (for example
`core/WorkoutInsights.kt` or `core/HistoryStats.kt`), and new unit tests.

- Replace the compact week strip and starter-cycle line during an active workout with
  the header `Workout A · {done}/{total} sets done`; keep Cancel and the deload banner.
- Add the active current-card `Last:` line and conditional goal line; render warm-up
  rows only on the current exercise card; raise set-circle hit areas to at least 48 dp
  with TalkBack labels; move **Plate calculator** under the weight row.
- Remove the in-card **Complete set** button and in-list **Finish workout** button.
  Add the docked action area for **Complete set** and **Finish workout**; keep a muted
  **Finish early** text button at the end of the list with the existing confirmation.
- Add the docked rest panel with countdown, next set/warm-up/exercise line, ±15s, and
  Skip. Stop starting rest after the final working set and stop a running rest if the
  final set is completed early. Keep the 60-second warm-up rest and failed-set extra
  rest.
- Derive the next action for working sets, last set of an exercise, warm-ups,
  bodyweight/timed exercises, and deload states. Derive restored rest context after an
  app restart from the saved active workout.
- Add duration and total volume (or sets when volume is 0) to the summary; reuse
  `HistoryStats.sessionVolumeKg` and existing formatting.
- Add all active-state keys to `en`, `ko`, and `vi`; keep placeholder parity.
- Unit tests: last-result selection (latest, skip deload, weighted/reps/timed, empty
  history), total set progress including deload sets, next-action selection in all
  states, final-set no-rest rule, goal remaining, summary volume/duration, and
  malformed history fallback. Manual accessibility and 200% font checks cover layout.

### Phase 4: Plate core, data, and backup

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

### Phase 5: Plate UI, settings entry, and polish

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

1. **Terminology:** English `deload week` / `planned deload`. The Korean pack should use
   the local community term for "deload" (transliterated) with a plain descriptor such
   as "a lighter recovery week"; the Vietnamese pack should use "deload" and the local
   reduced-load term, pending a native check. If beginners remain a concern, keep the
   descriptor visible on the Workout strip and in the intro dialog rather than
   reverting to the literal "recovery week" label.
2. **Cycle vs block:** use `Cycle` in all UI copy so `Block 1` and localized words for
   "cycle" do not collide. Internal code and `docs/periodization.md` can keep "block"
   as the technical term.
3. **Docked action area scope:** one docked action area covers Start, Complete set,
   Finish workout, and the rest panel. The in-card Complete set button and in-list
   Finish button are removed; **Finish early** remains at the end of the list with the
   existing confirmation. Phase 2 implements only the pre-workout Start state; Phase 3
   implements the active states.
4. **Previous result source:** use the latest finished session containing the exercise
   whose `recoveryWeek` is false, regardless of program or workout day, because FreeLift
   stores one working weight per exercise. Show it on preview cards and the active
   current card only; hide it when absent.
5. **Rest after the final set:** no rest starts after the last working set of the
   workout; a running rest stops when the final set is completed early. Rest after an
   exercise's last set still runs with the next-exercise line.
6. **Conditional context:** a goal line appears only on the active current exercise
   when a goal is set and the working weight is below the goal. Move the existing
   over-a-week return hint from the deload-only card to the pre-workout screen for all
   programs using the existing copy.
7. **Calculator target write-back:** the target field is calculator-only in v1. If users
   later want it, add an explicit `Use as working weight` action that respects the
   existing deload weight-adjust lock, not an implicit change.
8. **Equipment profiles:** one profile per unit in v1; named per-gym profiles, collars,
   and single-side/machine mode are later additions.
9. **Default plate counts:** the typical gym table above (kg max 287.5 kg, lb max
   450 lb) is the starting inventory until the user edits it.
10. **Old wording in docs:** once the UI changes, update the user-facing copy sections
    in `docs/periodization.md`; the historical research notes can keep the old working
    title for context.

## Sources

### In-workout logging patterns (market review)

- Hevy, "Previous Workout Values" — https://www.hevyapp.com/features/track-exercises
- Hevy, "Workout Rest Timer" — https://www.hevyapp.com/features/workout-rest-timer
- Hevy, "Live PR Notifications" — https://www.hevyapp.com/features/live-pr
- Hevy, "Live Activity" — https://www.hevyapp.com/features/live-activity
- Strong Help, "Rest timer" — https://help.strongapp.io/article/231-rest-timer
- Strong Help, "About exercise detail" —
  https://help.strongapp.io/article/237-about-exercise-detail
- Splyt, "Strong app feature audit" — https://splyt.fit/apps/strong
- Lifehacker, "Strong weight lifting app review" —
  https://lifehacker.com/tech/strong-weight-lifting-app-review
- StrongLifts Support, "How does the rest timer work on my Apple Watch?" —
  https://support.stronglifts.com/article/197-apple-watch-rest-timer
- StrongLifts Support, "Rest timer" — https://support.stronglifts.com/article/39-timer
- StrongLifts Support, "How do I log sets?" —
  https://support.stronglifts.com/article/212-log-sets
- Fitbod Support, "How to Navigate the Exercise Details Screen" —
  https://help.fitbod.me/hc/en-us/articles/30721437384215-How-to-Navigate-the-Exercise-Details-Screen
- Fitbod Support, "Rest Timer" —
  https://help.fitbod.me/hc/en-us/articles/360006340194-Rest-Timer
- Fitbod Support, "WearOS" —
  https://help.fitbod.me/hc/en-us/articles/4406074415383-WearOS
- Jefit Support, "FAQ" — https://www.jefit.com/support/faq
- Jefit, "One Rep Max" — https://www.jefit.com/features/one-rep-max
- Jefit, "Log & Track" — https://www.jefit.com/features/log-track

### Gym context, ergonomics, and accessibility

- "Look at Me, Coach: A Trainer's Critique of Mobile Apps for Weight Training"
  (CHI 2014) — https://www.cs.toronto.edu/~mcosmin/pubs/chi2014sports_coaches-app.pdf
- Schildbach and Rukzio, "Investigating Selection and Reading Performance on a Mobile
  Phone while Walking" (MobileHCI 2010) —
  https://www.uni-ulm.de/fileadmin/website_uni_ulm/iui.inst.100/institut/Papers/Prof_Rukzio/2010/SchildbachMobileHCI2010.pdf
- Ng, "The effects of encumbrance and mobility on touch-based gesture interactions"
  (PhD thesis, University of Glasgow, 2016) — https://theses.gla.ac.uk/7185/1/2016ngphd.pdf
- "One-handed thumb tapping" (Graphics Interface 2008) —
  https://graphicsinterface.org/proceedings/gi2008/gi2008-8/
- Android Accessibility Help, "Touch target size" —
  https://support.google.com/accessibility/android/answer/7101858
- Material Design 3, "Color contrast" —
  https://m3.material.io/foundations/designing/color-contrast
- W3C WAI, "Understanding SC 1.4.1: Use of Color" —
  https://www.w3.org/WAI/WCAG22/Understanding/use-of-color
- JMIR Aging, co-design study of a muscle-strengthening app (2026) —
  https://aging.jmir.org/2026/1/e87332
- Bright Journal of Applied Data Science, user-needs study (2025) —
  https://bright-journal.org/Journal/index.php/JADS/article/download/1074/563
- Pamukkale Journal of Sport Sciences, smartphone use during resistance training (2025) —
  https://dergipark.org.tr/en/pub/psbd/article/1588327

### Feedback, rest, and adherence

- Sports Medicine, systematic review and meta-analysis of feedback in resistance
  training (2023) — https://link.springer.com/article/10.1007/s40279-023-01877-2
- IJBNPA, meta-analysis of feedback on self-monitoring (2024) —
  https://ijbnpa.biomedcentral.com/articles/10.1186/s12966-023-01555-6
- JSCR, randomized trial of supervised, app-guided, and self-guided resistance
  training (2025) — https://pmc.ncbi.nlm.nih.gov/articles/PMC12529976
- Frontiers in Sports and Active Living, predictors of long-term resistance-training
  app adherence (2026) —
  https://www.frontiersin.org/journals/sports-and-active-living/articles/10.3389/fspor.2026.1855668/full
- JMIR mHealth, survey of physical activity app and wearable use (2023) —
  https://mhealth.jmir.org/2023/1/e49148
- Grgic et al., rest-interval systematic review (Sports Medicine, 2017) —
  https://link.springer.com/article/10.1007/s40279-017-0788-x
- de Salles et al., rest interval between sets (Sports Medicine, 2009) —
  https://link.springer.com/article/10.2165/11315230-000000000-00000
- Schoenfeld et al., longer interset rest (JSCR, 2016) —
  https://journals.lww.com/nsca-jscr/fulltext/2016/07000/Longer_Interset_Rest_Periods_Enhance_Muscle.3.aspx
- Ibbott et al., self-selected interset rest in experienced lifters (2019) —
  https://journals.sagepub.com/doi/10.1177/0031512519835976
- Frontiers in Sports and Active Living, Bayesian meta-analysis of inter-set rest
  (2024) — https://www.frontiersin.org/journals/sports-and-active-living/articles/10.3389/fspor.2024.1429789/full
- PMC narrative review, rest-interval technology and temporal fidelity (2026) —
  https://pmc.ncbi.nlm.nih.gov/articles/PMC13606910
- "Methods for Regulating and Monitoring Resistance Training" (Sports Medicine) —
  https://pmc.ncbi.nlm.nih.gov/articles/PMC7706636/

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

### Korean and Vietnamese sources

- HAID Glossary, "Deload week" (Korean glossary) —
  https://haid.app/ko/glossary/deload
- Fight Pain, "Deload week evidence" (Korean) —
  https://fightpain.co.kr/strength/deload-week-evidence
- Workout in Gym, "Deload week vs complete rest week" (Korean) —
  https://workoutingym.com/ko/articles/deload-vs-rest-week-recovery-strategy
- SteelFit, "Deload week: why deliberately taking it easier makes you stronger"
  (Korean) — https://smthspecial.com/posts/deload-week-guide
- GymiaFit, "Deload week" (Korean) —
  https://gymia.fit/ko/blog/deload-weeks-explained
- Fit QPX, "When and how to deload" (Korean) —
  https://fit.qpx.kr/knowledge/deload-when-and-how
- Namu Wiki, "Weight training" (deloading usage; Korean) —
  https://namu.wiki/w/%EC%9B%A8%EC%9D%B4%ED%8A%B8%20%ED%8A%B8%EB%A0%88%EC%9D%B4%EB%8B%9D
- Kim Phu, "What is deload? The reduced-load week" (Vietnamese) —
  https://www.kimphu.com.vn/blogs/deload-la-gi
- GymLab, "What is deload" (Vietnamese) — https://gymlab.vn/deload-la-gi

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
