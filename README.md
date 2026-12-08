# Lauschter – Audiobook Player

**Lauschter** (Luxembourgish for *listen*) is a simple, offline audiobook and radio-drama player for Android. It's made for digital audio players like the **FiiO M11S**, and works on modern Android phones and tablets too (up to Android 16).

Point it at a folder of audiobooks. It shows your categories and stories with their covers, remembers exactly where you stopped in every story, and keeps playing with the screen off.

<p align="center">
  <img src="screenshots/home.png" width="18%" alt="Library: continue listening and categories">
  <img src="screenshots/category.png" width="18%" alt="A category with its stories and progress">
  <img src="screenshots/story.png" width="18%" alt="A story with its parts, Resume and Restart">
  <img src="screenshots/player.png" width="18%" alt="Now playing with speed and sleep timer">
  <img src="screenshots/search.png" width="18%" alt="Search across all stories">
</p>

*Screenshots use public-domain titles and generated covers.*

## Features

- **Your own files, fully offline.** No account, no streaming, no ads. The app doesn't even ask for internet access.
- **Library → category → story → parts.** For example *Sherlock Holmes → The Sign of Four → 8 chapters*. Covers come from the folder (`cover.jpg`), from the audio file, or are generated.
- **Remembers your place in every story,** down to the second. Tap **Resume** to carry on.
- **Restart part** or **Restart story** (the second asks first, so your place is never lost by accident).
- **Continue listening** card on the home screen.
- **Plays in the background** with a notification. The player's hardware buttons (play/pause, next/previous) work, and it pauses when headphones are unplugged.
- **Skip back 15 s / forward 30 s,** previous/next part, seek bar.
- **Playback speed** 0.75× – 2×.
- **Sleep timer** (10 – 90 min), which keeps counting even if you close the app.
- **Search** all stories, or within one category, by title or author. Works with English and Bengali titles.
- **Clean titles:** track numbers, repeated category names and clutter are hidden (your files are never renamed).
- **Formats:** MP3, M4A, M4B, AAC, FLAC, OGG, Opus, WAV.

## Download and install

### Which APK for which Android version

**One APK works on every device:** take the latest version (0.5.0), whether you have an audio player or a phone. It picks the right way to read your folder by itself.

