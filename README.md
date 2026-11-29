# MediaNest

MediaNest is an Android-first, offline-centric media library application designed for personal media consumption and organization.

It allows you to download YouTube videos and audio locally, organize them into folders, maintain playback history, and optionally sync your metadata across devices.

## Features

- **Offline-First**: Functions completely without internet access after content is downloaded.
- **Local Media Storage**: Videos and audio are stored directly on your device storage.
- **YouTube Downloading**: Extract and download videos, audio, playlists, and channel uploads using `NewPipeExtractor`.
- **Media Playback**: Full background audio and video playback using ExoPlayer.
- **Organization**: Organize media into nested folders, tags, and favorites.
- **Optional VPS Sync**: Keep watch history, subscriptions, and settings synced across devices (metadata only, no media blobs).

---

## Developer & Agent Onboarding (WSL)

For full agent rules, git workflow, and testing requirements, read [`AGENTS.md`](AGENTS.md) and [`docs/TESTING.md`](docs/TESTING.md).

- **One working tree on WSL ext4:** Keep the repo on ext4 (`~/projects/media-nest`). Never copy or build on `/mnt/d` (9p is orders of magnitude slower for Gradle).
- **Worktrees for parallel work:** Create isolated worktrees with `wt <branch>` and clean up with `wtd <branch>`; keep `main` clean and linear. Do not push unless explicitly asked.
- **Fast dev builds & unit tests:**
  ```bash
  scripts/dev/build.sh --abi x86_64 --offline   # or NEST_ABI=x86_64 (fast emulator APK)
  scripts/dev/build.sh --all-abis                # universal APK (needed for arm64-v8a phones)
  scripts/dev/fast-test.sh <TestName>            # incremental unit test loop
  ```
  > **Note:** An `x86_64`-filtered APK (`NEST_ABI=x86_64` / `--abi x86_64`) will **not** install on an `arm64-v8a` physical phone — pass `--all-abis` or `--abi arm64-v8a` when targeting a phone.
- **Emulator & UI verification:**
  ```bash
  scripts/nest.sh up          # build + boot Windows host emulator + install debug APK
  scripts/ad.sh prep-emulator # disable animations for faster --settle
  scripts/ad.sh launch        # drive com.example.medianest.debug via agent-device
  ```
  - Never run the emulator inside WSL (guest framebuffer readback is broken); `scripts/nest.sh up` boots it on the Windows host and bridges ADB automatically.
  - **One emulator, one driver:** Never run two agents against `nest_hw` at the same time.

---

## Building the APKs (Windows / Legacy)

This project uses Gradle. Since this is a Windows environment, use the provided wrapper script (`gradlew.bat`) or the custom `build.bat` script in the root directory.

### Debug Build
To build a debug APK for testing:
```cmd
.\gradlew.bat :app:assembleDebug
```
*Alternatively, you can run `.\build.bat clean` to perform a clean debug build.*

The generated APK will be located at: `app/build/outputs/apk/debug/app-debug.apk`

### Release Build
To build a release APK:
```cmd
.\gradlew.bat :app:assembleRelease
```
This generates an **unsigned** APK at: `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## GitHub Release & APK Signing

Android requires all APKs to be digitally signed with a certificate before they can be installed. This ensures the app's integrity and verifies your identity for future updates.

### 1. Sign the Release APK
1. **Generate a Keystore**: Use Android Studio's "Generate Signed APK" wizard or the `keytool` CLI to create a `.jks` keystore file.
2. **Sign the APK**: Sign the `app-release-unsigned.apk` using `apksigner` (found in the Android SDK build-tools).
   *(Note: You can automate this process in the future by adding a `signingConfigs { release { ... } }` block to `app/build.gradle.kts`)*.

### 2. Create a GitHub Release
1. Navigate to your project's GitHub repository page.
2. Click on **Releases** on the right sidebar, then click **Draft a new release**.
3. Create a new tag (e.g., `v1.0.0`) that matches the `versionName` of your build.
4. Fill in the release title and add a description detailing the changelog and new features.
5. **Upload the APK**: Drag and drop your **signed** `.apk` file into the assets upload box.
6. Click **Publish release**.

### 3. Automated Publishing (Using GitHub CLI)

To quickly build and publish an APK to GitHub releases (which also triggers the app's in-app updater), you can use the included `publish.bat` script.

**Requirements:**
- GitHub CLI (`gh`) must be installed and authenticated (`gh auth login`).

**Usage:**
```cmd
.\publish.bat v1.0.1
```

This script will automatically:
1. Run `build.bat` to build a fresh APK.
2. Create a new GitHub Release with the specified version tag.
3. Upload the APK as a release asset.

---

## Hosting the Optional Sync Server (VPS)

While the app functions perfectly completely offline, you can optionally host a sync server on a Virtual Private Server (VPS) to synchronize your metadata (subscriptions, history, settings) across multiple devices.

This project includes a custom Python FastAPI implementation located in the `sync-server/` directory.

### Method A: Docker (Recommended)
The easiest way to host the server is using Docker.
1. Copy the `sync-server/` directory to your VPS.
2. Navigate into the directory and start the container:
   ```bash
   cd sync-server
   docker-compose up -d
   ```
This will start the sync server on port `8000`.

### Method B: Bare Metal / Systemd
If you prefer running it natively without Docker:
1. Copy the `sync-server/` directory to your VPS.
2. Run the provided setup script:
   ```bash
   cd sync-server
   ./deploy/setup.sh
   ```
This script installs the `uv` package manager, sets up a dedicated user, and configures a `medianest-sync` systemd service running on port `8000`.

### Finalizing the VPS Setup
For both methods, you should set up a reverse proxy (such as Nginx or Caddy) to expose port `8000` to the internet via a custom domain. Always secure your domain with an SSL certificate (e.g., Let's Encrypt) to ensure your sync traffic is encrypted.
