<div align="center">
  <img src="assets/logo.png" alt="NXT Track Logo" width="120" height="120" />
  <h1>NXT Track — Free Open-Source Android Music Player</h1>
  <p><strong>Free, ad-free, zero-telemetry Android music player built with Kotlin &amp; Jetpack Compose</strong></p>
  <p>
    <a href="https://sankalpasarkarart-prog.github.io/NXT-Track/"><img src="https://img.shields.io/badge/Website-NXT%20Track-132A13?style=flat-square" alt="Website" /></a>
    <a href="https://github.com/sankalpasarkarart-prog/NXT-Track/releases/latest"><img src="https://img.shields.io/badge/Release-v26.0.0-2E7D32?style=flat-square" alt="Latest Release v26.0.0" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-2E7D32?style=flat-square" alt="License: GPLv3" /></a>
    <img src="https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-1B5E20?style=flat-square" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Telemetry-Zero%20Trackers%20%2F%20No%20Ads-00695C?style=flat-square" alt="Zero Telemetry" />
  </p>
</div>

**NXT Track** is a free music app for Android (8.0+) featuring YouTube Music streaming, synced lyrics, offline downloads, audio extraction by video link, real-time AGSL Liquid Glass UI, equalizer, crossfade, worldwide charts, and 100% on-device AI playlists — with zero ads and zero tracking. Visit the **[NXT Track Official Page](https://sankalpasarkarart-prog.github.io/NXT-Track/)** or **[Download v26.0.0 APK](https://github.com/sankalpasarkarart-prog/NXT-Track/releases/tag/v26.0.0)**.

> **Non-Commercial & Educational Notice:** NXT Track is a free, non-commercial, personal open-source media client. It contains **no ads, no subscriptions, and no copyrighted audio files**. It is not affiliated with or endorsed by Google LLC, YouTube, YouTube Music, Spotify AB, or Deezer. Read [`DISCLAIMER.md`](DISCLAIMER.md) for full details.

---

## Why You Can Trust NXT Track

Every single line of Kotlin, XML, and Gradle configuration in this app is open source in this repository.

- **100% Open Source & Auditable:** Built cleanly from public Kotlin + Jetpack Compose source files (`app/src/main/java/com/purpleglass/music/`) with a public GitHub Actions CI build ([`.github/workflows/android-build.yml`](.github/workflows/android-build.yml)).
- **Zero Analytics / Zero Ads / Zero Login:** No Firebase, no Crashlytics, no Google Mobile Ads, no user accounts, and zero developer backend servers.
- **100% On-Device AI:** Personalized taste recommendations and AI playlist generation run purely in local device RAM using Kotlin NLP + TF-IDF cosine ranking—never touching external AI APIs.
- **Incognito Mode & Full Data Control:** Pause listening history and playtime tracking anytime, blacklist/hide tracks, or wipe cache/downloads with one tap.

---

## Core Features

- **Playback & Audio Engine (`Media3 ExoPlayer`):** Gapless & configurable 1s–10s equal-power cosine **Crossfade**, multi-band **Equalizer** (`AudioEffectsManager`), audio output switching (Phone Speaker / Bluetooth / Wired), automatic stream-format fallback & recovery, and smart preload of previous/next 2 tracks (`SimpleCache`).
- **Beat-Synced Visuals (`BeatAnalyzer`):** Real-time local PCM energy & sub-bass pulse detection driving the beat-reactive `PixelWaveSeekBar` timeline and particle motion in the expanded player.
- **Lyrics & Offline Support:** Synced & plain lyrics via `LRCLIB` + YouTube Music fallback, offline playlist download/offload vault, and pure-Java local MP3 export & ringtone trimmer (`jump3r` / `Mp3Transcoder`).
- **Real-Time AGSL Liquid Glass Refraction (`LiquidGlassRefraction`):** Physics-based superellipse meniscus dome, Snell's Law ray bending, Cauchy RGB chromatic dispersion, Gaussian blur, and micro-grain running natively on Android 13+ GPUs (smooth `Haze` blur fallback on Android 8–12). Customizable Blur, Tint, Grain, and Optical Refraction sliders apply live to both the navigation bar and mini player.
- **Worldwide Country Charts & External Playlist Import:** Live Global, India, and 50+ searchable country charts (`SpotifyChartsClient`), plus playlist import from Spotify, JioSaavn, Amazon Music, YouTube Music, and M3U/text links (`ExternalPlaylistImporter`).
- **Downloaded by Link (`LinkAudioExtractor`):** Paste any public YouTube, Shorts, Instagram Reel/Post, or direct video/audio link to extract and save audio offline using 6-worker parallel downloading + lossless `MediaExtractor`/`MediaMuxer` remuxing.
- **100% Local AI Playlist Generator (`LocalPlaylistGenerator`):** Describe a playlist name and vibe (mood, Indian/global languages, artists, tempo) to curate and sequence matching tracks purely on-device.
- **Digital Assistant Voice Support (`Google Assistant` & `MediaLibraryService`):** Say *"Hey Google, play [song/artist/playlist] on NXT Track"* — handles both `MEDIA_PLAY_FROM_SEARCH` intents and background Media3 `MediaLibrarySession` browse/search/playback resumption.
- **Home Screen Widget & Lockscreen Media Controls:** `MediaLibraryService` background notification controls + `NxtTrackWidgetProvider`.

---

## Complete Privacy, Permission & Network Audit

### 1. Android Permissions Used (`app/src/main/AndroidManifest.xml`)

| Permission | Purpose |
| :--- | :--- |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Fetch public music metadata, lyrics, charts, and audio streams directly from your device. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Keep music playing reliably in the background and show notification controls. |
| `POST_NOTIFICATIONS` | Display lock-screen and notification-shade media playback controls (Android 13+). |
| `WAKE_LOCK` | Prevent CPU/network sleep from cutting off active audio streaming. |
| `VIBRATE` | Subtle optional haptic feedback on player controls, drag-reordering, and toggles (zero audio chimes). |
| `BLUETOOTH` (<= API 30), `BLUETOOTH_CONNECT` | Detect connected headphones/TWS/speakers for the output device switcher. |
| `WRITE_EXTERNAL_STORAGE` (<= API 28) | Legacy compatibility on Android 8–9 for user-initiated MP3 / ringtone exports to Music folder (Android 10+ uses `MediaStore`). |

*No `READ_CONTACTS`, `ACCESS_FINE_LOCATION`, `CAMERA`, `RECORD_AUDIO`, or background tracking permissions exist.*

### 2. External Endpoints Contacted Directly by Your Device

| Endpoint / Host | Purpose |
| :--- | :--- |
| `music.youtube.com`, `youtube.com`, `i.ytimg.com`, `suggestqueries-clients6.youtube.com` | Search music, resolve audio playback streams (`NewPipeExtractor` + InnerTube), search autocomplete, thumbnails. |
| `lrclib.net` | Fetch open synced (`.lrc`) and plain song lyrics. |
| `charts-spotify-com-service.spotify.com`, `kworb.net`, `open.spotify.com/oembed` | Public Global/India music chart lists and public track metadata. |
| `api.deezer.com` | Public artist profile avatar lookup fallback during onboarding/search. |

Read [`PRIVACY.md`](PRIVACY.md) and [`SECURITY.md`](SECURITY.md) for more details.

---

## How Users Can Download & Install NXT Track

1. Go to the **[Releases](https://github.com/sankalpasarkarart-prog/NXT-Track/releases)** tab on the right side of this GitHub repository.
2. Under the latest stable release (**v26.0.0**), expand **Assets** and download **`NXTTrack-v26.0.0.apk`**.
3. *(Optional Security Check)* Verify the APK SHA-256 checksum matches the release notes (`v26.0.0` SHA-256: `D1AF6DBCDD8D4C0A40A3C42516B4FACC5E4702BC1A67BC91647044D34761CEFF`).
4. Open the downloaded `NXTTrack.apk` on your Android 8.0+ phone and enable **"Install unknown apps"** for your browser/files app if prompted.
5. Tap **Install**. *(If Google Play Protect asks because the APK is self-signed and distributed outside the Play Store, choose **More details -> Install anyway**, or build directly from source below.)*

---

## Build Yourself from Source (Verifiable)

Requirements: **JDK 17** and **Android SDK (API 34)**.

```bash
git clone https://github.com/sankalpasarkarart-prog/NXT-Track.git
cd NXT-Track

# macOS / Linux
chmod +x gradlew
./gradlew assembleRelease --no-daemon

# Windows PowerShell
.\gradlew.bat assembleRelease --no-daemon
```

The compiled APK will be generated at:
`app/build/outputs/apk/release/app-release.apk`

---

## License & Legal Notices

- **License:** [GNU General Public License v3.0 (`GPL-3.0`)](LICENSE) — compatible with [`NewPipeExtractor`](https://github.com/TeamNewPipe/NewPipeExtractor) (`GPL-3.0+`).
- **Disclaimer & Non-Commercial Terms:** See [`DISCLAIMER.md`](DISCLAIMER.md).
- **Third-Party Open-Source Credits:** See [`THIRD_PARTY_NOTICES.md`](THIRD_PARTY_NOTICES.md).
