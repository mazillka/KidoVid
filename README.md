# Kids Friendly Video Player

A lightweight, safe, and easy-to-use Android video player designed specifically for children. This app provides a simplified interface for browsing and watching local videos while keeping parental controls in place.

## Features

- **Safe Browsing**: Simple, colorful UI built with Jetpack Compose, optimized for kids.
- **Parental Lock**: Secure access to settings via a numeric parental gate with dynamic problem refreshing.
- **Full-Page Settings**: Comprehensive settings screen for folder management, appearance, and timer.
- **Folder Management**: Parents can select specific folders from device storage to include in the app.
- **Smart Categorization**: Automatically organizes videos into categories like Shows, Music, Learning, and Explore based on folder names.
- **Auto-Saving**: All settings persist immediately as they are changed.
- **Reactive Scanning**: The video library automatically refreshes when folders or premium status change, with a visual loading indicator.
- **Premium Features**: 
    - Unlimited video library (free limit: 7 videos).
    - Unlimited favorites (free limit: 3 favorites).
    - Sleep Timer for automatic app closing.
    - Exclusive Premium Themes (Dark, Light, OLED, and Color).
- **Seamless Playback**: 
    - Auto-plays the next video in the playlist.
    - Remembers playback progress for every video.
    - Custom kid-friendly player controls.
- **Optimized for Performance**: Specially tuned for low-end hardware with memory-efficient image loading and optimized video buffering.
- **No distractions**: Clean interface focused entirely on the content.

## Technical Highlights

- **UI Framework**: Jetpack Compose
- **Video Engine**: Android Media3 (ExoPlayer)
- **Database**: Room Persistence Library for tracking progress and metadata.
- **Image Loading**: Coil with Video Frame Decoder for high-quality video previews.
- **Architecture**: Modern Android development practices with Coroutines and Flow.
- **KSP**: Uses Kotlin Symbol Processing for efficient code generation.

## Getting Started

1. Clone the repository.
2. Open the project in Android Studio (Ladybug or newer recommended).
3. Build and run the app on an Android device (API 24+).
4. On first launch, grant storage permissions.
5. Access **Settings** (via the gear icon and parental lock) to add your video folders.

## Controls

- **Home Screen**: Browse videos by category or view all videos in a shuffled grid.
- **Player**: Tap the screen to show/hide controls.
- **Settings**: Manage source folders and customize grid layout (columns for portrait/landscape).

## License

This project is open source. Check the LICENSE file for details.
