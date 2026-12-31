<div align="center">
  <img src="assets/logo.png" alt="NXT Track Logo" width="120" height="120" />
  <h1>NXT Track — Free Open-Source Android Music Player</h1>
  <p><strong>Free, ad-free, zero-telemetry Android music player built with Kotlin &amp; Jetpack Compose</strong></p>
  <p>
    <a href="https://sankalpasarkarart-prog.github.io/NXT-Track/"><img src="https://img.shields.io/badge/Website-NXT%20Track-141414?style=flat-square" alt="Website" /></a>
    <a href="https://github.com/sankalpasarkarart-prog/NXT-Track/releases/latest"><img src="https://img.shields.io/badge/Release-v34.0.0-2B2B2B?style=flat-square" alt="Latest Release v34.0.0" /></a>
    <a href="LICENSE"><img src="https://img.shields.io/badge/License-GPLv3-2B2B2B?style=flat-square" alt="License: GPLv3" /></a>
    <img src="https://img.shields.io/badge/Platform-Android%208.0%2B%20(API%2026%2B)-404040?style=flat-square" alt="Android 8.0+" />
    <img src="https://img.shields.io/badge/Telemetry-Zero%20Trackers%20%2F%20No%20Ads-555555?style=flat-square" alt="Zero Telemetry" />
  </p>
</div>

**NXT Track** is a free music app for Android (8.0+) featuring YouTube Music streaming, synced lyrics, offline downloads, audio extraction by video link, a monochrome Liquid Glass UI with real-time AGSL optical refraction, equalizer, crossfade, worldwide charts, and 100% on-device AI playlists — with zero ads and zero tracking. Visit the **[NXT Track Official Page](https://sankalpasarkarart-prog.github.io/NXT-Track/)** or **[Download v34.0.0 APK](https://github.com/sankalpasarkarart-prog/NXT-Track/releases/tag/v34.0.0)**.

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

- **Playback, Smart Preload & Sleep Timer (`Media3 ExoPlayer`):** Gapless & configurable 1s–10s equal-power cosine **Crossfade** (ON at 8 s by default), multi-band **Equalizer** (`AudioEffectsManager`), audio output switching (Phone Speaker / Bluetooth / Wired), automatic stream-format fallback & recovery, and full-track preloading (current track + next 5 upcoming + previous track) with network-recovery resume. Drift-free **Sleep Timer** temporarily disables crossfade only when *End of current track* or *End of playlist* is active (restoring it when turned off or switched to a timed countdown), and cleanly stops playback, removes notifications, and closes the app when finished.
- **Beat-Synced Visuals (`BeatAnalyzer`):** Real-time local PCM energy, sub-bass pulse, and high-pass treble tracking driving the beat-reactive `PixelWaveSeekBar` timeline and **160 dual-size particles** (56 bass + 104 treble sparkles) beside the cover artwork with distinct album-matched colors.
- **Lyrics & Offline Support:** Synced & plain lyrics via `LRCLIB` + YouTube Music fallback, offline playlist download/offload vault, and pure-Java local MP3 export & ringtone trimmer (`jump3r` / `Mp3Transcoder`).
- **Monochrome Real-Time AGSL Liquid Glass UI (`LiquidGlassRefraction`):** Pure black, white & gray design system with rounded glossy glass note branding, 8dp-grid / golden-ratio spacing, `Satoshi` + `SF Pro` typography, physics-based superellipse meniscus dome, Snell's Law ray bending, chromatic dispersion, blur, and micro-grain on Android 13+ GPUs (smooth `Haze` fallback on Android 8–12). Composite-refracting navigation & Charts segment sliders bend actual icons and labels with smooth ease-out glides and motion blur, paired with iOS-style Liquid Glass toggle switches, sticky Home Search Bar with dissolving top blur, floating Library `+` and collection play badges, subtle glass Profile tiles, and dual-backdrop Now Playing sheets.
- **Out-of-the-Box Defaults & Expanded In-App Transparency:** Preset to 15 dp blur, 60% frost/tint, 30% grain/noise, 40% optical refraction, Studio quality, crossfade ON (8 s), background play & incognito OFF, and speaker kill switch OFF — all customizable alongside an expanded Privacy Policy & Open Source breakdown inside Settings.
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
2. Under the latest stable release (**v34.0.0**), expand **Assets** and download **`NXTTrack-v34.0.0.apk`** (`20.5 MB` / `21,502,606 bytes`).
3. *(Optional Security Check)* Verify the APK SHA-256 checksum matches the release notes (`v34.0.0` SHA-256: `A41563D4041823BF4FC867E0C7643737E64C3BEC8C0E3FFC17243B2E31D5B1EE`).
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
