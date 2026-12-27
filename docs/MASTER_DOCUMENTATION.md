# Gaan — Master Product and Screen Guide

> **Document type:** Product, user-interface, and control reference
> **Application:** Gaan
> **Documented application version:** 5.8.97
> **Last source review:** 17 October 2026

## 1. Purpose and documentation scope

This document is the single master reference for Gaan's user-facing features, screens, navigation destinations, settings, sub-settings, dialogs, sheets, and important controls. It is intended to help users, support staff, product owners, testers, and maintainers understand what each part of the application does and how the available controls behave.

The guide covers:

- The application shell, navigation, responsive layouts, and shared controls.
- The Home, Search, Listen Together, and Library areas.
- Library sub-screens such as Songs, Albums, Artists, Playlists, Mix, and Local Songs.
- Content detail screens for songs, albums, artists, playlists, charts, moods, genres, and YouTube browsing.
- The mini-player, expanded player, queue, lyrics, comments, menus, and playback dialogs.
- Recognition, login, Spotify import, backup/restore, and collaboration workflows.
- Every registered Settings category and its nested screens, including About, Appearance, Theme, Liquid Glass, Fonts, Library display options, Downloads/Storage, Privacy, AI, Integrations, Updates, and Support.
- Android entry points, permissions, external links, and source-level navigation notes.

### Evidence and verification note

This guide is based on the current repository implementation, user-visible string resources, release notes, Android manifest, and navigation definitions. The controls described here are **source-confirmed**. A complete manual runtime walkthrough was not performed while this document was generated; device-specific behavior, provider availability, account requirements, and build-variant differences may therefore affect what a user sees.

Where a feature is conditional, the condition is stated explicitly. For example, Google Cast is available only in the GMS build, while microphone recognition requires microphone permission and a compatible device.

## 2. Product overview

Gaan is an Android music application designed for streaming and managing music from a large online catalog, while also supporting local media, offline downloads, synchronized lyrics, music recognition, playlists, social listening, and extensive personalization.

### 2.1 Core capabilities

| Capability | What it provides |
| --- | --- |
| Music discovery | Home recommendations, Quick Picks, charts, new releases, moods, genres, artist pages, album pages, playlist pages, and YouTube browsing. |
| Search | Search the online catalog or the local library, inspect suggestions and history, and open songs, artists, albums, playlists, and videos. |
| Playback | Background playback, play queue, shuffle, repeat, radio, crossfade, gapless playback, audio quality selection, preloading, and error recovery. |
| Offline listening | Download songs, albums, and playlists; manage downloaded content and cache storage; play downloaded content without a network connection. |
| Library management | Like content, save it to the library, create local playlists, import playlists, sort and filter content, and bulk-manage selections. |
| Lyrics | Multiple lyric providers, synchronized lyrics, translation, romanization, animations, text layout options, lyric search, editing, and offset correction. |
| Personalization | Theme and color controls, display density, grid size, player styles, fonts, Liquid Glass effects, haptics, and navigation preferences. |
| Recognition | Identify nearby music through Echo Find, play the match, save recognition history, and manage previous recognition results. |
| Social listening | Create or join Listen Together rooms, synchronize playback, approve requests, manage participants, and use room chat. |
| Integrations | YouTube Music account login, Spotify import, Discord Rich Presence, Last.fm, ListenBrainz, Google Cast, and optional proxy support. |
| Maintenance | In-app update checks, changelog, commit history, playback logs, service uptime checks, backup/restore, and Echo Extractor status. |

### 2.2 Build and platform context

The Android application targets modern Android releases and supports devices from API 26 onward. The project defines two primary variant families:

- **FOSS:** does not include Google Play Services-based Cast functionality.
- **GMS:** includes Google Cast support when the required Google services are available.

The interface adapts between phone, landscape, and larger-screen layouts. Depending on the screen size and orientation, the application may use a bottom navigation bar, floating navigation bar, traditional floating toolbar, or navigation rail.

### 2.3 Feature and release highlights

The repository README and release notes also describe the following product highlights. Availability can depend on provider support, build variant, account state, or the current release configuration:

- Ad-free online playback and background playback.
- High-fidelity and lossless-oriented playback work, with the current inspected Player settings exposing the `Opus` quality option and YouTube Music audio for downloads.
- Data Saver Mode (Beta), which reduces lyrics, video, preload, and background-sync activity.
- Offline downloads for songs, albums, and playlists.
- Crossfade, gapless playback, canvas animation, and audio normalization.
- Echo Brain/AI-assisted queue recommendations and AI playlist tools.
- Podcast and local-media support where the provider/content source exposes those items.
- Dynamic-island-style or enhanced playback notification behavior on supported Android devices.
- Time-aware animated Home backgrounds that can switch between Morning, Day, Afternoon, Evening, and Night artwork/video phases in the current release.
- Odesli/Song.link-style cross-platform sharing where available through the share flow.
- Direct ringtone creation from supported songs.
- Pause-on-mute and resume-on-Bluetooth behavior.
- High refresh rate, display-density, grid-size, and artwork presentation controls.
- Filters for video songs, explicit content, and YouTube Shorts.


## 3. Application shell and shared controls

The application shell surrounds most screens with a common top bar, navigation surface, persistent playback controls, and standard loading/error states.

### 3.1 Launch and entry behavior

Gaan can be opened through the launcher, Android music-player intents, shared text, YouTube links, Gaan share links, Listen Together invitations, voice search, and launcher shortcuts. A deep link may open a song, album, artist, playlist, search result, browse page, or collaboration room directly.

On first launch, the application may show the Welcome dialog. The dialog provides project links, community links, developer/social links, donation access, the source repository, and a **Continue** action.

### 3.2 Top bar controls

The top bar changes by destination and state. Common controls include:

- **Back:** returns to the previous screen or the parent library/content screen.
- **Search:** opens the search input or filters the current screen.
- **History:** opens listening history.
- **Stats:** opens listening statistics.
- **Listen Together:** opens the collaboration screen from the top bar when enabled.
- **Settings:** opens the Settings screen or a settings profile sheet, depending on the current shell configuration.
- **More options:** opens the context menu for the current content or screen.
- **Select:** enters multi-selection mode on screens that support bulk actions.
- **Clear:** clears a search query or a temporary input field.
- **Refresh:** reloads remote content, recommendations, provider data, or imported sources.

Top-bar actions are context-sensitive. A screen may replace the normal title with a search field, selection count, loading indicator, or content title.

### 3.3 Primary navigation

The primary navigation destinations are:

1. **Home** — recommendations and discovery.
2. **Search** — online and local search.
3. **Listen Together** — synchronized listening rooms.
4. **Library** — saved, downloaded, local, and organized content.

On larger layouts, these destinations may appear in a navigation rail or floating navigation toolbar. The active destination is visually indicated by the selected icon and label.

### 3.4 Persistent mini-player

When a song is loaded, the mini-player normally remains visible above the navigation surface. Depending on the selected design, it may appear as a standard row or a floating/glass surface.

The mini-player can expose:

- Album artwork or a canvas/video background.
- Song title and artist.
- Play/pause.
- Previous and next track.
- Progress indicator or progress ring.
- Cast or external-device indication.
- Bluetooth/audio-device indication.
- Swipe gestures on artwork to change songs, when enabled.
- Tap-to-expand behavior for the full player.

The mini-player background can use the default surface, a gradient, artwork-derived color, glow, live mesh, pure black, or Liquid Glass, depending on Appearance settings.

### 3.5 Common content interactions

Most songs, albums, artists, and playlists support the following interaction pattern:

- **Tap:** opens or plays the item, depending on the item type and screen.
- **Long press:** opens the item menu.
- **Overflow button:** opens the same or a reduced item menu.
- **Swipe:** may add a song to the queue, play it next, or remove it from a playlist when the relevant Appearance settings are enabled.
- **Selection:** enables bulk play, queue, library, like, download, or delete actions.

### 3.6 Shared loading, empty, and error states

Screens use shimmer placeholders while remote content is loading. Empty states explain what will appear after the user adds content or completes setup. Common recovery controls include **Retry**, **Refresh**, **Cancel**, **Back**, and **Continue**.

Playback errors can distinguish between no stream, no network connection, timeout, and unknown failure. When configured, the player can automatically skip to the next song after a playback error.

## 4. Main screens

### 4.1 Home screen

**Route:** `home`
**Purpose:** Provide a personalized starting point for discovery and return listening.

#### Main content areas

The Home screen can present a combination of the following sections, depending on account state, history, settings, and available remote data:

- **Quick Picks:** short-list recommendations based on listening activity. A message is shown when there is not enough listening data to generate them.
- **Forgotten favorites:** previously liked or frequently played content that has not been visited recently.
- **Keep listening:** recently played items and unfinished listening paths.
- **Your YouTube playlists:** playlists associated with the signed-in account or available through the configured content source.
- **Similar to:** recommendations related to recent or current listening.
- **New release albums:** recently released albums and related content.
- **Hero or featured carousel:** highlighted playlists or recommendations, including time-aware visual presentation where enabled by the current release.

#### Home controls

- Tap a song to play it.
- Tap an album, artist, or playlist card to open its detail screen.
- Use the item overflow or long-press menu for queue, library, download, share, and metadata actions.
- Use the Home top-bar shortcuts for History, Stats, Listen Together, Settings, or Account when displayed.
- Scroll vertically through sections; horizontal shelves may support snapping and paging.
- Use **Retry** or **Refresh** when a remote section fails to load.

### 4.2 Search

**Input route:** `search_input`
**Result route:** `search/{query}`
**Purpose:** Find online catalog content or content already stored in the local library.

#### Search controls

- **Search field:** enter a song, artist, album, playlist, or free-text query.
- **Online/Local switch:** choose the YouTube Music/online catalog or the device/app library.
- **Search history:** reopen previous queries; history can be paused or cleared in Privacy settings.
- **Suggestions:** use provider suggestions while typing.
- **Clear:** remove the current query.
- **Back:** dismiss the input or return to the previous screen.

#### Search result areas

Online search can expose sections or tabs for songs, videos, albums, artists, playlists, Explore, suggestions, and related content. Local search can expose songs, albums, artists, playlists, and local files.

Result actions include:

- Play or open the result.
- Start radio from a song, artist, album, or playlist.
- Add to queue or play next.
- Add/remove from the library or liked collection.
- Download or remove a download.
- Share the item.
- Open the associated artist, album, or playlist.
- Open the item context menu.

### 4.3 Listen Together

**Routes:** `listen_together`, `listen_together_from_topbar`
**Purpose:** Synchronize music playback with other participants in a shared room.

#### Room controls

- **Create room:** create a new listening room and become its host.
- **Join room:** enter a room code or invitation link.
- **Server/username:** choose the configured server and identify the participant.
- **Connected users:** view current participants.
- **Host controls:** approve or reject join requests, approve or reject song suggestions, kick users, permanently block users, or transfer room ownership.
- **Force resync:** manually align playback with the host.
- **Leave room:** disconnect from the current room.
- **Room link/code:** copy an invitation link or room code.
- **Chat:** open the room conversation.
- **Settings:** open Listen Together integration settings.

Room behavior may include host-volume synchronization, automatic approval, smart network resynchronization, and participant blocking. The host and guest controls shown depend on role and room state.

#### Listen Together chat

**Route:** `listen_together/chat`

The chat surface supports reading room messages, opening reply/detail views when available, sending or interacting with messages according to the current implementation, and returning to the room with **Back** or **Close**.

### 4.4 Library overview

**Route:** `library`
**Purpose:** Organize personal, downloaded, imported, and local content.

The Library screen uses filter chips or tabs to switch among:

- **Playlists**
- **Songs**
- **Albums**
- **Artists**
- **Local**

Depending on the selected chip, the screen opens the corresponding library sub-screen described in Section 5. The main Library screen also provides creation and import actions:

- **Create playlist:** create a normal local playlist.
- **Create with AI:** create a playlist from an AI prompt when AI recommendations are configured.
- **Import from Spotify:** connect Spotify and import selected playlists or liked songs.
- **Import YouTube Music playlist:** paste or open a YouTube playlist link.
- **Back:** return from a sub-screen to the main Library chip view before leaving Library.

## 5. Library screens and personal collections

### 5.1 Library Songs

The Songs library is the central list for track-level personal collections. It can expose filters for:

- **Liked:** songs marked as liked.
- **Library:** songs saved to the library.
- **Uploaded:** content associated with an uploaded or account-backed collection when available.
- **Downloaded:** songs stored for offline playback.
- **Exported:** songs exported through the application's supported export flow.

Controls include:

- **Filter chips:** switch between the collections above.
- **Sort:** sort by date added, name, artist, year, length, play time, or custom order where supported.
- **Shuffle:** start shuffled playback for the current collection.
- **Search:** filter the current song list.
- **Selection mode:** select one or more songs for bulk actions.
- **Song menu:** play, queue, like, library, download, share, edit metadata, remove from the current collection, view artist/album, refetch metadata, or open details.

The screen shows an item count and an empty-state message when the selected collection has no songs.

### 5.2 Library Albums

The Albums library provides album-level organization. Available filters include **Liked**, **Library**, and **Uploaded** where the corresponding data exists. The screen supports:

- List or grid presentation.
- Sorting by date added, name, artist, year, song count, or custom order.
- Explicit-content filtering when the content setting is enabled.
- Album tap navigation.
- Long-press or overflow menu actions for play, shuffle, queue, library, download, share, and removal.
- Account-backed synchronization when the source supports it.

### 5.3 Library Artists

The Artists library provides artist-level organization. It supports:

- **Liked** and **Library** filters.
- List/grid display switching.
- Sorting by name, date added, or other supported sort modes.
- Artist navigation.
- Long-press or overflow actions such as play, shuffle, add/remove from library, and share.
- Synchronization for account-backed collections when available.

### 5.4 Library Playlists

The Playlists library is the primary hub for saved and generated playlists. It can include:

- User-created local playlists.
- Liked Songs.
- Downloaded Songs.
- Uploaded Songs.
- Exported Songs.
- Cached Songs.
- Top Songs or other automatically generated playlists.
- Spotify-imported playlists.
- YouTube Music or online playlists.

**Important navigation note:** Liked Songs and Downloaded Songs are presented as library filters/automatic playlists rather than separate registered top-level routes in the current navigation graph. They still have their own collection behavior, menus, sorting, and bulk actions as described below.

Visibility for automatic collections can be controlled individually in **Settings > Appearance > Library and playlist visibility**. The screen supports:

- **Auto-playlist buttons:** quickly open generated collections.
- **Sort:** date added, name, song count, or custom order.
- **List/grid toggle:** change the collection presentation.
- **Playlist tap:** open the playlist.
- **Long press/overflow:** play, shuffle, queue, share, download, rename, delete, sync, pin to Speed Dial, or change playlist artwork where applicable.
- **Create playlist:** create a normal or AI-assisted playlist.

### 5.5 Library Mix

The Mix surface combines library albums, artists, and playlists into a consolidated view. It supports:

- Pinned playlists and Speed Dial items.
- Pull-to-refresh for library content.
- Quick access to local and automatic playlists.
- Tap navigation to the selected album, artist, or playlist.
- Long-press menus for the relevant item type.

### 5.6 Local Songs

**Route:** `local_songs`
**Purpose:** Browse and play audio files stored on the device.

Controls and setup options include:

- **Search:** filter scanned local files.
- **Sort:** change the local-file ordering.
- **Scan settings:** configure scan behavior.
- **Storage permission:** grant the Android permission required to read audio files.
- **Minimum duration:** exclude files shorter than the selected threshold.
- **Excluded folders:** prevent selected directories from being scanned.
- **Scan status:** view whether scanning is running, complete, or requires attention.
- **Play/queue:** play a local song or add it to the queue.
- **Song menu:** edit metadata where supported, add to a playlist, share, remove, or inspect details.

## 6. Discovery and content screens

### 6.1 History

**Route:** `history`
**Purpose:** Review previously played content.

The History screen can switch between local history and authenticated remote/account history using source chips. It provides:

