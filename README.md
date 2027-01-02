# PeachyStream IPTV

**Website:** https://dustinpryor.github.io/PeachyStream/ • **Permanent Latest APK Link:** https://github.com/dustinpryor/PeachyStream/releases/latest/download/PeachyStream-latest.apk • **Releases:** [GitHub Releases](https://github.com/dustinpryor/PeachyStream/releases/latest) • **Permanent TV Downloader Code:** `4119288`

A native Android IPTV client built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **WorkManager**, and **Media3 (ExoPlayer + FFmpeg Audio)** for **Android phones, tablets, and Android TV / Google TV**.

## Features
- **Personalized Home Page & Startup Screen**:
  - Opens to a new **Home** hub by default on phones, tablets, and Android TV — with scrollable shelves for **Your Sports Today & Tomorrow** (followed teams first; hidden automatically when empty), **Recently Watched** movies & shows, **Recently Watched Channels** (last 10 max), **Favorite Movies**, and **Favorite Shows**.
  - Choose your preferred startup tab (**Home**, **Live TV**, **Sports**, **Movies**, **Shows**, or **Settings**) anytime.
- **Credential Login, Fast Progressive Sync & Full App Backup/Restore**:
  - Sign in with **Xtream Codes API**, **M3U / M3U8 URL**, or **Local `.m3u` / `.m3u8` files** (plus custom XMLTV EPG URLs), entering the app promptly while remaining library content finishes syncing in the background.
  - Parental controls (salted SHA-256 PIN, adult filter, blocked categories) and **1-file Full App Backup Export & Import** across devices (accessible in **Settings → Backup & Updates** and right from the initial Login screen).
- **Live TV + EPG Grid + Tablet/TV Mini-Preview + Remote Controls**:
  - Starts on **Favorites**, followed by **Recently Watched**, **Catch-Up** (shown automatically when your provider supports archive/timeshift), **All**, and category filters (with instant category hiding & per-tab custom sorting).
  - Switch in Settings between **Cards View** and a horizontally scrollable **EPG Grid View** (default on Android TV, with left-hand category sidebar and past/future timeline + vertical `NOW` marker).
  - **Live Mini-Preview** on tablets and TVs: single-tap to preview a channel live with EPG details; tap again for stutter-free fullscreen transition.
  - **Android TV Remote Polish**: Stepped **Back** navigation (**Guide → Categories → Main Menu rail**), deliberate 850 ms hold-OK popup menus with bounce guard, D-pad player controls (`Left` opens Mini-EPG overlay, `Right` swaps to last channel, `Select` opens navigable controls).
  - Full **MPEG-TS & chunked HLS audio PID discovery** so embedded English AC-3/E-AC-3 tracks always appear and auto-select over Spanish/SAP tracks, plus full **Catch-Up (TV Archive / Timeshift)** for Xtream and M3U formats.
- **Sports Hub + Multi-Day Calendar**:
  - Browse **Yesterday**'s final scores, **Today**'s live games, and the **next 3 days** of upcoming matchups across NFL, NBA, MLB, NHL, Premier League, Champions League, La Liga, MLS, and UFC.
  - Timezone-safe individual daily scoreboard fetching (fixing missing previous/future NBA, NHL & soccer games), **72-hour future EPG matching**, 2-column grid layout on Android TV, broadcast-first channel matching, favorite sports/leagues/teams customization, and channel pinning.
- **Universal App Search & Press-and-Hold Quick Actions**:
  - Clean header-free browsing pages powered by **Universal Search** across **Live TV channels** (+ currently airing EPG), **Movies**, **TV Shows**, and **Sports** from one screen (no unwanted TV keyboard popups).
  - Touch-and-hold on mobile or 850 ms hold-OK on TV anywhere (channels, EPG grid, VOD posters, related titles, cast, episodes, sports, search results) for quick Favorite, Resume, Restart, Catch-Up, or Hide Category actions.
- **Movies & Shows (VOD), Related Titles, Clickable Cast & Optional Simkl Sync**:
  - Separate **Movies** and **Shows** tabs with **Recently Watched** and last-10 **Favorites** shelves, independent persisted sort orders, and clean **Season** breakdowns.
  - **Optional Simkl Sync (AUTH V2)**: Connect via QR code or `simkl.com/pin` in Settings to add dedicated **Simkl Watchlist** shelves (kept separate from local Favorites), watched checkmarks on movies & individual episodes, two-way real-time scrobbling (`start`/`pause`/`stop`), and cross-device resume (**newest progress wins**). Built-in local tracking remains completely untouched when Simkl is not connected.
  - Full VOD details page with plot, genres, runtime, optional custom **TMDB API Key** (v3/v4) with Xtream fallback, **Related Titles** (placed cleanly below episodes on shows), and **clickable cast members** listing other movies and shows they appear in.
  - Resumes Movies & Episodes where you left off by default with **1-tap Start Over** everywhere, plus optional **Auto-Play Next Episode** on completion or when skipping End Credits.
- **Media3 + FFmpeg Fullscreen Player, SkipDB.tv & Clean Subtitle Defaults**:
  - Bundled Media3 FFmpeg software audio decoder for **AC-3, E-AC-3, Atmos/JOC, DTS, DTS-HD, TrueHD, MP2, FLAC, Opus, and Vorbis** with smart auto-English audio selection.
  - **Subtitles disabled by default** on Live TV, Catch-Up, Movies, Shows, and Mini-Preview (selectable anytime in the player's Subtitles / CC menu).
  - Open **SkipDB.tv** intro, recap, credits & preview skipping (with IMDb suggestion fallback, zero API key needed) and optional Auto-Skip toggle.
  - **Continuous Picture-in-Picture (PiP)** with Android 12+ auto-enter and floating Play/Pause controls, aspect ratio modes, and playback speed.
- **Reorganized 5-Page Settings & 14 Built-In Themes**:
  - Renamed from **Profiles** to **Settings** with five focused pages (**Playlists & Sync**, **Appearance & Startup**, **Playback & SkipDB**, **Categories, Simkl & Metadata**, and **Backup & Updates**) — two-pane sidebar on TV/tablet with stepped Back navigation, hub + sub-pages on phone.
  - Independent WorkManager background auto-sync schedules for Playlist and EPG, in-app **GitHub Releases updater** with per-build changelogs, animated illustrated peach branding, and **14 built-in dark & light themes** (defaulting to **Peachy Glow**).

## Build & Test
```bash
# Run unit tests
./gradlew testDebugUnitTest

# Build compact R8-shrunk release APK (auto-bumps version.properties)
./gradlew assembleRelease
```
