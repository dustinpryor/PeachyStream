## What's New in PeachyStream v1.0.23

### Xtream Login Stability Fix (OutOfMemoryError)
- **Streaming Xtream Authentication (~16 KB RAM)**: Replaced full-response buffering during Xtream login with a bounded streaming JSON extractor (`user_info` only) that immediately cancels the HTTP call once authentication is parsed—preventing 200+ MB OOM crashes on Android TV when a provider returns oversized auth payloads or when a full M3U `get.php` URL is pasted into the Xtream Server field.
- **Smart Server URL Normalization**: Automatically strips accidental `/player_api.php`, `/panel_api.php`, `/get.php`, `/xmltv.php`, and query strings pasted into the Xtream Server URL input.

### Android TV Live EPG Grid & Remote Upgrades
- **Auto-Hiding TV Categories Sidebar**: The left-hand categories list on Android TV now stays hidden by default so the EPG grid gets maximum screen width. Press **Back** or **Left** from the left edge to slide it open, and pick a category or press **Right** to collapse it back.
- **More Channels Visible + Sticky Program Titles**: Compacted EPG grid rows (`50 dp` on TV) to fit additional channels on screen, and aligned ongoing broadcast titles dynamically to the visible left edge so current show names never get cut off.
- **Long-Press Back to Return Fullscreen**: While a channel is playing in the top Live Mini-Preview on TV, browse around the guide freely and **long-press Back** to jump the playing preview straight back to fullscreen.
- **Optional Hide Channel Numbers**: New **Show Channel Numbers** toggle in **Settings → Appearance & Startup** hides `#channel` numbers cleanly across Live TV, EPG Grid, Live Preview, Home, and Player overlays.
- **Custom Live TV Favorites Order**: Reorder your **Favorites** category into any exact sequence via **Reorder Favorites** (or Move Up / Move Down in hold-OK quick actions). Saved across sessions, playlist re-syncs, and full app backups.

### Playback, VOD Grouping & Sports Hub Stats
- **Home Button Exits Normally by Default**: Pressing **Home** on your remote during playback now exits cleanly without shrinking into Picture-in-Picture by default. Turn **Picture-in-Picture on Home Button** on anytime in **Settings → Playback & SkipDB**.
- **Duplicate VOD Grouping & Format Picker**: Automatically merges duplicate Movies & TV Shows listed in multiple resolutions/formats (`4K UHD`, `1080p FHD`, `720p HD`, `HEVC`, `CAM`, etc.) into one clean card across **Movies**, **Shows**, **Home**, **Related Titles**, and **Universal Search**, and pops up a **Format Picker** before playback starts.
- **Sports Hub Game Details, Live Stats & League Standings**: Select any game in **Sports Hub** or **Home** to open a full **Game Details** page with period-by-period scoring breakdowns, visual team stat comparisons, top player performers, and full **League Standings** (with playing teams highlighted) alongside one-click **Watch Live**.

---

### Install / Update
- **In-App Updater**: Open **Settings → Backup & Updates** (or tap the update prompt on launch) to download and install directly over v1.0.11+ with the permanent release signature.
- **Android TV / Fire TV**: Install via permanent Downloader code **`4119288`** (always downloads the latest build automatically), or grab `PeachyStream-latest.apk` / `PeachyStream-v1.0.23.apk` from Assets below.
