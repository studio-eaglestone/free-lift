# History Editing and Deletion UX

Status: **Implemented** (phase 1: edit and delete; date/time and exercise edits deferred).

Status date: 2026-12-20

## Goal

Let the user edit or delete a past workout from History without cluttering the session list or
silently changing current training weights. The main use cases are a wrong weight or set count, a
wrong failure mark, an accidental workout, or a bad imported session.

## UX principles

- Keep history cards clean. Do not put edit or delete buttons on every card.
- Use the session detail dialog as the single hub for edit and delete. The recent list and the
  calendar day list both open the same dialog.
- Edits need an explicit Save and a discard path.
- Deletion needs a confirmation that states what changes, plus an Undo snackbar.
- Explain which derived data changes and which does not.

## Session detail

- Header: workout name and date, as today.
- Body: volume, duration, and exercise entries, as today.
- Footer actions inside the dialog: **Delete** (error color) and **Edit**, with **Close**.
- Delete opens a confirmation dialog: "Delete this workout? Graphs, records, streak, and the
  12-week block count update. Current working weights and the next workout order stay the same."
- After deletion, show an Undo snackbar for a few seconds. Undo puts the session back.

## Edit workout screen

- Full-screen dialog or sheet titled **Edit workout**, with the workout date under the title.
- Each exercise entry shows:
  - Weight stepper for weighted exercises, using the exercise increment.
  - Target reps or target seconds stepper.
  - Completed sets stepper from 0 to the recorded target sets.
  - Failed toggle.
- No rest timer, no warm-up set tracking, and no automatic progression in edit mode.
- Save is enabled only when something changed. Cancel or Back asks before discarding changes.
- After Save: close the edit screen, keep the detail dialog updated, and show a short confirmation.
- The workout date, time, day title, and exercises themselves are not editable in the first
  version.

## Data rules

- Editing changes only the stored session entries. Weight is clamped to 0 or more for weighted
  exercises, reps/seconds to at least 1, and completed sets to 0 through target sets.
- Current working weights, consecutive failure counts, deload state, and `nextDayIndex` are not
  recomputed. History editing is a record correction, not a progression replay.
- Deleting a workout removes it from history. If the deleted session was today, the workout
  reminder may fire again because today is no longer marked as trained.
- Derived history data updates automatically: volume, graphs, Big 3 total and best Big 3
  record, weekly report, calendar, streak, 12-week starter block progress, badges, and history search.
- `seenAchievements` is not changed, so a badge that is earned again does not celebrate twice.

## Later phases

- Change the workout date and start/end time.
- Add or remove exercises in a past session.
- Multi-select bulk delete.
- Recalculate current weights from edited history.
