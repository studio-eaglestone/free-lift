# Features

FreeLift is a local-first strength training log for Android. Every feature is free. There are no accounts, ads, or paid tiers. The app works offline and contacts GitHub only when you ask it to search for or download a language pack.

## Programs

- 3 built-in roadmap programs: Base 5×5, Madcow 5×5, and Advanced 5×5 Cycle 5/3/1. Split and duplicate starter programs were removed; users can still create their own program in the editor.
- Base 5×5 is the default. It alternates workout A and B three times a week.
- Madcow 5×5 is the Intermediate roadmap program: three days a week with heavy Monday, light Wednesday (squat at 72.5% in 4×5), and medium Friday. A successful week adds about 2.5% to each lift's top-set weight on its last training day of the week; a missed lift holds the same weight and drops 10% after 3 failures in a row.
- Advanced 5×5 Cycle 5/3/1 is the Advanced roadmap program: a four-week, 16-workout cycle of 85%, 90%, 95%, and 60% deload weights for squat, bench press, deadlift, and overhead press (weeks of 3×5, 3×3, 3×1, and a 3×5 deload). Each lift's weight goes up after its last week of the cycle (5 kg lower lifts, 2.5 kg upper lifts).
- The Programs tab shows the active program at a glance: name, day count and next day, and day cards with each exercise, sets × reps, and current weight. The browse and create actions stay below the program.
- Swap an exercise directly in the active program with **Swap** on its row. Search 28 built-in exercises (the five main lifts plus the accessory lifts used by the built-in programs). Each choice shows one line with its equipment and main muscle, for example `Barbell · Chest`. Enter a custom exercise name below the list when the exercise is not built in. In a built-in program the change is saved as a copy in My programs and becomes active; in a custom program it edits the program in place. History and the weights of other exercises stay. Swap is disabled while a workout is active.
- A user copy keeps the built-in program it came from, so a copy of a roadmap program stays on the 5×5 roadmap and Base 5×5 copies keep the starter cycle card.
- Program detail has **Copy text** and **Copy portable**; the editor has **Copy** and **Paste**, and the program list has **Add from clipboard**. Portable copy writes built-in exercise IDs so the text works in every language. Pasted text is normalized and limited to 32 KiB and 400 lines.
- Custom programs: write a program as text in the editor, or convert a text program script into a program.
- Edit the active program from any main tab with the top-bar **Edit** action. It opens the editor for the current program; a built-in program opens as a new copy. The top-bar action is hidden on the Programs tab, which has its own edit actions.
- The text format supports days with `##`, exercises as `name / sets x reps / weight`, optional increments, rest times, and a day load percent (for example `72.5%`), bodyweight (`bw`), and timed exercises (for example `3x30s`). Built-in exercises (the five main lifts and the accessory lifts used by the built-in templates) use a stable ID or their name in the current language. Built-in templates use the stable IDs, so one exercise keeps its history in every language. The editor help and template comments show one language only; older custom programs with language tags still load.
- You can copy and edit a built-in program. Switching programs keeps the next workout day instead of resetting to day A. Switching programs is blocked while a workout has recorded sets.
- Change each weighted exercise's progression increment directly from the current program page. The override is saved in workout data, included in backups, and reset by Reset app data.

## Workout logging

- The Workout tab starts with a week strip whose header shows the weekly goal and days left, one guide card with the strength level, next-level progress and roadmap stage, then the next workout with today's weights and a `Last:` line from the latest normal session.
- Start workout, Complete set, and Finish workout share one docked action area at the bottom. A muted Finish early action stays at the end of the list while sets remain.
- During a workout the header shows the day and completed working sets. Only the current exercise shows warm-up rows before its first working set, the `Last:` line, an optional goal line, and the plate calculator button. Set circles show the count inside (target before the set, actual after it), not the set number, and have 48 dp touch targets and TalkBack labels.
- Mark a set done with a set circle or the docked button. The current exercise card has a − / + stepper for the next set's reps (5-second steps for timed exercises), with a below/above-target hint. The docked button shows the count it saves, such as **Complete set · 7 reps**.
- Tap a completed set circle to correct its recorded reps later with the stepper dialog. Lowering any set below target marks the exercise as failed.
- After all planned sets of an exercise are done, **+ Add set** appears on that exercise card. An extra set is optional, does not change progression, and is stored with the other recorded sets. While an added set is not completed, **Remove extra set** removes it before you finish. A completed extra set can be deleted with **Delete** in its edit dialog. Planned sets cannot be removed.
- Mark a set as failed. The default rule repeats the weight and lowers it by 10% after three consecutive failures. Advanced 5×5 Cycle 5/3/1 has its own four-week deload week. Training rules are not strength levels.

## Guidance and strength level