- Search within history.
- Date grouping such as Today, Yesterday, This week, and Last week.
- Tap to play or add a history item to the queue.
- Per-song menus, including removal from history and normal song actions.
- Selection mode with select-all and bulk actions.
- Shuffle playback for the visible history collection.

History retention and pausing are controlled in **Settings > Privacy**. The player can also use history for recommendations, Quick Picks, and similar-content features.

### 6.2 Statistics and Listening Summary

**Route:** `stats`
**Purpose:** Show listening trends and most-played content.

Time-range selectors include:

- Continuous/all-time.
- Weekly.
- Monthly.
- Yearly.

The screen can show:

- Most played songs.
- Most played artists.
- Most played albums.
- Tap navigation to the corresponding content.
- Item menus for playback, queue, library, download, and sharing.
- Shuffle for the most-played song collection.
- **Activity history** bottom sheet with total listening time and unique songs, artists, and albums for the selected period.

### 6.3 Charts and Explore

**Routes:** `charts_screen` and the Explore area inside discovery/search

Charts and Explore present remote discovery shelves such as:

- Trending music.
- Top music videos.
- New releases.
- Mood and genre entry points.
- Featured songs, albums, artists, and playlists.

Controls include horizontal shelf scrolling/snapping, tap navigation, song playback, item menus, and **Retry/Refresh** when a provider request fails.

### 6.4 Mood and Genres

**Route:** `mood_and_genres`
**Purpose:** Browse curated moods and genre categories.

The layout adapts to the device: a two-column portrait arrangement and a wider multi-column layout in landscape or larger windows. Each mood or genre tile opens the relevant YouTube browse result. The screen supports standard back navigation and loading placeholders.

### 6.5 New Releases

**Route:** `new_release`
**Purpose:** Browse recently released albums and related tracks.

Users can scroll release shelves, open an album, play or shuffle content, and use album menus for queue, library, download, sharing, and related actions.

### 6.6 Generic Browse

**Route:** `browse/{browseId}`
**Purpose:** Render a provider browse page for a remote category, shelf, or collection.

The page uses adaptive grids for albums, playlists, and artists. Controls include:

- Tap an item to navigate to its detail screen.
- Long press or overflow to open the relevant YouTube album, playlist, or artist menu.
- Scroll through paginated content.
- **Back** to the previous page.
- Long-press back behavior that can return to the main screen when supported.
- Shimmer loading placeholders and retry behavior.

### 6.7 YouTube Browse

**Route:** `youtube_browse/{browseId}?params={params}`
**Purpose:** Display a YouTube/YouTube Music browse response that is not represented by a dedicated Gaan screen.

The screen supports songs, albums, artists, playlists, videos, and provider-specific sections. Users can play songs, start radio, open album/artist/playlist pages, and long-press any supported item to open its context menu.

### 6.8 Online search results

**Route:** `search/{query}`

The online result screen presents the result set for a submitted query. In addition to playback and navigation, it can offer:

- Artist and album navigation.
- Video playback.
- Playlist import or saving.
- Add to queue/play next.
- Like/library/download/share actions.
- Selection and bulk actions where the result type permits it.

### 6.9 Album screen

**Route:** `album/{albumId}`

An album page contains album artwork, title, artist, metadata, description/canvas where available, and a track list. Controls include:

- **Play:** play the album from the beginning.
- **Shuffle:** shuffle the album.
- **Radio:** start a related radio queue.
- **Like/library:** save or remove the album and its supported content.
- **Download:** download the album or remove its download.
- **Share:** share the album.
- **More:** open the album menu.
- **Track selection:** play individual songs, queue them, or open song menus.
- **Other versions/related content:** inspect alternate versions or related albums when provided.

### 6.10 Artist screen

**Route:** `artist/{artistId}`

An artist page can contain the artist image/background video, name, description, subscriber count, monthly listeners, songs, albums, playlists, and videos. The visible metadata is controlled by Content settings.

Controls include:

- **Play/Radio:** start artist playback or a radio queue.
- **Shuffle:** shuffle the artist's available songs.
- **Subscribe/library:** save or subscribe to the artist when the provider supports it.
- **Share:** share the artist.
- **More:** open artist actions.
- **Songs:** open `artist/{artistId}/songs`.
- **Albums:** open `artist/{artistId}/albums`.
- **Additional items:** open the provider browse list for more artist content.
- **Artist video/background video:** play or view artist media when enabled.

### 6.11 Artist songs, albums, and items

**Routes:**

- `artist/{artistId}/songs`
- `artist/{artistId}/albums`
- `artist/{artistId}/items?browseId={browseId}?params={params}`

These screens provide expanded artist catalogs. Users can scroll, search where available, sort or filter the returned content, tap items to open them, and use long-press/overflow menus for playback, queue, library, download, share, and navigation actions.

### 6.12 Account content screen

**Route:** `account`
**Purpose:** Browse account-backed playlists, albums, and artists.

The screen provides filter chips for playlists, albums, and artists, then renders the selected collection in a grid or list. Tap navigation and long-press menus use the same actions as the corresponding library/content types. An authenticated account may be required for the data to load.

## 7. Playlist screens

### 7.1 Online playlist

**Route:** `online_playlist/{playlistId}`
**Purpose:** Display a remote playlist and make it available for playback or local use.

Controls include:

- **Save/add to library:** save the playlist locally or to the account-backed library when supported.
- **Play:** play the playlist in order.
- **Shuffle:** play the playlist in random order.
- **Download:** download playlist songs or remove their downloads.
- **Share:** share the playlist.
- **Search:** filter the playlist's songs.
- **More:** rename/save/import/sync or open related actions when applicable.
- **Selection mode:** select multiple tracks for bulk queue, download, library, like, or removal actions.
- **Load more:** request additional playlist pages as the list is scrolled.
- **Related content:** browse related playlists when supplied by the provider.

### 7.2 Local playlist

**Route:** `local_playlist/{playlistId}`
**Purpose:** Manage a playlist stored in Gaan's local database.

The local playlist screen supports:

- **Play** and **Shuffle**.
- **Add to queue** and **Play next**.
- **Edit/rename:** change the playlist name.
- **Custom cover:** choose an image, crop it, replace it, or remove it.
- **Lock/unlock:** protect the playlist from accidental structural changes.
- **Drag reorder:** arrange songs in a custom order.
- **Swipe to remove:** remove a song according to the configured swipe behavior.
- **CSV export:** export playlist songs to a CSV file.
- **Spotify/YouTube sync:** refresh or merge source content when the playlist was imported or linked.
- **Modify with AI:** send an instruction such as “remove sad songs” or “add some 90s hits” when AI is configured.
- **Download/remove download:** manage offline copies.
- **Selection mode:** bulk queue, download, library, like, or remove actions.
- **Search:** filter the playlist.

Deleting a playlist uses a confirmation dialog. Removing all downloaded songs from a downloaded collection also requires confirmation.

### 7.3 Automatic playlists

**Route:** `auto_playlist/{playlist}`

Automatic playlists are generated collections such as Liked Songs, Downloaded Songs, Uploaded Songs, and Exported Songs. The screen supports:

- Mode/filter selection for the available automatic collections.
- Refreshing the generated contents.
- Search and sorting.
- Play, shuffle, queue, play next, and download actions.
- Selection mode and bulk operations.
- Per-song menus.

The visibility of automatic playlist entries is controlled from Appearance settings.

### 7.4 Cache playlist

**Route:** `cache_playlist/{playlist}`

The Cache playlist lists songs available in the application cache. It provides search, sorting, play, shuffle, queue, download/removal, selection mode, and per-song details/menu actions.

### 7.5 Top playlist

**Route:** `top_playlist/{top}`

The Top playlist presents most-played or top-ranked songs for a selected period. Period filters include all time, day, week, month, and year where available. Controls include search, play, shuffle, queue, download, selection mode, and per-song menus.

## 8. Player, queue, and lyrics surfaces

### 8.1 Expanded player

The expanded player is a bottom sheet or full-screen player opened from the mini-player. It can display artwork, canvas/video backgrounds, lyrics, player controls, and the queue.

#### Playback controls

- **Play/Pause:** start or pause the current song.
- **Previous/Next:** move through the queue.
- **Replay:** restart the current track when playback has ended.
- **Seek bar:** move to a position in the track. The selected slider style may be default, squiggly, wavy, or another configured design.
- **Volume slider:** adjust output volume when available.
- **Like/Unlike:** add or remove the current song from liked content.
- **Download/Remove download:** make the current song available offline or remove the local copy.
- **Shuffle:** toggle queue shuffle.
- **Repeat:** switch between off, repeat-one, and repeat-all.
- **Queue:** open the current queue.
- **Lyrics:** open or expand lyrics/full-screen lyrics.
- **Comments:** open the comments sheet when the comment button is enabled.
- **Audio devices:** select a phone, wired headset, Bluetooth device, HDMI route, or Cast target where available.
- **Sleep timer:** stop playback after a selected number of minutes or at the end of the song.
- **More:** open Player Menu.

The player can show codec, bitrate, sample rate, loudness, and other technical details when the relevant display setting is enabled. Cast playback may show Cast-specific seeking and volume controls.

#### Player navigation and metadata actions

The player can open the current artist or album, copy title/artist information, share the current song, start radio, add to library, set a ringtone, open an equalizer, and open tempo/pitch controls.

### 8.2 Queue

The queue surface shows the queue count and duration and provides:

- **Queue lock/unlock:** prevent or allow reordering and removal.
- **Drag reorder:** change playback order.
- **Swipe to remove:** remove a queued item, with Undo feedback where available.
- **Shuffle and repeat:** change queue playback order.
- **Radio:** start or continue a radio queue.
- **Like current song:** like the active item without leaving the queue.
- **Sleep timer:** configure playback termination.
- **Inline lyrics:** display lyrics alongside queue playback.
- **Comments:** open comments for the active track.
- **Audio-device picker:** change the output route.
- **Selection mode:** select multiple queue items for bulk actions.
- **Queue item menu:** play, remove, move, download, open artist/album, refetch, or view details.

When Automix or similar-content recommendations are active, the queue may show recommended items with controls to play next or add to the queue. A recommendation explanation dialog may be available from the queue menu.

### 8.3 Full-screen lyrics

Full-screen lyrics can show synchronized, word-by-word, fluid, metro, or standard lyric animations depending on the selected style and provider response.

Controls and gestures include:

- Tap a lyric line to seek to that position when **Lyrics click to change** is enabled.
- Swipe left or right in the title/artist region to change songs when enabled.
- Use the thumbnail play/pause overlay when enabled.
- Change lyric translation mode or language.
- Open the Lyrics menu to edit, refetch, search, translate, romanize, or adjust offset.
- Use the fullscreen status-bar setting to hide or retain the Android status bar.
- Adjust text position, size, line spacing, glow, blur, and auto-scroll behavior from Appearance settings.

### 8.4 Lyrics menu and lyric dialogs

The Lyrics menu can contain:

- **Edit lyrics:** replace or correct lyric text.
- **Refetch/search lyrics:** request lyrics again or search online providers.
- **Translation:** toggle available translation or AI translation.
- **Romanization:** enable or change romanization for the current song.
- **Offset:** shift lyrics timing forward or backward.
- **Provider result selection:** choose among returned lyric providers/results.

The provider priority list can be reordered in Content settings. The available providers include the configured combinations of LrcLib, KuGou, Better Lyrics, SimpMusic, YouLyPlus, and PaxSenix.

### 8.5 Player and content menus

#### Song menu

The Song menu can include:

- Start radio.
- Add to playlist.
- Share.
- Suggest the song to the host in a Listen Together room.
- Edit title and artist metadata.
- Play next or add to queue.
- Pin to Speed Dial.
- Add/remove from library and liked content.
- Remove from history, playlist, or cache.
- Download/remove download.
- Export as MP3 when enabled.
- Set as ringtone.
- View artist or album.
- Refetch metadata/cache.
- View media details.

#### Album, artist, and playlist menus

These menus provide the actions appropriate to the content type, normally including play, shuffle, queue, play next, add/remove library, like/favorite, share, download, Speed Dial pinning, navigation, rename/delete for local playlists, sync for imported playlists, and related-content actions.

#### YouTube menus

YouTube song, album, artist, playlist, and selection menus add provider actions such as opening remote playback endpoints, importing a playlist, selecting multiple remote items, and sharing the source URL.

#### Bulk selection menus

Selection menus support combinations of:

- Play and shuffle selected songs.
- Add selected songs to the queue.
- Add/remove selected songs from the library or likes.
- Download/remove downloads.
- Delete/remove from the current list, history, or playlist.
- Share or export selected content where supported.

Confirmation dialogs appear for destructive or large-scale operations.

### 8.6 Supporting playback dialogs and sheets

- **Audio-device picker:** choose the current output device.
- **Equalizer:** open the standard or Axion equalizer interface.
- **Tempo and Pitch:** adjust playback tempo and pitch.
- **Sleep timer:** stop after a duration or at the end of the current song.
- **Ringtone trimmer:** select a start/end range before creating a ringtone.
- **Ringtone progress:** show ringtone creation progress and completion/failure.
- **Playback logs:** inspect, copy, or clear logs used for troubleshooting.
- **Media details:** inspect media ID, MIME type, codecs, bitrate, sample rate, loudness, volume, file size, and related metadata.
- **Custom thumbnail:** choose a custom image from the device or remove the custom image.
- **Comments sheet:** browse comments, load more, open a reply/detail view, and close the sheet.

## 9. Recognition, authentication, and import workflows

### 9.1 Echo Find recognition

**Routes:** `recognition` and `recognition_history`
**Purpose:** Identify music playing nearby and keep a local record of recognition results.

#### Recognition screen states

The recognition screen can display the following states:

- **Ready:** waiting for the user to begin recognition.
- **Listening:** microphone capture is active.
- **Processing:** captured audio is being analyzed.
- **Success:** a matching song has been found.
- **No match:** no confident result was returned.
- **Error:** recognition failed or a required service was unavailable.

Controls include:

- **Start/Listen:** begin microphone recognition.
- **Retry:** run recognition again after a no-match or error state.
- **Play recognized song:** search for and play the matched content.
- **Save to history:** retain the recognition result.
- **Recognition history:** open previous results.
- **Back:** leave the recognition screen.

The first recognition attempt may request microphone permission. Android notification access may also be used when recognition is started through the Quick Settings tile or a recognition notification.

### 9.2 Recognition history

Recognition history supports:

- Search within saved recognition results.
- Date-grouped browsing.
- Tap to play or open a result.
- Delete an individual result.
- Clear all results with confirmation.
- Retry or recover from missing metadata where supported.

### 9.3 YouTube Music login

**Route:** `login`
**Purpose:** Authenticate an account for account-backed browsing, synchronization, and remote library features.

The login screen uses an embedded web view for the provider login flow. After successful authentication, the application captures the required visitor data, data-sync identifier, cookies, and account metadata, validates the session, stores the account state locally, and may restart the application to apply the account.

Controls and behavior include:

- Web view navigation and back navigation.
- Provider login form and consent controls displayed by the provider.
- Validation feedback for failed login.
- Account metadata confirmation after login.
- App restart or return-to-app behavior after success.

Do not enter account passwords, cookies, or tokens into support messages or documentation.

### 9.4 Spotify import

**Route:** `settings/spotify_import`
**Purpose:** Mirror Spotify playlists and saved tracks into local Gaan playlists.

#### Connection controls

- **Connect Spotify:** open the Spotify login web view.
- **Logout:** clear the Spotify session.
- **Refresh Spotify library:** fetch the current Spotify sources.
- **Account status:** show the connected account or that Spotify is not connected.

#### Source selection controls

- **Playlist list:** choose playlists to import.
- **Spotify Liked Songs:** include saved tracks as an import source.
- **Select all:** select every available source.
- **Clear:** remove the current selection.
- **Import selected:** start the import process.
- **Import by link:** paste a Spotify playlist link, validate it, and add it as an import source even when it is not owned by the user.

