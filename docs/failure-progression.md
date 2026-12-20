# Weight After a Failed Workout

Status: **Implemented**

Status date: 2026-12-20

## Request

The user asked: if this workout fails, should the next workout start with an increased weight or
not, and by how much? The user also wants to choose that amount.

"Shift" in the request is read as one workout (one turn of the A/B rotation), and "failure" as the
existing per-exercise failure mark: an exercise is failed when the user marks it failed or finishes
the workout before all sets are done.

## Behavior

- **−10% after 3 failures (default):** a failed exercise repeats the same weight, and three consecutive
  failures trigger a 10% deload (`failureDeloadEnabled = true`).
- **Repeat same weight:** a failed exercise repeats the same weight and never deloads automatically
  (`failureDeloadEnabled = false`).
- **Increase instead:** each failed weighted exercise starts its next workout at the current weight plus
  that exercise's workout increase (`failureIncreaseEnabled = true`). It does not add to the failure
  streak and never triggers the 10% deload.
- The workout increase is set by **Increase each workout** in the **Training style** card on the
  Programs tab (1–10 steps: each step is 2.5 kg or 5 lb), so the same value follows the selected
  weight unit.
- Successful exercises keep their normal per-exercise increment.
- Recovery weeks still freeze progress, so nothing changes during a planned recovery week.
- Bodyweight (reps) and timed exercises are not changed by this setting.
- The workout summary shows **Failed · increased** with the next weight when a failed
  exercise goes up.

## Settings

The failure rule is chosen in the **Training style** card on the Programs tab with the
three-way **When a set fails** selector. Settings no longer has a separate failure switch. The stored
fields are `failureIncreaseEnabled` (default `false`) and `failureDeloadEnabled` (default `true`).
The 10% deload and the planned recovery week are independent: each can be turned off without the
other. The amount is not set in the failure selector; it uses the same **Increase each workout** value
(`progressionSteps`, default `1`, range `1..10`). Older backups with `failureIncreaseSteps` are read
into `progressionSteps`, and older backups without `failureDeloadEnabled` default to `true`.

Settings are saved in `settings_prefs`, included in JSON backups, and cleared by Reset app data.

## Tests

- `WorkoutEngineTest` covers the failed increase and the skipped reactive deload over four
  consecutive failures.
- `BackupSettingsCodecTest` covers the settings round trip and clamping of invalid steps.
