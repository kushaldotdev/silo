# Releasing & Changelogs

Read this guide before preparing a release, writing `changelog/v<version>.md`, or running `publish-to-github.ps1`.

## Versioning (`major.minor`)

- Releases use **two-part versions** (`2.2.0` → `2.3` → `2.4`, …, `2.9` → `2.10`).
- `UpdateManager.isNewerVersion` splits on `.` and pads missing segments with `0`, so `2.3` compares newer than `2.2.0` and `2.10` compares newer than `2.9`.

## Per-Version Changelog Files (`changelog/`)

Store each release's notes in `changelog/v<version>.md` (for example, [`changelog/v2.3.md`](../changelog/v2.3.md)). Keep the next unreleased `changelog/vX.Y.md` file updated as user-facing features or fixes land on `main`.

### How to Write `changelog/v<version>.md`

Match the format established in `v2.0.0`–`v2.2.0`:

1. **Heading:** `## Silo vX.Y`
2. **Summary:** One short 1–2 sentence summary paragraph describing the release theme.
3. **Subheading:** `### What's New Since \`vPREV\``
4. **Bullets:** 3–6 grouped, user-facing bullets in `- **Bold Topic:** Clear explanation of what changed and why it matters.` format.
   - Reference exact **UI labels** in bold (e.g. **Import Backup**, **Continue watching**, **Auto-download**).
   - Group related changes together rather than dumping raw commit messages, commit hashes, or internal variable names.

## Publishing (`publish-to-github.ps1`)

Run from Windows PowerShell (`publish-to-github.ps1` / `publish-to-github.bat`):

- Auto-increments `versionName` (`minor + 1`) and `versionCode` in `app/build.gradle.kts` (or pass `-VersionArg vX.Y` to override).
- Reads `changelog/v<version>.md` **before** bumping or pushing — aborts if the file is missing or empty (unless `-Notes` or `-NotesFile` is passed).
- Commits `app/build.gradle.kts`, pushes `main`, creates and pushes the `v<version>` tag, builds the release APK natively in WSL (`./gradlew clean assembleRelease`), copies it to `dist/publish/silo-v<version>.apk`, and creates a **draft** GitHub release by default (pass `-Publish` to publish immediately).