#### Import progress and completion

The import flow can show loading, progress, cancel, error, and completion dialogs. Progress can include the current source, source count, track count, imported count, and failed count. The completion screen summarizes successful and failed sources. Imported playlists can then be opened and managed like other local playlists.

### 9.5 Backup, restore, and playlist file import

The Backup and Restore screen supports:

- **Local Backup:** create a local backup file through the Android document picker.
- **Restore:** restore a previously created local backup.
- **Import local file:** open the import flow.
- **Import M3U playlist:** import a playlist in M3U format.
- **Import CSV playlist:** import a CSV playlist.
- **CSV column mapping:** map source columns to title, artist, album, and other fields.
- **CSV import progress:** monitor import progress and failures.
- **Imported-song playlist selection:** choose where imported songs should be stored.

Backup and restore operations provide success/failure feedback. The user should keep backup files in a safe location and verify the selected destination before overwriting or restoring data.

## 10. Settings master index

**Route:** `settings`
**Purpose:** Configure the application globally.

The Settings screen contains a search field and category entries. Typing searches category names, descriptions, and indexed setting labels. The **Clear** icon removes the query. Selecting a result opens the relevant category and may highlight the matching control.

### 10.1 Settings categories

| Category | Primary route | Scope |
| --- | --- | --- |
| Account | `settings/account` | Login, account-backed browsing, YouTube Music sync, Discord, Last.fm, and ListenBrainz. |
| AI Lyrics Translation | `settings/ai` | Provider credentials, models, translation behavior, and AI recommendations. |
| Appearance | `settings/appearance` | Theme, layout, player design, lyrics presentation, fonts, density, and library visibility. |
| Player and Audio | `settings/player` | Quality, queue, preloading, crossfade, normalization, Cast, and playback behavior. |
| Listen Together | `listen_together` / `settings/integrations/listen_together` | The top-level Settings entry opens the room; the integration route contains server, synchronization, blocked-user, and log controls. |
| Content | `settings/content` | Language, region, filtering, proxy, lyrics providers, recommendations, and network behavior. |
| Privacy | `settings/privacy` | Listening/search history, screenshot protection, and clearing data. |
| Storage | `settings/storage` | Downloads, export directory, song cache, image cache, and cache limits. |
| Backup & Restore | `settings/backup_restore` | Local backup, restore, and playlist imports. |
| System Update | `settings/update` | Version, update checks, update notifications, downloaded APKs, changelog, and commits. |
| About | `settings/about` | Application identity, version, license, links, and project information. |
| Support Gaan | `settings/support` | Project support and donation information. |

The Settings screen also exposes Android **Supported Links** on Android 12 and later. This opens the system app-link settings for Gaan.

## 11. Settings: Account

**Route:** `settings/account`
**Purpose:** Manage the signed-in account and account-connected services.

### Account controls

- **Login / Log in:** open the YouTube Music login screen.
- **Account profile:** view the current account or the `Not logged in` state.
- **Use login for browsing content:** use the account session when retrieving browse results. This can influence visible content and may expose account-only or premium-only results.
- **YouTube Music sync:** synchronize account-backed content where supported.
- **Advanced login:** open the InnerTube cookie/token editor.
- **Token visibility:** tap to show a hidden token; tap again to copy or edit it.
- **Token validation:** validate an advanced token/session; the current implementation expects the required `SAPISID` value.
- **Log out:** open the logout confirmation dialog.

### Logout choices

The logout dialog provides:

- **Keep data:** remove the account session while retaining local library and other application data.
- **Clear synced content:** log out and remove account-synchronized data.
- **Cancel:** close the dialog without changing the account.

### Account integrations

The Account screen links to:

- Discord integration.
- Last.fm integration.
- ListenBrainz scrobbling and token configuration.
- Other account-backed features listed by the current build.

## 12. Settings: AI Lyrics Translation and recommendations

**Route:** `settings/ai`
**Purpose:** Configure translation providers and AI-assisted recommendations.

### Provider controls

The provider selector can include:

- OpenRouter.
- OpenAI.
- Perplexity.
- Claude/Anthropic.
- Gemini.
- xAI.
- Mistral.
- NVIDIA.
- Groq.
- Puter.
- DeepL.
- Custom provider.

The exact list and available fields depend on the selected provider.

### Credential and model controls

- **API key:** enter or replace the provider key.
- **DeepL API key:** configure the separate DeepL credential when DeepL is selected.
- **Base URL:** configure a custom OpenAI-compatible endpoint.
- **Model:** select a provider model.
- **Custom model:** enter a model identifier when the provider supports it.
- **Provider help:** open provider-specific setup guidance and key links.
- **Setup guide:** open the in-app guidance for obtaining credentials and configuring the selected provider.

### Translation controls

- **Translation mode:** choose Literal or Transcribed output.
- **Target language:** choose the language for translated lyrics.
- **DeepL formality:** when DeepL is selected, choose Default, More Formal, or Less Formal where supported.
- **Auto Translate:** translate lyrics automatically when a translation is available or requested.
- **AI Recommendations:** enable a periodically refreshed custom playlist based on listening preferences.
- **Refresh Recommendations:** request a new AI-generated recommendation set.

API keys are sensitive data. Store them only in the application configuration and do not include them in issue reports, screenshots, commits, or this documentation.

## 13. Settings: Appearance

**Route:** `settings/appearance`
**Purpose:** Control theme, layout, player presentation, lyrics presentation, navigation, and library visibility.

### 13.1 General appearance and layout

- **Theme / Theme & Colors:** open the Theme screen.
- **Dynamic theme:** use system/device-derived colors where supported.
- **High refresh rate:** request smoother rendering on compatible devices.
- **Haptics:** enable tactile feedback for scrolling, clicking, and interaction.
- **Default open tab:** choose the tab shown when the application starts.
- **Default library chip:** choose the initial Library category.
- **Display density:** adjust interface scale. A restart may be required for the change to take effect.
- **Grid cell size:** choose a small or large grid presentation.
- **Floating navigation bar:** use an iOS-style floating tab bar that can shrink while scrolling.
- **Listen Together in top bar:** show or hide the Listen Together shortcut in the top bar.
- **Swipe to add/play next:** configure directional song swipes for adding to the queue or playing next.
- **Swipe to remove:** configure swipe removal for playlist items.
- **Swipe sensitivity:** adjust the gesture threshold used by thumbnail swipes. The sensitivity dialog includes a slider, **Reset**, **Cancel**, and **OK**.

### 13.2 Library and playlist visibility

The following switches determine which automatic collections appear in Library:

- Show Liked playlist.
- Show Downloaded playlist.
- Show Cached playlist.
- Show Top playlist.
- Show Uploaded playlist.
- Show Exported playlist.
- Show Auto playlists generally.

### 13.3 Player appearance

- **Apple Music Inspired:** switch to the Apple Music-inspired player layout. When enabled, related controls such as the volume slider can be hidden and the player background is adjusted for that design.
- **Player design:** choose the current player presentation, including the newer player design where available.
- **Player background style:** choose the background treatment, such as default, gradient, artwork-derived, canvas, or other supported styles.
- **Mini-player background style:** choose the mini-player surface style.
- **Player background blur:** adjust or enable background blur where supported.
- **Hide player thumbnail:** remove album artwork from the player layout.
- **Hide volume slider:** hide the volume control from the player.
- **Crop album art:** crop artwork to the selected presentation.
- **Thumbnail corner radius:** choose the album-art corner radius.
- **Player buttons style:** choose button styling/color behavior.
- **Player slider style:** select Default, Apple Music, Squiggly, Wavy, or other available slider styles.
- **Rotating thumbnail:** rotate the artwork while playing where supported.
- **Canvas animation:** allow animated canvas artwork.
- **Show comment button:** show comments access in the player.
- **Show codec on player:** show codec/technical quality information.
- **Pixelated Player Design:** enable the pixelated player background/font treatment when this release exposes the option.

### 13.4 Lyrics appearance

- **Lyrics text position:** choose left, center, right, or the available sided alignment.
- **Lyrics animation style:** select None, Fade, Glow, Slide, Karaoke, Apple Music, Apple Music letter-by-letter, Gaan's animated style, Lyrics V2/Fluid, or Metro Lyrics where available.
- **Lyrics text size:** change the lyric font size.
- **Lyrics line spacing:** change vertical spacing between lines.
- **Glow effect:** enable lyric glow.
- **Animated glow:** enable animated glow where supported.
- **Standard lyrics blur:** configure the standard lyric blur treatment.
- **Apple Music lyrics blur:** configure the Apple Music-inspired blur treatment.
- **Lyrics click to change:** allow tapping a lyric line to seek.
- **Lyrics auto-scroll:** automatically follow the active lyric line.
- **Swipe to change song:** allow horizontal gestures in full-screen lyrics.
- **Thumbnail play/pause:** show a play/pause overlay on the lyrics thumbnail.
- **Hide status bar in fullscreen:** hide the Android status bar in full-screen lyrics.

### 13.5 Theme and color screen

**Route:** `settings/appearance/theme`

The Theme screen provides visual theme cards and palette choices:

- **System/Follow system:** follow the Android light/dark setting.
- **Light:** use the light theme.
- **Dark:** use the dark theme.
- **AMOLED/Pure black:** use a black background where supported.
- **Dynamic colors:** use system-derived colors.
- **Fixed palette:** choose an available palette such as Amber, Blue, Blue Grey, Brown, Crimson, Cyan, Deep Orange, Deep Purple, Green, Grey, Indigo, Light Green, Lime, Orange, Purple, Rose, Sky Blue, Teal, or Yellow.

Color choices may affect the primary, secondary, tertiary, player, navigation, and surface colors throughout the application.

### 13.6 Liquid Glass screen

**Route:** `settings/appearance/liquidglass`
**Status:** Beta/experimental visual feature.

Liquid Glass renders translucent, blurred, and refractive surfaces. It can be performance-intensive on some devices.

#### Global and effect controls

- **Enable Liquid Glass:** enable or disable the feature globally.
- **Vibrancy:** increase color saturation behind the glass.
- **Blur radius:** control the amount of background blur.
- **Lens refraction height:** configure the vertical refraction area.
- **Lens refraction amount:** configure refraction strength.
- **Chromatic aberration:** add or remove color separation at the glass edges.
- **Depth effect:** enable depth-focused rendering.

#### Appearance controls

- **Surface opacity:** control the tint overlay opacity for readability.
- **Surface tint:** choose the tint color through the color picker.
- **Glass text color:** choose the text color through the color picker.

#### Per-component controls

- **Glass Player:** apply Liquid Glass to the expanded player.
- **Glass Mini Player:** apply Liquid Glass to the mini-player.
- **Glass Navigation Bar:** apply Liquid Glass to the navigation bar.

The screen may require the floating navigation bar to be enabled before navigation-bar glass can be used.

### 13.7 Fonts screen

**Route:** `settings/appearance/fonts`

The Fonts screen manages application, lyric, and player typefaces independently.

Controls include:

- **App font:** choose the font used by general application UI.
- **Lyrics font:** choose the font used by lyrics.
- **Player font:** choose the font used by player surfaces.
- **System/default/inherit:** return an individual area to its default behavior.
- **Browse Google Fonts:** open the online font browser.
- **Import TTF/OTF:** use the Android document picker to add a local font file.
- **Installed fonts list:** review imported fonts.
- **Delete:** remove an imported font after confirmation where required.
- **Storage summary:** view the space used by installed fonts.

#### Google Fonts browser

**Route:** `settings/appearance/fonts/browse`

The browser can search and browse available Google Fonts, inspect a font, and install/apply it to one or more supported application areas. Network access and optional API configuration may affect results.

### 13.8 Romanization screen (cross-linked from lyrics settings)

**Route:** `settings/content/romanization`

Romanization converts supported scripts into a Latin or configured romanized representation for lyrics and related text. The registered navigation route is `settings/content/romanization`; it is reached from the Content lyrics section even though it is also indexed with appearance/lyrics settings.

Controls include:

- **Enable romanization:** enable the feature.
- **Show romanized lyrics as main:** use romanized text as the primary lyric display.
- **Japanese, Korean, Chinese, Hindi, Punjabi:** configure language-specific romanization.
- **Russian, Ukrainian, Serbian, Bulgarian, Belarusian, Kyrgyz, Macedonian:** configure Cyrillic and related-script romanization.
- **Line-by-line detection:** experimental option to detect language per line.

The line-by-line option uses a confirmation dialog because it can change how mixed-language lyrics are interpreted.

## 14. Settings: Player and Audio

**Route:** `settings/player`
**Purpose:** Configure sound quality, playback continuity, queue behavior, caching ahead of playback, and hardware integration.

### 14.1 Quality and network usage

- **Data Saver Mode (Beta):** reduce data usage by disabling or limiting lyrics, videos, preloading, background sync, and forcing the supported low-data audio path.
- **Music Quality:** the current inspected implementation exposes `Opus` as the selectable audio quality. The broader resource catalog contains additional quality labels for configurations that may support them.
- **Download Quality:** the current inspected implementation exposes YouTube Music audio (AAC/default) for downloads.
- **Audio normalization:** normalize loudness between tracks.
- **Audio offload:** allow compatible devices to offload audio processing. Crossfade may disable this option because of technical limitations.
- **Google Cast:** enable Cast integration in the GMS build.

### 14.2 Transitions and continuity

- **Crossfade:** enable crossfade between tracks. The application warns that the feature is beta and may have bugs.
- **Crossfade duration:** choose the transition length.
- **Gapless mode:** use gapless transitions where supported.
- **Automix crossfade:** apply crossfade to Automix recommendations.
- **Automix debug overlay:** show diagnostic Automix information.
- **Skip silence:** detect and skip silent sections.
- **Instant skip silence:** apply silence skipping without the normal transition behavior.

### 14.3 Queue and history behavior

- **Persistent queue:** restore the last queue when the app starts.
- **Auto load more songs:** append more songs when the queue reaches its end, when possible.
- **Disable load more when Repeat All:** prevent automatic queue expansion in Repeat All mode.
- **Auto-download on like:** automatically download a song when it is liked.
- **History duration:** choose how long listening history is retained or used.
- **Persistent shuffle:** retain shuffle behavior across queues.
- **Remember shuffle and repeat:** remember the last shuffle/repeat state.
- **Shuffle playlist first:** shuffle the first playlist load.
- **Prevent duplicate tracks:** avoid adding duplicate items to the queue.
- **Auto skip next on error:** continue playback after a track error.
- **Similar content:** enable related-content recommendations.

### 14.4 Preloading and seeking

- **Preload next song:** load upcoming playback data in advance.
- **Preload limit:** choose how many future songs may be preloaded.
- **Preload lyrics:** load lyric data before it is needed.
- **Extra seek seconds:** configure progressive/extra seek behavior.

### 14.5 Device and lifecycle behavior

- **Resume on Bluetooth connect:** resume playback when a Bluetooth device reconnects.
- **Pause on mute:** pause when the device media volume is muted.
- **Keep screen on when player is expanded:** prevent the screen from sleeping while the expanded player is open.
- **Stop music on task clear:** stop playback when the application task is dismissed.

### 14.6 Advanced playback tools

- **Equalizer:** open the Axion equalizer route.
- **Export as MP3:** expose MP3 export actions in song/player menus.
- **Echo Extractor:** open cipher/configuration maintenance.

## 15. Settings: Content

**Route:** `settings/content`
**Purpose:** Control region, language, filtering, provider selection, lyrics sources, network routing, and discovery behavior.

### 15.1 Region and language

- **App language:** choose the application language or system default. On Android 13 and later, the control opens the Android per-app language settings; older supported versions use the in-app language selector.
- **Default content language:** choose the language used for remote content.
- **Default content country:** choose the market/country used for remote content.
- **Suggestions Region:** choose the region used by suggestion feeds; the region sheet includes search.
- **Network IP version:** choose Automatic, Forced IPv4, or Forced IPv6.

### 15.2 Content filters and provider features

