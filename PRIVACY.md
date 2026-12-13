# Privacy Policy — NXT Track

**Short summary: NXT Track collects zero user data.**

## 1. Zero Telemetry, Zero Analytics, Zero Ads
- NXT Track contains **no analytics SDKs, no crash-reporting beacons, no advertising libraries, no user accounts, and no telemetry servers**.
- We never see, log, or transmit your name, profile photo, listening history, searches, liked tracks, or playlists to any developer-controlled server.

## 2. Data Stored Locally on Your Device
The following data stays **100% inside your phone's local Room SQLite database & SharedPreferences**:
- Profile name & optional avatar image (stored inside the app's private files directory)
- Language & artist preferences
- Play history (capped to recent 100 entries in History view), liked songs, blacklisted/hidden tracks, and custom playlists
- Daily/monthly listening duration statistics
- Optional offline vault audio cache / user-initiated local MP3 exports

You can wipe history, clear caches, delete all offline files, or enable **Incognito Mode** (which pauses history and listening-time recording) anytime inside Settings or Home.

## 3. 100% On-Device AI
- **Taste Recommendations** (`LocalTasteModel.kt`) and **AI Playlist Generation** (`LocalPlaylistGenerator.kt`) run **purely in Kotlin on your device**.
- No prompts, playlists, or listening patterns are sent to ChatGPT, Gemini, or any external AI API.

## 4. Network Connections Initiated Directly by Your Device
When you search, load charts, view lyrics, or stream audio, your device makes direct HTTPS requests only to:
- `music.youtube.com` / `youtube.com` / `i.ytimg.com` / `suggestqueries-clients6.youtube.com` (public audio stream resolution, search suggestions, thumbnails)
- `lrclib.net` (synced & plain song lyrics lookup)
- `charts-spotify-com-service.spotify.com`, `kworb.net`, `open.spotify.com/oembed` (public chart rankings & metadata)
- `api.deezer.com` (public artist avatar fallback images)
