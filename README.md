# WaveDroid

**WaveDroid** is an open-source Android music application built with Kotlin, Jetpack Compose, Material 3, AndroidX Media3, and NewPipe Extractor. It prioritizes fast online music discovery and streaming while seamlessly combining online tracks and offline downloads in unified playlists, queues, favorites, and listening stats.

## Highlights

- **Online-First Discovery & Playback:** Fast YouTube search, playlist inspection, mood/time-based Home shelves, and audio stream extraction powered by **NewPipe Extractor** (`v0.27.1`) and shared **OkHttp** (`4.12.0`).
- **Responsive AndroidX Media3 Player:** Uses `OkHttpDataSource`, a 64 MB `SimpleCache`, range-normalized streaming headers, fast-start buffering, crossfade, playback speed (`0.5x–2.0x`), sleep timer, and system MediaSession controls + Home Screen AppWidget.
- **Unified Online + Offline Library:** Add online tracks directly to playlists and favorites, edit metadata/covers/lyrics, and optionally download tracks offline directly in native `M4A (AAC)` or `Opus (WebM)` with automatic in-place upgrade that keeps playlists and stats intact.
- **Audio Effects & Lyrics:** 5-band Equalizer, Bass Boost, Virtualizer, Loudness Enhancer, audio trimmer/ringtone creator, synchronized `.lrc` lyrics, and LRCLIB auto-fetch.
- **Privacy & Themes:** 100% local Room/DataStore persistence, optional on-device YouTube cookie sign-in, and Light / Dark / AMOLED Pure Black deep-red themes.

## Building from Source

Requirements:
- JDK 17
- Android SDK Platform 35 & Build Tools 35

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
# Or release APK (signed if key.properties or WAVEDROID_* env vars are configured):
./gradlew assembleRelease
```

## Distribution & IzzyOnDroid / F-Droid Assets

This repository ships ready-to-use distribution metadata:
- [`LICENSE`](LICENSE) (GNU GPL-3.0-or-later)
- [`fastlane/metadata/android`](fastlane/metadata/android) (`en-US` and `tr-TR` titles, descriptions, changelogs, and 512×512 PNG icon)
- [`fdroid/com.wavedroid.app.yml`](fdroid/com.wavedroid.app.yml) F-Droid metadata recipe (`dependenciesInfo` disabled in `app/build.gradle.kts`, SHA-256 pinned in `gradle/wrapper/gradle-wrapper.properties`, zero prebuilt native binaries)

### Publishing to IzzyOnDroid
1. Push all updated source files to [`https://github.com/tyagas2000/WaveDroid`](https://github.com/tyagas2000/WaveDroid).
2. Create a GitHub Release tagged `v1.0.0` and attach the developer-signed release APK (`WaveDroid-v1.0.0.apk`, < 30 MB).
3. Open a **New App Inclusion** issue at [`https://codeberg.org/IzzyOnDroid/repodata/issues`](https://codeberg.org/IzzyOnDroid/repodata/issues).

## License

WaveDroid is licensed under the **GNU General Public License v3.0 or later** — see [`LICENSE`](LICENSE) for details.