- **Hide explicit content:** hide explicit items.
- **Hide video songs:** filter video-based songs from music results.
- **Hide YouTube Shorts:** exclude Shorts from browse and search results.
- **SponsorBlock:** automatically skip sponsorships, introductions, and non-music sections when supported.
- **Show artist description:** show or hide artist descriptions.
- **Show artist subscriber count:** show or hide subscriber counts.
- **Show artist monthly listeners:** show or hide monthly listener counts.
- **Show artist video:** show or hide artist videos.
- **Show artist background video:** show or hide artist background video.
- **Show album canvas:** show or hide animated album canvas artwork.

### 15.3 Lyrics providers and priority

Provider switches can enable or disable the configured services, including:

- LrcLib.
- KuGou.
- Better Lyrics.
- SimpMusic.
- YouLyPlus.
- PaxSenix.

The **Lyrics provider priority** control opens a draggable list. Drag providers into the desired order; the first eligible provider is preferred. Provider status and availability can vary by network and content.

### 15.4 Network proxy

- **Enable proxy:** turn proxy routing on or off.
- **Proxy type:** choose HTTP or SOCKS where supported.
- **Proxy URL:** enter the host and port.
- **Enable authentication:** reveal optional proxy credential fields.
- **Proxy username/password:** optionally configure authentication.
- **Save/Cancel:** apply or discard the dialog values.

Changing network configuration may require an application restart or a provider reload.

### 15.5 Discovery and diagnostics

- **Randomize Home order:** change the order of Home sections.
- **Top list length:** configure the number of items in top lists.
- **Quick Picks:** choose the Quick Picks source/behavior.
- **Speed Dial:** enable or disable the Speed Dial shortcut collection.
- **Playback logs:** open a dialog to inspect, copy, or clear playback logs.
- **Service Uptime:** open provider health and latency checks.

## 16. Settings: Privacy

**Route:** `settings/privacy`
**Purpose:** Control local history and screen privacy.

- **Pause listen history:** stop recording new listening history.
- **Clear listen history:** permanently remove stored listening history after confirmation.
- **Pause search history:** stop recording new search queries.
- **Clear search history:** permanently remove stored search history after confirmation.
- **Disable screenshots:** prevent screenshots and hide the application view from Android Recents when enabled.

Pausing history does not necessarily remove existing records; use the corresponding clear action for removal.

## 17. Settings: Storage, downloads, and cache

**Route:** `settings/storage`
**Purpose:** Manage offline downloads, export location, and temporary cache usage.

### Storage controls

- **Downloaded songs:** view the storage used by downloaded songs.
- **Clear all downloads:** remove downloaded media after confirmation.
- **Export directory:** choose the folder used for exports through the Android document picker.
- **Song cache:** view cache usage and configure its maximum size.
- **Image cache:** view cache usage and configure its maximum size.
- **Disable cache:** turn off the relevant cache when supported.
- **Unlimited:** remove the configured cache limit.
- **Cache-size slider:** select a maximum cache size.
- **Clear song cache:** remove cached audio while preserving intentional downloads.
- **Clear image cache:** remove cached artwork; downloaded-song artwork is preserved where required.

If a newly selected limit is smaller than the currently used space, the application shows a warning explaining that cached files may be removed. The user must confirm before the smaller limit is applied.

## 18. Settings: Backup and Restore

**Route:** `settings/backup_restore`

This screen groups local backup and import tools. In addition to the operations described in Section 9.5, it provides progress and confirmation feedback for:

- Creating a local backup.
- Restoring a local backup.
- Importing M3U playlists.
- Importing CSV playlists.
- Mapping CSV columns.
- Choosing a destination playlist for imported songs.

The Android document picker is used where a file or directory must be selected. If the picker is unavailable, the app can fall back to its default export directory and shows an explanatory message.

## 19. Settings: Integrations

### 19.1 Listen Together integration settings

**Route:** `settings/integrations/listen_together`

Controls include:

- **Choose server:** select a predefined collaboration server.
- **Custom server URL:** enter a self-hosted or alternate server endpoint.
- **Username:** set the display name used in rooms.
- **Create room:** open the room creation dialog.
- **Join room:** open the join dialog.
- **Auto-approval:** automatically approve supported participant requests.
- **Host-volume synchronization:** synchronize the host's volume state.
- **Smart Network Resync:** automatically catch up after a connection drop.
- **Blocked users:** view or manage blocked participants.
- **Connection logs:** inspect, copy, or clear Listen Together logs.

### 19.2 Discord integration

**Route:** `settings/discord`

Discord uses an authorization web view and stores the integration state locally. The screen can include:

- **Authorize/connect:** begin Discord OAuth or token authorization.
- **Account card:** view the connected Discord identity.
- **Logout:** disconnect Discord after confirmation.
- **Enable Rich Presence:** publish the current listening activity.
- **Refresh presence:** send the current state again.
- **Status selector:** choose the activity/status source.
- **Platform selector:** choose the platform shown in the presence.
- **Activity name/details/state:** select the content used for each Rich Presence field.
- **Activity type:** select the Discord activity type.
- **Large image:** select a source or configure a custom image URL.
- **Small image:** select a source or configure a custom image URL.
- **Show when paused:** keep Rich Presence visible while playback is paused.
- **Preview:** inspect the resolved presence before applying it.
- **Experimental settings:** open the Button 1/Button 2 configuration screen.

The application warns that the underlying Rich Presence method may be considered inconsistent with Discord's Terms of Service. Users should review the warning and accept the risk before enabling it.

### 19.3 Discord experimental buttons

**Route:** `settings/discord/experimental`

For each of Button 1 and Button 2, the screen can configure:

- Show/hide the button.
- Button label.
- URL source.
- Custom URL.

The preview resolves the chosen URLs and allows the user to verify the result.

### 19.4 Last.fm

**Route:** `settings/lastfm`

Controls include:

- **Log in:** enter Last.fm credentials in the login dialog.
- **Log out:** disconnect the Last.fm account.
- **Enable scrobbling:** submit played tracks.
- **Send Now Playing:** publish the current track before it is scrobbled.
- **Send Likes/Unlikes:** synchronize like changes.
- **Scrobble minimum track duration:** require a minimum duration before scrobbling.
- **Scrobble delay percentage:** choose the percentage of a song that must be played.
- **Scrobble delay seconds:** choose an absolute delay where supported.

### 19.5 ListenBrainz

ListenBrainz controls are surfaced through Account settings:

- **ListenBrainz scrobbling:** enable automatic submission of listened tracks.
- **Set ListenBrainz Token:** enter or replace the personal token.

## 20. Settings: System Update and maintenance

### 20.1 Update settings

**Route:** `settings/update`

The update screen shows:

- Current application version.
- Architecture and build variant.
- Update availability state.
- **Automatic update check:** enable scheduled update checks.
- **Update notifications:** allow update notifications.
- **Clear downloaded updates:** remove downloaded APK files to free storage.
- **Check/update:** open the available update flow when a newer version exists.
- **Changelog:** open release history.
- **Commit history:** browse recent main-branch changes.

### 20.2 Changelog

**Route:** `settings/changelog`

Displays release notes and change summaries. Use standard back navigation to return to Update settings.

### 20.3 Commit history

**Route:** `settings/commits`

Displays recent repository changes for transparency and troubleshooting. It is informational and does not modify the local application.

### 20.4 Echo Extractor

**Route:** `settings/echo_extractor`

Echo Extractor maintains the cipher and player configuration needed to resolve provider streams. The screen includes:

- **Manual refresh:** request a cipher/configuration refresh.
- **Last updated:** show timestamps for the current data.
- **Next check:** show the next scheduled check, including the six-hour update interval where applicable.
- **Update history:** review previous refresh results.

## 21. Settings: About and Support

### 21.1 About

**Route:** `settings/about`

The About screen provides:

- Gaan identity and logo.
- Application version.
- License information, including the GNU General Public License v3.0.
- Project/source repository link.
- Community and social links.
- Related open-source acknowledgements or credits.
- Navigation to relevant project information.

### 21.2 Support Gaan

**Route:** `settings/support`

The Support screen presents the app identity and donation/support instructions. The current release includes a UPI donation flow using a static QR code. Use **Back** to return to Settings.

## 22. Equalizer and audio tools

Gaan exposes two equalizer destinations in the current navigation implementation:

- **Settings Equalizer:** `settings/equalizer`, using the Axion equalizer interface.
- **Equalizer dialog:** `equalizer`, using the standard equalizer screen/dialog route.

Depending on the entry point and build configuration, the equalizer can expose an enable switch, presets, band controls, gain, and device-specific audio-effect controls. If Android does not provide a compatible audio-effect panel, the user may receive a platform error or an unavailable-state message.

## 23. Ambient Mode

**Route:** `ambient_mode`
**Purpose:** Provide a hands-free, visual playback mode for a larger or landscape viewing context.

Ambient Mode can:

- Lock or request landscape orientation.
- Hide system bars for an immersive view.
- Keep the screen awake.
- Show large album artwork and inline lyrics.
- Use horizontal swipes for next/previous track.
- Use vertical swipes for volume.
- Use a double tap on artwork for play/pause.
- Show a back overlay for leaving the mode.

Behavior depends on the device orientation, system permissions, and current player state.

## 24. Dialogs, sheets, and transient controls

The following reusable surfaces may appear from the screens described above.

| Surface | Purpose and controls |
| --- | --- |
| Welcome dialog | Project links, community links, donation, repository link, and Continue. |
| Settings profile sheet | Quick access to account/settings actions from the application shell. |
| Create playlist dialog | Enter a playlist name and create a local playlist. Empty names are rejected. |
| Create AI playlist dialog | Enter a prompt or instruction and generate a playlist when AI is configured. |
| Modify with AI dialog | Apply an instruction to an existing playlist, such as filtering or adding a musical era. |
| Add to playlist dialog | Choose a destination playlist and handle duplicate tracks. |
| Duplicate tracks dialog | Skip duplicates or add anyway. |
| Import playlist dialog | Choose an import source or format. |
| CSV column mapping dialog | Map CSV columns before import. |
| CSV import progress dialog | Show progress and failures while importing. |
| Enum/list dialog | Choose one value from a list, such as quality, theme, region, or sort mode. |
| Text-field dialog | Enter names, URLs, tokens, credentials, proxy values, or custom model IDs. |
| Color picker dialog | Select a color by swatch or hexadecimal value. |
| Suggestion Region sheet | Search and select a suggestion region. |
| Lyrics provider priority sheet | Drag providers into priority order. |
| Playback logs dialog | Copy or clear playback logs. |
| Cache warning dialog | Confirm reducing a cache limit below current usage. |
| Clear-data confirmation | Confirm clearing downloads, history, search history, or caches. |
| Logout confirmation | Keep local data, clear synced content, or cancel. |
| Ringtone trimmer | Select start and end points for a ringtone. |
| Ringtone progress | Display ringtone conversion progress and result. |
| Tempo and Pitch | Adjust playback tempo and pitch. |
| Listen Together room dialog | Create/join a room, copy code/link, and manage requests. |
| Blocked-users dialog | Review or manage blocked collaboration participants. |
| Comments sheet | Browse comments, paginate, open replies, and close. |
| Online lyric search | Search providers and choose a lyric result. |
| Media details sheet | Inspect technical media metadata. |
| Custom thumbnail dialog | Choose or remove playlist/artwork images. |

All destructive actions should be confirmed before data is removed. Standard dialog controls are **Confirm/Continue**, **Save**, **Cancel**, **Close**, **Dismiss**, and **Back**, depending on the operation.

## 25. Service Uptime

**Route:** `uptime`
**Entry point:** Settings > Content > Service Uptime
**Purpose:** Check the availability and latency of external music services.

The screen periodically performs lightweight checks for:

- Music providers.
- Canvas providers.
- Lyrics providers.
- Other configured services.

Each provider can show **Online**, **Offline**, or **Checking** status and, when available, latency. The screen also identifies YouLyPlus fallback URLs where relevant. Results are informational and can change with network conditions.

## 26. Android and system integration

### 26.1 Supported intents and links

Gaan can respond to a range of Android intents and links, including:

- Normal launcher start.
- Music-player and media-play-from-search intents.
- Google Assistant/Gemini voice requests such as playing a named song on Gaan.
- Shared plain text.
- YouTube and YouTube Music URLs for videos, channels, artists, playlists, browse pages, and searches.
- `youtu.be` links.
- Gaan share links.
- Listen Together HTTPS invitation links.
- The `echomusic://listen` custom scheme.
- NFC or provider media intents where supported by Android.

When a link cannot be resolved, the application should fall back to a search or show an error/retry state rather than silently discarding the request.

### 26.2 Launcher shortcuts

The application declares Android launcher shortcuts for quick access to supported actions. The exact shortcut list is defined in the Android resources and may vary by build.

### 26.3 Notifications and background playback

The media player can operate in the background using a foreground media playback service. Recognition can use a notification channel that displays Listening, Processing, No match, or Failed states when started from a Quick Settings or notification entry point.

### 26.4 Permissions

Depending on the feature being used, Android may request:

- Internet/network state access for online content and providers.
- Notification permission for recognition and playback notifications.
- Microphone permission for Echo Find.
- Audio/media storage permission for local songs and document operations.
- Bluetooth permissions for connected audio devices.
- Wake lock/background service permissions for uninterrupted playback.
- Write settings permission for features that require system audio or ringtone changes.
- Package install permission for in-app APK update workflows.

If a permission is denied, the affected feature should be considered unavailable until it is enabled in Android settings.

## 27. Recommended user workflows

### 27.1 Find and play a song

1. Open **Search**.
2. Enter a song, artist, or album name.
3. Choose **Online** or **Local** search.
4. Tap the result to play it.
5. Use the mini-player to expand playback, open lyrics, or open the queue.

### 27.2 Save, download, and organize a song

1. Open the song menu.
2. Select **Like** or **Add to library**.
3. Select **Download** for offline playback.
4. Select **Add to playlist** and choose an existing playlist or create one.
5. Use **Settings > Storage** to review downloads and cache usage.

### 27.3 Create and curate a playlist

1. Open **Library > Playlists**.
2. Select **Create playlist** or **Create with AI**.
3. Enter a name or AI instruction.
4. Add songs through song menus or selection mode.
5. Open the local playlist to rename, reorder, export, sync, add artwork, or modify with AI.

### 27.4 Import a Spotify playlist

1. Open **Library** or **Settings > Backup & Restore > Import from Spotify**.
2. Select **Connect Spotify** and complete provider login.
3. Refresh the Spotify library if necessary.
4. Select playlists or Spotify Liked Songs.
5. Use **Import selected** and monitor progress.
6. Open the resulting local playlist from Library.

### 27.5 Identify music nearby

1. Open **Echo Find/Recognition**.
2. Grant microphone permission if requested.
3. Select **Listen**.
4. Wait for the Processing and Success state.
5. Play the recognized match or save it to recognition history.

### 27.6 Listen with other people

1. Open **Listen Together**.
2. Configure a server and username if this is the first use.
3. Create a room or join using a code/link.
4. Share the room link/code.
5. Use host controls for requests and synchronization.
6. Use **Force resync** or leave the room when finished.

### 27.7 Configure lyrics

1. Open **Settings > Content** and enable the desired lyric providers.
2. Reorder providers in **Lyrics provider priority**.
3. Open **Settings > Appearance** to choose animation, size, position, blur, and scrolling.
4. Open **Settings > Content > Romanization** for supported scripts.
5. During playback, use the Lyrics menu to search, refetch, translate, edit, or offset lyrics.

### 27.8 Back up and restore

1. Open **Settings > Backup & Restore**.
2. Select **Local Backup** and choose a safe destination.
3. To restore, select **Restore** and choose the backup file.
4. For a playlist file, choose M3U or CSV import and complete mapping if required.

## 28. Behavior, privacy, and support considerations

### 28.1 Account and credential handling

Account cookies, InnerTube tokens, Spotify sessions, Last.fm credentials, ListenBrainz tokens, Discord authorization state, proxy credentials, and AI API keys are sensitive. Users should not share them in screenshots, logs, issue reports, commits, or chat messages.

