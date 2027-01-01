## What's New in PeachyStream v1.0.20

### New Home Page & Configurable Startup Screen
- **Home Tab on Every Device**: Added a card-and-poster **Home** screen as the default startup page across phones, tablets, and Android TV with scrollable horizontal shelves for:
  1. **Your Sports** (Today & Tomorrow for followed sports, leagues, and teams, with followed teams pinned first; automatically hidden when no games are scheduled)
  2. **Recently Watched** (combined Shows & Movies with progress bars)
  3. **Recently Watched Channels** (up to 10 most recent with live Now/Next EPG progress)
  4. **Favorite Movies**
  5. **Favorite Shows**
- **Choose Your Startup Screen**: Added a **Startup Screen** picker in **Profiles & Settings → App, Live TV & Player Preferences** so you can launch directly into **Home**, **Live TV**, **Sports**, **Movies**, **Shows**, or **Profiles** every time (included in Full Backup Export/Import).

### SkipDB Intro, Recap, Credits & Preview Fixes
- **Fixed Broken Title Lookup (404)**: Switched SkipDB title search from the wrong host (`api.skipdb.tv`) to `skipdb.tv`, added a zero-key public IMDb suggestion fallback, and handled pipe-wrapped provider prefixes (e.g. `|US| Breaking Bad (2008)`) and trailing region tags (e.g. `The Office (US)`).
- **Fixed Missing Skip Buttons When Durations Differ**: Kept SkipDB segments marked `out-of-range` (unadjusted timestamps returned when an IPTV stream's duration differs slightly from SkipDB's submission), clamped negatively-shifted `0ms` recap starts to `0`, supported open-ended credits (`outro`) when stream duration arrives late, and retried duration-agnostic lookups if duration-qualified lookups return empty.
- **Fixed Cancelled Lookup During Playback Start**: Stopped `PlayerActivity` from cancelling the in-flight SkipDB request whenever ExoPlayer updated the stream duration, and added a subtle **`OK`** pill badge on the floating skip button for Android TV remote clarity.

### Android TV Remote & Layout Refinements
- **Live EPG Back-Button Hierarchy**: Pressing **Back** while scrolling channels or programs in the Live TV guide now moves focus cleanly back to the **Categories sidebar** (highlighting your active category), and pressing **Back** again moves focus to the **Main Menu rail** on the left instead of exiting the app immediately.
- **Deliberate Press-and-Hold & No Auto-Selecting First Option**: Increased the Android TV Select/OK hold duration to **850 ms** (removing premature OS long-press triggers) and guarded quick-action popup menus against held-key repeats and release events so you can calmly browse and pick an option instead of automatically triggering Favorite.
- **2-Column Sports Hub Grid on TV**: Sports Hub now displays **2 games per row** on Android TV to make better use of widescreen displays.

---

### Install / Update
- **In-App Updater**: Open **Profiles & Settings → App Updates** (or tap the update prompt on launch) to download and install directly over v1.0.11+ with the permanent release signature.
- **Android TV / Fire TV**: Install via permanent Downloader code **`4119288`** (always downloads the latest build automatically), or grab `PeachyStream-latest.apk` / `PeachyStream-v1.0.20.apk` from Assets below.
