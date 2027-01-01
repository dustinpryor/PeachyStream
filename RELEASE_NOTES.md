## What's New in PeachyStream v1.0.14

### Live TV Multi-Track English Audio Discovery & SAP Fix
- **Full MPEG-TS & HLS Audio Track Discovery**: Disabled chunkless HLS preparation and enabled full MPEG-TS HDMV/AC-3/DTS audio PID discovery so embedded **English AC-3 / E-AC-3** tracks on Live TV channels are always discovered and exposed in the Audio Tracks menu (even when an IPTV server's HLS manifest omits them).
- **Dynamic English Selection Over Spanish / SAP**: Live streams now automatically re-evaluate audio tracks as broadcast PMT updates arrive, switching away from Spanish / SAP secondary audio tracks to the primary English audio track automatically.

### Default VOD Resume + Start Over Everywhere
- **Resume by Default**: Tapping any movie or show episode resumes where you left off automatically (and finished titles at ≥95% watched automatically start fresh).
- **Start Over Anytime**: Added **Start Over** options across Movie details, a new **Resume / Start Over** header CTA on TV Shows, per-episode **Restart** buttons & progress bars, press-and-hold episode quick actions, a **Replay (Start Over)** button in the player top bar, and a 6.5-second **"Resumed at MM:SS • Start Over"** floating pill right after playback resumes.

### Auto-Play Next Episode & Skip End Credits Auto-Next
- **Seamless Binge Watching**: When a show episode finishes—or when you tap **Skip Credits / Next Episode** via SkipDB—PeachyStream automatically starts the next episode (including cross-season transitions like S01 finale → S02E01).
- **Settings Toggle & Backup Support**: Toggle **Auto-Play Next Episode** anytime in **Profiles & Settings → Player Preferences** (also included in Full App Backups).

---

### Install / Update
- **In-App Updater**: Open **Profiles & Settings → App Updates** (or tap the update prompt on launch) to download and install directly over v1.0.11+ with the permanent release signature.
- **Android TV / Fire TV**: Install via permanent Downloader code **`4119288`** (always downloads the latest build automatically), or grab `PeachyStream-latest.apk` / `PeachyStream-v1.0.14.apk` from Assets below.