### 28.2 External provider dependence

Online search, streaming, lyrics, canvas, recommendations, Spotify import, Discord presence, Last.fm scrobbling, ListenBrainz, and uptime results depend on third-party services. An Online or Checking state does not guarantee that every song or provider request will succeed.

### 28.3 Performance and battery

The following features may increase CPU, network, storage, or battery use:

- Liquid Glass effects.
- High refresh rate rendering.
- Animated canvas and artist background video.
- Preloading multiple upcoming songs.
- Large song/image caches.
- Crossfade and Automix.
- Background playback and keep-screen-on behavior.
- Discord Rich Presence and Listen Together synchronization.

The application provides warnings where a setting may reduce smoothness or increase battery use.

### 28.4 Destructive operations

Clearing downloads, caches, histories, synced account data, playlists, or recognition records can be irreversible. Confirm the scope of the action before selecting **Continue**, **Delete**, **Clear**, or **Restore**.

## 29. Navigation route reference

The following route inventory reflects the current navigation definitions. Parameter values are shown in braces.

### Primary and utility routes

| Route | Screen |
| --- | --- |
| `home` | Home |
| `search_input` | Search input |
| `listen_together` | Listen Together |
| `listen_together_from_topbar` | Listen Together opened from the top bar |
| `listen_together/chat` | Listen Together chat |
| `library` | Library |
| `history` | Listening history |
| `ambient_mode` | Ambient Mode |
| `local_songs` | Local Songs |
| `stats` | Statistics and Listening Summary |
| `mood_and_genres` | Mood and Genres |
| `account` | Account content |
| `new_release` | New Releases |
| `charts_screen` | Charts |
| `recognition` | Echo Find recognition |
| `recognition_history` | Recognition history |
| `login` | YouTube Music login |
| `update` | Update flow/screen |

### Content routes

| Route | Screen |
| --- | --- |
| `browse/{browseId}` | Generic browse page |
| `search/{query}` | Online search result |
| `album/{albumId}` | Album detail |
| `artist/{artistId}` | Artist detail |
| `artist/{artistId}/songs` | Artist songs |
| `artist/{artistId}/albums` | Artist albums |
| `artist/{artistId}/items?browseId={browseId}?params={params}` | Additional artist items |
| `youtube_browse/{browseId}?params={params}` | YouTube browse page |
| `online_playlist/{playlistId}` | Online playlist |
| `local_playlist/{playlistId}` | Local playlist |
| `auto_playlist/{playlist}` | Automatic playlist |
| `cache_playlist/{playlist}` | Cache playlist |
| `top_playlist/{top}` | Top playlist |

### Settings routes

| Route | Screen |
| --- | --- |
| `settings` | Settings index and search |
| `settings/account` | Account settings |
| `settings/ai` | AI Lyrics Translation |
| `settings/appearance` | Appearance |
| `settings/appearance/theme` | Theme and colors |
| `settings/appearance/liquidglass` | Liquid Glass |
| `settings/appearance/fonts` | Fonts |
| `settings/appearance/fonts/browse` | Google Fonts browser |
| `settings/content` | Content |
| `settings/content/romanization` | Romanization |
| `settings/player` | Player and Audio |
| `settings/equalizer` | Axion equalizer |
| `settings/storage` | Storage and cache |
| `settings/privacy` | Privacy |
| `settings/backup_restore` | Backup and Restore |
| `settings/spotify_import` | Spotify import |
| `settings/discord` | Discord integration |
| `settings/discord/experimental` | Discord experimental buttons |
| `settings/lastfm` | Last.fm |
| `settings/integrations/listen_together` | Listen Together integration settings |
| `settings/update` | System Update |
| `settings/changelog` | Changelog |
| `settings/commits` | Commit history |
| `settings/echo_extractor` | Echo Extractor |
| `settings/about` | About |
| `settings/support` | Support Gaan |
| `uptime` | Service Uptime |
| `equalizer` | Equalizer dialog route |

### Route caveats for maintainers

Two source-level inconsistencies should be kept in mind when maintaining navigation or writing automated tests:

1. The registered artist-items route is written as `artist/{artistId}/items?browseId={browseId}?params={params}`, with two question-mark separators. This may need normalization if deep-link or query parsing fails.
2. The searchable settings index includes a parent `settings/integrations` entry, while the registered navigation destination is `settings/integrations/listen_together`. The parent route may be stale or intentionally informational.

## 30. Source ownership and maintenance map

The following implementation areas are the primary source of truth when this guide is updated:

| Area | Primary source location |
| --- | --- |
| Navigation and routes | `app/src/main/kotlin/com/music/echo/ui/screens/NavigationBuilder.kt` and `Screens.kt` |
| Application shell | `app/src/main/kotlin/com/music/echo/MainActivity.kt` |
| Main screens | `app/src/main/kotlin/com/music/echo/ui/screens/` |
| Library screens | `app/src/main/kotlin/com/music/echo/ui/screens/library/` |
| Playlist screens | `app/src/main/kotlin/com/music/echo/ui/screens/playlist/` |
| Artist screens | `app/src/main/kotlin/com/music/echo/ui/screens/artist/` |
| Search screens | `app/src/main/kotlin/com/music/echo/ui/screens/search/` |
| Settings screens | `app/src/main/kotlin/com/music/echo/ui/screens/settings/` |
| Player and queue | `app/src/main/kotlin/com/music/echo/ui/player/` |
| Menus | `app/src/main/kotlin/com/music/echo/ui/menu/` |
| Shared dialogs/sheets | `app/src/main/kotlin/com/music/echo/ui/component/` |
| User-visible labels | `app/src/main/res/values/strings.xml` |
| Android capabilities and deep links | `app/src/main/AndroidManifest.xml` |
| Release/version context | `app/build.gradle.kts` and `RELEASE_INFO.md` |

When a screen, route, setting, or control changes, update this document together with the implementation and the user-visible string resources. Any control that is source-defined but not confirmed on a physical device should remain marked as conditional until manually verified.

---

# Part II — React Native Cross-Platform Application Architecture

## 31. React Native architecture objectives

This section defines the recommended structure for rebuilding Gaan as a complete React Native application that targets both iOS and Android while preserving the current feature set and user experience.

The architecture should provide:

- One shared TypeScript product codebase for business rules and most UI.
- Thin, typed native adapters for features that require Android or iOS APIs.
- Clear separation between screens, reusable components, features, domain modules, services, data sources, storage, and security.
- Offline-first behavior for the library, playlists, downloads, history, lyrics, and recognition history.
- Safe background playback, downloads, notifications, deep links, and media-session behavior.
- A stable domain model that hides differences between YouTube, lyrics providers, Spotify, local media, and other sources.
- Strong security boundaries for account sessions, API keys, cookies, tokens, proxy credentials, and private user data.
- Typed navigation and capability detection so an unsupported platform feature degrades gracefully.

### 31.1 Recommended technology baseline

Use a **bare React Native + TypeScript** application with the React Native New Architecture enabled. A managed-only application is not sufficient for the complete product because Gaan requires background playback, media sessions, downloads, widgets, music recognition, document pickers, audio effects, deep links, and platform-specific authentication.

Recommended shared technologies:

- React Native and TypeScript with strict compiler settings.
- React Navigation with typed route parameters and nested stacks.
- Redux Toolkit for cross-feature state, with RTK Query or an equivalent query cache for remote data.
- SQLite for the offline library, playlists, history, lyrics, statistics, and recognition records.
- MMKV or an equivalent local store for non-sensitive preferences.
- iOS Keychain and Android Keystore-backed encrypted storage for secrets.
- Android Media3/ExoPlayer and iOS AVFoundation behind a shared playback interface.
- Hermes, ESLint, Prettier, unit tests, integration tests, and end-to-end tests.
- Platform capability flags instead of direct platform checks scattered through screens.

### 31.2 Dependency direction

The dependency direction should remain one-way:

```text
Screens
  → Features
    → Domain modules and use cases
      → Repository ports
        → Data sources, services, and native adapters
```

Screens must not call HTTP clients, databases, secure storage, provider SDKs, or native modules directly. A screen should invoke a feature hook or use case, render the resulting state, and dispatch user intent.

## 32. Complete React Native repository structure

The following structure divides the application by responsibility while keeping related code discoverable. Folder names are recommendations; the dependency rules are more important than the exact names.

```text
gaan-react-native/
├── android/                         # Android project and native implementations
├── ios/                             # iOS project, targets, extensions, and native implementations
├── e2e/                             # Device-level end-to-end tests
├── scripts/                         # CI, code generation, migrations, and release helpers
├── package.json
├── tsconfig.json
├── metro.config.js
├── babel.config.js
├── jest.config.js
│
└── src/
    ├── app/
    │   ├── App.tsx                   # Root application component
    │   ├── bootstrap/                # Startup, migrations, hydration, and service registration
    │   ├── providers/                # Theme, store, query, i18n, player, and error providers
    │   ├── config/                   # Environment-safe application configuration
    │   ├── capabilities.ts           # Platform/build capability flags
    │   └── errorBoundary/            # User-safe fatal error handling
    │
    ├── navigation/
    │   ├── routes.ts                 # Route names and typed parameter contracts
    │   ├── navigationTypes.ts        # Root, tab, stack, and modal types
    │   ├── linking.ts                # Universal Links, App Links, and custom schemes
    │   ├── RootNavigator.tsx
    │   ├── MainTabs.tsx
    │   ├── stacks/
    │   │   ├── HomeStack.tsx
    │   │   ├── SearchStack.tsx
    │   │   ├── LibraryStack.tsx
    │   │   ├── ContentStack.tsx
    │   │   ├── PlayerStack.tsx
    │   │   ├── SettingsStack.tsx
    │   │   ├── CollaborationStack.tsx
    │   │   └── SystemStack.tsx
    │   └── guards/                   # Auth, capability, and unsaved-change guards
    │
    ├── screens/                      # Route-level containers only
    │   ├── main/                     # Home, Search, Listen Together, Library
    │   ├── discovery/                # Charts, Explore, Mood, Genres, New Releases, Browse
    │   ├── content/                  # Song, Album, Artist, Video, Online content
    │   ├── library/                  # Songs, Albums, Artists, Playlists, Mix, Local Songs
    │   ├── playlists/                # Online, Local, Auto, Cache, and Top playlists
    │   ├── player/                   # Expanded player, queue, and ambient mode
    │   ├── lyrics/                   # Full-screen lyrics and lyric search
    │   ├── recognition/              # Echo Find and recognition history
    │   ├── collaboration/            # Listen Together room and chat
    │   ├── account/                  # Login and account-backed browsing
    │   ├── imports/                  # Spotify, M3U, CSV, and backup/restore
    │   ├── settings/                 # Settings categories and nested settings screens
    │   └── system/                   # Updates, uptime, About, Support, and diagnostics
    │
    ├── features/                     # Vertical user-facing slices
    │   ├── home/
    │   ├── search/
    │   ├── discovery/
    │   ├── library/
    │   ├── playlists/
    │   ├── downloads/
    │   ├── player/
    │   ├── lyrics/
    │   ├── recognition/
    │   ├── listenTogether/
    │   ├── account/
    │   ├── imports/
    │   ├── history/
    │   ├── statistics/
    │   ├── settings/
    │   └── integrations/
    │
    ├── components/                   # Gaan-specific reusable UI
    │   ├── media/                    # Song rows, album, artist, video, playlist cards
    │   ├── player/                   # Mini-player, controls, sliders, queue items
    │   ├── lyrics/                   # Lyric lines, timing, translation, provider states
    │   ├── navigation/               # Tab bars, rails, headers, navigation tiles
    │   ├── menus/                    # Song, album, artist, playlist, queue, player menus
    │   ├── dialogs/                  # Create, import, confirmation, picker, and error dialogs
    │   ├── sheets/                   # Bottom sheets, comments, devices, filters, details
    │   ├── discovery/                # Hero, shelves, chips, recommendation sections
    │   ├── settings/                 # Setting rows, groups, switches, sliders, selectors
    │   └── library/                  # Library filters, sort headers, selection toolbars
    │
    ├── shared/
    │   ├── ui/
    │   │   ├── primitives/           # Button, IconButton, Text, Divider, Card, Badge
    │   │   ├── layout/               # Screen, SafeArea, Stack, Row, Grid, Section
    │   │   ├── forms/                # TextField, SearchField, Select, Switch, Slider
    │   │   ├── sheets/               # Generic modal and bottom-sheet infrastructure
    │   │   ├── feedback/             # Snackbar, Toast, ErrorState, EmptyState
    │   │   └── loading/              # Shimmer, skeleton, spinner, progress indicators
    │   ├── theme/                    # Colors, typography, spacing, shapes, motion, density
    │   ├── i18n/                     # Translations, plural rules, locale selection
    │   ├── hooks/                    # Generic hooks with no feature ownership
    │   ├── utils/                    # Formatting, URL, date, media, and platform helpers
    │   ├── types/                    # Shared utility types and result/error contracts
    │   └── constants/                # Non-secret stable constants
    │
    ├── modules/                      # Pure domain logic and use cases
    │   ├── catalog/                  # Song, album, artist, playlist, browse, and search domain
    │   ├── playback/                 # Queue, player state, repeat, shuffle, and radio
    │   ├── library/                  # Likes, saved content, filters, and local collections
    │   ├── playlists/                # Playlist commands, ordering, artwork, and imports
    │   ├── downloads/                # Download policy, progress, storage, and cleanup
    │   ├── lyrics/                   # Lyrics selection, offsets, translation, and romanization
    │   ├── recognition/              # Recognition sessions and history
    │   ├── collaboration/            # Rooms, participants, synchronization, and chat
    │   ├── account/                  # Authentication/session and account content
    │   ├── integrations/             # Spotify, Discord, Last.fm, ListenBrainz, Cast
    │   ├── statistics/               # Play events, counts, summaries, and periods
    │   └── settings/                 # Typed settings definitions and validation
    │
    ├── services/                     # External systems and orchestration
    │   ├── api/                      # HTTP client, interceptors, retry, and request policies
    │   ├── providers/
    │   │   ├── youtube/              # Catalog, InnerTube, stream, cipher, and browse
    │   │   ├── lyrics/               # LrcLib, KuGou, Better Lyrics, SimpMusic, and others
    │   │   ├── canvas/               # Album canvas and artist video providers
    │   │   ├── recognition/          # Shazam/recognition provider clients
    │   │   └── ai/                   # OpenRouter, OpenAI, Gemini, DeepL, and custom AI
    │   ├── integrations/
    │   │   ├── spotify/
    │   │   ├── discord/
    │   │   ├── lastfm/
    │   │   ├── listenbrainz/
    │   │   ├── listenTogether/
    │   │   └── cast/
    │   ├── jobs/                     # Background sync, preload, cleanup, and scheduled work
    │   ├── analytics/                # Privacy-safe product telemetry, if enabled
    │   ├── connectivity/             # Network status and service reachability
    │   └── logging/                  # Redacted structured logging
    │
    ├── data/
    │   ├── dto/                      # Remote and import data-transfer objects
    │   ├── remote/                   # API data sources
    │   ├── local/                    # Database and local-file data sources
    │   ├── repositories/             # Repository implementations
    │   ├── mappers/                  # DTO ↔ domain ↔ database mapping
    │   └── validators/               # Response, file, and import validation
    │
    ├── state/
    │   ├── store.ts                  # Redux store composition
    │   ├── slices/                   # Cross-feature state slices
    │   ├── selectors/                # Memoized state selectors
    │   ├── middleware/               # Persistence, logging, and native-event middleware
    │   └── persistence.ts            # Explicit persistence allowlists
    │
    ├── storage/
    │   ├── database/                 # SQLite schema, migrations, queries, and transactions
    │   ├── preferences/              # Non-secret settings repository
    │   ├── secure/                   # Keychain/Keystore secure storage adapter
    │   ├── files/                    # Scoped file and document operations
    │   ├── downloads/                # Intentional offline media storage
    │   ├── cache/                    # Song, image, metadata, and lyric caches
    │   └── backup/                   # Encrypted/validated backup and restore logic
    │
    ├── native/                       # Typed adapters around platform APIs
    │   ├── playback/
    │   ├── recognition/
    │   ├── mediaLibrary/
    │   ├── documents/
    │   ├── deepLinks/
    │   ├── notifications/
    │   ├── widgets/
    │   ├── cast/
    │   ├── audioEffects/
    │   ├── auth/
    │   ├── screenPrivacy/
    │   ├── appUpdates/
    │   └── capabilities/
    │
    ├── security/
    │   ├── auth/                     # Session, OAuth/PKCE, logout, and revoke policies
    │   ├── secrets/                  # Keychain/Keystore access and secret lifecycle
    │   ├── privacy/                  # Screenshot, history, analytics, and deletion rules
    │   ├── validation/               # URL, deep-link, form, file, and provider validation
    │   ├── redaction/                # Log, crash, analytics, and backup redaction
    │   ├── permissions/              # Just-in-time permission requests and rationale
    │   └── webview/                  # Origin allowlists and secure WebView policies
    │
    └── assets/                       # Icons, fonts, animations, illustrations, and artwork
```

