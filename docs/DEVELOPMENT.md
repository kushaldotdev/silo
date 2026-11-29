# Silo — Development & Self-Hosting Guide

For UI testing and emulator driving instructions, see [TESTING.md](TESTING.md).

---

## Developer & Agent Onboarding (WSL)

For full agent rules, git workflow, and testing requirements, read [`../AGENTS.md`](../AGENTS.md) and [`TESTING.md`](TESTING.md).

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

This project uses Gradle. On Windows, use `gradlew.bat` or `build-debug.bat` / `build-release.bat` in the root directory.

### Debug Build
```cmd
.\gradlew.bat :app:assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

### Release Build
```cmd
.\gradlew.bat :app:assembleRelease
```
Output (unsigned): `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## GitHub Release & APK Signing

Android requires all APKs to be digitally signed with a certificate before they can be installed.

1. **Generate a Keystore:** Use Android Studio's **Generate Signed APK** wizard or `keytool` to create a `.jks` keystore file.
2. **Sign the APK:** Sign `app-release-unsigned.apk` using `apksigner` (from Android SDK build-tools).
3. **Create a GitHub Release:**
   - Tag the release matching `versionName` (e.g., `v1.1.0`).
   - Upload the signed `.apk` as a release asset.
4. **Automated Publishing (Windows + GitHub CLI):**
   ```cmd
   .\publish.bat v1.1.0
   ```

---

## Hosting the Optional Sync Server (VPS)

While Silo works completely offline, you can optionally host the FastAPI sync server in `sync-server/` on a VPS to synchronize metadata (subscriptions, watch history, settings) across devices.

### Method A: Docker (Recommended)
```bash
cd sync-server
docker-compose up -d
```
Starts the sync server on port `8000`.

### Method B: Bare Metal / Systemd
```bash
cd sync-server
./deploy/setup.sh
```
Installs `uv`, sets up a dedicated user, and configures a systemd service on port `8000`.

### Reverse Proxy & SSL
Put Nginx or Caddy in front of port `8000` with an SSL certificate (e.g., Let's Encrypt) so sync traffic is encrypted.