- A strength level (Beginner, Intermediate, Advanced) is estimated from the four main lifts (squat, bench press, deadlift, overhead press) relative to bodyweight, adjusted for age and sex. It is separate from the roadmap training stage.
- Before the first recorded set, the level uses starting weights and is marked as an estimate. After that, each lift uses the best successful recorded set and the estimated 1RM.
- The Workout tab's guide card shows the level, progress to the next level, per-lift kilograms remaining, and the current roadmap stage with its block progress. The History tab's level card shows the same breakdown with badges, sessions and this week's count; the full details dialog explains the standard, limits and safety note.
- Progress never goes down. The highest achieved level is kept. Changing age, sex or bodyweight in Settings changes the comparison only.
- The per-lift level detail shows intensity as a percent of the estimated 1RM and the best set.
- Split and duplicate starter programs were removed from the built-in list; custom programs created in the editor still work and keep the level guidance.
- When a workout succeeds, the weight for the next session goes up automatically.
- Bodyweight exercises track reps and timed exercises track seconds. Each success adds reps or seconds to the target as the program defines.
- Cancel a workout started by mistake. Unfinished planned sets count as incomplete (failure for progression) when you finish early, and the finish confirmation states whether the weight repeats or still increases under the selected failure rule.
- The workout summary shows duration and total volume (or the set count when volume is 0), per-exercise outcomes (Met plan, Above plan, Missed target, Incomplete, Marked failed), planned vs actual reps or sets, deloads, the next workout, and any new badges. Extra reps or sets add an **Above plan** card with the exact bonus reps or seconds and bonus volume. A short paper-confetti celebration and a CC0 cheer sound play when it opens only if every planned set succeeded and the celebration switch is on (confetti also needs system animations enabled). Above-plan sessions get a longer, larger burst with sparkles and side bursts, with the same single cheer sound.
- The 12-week starter block tracks 36 workouts, the current week, remaining workouts, and an optional goal if every session succeeds. It is hidden on the Workout tab while planned deload weeks are on, because the deload strip then tracks the current cycle.
- Optional planned deload weeks: set them up in the Programs tab. After 4–8 training weeks (default 8), take 1–2 deload weeks (default 1) at 90% weight with fewer sets (3 instead of 5). The training and deload periods also accept custom values (1–24 and 1–8 weeks). Progress is frozen during deload and normal weights return afterward. Deload weeks are training weeks, not rest weeks, and can be started early with confirmation. The Programs tab card shows the time until the deload week, cycle progress, the last workout's target weights, and the cycle start date (changeable with a date picker dialog that recounts training sessions from that day). It also has an **Increase weight next cycle** switch with a **Cycle increase** amount that adds weight to all weighted exercises when the next cycle starts. On the Workout tab, the compact deload strip has countdown and progress with expandable details; the underlined Deload word is a link that opens a short plain-language explanation dialog. During a deload workout a short banner shows the completed count, reduced load, and reduced set count without blocking the workout.

## Roadmap and glossary

- The **5×5 roadmap** has three stages based on how often weight goes up: Beginner 5×5 (every workout), Intermediate 5×5 (Madcow 5×5, weekly), and Advanced 5×5 Cycle (5/3/1-style, every cycle). Stages are not derived from the training style.
- The active stage is stored in app data and backups (`roadmapStage`, `highestStage`). New users start on Beginner 5×5. Changing training style does not change the stage.
- A one-line roadmap row appears on the Workout tab (before a workout) and on the Programs tab when the active program belongs to the roadmap: Base 5×5, Madcow 5×5, or a user copy of one. It shows only the current stage and **Roadmap ›**; the goal, next step, and stage list are in the roadmap dialog.
- **Roadmap ›** opens a full-screen, scrollable roadmap with all three stages. Intermediate and Advanced have **Start this stage**.
- After 3 sessions at the same weight for a weighted exercise, with at least one failure, the roadmap row shows a stall hint for that exercise. Tapping it opens the stage-change dialog.
- A stage change asks for confirmation, states what changes and what stays, activates the stage program and rules, and keeps history, current weights, goals, increments, custom programs, schedule, and equipment. **Undo** in the roadmap row restores the previous program, style settings, and stage. Stage changes are blocked while a workout has recorded sets or failures. Backups include `customProgramOrigins` for user copies.
- Keywords in roadmap and style help text are clickable terms. Tapping one opens a plain-language definition dialog.

## Rest timer

- Starts after every working set except the last working set of the workout, and after each warm-up set.
- The rest panel replaces the docked action area and names the next set, warm-up, or exercise with its target.
- Add or subtract 15 seconds, or skip the rest. Completing the final working set stops any running rest.
- A failed set gets extra rest.
- Plays a CC0 boxing-bell sound and vibrates when it finishes. The sound can be turned off in Settings; vibration stays on.

## Warm-ups and calculators

- Warm-up rows appear only on the current exercise card before its first working set while a workout is active when warm-up display is on in Settings. The Settings toggle includes its source note.
- Warm-up sets use working-weight percentages: empty bar × 5, 50% × 3, 75% × 1 (deadlift 70% × 2). The bar weight comes from the saved **My equipment** setting for the current unit, and the same bar is the lowest working weight in the workout. This is a simplified mix of ExRx.net and Starting Strength/StrongLifts practice, not an official standard. See [warmup-review.md](warmup-review.md).
- Warm-up calculator and plate calculator are available for the current exercise during a workout.
- The plate calculator opens as a bottom sheet with the exact or closest load, a per-side plate diagram and text list, an editable target weight, a bar weight change action, and a link to **My equipment**. It uses the saved bar weight and plate counts for the current unit (kg or lb), never suggests plates the user does not own, and never changes the workout weight.
- **My equipment** is available from the calculator and from Settings › Plate calculator. It stores one bar weight, plate sizes, and pairs per side separately for kg and lb. Any plate size can be removed, including standard sizes, and added again later; **Reset to typical gym** restores the default bar weight and plate list. Equipment settings are saved on the device and included in JSON backups.
- Switch between kg and lb in Settings. The change applies to weights, increments, and calculators.

