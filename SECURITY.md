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

FreeLift runs fully on the device. The app has no developer server, no accounts, and no cloud sync. It declares no internet permission.

In scope:

- Local storage of workout data, settings, and profile
- JSON backup export and import
- CSV and JSON workout history import
- Local rest reminders and notifications
- Android manifest permissions and exported components

Out of scope:

- Problems in Android itself or in third-party apps
- Social engineering
- Access to a device that is already unlocked
