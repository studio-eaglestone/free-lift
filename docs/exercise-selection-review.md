# Exercise Selection Review: FreeLift and Other Apps on a Real Phone

Status: **Partially implemented** (steps 1, 2, and 3 implemented)

Status date: 2026-12-21

This note compares how FreeLift lets a user choose, read, and change exercises
with the strength-training apps that are installed on the author's phone. It
records what was seen on the device, what FreeLift did before this study, and
which improvements are worth making next.

## Implemented on 2026-12-21

Steps 1 to 3 below are in the app:

- The built-in library has 28 exercises: the five main lifts and the 23
  accessory lifts already used by the built-in templates. `Exercises.all` stays
  the five main lifts for onboarding, the starter cycle, and Big 3 stats;
  `Exercises.library` is the full list used by the exercise catalog and swap.
- Every library exercise has a type (weight, bodyweight reps, or timed), an
  equipment code, and a main muscle code. Names, aliases, equipment labels, and
  muscle labels live in the language packs (en, ko, vi).
- All localized built-in templates now use the stable exercise IDs. One
  exercise resolves to the same ID in every language, so history stays together.
- The Swap dialog takes a search query and shows one line per exercise with its
  equipment and main muscle (for example `Barbell · Chest`). The custom-name
  field stays below the list.
- Saved data moves old custom-slug IDs (`custom-plank`, `custom-dumbbell-row`,
  and the other 21) to the new library IDs when the app loads data, so history,
  weights, goals, increments, cycle weights, and active sets stay attached.

Steps 4 to 6 (saved custom exercises, an exercise info panel, and pictures) are
not implemented. The sections below keep the original study and design text;
the "What FreeLift does today" section describes the state before the
implementation.

## Open-source exercise images and icons

The web check on 2026-12-21 found these candidates. FreeLift uses the PolyForm
Strict License, which is not an open-source license, so a source with a simple
permissive or public-domain dedication fits best.

