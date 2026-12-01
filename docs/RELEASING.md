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

## Publishing (`publish-to-github.ps1` + GitHub Actions)

1. **One-time secret setup (so GitHub Actions APKs have the same signature as local builds):**
   Base64-encode your `~/.android/debug.keystore` and store it as the `SIGNING_KEYSTORE_BASE64` repository secret:
   ```bash
   gh secret set SIGNING_KEYSTORE_BASE64 < <(base64 -w 0 ~/.android/debug.keystore)
   ```
2. **Release flow:**
   Run `publish-to-github.ps1` (or `publish-to-github.bat`):
   - Validates `changelog/v<version>.md` exists and is non-empty **before** bumping or pushing.
   - Auto-increments `versionName` (`minor + 1`) and `versionCode` in `app/build.gradle.kts` (or pass `-VersionArg vX.Y` to override).
   - Commits `app/build.gradle.kts`, pushes `main`, and creates & pushes tag `v<version>`.
   - **GitHub Actions (`.github/workflows/release.yml`):** Automatically triggers on the `v*` tag push, builds the **universal** release APK (`./gradlew assembleRelease`), attaches `changelog/v<version>.md`, and creates a **draft** GitHub release (never auto-published). Test the APK on your phone, then click **Publish release** on GitHub when ready.
   - *(Optional)* Pass `-LocalBuild` to `publish-to-github.ps1` to build and upload from your local machine instead of GitHub Actions.
