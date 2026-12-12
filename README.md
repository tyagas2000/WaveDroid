# WaveDroid

**WaveDroid** is an open-source Android music application built with Kotlin, Jetpack Compose, Material 3, AndroidX Media3, NewPipe Extractor, and yt-dlp + FFmpeg. It prioritizes fast online music discovery and streaming while seamlessly combining online tracks and offline downloads in unified playlists, queues, favorites, and listening stats.

## Highlights

- **Online-First Discovery & Playback:** Fast YouTube search, playlist inspection, mood/time-based Home shelves, and audio stream extraction powered by **NewPipe Extractor** (`v0.27.1`) and shared **OkHttp** (`4.12.0`).
- **Responsive AndroidX Media3 Player:** Uses `OkHttpDataSource`, a 64 MB `SimpleCache`, range-normalized streaming headers, fast-start buffering, crossfade, playback speed (`0.5x–2.0x`), sleep timer, and system MediaSession controls + Home Screen AppWidget.
- **Unified Online + Offline Library:** Add online tracks directly to playlists and favorites, edit metadata/covers/lyrics, and optionally download tracks offline (`M4A`, `Opus`, `MP3` via `yt-dlp` + `FFmpeg`) with automatic in-place upgrade that keeps playlists and stats intact.
- **Audio Effects & Lyrics:** 5-band Equalizer, Bass Boost, Virtualizer, Loudness Enhancer, audio trimmer/ringtone creator, synchronized `.lrc` lyrics, and LRCLIB auto-fetch.
- **Privacy & Themes:** 100% local Room/DataStore persistence, optional on-device YouTube cookie sign-in, and Light / Dark / AMOLED Pure Black deep-red themes.

## Building from Source

Requirements:
- JDK 17
- Android SDK Platform 35 & Build Tools 35

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
# Or unsigned release APK:
./gradlew assembleRelease
```

## F-Droid & Distribution Notes

This repository includes F-Droid readiness assets:
- [`LICENSE`](LICENSE) (GNU GPL-3.0-or-later)
- [`fastlane/metadata/android`](fastlane/metadata/android) (`en-US` and `tr-TR` titles, descriptions, changelogs, and 512×512 PNG icon)
- [`fdroid/com.wavedroid.app.yml`](fdroid/com.wavedroid.app.yml) metadata recipe template (`dependenciesInfo` disabled in `app/build.gradle.kts`, SHA-256 pinned in `gradle/wrapper/gradle-wrapper.properties`).

### Publishing Steps

1. Push the project to a public Git repository (e.g., GitHub or Codeberg) and create an annotated tag `v1.0.0`.
2. Update `SourceCode`, `IssueTracker`, `Changelog`, and `Repo` URLs in [`fdroid/com.wavedroid.app.yml`](fdroid/com.wavedroid.app.yml) to match your repository.
3. **Important Note on `youtubedl-android`:** Official `fdroiddata` builds all native artifacts from source and flags Maven artifacts shipping prebuilt binaries (`libpython.so`, `libffmpeg.so` inside `io.github.junkfood02.youtubedl-android`).
   - **IzzyOnDroid (Recommended Fast Path):** Accepts signed reproducible APKs from GitHub Releases directly (with signed release APK + matching `fastlane/` metadata).
   - **Official F-Droid (`fdroiddata`):** Either fork `fdroiddata` with `fdroid/com.wavedroid.app.yml` for review (which may require building or removing prebuilt native libraries in `youtubedl-android` or separating an F-Droid flavor without prebuilt `.so` archives), OR distribute via your own F-Droid repo / IzzyOnDroid first.

## License

WaveDroid is licensed under the **GNU General Public License v3.0 or later** — see [`LICENSE`](LICENSE) for details.