| Source | License | Coverage and format | Fit for FreeLift |
| --- | --- | --- | --- |
| [Open Exercise Illustrations](https://github.com/MarvinNazari/exercise-images) | CC0 1.0 per the repository | 415 exercises, start and end WebP images, JSON/CSV metadata | Best candidate. No attribution or share-alike duty. Check the license file and provenance in the current commit before bundling. |
| [Everkinetic data](https://github.com/everkinetic/data) | CC BY-SA 4.0 | Exercise data and PNG illustrations, including bench press | Good coverage, but credit is required and adapted images must stay under CC BY-SA 4.0. Keep credits in `THIRD_PARTY_NOTICES.md` and the license link in the app. |
| [workout-guide](https://github.com/bryllim/workout-guide) | CC BY-SA 4.0 artwork (Everkinetic derived) | 302 exercises, 906 SVG frames | Same share-alike duty as Everkinetic. SVG is small, but the license text and credits must travel with the files. |
| [Wikimedia Commons weight-training diagrams](https://commons.wikimedia.org/wiki/Category:Weight_training_diagrams) | Per file (CC BY, CC BY-SA, public domain) | About 930 files, SVG and raster | Use only for gaps, with a per-file credit and license record. |
| [wger exercise API](https://wger.de/api/v2/exerciseimage) | Per image entry | Exercise images with author and license fields | Check each image's license; do not assume all are CC BY-SA. |
| [exercises-dataset](https://github.com/hasaneyldrm/exercises-dataset) | Code MIT; images are Gym visual property | 1,324 GIFs and thumbnails | Not suitable: the MIT license does not cover the images. |

Recommendation: start with a small set of CC0 illustrations for the 28 library
exercises if the Open Exercise Illustrations repository checks pass. If that set
does not fit, use Everkinetic or workout-guide with a credit line, license link,
and a per-image record. Do not copy illustrations from Liftosaur or the 5x5 app:
Liftosaur documents that its exercise illustrations are purchased GymVisual
assets. A picture must always appear next to the exercise name; the 5x5 app
tiles show that a picture alone does not tell a beginner which lift it is.

## Decisions at a glance

| Area | Recommendation | Priority |
| --- | --- | --- |
| Built-in exercise list | Expand the built-in catalog from 5 lifts to every exercise already used by the 7 built-in program templates (28 exercises in total). Give each one a stable ID and localized names in en, ko, and vi. | High |
| Swap dialog | Add a search field and show one short line per exercise: equipment and main muscle or exercise type. Keep the custom-name field as the fallback. | High |
| Exercise metadata | Store `type` (weight, reps, time), `equipment`, and `primaryMuscle` for built-in exercises. Use it for search, grouping, and later filters. Do not copy another app's muscle and synergist database. | Medium |
| Custom exercises | Let a custom name be saved with its type, sets × reps, rest, and increment once, and reuse it in other programs or days. | Medium |
| Exercise info | Show a short "how to do it" and "muscles worked" panel for built-in exercises when the user taps an exercise row or an entry in the swap list. | Medium |
| Exercise pictures | Add simple, self-made exercise icons or muscle-group marks. Do not use photographs or copied illustrations. | Low |
| Free swap | Keep exercise swap free. One studied 5×5 app puts swap behind a paid plan; this is a clear free advantage. | Keep |
| Swap mid-workout | Do not add swapping during an active workout. Keep the current rule and the Programs tab entry. | Keep |

## What FreeLift does today

### Built-in exercises

`Exercises.all` in `core/Program.kt` contains only five exercises: Squat, Bench
Press, Barbell Row, Overhead Press, and Deadlift. Each has a stable ID, a
localized name key `exercise.<id>` in the language packs, and default sets and
reps.

The seven built-in program templates use many more exercises than those five:

- Base 5×5: the five main lifts only.
- Base 5×5 Plus: Sit-Up, Dip, Plank, Incline Bench Press, Pull-Up, Dumbbell
  Bench Press, Dumbbell Row, Skullcrusher, Barbell Curl, Calf Raise, Pallof
  Press.
- Beginner Linear 5×5: Power Clean.
- Madcow 5×5: the five main lifts only.
- Advanced 5×5 Cycle 5/3/1: the five main lifts only.
- Push Pull Legs 3-Day: Dumbbell Shoulder Press, Incline Dumbbell Press,
  Lateral Raise, Triceps Pushdown, Lat Pulldown, Face Pull, Dumbbell Curl,
  Romanian Deadlift, Leg Press, Leg Curl, Calf Raise, Plank.
- Upper Lower 4-Day: Lat Pulldown, Barbell Curl, Triceps Pushdown, Leg Press,
  Leg Curl, Calf Raise, Incline Dumbbell Press, Dumbbell Row, Dumbbell Shoulder
  Press, Lateral Raise, Dumbbell Curl, Romanian Deadlift, Leg Extension.

Those extra names exist only as text inside the templates. They have no stable
ID, no localized name key, no alias, and no metadata. They also differ in
careless ways between templates (for example `Plank` appears in two lists with
different sets and reps). `ExerciseCatalog` recognizes only the five built-in
IDs and their names in language packs, so the other template names are treated
as plain custom text.

### Swap an exercise

The active program has **Swap** on each exercise row (`ProgramsScreen.kt`,
`SwapExerciseDialog`). The dialog contains:

1. A list of "built-in exercises": only the four other lifts among Squat, Bench
   Press, Barbell Row, Overhead Press, and Deadlift, minus any lift already in
   the same day.
2. A single text field to type any other exercise name.
3. A confirm button. Sets, reps, weight, and the rest of the row stay the same.

The dialog has no search, no grouping, no descriptions, no pictures, and no
exercise details. A replacement typed as text becomes a custom exercise ID
(slug of the name) the first time it is saved. On a built-in program, a swap
saves a copy in My programs and makes it active (`FreeLiftViewModel.
swapActiveExercise`). The swap is disabled while a workout has recorded sets.

### Programs and the exercise name

The editor and templates use a line format:

```text
exercise name / sets x reps / weight / increment (optional) / rest (optional) / load percent (optional)
```

Built-in lifts can use their fixed ID (`squat`, `bench`, `row`, `ohp`,
`deadlift`) or their name in the current language. Any other name is accepted as
text. Bodyweight (`bw`) and timed (`3x30s`) exercises are recognized from the
line, not from an exercise record. As a result, the app knows a name and a
prescription, but not what the exercise is or which equipment it needs.

History and graphs also use exercise IDs or display names. A custom name typed
in two different programs is the same exercise only when the slug matches
exactly.

## What was seen on the phone

The phone is a Samsung SM-S901E (Galaxy S22, 1080×2340) connected over ADB.
Installed apps that relate to strength training were opened and inspected by
screen captures. No account data was changed, except that Liftosaur opened an
in-progress workout while its exercise sheet was studied.

### Liftosaur (`com.liftosaur.www.twa`)

Opened from the launcher with existing data. The Home tab showed **Next
workout** (`Workout B`, `Starting Strength Phase 2`) and past workouts. Each
exercise row showed a small exercise illustration on a white tile, the exercise
name with equipment (`Squat, Barbell`), and the prescription (`5 × 5 × 70kg`).
A trophy marked a past record.

From the active workout, the **+** control opened an **Add Exercises** bottom
sheet. Seen in the sheet:

- Two tabs: **Ad-hoc Exercise** and **From Program**.
- A **Search by name** field and a filter button.
- The list is sorted by **Name, A to Z** by default.
- Two sections: **Custom Exercises** with a **Create** action, and **Built-in
  Exercises**.
- Each row shows a thumbnail, a favorite star, the name with equipment
  (`Ab Wheel, Bodyweight`), `Type: Core` or `Type: Upper, Pull`, `Target:
  Hip Flexors` or `Lats`, and `Synergist:` muscles, plus a select circle.
- A **Filter and sort** screen offers **Sort by Name, A to Z** or **Similar
  Muscles** (disabled except for swap or edit), a **Show only available
  equipment** switch, and filters for **Equipment**, **Type**, and **Muscles**.
- During the workout, the top strip showed exercise thumbnails with set
  progress (`0/5`, `0/1`) and a **+** button. The current exercise card showed
  `Squat, Barbell`, `Equipment: Barbell`, a link `See plates for each side`,
  warm-up rows with weights, the day's target row, and `Last: 5 × 20kg · 19
  Dec`.

### 5x5 Strength Training (`com.sarasoft.es.fivebyfive`)

Opened from the launcher with existing data. The home screen showed:

- A red **Workout A** card with the exercise names in one line (`Squat, Bench
  Press, Barbell Row`) and **START WORKOUT**.
- A **Workout B** button and a large **swap** button with two crossed arrows.
- A week strip with one completed day marked `B` and today outlined.
- Five exercise tiles, each with an illustration and the current weight
  (`62.5`, `57.5`, `42.5`, `75.0`, `47.5`). The tiles do not print the exercise
  names.
- A bottom bar with Home, charts, history, body, equipment, and settings.

Tapping the swap button showed a red error message: `This is a pro feature,
please upgrade to access it`. Swap is a paid feature in this app.

### StrongLifts (`com.stronglifts.app`)

Launching the app always opened a **GoPro** screen ("We want you to try
StrongLifts for free", **Continue**, and a plan list with monthly, yearly, and
5-year prices in NZD). The back button did not reveal an exercise list. The
exercise picker could not be studied on this phone without choosing a plan, so
this document does not describe StrongLifts exercise selection.

### Samsung Health and Google Fit

These apps opened in their first-run setup screens on this phone. They were not
set up, so their exercise lists were not studied. They are general activity
trackers, not barbell program loggers, and are lower value for this comparison.

### Limit of this study

One phone, one user profile, and a short session on each app. Only the screens
listed above were seen. Paid or account-gated screens were not entered. This is a
product comparison, not a claim that any layout improves training results.

## Comparison

| Need | FreeLift | Liftosaur | 5x5 Strength Training | StrongLifts |
| --- | --- | --- | --- | --- |
| Exercise choices on the phone | 5 main lifts as real exercises; 23 more names exist only inside template text | Large built-in library with muscle and equipment data | Fixed 5 lifts in two workouts; swap is paid | Could not inspect (paywall) |
| Search an exercise by name | No | Yes | No (not seen) | Unknown |
| Filter or sort exercises | No | Yes: equipment, type, muscles; similar-muscle sort for swap | No (not seen) | Unknown |
| Exercise descriptions | Name only | Thumbnail, equipment, type, target, synergists | Illustration and weight only | Unknown |
| Custom exercise reuse | A typed name becomes a new exercise in that program | Custom Exercises section with Create, reusable selection | Not seen | Unknown |
| Swap an exercise | Free, on the Programs tab, while no workout is active | Free, with search, filters, and similar-muscle sort | Paid plan only | Unknown |
| Exercise picture | None | Small illustration on each row and during workout | Illustration tiles; no names on the tiles | Unknown |
| Name clarity | Localized names for the 5 main lifts; custom names as typed | Name plus equipment; English names | English names on the workout card, pictures on tiles | Unknown |
| History tied to the exercise | Yes, by ID or text name | Yes, with per-exercise history | Yes (seen weights per lift) | Unknown |

Lessons from the comparison:

- **Search matters once the list grows.** Liftosaur puts search and filters
  directly in the exercise sheet. FreeLift only has five real choices today, so
  a search field would be overkill now. With a larger catalog, it becomes
  necessary.
- **A picture alone is not a name.** The 5x5 app's home tiles show only an
  illustration and a number. A first-time user cannot tell which tile is which
  lift. Any icon FreeLift adds must sit next to a readable name.
- **Metadata makes swapping useful.** Liftosaur can sort by similar muscles and
  filter by equipment because every exercise knows its type, muscles, and
  equipment. FreeLift cannot suggest "another leg exercise" because it stores no
  such data.
- **Free swap is a differentiator.** A 5x5 app asks for a paid plan to swap.
  FreeLift should keep swap free and make it simpler, not gate it.
- **Custom names are a valid fallback.** The template text format and the custom
  name field already cover any exercise. The gap is that the app forgets the
  details of those exercises.

## Recommended improvements

These are ordered so that each step is useful on its own. The first two make the
biggest change for the least new UI. All user-facing text belongs in
`language-pack/<locale>/<locale>.json` with the same keys in en, ko, and vi;
this English document does not set localized copy.

### 1. Expand the built-in exercise catalog (high)

Add the exercises already used by the built-in templates to `Exercises.all` (or
a catalog table beside it) with stable IDs, for example `sit-up`, `dip`,
`plank`, `incline-bench`, `pull-up`, `db-bench`, `db-row`, `skullcrusher`,
`barbell-curl`, `calf-raise`, `pallof-press`, `power-clean`, `db-shoulder-press`,
`incline-db-press`, `lateral-raise`, `triceps-pushdown`, `lat-pulldown`,
`face-pull`, `db-curl`, `romanian-deadlift`, `leg-press`, `leg-curl`,
`leg-extension`.

For each exercise store:

- `id`: stable slug.
- `nameKey`: `exercise.<id>` with en, ko, and vi names, plus aliases already
  supported by language packs.
- `type`: weight × reps, bodyweight reps, or timed.
- optional default increment and rest that match the template line.
- `equipment` and `primaryMuscle` (see step 3).

Update the templates to use those IDs or names so the same exercise in different
programs resolves to one ID. This fixes small inconsistencies, keeps history
together, and lets the swap list offer all of them.

### 2. Make the swap dialog searchable and informative (high)

Keep the same dialog on the Programs tab. Add:

- A search field at the top (name match, case-insensitive, localized name).
- One compact line per exercise under the name, for example
  `Barbell · Chest` or `Bodyweight · Core`. Use the same metadata as step 3.
- Group the list by type when it is short: main lifts, then other exercises.
  If grouping makes the list long, use a single list with the main lifts first.
- Keep the custom-name field below the list as it is now.

Do not add pictures to the dialog in this step. Do not add multi-step filters.
Search and one line of context fit the current simple dialog and match the
"one exercise, one tap" pattern.

Copy to change in all three language packs:

- `programs.swap_description` should say that sets and reps stay the same and
  that the user can search or type a name.
- Add one search placeholder key, for example `programs.swap_search`.
- If grouping is used, add two short section labels. Reuse the existing
  `swap_builtin_section` and `swap_custom_section` where they fit.

### 3. Add basic exercise metadata (medium)

For each built-in exercise add:

- `equipment`: barbell, dumbbell, machine, cable, bodyweight, or other.
- `primaryMuscle`: one simple group such as legs, chest, back, shoulders, arms,
  or core.

Keep it to one value per field. Liftosaur stores a long target and synergist
list; FreeLift does not need that depth for a 5×5 logger. This metadata supports:

- the one-line summary in the swap dialog;
- a later "similar exercise" sort or filter;
- a later "show only exercises I can do" filter based on the plate equipment
  settings already in the app.

Do not show raw enum names. Use localized labels from the language packs.

### 4. Save custom exercises as reusable records (medium)

Today a typed custom exercise exists only as a line in a program. Add an
optional **Save exercise** step to the custom-name path in the swap dialog and
the editor:

- Name, type (weight/reps, bodyweight reps, or timed), default sets × reps, rest,
  and increment.
- Saved custom exercises appear in the swap list under a **My exercises**
  section and can be chosen in other programs and days.
- They are stored in app data, included in JSON backup, and shown with their
  name in the current language of the user who created them (custom names are
  not translated).

Keep it optional: typing a name and confirming must still work in one step.

### 5. Show a short exercise info panel (medium)

When the user taps an exercise row in Programs or a swap option, open a small
bottom sheet with:

- the exercise name, equipment, and primary muscle;
- one or two short form cues, for example "Feet shoulder-width, chest up, sit
  down between your hips";
- the user's current working weight and last result for that exercise;
- an **Add to this day** or **Swap** action when opened from a program.

Form cues must be written in en, ko, and vi and reviewed by a native speaker.
Keep each cue to one short sentence. Do not copy text, images, or databases from
other apps.

### 6. Exercise pictures (low)

A small, consistent icon or muscle-group mark next to the exercise name can help
a beginner recognize an exercise faster. The phone study shows that a picture
without a name confuses users (5x5 Strength Training tiles). Any picture must
always appear with the name. Use original, simple artwork owned by the project;
do not copy screenshots or illustrations from the studied apps.

Do not start this before steps 1 and 2. It adds binary assets and localization
risk for a smaller gain than search and clear names.

## What not to copy

- Paid swap. Keep swap free.
- Picture-only exercise tiles. Always show the name.
- A large muscle and synergist taxonomy. One primary muscle and one equipment
  value are enough for this app.
- A filter screen with four controls before the first exercise is chosen. Only
  add filters when the catalog is large enough to need them.

## Open questions

- Should the built-in templates be updated to stable IDs in the same change as
  step 1? Yes, if existing custom copies keep loading; test with old backups and
  language packs.
- Should custom exercise names appear in search in every program, or only in
  programs that use them? Start with every program, minus exercises already in
  the current day.
- Which form cues can be written in-house without copying another source? Write
  only basic setup and range-of-motion cues first; keep each to one sentence.
- Does the swap dialog become too tall with 28 exercises? Measure on a
  360×800 dp phone; a search field at the top keeps the first screen short.
