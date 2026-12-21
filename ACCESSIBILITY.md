# Accessibility

FreeLift is a strength training log for Android. This page describes the
accessibility support in the app, known limits, and how to report a barrier.

## Supported environments

- Android 8.0 (API 26) and newer phones and tablets.
- System font size and display size settings.
- TalkBack and other Android screen readers.
- System animation settings, including **Remove animations** for reduced motion.
- Built-in English and Korean languages, plus downloaded language packs such as
  Vietnamese. All languages use the same layouts.

## Built-in accessibility support

- **Screen reader descriptions:** workout set rows announce the set number,
  target, completed state, and failure state as one spoken label. Recovery and
  cycle cards and history calendar days also provide combined descriptions. Tab
  icons are decorative and are paired with visible text labels.
- **Workout feedback controls:** the rest timer bell and the workout celebration
  (confetti and a completion sound) can be turned off in
  **Settings > Workout feedback**. Vibration stays on. When system animations are
  off, confetti and sparkles do not move and the completion summary, including the
  Above plan card, still works. The Above plan celebration is short, non-blocking,
  uses the same single completion sound, and twinkles slowly without rapid flashes.
- **Text and controls:** screens use Android Compose text that follows system
  font scaling, and standard Material 3 buttons, switches, chips, and text
  fields follow Android touch target guidance.
- **No time limit:** the rest timer is optional and can be skipped or adjusted in
  15-second steps. A failed set or an unfinished workout does not lock the user
  out of history or settings.

## Known limitations

- The app has not been fully audited with TalkBack or Switch Access on every
  screen. Some secondary controls and custom visuals (for example graphs and the
  plate calculator) may not provide complete spoken detail.
- Growth graphs are primarily visual. Values can be read by tapping points, but
  a full table view is not available.
- Large font sizes and large display sizes have not been checked on every
  screen and language. Some dense rows may wrap or scroll awkwardly.
- Rest timer vibration cannot be turned off separately from the timer. The bell
  sound can be turned off.
- Confetti is skipped or still when system animations are off; the completion
  sound still plays unless the celebration switch is off.
- Accessibility testing with external keyboards and switch devices is not done.

## Report an accessibility barrier

Open a GitHub issue using the **Bug report** form and choose **Accessibility** as
the area:

https://github.com/studio-eaglestone/free-lift/issues/new/choose

Include the app version, Android version and device, the screen and steps, and
the accessibility features in use (for example TalkBack, font size, display
size, or Remove animations). Remove personal data from screenshots and text.

For security problems, follow [SECURITY.md](docs/SECURITY.md) instead of opening
a public issue.
