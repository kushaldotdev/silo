<p align="center">
  <img src="docs/silo-logo.png" alt="Silo Logo" width="110" />
</p>

<h1 align="center">Silo</h1>

<p align="center">
  <strong>Your private, offline-first media vault for Android.</strong><br/>
  Download YouTube videos and audio locally, organize them into folders, and play anywhere — no ads, no algorithms, no internet required.
</p>

---

## What Silo Does

- **Download & Extract:** Save YouTube videos, audio tracks, playlists, and channel uploads locally via `NewPipeExtractor` with configurable quality and concurrency.
- **Offline Playback:** Full video and background audio playback powered by ExoPlayer, with resume positions (`Continue watching`) and watch history.
- **Organize Your Way:** Group media into folders, playlists, channels, and favorites, with search, filters, and watch statistics.
- **Extract Audio On-Device:** Convert downloaded videos to standalone audio files anytime.
- **Custom Dark Themes:** Switch live between curated palettes (*Rosewood*, *Graphite Coral*, *Graphite Amber*, *Ink Teal*, *Ink Sky*, *Warm Ember*, *Obsidian Sage*).
- **Backup & Optional Sync:** Export/import full or metadata-only ZIP backups, or optionally self-host the included FastAPI sync server to sync watch history and subscriptions across devices.

---

## Screenshots

<table>
  <tr>
    <td align="center"><strong>Home</strong></td>
    <td align="center"><strong>Collections</strong></td>
    <td align="center"><strong>Downloads</strong></td>
    <td align="center"><strong>Settings</strong></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/home.png" alt="Home tab" width="210" /></td>
    <td><img src="docs/screenshots/collections.png" alt="Collections tab" width="210" /></td>
    <td><img src="docs/screenshots/downloads.png" alt="Downloads tab" width="210" /></td>
    <td><img src="docs/screenshots/settings.png" alt="Settings tab" width="210" /></td>
  </tr>
</table>

---

## Getting Started

1. Download the latest signed APK from **GitHub Releases** and install it on your Android device.
2. Paste any YouTube video, playlist, or channel URL on the **Home** tab and tap **Extract** to stream or download locally.
3. *(Optional)* To sync watch history and subscriptions across devices, deploy `sync-server/` on your own VPS — see [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

---

## Documentation

- [Development, Building & Sync Server Setup](docs/DEVELOPMENT.md)
- [Testing & Driving the App on an Emulator](docs/TESTING.md)
