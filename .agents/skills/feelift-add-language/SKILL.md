---
name: feelift-add-language
description: Add a complete downloadable language pack to FreeLift with five localized built-in program templates, update the GitHub Wiki, validate with Gradle tests and APK checks, commit on adding-lang-<locale>, push, and open a pull request.
---

# FreeLift: add a language

Use this skill when the user runs `/skill:feelift-add-language <language name or locale>`.
The argument is the language to add. It can be the language's name in Korean (for
example, the Korean word for Japanese), an English name (`Japanese`), or a BCP 47 locale
tag (`ja`, `pt-BR`, `zh-Hant`). If the argument is empty,
ambiguous between scripts/regions (for example Chinese without script, or Portuguese without
region), or not a language, ask one short question before creating a branch.

This skill adds a **remote-only** language pack. It does not bundle the new language in the
APK, does not change Kotlin code, and does not change `en` or `ko`.

## Hard rules

- Follow the repository rules in `docs/development.md`. Commit messages and pull request
  titles/descriptions are in English and end with:

  ```text
  🤖 Generated with Freebuff
  Co-Authored-By: Freebuff <noreply@freebuff.com>
  ```

- Never commit secrets, keystores, `keystore.properties`, `.doc/`, `.test-data/`, `.audit/`,
  `.cloud-attachments/`, images, or APKs.
- Never weaken, skip, or delete tests to make the build pass. Fix the language files.
- Never modify `app/build.gradle.kts` to bundle the new locale. Only `en` and `ko` stay in the
  APK. Do not edit `language-pack/en` or `language-pack/ko` while adding a language.
- Never merge the pull request, push to `main`, or create a tag. Stop after creating the PR.
- Do not touch a personal phone. Use the emulator (`-s emulator-5556`) only if a UI check is
  explicitly needed.

## Step 1: Resolve the locale and start a clean branch from main

1. Resolve the argument to one normalized BCP 47 locale tag that matches
   `isValidRemoteLocaleTag` in `app/src/main/java/com/studioeaglestone/freelift/i18n/RemoteLanguagePack.kt`:
   `^[A-Za-z]{2,3}(?:-[A-Za-z0-9]{2,8})*$`, normalized as language lowercase, script
   titlecase, region uppercase (for example `ja`, `pt-BR`, `zh-Hant`).
   Use ISO 639-1 codes when available (`ko`, not `kr`; `ja`, not `jp`). Use the base code
   unless the user names a region or script.
2. Determine the pack's native `name` and English `englishName` (the language's own
   name for itself, and its English name; for example, a Brazilian Portuguese pack uses
   `Portuguese (Brazil)` as `englishName`).
3. Check the working tree is clean (`git status --porcelain`). If it is not clean, stop and
   tell the user which files are modified. Do not stash or discard their work.
4. Prepare `main` and create the branch:

   ```bash
   git fetch origin
   git switch main
   git pull --ff-only origin main
   git switch -c "adding-lang-${LOCALE}"
   ```

   Replace `${LOCALE}` with the normalized tag (for example `adding-lang-ja`). If the branch
   already exists, stop and ask the user whether to use it.
5. **Verify that main has the v2 language-pack layout before editing.** Required paths:

   - `language-pack/en/en.json`
   - `language-pack/en/workout-template/base-5x5.txt`
   - `language-pack/vi/vi.json` (or another complete remote locale)
   - `docs/remote-language-packs-v2.md`

   If these paths are missing or `language-pack/en.json` is still at the repository root,
   stop and report that the v2 language-pack PR must be merged to `main` first. The app
   downloads packs from `raw.githubusercontent.com/.../main/language-pack/<locale>/`.
6. Confirm `language-pack/${LOCALE}/` does not already exist on `main`. If it does, stop and
   report the existing pack.

## Step 2: Create the language pack and templates

Read these files before translating:

- `docs/languages.md` — format, rules, and examples
- `language-pack/en/en.json` — complete source strings and aliases
- all five files in `language-pack/en/workout-template/` — canonical template structure
- one existing remote pack (for example `language-pack/vi/`) for style

### 2a. Create `language-pack/${LOCALE}/${LOCALE}.json`

Create the folder and JSON file. Match the JSON structure of `language-pack/en/en.json`
exactly:

- Top-level fields: `locale`, `name`, `englishName`, `exerciseAliases`, `strings`.
  Set `locale` to the normalized tag, `name` to the native language name, and `englishName`
  to the English name. Do not add a `templates` field; it is obsolete.
- Translate **every** value in `strings` into natural, concise UI text for that language.
  Keep every nested key and the same key set as English. Keep key order and JSON formatting
  consistent with the English file. No empty or blank values.
