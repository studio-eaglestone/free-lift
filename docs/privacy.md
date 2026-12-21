# Privacy

FreeLift runs on your device. There is no developer server, no account, no cloud sync, no ads, and no analytics. It connects only to GitHub: one startup check for new achievements and extra programs on a validated Wi-Fi connection, and language pack searches or downloads that you start. Downloads happen only after you confirm, and no workout or profile data is sent.

## Data stored on the device

FreeLift stores this data in private app storage:

- Profile: age, sex, body weight, experience, and optional recent lift weights
- Workout data: active workout, workout history, current weights, program progress, custom programs, cycle and schedule, goal weights, seen badges
- Settings: weight unit, rest time, warm-up display, workout feedback switches, recovery cycle and failure rules, per-workout increase, workout reminder, language
- Language pack cache: the cached GitHub language list, last checked time, and downloaded language pack JSON and built-in program template files
- Content cache: the installed content catalogue version, last checked time, and declined update version in `content_prefs`

Workout data lives in the private SQLite database `freelift.db`. Downloaded language packs and the cached remote list live in the separate private SQLite database `language_packs.db`. Settings live in the SharedPreferences files `settings_prefs` and `language_prefs`. These files are private to the app and are not shared with other apps. Data at rest is protected by Android's app sandbox. Devices that launched with Android 10 or newer must also use file-based encryption. FreeLift does not add a separate database password. Reviewed encryption options are described in [storage.md](storage.md).

## Permissions

| Permission | Why it is used |
| --- | --- |
| `VIBRATE` | Short vibration when the rest timer ends |
| `POST_NOTIFICATIONS` | Local workout reminder on Android 13 and newer |
| `RECEIVE_BOOT_COMPLETED` | Restore the next scheduled reminder after the device restarts |
| `INTERNET` | Check GitHub for new content, and search for or download language packs and content only after you confirm |
| `ACCESS_NETWORK_STATE` | Check whether a validated connection exists and whether it is metered before any online action |

## Network use

- No background sync, push messages, or analytics. At app start, after onboarding, FreeLift makes one small check for a newer content catalogue on GitHub, but only when the device has a validated, unmetered (Wi-Fi) connection. The check is skipped otherwise and runs at most once every 6 hours. It sends no workout or profile data.
- If a newer catalogue exists, the app asks before downloading it. Declining keeps the current content and suppresses that version until a newer one appears. Language pack search and download also happen only after you confirm.
- FreeLift connects only to GitHub (`api.github.com`, `raw.githubusercontent.com`, and GitHub HTTPS redirects). It uses a fixed repository, branch, and folder; there is no user-supplied server URL, GitHub login, cookie, or token.
- GitHub receives your IP address, request time, and the app's `User-Agent` header, as with any HTTPS request. GitHub's own privacy policy applies to those requests.
- FreeLift sends no workout data, profile, contacts, device identifiers, or account data. Language packs are data only; the app never executes downloaded code or opens web content for a pack.

## Files you choose

- Backup export writes a JSON file to the location you pick with Android's document picker.
- Backup import and history import read only the file you pick. CSV and JSON history files are parsed on the device.
- Imported files and backups are handled only when you start the action.

## Medical notice

FreeLift is not a medical device. It does not provide medical advice. Talk to a doctor before you start a program if you have pain or a health condition.

## Security

Do not report security problems in public issues. Follow [SECURITY.md](SECURITY.md).
