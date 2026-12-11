# AGENTS.md

Guidance for AI coding agents (Claude Code, Codex, and others) working in this repository. Task-specific playbooks live in `.agents/skills/` (mirrored for Claude Code in `.claude/skills/`; keep both in sync).

**Releases:** use the `kidovid-release-notes` skill to write human-friendly notes for Play and GitHub.

**Code style:** write code a human can read and maintain. Follow the `kidovid-readable-code` and `kidovid-dry-and-named-constants` skills (no duplicated rules, no magic numbers) on every change, run `kidovid-pre-commit-verify` before committing (it includes the `scripts/` checks), keep tests honest with `kidovid-test-integrity`, and use `kidovid-split-commits` to commit large changes as small logical commits.

## Project

Kids Friendly Video Player (`com.kidovid.offlinevideoplayer`) — an Android app for browsing and playing local/offline video files with a kid-safe UI and parental controls (folder-scoped library, parental lock, daily time limits, hidden folders/videos, fully free: no ads, no purchases, no billing code).

Single Gradle module: `:app`. Kotlin + Jetpack Compose, Hilt for DI, Room for persistence, Media3/ExoPlayer for playback, Coil for thumbnails.

## Commands

Windows: use `gradlew.bat`. CI (`.github/workflows/android.yml`) runs on JDK 21 and builds with `./gradlew assembleDevDebug`.

```bash
# Build
./gradlew.bat :app:assembleDevDebug       # debug APK, dev flavor (applicationId suffix .dev)
./gradlew.bat :app:assembleDevRelease     # release APK, dev flavor (minified, R8)
./gradlew.bat :app:assembleProdRelease    # release APK, prod flavor (Play Store build)

# Static analysis (findings already in app/detekt-baseline.xml are ignored)
./gradlew.bat :app:detekt

# Unit tests (JVM, no emulator needed)
./gradlew.bat :app:testDevDebugUnitTest
./gradlew.bat :app:testDevDebugUnitTest --tests "com.kidovid.offlinevideoplayer.presentation.player.VideoPlayerViewModelTest"

# Install to a running emulator/device
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"   # PowerShell path; adjust for your SDK location
& $adb install -r "app\build\outputs\apk\dev\debug\KidoVid-v<version>-dev-devDebug.apk"
```

There are two product flavors (dimension `"version"`): `prod` and `dev` (`dev` adds `.dev` to the applicationId and sets `BuildConfig.IS_TEST_MODE = true`). Most local iteration should target the `dev` flavor so it can be installed alongside a Play Store `prod` build.

Static analysis: `:app:detekt` (default rules plus `app/detekt-baseline.xml` for existing findings) and Android Lint; `lintVital<Variant>` runs automatically as part of `assemble<Variant>Release` and will fail the build on lint errors (not just warnings).

## Architecture

Package root: `com.kidovid.offlinevideoplayer`, under `app/src/main/java/com/kidovid/offlinevideoplayer/`.

- **`presentation/main`** — `MainActivity` + `MainViewModel`. The home screen: video grid grouped into categories (folders become categories), permission/folder-picker flow, sleep timer, parental gate entry point, Play Age Signals gating for content visibility.
- **`presentation/player`** — `VideoPlayerActivity` + `VideoPlayerViewModel`. ExoPlayer-based playback screen. Receives the `VideoItem` to play and a `playlist_paths` list via Activity Intent extras, which `SavedStateHandle` picks up automatically (see gotcha below).
- **`presentation/settings`** — `SettingsActivity` + `SettingsViewModel`. Folder management, usage stats, feature toggles.
- **`presentation/components`** — shared Compose UI: `VideoCard`, `VideoOverlay`, `ParentalLockDialog` (math-problem gate with escalating lockout), `KidsTopBar`.
- **`presentation/util`** — small cross-Activity extensions (`hideSystemBars()`, `showFavoriteLimitReachedToast()`) shared by `MainActivity` and `VideoPlayerActivity`.
- **`data/local`** — `VideoDatabase` (Room): `VideoEntity` (`videos` table) and `UsageEntity` (`usage_stats` table) plus their DAOs, all in one file. Migrations are defined inline in `VideoDatabase.getDatabase()`.
- **`data/repository`** — `VideoRepository` (domain interface, in `domain/repository`) + `VideoRepositoryImpl`, sitting between DAOs and ViewModels; owns the free-tier favorite-limit check (`toggleFavoriteWithLimit`).
- **`data/scanner`** — `VideoScanner`: walks user-selected folders (both SAF `content://` tree URIs and, pre-API 30, legacy `File` paths), generates thumbnails via `MediaMetadataRetriever` with brightness-based frame selection (`isBitmapMeaningful`), and emits `ScanUpdate` progress through a `Flow` that `MainViewModel` collects directly (there is no separate background `WorkManager` worker — a prior duplicate-scan worker was removed).
- **`data/manager`** — singletons for cross-cutting concerns: `SettingsManager`/Impl (SharedPreferences-backed settings/folders), `ProgressManager` (per-video playback position), `UsageManager` (watch-history writes), `TimeLimitManager` (daily screen-time tracking, saved every minute on the monotonic clock, ref-counts concurrent foreground Activities via `startTracking()`/`stopTracking()`), `AgeSignalsManager`/Impl (Play Age Signals API).
- **`domain/model`** — `VideoItem` (`@Parcelize` data class passed between Activities), `VideoCategory`.
- **`di`** — Hilt modules (`AppModule`).
- **`ui/theme`** — `KidsFriendlyVideoPlayerTheme` with `ThemeMode` (`COLOR`, `DARK`, `LIGHT`, `OLED` — all themes are available to everyone).
- **`App.kt`** — `@HiltAndroidApp` Application; also implements `Configuration.Provider` for Hilt-injected `WorkManager` workers (the manifest disables WorkManager's default auto-initializer accordingly — see `AndroidManifest.xml`'s `androidx.startup.InitializationProvider` override) and `ImageLoaderFactory` for Coil (video-frame thumbnails, disk+memory cache tuned in `App.kt`).

### Gotchas specific to this codebase

- **Room schema changes require a version bump + migration, always.** `@Entity`/`@Index` annotations must stay in sync with an explicit `Migration` in `VideoDatabase.getDatabase()` — adding an `@Index` or changing a column's default without bumping `version` and adding the matching `CREATE INDEX`/`ALTER TABLE` will pass compilation but throw `IllegalStateException: Migration didn't properly handle...` at runtime on any device with an existing DB. `fallbackToDestructiveMigration` does **not** cover this case (same version, mismatched schema).
- **ViewModel state seeded from `SavedStateHandle` must be synchronous.** `VideoPlayerViewModel` used to set `currentVideo` only inside `init { viewModelScope.launch { ... } }`; the first Compose frame would see `currentVideo == null` before the coroutine resolved, tripping VideoPlayerActivity's "no video → finish()" guard. Any `PlayerUiState`/similar initial value that gates UI must be populated in the `MutableStateFlow`'s initial value, not deferred into a launched coroutine.
- Both `MainActivity` and `VideoPlayerActivity` call `TimeLimitManager.startTracking()`/`stopTracking()` in `onStart`/`onStop`; the manager ref-counts `activeActivities` across both screens rather than each screen tracking independently.
