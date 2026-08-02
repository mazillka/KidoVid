# Kids Friendly Video Player

A lightweight, safe, and easy-to-use Android video player designed specifically for children. This app provides a simplified interface for browsing and watching local videos while keeping parental controls in place.

## Features

- **Meaningful Previews**: Smart frame-selection logic skips black screens and intro logos to find recognizable content for thumbnails. Includes an `isBitmapMeaningful` brightness-detection algorithm.
- **Kid-Intuitive UI**: Playful "Play" icons on every video card and a colorful interface optimized for small hands.
- **Smart Navigation**: Automatically scrolls back to the beginning whenever you switch categories or refresh the "All" list.
- **Safe Browsing**: Simplified, ad-free interface built with Jetpack Compose.
- **Parental Lock**: Secure access to settings via a numeric parental gate with dynamic problem refreshing and an escalating lockout after repeated wrong answers.
- **Screen Time Limits**: Parents can set a daily time limit; playback is blocked once the limit is reached and resets automatically the next day.
- **Hidden Content**: Parents can hide specific folders or individual videos from the browsing grid without deleting them.
- **Folder Management**: Parents can select specific folders from device storage. Subfolders are automatically turned into categories.
- **Alphabetical Organization**: Automatically sorts your custom video categories alphabetically for easier navigation.
- **Random "All" Mode**: A dedicated "All" category that shuffles your entire library every time you visit, keeping the content fresh for kids.
- **Reactive Scanning**: The video library automatically refreshes when folders change, featuring a visual progress indicator.
- **Premium Features**: 
    - Unlimited video library (free limit: 10 videos).
    - Unlimited favorites (free limit: 3 favorites).
    - Sleep Timer for automatic app closing.
    - Exclusive Premium Themes (Dark, Light, OLED, and Color).
- **Seamless Playback**: 
    - Auto-plays the next video in the playlist.
    - Remembers playback progress for every video.
    - Custom kid-friendly player controls.

## Technical Highlights

- **UI Framework**: Jetpack Compose
- **Video Engine**: Android Media3 (ExoPlayer)
- **Database**: Room Persistence Library for tracking progress, metadata, and favorites.
- **Smart Thumbnails**: Custom logic using `MediaMetadataRetriever` with multi-frame sampling and brightness analysis.
- **Image Loading**: Coil with optimized memory and disk caching for smooth scrolling.
- **Architecture**: MVVM (Compose UI → Hilt `ViewModel`s → repository layer → Room/managers), Coroutines and StateFlow throughout.
- **Dependency Injection**: Hilt.

## Getting Started

1. Clone the repository.
2. Open the project in Android Studio (Ladybug or newer recommended).
3. Build and run the app on an Android device (API 24+).
4. On first launch, grant storage permissions.
5. Access **Settings** (via the gear icon and parental lock) to add your video folders.

## Development

The app has two product flavors: `dev` (applicationId suffix `.dev`, for local development/testing alongside a Play Store install) and `prod` (release build).

```bash
./gradlew assembleDevDebug        # debug build
./gradlew testDevDebugUnitTest    # unit tests
```

## Google Play deployment

Run the **Deploy to Google Play** workflow manually from GitHub Actions. It builds a
signed `prodRelease` app bundle and uploads it to either internal testing or the
standard closed-testing track (`alpha`); internal testing is the default. The workflow
does not permit open-testing or production deployments.

Create a GitHub environment named `google-play` and add these secrets:

- `ANDROID_KEYSTORE_BASE64`: the upload keystore encoded as Base64.
- `ANDROID_KEYSTORE_PASSWORD`: the keystore password.
- `ANDROID_KEY_ALIAS`: the upload-key alias.
- `ANDROID_KEY_PASSWORD`: the upload-key password.
- `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON`: the complete Google service-account JSON key.

On Windows PowerShell, encode the keystore with:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload-keystore.jks"))
```

Enable the Google Play Android Developer API, invite the service-account email in
Play Console under **Users and permissions**, and grant it release access to KidoVid.
The app package must already exist in Play Console before the first automated upload.

## Controls

- **Home Screen**: Browse videos by alphabetical category or use the "All" (sun icon) for a random shuffle.
- **Player**: Tap the screen to show/hide controls.
- **Settings**: Manage source folders, toggle random previews, and customize grid layouts.

## License

This project is open source. Check the LICENSE file for details.
