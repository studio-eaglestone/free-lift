# Celebration Animation and Feedback Settings

Status: **Implemented** (custom Compose Canvas confetti with Met plan and Above plan tiers, no new dependency; short CC0 two-note chime from Kenney Interface Sounds `res/raw/celebration_chime.ogg`; vibration switch deferred).

Status date: 2026-12-20

## Goal

Add a short confetti/paper-confetti celebration when a workout finishes, with an on/off switch in
Settings. Put the celebration switch and the rest-timer sound switch in the same settings category
so the user can find and control workout feedback in one place.

The user asked for web research and brainstorming first. This document records the research, UX
proposal, technical options, and accessibility requirements.

## Settings category proposal

Add a new section under Settings called **Workout feedback**.

- Description: "Sounds and celebrations during and after a workout."
- Keep the existing **Default rest time** controls where they are, or move them into this section
  if the layout stays short. Minimal change: keep "Default rest time" in place and add a **Workout
  feedback** panel containing the switches below.
- Use two independent Material 3 switch rows. Toggling takes effect immediately; there is no Save
  button.
  1. **Rest timer sound**
     - Description: "Play the boxing-bell sound when a rest period ends."
     - Default: on (matches current behavior after the bell sound was added).
  2. **Workout celebration animation**
     - Description: "Show a short paper-confetti burst when a workout finishes."
     - Default: on, but always gated by the system animation setting.
  3. Optional later: **Completion vibration** as its own switch. Do not silently
     tie vibration to the sound switch. Default: on (matches current vibration).

Each row should be one accessible toggle target with at least a 48×48 dp touch area. TalkBack should
read the label, Switch role, state, and supporting text. Use divider/heading grouping, not nested
cards. This follows general Material 3 Switch and list-grouping guidance; there is no dedicated M3
"settings panel" component.

## Rest timer sound behavior

- Keep the existing vibration and the CC0 boxing-bell sound (`res/raw/rest_timer_bell.ogg`).
- Apply the new `restTimerSoundEnabled` switch before calling `RestNotifier.playFinished()`.
  Keep vibration independent.
- Respect the phone's media/alarm volume and mute state. Do not change global volume or bypass
  system mute. (Today the bell uses `USAGE_ALARM`; review whether to keep alarm usage or move to
  media/notification usage when implementing this settings panel, and document the choice.)

## Celebration animation behavior

- Trigger once after a workout is saved and the summary dialog appears.
- Use a finite burst: about 1–2 seconds, roughly 60–120 particles, paper-like rectangles in the app
  accent colors plus a few neutrals. No endless rain.
- Render as a non-blocking overlay behind/around the summary. Do not block buttons or steal focus.
- Always show the normal completion title and summary without animation. Confetti is decorative.
- Skip confetti and the chime when any set failed or was left incomplete (including an early
  finish), so a failed workout does not get a celebration.
