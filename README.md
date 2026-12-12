# Mplay — Offline Android Music Player with Fullscreen Lyrics

Mplay is a native Android offline music player (`minSdk 31`, `targetSdk 36`, Portrait-only) built with **Kotlin**, **Jetpack Compose (Material 3)**, **AndroidX Media3 ExoPlayer**, **Room**, and **DataStore Preferences**.

## Key Features

- **100% Offline & Private**: Zero `INTERNET` permission, zero analytics, zero ads, zero external APIs.
- **Local Music Library**: Scans audio via Android `MediaStore` with Songs, Albums, Artists, Search, Sorting (Title, Artist, Album, Duration), and manual Library Refresh.
- **Background Playback**: Powered by Media3 `ExoPlayer` and `MediaSessionService` with lock screen controls, media notification, shuffle, repeat (Off / One / All), and queue management.
- **Fullscreen Synchronized & Bilingual Lyrics**:
  - Priority: (1) Manual `.lrc` via Storage Access Framework, (2) Auto-matched external `.lrc`, (3) Embedded audio tags (`ID3v2 USLT/SYLT`, `FLAC/OGG Vorbis Comments`, `MP4 ©lyr`).
  - Supports standard/multiple timestamps, `[offset:]`, bilingual two-line `.lrc` (white primary + warm gold translation), Unicode/Indonesian text, tap-to-seek, manual scroll pause with "Follow Active Lyric", and Static Lyrics mode.
  - Immersive portrait Fullscreen Lyrics with adjustable font size, line spacing, and Keep Screen On setting.
- **Playlists, Favorites & Theme**: Local Room database for playlists & liked songs, plus Dark Charcoal and Pure Black AMOLED theme styles.

---

## Building APK Automatically with GitHub Actions (No PC / Android Studio Needed)

You do **not** need a PC, terminal, or `gradle-wrapper.jar` binary. Pushing this repository to GitHub automatically compiles the installable APK.

1. **Push to GitHub** (from SPCK Editor or AI Studio):
   - Initialize/commit all project files to your GitHub repository's `main` branch.
   - Ensure `.github/workflows/android.yml` is included.
2. **Trigger the Build**:
   - Every `push` to `main` triggers the workflow automatically, or open the **Actions** tab on GitHub -> **Android CI - Mplay APK** -> **Run workflow**.
3. **Download the APK**:
   - Wait for the **Build Debug APK & Run Tests** job to turn green.
   - Scroll down to **Artifacts** on the workflow run summary page.
   - Download **`Mplay-debug-apk`**, unzip it, and install `app-debug.apk` on your Android 12+ phone.

### Release Build Secrets

The workflow automatically builds **`Mplay-release-apk`** on `push` to `main` and `workflow_dispatch` when these repository secrets are configured under **Settings -> Secrets and variables -> Actions**:
- `KEYSTORE_BASE64`: Base64-encoded `.jks` / `.keystore` file
- `KEYSTORE_PASSWORD`: Keystore password
- `PASSWORD`: Key password
- `ALIAS`: Key alias in your keystore
