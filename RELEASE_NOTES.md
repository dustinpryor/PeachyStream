## What's New in PeachyStream v1.0.21

### Fixed Missing Previous & Future Sports Games
- **Individual Daily Scoreboard Fetching**: Fixed a bug where ESPN's multi-day `dates=YYYYMMDD-YYYYMMDD` range request returned HTTP 400 and caused leagues like **NBA**, **NHL**, **Premier League**, and **La Liga** to fall back to today's games only. PeachyStream now fetches each day individually (`Yesterday` through `Next 3 Days`) with timezone-safe US Eastern & UTC boundary dates across both the **Sports Hub** and **Home** screen.
- **Deduplication & Faster Concurrent Loading**: Overlapping events across timezone boundaries are deduplicated (prioritizing `LIVE` over `FINAL` and `UPCOMING`), and OkHttp per-host concurrency was raised so all leagues load together in under a second.
- **72-Hour Future EPG Matching**: Expanded the Sports Hub EPG matching window from 18 hours to 72 hours so upcoming games on future days match XMLTV guide listings automatically.

### Subtitles Disabled by Default
- **Clean Playback Start**: Subtitles and closed captions now start **off** by default for Live TV, Catch-Up, Movies, Shows, and the Live Mini-Preview. You can still enable any available subtitle track anytime from the player's **Subtitles / Closed Captions** menu.

### Reorganized Multi-Page Settings & Menu Rename
- **Renamed to Settings**: The **Profiles** menu tab has been renamed to **Settings** with a clean gear icon across phones, tablets, and Android TV.
- **5 Focused Settings Pages**: Split the long settings screen into five clean categories — **Playlists & Sync**, **Appearance & Startup**, **Playback & SkipDB**, **Categories, Metadata & Lock**, and **Backup & Updates** — featuring a two-pane sidebar layout on TVs/tablets and a hub-with-subpages layout on phones.
- **TV Remote & Focus Polish**: Added proper Back button stepping (detail pane → category list → main menu rail) and full-row remote-focusable toggle rows throughout Settings.

---

### Install / Update
- **In-App Updater**: Open **Settings → Backup & Updates** (or tap the update prompt on launch) to download and install directly over v1.0.11+ with the permanent release signature.
- **Android TV / Fire TV**: Install via permanent Downloader code **`4119288`** (always downloads the latest build automatically), or grab `PeachyStream-latest.apk` / `PeachyStream-v1.0.21.apk` from Assets below.
