# Third-Party Notices

FreeLift's release APK includes the following open-source libraries under the Apache License, Version 2.0.

## AndroidX

- `androidx.activity:activity-compose` 1.11.0
- `androidx.core:core-ktx` 1.17.0
- `androidx.lifecycle:lifecycle-runtime-ktx` 2.9.4
- `androidx.lifecycle:lifecycle-viewmodel-compose` 2.9.4
- Compose BOM `2025.11.01`:
  - `androidx.compose.ui:ui`
  - `androidx.compose.ui:ui-graphics`
  - `androidx.compose.ui:ui-tooling-preview`
  - `androidx.compose.material3:material3`
  - `androidx.compose.material:material-icons-core`

AndroidX project: https://developer.android.com/jetpack/androidx

## Kotlin

- Kotlin standard library
- `kotlinx.coroutines`

Kotlin project: https://kotlinlang.org/

## License

These libraries are licensed under the Apache License, Version 2.0: https://www.apache.org/licenses/LICENSE-2.0

## Audio

FreeLift bundles two short sound effects, both released under CC0 1.0:

- **Rest timer bell** (`res/raw/rest_timer_bell.ogg`): CC0 boxing-bell sound effect.
- **Workout completion chime** (`res/raw/celebration_chime.ogg`): "Maximize 007" from Interface Sounds by Kenney, https://kenney.nl/assets/interface-sounds, CC0 1.0.

## Test dependencies

Test-only dependencies (JUnit, org.json, Cucumber-JVM, AndroidX Test, and Compose UI test) are listed in `app/build.gradle.kts` and are not included in the release APK.
