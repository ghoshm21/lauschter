# App architecture

App **Lauschter** (Luxembourgish for "listen"), package `io.github.ghoshm21.lauschter` (renamed from `com.m7.audiobookplayer` in v0.4.0). Kotlin, Jetpack Compose (BOM 2025.10.01), Media3 1.8.0, AGP 8.13.2, Gradle 8.14.3, Kotlin 2.2.21, minSdk 21, compileSdk/targetSdk 36. Current version **0.5.0** (versionCode 10): one APK for the M11S (Android 10) and modern phones/tablets (Android 11–16).

## Files

| File | Role |
|---|---|
| `data/Library.kt` | Models (`AudioPart` with a `uri`, `Book` = story, `Category`, `ImageRef` cover candidates, `Library`), `LibrarySource` (folder listing: `Node`s with id/name/size/modified/uri) and `FileSource` (plain files), `LibraryScanner` (folder rules, works on any source), `NaturalOrder`, storage roots for the legacy picker |
| `data/DocumentSource.kt` | `LibrarySource` over a folder-picker tree (Android 11+): one `DocumentsContract` child query per folder |
| `data/DocumentPaths.kt` | Turns picker document ids into path-like ids (`primary:X` → `/storage/emulated/0/X`, `ABCD-1234:X` → `/storage/ABCD-1234/X`), so story ids and bookmarks match 0.4.0; display names for the folder |
| `data/Titles.kt` | Display-title cleanup (never renames files) |
| `data/Search.kt` | Story search: every query word must appear in the title or category; case/accent-insensitive; title-start matches first |
| `data/LibraryCache.kt` | Saves/loads the last scan as `files/library.json` (format v2: part uris, cover candidate lists); `loadKnownParts()` reads part lengths from any older format; `readDurationMs(context, uri)` |
| `data/AppPrefs.kt` | SharedPreferences: library root, folder-picker tree uri (Android 11+), current story, speed, per-story progress |
| `data/CoverLoader.kt` | Cover art decode + LRU cache (max 2 decodes at once); folder images cached once per image; reads file:// and content:// uris through the content resolver |
| `data/CoverFiles.kt` | Which images in a folder can be a cover: skips macOS `._*` files; cover → folder → front → poster, then natural order |
| `playback/SleepTimer.kt` | Sleep timer rules (deadline, early alarm, cancel when it ran out while paused), unit-tested with a fake clock |
| `playback/PlaybackService.kt` | `MediaSessionService` + ExoPlayer: background playback, notification, hardware buttons, saving position, sleep timer; `MediaIds` |
| `ui/MainViewModel.kt` | App state, navigation stack, scanning, duration loading, playback commands, error messages |
| `ui/SearchScreen.kt` | Search box + results (all stories from Home's 🔍, one category from the category's 🔍) |
| `ui/HomeScreen.kt`, `CategoryScreen.kt`, `BookScreen.kt`, `PlayerScreen.kt`, `FolderPickerScreen.kt` (Android ≤ 10), `FolderAccessScreen.kt` (Android 11+, system folder picker) | Screens; Home uses an adaptive grid and the player a max width of 600 dp for tablets |
| `ui/Common.kt` | Theme (dark, amber accent), covers/placeholder tiles, time formatting, extra icons |
| `MainActivity.kt` | Edge-to-edge, permissions (storage only on ≤ 10, notifications once on 13+), routing |

## Key mechanisms

- **Navigation**: a simple back stack of `Route`s in the view model (Home → Category → Book → NowPlaying; Setup).
- **Progress**: saved per story id (= the story folder's absolute path, or the file path for a single-file story) as `fileIndex|positionMs|finished|updatedAt`. The service saves every 10 s while playing and on pause, seek, part change and end; the view model saves before switching stories and when restarting.
- **Media item ids**: `bookId \u001F location` (a content:// or file:// uri, or a plain path from older versions), so the service knows which story a playing item belongs to. URIs are rebuilt in `onAddMediaItems` (they're stripped when sent from the controller).
- **Sleep timer**: custom session command `SLEEP_TIMER` handled in the service.
- **Start-up**: the cached library shows immediately, then a quiet rescan runs; part lengths are read in the background with `MediaMetadataRetriever` and cached.
- **Sleep timer**: owned by the playback service (deadline on the elapsed-realtime clock, so it keeps counting while the device sleeps); the app asks the service for the time left on connect and when playback starts/stops. A timer that ran out while paused is just cancelled.
- **Lists** (category, search) keep their scroll position in the view model, so Back returns to the same spot.
- **Errors**: `onPlayerError` turns ExoPlayer errors into a message (unsupported format, missing file, no permission) shown on the player screen.
- **Storage access** (0.5.0): Android 11+ uses the system folder picker (`OpenDocumentTree` + persisted read permission on the tree); no storage or media permission. If the grant is lost, the app goes to the folder screen and says so; bookmarks are kept. Android ≤ 10 reads by path with READ_EXTERNAL_STORAGE (maxSdkVersion 29); `android:requestLegacyExternalStorage="true"` is required on Android 10, or folders appear empty.
- **Adaptive icon** with a monochrome layer (themed icons on Android 13+); the old vector icon is used below Android 8.
