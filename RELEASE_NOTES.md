## What's New in PeachyStream v1.0.22

### Optional Simkl Sync (Watchlist, Watched Checkmarks & Cross-Device Progress)
- **100% Optional — Built-In Tracking Stays Untouched**: If you never connect Simkl (or disconnect later), PeachyStream's stock local **Favorites**, **Recently Watched**, and resume tracking continue working identically with zero changes.
- **TV-Friendly PIN & QR Code Linking (Simkl AUTH V2)**: Connect your Simkl account in **Settings → Categories, Simkl & Metadata** by scanning a QR code on TV or entering the 8-character code at `simkl.com/pin` (with a 1-tap browser link on phones/tablets and automatic rolling token refresh).
- **Separate Simkl Watchlist Shelves**: Keep your local Favorites completely separate while displaying dedicated **Simkl Watchlist** (*Plan to Watch* & *Watching*) shelves on **Home**, **Movies**, and **Shows** (with visible *Powered by Simkl* attribution and *View on Simkl* links on VOD detail pages).
- **Two-Way Scrobbling & Cross-Device Resume (Newest Progress Wins)**:
  - Real-time VOD scrobbling (`start`, `pause`, `stop`) for Movies and Series Episodes (never Live TV), with an **Auto-scrobble VOD playback** toggle in Settings.
  - Pulls cross-device Simkl playback resume points and watched checkmarks automatically on resume/sync — newest progress always wins across devices.
  - Efficient activities-gated incremental sync (`/sync/activities` delta checks + deletion reconciliation) to stay fast and respectful of Simkl's API limits.
- **Watchlist & Watched Controls Everywhere**: Update Simkl watchlist status (*Watching*, *Plan to Watch*, *On Hold*, *Completed*, *Dropped*) or mark Movies and individual Series Episodes watched/unwatched right from VOD detail pages and press-and-hold quick action menus (touch-and-hold on mobile, 850 ms hold-OK on TV).

---

### Install / Update
- **In-App Updater**: Open **Settings → Backup & Updates** (or tap the update prompt on launch) to download and install directly over v1.0.11+ with the permanent release signature.
- **Android TV / Fire TV**: Install via permanent Downloader code **`4119288`** (always downloads the latest build automatically), or grab `PeachyStream-latest.apk` / `PeachyStream-v1.0.22.apk` from Assets below.