| Your device | Android version | APK to install |
|---|---|---|
| Digital audio players (e.g. FiiO M11S), older phones | Android 5.0 – 10 | [Lauschter-0.5.0.apk](https://github.com/ghoshm21/lauschter/raw/main/apk/Lauschter-0.5.0.apk) |
| Modern phones and tablets | Android 11 – 16 | [Lauschter-0.5.0.apk](https://github.com/ghoshm21/lauschter/raw/main/apk/Lauschter-0.5.0.apk) (the same file) |

### All versions

| Version | Released | APK (download) | Size | Works on | Tested on | Notes |
|---|---|---|---|---|---|---|
| **0.5.0** (latest) | 2026-11-29 | [Lauschter-0.5.0.apk](https://github.com/ghoshm21/lauschter/releases/download/v0.5.0/Lauschter-0.5.0.apk) | 10.5 MB | Android 5.0 – 16 | FiiO M11S (Android 10); Android 13 and 16 phones and an Android 16 tablet (emulators) | Modern phones: Android's folder picker, no storage permission, tablet layouts. Recommended for everyone. |
| 0.4.0 | 2026-11-21 | [Lauschter-0.4.0.apk](https://github.com/ghoshm21/lauschter/releases/download/v0.4.0/Lauschter-0.4.0.apk) | 9.2 MB | Android 5.0 – 10 | FiiO M11S (Android 10) | First public release. Made for audio players; not meant for Android 11+ phones. |

Installing a newer version over an older one keeps your bookmarks. Release notes and checksums are under [Releases](https://github.com/ghoshm21/lauschter/releases).

### Install

1. Download the APK: **[Lauschter-0.5.0.apk](https://github.com/ghoshm21/lauschter/raw/main/apk/Lauschter-0.5.0.apk)** (it's also in the [`apk`](apk) folder of this repository and under [Releases](https://github.com/ghoshm21/lauschter/releases)).
2. Copy it to your player or phone (USB file transfer, or straight into the `Download` folder).
3. On the device, open the APK with a file manager (e.g. *Files by Google*). If asked, allow that app to *install unknown apps*.
4. Tap **Install**, then **Open**.
5. Choose the folder that holds your audiobooks:
   - **Android 11 and newer** (most phones): tap **Choose folder**, pick your audiobook folder in Android's folder picker, tap **Use this folder**, then **Allow**.
   - **Android 10 and older** (e.g. the FiiO M11S): allow access to your audio files, open your audiobook folder, and tap **Use this folder**.

Requires Android 5.0 or newer. Tested on the FiiO M11S (Android 10) and on Android 13 and 16 phones and an Android 16 tablet (emulators).

To update, install the newer APK over the old one; your bookmarks are kept.

**What's new in 0.5.0:** support for modern phones (Android 11–16): folder access through Android's folder picker with no storage or media permission, edge-to-edge screens, layouts for tablets, and a themed app icon.

## How to arrange your audiobooks

Make one folder per **category**, and inside it one folder per **story**:

```
Audiobooks/                         ← choose this folder in the app
  Sherlock Holmes/                  ← category (optional cover.jpg)
    The Sign of Four/               ← story
      cover.jpg                     ← optional
      01 The Science of Deduction.mp3
      02 The Statement of the Case.mp3
    A Study in Scarlet/
      CD1/ …                        ← CD1, CD2, Disc 1, Part 1 folders become one story
      CD2/ …
  Radio Dramas/
    Some Drama/
      Some Drama.mp3                ← a story can be a single file
  Single File Story.m4b             ← loose files appear under "Other stories"
```

- Parts play in name order, and numbers sort naturally (2 before 10).
- A story can have one file or hundreds.
- Folders without audio (e.g. `Artwork/`, `Scans/`) are ignored.
- Tap ↻ on the Library screen to rescan after adding books.

## Good to know

- **WMA / APE files** usually can't be played by Android; the app tells you when a file isn't supported. Convert them to MP3 or FLAC.
- **DRM-protected audiobooks** (e.g. Audible `.aa` / `.aax`) can't be played.
- **M4B chapters:** an M4B file currently plays as one long part, without its internal chapter list.
- **Bookmarks follow the folder path:** renaming or moving a story's folder starts that story from the beginning.

## Privacy

Lauschter has no internet permission, no analytics and no accounts. The source code is open, so you can check. It reads your audio files and remembers your place in each story, all on the device.

| Permission | Why |
|---|---|
| Access to the one folder you choose (Android 11+) | To find and play your audiobooks and show their `cover.jpg` files. No storage or media permission is needed. |
| Read storage (Android 10 and older only) | Older Android versions have no folder picker, so the app reads your audio files this way |
| Foreground service, wake lock, notifications | To keep playing with the screen off and show the player notification (Android 13+ asks once) |
| View network state | Added by the media library; it can't send or receive data |

## Source code

Lauschter is open source. The full app source is in this repository:

| Path | What |
|---|---|
| `app/src/main` | The app: Kotlin, Jetpack Compose, Media3 (ExoPlayer + MediaSession) |
| `app/src/test` | Unit tests: folder rules, titles, search, covers, folder-picker paths, sleep timer |
| `docs/ARCHITECTURE.md` | How the app is put together |
| `tools/` | Emulator helper, demo and test library generators, UI test helpers |
| `apk/` | The latest signed APK |

### Build it yourself

You need JDK 17 or newer and the Android SDK (platform 36). Point `ANDROID_HOME` at the SDK (or create `local.properties` with `sdk.dir=…`), then:

```bash
./gradlew assembleDebug              # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest          # unit tests
./gradlew lintDebug
```

Without a signing key, `assembleRelease` signs with the debug key. Your own build can't be installed over the official APK (different signature): uninstall the official app first, which also removes its bookmarks.

### Try it with a demo library

```bash
tools/make-demo-library.sh /tmp/Lauschter-Demo   # public-domain titles with generated covers and audio (needs ffmpeg and the Noto Serif font)
adb push /tmp/Lauschter-Demo /sdcard/
```

Then open the app and choose the `Lauschter-Demo` folder. `tools/make-sample-library.sh` makes a library full of edge cases (CD folders, WMA, M4B). An Android 10 emulator similar to the FiiO M11S is described in `tools/avd/FiiO_M11S-config.ini`.

### Contributing

Bug reports and ideas are welcome as [issues](https://github.com/ghoshm21/lauschter/issues). Please include your device, Android version and how your folders are arranged.

## About

A personal project, built for listening to audiobooks and Bengali radio dramas on a FiiO M11S. Released under the [MIT License](LICENSE).
