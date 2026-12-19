# Features

FreeLift is a local, offline strength training log for Android. Every feature is free. There are no accounts, ads, or paid tiers.

## Programs

- 5 built-in programs: Base 5×5, Base 5×5 Plus, Beginner Linear 5×5, Upper Lower 4-Day, and Push Pull Legs 3-Day.
- Base 5×5 is the default. It alternates workout A and B three times a week.
- Custom programs: write a program as text in the editor, or convert a text program script into a program.
- The text format supports days with `##`, exercises as `name / sets x reps / weight`, optional increments and rest times, bodyweight (`bw`) and timed exercises (for example `3x30s`), built-in exercises by stable ID (`squat`, `bench`, `row`, `ohp`, `deadlift`) or by name in any app language, custom exercises, and language-tagged names in `[ko] ... | [en] ... | [vi] ...` form.
- You can copy and edit a built-in program. Switching programs is blocked while a workout has recorded sets.

## Workout logging

- The Workout tab shows the current program, next workout day, and exercises with sets, reps, and target weight.
- Mark a set done with the round button. Each set is saved immediately.
- Mark a set as failed. Consecutive failures repeat the same weight and can trigger a 10% deload.
- When a workout succeeds, the weight for the next session goes up automatically.
- Bodyweight exercises track reps and timed exercises track seconds. Each success adds reps or seconds to the target as the program defines.
- Cancel a workout started by mistake. Unfinished sets are recorded as failed when you finish early.
- The workout summary shows increases, failures, deloads, the next workout, and any new badges.
- The 12-week starter block tracks 36 workouts, the current week, remaining workouts, and an optional goal if every session succeeds.

## Rest timer

- Starts after each set and after each warm-up set.
- Shows the remaining time in a bar at the bottom of the workout screen.
- Add or subtract 15 seconds, or skip the rest.
- A failed set gets extra rest.
- Runs on a local vibration when it finishes.

## Warm-ups and calculators

- Warm-up rows appear before working sets for each exercise when warm-up display is on in Settings.
- Warm-up calculator and plate calculator are available during a workout.
- The plate calculator shows plates per side and reports weight that cannot be loaded with the selected plates.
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
- Big 3 total (squat, bench press, and deadlift).
- Weekly report with sessions, volume, and comparison with last week.
- Attendance calendar with workout, scheduled, today, and in-progress markers.
- Weekly streak, total workouts, total volume, badges, and goal weights.
- Export your history as JSON.

## Onboarding

- Welcome screen with a language choice.
- Starting weight suggestions based on body weight, age, sex, experience, and optional recent 10-rep weights.
- You can skip onboarding and start with default weights.
- Your profile and starting weights stay on the device.

## Backup and import

- Export and import FreeLift JSON backups from Settings.
- Import workout history in CSV or JSON format exported from other apps. The app detects the format automatically and skips duplicate sessions.
- Older saved data and backups are cleaned of an old third-party app name on load or import.
- Restore a backup or import history only when you choose a file.

## Languages

- Korean, English, and Vietnamese language packs. Adding another JSON pack adds a language without code changes.
- Change the language in Settings or on the welcome screen. When the phone language is not supported, English is used.
- Searchable language picker with native language names and **Follow system language**.
- All user-facing text lives in JSON files under [`language-pack/`](../language-pack/). See [languages.md](languages.md).

## Not included

- No account, cloud sync, social feed, ads, analytics, or developer server.
- No internet permission.
- No Health Connect integration.
- FreeLift is not a medical device. Talk to a doctor before you start a program if you have pain or a health condition.