- Skip confetti when any of these conditions is true:
  - the workout has a failed or incomplete set (`WorkoutInsights.hasFailure(session)`), or
  - the app setting `celebrationAnimationEnabled` is off, or
  - system animations are disabled (`ValueAnimator.areAnimatorsEnabled() == false`, available since
    API 26 and matching the app's minSdk).
- Respect "Remove animations" without overwriting the stored app preference. When system animations
  are off, show the static completion state and optionally a short note in Settings.
- Stop the effect when the screen leaves composition or the app is backgrounded. Do not keep a
  frame loop running after the burst.
- The celebration switch also plays a short two-note chime ("ba-bam", about 0.18 s) when a
  successful summary opens (no failed or incomplete sets). It has no voice. `CelebrationSound` plays it with media usage, so it follows media
  volume and mute. It plays even when system animations are off, because only the confetti motion is
  skipped then. Both celebration tiers play this same chime once; no extra sound asset is added.
- Sound source: "Maximize 007" from Interface Sounds by Kenney (https://kenney.nl/assets/interface-sounds, also on OpenGameArt at https://opengameart.org/content/interface-sounds), CC0 1.0. The file is used unchanged as `res/raw/celebration_chime.ogg`: two quick ascending tones, 0.18 s OGG Vorbis.
- Above plan tier: when the session is clean and extra reps or seconds exceed the plan, the
  overlay uses 180 paper pieces, 48 slowly twinkling gold/white sparkles, 2.4 seconds, and top
  plus side bursts. The summary also shows an **Above plan** card with the exact bonus reps
  or seconds and volume. The card stays visible with animations off. All gates above still apply.

## Technical options

| Option | License | Notes |
| --- | --- | --- |
| **Konfetti 2.2.0** (`konfetti-compose` + `konfetti-core`) | ISC | Compose-native, actively maintained, supports finite emitters and configurable paper shapes/colors. 2.2.0 adds `rememberReduceMotion()`, but the app must still gate with its own setting and render a static fallback. Maven compressed artifacts total roughly 100 kB; installed APK impact must be measured. Adds a third-party notice. |
| **ConfettiKit 0.9.0** | MIT | Kotlin/Compose Multiplatform, based on Konfetti. More useful for multiplatform; not needed for an Android-only app. |
| **jinatonic/confetti** | Apache-2.0 | View-based Android library; needs Compose interop. Less natural for this Compose app. |
| **Custom Canvas/draw-phase effect** | Project code | No new dependency or notice. Full control over particle count, lifecycle, and reduced motion. Compose guidance recommends animating in the draw phase to avoid layout/recomposition work. More implementation and testing work than Konfetti. |

Recommendation: prototype with **Konfetti 2.2.0** if a small well-maintained ISC dependency is
acceptable. Choose the custom draw-phase Canvas option if the project wants to stay dependency-free
beyond AndroidX. Either way, gate motion with both the app switch and system animator availability.

Suggested palette and shape: small rectangles and squares (paper confetti), primary/secondary/tertiary
app colors with white/gold accents, emitted from the top edge or both top corners with a short
downward fall and fade. Keep the animation behind the summary content so text stays readable.

## Persistence, backup, and reset

Follow the existing project storage pattern: `SettingsStore` uses SharedPreferences
(`settings_prefs`). No DataStore dependency is needed for two booleans.

Add to `UserSettings` / `SettingsStore`:

```text
restTimerSoundEnabled: Boolean = true
celebrationAnimationEnabled: Boolean = true
completionVibrationEnabled: Boolean = true   // only if the optional third switch is added
```

- Include the fields in `BackupSettingsCodec` so JSON backup/restore keeps them.
- Defaults apply for older backups that lack the fields.
- **Reset app data** clears them through the existing `SettingsStore.clear()`.
- Update `docs/features.md`, `docs/architecture.md`, and any Wiki user manual page when implemented.

## Accessibility and performance checks

- With system "Remove animations" on, the workout still completes clearly and no confetti moves.
- With the app switch off, no confetti composable is created and the summary works normally.
- With rest sound off, the timer and vibration still work.
- With phone media/alarm volume muted, the bell is silent and the app does not change system volume.
- Confetti does not intercept taps, stays behind dialog text, and stops on background/dispose.
- Measure APK size and a quick frame/battery check on a real device before shipping a library. No
  measured numbers are claimed in this proposal.

## Implementation phases

1. Add the two switches to `UserSettings`, `SettingsStore`, `BackupSettingsCodec`, reset behavior,
   and tests.
2. Add the **Workout feedback** Settings section with the two switch rows.
3. Add confetti overlay to the workout summary and gate it with the app switch plus
   `ValueAnimator.areAnimatorsEnabled()`. Check TalkBack and reduced motion.
4. Add the optional vibration switch only if requested.
5. Update docs, third-party notices (if adding Konfetti), and release notes.

## Sources

- Konfetti (ISC) — https://github.com/DanielMartinus/Konfetti
- Konfetti license — https://github.com/DanielMartinus/Konfetti/blob/main/LICENSE
- Konfetti releases (2.2.0 reduced-motion notes) — https://github.com/DanielMartinus/Konfetti/releases
- Konfetti Maven artifacts — https://repo.maven.apache.org/maven2/nl/dionsegijn/konfetti-compose/2.2.0/
- ConfettiKit (MIT) — https://github.com/vinceglb/ConfettiKit
- jinatonic/confetti (Apache-2.0) — https://github.com/jinatonic/confetti
- Android accessibility, "Remove animations" — https://support.google.com/accessibility/android/answer/11183305
- `ValueAnimator.areAnimatorsEnabled()` — https://developer.android.com/reference/android/animation/ValueAnimator#areAnimatorsEnabled()
- Compose animation performance guidance — https://developer.android.com/jetpack/compose/animation/quick-guide
- Android `SoundPool` — https://developer.android.com/reference/android/media/SoundPool
- Android audio output guidance — https://developer.android.com/media/platform/output
- Android haptic feedback guidance — https://developer.android.com/develop/ui/views/haptics/haptic-feedback
- Material 3 Switch guidelines — https://m3.material.io/components/switch/guidelines
- Material 3 Switch accessibility — https://m3.material.io/components/switch/accessibility
- Material 3 grids and spacing — https://m3.material.io/foundations/layout/grids-spacing
- Android DataStore guide (general persistence context) — https://developer.android.com/topic/libraries/architecture/datastore