## Schedule and reminders

- Choose weekdays or an interval (days between workouts).
- The app shows the next workout date and updates it when you finish a workout.
- Optional local workout reminder at a chosen time on workout days.
- The reminder is skipped if you already trained or started a workout that day.
- The reminder is restored after the device restarts.
- Android 13 and newer need notification permission for reminders.

## History and progress

- Workout list shows the latest 20 sessions first and loads older sessions while you scroll, with search by exercise or date and a detail view for each session.
- Growth graph for each exercise: weight, e1RM, volume, total reps, and total time.
- Graph ranges: 4 weeks, 6 months, 1 year, and all time. Long ranges are grouped when needed.
- Big 3 total (squat, bench press, and deadlift), plus the best Big 3 total with the first date it was reached.
- Weekly report with sessions, volume, and comparison with last week.
- Attendance calendar with workout, rest day, scheduled, today, and in-progress markers. Recovery-week workout days use a separate color and are grouped together per week, with the recovery count in the month summary.
- Weekly streak, total workouts, total volume, badges, and goal weights. Badges also cover the first reactive deload, the first planned deload workout, reaching Intermediate 5×5, and reaching Advanced 5×5 Cycle.
- Open a session from the list or calendar to edit its weights, targets, completed sets, or failure mark, or delete it with confirmation and an Undo snackbar. Editing does not change current working weights or the next workout order. Sessions with actual reps that differ from the target or with extra sets show the reps recorded per set, and volume uses the recorded reps.
- Export your history as JSON.

## Onboarding

- Welcome screen with a language choice.
- Starting weight suggestions based on body weight, age, sex, experience, and optional recent 10-rep weights.
- The result screen shows the Beginner 5×5 route with plain-language rules, clickable terms, and **See full roadmap**. Regular lifters also see a roadmap link on the experience step.
- You can skip onboarding and start with default weights.
- Your profile and starting weights stay on the device.

## Backup and import

- Export and import FreeLift JSON backups from Settings. Backups include workout history, custom programs, roadmap stage, language choice, weight unit, default rest time, warm-up display, workout feedback switches, planned deload settings, equipment profiles, failure rule, per-workout increase, next-cycle increase, cycle start weight mode, per-exercise increments, and workout reminder settings.
- Import workout history in CSV or JSON format exported from other apps. The app detects the format automatically and skips duplicate sessions.
- Older saved data and backups are cleaned of an old third-party app name on load or import.
- Restore a backup or import history only when you choose a file.

## Languages

- English and Korean are built in. Other languages, including Vietnamese, live in `language-pack/<locale>/<locale>.json` plus single-language built-in program templates in `language-pack/<locale>/workout-template/*.txt`, and are downloaded when you choose them. Adding a complete locale folder to `main` publishes a language without code changes or an app release.
- Change the language in Settings or on the welcome screen. When the phone language is not supported, English is used.
- Local-first searchable language picker with native language names, locale codes, statuses, last-checked date, and **Follow system language**. Search filters bundled, downloaded, and previously listed packs on the device.
- **Search online for more languages** asks for confirmation before connecting to GitHub. It checks connectivity first, warns when the connection is metered, shows a rate-limit reset time when needed, and keeps the previous list on failure.
- Download a listed language from the picker after confirming the total size and data use; the pack JSON and all built-in templates download together. Built-in programs switch to the new language automatically, and **Copy and edit** shows clean single-language template text with comments in that language. Custom programs are never changed by a language switch, download, update, or removal.
- Updates appear when the JSON SHA or any template SHA changes; structural changes or mixed-language templates in an update are rejected. Removing a downloaded pack asks for confirmation and deletes its templates too; removing the active pack returns to **Follow system language**. Bundled packs cannot be removed or replaced.
- Downloaded packs and templates are stored in `language_packs.db` (version 2) with size, SHA, and download time. They are cache, not user data, and are not included in backups. See [storage.md](storage.md).
- All user-facing text lives in JSON files under [`language-pack/`](../language-pack/). Built-in program names, descriptions, days, comments, and custom exercise names live in each locale's single-language template files. See [languages.md](languages.md) and [remote-language-packs-v2.md](remote-language-packs-v2.md).

## Not included

- No account, cloud sync, social feed, ads, analytics, background sync, or developer server.
- No network traffic unless you ask to search for or download a language pack. FreeLift connects only to GitHub and sends no workout or profile data.
- No Health Connect integration.
- FreeLift is not a medical device. Talk to a doctor before you start a program if you have pain or a health condition.
