# Kids Friendly Video Player

[![Android CI](https://github.com/mazillka/kids-friendly-video-player/actions/workflows/android.yml/badge.svg)](https://github.com/mazillka/kids-friendly-video-player/actions/workflows/android.yml)

**Website:** https://mazillka.github.io/kids-friendly-video-player/

A lightweight, safe, and easy-to-use Android video player designed for children. It gives kids a simple, colorful way to browse and watch **local, offline** videos while parents stay in control.

<p align="center">
  <img src="docs/screenshots/home.jpg" alt="Home screen with video categories and thumbnails" width="22%">
  <img src="docs/screenshots/player.jpg" alt="Video player with controls and more videos" width="22%">
  <img src="docs/screenshots/parental-gate.jpg" alt="Parental gate math question" width="22%">
  <img src="docs/screenshots/settings.jpg" alt="Settings screen" width="22%">
</p>

> Screenshots use *Big Buck Bunny* (© Blender Foundation, [CC BY 3.0](https://creativecommons.org/licenses/by/3.0/)) and a sample jellyfish clip from [test-videos.co.uk](https://test-videos.co.uk).

## Features

- **Meaningful previews:** smart frame selection skips black screens and intro logos so thumbnails show recognizable content (`isBitmapMeaningful` brightness check).
- **Kid-friendly UI:** playful play buttons, big touch targets, and a colorful ad-free interface built with Jetpack Compose.
- **Folders become categories:** parents pick folders on the device; subfolders turn into categories, sorted alphabetically.
- **Category pictures:** choose an image for each category, shown on its button in the top bar.
- **Random "All" mode:** a sun-icon category that reshuffles your whole library every time.
- **Re-create thumbnails:** one tap in Settings → Cache Management regenerates every video preview. The refresh button also rebuilds missing ones.
- **Parental gate:** settings are protected by a multiplication question with a new problem each time and an escalating lockout after wrong answers.
- **Daily screen-time limit:** playback stops when the limit is reached and resets the next day. The limit cannot be reset by changing the phone's clock.
- **Hidden content:** hide whole folders or single videos without deleting them.
- **Seamless playback:** auto-plays the next video, remembers progress for every video, and has simple kid-friendly controls. Watch statistics count only time a video is actually playing.
- **Reactive scanning:** the library refreshes when folders change, with a progress indicator. Removing a folder removes its videos.
- **Languages:** English, Spanish, Ukrainian, and Russian.

### Completely free

Every feature is free for everyone: unlimited videos and favorites, the daily screen-time limit, the sleep timer and the Dark, Light and OLED themes. No ads, no purchases. If you enjoy it, you can [support development on Ko-fi](https://ko-fi.com/mazillka).

The [privacy policy](https://mazillka.github.io/kids-friendly-video-player/privacy-policy/) says exactly what the app does and does not collect.

<p align="center">
  <img src="docs/screenshots/settings-tools.jpg" alt="Settings: category images and cache tools" width="30%">
</p>

## Technical highlights

- **UI:** Jetpack Compose with Material 3.
- **Playback:** Android Media3 (ExoPlayer).
- **Storage:** Room for metadata, progress, favorites, and usage statistics.
- **Thumbnails:** `MediaMetadataRetriever` with multi-frame sampling and brightness analysis, loaded with Coil.
- **Architecture:** MVVM. Compose UI → Hilt `ViewModel`s → repositories → Room and managers, using Coroutines and `StateFlow`.
- **Dependency injection:** Hilt.
- **Age signals:** the Play Age Signals API. Google Play Billing code remains from the old Premium tier but is no longer used.

See [AGENTS.md](AGENTS.md) for a package-by-package architecture guide and codebase gotchas.

## Getting started

1. Clone the repository.
2. Open it in the latest stable Android Studio (JDK 17 or newer).
3. Run the `devDebug` variant on a device or emulator (Android 7.0 / API 24 or newer).
4. On first launch, allow access to videos, then choose a folder. Subfolders become categories.
5. Open **Settings** with the gear icon and answer the parental question to manage folders and controls.

## Development

The app has two product flavors: `dev` (applicationId suffix `.dev`, test mode, installs next to a Play Store build) and `prod` (the Play Store build).

```bash
./gradlew testDevDebugUnitTest lintDevDebug assembleDevDebug   # the full local check
./gradlew assembleProdRelease                                  # release APK (signed only when keystore env vars are set)
```

Continuous integration runs the same checks on every push and pull request to `main` and `staging`. See [CONTRIBUTING.md](CONTRIBUTING.md) for the workflow and [docs/RELEASING.md](docs/RELEASING.md) for releases.

## Controls

- **Home:** browse by category, or use "All" for a random shuffle.
- **Player:** tap the screen to show or hide controls and the "More videos" list.
- **Settings:** manage folders, parental controls, appearance, category pictures, and cache.

## Contributing and changes

- [CONTRIBUTING.md](CONTRIBUTING.md): how to build, test, and submit changes.
- [CHANGELOG.md](CHANGELOG.md): what changed in each release.
- [docs/RELEASING.md](docs/RELEASING.md): how releases to Google Play and GitHub work.

## License

Proprietary software. Copyright © 2026. All rights reserved. This is not open-source software. See [LICENSE](LICENSE) for the terms, and [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) for the licenses of the libraries it uses.
