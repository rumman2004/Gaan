# Last update of 2026

## Version 5.9.00 — Last Update of 2026

Thank you for listening with **Gaan** throughout 2026! Version **5.9.00** brings our biggest visual, cloud, and streaming upgrade yet—unifying your music experience across mobile and desktop as we close out the year.

### ✨ Highlights & New Features
- **GAAN Cloud Account & Live Two-Way Sync:** Sign in with **Google**, **Email & Password**, or try **Guest Mode**—your Liked Songs, custom Playlists, Replay listening stats, and History now stay automatically synced across Android, iOS, and Desktop, even after reinstalling the app.
- **Stream Spotify Playlists Live (No Import Needed):** Connect your Spotify account in the redesigned **Spotify Hub** to browse and stream your Spotify playlists and Liked Songs in real time, matched automatically via YouTube Music. When connected, a green **Spotify** tab appears right in the floating navigation bar and a **Spotify playlists** shelf appears on Home.
- **Redesigned Home Screen & GAAN AI Picks:** Replaced the old home header with a centered, editorial **Recommended picks** carousel powered by **GAAN AI**, added a **Curated by GAAN AI** section, and upgraded **Your playlists** cards with 2×2 cover-art mosaics.
- **Replay Listening Stats:** Reimagined the Stats screen into **Replay**—featuring total minutes listened, streak tracking, Top Artist spotlight, hourly listening activity curve, Top 50 tracks, and exportable Story Cards.
- **iOS-Inspired Startup Intro & Chime:** Added a clean launch brand reveal with concentric ripple rings and Gaan's signature chime.

### 🛠️ Improvements & Fixes
- **Seamless Top Bar & Branding:** Added the Gaan logo beside the **Gaan** title and locked the top bar color to match the app background smoothly with no dynamic color seam.
- **Unified History & Playlist Ordering:** History now includes local, cloud, and Spotify tracks together, and newly liked songs stay pinned at the top of Recently Added with accurate cross-device removal sync.
- **Cleaner Account Experience:** Moved YouTube Music login to an optional toggle under **Settings → Account** and highlighted GAAN Cloud + Spotify in the quick menu; removed AI Hub clutter from Settings.
- **Upgraded About & Support Gaan Screens:** Added **https://gaan.website** under About, adjusted the About logo badge proportions, and redesigned **Support Gaan** with selectable UPI amounts (₹100 default) and live scannable QR generation.

## Version 5.8.97

### ✨ What's New & Improved
- **Animated Video Backgrounds:** Completely replaced the old pixelated background on the Home screen with stunning, high-quality MP4 looping video backgrounds that dynamically switch based on a 5-part time schedule (Morning, Day, Afternoon, Evening, Night).
- **Home Screen Optimization:** Removed old, unused layout rendering code and redundant pixel-art calculations, improving overall performance and reducing rendering overhead.

### 🛠️ Bug Fixes & Stability
- **Spotify Login Window Fix:** Resolved the multi-window handling issue in the Spotify Import flow, fixing the crashes that occurred during the login process.
- **Resource Cleanup:** Deleted unused placeholder XML drawables and migrated all video assets correctly to the `res/raw` directory for ExoPlayer to efficiently render.

## Version 5.8.96

### 🚀 What's New & Improved
- **Spotify Playlist Sync:** Added a new "Sync" button for imported Spotify playlists, allowing you to instantly fetch and merge newly added songs directly into the app!
- **Adaptive App Icon:** Designed a proper Adaptive Icon for Android 8+ devices so the app icon displays beautifully without a forced white background circle.
- **About Page Logo:** Restored the original glowing colors of the transparent Gaan logo in the About screen.

### 🛠️ Bug Fixes & Stability
- Fixed GitHub Actions CI pipeline issues with KSP crashes and Universal APK uploading.
- Resolved Resource "Multiple substitutions" errors caused by duplicate launcher icons.

---

## Version 5.8.95

### 🚀 What's New & Improved
- **Automated App Icons:** Completely rebuilt the Android app icon build system to automatically crop and generate high-quality launcher icons at build-time.
- **Streaming Reliability:** Synchronized internal player configurations with upstream to fix recent music streaming API breakages.