- Keep placeholders such as `{name}`, `{date}`, `{size}`, `{language}`, `{sets}`, `{reps}`,
  `{weight}`, `{unit}`, `{seconds}`, `{done}`, `{total}`, `{progress}`, `{target}`, and all
  others unchanged and present in the same string. Preserve surrounding punctuation as
  natural for the target language.
- Keep literally: `FreeLift` (app name), `kg`, `lb`, `5×5` where it is a program name/unit,
  and grammar tokens used in program examples (`mon`, `wed`, `fri`, `bw`, `s`, `m`, `auto`).
- Translate `exerciseAliases` only as extra recognized names. Keys must remain the five
  built-in IDs (`squat`, `bench`, `row`, `ohp`, `deadlift`). Each list must be non-empty,
  with non-blank unique aliases. Include the common native name(s) and common English name(s)
  used for that lift. Never map the same normalized name to two different exercises, and do
  not collide with names or aliases in any existing `language-pack/*/*.json`. The display
  names live in `strings.exercise.*`; keep them consistent with the aliases.
- Translate `editor.sample` fully so it reads as a valid program in the target language.
  Keep its grammar valid; built-in exercise names may use target-language display names or
  IDs, and custom exercise names should be translated.
- Use UTF-8 with a trailing newline. Do not put Hangul in a non-Korean pack.

### 2b. Create `language-pack/${LOCALE}/workout-template/`

Create all five files with exactly these names:

- `base-5x5.txt`
- `base-5x5-plus.txt`
- `beginner-linear-5x5.txt`
- `push-pull-legs.txt`
- `upper-lower-4-day.txt`

Translate each file from its English counterpart into the target language:

- Use that language only. Do not include `[en]`, `[ko]`, `[vi]`, or any other locale tags.
  Do not include text from another language. Keep the literal word `[locale]` only in the
  translated explanatory comment in `base-5x5.txt` if the English file has it.
- Translate the `//` comments, `name:`, `description:`, `##` day titles, and custom
  (non-built-in) exercise names into natural target-language text.
- Keep the exact template structure: the same number and order of days and exercises, the
  same `schedule:` value, and the same exercise values for sets × reps, starting weight,
  increment, and rest. Do not add, remove, or reorder exercises.
- Keep these grammar tokens and built-in exercise IDs unchanged:
  `mon`, `tue`, `wed`, `thu`, `fri`, `sat`, `sun`, `bw`, `kg`, `lb`, `s`, `m`, `auto`;
  built-in IDs `squat`, `bench`, `row`, `ohp`, `deadlift`; heading markers `# Week 1` and
  `##`; field keys `name:`, `description:`, `schedule:`. Weight numbers and rep/set syntax
  are not translated.
- Keep custom exercises in the same day/position as English so their stable IDs stay aligned.
- Non-Korean templates must contain no Hangul. Do not use multi-language mixed text.

## Step 3: Validate the new pack

Run the project's full unit tests and debug build from the repository root. On this Windows
machine use:

```bash
JAVA_HOME="D:/DEV/JDK/jdk-21.0.8" ./gradlew.bat :app:testDebugUnitTest :app:assembleDebug --console=plain
```

On other systems use `./gradlew :app:testDebugUnitTest :app:assembleDebug --console=plain`.
If the build fails, fix the translation, JSON, or template structure and rerun. Never edit
tests or validation code to hide a failure.

The tests discover every folder under `language-pack/` and reject: missing/extra templates,
missing/extra string keys, blank values, placeholder mismatches, Hangul outside Korean packs,
locale tags in built-in templates, exercise alias conflicts, invalid editor samples, and any
structure/order/weight/schedule drift from the English templates.

After the build succeeds:

1. Verify the APK still bundles only `en` and `ko`:

   ```bash
   unzip -Z1 app/build/outputs/apk/debug/app-debug.apk | grep '^assets/language-pack/' | cut -d/ -f3 | sort -u
   ```

   The output must contain only `en` and `ko`. The new locale stays remote-only.
2. Run `git diff --check` and review `git status --short` to confirm the only repository
   changes are under `language-pack/${LOCALE}/`.
3. Do not commit generated build files, APKs, or screenshots.

## Step 4: Update the GitHub Wiki

Update the wiki before opening the PR so the PR can link to the published manual.

1. Clone the wiki into a temporary folder outside the repository:

   ```bash
   WIKI_DIR="$(mktemp -d)/free-lift.wiki"
   git clone https://github.com/studio-eaglestone/free-lift.wiki.git "$WIKI_DIR"
   ```

   Do not create wiki files inside the main repository.
