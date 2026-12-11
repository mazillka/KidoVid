# Changelog

All notable changes are listed here, newest first. Versions use the build number (`versionCode`), matching the Git tag `v<number>`.

## [Unreleased]

### Added
- Settings shows the app version at the bottom.
- Screen readers now announce the player's previous, play/pause and next buttons, and the lock icon on Premium features.
- Play listing text in four languages (`docs/play-listing.md`), a feature graphic, and five captioned 1080 × 1920 promo screenshots.
- Release tags set the app's version code automatically, and release notes are uploaded to Google Play from `distribution/whatsnew/`.
- CI also builds the release variant, and Dependabot proposes weekly dependency and GitHub Actions updates.
- `THIRD_PARTY_NOTICES.md` lists the libraries bundled in the app and their licenses.

### Changed
- The app is now completely free. Unlimited videos and favorites, the sleep timer and the Dark, Light and OLED themes are unlocked for everyone, and the Premium card is gone from Settings.
- The privacy policy now lives in this repository under `docs/privacy-policy/` (published with GitHub Pages) and no longer mentions purchases.
- The Play listing text mentions the optional Ko-fi donation link.
- Removed unused resources and cleaned most lint warnings (75 down to 12).
- Internal cleanup: the video scanner is split into small steps with no duplicated file handling, and timing and size numbers have names.

## [20] - 2026-11-23

### Added
- Settings: **Re-create Thumbnails** regenerates every video preview.
- Settings: choose a **picture for each category**, shown on the category button.
- Automated releases: pushing a version tag uploads to Google Play internal testing and creates a GitHub Release.
- Continuous integration now runs unit tests, lint, and the debug build.

### Changed
- The parental gate now asks a multiplication question instead of addition.
- Updated Gradle, the Android Gradle Plugin, Kotlin, Compose, Media3, Coil, Room, and other libraries. The app now compiles against Android API 37.1.
- Free users see at most 10 videos, even if more were indexed while Premium was active.

### Fixed
- Watch statistics are credited to the video actually watched and count only time spent playing.
- The daily time limit can no longer be reset by changing the device clock, and a session that spans midnight no longer carries yesterday's time over.
- Removing a folder in Settings now removes its videos from the library.
- Rapidly tapping favorite can no longer exceed the free favorite limit.

## [19] - 2026-11-15

### Added
- A refresh button that rescans folders and regenerates missing thumbnails.
- Google Play deployment when a version tag is pushed.

## Earlier releases (July–August 2026)

- Added Ukrainian, Spanish, and Russian translations.
- Upgraded Google Play Billing to 9.1.0.
- Playback progress is stored separately from video metadata.
- Fixed player crashes and race conditions, and a database migration crash on upgrade.
- Added automated tests and the first Google Play deployment workflow.
