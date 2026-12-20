# Contributing to FreeLift

FreeLift is owned and maintained only by its author. The repository is public so
anyone can read the code, documentation, and release process. **Bug reports and
feature requests through GitHub Issues are the supported way to contribute.**
External pull requests are not merged.

By participating in issues, discussions, or any other project space, you agree
to follow the [Code of Conduct](CODE_OF_CONDUCT.md).

## Report a bug

Before you open an issue:

1. Read the [User Guide](https://github.com/studio-eaglestone/free-lift/wiki/User-Guide),
   [FAQ](https://github.com/studio-eaglestone/free-lift/wiki/FAQ), and
   [Troubleshooting](https://github.com/studio-eaglestone/free-lift/wiki/Troubleshooting).
2. Search [existing issues](https://github.com/studio-eaglestone/free-lift/issues)
   to see if the problem is already reported.
3. Open a new issue with the **Bug report** form:
   https://github.com/studio-eaglestone/free-lift/issues/new/choose

Include:

- The app version from the bottom of **Settings**. Debug builds show `-debug`.
- Your Android version and device model.
- Clear steps to reproduce the problem, the expected result, and what happened.
- Whether the problem involves a backup/import, a downloaded language pack, or
  reminders, if relevant.

Remove personal data from screenshots, backups, and pasted text before you post.
Do not include secrets, keystores, `local.properties`, `keystore.properties`, or
your backup files in an issue.

## Request a feature

Open an issue with the **Feature request** form:
https://github.com/studio-eaglestone/free-lift/issues/new/choose

Describe the problem you want to solve and the behavior you want. FreeLift is
free, offline-first, and has no accounts, ads, analytics, cloud sync, or
developer server. Suggestions that fit these rules are easier to adopt. The
author decides whether and when a request is added to the
[roadmap](docs/ROADMAP.md).

## Report a security problem

Do not open a public issue. Follow [SECURITY.md](docs/SECURITY.md) and report the
problem privately through GitHub Security Advisories.

## Pull requests

External pull requests are not accepted or merged. Please send bug reports and
ideas through Issues instead. Forks are welcome under the terms of the
[LICENSE](LICENSE), but the author does not review or merge changes from them.

## Development notes for the author and forks

- Requirements: JDK 21, Android SDK with API 36, and the Gradle wrapper.
- Build and test from the repository root:

  ```bash
  ./gradlew :app:compileDebugKotlin :app:testDebugUnitTest
  ```

- Build a debug APK:

  ```bash
  ./gradlew :app:assembleDebug
  ```

- Start each change on its own branch from `main`. Keep one branch per roadmap
  item or focused change.
- Write commit messages and pull request titles and descriptions in English.
- Update relevant docs, screenshots, `.change-log/`, and the version when a
  change affects them.
- Never commit personal data, backups, APKs, keystores, signing passwords,
  `keystore.properties`, `local.properties`, or internal planning folders. See
  [.gitignore](.gitignore).
- More detail: [Development](docs/development.md), [Architecture](docs/architecture.md),
  and [Testing](docs/development.md#tests).

## License

FreeLift is source-available under the
[PolyForm Strict License 1.0.0](LICENSE). Copyright (C) 2026 studio-eaglestone.
