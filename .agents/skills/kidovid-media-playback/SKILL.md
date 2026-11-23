---
name: kidovid-media-playback
description: Build, debug, or refactor KidoVid video playback with Android Media3 and ExoPlayer. Use for VideoPlayerActivity, VideoPlayerViewModel, playlists, next-video behavior, progress saving, controls, casting, lifecycle handling, MediaStore or content URIs, and playback state. Use kidovid-startup-crash when the player Activity immediately exits because initial state is missing.
---

# KidoVid Media Playback

Preserve reliable playback, progress, and lifecycle behavior across local files, SAF content, playlists, and casting.

## Trace the playback path

1. Inspect the worktree and read `AGENTS.md`.
2. Find the player Activity, ViewModel, progress path, and relevant manager methods. Trace callers and consumers (call-graph tooling if available, otherwise grep) before changing intent extras or player state.
3. Follow the complete path from `VideoItem` and `playlist_paths` intent extras through `SavedStateHandle`, `PlayerUiState`, Media3 setup, progress persistence, and next-video selection.
4. Determine whether the issue belongs to UI controls, ViewModel state, ExoPlayer lifecycle, URI access, repository data, casting, or Activity navigation before editing.

## Preserve playback invariants

- Populate `currentVideo` synchronously in the initial state when it is required by the first frame.
- Keep playlist ordering and current-item identity deterministic. Handle missing, deleted, inaccessible, and last-item cases explicitly.
- Save progress at lifecycle and transition boundaries without blocking the main thread or writing duplicate terminal state.
- Balance player creation, listener registration, pause or resume, and release across Activity lifecycle events.
- Preserve `TimeLimitManager.startTracking()` and `stopTracking()` reference counting.
- Keep favorite limits, usage recording, sleep timer behavior, and parental restrictions connected to their existing managers or repository.
- Preserve both `content://` and supported file paths. Do not convert persisted SAF access into transient file assumptions.
- Keep custom controls and cast behavior synchronized with actual player state rather than optimistic UI-only state.

## Verify

1. Add or update `VideoPlayerViewModelTest` coverage for initial video, missing extras, playlist transitions, and progress behavior affected by the change.
2. Run:

   ```powershell
   .\gradlew.bat :app:testDevDebugUnitTest --tests "com.kidovid.offlinevideoplayer.presentation.player.VideoPlayerViewModelTest"
   .\gradlew.bat :app:testDevDebugUnitTest
   .\gradlew.bat :app:assembleDevDebug
   ```

3. On a device, test pause and resume, background and foreground, seek and progress restoration, next video, the last playlist item, unavailable media, orientation or recreation, sleep timer, and casting when relevant.
4. Filter logcat for Media3, Activity, and application exceptions. Report which lifecycle and media-source cases were actually exercised.
