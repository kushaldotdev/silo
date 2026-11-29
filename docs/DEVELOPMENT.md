# Silo — Development & Self-Hosting Guide

For agent workflow & git hygiene, see [`../AGENTS.md`](../AGENTS.md). For UI testing & driving the app on an emulator, see [`TESTING.md`](TESTING.md).

---

## Fast Dev Builds & Unit Tests (WSL ext4)

```bash
scripts/dev/build.sh --abi x86_64 --offline   # fast emulator APK (use --all-abis for arm64-v8a phones)
scripts/dev/fast-test.sh <TestName>            # incremental unit test loop
```

---

## Building APKs (Windows / Legacy)

This project uses Gradle. On Windows, use `gradlew.bat` or `build-debug.bat` / `build-release.bat` in the root directory.

- **Debug:** `.\gradlew.bat :app:assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
- **Release (unsigned):** `.\gradlew.bat :app:assembleRelease` → `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## GitHub Release & APK Signing

Android requires all APKs to be digitally signed with a certificate before they can be installed.

1. **Generate a Keystore:** Use Android Studio's **Generate Signed APK** wizard or `keytool` to create a `.jks` keystore file.
2. **Sign the APK:** Sign `app-release-unsigned.apk` using `apksigner` (from Android SDK build-tools).
3. **Create a GitHub Release:** Tag the release matching `versionName` (e.g., `v1.1.0`) and upload the signed `.apk` as a release asset.
4. **Automated Publishing (Windows + GitHub CLI):** `.\publish.bat v1.1.0`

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
