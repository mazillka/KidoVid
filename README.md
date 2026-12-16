<h1 align="center">KidoVid</h1>

<p align="center">
  <b>A safe, colorful video player for kids, with the controls parents want.</b><br>
  Watch local, offline videos. No ads, no purchases, no accounts, no internet needed.
</p>

<p align="center">
  <a href="https://github.com/mazillka/KidoVid/actions/workflows/android.yml"><img alt="Android CI" src="https://github.com/mazillka/KidoVid/actions/workflows/android.yml/badge.svg"></a>
  <a href="https://github.com/mazillka/KidoVid/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/mazillka/KidoVid?label=release"></a>
  <img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white">
  <img alt="Android TV" src="https://img.shields.io/badge/Android-TV-4285F4?logo=androidtv&logoColor=white">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="Free, no ads" src="https://img.shields.io/badge/price-free%2C%20no%20ads-brightgreen">
  <img alt="License: proprietary" src="https://img.shields.io/badge/license-proprietary-lightgrey">
</p>

<p align="center">
  <a href="https://mazillka.github.io/KidoVid/">Website</a> ·
  <a href="https://play.google.com/store/apps/details?id=com.kidovid.offlinevideoplayer">Google Play</a> ·
  <a href="CHANGELOG.md">What's new</a> ·
  <a href="https://mazillka.github.io/KidoVid/privacy-policy/">Privacy policy</a> ·
  <a href="https://ko-fi.com/mazillka">Support on Ko-fi</a>
</p>

<p align="center">
  <img src="docs/screenshots/home.jpg" alt="Home screen with video categories and thumbnails" width="22%">
  <img src="docs/screenshots/player.jpg" alt="Video player with controls and more videos" width="22%">
  <img src="docs/screenshots/parental-gate.jpg" alt="Parental gate math question" width="22%">
  <img src="docs/screenshots/settings.jpg" alt="Settings screen" width="22%">
</p>

> Screenshots use *Big Buck Bunny* (© Blender Foundation, [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/)) and a sample jellyfish clip from [test-videos.co.uk](https://test-videos.co.uk).

## Why KidoVid

Most kids' video apps stream from the internet, show ads, or let a child wander to content they shouldn't see. KidoVid plays **only the videos a parent picks on the device**, in a simple interface a small child can use alone, and keeps every setting behind a parental gate.

| For kids | For parents |
|---|---|
| Big, colorful buttons and category pictures | Choose exactly which folders appear |
| Previews that show real scenes, not black frames | Settings locked behind a gate (math question or your own PIN) |
| One tap to play, next video starts on its own | Daily watch-time limit, with a heads-up before it ends |
| Pick up where you left off | Hide folders or single videos without deleting them |
| A random "All" mode that reshuffles the library | Works fully offline, with no ads and no tracking |

## Features

### Watching
- **Meaningful previews.** Smart frame selection skips black screens and intro logos so thumbnails show recognizable content.
- **Folders become categories.** Pick folders on the device and each subfolder becomes a category, sorted alphabetically. Give each category its own picture.
- **Random "All" mode.** A sun-icon category that reshuffles the whole library every time.
- **Seamless playback.** Remembers progress for every video, plays the next one automatically (switch it off in Settings), and skips a video that can't be played instead of showing a black screen.
- **Android TV.** Appears on the TV launcher and works with a remote: clear focus highlight, D-pad navigation and media keys (play/pause, next, previous, rewind, fast-forward).
- **Favorites, dark themes and eighteen languages.** Dark, Light and OLED themes, and English, Spanish, Ukrainian, Russian, French, German, Portuguese, Italian, Polish, Turkish, Dutch, Czech, Romanian, Swedish, Indonesian, Japanese, Korean and Chinese.

### Parental controls
- **Parental gate.** Settings open only after a new multiplication question, or a 4-digit PIN you set yourself. Wrong answers trigger an escalating wait that survives closing and reopening the dialog.
- **Daily screen-time limit.** Playback stops when the limit is reached and resets the next day. A short heads-up appears five minutes before the end, and changing the phone's clock does not reset it.
- **Sleep timer.** Stops playback after the time you choose.
- **Hidden content.** Hide whole folders or single videos without deleting them.
- **Usage statistics.** See what was watched, counting only time a video is actually playing.

### Library and storage
- **Reactive scanning.** The library refreshes when folders change, with a progress indicator, and removing a folder removes its videos.
- **Re-create thumbnails.** One tap in Settings → Cache Management rebuilds every preview.

### Completely free
Every feature is free for everyone: unlimited videos and favorites, the time limit, the sleep timer and all themes. There are no ads and no purchases. If your family enjoys KidoVid you can [support development on Ko-fi](https://ko-fi.com/mazillka). The [privacy policy](https://mazillka.github.io/KidoVid/privacy-policy/) says exactly what the app does and does not collect.

<p align="center">
  <img src="docs/screenshots/settings-tools.jpg" alt="Settings: category images and cache tools" width="30%">
</p>

## Getting started

**As a parent**

1. Install KidoVid and allow access to videos.
2. Choose a folder. Its subfolders become categories.
3. Open **Settings** with the gear icon and answer the question (or enter your PIN) to set folders, time limit, PIN and themes.

**As a developer**

1. Clone the repository and open it in the latest stable Android Studio (JDK 21 recommended).
2. Run the `devDebug` variant on a device or emulator (Android 7.0 / API 24 or newer).

## Built with

| Area | Technology |
|---|---|
| UI | Jetpack Compose, Material 3 |
| Playback | Android Media3 (ExoPlayer) |
| Data | Room for metadata, progress, favorites and usage statistics |
| Thumbnails | `MediaMetadataRetriever` with brightness analysis, loaded with Coil |
| Architecture | MVVM: Compose UI → Hilt `ViewModel`s → repositories → Room and managers, with Coroutines and `StateFlow` |
| Dependency injection | Hilt |
| Quality | JUnit and MockK unit tests, Compose and Room instrumented tests, detekt, Android Lint |
| Age signals | Play Age Signals API |

See [AGENTS.md](AGENTS.md) for a package-by-package architecture guide and codebase gotchas.

## Development

The app has two product flavors: `dev` (applicationId suffix `.dev`, test mode, installs next to a Play Store build) and `prod` (the Play Store build).

```bash
./gradlew detekt testDevDebugUnitTest lintDevDebug assembleDevDebug   # the full local check
./gradlew connectedDevDebugAndroidTest                                # UI and Room tests on a device or emulator
./gradlew assembleProdRelease                                         # release APK (signed only when keystore env vars are set)
```

Continuous integration runs the checks on every push and pull request to `main` and `staging`, and the instrumented tests on an emulator. Releases are made by pushing a version tag.

## Project links

- [CONTRIBUTING.md](CONTRIBUTING.md): how to build, test and submit changes.
- [CHANGELOG.md](CHANGELOG.md): what changed in each release, in plain language.
- [docs/RELEASING.md](docs/RELEASING.md): how releases to Google Play and GitHub work.
- [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md): licenses of the libraries used.

## License

Proprietary software. Copyright © 2026. All rights reserved. This is not open-source software. See [LICENSE](LICENSE) for the terms.