### 32.1 Folder responsibility rules

| Area | Responsibility | Must not contain |
| --- | --- | --- |
| `screens` | Route composition, screen-level loading/error handling, and navigation events. | Direct API calls, SQL, secure-storage access, or provider-specific parsing. |
| `features` | User-facing behavior, feature hooks, selectors, feature state, and feature-specific UI composition. | Platform implementations that can be isolated in `native`. |
| `components` | Reusable Gaan UI that combines shared primitives with domain display behavior. | Navigation side effects hidden inside generic components. |
| `shared/ui` | Platform-neutral design-system primitives. | Music-domain logic or provider names. |
| `modules` | Pure entities, repository ports, validation, and use cases. | React components, React Navigation, HTTP libraries, or native objects. |
| `services` | External providers, network orchestration, background work, and integration clients. | JSX and direct screen rendering. |
| `data` | Remote/local DTOs, repositories, mappers, and validators. | UI state or presentation-specific formatting. |
| `storage` | Database, preferences, files, downloads, cache, and backup implementation. | Provider-specific UI decisions. |
| `native` | Small typed bridges to Android/iOS APIs. | Business rules that could run in TypeScript. |
| `security` | Secret lifecycle, validation, permissions, redaction, and privacy policy enforcement. | Feature UI that bypasses the security APIs. |

The application should have one dependency-composition root in `app/bootstrap`. Avoid creating a separate service locator inside every feature; inject repository and service interfaces so that tests can use deterministic fakes.

## 33. Component architecture and design system

The UI should be built from three layers:

1. **Shared primitives:** generic controls with no music-specific behavior.
2. **Gaan components:** reusable media, player, library, discovery, menu, dialog, and settings components.
3. **Screen compositions:** route-level arrangements that connect feature state to components.

### 33.1 Component contract

Every reusable component should define:

- A focused responsibility.
- Typed props and callback events.
- Loading, empty, error, disabled, and accessibility states where relevant.
- A stable test identifier for end-to-end testing.
- Accessibility label, hint, role, and state.
- Platform-neutral behavior, with platform-specific behavior delegated to a native adapter.
- No hidden network, database, analytics, or navigation side effects unless the component is explicitly named as a feature container.

### 33.2 Home screen composition

The Home screen should be composed rather than implemented as one large component:

```text
HomeScreen
├── ScreenScaffold
│   ├── HomeHeader
│   │   ├── Greeting/Date block
│   │   ├── HistoryButton
│   │   ├── StatsButton
│   │   ├── ListenTogetherButton
│   │   └── SettingsButton
│   └── HomeScrollView
│       ├── HeroSection
│       ├── SpeedDialGrid
│       ├── QuickPicksSection
│       ├── KeepListeningSection
│       ├── ForgottenFavoritesSection
│       ├── SimilarToSection
│       ├── UserPlaylistsSection
│       └── NewReleasesSection
├── MiniPlayer
└── MainNavigation
```

Every section should be independently loadable and hideable. A failed recommendation shelf must not prevent the rest of Home from rendering.

### 33.3 HeroSection component

`HeroSection` is the large, prominent Home area used for featured playlists, current recommendations, highlighted releases, or a time-aware animated background. It is a presentation component backed by a feature-level view model; it must not fetch content directly.

#### Responsibilities

- Display one featured item or a horizontally paged set of featured items.
- Render artwork, animated canvas/video, gradient overlay, title, subtitle, and metadata.
- Provide primary actions such as **Play**, **Shuffle**, **Open**, **Add to library**, or **More**.
- Adapt artwork cropping and contrast so text remains readable.
- Expose loading, empty, offline, and error states.
- Pause or reduce animation when the screen is not visible, the user enables reduced motion, or the device is under resource pressure.

#### Suggested typed contract

```ts
export type HeroItem = {
  id: string;
  kind: 'song' | 'album' | 'artist' | 'playlist' | 'browse';
  title: string;
  subtitle?: string;
  artworkUri?: string;
  backgroundVideoUri?: string;
  accentColor?: string;
  isPlayable: boolean;
};

export type HeroSectionProps = {
  items: HeroItem[];
  isLoading: boolean;
  error?: string;
  onPrimaryAction: (item: HeroItem) => void;
  onOpen: (item: HeroItem) => void;
  onMore: (item: HeroItem) => void;
  onRetry: () => void;
};
```

#### Behavior and states

| State | Expected behavior |
| --- | --- |
| Loading | Show a fixed-size skeleton with no layout jump. Do not autoplay a video. |
| Ready | Show artwork and content; enable the primary action and paging indicators. |
| Empty | Collapse the section or show a neutral empty placeholder; do not show broken artwork. |
| Offline | Show cached hero content when available and a non-blocking offline indicator. |
| Error | Show a retry action that reloads only the hero data. |
| Paused/backgrounded | Pause video/canvas and release heavy resources when the screen is not active. |
| Reduced motion | Use a static artwork treatment and preserve the same controls. |
| Small screen | Reduce text lines and keep primary actions reachable without clipping. |

#### Accessibility and performance

- Expose the hero as a labelled region, not as an unlabeled decorative image.
- Give the artwork an informative label such as “Featured playlist: [name]”.
- Provide accessible labels for every action and announce page changes.
- Use a poster image before video playback and enforce a memory/size budget.
- Do not rely on color alone for the selected page or playback state.
- Keep the hero's height stable so shelves below do not jump while artwork loads.

### 33.4 Shared primitive components

| Component | Responsibility and behavior |
| --- | --- |
| `ScreenScaffold` | Applies safe areas, background, content insets, top-bar behavior, mini-player spacing, and screen-level accessibility. |
| `TopBar` | Renders title, back, search, refresh, selection, and overflow actions with typed callbacks. |
| `MainNavigation` | Renders bottom tabs, floating tabs, or a navigation rail based on layout and capability state. |
| `Button` / `IconButton` | Standardizes touch target, visual state, loading, disabled state, tooltip, and accessibility label. |
| `Card` / `Surface` | Provides shared shape, elevation, border, Liquid Glass, and press behavior. |
| `Chip` / `FilterChip` | Displays a selectable filter with selected, disabled, and loading states. |
| `SearchField` | Handles query text, submit, clear, focus, keyboard behavior, suggestions, and accessibility. |
| `SelectRow` | Opens an enum/list selector and displays the current value. |
| `SwitchRow` | Displays a setting title, description, switch, disabled state, and optional warning badge. |
| `SliderRow` | Displays a numeric setting, value label, reset action, and accessible increment/decrement behavior. |
| `Dialog` | Standardizes title, body, confirm, cancel, dismiss, destructive styling, and keyboard handling. |
| `BottomSheet` | Provides modal sheet behavior, drag handle, focus management, nested navigation, and dismissal policy. |
| `SnackbarHost` | Displays non-blocking feedback with optional retry and undo actions. |
| `Shimmer` / `Skeleton` | Communicates loading without presenting interactive fake controls. |
| `EmptyState` | Explains why a collection is empty and presents one relevant next action. |
| `ErrorState` | Explains a recoverable failure and presents Retry, Back, or Settings actions. |
| `ProgressOverlay` | Shows blocking import, restore, download, or update progress with cancel behavior. |

### 33.5 Media and discovery components

| Component | Responsibility and behavior |
| --- | --- |
| `SongRow` | Artwork, title, artists, quality/download/playing indicators, play callback, and overflow menu. Supports compact, selectable, queue, and local-file variants. |
| `SongGridItem` | Compact song artwork/title card for responsive grids. Avoids duplicating row action logic. |
| `AlbumCard` | Artwork, album title, artist, explicit badge, download state, and album menu. |
| `ArtistCard` | Artist artwork, name, subscriber/listener metadata, subscription/library state, and artist menu. |
| `PlaylistCard` | Playlist cover, name, count/source badge, pinned/downloaded state, and playlist menu. |
| `VideoCard` | Video thumbnail, title, channel/artist, duration, and video-specific actions. |
| `HorizontalShelf` | Horizontal paged section with title, see-all action, snap behavior, loading skeleton, and partial-failure isolation. |
| `SectionHeader` | Section title, subtitle, count, and optional See all/More action. |
| `SpeedDialGrid` | Pinned playlists, favorite destinations, or shortcut actions. Supports reorder and empty state. |
| `MoodGenreTile` | Accessible mood/genre tile with stable artwork/color and browse navigation. |
| `FilterChipRow` | Scrollable filter row with selected state, restoration, and keyboard/assistive navigation. |
| `SortHeader` | Sort field, direction, custom-order entry, and persistence of the current collection sort. |
| `SelectionToolbar` | Selected-count label, select-all, clear selection, and bulk action menu. |

### 33.6 Player and queue components

| Component | Responsibility and behavior |
| --- | --- |
| `MiniPlayer` | Persistent artwork/title, progress, play/pause, next/previous, device state, and expansion gesture. |
| `ExpandedPlayer` | Full playback presentation, artwork/canvas, controls, seek, volume, like, download, lyrics, queue, device, sleep timer, and overflow. |
| `PlayerControls` | Pure control group that receives playback state and emits commands; it does not own the player service. |
| `SeekBar` / `VolumeSlider` | Accessible seek/volume controls with buffered position, scrubbing, haptics, and platform scaling. |
| `PlaybackStatusBadge` | Shows buffering, playing, paused, error, Cast, Automix, or offline state. |
| `QueueSheet` | Queue count/duration, lock state, reorder, swipe removal, selection, recommendations, and undo. |
| `QueueItem` | Displays position, current indicator, artwork, title, duration, drag handle, and item menu. |
| `AudioDevicePicker` | Lists phone, wired, Bluetooth, HDMI, and Cast routes with permission/error handling. |
| `SleepTimerDialog` | Supports duration selection and end-of-song behavior. |
| `MediaDetailsSheet` | Displays technical metadata and provides copy-to-clipboard actions. |
| `RingtoneTrimmer` | Provides start/end selection, preview, validation, and export progress. |

### 33.7 Lyrics components

| Component | Responsibility and behavior |
| --- | --- |
| `LyricsView` | Selects the appropriate renderer for synchronized, plain, translated, romanized, or unavailable lyrics. |
| `LyricsLine` | Renders one timed line with active, upcoming, translated, and romanized states. |
| `WordTimedLyrics` | Handles word-level timing without blocking the player thread. |
| `LyricsProviderBadge` | Identifies the active provider and exposes provider/result selection. |
| `LyricsToolbar` | Edit, search, refetch, translate, romanize, offset, and display controls. |
| `LyricsOffsetDialog` | Applies a validated positive/negative timing offset and supports reset. |
| `LyricsStateView` | Handles loading, provider fallback, no lyrics, translation failure, and retry. |

### 33.8 Settings, menu, and feedback components

| Component | Responsibility and behavior |
| --- | --- |
| `SettingsGroup` | Groups related settings with heading, description, searchable metadata, and optional warning. |
| `SettingsRow` | Standard title/description/icon/trailing-control layout with highlight support from Settings Search. |
| `ProviderSelector` | Displays provider choices and provider-specific help without exposing secrets. |
| `SecureTextField` | Masks secrets, supports reveal/copy only when explicitly requested, and prevents accidental logging. |
| `SongMenu` | Provides shared song actions: play, queue, library, like, download, playlist, share, metadata, and removal. |
| `AlbumMenu` / `ArtistMenu` / `PlaylistMenu` | Provides type-specific actions while reusing the same command handlers. |
| `ConfirmationDialog` | Confirms destructive actions with explicit scope and safe default focus. |
| `ImportProgressDialog` | Displays source, current item, counts, failures, cancel, and completion summary. |
| `CommentSheet` | Loads comments, pagination, reply/detail navigation, and close/back behavior. |
| `ColorPicker` | Chooses a theme/glass color using swatches and validated hex input. |
| `FontPicker` | Applies system, imported, or downloaded fonts to app, lyrics, or player scopes. |

## 34. Module, feature, and service boundaries

### 34.1 Domain modules

Domain modules contain pure TypeScript rules and use cases. They should be testable without React Native, a device, a network, or a database.

| Module | Main entities | Main use cases |
| --- | --- | --- |
| `catalog` | Song, Album, Artist, Playlist, Video, BrowsePage, SearchResult | Search, browse, open details, start radio, load recommendations, map provider content. |
| `playback` | Track, Queue, PlaybackState, RepeatMode, ShuffleState, SleepTimer, AudioDevice | Play, pause, seek, next, previous, queue management, shuffle/repeat, radio, Automix, output selection. |
| `library` | LibraryItem, LikeState, LibraryFilter, Collection | Like, save, remove, filter, sort, bulk actions, account synchronization. |
| `playlists` | Playlist, PlaylistEntry, PlaylistSource, PlaylistLock | Create, rename, delete, reorder, artwork, import, export, sync, AI modification. |
| `downloads` | DownloadTask, DownloadState, CacheEntry, StorageUsage | Start/cancel/pause downloads, resume, clear downloads, enforce cache limits, report progress. |
| `lyrics` | Lyrics, LyricLine, Translation, Romanization, ProviderResult | Select provider, apply priority, search/refetch, translate, romanize, edit, offset timing. |
| `recognition` | RecognitionSession, RecognitionMatch, RecognitionHistoryEntry | Start/stop capture, handle permission, process match, retry, save/delete history. |
| `collaboration` | Room, Participant, RoomRole, SyncState, ChatMessage | Create/join, synchronize, approve requests, block users, chat, force resync, leave. |
| `account` | Account, Session, AuthProvider, SyncStatus | Login, logout, token validation, account browsing, remote-library sync. |
| `statistics` | PlayEvent, TimePeriod, ListeningSummary, TopItem | Record plays, aggregate songs/artists/albums, compute weekly/monthly/yearly summaries. |
| `settings` | SettingDefinition, SettingValue, SettingCategory, CapabilityRequirement | Read/write settings, search settings, validate values, expose platform-aware controls. |
| `integrations` | IntegrationAccount, ScrobbleEvent, Presence, ImportSource | Spotify import, Discord Rich Presence, Last.fm scrobbling, ListenBrainz, Cast. |

Each module should expose commands and queries through explicit functions or use-case objects. For example, `playback.playTrack()` may depend on a `PlaybackPort`, while the screen never knows whether the implementation is Media3 or AVFoundation.

### 34.2 Feature folders

Features are vertical slices that combine a module, feature state, selectors, hooks, and feature-specific UI. A typical feature should contain:

```text
features/<feature-name>/
├── components/       # Only components owned by this feature
├── hooks/             # useHomeData, useQueueActions, useSettingsSearch, etc.
├── state/             # Feature slice, actions, selectors, and query adapters
├── useCases/          # Orchestration that combines one or more domain modules
├── schemas/           # Runtime validation for feature input/output
├── mappers/           # Feature-specific view-model mapping
└── index.ts           # Public feature API
```

Recommended feature responsibilities:

