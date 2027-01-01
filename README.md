# PeachyStream IPTV

**Website:** https://dustinpryor.github.io/PeachyStream/ • **Permanent Latest APK Link:** https://github.com/dustinpryor/PeachyStream/releases/latest/download/PeachyStream-latest.apk • **Releases:** [GitHub Releases](https://github.com/dustinpryor/PeachyStream/releases/latest) • **Permanent TV Downloader Code:** `4119288`

A native Android IPTV client built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **WorkManager**, and **Media3 (ExoPlayer + FFmpeg Audio)** for **Android phones, tablets, and Android TV / Google TV**.

## Features
- **Credential Login, Multi-Profile & Full App Backup/Restore**: Sign in with **Xtream Codes API**, **M3U / M3U8 URL**, or **Local `.m3u` / `.m3u8` files** (plus custom XMLTV EPG URLs), with parental controls (salted SHA-256 PIN, adult filter, blocked categories) and **1-file Full App Backup Export & Import** across devices (accessible in Settings and right from the initial Login screen).
- **Live TV + EPG Grid + Catch-Up**:
  - Starts on **Favorites**, followed by **Recently Watched**, **Catch-Up** (shown automatically when your provider supports archive/timeshift), **All**, and category filters (with category hiding & per-tab custom sorting).
  - Switch anytime between **Cards View** (Now & Next progress bars) and a horizontally scrollable **EPG Grid View** (past & future timeline with `Earlier` / `Now` / `Later` controls and vertical `NOW` marker).
  - Full **MPEG-TS & chunked HLS audio PID discovery** so embedded English AC-3/E-AC-3 tracks always appear and auto-select over Spanish/SAP tracks.
  - Full **Catch-Up (TV Archive / Timeshift)** support for Xtream Codes (`get_simple_data_table` + `/timeshift/`) and M3U (`default`, `append`, `shift`, `flussonic`, `xc`).
- **Sports Hub + 5-Day Calendar**: Browse **Yesterday**'s final scores, **Today**'s live games, and the **next 3 days** of upcoming matchups across NFL, NBA, MLB, NHL, Premier League, Champions League, La Liga, MLS, and UFC, with automatic broadcast-first channel matching, favorite sports/leagues/teams customization, and channel pinning.
- **Universal App Search & Press-and-Hold Quick Actions**: Search across **Live TV channels** (+ currently airing EPG), **Movies**, **TV Shows**, and **Sports** from one screen, and long-press anywhere (channels, VOD posters, episodes, sports, search results) for quick Favorite, Resume, Restart, Catch-Up, or Hide Category actions.
- **Movies & Shows (VOD)**:
  - Separate **Movies** and **Shows** tabs with **Recently Watched** and last-10 **Favorites** shelves, independent persisted sort orders, and clean **Season** breakdowns.
  - Resumes Movies & Episodes where you left off by default with **1-tap Start Over** everywhere (Movie/Series details, per-episode Restart button, press-and-hold menu, player top bar, and a 6.5-second `"Resumed at MM:SS • Start Over"` floating pill).
  - **Auto-Play Next Episode** (toggleable in Settings) advances automatically when an episode ends or when skipping End Credits.
  - Full VOD details page with plot, cast, directors/creators, genres, runtime, and optional custom **TMDB API Key** (v3/v4) with Xtream metadata fallback.
- **Media3 + FFmpeg Fullscreen Player & SkipDB.tv**:
  - Bundled Media3 FFmpeg software audio decoder for **AC-3, E-AC-3, Atmos/JOC, DTS, DTS-HD, TrueHD, MP2, FLAC, Opus, and Vorbis** plus smart auto-English main audio selection.
  - Open **SkipDB.tv** intro, recap, credits & preview skipping (zero API key needed) with optional Auto-Skip toggle.
  - **Continuous Picture-in-Picture (PiP)** with Android 12+ auto-enter and floating Play/Pause controls, audio/subtitle picker, aspect ratio modes, playback speed, and Android TV D-pad zapping.
- **In-App GitHub Releases Updater**: Automatic startup checks plus manual check in Profiles & Settings, showing per-build changelogs, live download progress, and one-tap updates signed with a persistent release certificate.
- **Background Auto-Sync & 6 Themes**: Independent WorkManager background sync schedules for Playlist and EPG, animated illustrated peach branding, and 6 switchable themes defaulting to **Peachy Glow**.

## Build & Test
```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build compact R8-shrunk release APK (auto-bumps version.properties)
./gradlew assembleRelease
```
