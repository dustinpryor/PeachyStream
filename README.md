# PeachyStream IPTV

**Website:** https://dustinpryor.github.io/PeachyStream/ • **Permanent Latest APK Link:** https://github.com/dustinpryor/PeachyStream/releases/latest/download/PeachyStream-latest.apk • **Releases:** [GitHub Releases](https://github.com/dustinpryor/PeachyStream/releases/latest) • **Permanent TV Downloader Code:** `4119288`

A native Android IPTV client built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **WorkManager**, and **Media3 (ExoPlayer + FFmpeg Audio)** for **Android phones, tablets, and Android TV / Google TV**.

## Features
- **Personalized Home Page & Startup Screen**:
  - Opens to a new **Home** hub by default on phones, tablets, and Android TV — with scrollable shelves for **Your Sports Today & Tomorrow** (followed teams first; hidden automatically when empty), **Recently Watched** movies & shows, **Recently Watched Channels** (last 10 max), **Favorite Movies**, and **Favorite Shows**.
  - Choose your preferred startup tab (**Home**, **Live TV**, **Sports**, **Movies**, **Shows**, or **Settings**) anytime.
- **Credential Login, Streaming OOM-Safe Auth & Full App Backup/Restore**:
  - Sign in with **Xtream Codes API**, **M3U / M3U8 URL**, or **Local `.m3u` / `.m3u8` files** (plus custom XMLTV EPG URLs) with streaming ~16 KB Xtream auth (eliminating TV OOM crashes on giant provider payloads) and progressive sync.
  - Parental controls (salted SHA-256 PIN, adult filter, blocked categories) and **1-file Full App Backup Export & Import** across devices (including custom Favorites channel order and channel-number visibility).
- **Live TV + Wide EPG Grid + Custom Favorites Order + Tablet/TV Mini-Preview**:
  - Starts on **Favorites** (with full **custom channel reordering** saved across re-syncs and backups), followed by **Recently Watched**, **Catch-Up**, **All**, and category filters.
  - Compact **EPG Grid View** (default on Android TV) with **auto-hiding left Categories drawer** (opens on **Back** or **Left** edge for maximum grid width), **sticky aligned program titles** that never clip mid-broadcast, and optional **Hide Channel Numbers** setting.
  - **Live Mini-Preview** on tablets and TVs: single-tap to preview live with EPG details, tap again (or **long-press Back** while browsing on TV) for stutter-free fullscreen transition.
  - **Android TV Remote Polish**: Stepped **Back** navigation (**Guide → Categories drawer → Main Menu rail**), deliberate 850 ms hold-OK popup menus, D-pad player controls (`Left` Mini-EPG overlay, `Right` last channel, `Select` controls).
  - Full **MPEG-TS & chunked HLS audio PID discovery** + full **Catch-Up (TV Archive / Timeshift)** for Xtream and M3U formats.
- **Sports Hub + Game Details, Live Stats & League Standings**:
  - Browse **Yesterday**'s final scores, **Today**'s live games, and the **next 3 days** across NFL, NBA, MLB, NHL, Premier League, Champions League, La Liga, MLS, and UFC.
  - Select any game for a full **Game Details** view featuring **period-by-period linescores**, **team box-score stat comparisons**, **top performers**, and **full league standings** (with playing teams highlighted) alongside one-click **Watch Live**.
  - Timezone-safe daily fetching, **72-hour future EPG matching**, 2-column Android TV grid, broadcast-first channel matching, favorite sports/leagues/teams, and channel pinning.
- **Universal App Search & Press-and-Hold Quick Actions**:
  - Clean header-free browsing pages powered by **Universal Search** across **Live TV channels** (+ currently airing EPG), grouped **Movies**, grouped **TV Shows**, and **Sports** from one screen.
  - Touch-and-hold on mobile or 850 ms hold-OK on TV anywhere for quick Favorite, Reorder Favorites, Simkl Watchlist, Resume, Restart, Catch-Up, or Hide Category actions.
- **Movies & Shows (VOD), Duplicate Format Grouping, Related Titles & Optional Simkl Sync**:
  - **Duplicate VOD Grouping & Format Picker**: Automatically combines duplicate Movies & TV Shows listed in multiple qualities/formats (`4K UHD`, `1080p FHD`, `720p HD`, `HEVC`, `CAM`, etc.) into a single clean card across Movies, Shows, Home, Related Titles, and Search, popping up a **Format Picker** before playback.
  - **Optional Simkl Sync (AUTH V2)**: Connect via QR code or `simkl.com/pin` in Settings for dedicated **Simkl Watchlist** shelves, watched checkmarks, and two-way scrobbling (**newest progress wins**). Built-in local tracking remains untouched when disconnected.
  - Full VOD details with optional custom **TMDB API Key**, **Related Titles**, **clickable cast**, default **Resume** + **1-tap Start Over**, and optional **Auto-Play Next Episode**.
- **Media3 + FFmpeg Fullscreen Player, SkipDB.tv & Clean Defaults**:
  - Bundled Media3 FFmpeg software audio decoder for **AC-3, E-AC-3, Atmos/JOC, DTS, DTS-HD, TrueHD, MP2, FLAC, Opus, and Vorbis** with smart auto-English audio selection.
  - **Subtitles disabled by default** and **Home button exits normally by default** (with opt-in **Picture-in-Picture on Home Button** toggle in Settings).
  - Open **SkipDB.tv** intro, recap, credits & preview skipping (with IMDb suggestion fallback) and optional Auto-Skip toggle.
- **Reorganized 5-Page Settings & 14 Built-In Themes**:
  - Five focused pages (**Playlists & Sync**, **Appearance & Startup**, **Playback & SkipDB**, **Categories, Simkl & Metadata**, and **Backup & Updates**), background auto-sync schedules, in-app **GitHub Releases updater**, and **14 built-in dark & light themes**.

## Build & Test
```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build compact R8-shrunk release APK (auto-bumps version.properties)
./gradlew assembleRelease
```
