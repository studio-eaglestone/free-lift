---
name: feelift-release-notes
description: Use before creating, editing, reviewing, or fixing any FreeLift release notes (.change-log/CHANGELOG-*.md), before publishing a release, or before changing release-note validation. Enforces the shared TEMPLATE.md format, ReleaseNotesTest, and GitHub Release sync.
---

# FreeLift: release notes

Use this skill for every task that touches `.change-log/`, release notes, release
publication, or release-note validation. This includes small edits and reviews, not
only new releases.

## Why this skill exists

The v0.3.0 release notes were written in a free-form Markdown format instead of
the shared `.change-log/TEMPLATE.md`, even though v0.1.0 and v0.2.0 used the
download-first template format. The agent did not read the template and previous
release notes before writing. That was an agent mistake, not a GitHub problem.
This skill and `ReleaseNotesTest` prevent the same mistake.

## Hard rules

- **Never invent or improvise a release-note format.** Before writing a single
  line, read:
  1. `.change-log/TEMPLATE.md` completely.
  2. The previous version's `.change-log/CHANGELOG-*.md` completely.
  3. The `Release builds` section of `docs/development.md`.
- **Start from a copy of `.change-log/TEMPLATE.md`.** Replace only the
  placeholders and example content. Do not rewrite, simplify, reorder, or
  translate headings.
- Keep the exact template layout:
  - centered `<div align="center">` header;
  - `# FreeLift v<version>` title;
  - `**Pre-release**` for `0.x`, `**Stable**` for `1.0.0` and newer;
  - Android/package status line;
  - download badge linking to `releases/download/v<version>/FreeLift-v<version>.apk`;
  - row with `[APK file]`, `[SHA-256 checksum]`, `[Install guide]`, and
    `[User manual]`;
  - `**Versions:**` line with `**v<version> (this release)**`, the previous
    release tag link, and `[All releases]`;
  - short summary paragraph, then the `> FreeLift is installed directly...`
    blockquote;
  - `## Release details` with `<details>` accordions;
  - `## Before you update`, `## Links`, and `## License` in that order.
- Use only these details categories, in this order, and omit empty ones:
  `✨ New features`, `🐛 Bug fixes`, `⚙️ Improvements`,
  `🔒 Privacy and permissions`, `📝 Documentation and tooling`,
  `📌 Not included`. Do not rename, translate, or add categories.
- Use full URLs with the exact `v<version>` tag for APK, checksum, and version
  links. Do not reuse links from another version.
- Do not leave template placeholders such as `<version>`, `<previous>`,
  `Feature group name`, or instruction sentences.
- Do not add content that is not part of this version. Do not change older
  release-note files unless the user explicitly asks.
- For a published release, sync the GitHub Release body to the file with
  `gh release edit v<version> --notes-file .change-log/CHANGELOG-<version>.md`
  and verify the body starts with the same template header.
- Never weaken, skip, or delete `ReleaseNotesTest` or the release-workflow checks
  to make a task pass. Fix the release notes instead.
- Never blame GitHub, Maven, or another tool for a content mistake. Compare the
  file with the template and the previous release before you commit.

## File naming and app version

- The release workflow requires `.change-log/CHANGELOG-<version>.md`.
- For a `x.y.0` version, `.change-log/CHANGELOG-<major>.<minor>.md` is also
  accepted. For example, `v0.3.0` uses `CHANGELOG-0.3.md`.
- Patch versions such as `v0.3.1` require an exact `CHANGELOG-0.3.1.md`.
- `ReleaseNotesTest` fails when the current `appVersionName` in
  `app/build.gradle.kts` has no matching changelog file.

## Steps for every release-note change

1. Read `.change-log/TEMPLATE.md` and the previous version's changelog in full.
2. Read the current `.change-log/CHANGELOG-<version>.md` if it exists.
3. Build the file from the template. Keep every heading, summary line, link
   row, section, and category in the template order.
4. Put each change in the correct category:
   - new user-visible capability -> `✨ New features`;
   - broken behavior fixed -> `🐛 Bug fixes`;
   - change to an existing feature, settings, backup, or tooling -> `⚙️ Improvements`
     or `📝 Documentation and tooling`;
   - privacy, permissions, or data behavior -> `🔒 Privacy and permissions`;
   - features explicitly not included -> `📌 Not included`.
5. Remove every placeholder and confirm all version URLs use this release tag.
6. Run the focused test:

   ```bash
   # Windows in this repository
   JAVA_HOME="D:/DEV/JDK/jdk-21.0.8" ./gradlew.bat :app:testDebugUnitTest --tests "com.studioeaglestone.freelift.core.ReleaseNotesTest" --console=plain

   # Other systems
   ./gradlew :app:testDebugUnitTest --tests "com.studioeaglestone.freelift.core.ReleaseNotesTest" --console=plain
   ```

   Also run `./gradlew :app:testDebugUnitTest` when the release workflow or any
   shared code changed.
7. Run `git diff --check` and review the diff against the template.
8. If the release is already published, update the GitHub Release body and verify
   it matches the file.
9. Commit with an English message and the repository footer. On this machine the
   footer is:

   ```text
   🤖 Generated with Freebuff
   Co-Authored-By: Freebuff <noreply@freebuff.com>
   ```

## Final report

State what changed, the test result, whether the published GitHub Release body
was updated, and any item that could not be checked. Do not claim the format is
correct unless `ReleaseNotesTest` passed.
