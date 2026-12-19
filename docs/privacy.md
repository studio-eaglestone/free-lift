# Privacy

FreeLift runs fully on your device. There is no developer server, no account, no cloud sync, no ads, and no analytics. The app declares no internet permission and does not send your data anywhere.

## Data stored on the device

FreeLift stores this data in private app storage:

- Profile: age, sex, body weight, experience, and optional recent lift weights
- Workout data: active workout, workout history, current weights, program progress, custom programs, cycle and schedule, goal weights, seen badges
- Settings: weight unit, rest time, warm-up display, workout reminder, language

Workout data lives in the private SQLite database `freelift.db`. Settings live in the SharedPreferences files `settings_prefs` and `language_prefs`. These files are private to the app and are not shared with other apps. Data at rest is protected by Android's app sandbox. Devices that launched with Android 10 or newer must also use file-based encryption. FreeLift does not add a separate database password. Reviewed encryption options are described in [storage.md](storage.md).

## Permissions

| Permission | Why it is used |
| --- | --- |
| `VIBRATE` | Short vibration when the rest timer ends |
| `POST_NOTIFICATIONS` | Local workout reminder on Android 13 and newer |
| `RECEIVE_BOOT_COMPLETED` | Restore the next scheduled reminder after the device restarts |

FreeLift does not request `INTERNET` or other network permissions.

## Files you choose

- Backup export writes a JSON file to the location you pick with Android's document picker.
- Backup import and history import read only the file you pick. CSV and JSON history files are parsed on the device.
- Imported files and backups are handled only when you start the action.

## Medical notice

FreeLift is not a medical device. It does not provide medical advice. Talk to a doctor before you start a program if you have pain or a health condition.

## Security

Do not report security problems in public issues. Follow [SECURITY.md](../SECURITY.md).