2. Read the current English wiki pages (`Home.md`, `Install.md`, `User-Guide.md`, `FAQ.md`)
   and all existing translated pages, then make these changes:
   - Create `Home-${LOCALE}.md`, `Install-${LOCALE}.md`, `User-Guide-${LOCALE}.md`, and
     `FAQ-${LOCALE}.md` as faithful translations of the current English pages into the new
     language. Keep the same sections, commands, technical details, screenshot blocks and
     image URLs, external links, privacy/security statements, and footer. Translate headings,
     body text, and the **Contents** links so internal anchors match the translated headings.
     Use localized labels for the Home/Install/User Guide/FAQ navigation.
   - Add the new language to the `**Language:**` line at the top of every existing wiki page
     (`Home*.md`, `Install*.md`, `User-Guide*.md`, `FAQ*.md`) as a link to the matching new
     page, using the new language's native name. On the new pages include links for English,
     Korean, Vietnamese, and the new language (current language as plain text, matching the
     existing pages' style).
   - Add a new row for the language to the language table on every `Home*.md` page. Include
     the new language's native name and localized links to its Home, Install, User Guide, and
     FAQ pages. Add the existing language rows to the new `Home-${LOCALE}.md` table too.
   - Update every existing sentence that lists downloadable languages (for example
     "Other languages, including Vietnamese, ..." / localized equivalents in `Home*.md`,
     `FAQ*.md`, and the Language section of `User-Guide*.md`) to include the new language
     in that page's language. In the new language pages, write the equivalent sentence with
     the new language's own name and the existing examples.
   - Keep existing wiki screenshots unchanged and do not add new image files unless the user
     asks. Do not change unrelated wording, links, or style.
3. Validate the wiki tree:
   - Every page's Language line points to a file that exists.
   - Every new page is translated and has no leftover English paragraphs (except product
     names, commands, technical tokens, and proper nouns).
   - Run `git -C "$WIKI_DIR" diff --check` and `git -C "$WIKI_DIR" status --short`.
4. Commit and push the wiki directly to its `master` branch (GitHub wikis do not use pull
   requests). Use an English commit message and the footer:

   ```bash
   git -C "$WIKI_DIR" add -A
   git -C "$WIKI_DIR" commit -m "Add ${ENGLISH_NAME} wiki manual" -m "Add ${LOCALE} manual pages and add the language to all wiki language links and lists.

   🤖 Generated with Freebuff
   Co-Authored-By: Freebuff <noreply@freebuff.com>"
   TOKEN="$(env -u GITHUB_TOKEN gh auth token)"
   git -C "$WIKI_DIR" -c http.extraHeader="AUTHORIZATION: basic $(printf 'x-access-token:%s' "$TOKEN" | base64 | tr -d '\n')" push origin master
   ```

   If `base64 -w0` is available, `base64 -w0` is fine; otherwise `base64 | tr -d '\n'` works.
   If the push fails, report the error and do not pretend the wiki was updated. Remove the
   temporary wiki clone after the push (`rm -rf "$(dirname "$WIKI_DIR")"`).

## Step 5: Commit, push, and create the pull request

1. In the main repository, stage only the new language folder and commit with an English
   message and footer:

   ```bash
   git add "language-pack/${LOCALE}"
   git status --short
   git commit -m "Add ${ENGLISH_NAME} (${LOCALE}) language pack" -m "Add the ${ENGLISH_NAME} app strings and five localized built-in program templates for remote download.

   🤖 Generated with Freebuff
   Co-Authored-By: Freebuff <noreply@freebuff.com>"
   ```

2. Push the branch:

   ```bash
   GIT_SSH_COMMAND="ssh -o BatchMode=yes" git push -u origin "adding-lang-${LOCALE}"
   ```

   If SSH is not configured, use the HTTPS remote normally. Never force-push.
3. Create the pull request against `main` in English:

   ```bash
   BODY_FILE="$(mktemp)"
   cat > "$BODY_FILE" <<EOF
   ## Summary
   - Add language-pack/${LOCALE}/${LOCALE}.json with complete ${ENGLISH_NAME} UI strings and exercise aliases.
   - Add all five localized built-in program templates under language-pack/${LOCALE}/workout-template/.
   - Update the GitHub Wiki with ${ENGLISH_NAME} manual pages and language links.

   ## Validation
   - testDebugUnitTest passes.
   - assembleDebug passes and the APK contains only bundled en and ko language assets.

   ## Notes
   - The new language is remote-only and becomes available through online language search after this PR is merged to main. No APK release is required.

   🤖 Generated with Freebuff
   Co-Authored-By: Freebuff <noreply@freebuff.com>
   EOF
   env -u GITHUB_TOKEN gh pr create --base main --head "adding-lang-${LOCALE}" \
     --title "Add ${ENGLISH_NAME} (${LOCALE}) language pack" \
     --body-file "$BODY_FILE"
   rm -f "$BODY_FILE"
   ```

4. Return a short report in the user's language with:
   - the locale tag, branch name, and files created;
   - test/build result and APK bundled-locale check;
   - wiki commit hash and push result;
   - pull request URL;
   - any item that could not be checked.

Do not merge the pull request. Do not push to `main`.
