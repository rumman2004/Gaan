# Last update of 2026

Thank you for listening with **Gaan** throughout 2026! Release **5.9.2** brings our complete year-end experience together—adding live **Discord Rich Presence**, real-time cross-device cloud sync across **Android, iOS, and Desktop**, accurate **Replay** artist portraits, and every improvement from **5.9.00** and **5.9.01** in one unified update.

---

## Version 5.9.2

### ✨ What's New & Fixed
- **Discord Rich Presence with Official Gaan Branding:** Share what you're listening to on Discord in real time with official **Gaan** branding, song cover art, live playback timestamps, and clickable links to listen along or visit **https://gaan.website**.
- **Real-Time Cross-Device Sync:** Liked Songs, custom playlists, listening history, Replay minutes, and daily streaks now update instantaneously across **Gaan (Android)**, **Gaan iOS**, and **Gaan Desktop** using Supabase Realtime—no manual refresh or restart needed.
- **Full Historical Replay Stats & Year Selector:** Replay now shows all previous months and years accurately using synced cross-device history buckets alongside active month-by-month stats.
- **Accurate Listening History (No Phantom Songs):** Fixed automatic/unplayed history entries by stopping ExoPlayer pre-buffer and Spotify pre-match event writes, keeping Replay buckets separate from History, isolating YouTube Music account watch history under its dedicated tab, and enforcing two-way History delete/clear sync across devices.
- **Spotify Hub Card Layout Polish:** Fixed playlist title and `By <username>` author text clipping at the rounded card corners.
- **Accurate Replay Artist Portraits:** Fixed Replay artist profile image matching and metadata caching so every Top Artist displays the right artist portrait and opens cleanly into their full artist page.

---

## Version 5.9.01

### ✨ What's New & Improved
- **Editorial Home Carousel & Smarter AI Discovery:** Redesigned Multi-Browse hero showcase on Home featuring personalized **Recommended picks**, **Trending community playlists**, mood & genre discovery, tailored new releases, and a **Recommended by AI** playlist that stays automatically updated based on what you listen to.
- **Redesigned Sign-In & Welcome Screen:** A cleaner, more polished Gaan sign-in and account experience designed to get you into your music faster across **Google**, **Email & Password**, and **Guest Mode**.
- **More Reliable Live Spotify Streaming:** Faster, steadier track matching when opening Spotify playlists and Liked Songs, smoother **Facebook** sign-in inside the Spotify connection flow, and a quick **Retry unavailable** option (plus tap-to-retry on any unmatched song) so nothing gets stuck.
- **Richer Replay Stats, Artists & Story Cards:** Unified Replay listening calendars across Android, iOS, and Desktop, automatic artist portraits, and refreshed 9:16 Story Cards featuring official **Gaan** branding.

---

## Version 5.9.00

### ✨ Highlights & New Features
- **GAAN Cloud Account & Live Two-Way Sync:** Sign in with **Google**, **Email & Password**, or try **Guest Mode**—your Liked Songs, custom Playlists, Replay listening stats, and History stay synced across Android, iOS, and Desktop, even after reinstalling the app.
- **Stream Spotify Playlists Live (No Import Needed):** Connect your Spotify account in the redesigned **Spotify Hub** to browse and stream your Spotify playlists and Liked Songs in real time, matched automatically via YouTube Music. When connected, a green **Spotify** tab appears right in the floating navigation bar and a **Spotify playlists** shelf appears on Home.
- **Redesigned Home Screen & GAAN AI Picks:** Centered **Recommended picks** carousel powered by **GAAN AI**, a **Curated by GAAN AI** section, and **Your playlists** cards with 2×2 cover-art mosaics.
- **Replay Listening Stats:** Redesigned Stats screen into **Replay**—featuring total minutes listened, streak tracking, Top Artist spotlight, hourly listening activity curve, Top 50 tracks, and exportable Story Cards.
- **iOS-Inspired Startup Intro & Chime:** Clean launch brand reveal with concentric ripple rings and Gaan's signature chime.

### 🛠️ Improvements & Fixes
- **Seamless Top Bar & Branding:** Added the Gaan logo beside the **Gaan** title and matched the top bar color cleanly to the app background.
- **Unified History & Playlist Ordering:** History includes local, cloud, and Spotify tracks together, and newly liked songs stay pinned at the top of Recently Added with accurate cross-device removal sync.
- **Cleaner Account Experience:** Moved YouTube Music login to an optional toggle under **Settings → Account** and highlighted GAAN Cloud + Spotify in the quick menu; removed AI Hub clutter from Settings.
- **Upgraded About & Support Gaan Screens:** Added **https://gaan.website** under About, refined the About logo proportions, and redesigned **Support Gaan** with selectable UPI amounts (₹100 default) and live scannable QR generation.