- **`home`:** section ordering, hero data, Quick Picks, Speed Dial, recommendation refresh, and shelf-level failure isolation.
- **`search`:** query input, history, suggestions, online/local switching, result tabs, and result actions.
- **`discovery`:** charts, Explore, moods, genres, new releases, browse pages, and related content.
- **`library`:** library chips, filters, sorting, list/grid state, selection, and personal collections.
- **`playlists`:** playlist detail state, creation, editing, artwork, reorder, import, sync, and AI modification.
- **`downloads`:** download manager, progress, offline availability, storage usage, and cleanup.
- **`player`:** playback commands, player presentation, queue, mini-player, device routing, timers, and player menus.
- **`lyrics`:** provider selection, lyric rendering, translation, romanization, animation settings, and offset editing.
- **`recognition`:** microphone permission, recognition states, match display, and recognition history.
- **`listenTogether`:** room lifecycle, participant state, synchronization, host actions, requests, and chat.
- **`account`:** authentication, account content, logout policy, and account synchronization.
- **`imports`:** Spotify, M3U, CSV, local backup, restore, column mapping, and import progress.
- **`history`:** listening/search history presentation, filtering, grouping, pause/clear actions, and bulk removal.
- **`statistics`:** period selectors, top lists, activity history, and listening summaries.
- **`settings`:** settings registry, search index, category screens, validation, highlights, and platform availability.
- **`integrations`:** Discord, Last.fm, ListenBrainz, Google Cast, and provider-specific account state.

### 34.3 Service layer

Services are implementations of external protocols or long-running orchestration. They must expose stable interfaces to modules and hide transport details.

#### API and provider services

- `services/api/httpClient.ts`: HTTPS client, authentication headers, timeout, retry, and cancellation policy.
- `services/providers/youtube/catalogClient.ts`: search, browse, album, artist, and playlist requests.
- `services/providers/youtube/streamResolver.ts`: format selection, cipher/config updates, and stream fallback.
- `services/providers/lyrics/*`: provider adapters returning normalized lyric results.
- `services/providers/canvas/*`: album canvas and artist video adapters.
- `services/providers/recognition/*`: recognition request and match adapters.
- `services/providers/ai/*`: provider-neutral translation/recommendation clients.
- `services/connectivity/*`: network reachability, IP-version policy, proxy configuration, and service uptime.

#### Integration services

- `services/integrations/spotify`: OAuth, playlist discovery, liked songs, link import, refresh, and logout.
- `services/integrations/discord`: OAuth/token flow, Rich Presence, presence refresh, and preview resolution.
- `services/integrations/lastfm`: login, scrobbling, now-playing, like synchronization, and delay policy.
- `services/integrations/listenbrainz`: token validation and scrobble submission.
- `services/integrations/listenTogether`: room transport, reconnection, synchronization, and room logs.
- `services/integrations/cast`: Cast session, remote playback, seek, queue, and volume.

#### Background jobs

Use a durable job abstraction for:

- Download and retry processing.
- Next-song and lyric preloading.
- Account/library synchronization.
- Spotify import.
- Backup creation and restore.
- Cache eviction.
- Service uptime checks.
- Echo Extractor updates.
- AI recommendation refresh.

Every job should have an ID, state, progress, cancellation method, retry policy, and redacted diagnostic information.

### 34.4 Feature-to-service matrix

| User capability | Feature layer | Domain module | Service/native layer |
| --- | --- | --- | --- |
| Home hero and shelves | `features/home` | `catalog` | YouTube/catalog, canvas, recommendation services |
| Online search | `features/search` | `catalog` | YouTube search and suggestion services |
| Play a song | `features/player` | `playback` | Native playback, stream resolver, notification/media session |
| Download a song | `features/downloads` | `downloads` | Native download job, files, secure storage, cache |
| Liked/downloaded playlists | `features/library` / `features/playlists` | `library`, `playlists` | SQLite repositories and download manager |
| Lyrics | `features/lyrics` | `lyrics` | Lyrics providers, AI translation, romanization services |
| Echo Find | `features/recognition` | `recognition` | Microphone/recognition native module |
| Listen Together | `features/listenTogether` | `collaboration` | WebSocket/room service, playback bridge |
| Spotify import | `features/imports` | `integrations`, `playlists` | Spotify service, import job, SQLite |
| Settings | `features/settings` | `settings` | Preferences, secure storage, capability service |
| Discord/Last.fm/ListenBrainz | `features/integrations` | `integrations` | OAuth/token and provider services |

## 35. Screen-wise React Native structure

Screens should remain thin route containers. Each screen should read feature state, dispatch user intent, render components, and navigate to another typed route. The following file layout preserves the current screen inventory.

```text
src/screens/
├── main/
│   ├── HomeScreen.tsx
│   ├── SearchScreen.tsx
│   ├── ListenTogetherScreen.tsx
│   └── LibraryScreen.tsx
│
├── discovery/
│   ├── ChartsScreen.tsx
│   ├── ExploreScreen.tsx
│   ├── MoodAndGenresScreen.tsx
│   ├── NewReleasesScreen.tsx
│   ├── BrowseScreen.tsx
│   └── YouTubeBrowseScreen.tsx
│
├── content/
│   ├── OnlineSearchResultsScreen.tsx
│   ├── AlbumScreen.tsx
│   ├── ArtistScreen.tsx
│   ├── ArtistSongsScreen.tsx
│   ├── ArtistAlbumsScreen.tsx
│   ├── ArtistItemsScreen.tsx
│   └── AccountContentScreen.tsx
│
├── library/
│   ├── LibrarySongsScreen.tsx
│   ├── LibraryAlbumsScreen.tsx
│   ├── LibraryArtistsScreen.tsx
│   ├── LibraryPlaylistsScreen.tsx
│   ├── LibraryMixScreen.tsx
│   └── LocalSongsScreen.tsx
│
├── playlists/
│   ├── OnlinePlaylistScreen.tsx
│   ├── LocalPlaylistScreen.tsx
│   ├── AutomaticPlaylistScreen.tsx
│   ├── CachePlaylistScreen.tsx
│   └── TopPlaylistScreen.tsx
│
├── player/
│   ├── ExpandedPlayerScreen.tsx
│   ├── QueueScreen.tsx
│   └── AmbientModeScreen.tsx
│
├── lyrics/
│   ├── FullScreenLyricsScreen.tsx
│   ├── LyricsSearchScreen.tsx
│   └── LyricsProviderScreen.tsx
│
├── recognition/
│   ├── RecognitionScreen.tsx
│   └── RecognitionHistoryScreen.tsx
│
├── collaboration/
│   ├── ListenTogetherRoomScreen.tsx
│   └── ListenTogetherChatScreen.tsx
│
├── account/
│   ├── LoginScreen.tsx
│   └── AccountScreen.tsx
│
├── imports/
│   ├── SpotifyImportScreen.tsx
│   ├── BackupRestoreScreen.tsx
│   ├── CsvImportScreen.tsx
│   └── M3uImportScreen.tsx
│
├── settings/
│   ├── SettingsScreen.tsx
│   ├── AccountSettingsScreen.tsx
│   ├── AiSettingsScreen.tsx
│   ├── AppearanceSettingsScreen.tsx
│   ├── ThemeScreen.tsx
│   ├── LiquidGlassScreen.tsx
│   ├── FontsScreen.tsx
│   ├── FontsBrowseScreen.tsx
│   ├── PlayerSettingsScreen.tsx
│   ├── EqualizerScreen.tsx
│   ├── ContentSettingsScreen.tsx
│   ├── RomanizationScreen.tsx
│   ├── StorageSettingsScreen.tsx
│   ├── PrivacySettingsScreen.tsx
│   ├── BackupRestoreSettingsScreen.tsx
│   ├── SpotifyImportSettingsScreen.tsx
│   ├── DiscordSettingsScreen.tsx
│   ├── DiscordExperimentalScreen.tsx
│   ├── LastFmSettingsScreen.tsx
│   └── ListenTogetherSettingsScreen.tsx
│
└── system/
    ├── UpdateSettingsScreen.tsx
    ├── UpdateScreen.tsx
    ├── ChangelogScreen.tsx
    ├── CommitsScreen.tsx
    ├── EchoExtractorScreen.tsx
    ├── ServiceUptimeScreen.tsx
    ├── AboutScreen.tsx
    └── SupportScreen.tsx
```

### 35.1 Screen implementation pattern

Each screen should follow this pattern:

```text
Screen
├── useFeatureViewModel()
├── ScreenScaffold
│   ├── TopBar
│   ├── Loading / Error / Empty state
│   └── Feature components
├── Modal or sheet registrations
└── navigation callbacks
```

Example responsibilities for `HomeScreen`:

- Ask `useHomeViewModel()` for hero, shelves, loading, error, and refresh state.
- Render `HeroSection`, `SpeedDialGrid`, and `HorizontalShelf` components.
- Pass `onPlay`, `onOpen`, and `onMore` callbacks from the feature view model.
- Render `MiniPlayer` through the application shell rather than creating a second player instance.
- Keep navigation decisions in typed navigation callbacks.

Example responsibilities for `SettingsScreen`:

- Load the settings registry and searchable index.
- Filter by title/description without reimplementing every setting's storage logic.
- Navigate to a typed category route with an optional `highlightKey`.
- Render `SettingsGroup` and `SettingsRow` components.
- Leave value validation and persistence to the typed `SettingsRepository`.

### 35.2 Screen-level performance rules

- Use virtualized lists for songs, playlists, comments, history, and search results.
- Memoize media cards and rows by stable item ID.
- Keep artwork loading cancellable and cache-aware.
- Pause hero video, canvas, and artist background video when screens lose focus.
- Use selectors that return only the state needed by a component.
- Do not re-render the entire Home screen when queue position changes.
- Use pagination and incremental loading for provider browse pages and comments.
- Use a stable placeholder size to avoid layout shifts.

## 36. Security-oriented folder structure

Security should be a first-class boundary, not a collection of helper functions scattered across features.

```text
src/security/
├── auth/
│   ├── AuthSession.ts                # Typed session state without exposing raw secrets
│   ├── AuthProvider.ts                # Provider-neutral login/logout contract
│   ├── OAuthPkce.ts                   # PKCE verifier/challenge and state handling
│   ├── SessionPolicy.ts               # Expiry, refresh, revoke, and logout rules
│   └── RedirectUriPolicy.ts            # Exact approved redirect URI validation
│
├── secrets/
│   ├── SecureStore.ts                 # Keychain/Keystore abstraction
│   ├── SecretNames.ts                 # Allowlisted secret identifiers
│   ├── SecretLifecycle.ts             # Save, read, rotate, revoke, and delete policy
│   └── SecureStoreErrors.ts
│
├── privacy/
│   ├── PrivacyPolicy.ts               # Data categories and retention decisions
│   ├── HistoryPrivacy.ts              # Pause/clear listen and search history
│   ├── ScreenshotPrivacy.ts           # Android secure window/iOS switcher redaction
│   ├── AnalyticsConsent.ts            # Consent and telemetry state
│   ├── DataDeletion.ts                # Local data and integration cleanup
│   └── MicrophoneDataPolicy.ts        # No persistent raw recognition recording
│
├── validation/
│   ├── DeepLinkSchema.ts              # URL/scheme/path/query validation
│   ├── ProviderUrlSchema.ts           # Provider, proxy, and custom endpoint validation
│   ├── ImportSchema.ts                # CSV/M3U/backup validation
│   ├── RoomSchema.ts                  # Room codes, messages, and command validation
│   ├── SettingsSchema.ts              # Range, enum, and cross-setting validation
│   └── TextSanitizer.ts               # Lyrics, comments, titles, and HTML sanitization
│
├── redaction/
│   ├── RedactedLogger.ts              # Structured logger with automatic redaction
│   ├── SensitiveFieldRules.ts        # Token, cookie, key, URL, room-code patterns
│   ├── CrashRedaction.ts              # Crash/context cleanup
│   └── BackupRedaction.ts             # Backup export allowlist
│
├── permissions/
│   ├── PermissionTypes.ts             # Cross-platform permission model
│   ├── PermissionService.ts           # Just-in-time permission requests
│   ├── PermissionRationale.ts         # User-facing explanations
│   └── PermissionRecovery.ts          # Settings redirect and denied-state handling
│
└── webview/
    ├── OriginAllowlist.ts             # Approved authentication/provider origins
    ├── WebViewPolicy.ts               # Navigation, cookies, downloads, and JS policy
    ├── OAuthWebView.tsx               # Secure provider login wrapper
    └── WebViewCleanup.ts              # Logout/session cleanup
```

### 36.1 Sensitive data classification

| Data class | Examples | Required storage/handling |
| --- | --- | --- |
| Critical secret | API keys, OAuth refresh tokens, YouTube cookies, Discord tokens, proxy passwords | Keychain/Keystore only; never Redux, logs, screenshots, ordinary preferences, or backups. |
| Sensitive account data | Account IDs, Spotify sessions, ListenBrainz tokens, Last.fm credentials, room credentials | Secure storage where secret; minimal local persistence; clear on logout/revoke. |
| Private activity | Listening history, search history, recognition history, playlists, statistics | SQLite with explicit retention and deletion controls; redact from telemetry. |
| Personal files | Downloads, custom artwork, imported fonts, backups, local audio paths | Scoped storage/document permissions; validate paths and avoid unintended backup. |
| Public content | Song titles, artwork URLs, public provider metadata | Normal cache may be used, but validate and sanitize before rendering. |

### 36.2 Authentication and WebView rules

- Prefer OAuth with PKCE, state, nonce, exact redirect URI matching, and the platform's secure external authentication session.
- Never inject arbitrary JavaScript into an authentication WebView. If provider-specific extraction is unavoidable, restrict it to approved origins and a minimal bridge.
- Disable arbitrary file access, unsafe navigation, mixed content, and untrusted pop-up flows.
- Clear cookies, web storage, cached tokens, and provider state when the user logs out.
- Validate callback state before accepting an authenticated session.
- Keep provider-specific login code in `services/integrations` and `security/webview`; screens should only render status and actions.

### 36.3 Network and endpoint rules

- Require HTTPS/WSS by default.
- Enforce iOS App Transport Security and Android Network Security Configuration.
- Allow cleartext only for an explicitly entered local Listen Together server, with a visible warning and no automatic fallback.
- Validate custom AI URLs, proxy URLs, port ranges, supported schemes, and hostname formats.
- Apply timeouts, cancellation, safe retry limits, and rate-limit handling.
- Never include an organization or provider's private API key in JavaScript, native source, release artifacts, or public configuration.
- Redact authorization headers, cookies, query tokens, signed media URLs, and proxy credentials before logging.

### 36.4 Permission model

Request permissions only when a user starts the feature that needs them:

- Microphone for Echo Find.
- Notifications for playback/recognition notifications.
- Media/library access for local songs.
- Bluetooth for device discovery and playback routing.
- Background audio or foreground services for uninterrupted playback.
- Document/file access for imports, exports, backups, and custom fonts/artwork.
- Screen capture protection or secure-window behavior for Privacy settings.

Every permission request should have:

1. A short in-context explanation.
2. A request action.
3. A denied state that keeps the rest of the screen usable.
4. A route to system settings when the permission is permanently denied.
5. A testable status exposed by `PermissionService`.

### 36.5 Import, deep-link, and content safety

- Reject malformed or unsupported deep links instead of passing arbitrary values into provider requests.
- Normalize and validate playlist IDs, browse IDs, artist IDs, query parameters, room codes, and custom URLs.
- Prevent path traversal during backup restore, M3U/CSV import, font import, artwork selection, and exports.
- Sanitize lyrics, comments, provider HTML, and external titles before rendering.
- Treat all Listen Together messages and host commands as untrusted input.
- Bound imported text length, number of rows, image size, and playlist item count to protect memory and UI responsiveness.

### 36.6 Logging, diagnostics, and support

Playback logs, service uptime, Echo Extractor history, import progress, and crash reports must be useful without exposing private data. Automatic redaction should cover:

