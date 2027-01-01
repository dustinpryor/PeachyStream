## What's New in PeachyStream v1.0.13

### VOD Audio Decoding & Smart English Track Selection
- **Built-in FFmpeg Software Audio Decoder**: Added the Media3 FFmpeg audio extension so VOD shows & movies with **Dolby Digital (AC-3), Dolby Digital+ (E-AC-3), Dolby Atmos (E-AC-3 JOC), DTS, DTS-HD, TrueHD, MP2, FLAC, Opus, and Vorbis** audio play reliably on phones, tablets, and Android TV without missing-codec fallbacks.
- **Automatic Main English Audio Selection**: The player now prioritizes playable **Main English** audio tracks and automatically avoids falling back to Audio Description (AD), Director's Commentary, or foreign-language dubs on multi-track MKV/MP4 files.
- **Upgraded Audio & Subtitle Track Picker**: Scrollable track list showing clear Language, Codec (Dolby Digital+, AC-3, DTS, AAC, etc.), Channel Layout (Stereo, 5.1, 7.1), and Default / Audio Description badges.

### Picture-in-Picture (PiP) Playback Fix
- **Continuous PiP Playback**: Fixed an issue where switching to Picture-in-Picture paused playback until returning to fullscreen.
- **Android 12+ Seamless PiP & Floating Controls**: Added smooth auto-enter PiP on gesture-home and a working Play/Pause button right inside the floating PiP window.

### Per-Tab Custom Sorting
- **Sort Live TV, Movies & Shows Independently**: Tap the new **Sort** button in the Live TV, Movies, or Shows header to sort by Channel Number, A–Z, Z–A, Release Date (Newest/Oldest), Recently Added, Highest Rated, Favorites First, or Recently Watched. Every tab remembers your preference automatically.

### Full App Backup & Restore (Transfer Between Devices)
- **Export Everything to One File**: Back up all playlist profiles & credentials, theme, TMDB API key, auto-sync schedules, SkipDB toggles, per-tab sort orders, Sports Hub preferences, hidden categories, Live/VOD favorites, watch history, resume points, and pinned sports channels from **Profiles & Settings → Backup & Restore**.
- **Import on Any Device (Including New Setup)**: Restore your full backup from Settings or tap **Restore from PeachyStream Backup File** directly on the initial Login screen — profiles sync automatically and re-attach all favorites, watch history, episode progress, and sports pins.

---

### Install / Update
- **In-App Updater**: Open **Profiles & Settings → App Updates** (or tap the update prompt on launch) to download and install directly over v1.0.11+ with the permanent release signature.
- **Android TV / Fire TV**: Install via Downloader code **`3798495`** or download `PeachyStream-v1.0.13.apk` from Assets below.
