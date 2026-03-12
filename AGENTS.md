# AGENTS.md — MusicMeow

## Project Overview

Android music tag editor app built with Jetpack Compose + Material3.
Single-activity, single-module, single-ViewModel architecture.
Namespace: `moe.lyniko.musicmeow`

## Build Commands

```bash
# Debug build (default flavor — includes MANAGE_EXTERNAL_STORAGE)
./gradlew :app:assembleDefaultDebug

# Play flavor (no all-files-access, for Google Play)
./gradlew :app:assemblePlayDebug

# Install to device over ADB
adb devices
# If there is only one device connected, use this device; else if no device is connected, try connecting with:
# adb connect 192.168.31.136
adb install -r app/build/outputs/apk/default/debug/app-default-debug.apk

# Full build + install shortcut
./gradlew :app:assembleDefaultDebug && adb connect 192.168.31.136 && adb install -r app/build/outputs/apk/default/debug/app-default-debug.apk
```

## Test Commands

```bash
# Unit tests
./gradlew :app:testDefaultDebugUnitTest

# Single unit test class
./gradlew :app:testDefaultDebugUnitTest --tests "moe.lyniko.musicmeow.ExampleUnitTest"

# Instrumented tests (requires connected device)
./gradlew :app:connectedDefaultDebugAndroidTest
```

Note: Only scaffold tests exist. No real test coverage.

## Build Variants

Two product flavors (dimension: `distribution`):
- `default` — `HAS_ALL_FILES_ACCESS = true`, adds `MANAGE_EXTERNAL_STORAGE` permission
- `play` — `HAS_ALL_FILES_ACCESS = false`, for Google Play compliance

Build types: `debug`, `release` (release has no minification)

## Project Structure

```
app/src/main/java/moe/lyniko/musicmeow/
  MainActivity.kt                          # Entry point (ComponentActivity + setContent)
  compose/
    MusicTagApp.kt                         # All Compose UI (screens, dialogs, composables)
    MusicTagViewModel.kt                   # ViewModel, state, SharedPreferences persistence
    data/
      DeviceMusicRepository.kt             # MediaStore queries, jaudiotagger file I/O
    model/
      MusicTagModels.kt                    # Data classes, enums, sealed interfaces
    theme/
      Color.kt, Theme.kt, Type.kt         # Material3 theming
  ui/                                      # Legacy View-based fragments (UNUSED, ignore)
```

## Architecture

- Single `ComponentActivity` calls `setContent { MusicTagApp() }`
- `MusicTagViewModel` (AndroidViewModel) holds `StateFlow<MusicTagUiState>`
- UI observes state via `collectAsStateWithLifecycle()`
- Screen navigation: `var screen by rememberSaveable { mutableStateOf(AppScreen.Home) }` (no Navigation Compose for top-level routing)
- Persistence: `SharedPreferences` with `KEY_*` constants in ViewModel companion object
- Two-phase loading: initial load reads MediaStore metadata only; file tags (jaudiotagger) loaded on-demand when user opens song detail
- Cover art in lists: loaded from `content://media/external/audio/albumart/<albumId>` via ContentResolver, NOT from file tags
- No external image loading library — uses `BitmapFactory` + `ContentResolver` + custom `CoverBitmapCache` (LRU)

## Code Style

### Kotlin Conventions
- `kotlin.code.style=official` (in gradle.properties)
- JVM target: 11
- No ktlint, detekt, or spotless configured

### Naming
- Classes/Composables: `PascalCase` — `SongItem`, `HomeScreen`, `CoverThumb`
- Functions: `camelCase` — `loadSongsMetadataOnly`, `enrichSongTag`
- Variables/properties: `camelCase` — `supportedAudioExtensions`, `coverArtBytes`
- Constants (companion object): `SCREAMING_SNAKE_CASE` — `PREFS_NAME`, `KEY_BOOKMARKS`
- Top-level constants: `SCREAMING_SNAKE_CASE` — `KEEP_VALUE`
- Enum values: `PascalCase` — `FollowSystem`, `TitleAsc`, `DateModifiedNewest`
- Composable functions: `PascalCase` (Compose convention)

### Imports
- No wildcard imports
- No blank lines between import groups
- Ordering: `android.*` → `androidx.*` → `kotlinx.*` → project (`moe.lyniko.*`) → `java.*` → third-party (`org.jaudiotagger.*`)

### Error Handling
- Prefer `runCatching { }.getOrNull()` / `.onSuccess { }.onFailure { }` over try-catch
- Surface errors to UI via `showMessage(msg)` → `snackbarMessage` in `MusicTagUiState`
- Custom exception: `WritePermissionRequiredException` for MediaStore write access
- Walk cause chain with helper functions (`findWritePermissionError`, `isWriteAccessError`)

### State Management
- Immutable `data class` state with `copy()` for updates
- `_uiState.update { state -> state.copy(...) }` pattern (MutableStateFlow)
- `sealed interface` for discriminated unions (`PendingWriteAction`)
- `enum class` with properties for typed options

### Compose Patterns
- `@OptIn(ExperimentalMaterial3Api::class)` on composables using experimental M3 APIs
- `produceState` for async bitmap loading
- `rememberSaveable` for surviving config changes
- `LazyColumn` with `items(key = ...)` for stable list identity
- `PullToRefreshBox` for pull-to-refresh (uses `isRefreshing` for user-initiated, `isLoading` for general)
- `BackHandler` for custom back navigation
- `rememberLauncherForActivityResult` for permission/file picker flows

### Kotlin Idioms
- `ifBlank { }`, `ifEmpty { }`, `orEmpty()` over null checks where possible
- `coerceAtLeast()`, `coerceIn()` for numeric bounds
- `buildString { }`, `buildList { }` for construction
- `withContext(Dispatchers.IO)` for I/O coroutines, `Dispatchers.Default` for CPU work
- Named lambda parameters: `{ song -> ... }` not `{ it.something }` when non-trivial
- Extension functions for domain logic (`AudioFile.ensureWritableTag()`, `SongItem.mediaStoreUri()`)

## Dependencies

Key libraries:
- **Compose BOM** 2024.10.01 (Material3, icons-extended, lifecycle-viewmodel-compose)
- **jaudiotagger** 3.0.1 — audio file tag reading/writing
- **JUnit 4** — unit tests
- **Espresso** — instrumented tests

No Coil/Glide used at runtime (dependency declared but unused). No Hilt/Dagger.

## Important Notes for Agents

1. **User language**: The developer communicates in Chinese. Respond in Chinese for explanations, but keep all code and comments in English.
2. **Always build after changes**: Run the full build+install command to verify on device.
3. **No image loading library**: All bitmap loading is manual via `BitmapFactory`/`ContentResolver`. Do not introduce Coil or Glide.
4. **Large files**: `MusicTagApp.kt` is 3700+ lines. Be precise with edit locations.
5. **Legacy `ui/` package**: Ignore the Fragment-based code in `ui/` — it's unused template scaffolding.
6. **Two-phase loading**: `loadSongsMetadataOnly()` for lists (fast), `enrichSongTag()` for detail view (reads file). Don't call `loadSongs()` for initial load.
7. **SharedPreferences**: All settings persisted via `SharedPreferences` with `KEY_*` constants. Use `encodeList`/`decodeList` for ordered collections.
8. **No CI/CD**: No pipelines configured. Build verification is manual.