- API keys and access/refresh tokens.
- Cookies and authorization headers.
- Proxy usernames/passwords.
- Room codes, private server URLs, and invitation links.
- Search queries and personal playlist names when telemetry is enabled.
- Local file paths and account email addresses.
- Signed stream URLs and provider request parameters.

The user should be able to copy a redacted diagnostic report and clear local logs from the application.

## 37. State, data, storage, and offline behavior

### 37.1 State ownership

Use Redux Toolkit for durable cross-feature state:

```text
src/state/
├── store.ts
├── slices/
│   ├── appSlice.ts
│   ├── sessionSlice.ts
│   ├── playerSlice.ts
│   ├── queueSlice.ts
│   ├── librarySlice.ts
│   ├── downloadsSlice.ts
│   ├── settingsSlice.ts
│   ├── privacySlice.ts
│   ├── collaborationSlice.ts
│   ├── recognitionSlice.ts
│   └── uiSlice.ts
├── selectors/
├── middleware/
└── persistence.ts
```

Rules:

- RTK Query or an equivalent query layer owns remote request caching and invalidation.
- SQLite is the source of truth for the offline library, local playlists, history, lyrics, statistics, and recognition records.
- Native playback events update player and queue state; JavaScript does not simulate playback position.
- Native download events update durable progress and survive screen changes.
- Listen Together state is updated from transport events and reconciled with local playback state.
- Persist only an explicit allowlist, such as selected tab, theme, non-sensitive settings, queue metadata, and last playback position.
- Never persist raw cookies, API keys, tokens, proxy passwords, microphone recordings, or unredacted room credentials in Redux.

### 37.2 Database and repository layout

```text
src/storage/database/
├── schema/
│   ├── songs.sql
│   ├── albums.sql
│   ├── artists.sql
│   ├── playlists.sql
│   ├── playlistEntries.sql
│   ├── lyrics.sql
│   ├── playEvents.sql
│   ├── searchHistory.sql
│   ├── recognitionHistory.sql
│   └── settingsMetadata.sql
├── migrations/
├── queries/
├── transactions/
└── database.ts
```

The data layer should map provider-specific DTOs into stable domain entities:

```text
Remote DTO → Remote validator → Mapper → Domain entity → Repository/use case → View model
Local row  → Database mapper   → Domain entity → Repository/use case → View model
```

### 37.3 File, download, and cache policy

Use separate storage areas for:

- Intentional offline downloads.
- Temporary stream cache.
- Artwork/image cache.
- Lyrics and metadata cache.
- Imported fonts and custom artwork.
- Backup/export files.
- Redacted logs.

Downloads must never be deleted by a normal cache eviction. Cache limits, clear-cache actions, and downloaded-song cleanup should be implemented as separate use cases with separate confirmation dialogs.

## 38. Native bridge and iOS/Android parity

Native code should expose small, typed, platform-neutral interfaces. A native module should emit domain events and accept domain commands rather than returning platform-specific objects to screens.

### 38.1 Required native adapters

```text
PlaybackModule
  play(track)
  pause()
  seek(positionMs)
  setQueue(queue)
  observePlaybackEvents()

RecognitionModule
  requestPermission()
  start()
  stop()
  observeRecognitionEvents()

DocumentModule
  pickFile(options)
  pickDirectory()
  exportFile(file, destination)

AudioEffectsModule
  openEqualizer()
  setProfile(profile)

CapabilityModule
  getCapabilities()
```

### 38.2 Platform mapping

| Capability | Android | iOS | Product behavior when unavailable |
| --- | --- | --- | --- |
| Background playback | Media3/ExoPlayer foreground service and MediaSession | AVPlayer/AVAudioSession, Now Playing, background audio | Keep playback in-app and show a clear limitation. |
| Downloads | Background worker/service and scoped storage | Background transfer and app container/files | Show progress and allow resume/cancel. |
| Recognition | Microphone service and recognition provider | ShazamKit/audio session where supported | Disable recognition and explain the permission/platform limitation. |
| Local media | MediaStore/audio permission | Media/document picker and user-selected files | Keep the Local Songs screen usable with selected documents. |
| Cast | Google Cast in GMS build | iOS Cast integration where included | Hide Cast controls when capability is false. |
| Widgets | App Widgets | WidgetKit | Provide platform-specific widget capabilities without changing core playback. |
| Quick actions | Quick Settings tile and launcher shortcuts | App Intents and Shortcuts | Keep the same action available from the app. |
| Authentication | Custom Tabs or secure provider session | `ASWebAuthenticationSession` | Fall back to an approved external user-agent flow. |
| Equalizer | Android audio-effect panel | iOS audio processing limitations | Show only supported controls and avoid a broken route. |
| Screen privacy | Secure window and Recents protection | App-switcher snapshot redaction | Honor the Privacy setting as closely as each platform allows. |
| Updates | Signed in-app APK/update flow where allowed | App Store update flow | Direct the user to the platform-approved update path. |
| Ringtones | Android ringtone creation and system assignment | Export/share fallback; no unrestricted system assignment | Explain the iOS limitation rather than presenting a non-working button. |

### 38.3 Capability flags

Expose capabilities once from `native/capabilities`:

```ts
export type AppCapabilities = {
  castAvailable: boolean;
  backgroundRecognitionAvailable: boolean;
  systemEqualizerAvailable: boolean;
  inAppUpdateAvailable: boolean;
  ringtoneAssignmentAvailable: boolean;
  widgetsAvailable: boolean;
  appLinksAvailable: boolean;
};
```

Features should use these flags to hide or explain unsupported controls. Do not scatter `Platform.OS === 'android'` checks throughout presentation code.

## 39. Navigation, routes, and deep-link migration

### 39.1 Navigator hierarchy

```text
RootNavigator
├── StartupStack
│   └── WelcomeScreen
├── MainTabs
│   ├── HomeStack
│   ├── SearchStack
│   ├── ListenTogetherStack
│   └── LibraryStack
├── ContentStack
├── PlayerModalStack
├── SettingsStack
├── AuthenticationStack
└── SystemStack
```

The persistent mini-player should be owned by the application shell and rendered above the current navigator. The expanded player, queue, full-screen lyrics, comments, audio-device picker, and sleep timer should use a typed modal/sheet navigator so they can be opened from Home, Search, Library, detail pages, and external deep links.

### 39.2 Typed route contracts

The current route inventory should be migrated to a typed React Navigation param list. For example:

```ts
export type RootStackParamList = {
  MainTabs: undefined;
  Album: { albumId: string };
  Artist: { artistId: string };
  ArtistSongs: { artistId: string };
  ArtistAlbums: { artistId: string };
  ArtistItems: {
    artistId: string;
    browseId?: string;
    params?: string;
  };
  OnlinePlaylist: { playlistId: string };
  LocalPlaylist: { playlistId: string };
  AutoPlaylist: { playlist: string };
  CachePlaylist: { playlist: string };
  TopPlaylist: { top: string };
  SearchResults: { query: string };
  Browse: { browseId: string };
  YouTubeBrowse: { browseId?: string; params?: string };
  Settings: undefined;
  SettingsCategory: { category: SettingsCategory; highlightKey?: string };
};
```

The malformed current artist-items route should be normalized during migration from:

```text
artist/{artistId}/items?browseId={browseId}?params={params}
```

to a conventional query format:

```text
artist/:artistId/items?browseId=:browseId&params=:params
```

Keep a compatibility parser for existing links if older releases have emitted the malformed form.

### 39.3 Linking support

The linking layer must support:

- YouTube and YouTube Music video, channel, playlist, browse, and search URLs.
- `youtu.be` links.
- Gaan share links.
- Listen Together HTTPS invitations.
- The current `echomusic://listen` custom scheme, or the final branded scheme selected for the React Native app.
- Shared plain text containing a supported URL.
- Voice/media-play-from-search intents on Android.
- Android App Links and iOS Universal Links.

Incoming links must be processed as validated commands:

```text
raw intent/link
  → normalize URL
  → validate scheme/host/path/query
  → resolve content type
  → route to typed screen or Search
```

Invalid links must show a recoverable error or open Search. They must not be interpolated into API URLs without validation.

## 40. Complete feature-to-screen migration matrix

| Product area | React Native screens | Feature folder | Module/services |
| --- | --- | --- | --- |
| Home | Home, Hero, Speed Dial, recommendations | `features/home` | `modules/catalog`, recommendation/canvas services |
| Search | Search input, online results, local results, suggestions | `features/search` | `modules/catalog`, YouTube/search services, history repository |
| Discovery | Charts, Explore, Mood/Genres, New Releases, Browse, YouTube Browse | `features/discovery` | `modules/catalog`, provider services |
| Content | Album, Artist, Artist Songs, Artist Albums, Artist Items, Account content | `features/discovery` / `features/library` | `modules/catalog`, library repositories |
| Library | Songs, Albums, Artists, Playlists, Mix, Local Songs | `features/library` | `modules/library`, `modules/playlists`, local-media native adapter |
| Playlists | Online, Local, Automatic, Cache, Top | `features/playlists` | `modules/playlists`, `modules/downloads`, SQLite |
| Playback | Mini-player, Expanded Player, Queue, Ambient Mode | `features/player` | `modules/playback`, native playback, device/cast adapters |
| Lyrics | Full-screen Lyrics, search, provider priority, translation | `features/lyrics` | `modules/lyrics`, lyric/AI/romanization providers |
| History | History and history actions | `features/history` | `modules/statistics`, SQLite |
| Statistics | Stats and Activity History | `features/statistics` | `modules/statistics`, SQLite aggregation |
| Recognition | Echo Find and Recognition History | `features/recognition` | `modules/recognition`, microphone/recognition native adapter |
| Collaboration | Listen Together room, chat, integration settings | `features/listenTogether` | `modules/collaboration`, WebSocket transport, playback bridge |
| Authentication | Login, Account, Account Settings | `features/account` | `modules/account`, secure auth service, WebView/native auth |
| Imports | Spotify, M3U, CSV, Backup/Restore | `features/imports` | `modules/integrations`, `modules/playlists`, document/storage services |
| Appearance | Appearance, Theme, Liquid Glass, Fonts, Font Browse | `features/settings` | `modules/settings`, theme/font storage, capability flags |
| Player settings | Player and Audio, Equalizer | `features/settings` | `modules/settings`, audio-effects native adapter |
| Content settings | Content, Romanization, Uptime | `features/settings` | `modules/settings`, provider/connectivity services |
| Privacy/storage | Privacy, Storage, Downloads/cache | `features/settings` / `features/downloads` | `modules/settings`, storage/security services |
| Integrations | Discord, Last.fm, ListenBrainz, Spotify, Cast | `features/integrations` | `modules/integrations`, secure account services |
| Maintenance | Updates, Changelog, Commits, Echo Extractor, About, Support | `features/settings` / `screens/system` | Update, diagnostics, release, and project services |

## 41. Accessibility and internationalization

Cross-platform parity is not complete unless the same actions are usable with assistive technologies and translated content.

### Accessibility requirements

- Minimum platform-recommended touch targets for every control.
- `accessibilityRole`, `accessibilityLabel`, `accessibilityHint`, and selected/disabled/busy state on interactive controls.
- Announce song changes, playback state, download progress, recognition results, import completion, and errors.
- Do not convey selection, download, explicit, or playing state only through color.
- Support Dynamic Type on iOS and font scaling on Android without clipping titles or controls.
- Respect reduced motion and system contrast preferences.
- Provide accessible alternatives to swipe-only queue reorder, swipe-to-remove, and lyrics gestures.
- Ensure bottom sheets and dialogs trap focus correctly and close with the platform back action.

### Internationalization requirements

- Keep all user-visible labels in translation resources.
- Support plural forms for songs, artists, albums, playlists, minutes, imports, and download progress.
- Format dates, durations, numbers, and country/language names using the active locale.
- Keep provider content separate from UI translation so metadata is not accidentally translated or escaped incorrectly.
- Support right-to-left layout where the selected language requires it.
- Keep lyric scripts, romanized text, and translated text distinguishable for screen readers.

## 42. Testing strategy for the React Native rebuild

### Unit tests

Test pure modules and use cases for:

- Queue operations, repeat, shuffle, and duplicate prevention.
- Playlist creation, rename, reorder, delete, lock, import, and export.
- Download state transitions and cache-limit policy.
- Lyrics provider priority, timing offset, translation, and romanization.
- Statistics aggregation and period boundaries.
- Deep-link parsing and route parameter validation.
- URL/proxy/provider validation and redaction.
- Settings schema, defaults, dependencies, and capability filtering.

### Repository and integration tests

- SQLite migrations and rollback safety.
- Repository mapping for remote DTOs, local rows, and domain entities.
- Secure-store read/write/delete and logout cleanup.
- Download persistence and resume after app restart.
- Native playback event/command contract.
- Recognition permission and state contract.
- WebSocket reconnect, force-resync, and host/guest command handling.
- Spotify/CSV/M3U import validation and partial failure behavior.

### Component tests

Test:

- Hero loading, paging, action callbacks, reduced motion, and failure isolation.
- Song rows/cards for playing, downloaded, liked, explicit, selected, and disabled states.
- Mini-player and expanded player control accessibility.
- Lyrics active-line rendering, provider fallback, translation, and offset controls.
- Settings Search filtering and `highlightKey` navigation.
- Dialog confirmation, cancel, destructive actions, and keyboard behavior.

### End-to-end tests

At minimum, automate:

1. Launch → Home → search → play a song.
2. Expand the player → seek → open lyrics → open queue.
3. Like → add to playlist → download → find the item offline.
4. Create, edit, reorder, export, and delete a local playlist.
5. Import a CSV playlist with column mapping.
6. Login/logout with a mocked provider callback.
7. Deep-link an album, playlist, YouTube URL, and Listen Together invitation.
8. Request recognition permission and verify no-match/retry/success states with a fake recognition adapter.
9. Verify privacy settings clear history and prevent screenshots/app-switcher exposure where supported.
10. Run the same critical flows on at least one iOS and one Android device.

## 43. Implementation and migration sequence

1. Normalize the route list, domain entities, provider contracts, and capability model.
2. Establish the React Native shell, theme, i18n, navigation, error boundary, and dependency-composition root.
3. Implement secure storage, permissions, logging redaction, deep-link parsing, SQLite migrations, and document access.
4. Implement native playback, media session, background audio, downloads, notification events, and the persistent mini-player.
5. Port shared primitives, media components, menus, dialogs, sheets, loading states, and the responsive navigation shell.
6. Migrate Home, Search, Library, content detail, and playlist flows.
7. Add lyrics, downloads, local media, history, statistics, and offline behavior.
8. Add recognition, Listen Together, account authentication, Spotify import, AI features, and integrations.
9. Add platform extensions: widgets, App Intents/Shortcuts, Cast, equalizer, ringtone/export behavior, update flow, and app privacy controls.
10. Run parity, accessibility, security, performance, offline, deep-link, and native contract tests on iOS and Android.
11. Remove deprecated Android-only assumptions and document every intentional platform difference.

## 44. React Native architecture acceptance criteria

The rebuild should be considered structurally complete when:

- Every screen and feature in Part I has a typed React Native route or an explicit platform-capability explanation.
- Screens do not directly access providers, databases, secure storage, or native modules.
- Every network provider is behind a service/repository interface and maps into domain entities.
- Playback, download, recognition, document, authentication, deep-link, widget, and privacy behavior is exposed through typed native adapters.
- Secrets never enter Redux, ordinary preferences, logs, crash reports, screenshots, or unencrypted backups.
- Home sections, including the Hero section, are independently loadable and accessible.
- The component library covers media, player, lyrics, navigation, menus, dialogs, sheets, settings, loading, error, and empty states.
- Offline downloads and cache cleanup are separate, durable, testable workflows.
- iOS/Android capability flags control unsupported features without crashing or presenting non-working controls.
- Typed route validation handles both current links and compatibility with older route formats.
- Unit, component, repository, native bridge, security, and end-to-end test coverage exists for the critical workflows.
