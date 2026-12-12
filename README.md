# WaveDroid

**WaveDroid** is an open-source Android music application built with Kotlin, Jetpack Compose, Material 3, AndroidX Media3, and NewPipe Extractor. It prioritizes fast online music discovery, acoustic song identification, and streaming while seamlessly combining online tracks and offline downloads in unified playlists, queues, favorites, and listening stats.

[![Download Latest APK](https://img.shields.io/badge/Download-APK%20Release-C62828?style=for-the-badge&logo=android)](https://github.com/tyagas2000/WaveDroid/releases/latest)
[![Get it on Obtainium](https://img.shields.io/badge/Auto%20Updates-Obtainium-1E88E5?style=for-the-badge)](https://apps.obtainium.imdev.in/redirect.html?r=obtainium://add/https://github.com/tyagas2000/WaveDroid)

## Highlights

- **Online-First Discovery & Playback:** Fast YouTube search, playlist inspection, mood/time-based Home shelves, and audio stream extraction powered by **NewPipe Extractor** (`v0.27.1`) and shared **OkHttp** (`4.12.0`).
- **Shazam-Style Song Recognition:** Identify music playing around you directly with a pure-Kotlin FFT acoustic fingerprint engine, save recognition history locally, and immediately play or download matches in WaveDroid.
- **Responsive AndroidX Media3 Player:** Uses `OkHttpDataSource`, configurable **Smart Stream Cache** (`64 MB – 1 GB`), range-normalized streaming headers, adaptive album-art gradient backgrounds, crossfade, playback speed (`0.5x–2.0x`), sleep timer, and system MediaSession controls + Home Screen AppWidget.
- **Unified Online + Offline Library:** Add online tracks directly to playlists and favorites, edit metadata/covers/lyrics, and optionally download tracks offline directly in native `M4A (AAC)` or `Opus (WebM)` with automatic in-place upgrade that keeps playlists and stats intact.
- **Audio Effects & Lyrics:** 5-band Equalizer, Bass Boost, Virtualizer, Loudness Enhancer, audio trimmer/ringtone creator, synchronized `.lrc` lyrics, and LRCLIB auto-fetch.
- **Custom Themes & Multi-Language:** Full **English** and **Turkish** UI with an instant in-app language switcher, Light / Dark / AMOLED Pure Black modes, Material You dynamic color, and a full HSL / `#HEX` custom theme accent color picker.
- **In-App Updates & Privacy:** 100% local Room/DataStore persistence, optional on-device YouTube cookie sign-in, and built-in GitHub Releases update checker.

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

## License

WaveDroid is licensed under the **GNU General Public License v3.0 or later** — see [`LICENSE`](LICENSE) for details.