### 🛠️ Bug Fixes & Stability
- **Gradle Pipeline Stability:** Fixed a severe memory leak and crashing issue with KSP (Kotlin Symbol Processing) during the CI build process.
- **Build Toolchain Updates:** Addressed multiple APK packaging path issues and implicit dependency conflicts to ensure compatibility with Android Gradle Plugin 9.0.

---

## Version 5.8.94

### 🚀 What's New & Improved
- **Support Screen:** Introduced a new Support screen where users can view the app icon and easily make UPI donations via a static QR code.
- **Listen Together Sync:** Added robust state synchronization features to keep group listening sessions perfectly timed!
- **Your Playlists:** Added a dedicated "Your Playlists" hub for easier local playlist management.
- **Spotify Sync Engine:** Laid the architectural groundwork and database foundations for syncing updated playlists from Spotify.

### 🛠️ Bug Fixes & Stability
- Fixed several UI text visibility issues and corrected misaligned icon resources across the app.

---

## Version 5.2.93

### 🚀 What's New & Improved
- **Anime Pixel Home:** Added a dynamic anime-inspired pixel-art home greeting with time-aware greeting, clock, and date.
- **Playback & Preload:** Improved playback stream resolution caching and upcoming-track preloading.
- **Pixel Player UI:** Added lightweight pixel-art visual overlays while keeping original song artwork intact.

### 🛠️ Bug Fixes & Stability
- Improved Home screen visual consistency and playback responsiveness.

---

## Version 5.2.91

### 🚀 What's New & Improved
- **Smart Beta Updates**: Beta testers on the Nightly channel will now receive instant in-app update notifications whenever new code is pushed, without requiring manual app version updates!

### 🛠️ Bug Fixes & Stability
- **Playback Error Fixed**: Fixed the critical `IO_UNSPECIFIED (2000)` / `403` error when playing YouTube tracks by prioritizing the iOS client, bypassing recent restrictions.
- **Hero Carousel Fix**: Resolved an issue where the Home Screen hero carousel was completely invisible on certain Android devices and screen sizes.

---

## Version 5.2.90

### 🚀 What's New & Improved
- **Voice Assistant Integration**: Gaan is now fully controllable via Google Assistant and Gemini! Say "Play [Song] on Gaan" and it will instantly search and auto-play your favorite tracks.
- **Modernized Settings Menu**: Upgraded the settings profile window to a sleek, modern bottom sheet for a more intuitive user experience.
- **Enhanced Search**: Improved searchable text within settings, making it much easier to find options.
- **Community Links**: Added direct links to the official Gaan Telegram community channel in the Welcome dialog and About screen.
- **Automated Releases**: Cleaned up the release workflow and tailored the Telegram bot to deliver pristine release notes to the community.
- **Streamlined UI**: Removed unused upstream screens and settings (like lossless contributions) for a cleaner, Gaan-focused experience.

### 🛠️ Bug Fixes & Stability
- **Lyrics Rendering Fix**: Resolved a critical issue where Hindi and Punjabi lyrics would break apart, ensuring perfect text rendering.
- **Lyrics Blur Crash Fix**: Patched a crash related to lyrics blur affecting devices on Android 12+ (API 31).
- **Casting Improvements**: Fixed bugs with the volume slider and queue looping while casting to TVs and Smart Speakers.

---

## Version 5.2.89

### 🎧 Listen Together Enhancements
- Added a new "Force Sync" button to manually synchronize playback state
- Fixed a bug causing the player to get permanently out of sync when songs buffered slowly
- Fixed an issue where the player could get stuck on a previous song during rapid track changes
- Added an in-app Toast notification for incoming Join Requests so hosts never miss them

### ✨ General Enhancements
- Fixed Update Notification parsing to properly alert users of new versions
- Improved notification delivery with proper formatting
- Integrated Telegram Bot and Discord Webhook for automated release announcements
- Fixed Spotify login integration so that accounts connect and sync successfully
- Ensured Spotify playlist import functionality works properly
- Redesigned the Home Screen UI to feature a new Hero Carousel for User Playlists