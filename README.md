# PeachyStream IPTV

**Website:** https://dustinpryor.github.io/PeachyStream/ • **Latest APK:** [GitHub Releases](https://github.com/dustinpryor/PeachyStream/releases/latest) • **TV Downloader Code:** `3798495`

A native Android IPTV client built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **WorkManager**, and **Media3 (ExoPlayer)** for **Android phones, tablets, and Android TV / Google TV**.

## Features
- **Credential Login & Multi-Profile Support**: Sign in with **Xtream Codes API**, **M3U / M3U8 URL**, or **Local `.m3u` / `.m3u8` files** (plus custom XMLTV EPG URLs), with parental controls (salted SHA-256 PIN, adult filter, blocked categories).
- **Live TV + EPG Grid + Catch-Up**:
  - Starts on **Favorites**, followed by **Recently Watched**, **Catch-Up** (shown automatically when your provider supports archive/timeshift), **All**, and category filters (with category hiding).
  - Switch anytime between **Cards View** (Now & Next progress bars) and a horizontally scrollable **EPG Grid View** (past & future timeline with `Earlier` / `Now` / `Later` controls and vertical `NOW` marker).
  - Full **Catch-Up (TV Archive / Timeshift)** support for Xtream Codes (`get_simple_data_table` + `/timeshift/`) and M3U (`default`, `append`, `shift`, `flussonic`, `xc`), including hourly replay fallback when EPG is unavailable.
- **Sports Hub + 5-Day Calendar**: Browse **Yesterday**'s final scores, **Today**'s live games, and the **next 3 days** of upcoming matchups across NFL, NBA, MLB, NHL, Premier League, Champions League, La Liga, MLS, and UFC, with automatic channel matching, favorite sports/leagues/teams customization, and channel pinning.
- **Universal App Search**: Search across **Live TV channels** (including currently airing EPG program titles), **Movies**, **TV Shows**, and **Sports** from a single search screen with instant scope filters (`All`, `Sports`, `Live TV`, `Movies`, `Shows`), accessible from the mobile Search button or the Android TV / tablet side rail.
- **Movies & Shows (VOD)**:
  - Separate **Movies** and **Shows** tabs with **Recently Watched** and last-10 **Favorites** shelves at the top.
  - Shows organized cleanly by **Season** with automatic resume progress and persistent user favorites/history across playlist re-syncs.
  - Full VOD details page with plot, cast, directors/creators, genres, runtime, and optional custom **TMDB API Key** (v3/v4) with Xtream metadata fallback.
- **In-App GitHub Releases Updater**: Automatic startup checks plus manual check in Profiles & Settings, showing per-build release notes, live APK download progress, and one-tap updates signed with a persistent release certificate.
- **Background Auto-Sync & Theme Switcher**: Independent WorkManager background sync schedules for Playlist and EPG, animated illustrated peach branding, and 6 switchable themes defaulting to **Peachy Glow**.
- **Media3 Fullscreen Player**: HLS, MPEG-TS, DASH, RTSP, MP4, and MKV playback with Picture-in-Picture (PiP), audio & subtitle track selection, aspect ratio modes, playback speed, catch-up seek/fallback retry, and Android TV D-pad channel zapping.

## Build & Test
```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build compact R8-shrunk release APK (auto-bumps version.properties)
./gradlew assembleRelease
```
