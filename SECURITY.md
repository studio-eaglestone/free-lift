# Security Policy

FreeLift is in early development. Only the latest `main` branch and the latest release are supported with security fixes.

## Reporting a vulnerability

Please do not open a public issue.

Report the problem privately through the repository's Security tab:

https://github.com/studio-eaglestone/free-lift/security/advisories/new

Include:

- Steps to reproduce the problem
- The app version and Android version
- The impact you expect

I will respond as soon as I can and work with you on a fix and disclosure.

## Scope

FreeLift runs on the device. The app has no developer server, no accounts, and no cloud sync. It contacts GitHub only when you ask it to search for or download a language pack, and it sends no workout or profile data. Downloaded language packs are data only and are validated before they become active.

In scope:

- Local storage of workout data, settings, and profile
- JSON backup export and import
- CSV and JSON workout history import
- Local rest reminders and notifications
- Language pack validation, storage, and GitHub network requests
- Android manifest permissions and exported components

Out of scope:

- Problems in Android itself or in third-party apps
- Social engineering
- Access to a device that is already unlocked
