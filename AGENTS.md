# Agent instructions for FreeLift

These instructions apply to every AI coding agent that works on this repository.

## Read existing formats before writing

- Before you create or rewrite a document, read the related template, policy
  document, and previous examples in the repository. Keep the existing structure
  and style. Do not invent a new format.
- Before any release-note work, read `.change-log/TEMPLATE.md` and the previous
  version's `.change-log/CHANGELOG-*.md`.
- Follow project skills in `.agents/skills/` when their descriptions match the
  task.

## Release notes are strict

- Never write `.change-log/CHANGELOG-*.md` from scratch in a free-form format.
  Copy `.change-log/TEMPLATE.md` and keep its exact headings, centered header,
  download links, Versions line, summary, install note, details categories in
  template order, `Before you update`, `Links`, and `License`.
- Follow `.agents/skills/feelift-release-notes/SKILL.md` for every release-note
  change, review, release, or release-workflow change.
- Run `ReleaseNotesTest` before committing release-note changes. Never weaken,
  skip, or delete that test or the release-workflow validation to make a task
  pass.
- If a GitHub Release is already published, update its body with
  `gh release edit v<version> --notes-file .change-log/CHANGELOG-<version>.md`
  after changing the file.
- Do not blame GitHub, Maven, or another external tool for a mistake in your own
  content. Read the template and previous release, fix your work, and rerun the
  checks.

## Repository rules

- Only the author changes code, documentation, or the repository. Bug reports and
  feature requests go through GitHub Issues; see `CONTRIBUTING.md`.
- Report security problems privately as described in `docs/SECURITY.md`.
- Work on its own branch from `main`, one branch and pull request per item.
- Commit messages and pull request titles/descriptions are in English and end
  with:

  ```text
  🤖 Generated with Freebuff
  Co-Authored-By: Freebuff <noreply@freebuff.com>
  ```

- Do not merge pull requests, push to `main`, create tags, or publish releases
  unless the user asks.
- Never commit secrets, keystores, `keystore.properties`, `local.properties`,
  `.doc/`, `.test-data/`, `.audit/`, `.cloud-attachments/`, images, APKs, or
  personal user data.
- On this Windows machine run Gradle with:

  ```bash
  JAVA_HOME="D:/DEV/JDK/jdk-21.0.8" ./gradlew.bat <tasks> --console=plain
  ```

- See `docs/development.md` for build, test, release, and repository rules.
