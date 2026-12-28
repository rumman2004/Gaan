package iad1tya.echo.music.spotify

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import dagger.hilt.android.qualifiers.ApplicationContext
import iad1tya.echo.music.R
import iad1tya.echo.music.constants.SpotifyAccessTokenExpiresAtKey
import iad1tya.echo.music.constants.SpotifyAccessTokenKey
import iad1tya.echo.music.constants.SpotifyAccountAvatarUrlKey
import iad1tya.echo.music.constants.SpotifyAccountNameKey
import iad1tya.echo.music.constants.SpotifyMatchCacheJsonKey
import iad1tya.echo.music.constants.SpotifyPlaylistsCacheJsonKey
import iad1tya.echo.music.constants.SpotifySpDcKey
import iad1tya.echo.music.constants.SpotifySpKeyKey
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.db.entities.PlaylistEntity
import iad1tya.echo.music.db.entities.PlaylistSongMap
import iad1tya.echo.music.models.MediaMetadata
import iad1tya.echo.music.models.toMediaMetadata
import iad1tya.echo.music.spotify.models.SpotifyPlaylist
import iad1tya.echo.music.spotify.models.SpotifyTrack
import iad1tya.echo.music.utils.clearWebAuthSession
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.reportException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class LiveSpotifyPlaylistSummary(
    val id: String,
    val name: String,
    val owner: String = "",
    val thumbnailUrl: String? = null,
    val trackCount: Int? = null,
    val isLikedSongs: Boolean = false,
)

@Serializable
data class CachedTrackMatchEntry(
    val matchedId: String? = null,
    val title: String = "",
    val artists: List<String> = emptyList(),
    val duration: Int = 0,
    val thumbnailUrl: String? = null,
    val albumTitle: String? = null,
    val explicit: Boolean = false,
    val cachedAt: Long = 0L,
) {
    fun toMediaMetadata(): MediaMetadata? {
        val id = matchedId ?: return null
        return MediaMetadata(
            id = id,
            title = title,
            artists = artists.map { MediaMetadata.Artist(id = null, name = it) },
            duration = duration,
            thumbnailUrl = thumbnailUrl,
            album = albumTitle?.let { MediaMetadata.Album(id = "sp_$id", title = it) },
            explicit = explicit,
        )
    }
}

data class LiveSpotifySession(
    val isConnected: Boolean = false,
    val accountName: String = "",
    val accountAvatarUrl: String? = null,
    val problem: String? = null,
)

data class LiveSpotifyPlaylistPayload(
    val id: String,
    val title: String,
    val subtitle: String,
    val thumbnailUrl: String?,
    val tracks: List<SpotifyTrack>,
)

@Singleton
class LiveSpotifyRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val authMutex = Mutex()
    private val cacheMutex = Mutex()
    private val matchCache = ConcurrentHashMap<String, CachedTrackMatchEntry>()
    private val inflightTrackMatches = ConcurrentHashMap<String, kotlinx.coroutines.Deferred<MediaMetadata?>>()
    private val playlistCache = ConcurrentHashMap<String, Pair<Long, LiveSpotifyPlaylistPayload>>()
    @Volatile
    private var lastCachePersistMs = 0L
    private var cacheLoaded = false

    private val _session = MutableStateFlow(LiveSpotifySession())
    val session: StateFlow<LiveSpotifySession> = _session.asStateFlow()

    private val _playlists = MutableStateFlow<List<LiveSpotifyPlaylistSummary>>(emptyList())
    val playlists: StateFlow<List<LiveSpotifyPlaylistSummary>> = _playlists.asStateFlow()

    suspend fun restoreSession(): LiveSpotifySession = withContext(Dispatchers.IO) {
        loadCachedPlaylists()
        val prefs = context.dataStore.data.first()
        val spDc = prefs[SpotifySpDcKey].orEmpty()
        if (spDc.isBlank()) {
            val disconnected = LiveSpotifySession(isConnected = false)
            _session.value = disconnected
            _playlists.value = emptyList()
            return@withContext disconnected
        }

        val token = prefs[SpotifyAccessTokenKey].orEmpty()
        val expiresAt = prefs[SpotifyAccessTokenExpiresAtKey] ?: 0L
        val name = prefs[SpotifyAccountNameKey].orEmpty()
        val avatar = prefs[SpotifyAccountAvatarUrlKey]

        if (token.isNotBlank() && expiresAt > System.currentTimeMillis() + TOKEN_EXPIRY_GRACE_MS) {
            Spotify.accessToken = token
            val ok = LiveSpotifySession(isConnected = true, accountName = name, accountAvatarUrl = avatar)
            _session.value = ok
            return@withContext ok
        }

        return@withContext refreshToken(spDc, prefs[SpotifySpKeyKey].orEmpty()).fold(
            onSuccess = {
                val updated = context.dataStore.data.first()
                LiveSpotifySession(
                    isConnected = true,
                    accountName = updated[SpotifyAccountNameKey].orEmpty(),
                    accountAvatarUrl = updated[SpotifyAccountAvatarUrlKey],
                ).also { _session.value = it }
            },
            onFailure = { err ->
                val isSessionErr = (err as? Spotify.SpotifyException)?.statusCode == 401
                LiveSpotifySession(
                    isConnected = true,
                    accountName = name,
                    accountAvatarUrl = avatar,
                    problem = if (isSessionErr) "Spotify session expired. Reconnect Spotify." else null,
                ).also { _session.value = it }
            },
        )
    }

    suspend fun connectWithCookies(spDc: String, spKey: String): Result<LiveSpotifySession> =
        withContext(Dispatchers.IO) {
            runCatching {
                context.dataStore.edit { prefs ->
                    prefs[SpotifySpDcKey] = spDc
                    if (spKey.isNotBlank()) prefs[SpotifySpKeyKey] = spKey else prefs.remove(SpotifySpKeyKey)
                }
                refreshToken(spDc, spKey).getOrThrow()
                val prefs = context.dataStore.data.first()
                val connected = LiveSpotifySession(
                    isConnected = true,
                    accountName = prefs[SpotifyAccountNameKey].orEmpty(),
                    accountAvatarUrl = prefs[SpotifyAccountAvatarUrlKey],
                )
                _session.value = connected
                connected
            }
        }

    suspend fun disconnect() {
        withContext(Dispatchers.IO) {
            context.dataStore.edit { prefs ->
                prefs.remove(SpotifySpDcKey)
                prefs.remove(SpotifySpKeyKey)
                prefs.remove(SpotifyAccessTokenKey)
                prefs.remove(SpotifyAccessTokenExpiresAtKey)
                prefs.remove(SpotifyAccountNameKey)
                prefs.remove(SpotifyAccountAvatarUrlKey)
                prefs.remove(SpotifyPlaylistsCacheJsonKey)
            }
            Spotify.accessToken = null
            _session.value = LiveSpotifySession(isConnected = false)
            _playlists.value = emptyList()
            playlistCache.clear()
            runCatching { clearWebAuthSession(context) }.onFailure(::reportException)
        }
    }

    suspend fun loadUserPlaylists(forceRefresh: Boolean = false): Result<List<LiveSpotifyPlaylistSummary>> =
        withContext(Dispatchers.IO) {
            loadCachedPlaylists()
            if (!forceRefresh && _playlists.value.isNotEmpty()) {
                return@withContext Result.success(_playlists.value)
            }
            runCatching {
                ensureAuthenticated()
                refreshProfile()

                val likedTotal = runCatching {
                    callWithRetry { Spotify.likedSongs(limit = 1, offset = 0).getOrThrow() }.total
                }.getOrNull()

                val fetched = ArrayList<SpotifyPlaylist>()
                var offset = 0
                val limit = 50
                while (offset < MAX_PLAYLISTS) {
                    val page = callWithRetry { Spotify.myPlaylists(limit = limit, offset = offset).getOrThrow() }
                    if (page.items.isEmpty()) break
                    fetched += page.items
                    offset += page.items.size
                    if (offset >= page.total || page.items.size < limit) break
                }

                val summaries = buildList {
                    add(
                        LiveSpotifyPlaylistSummary(
                            id = LIKED_ID,
                            name = context.getString(R.string.spotify_liked_songs),
                            owner = _session.value.accountName,
                            trackCount = likedTotal,
                            isLikedSongs = true,
                        )
                    )
                    fetched.forEach { pl ->
                        if (pl.id.isNotBlank()) {
                            add(
                                LiveSpotifyPlaylistSummary(
                                    id = pl.id,
                                    name = pl.name,
                                    owner = pl.owner?.displayName.orEmpty(),
                                    thumbnailUrl = SpotifyMapper.getPlaylistThumbnail(pl),
                                    trackCount = pl.tracks?.total,
                                    isLikedSongs = false,
                                )
                            )
                        }
                    }
                }

                _playlists.value = summaries
                saveCachedPlaylists(summaries)
                summaries
            }.recoverCatching { err ->
                if (_playlists.value.isNotEmpty()) _playlists.value else throw err
            }
        }

    suspend fun resolvePlaylistInput(input: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = input.trim()
                if (trimmed == LIKED_ID) return@runCatching LIKED_ID
                SpotifyAuth.extractPlaylistId(trimmed)?.let { return@runCatching it }
                if (trimmed.startsWith("https://spotify.link/")) {
                    SpotifyAuth.resolveShortPlaylistLink(trimmed)?.let { return@runCatching it }
                }
                throw IllegalArgumentException(context.getString(R.string.spotify_invalid_playlist_link))
            }
        }

    suspend fun loadPlaylistTracks(
        idOrUrl: String,
        forceRefresh: Boolean = false,
    ): Result<LiveSpotifyPlaylistPayload> =
        withContext(Dispatchers.IO) {
            runCatching {
                val playlistId = if (idOrUrl == LIKED_ID) {
                    LIKED_ID
                } else {
                    SpotifyAuth.extractPlaylistId(idOrUrl)
                        ?: if (idOrUrl.startsWith("https://spotify.link/")) {
                            SpotifyAuth.resolveShortPlaylistLink(idOrUrl)
                        } else {
                            idOrUrl
                        }
                        ?: throw IllegalArgumentException("Invalid Spotify playlist ID")
                }

                if (!forceRefresh) {
                    val cached = playlistCache[playlistId]
                    if (cached != null && System.currentTimeMillis() - cached.first < PLAYLIST_CACHE_TTL_MS) {
                        return@runCatching cached.second
                    }
                }

                if (playlistId == LIKED_ID) {
                    ensureAuthenticated()
                    val tracks = fetchAllLikedTracks()
                    val payload = LiveSpotifyPlaylistPayload(
                        id = LIKED_ID,
                        title = context.getString(R.string.spotify_liked_songs),
                        subtitle = _session.value.accountName.ifBlank { "Liked on Spotify" },
                        thumbnailUrl = tracks.firstOrNull()?.let { SpotifyMapper.getTrackThumbnail(it) },
                        tracks = tracks,
                    )
                    playlistCache[playlistId] = System.currentTimeMillis() to payload
                    return@runCatching payload
                }

                val hasSession = context.dataStore.data.first()[SpotifySpDcKey].orEmpty().isNotBlank()
                if (hasSession) {
                    val authedAttempt = runCatching {
                        ensureAuthenticated()
                        val meta = callWithRetry { Spotify.playlist(playlistId).getOrThrow() }
                        val tracks = fetchAllPlaylistTracks(playlistId)
                        LiveSpotifyPlaylistPayload(
                            id = playlistId,
                            title = meta.name.ifBlank { "Spotify playlist" },
                            subtitle = meta.owner?.displayName.orEmpty().ifBlank { "Spotify playlist" },
                            thumbnailUrl = SpotifyMapper.getPlaylistThumbnail(meta)
                                ?: tracks.firstOrNull()?.let { SpotifyMapper.getTrackThumbnail(it) },
                            tracks = tracks,
                        )
                    }
                    if (authedAttempt.isSuccess) {
                        val payload = authedAttempt.getOrThrow()
                        playlistCache[playlistId] = System.currentTimeMillis() to payload
                        return@runCatching payload
                    }
                }

                // Public embed fallback (works without Spotify login too!)
                val embed = SpotifyAuth.fetchPublicEmbedPlaylist(playlistId).getOrThrow()
                var tracks = embed.tracks
                if (!embed.embedAccessToken.isNullOrBlank()) {
                    val previousToken = Spotify.accessToken
                    try {
                        Spotify.accessToken = embed.embedAccessToken
                        val full = fetchAllPlaylistTracks(playlistId)
                        if (full.isNotEmpty()) tracks = full
                    } catch (_: Throwable) {
                        // Keep embed tracks
                    } finally {
                        Spotify.accessToken = previousToken
                    }
                }
                LiveSpotifyPlaylistPayload(
                    id = playlistId,
                    title = embed.playlist.name,
                    subtitle = embed.playlist.owner?.displayName.orEmpty().ifBlank { "Spotify playlist" },
                    thumbnailUrl = SpotifyMapper.getPlaylistThumbnail(embed.playlist)
                        ?: tracks.firstOrNull()?.let { SpotifyMapper.getTrackThumbnail(it) },
                    tracks = tracks,
                )
            }
        }

    suspend fun getCachedMatch(track: SpotifyTrack): MediaMetadata? {
        ensureMatchCacheLoaded()
        val key = matchCacheKey(track)
        val entry = matchCache[key] ?: return null
        val ttl = if (entry.matchedId != null) FOUND_TTL_MS else MISSED_TTL_MS
        if (System.currentTimeMillis() - entry.cachedAt >= ttl) return null
        return entry.toMediaMetadata()
    }

    suspend fun matchTrack(
        track: SpotifyTrack,
        forceRefresh: Boolean = false,
        persistImmediately: Boolean = true,
    ): MediaMetadata? = matchTrackInternal(
        track = track,
        forceRefresh = forceRefresh,
        persistImmediately = persistImmediately,
    ).metadata

    private suspend fun matchTrackInternal(
        track: SpotifyTrack,
        forceRefresh: Boolean = false,
        persistImmediately: Boolean = true,
    ): MatchSearchOutcome = withContext(Dispatchers.IO) {
        ensureMatchCacheLoaded()
        val key = matchCacheKey(track)
        if (forceRefresh) {
            val existing = matchCache[key]
            if (existing != null && existing.matchedId == null) {
                matchCache.remove(key)
            }
        } else {
            val cached = matchCache[key]
            if (cached != null) {
                val ttl = if (cached.matchedId != null) FOUND_TTL_MS else MISSED_TTL_MS
                if (System.currentTimeMillis() - cached.cachedAt < ttl) {
                    return@withContext MatchSearchOutcome(cached.toMediaMetadata(), hadNetworkError = false)
                }
            }
        }

        val existingJob = if (forceRefresh) null else inflightTrackMatches[key]
        if (existingJob != null) {
            val meta = existingJob.await()
            return@withContext MatchSearchOutcome(meta, hadNetworkError = false)
        }

        val outcomeRef = arrayOfNulls<MatchSearchOutcome>(1)
        val deferred = async {
            val outcome = searchAndScoreTrack(track)
            outcomeRef[0] = outcome
            val found = outcome.metadata
            if (found != null) {
                matchCache[key] = CachedTrackMatchEntry(
                    matchedId = found.id,
                    title = found.title,
                    artists = found.artists.map { it.name },
                    duration = found.duration,
                    thumbnailUrl = found.thumbnailUrl,
                    albumTitle = found.album?.title,
                    explicit = found.explicit,
                    cachedAt = System.currentTimeMillis(),
                )
                persistMatchCache(force = persistImmediately)
            } else if (!outcome.hadNetworkError) {
                // Only cache negative miss when search cleanly returned 200 OK with no usable candidate;
                // never poison cache on 403 rate limits or transient network errors.
                matchCache[key] = CachedTrackMatchEntry(
                    matchedId = null,
                    cachedAt = System.currentTimeMillis(),
                )
                persistMatchCache(force = persistImmediately)
            }
            found
        }
        inflightTrackMatches[key] = deferred
        try {
            val meta = deferred.await()
            outcomeRef[0] ?: MatchSearchOutcome(meta, hadNetworkError = false)
        } finally {
            inflightTrackMatches.remove(key, deferred)
        }
    }

    suspend fun matchTracksConcurrently(
        tracks: List<SpotifyTrack>,
        forceRefresh: Boolean = false,
        onTrackResolved: (index: Int, metadata: MediaMetadata?) -> Unit,
    ) = coroutineScope {
        val semaphore = Semaphore(MAX_CONCURRENT_MATCHES)
        val consecutiveRateLimits = AtomicInteger(0)
        val abortedByRateLimit = AtomicBoolean(false)
        try {
            tracks.mapIndexed { index, track ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        if (abortedByRateLimit.get()) {
                            onTrackResolved(index, null)
                            return@withPermit
                        }
                        val cached = if (forceRefresh) null else getCachedMatch(track)
                        if (cached != null) {
                            consecutiveRateLimits.set(0)
                            onTrackResolved(index, cached)
                            return@withPermit
                        }

                        val result = try {
                            matchTrackInternal(track, forceRefresh = forceRefresh, persistImmediately = false)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Throwable) {
                            MatchSearchOutcome(metadata = null, hadNetworkError = true)
                        }

                        if (result.rateLimited) {
                            val streak = consecutiveRateLimits.incrementAndGet()
                            if (streak >= RATE_LIMIT_ABORT_STREAK) {
                                abortedByRateLimit.set(true)
                            } else {
                                delay(RATE_LIMIT_BACKOFF_MS)
                            }
                        } else {
                            consecutiveRateLimits.set(0)
                        }

                        onTrackResolved(index, result.metadata)
                        // Gentle spacing avoids triggering YouTube Music 403 automated-query blocks
                        delay(MATCH_PACE_DELAY_MS)
                    }
                }
            }.awaitAll()
        } finally {
            persistMatchCache(force = true)
        }
    }

    suspend fun savePlaylistToLocalLibrary(
        title: String,
        thumbnailUrl: String?,
        tracks: List<MediaMetadata>,
    ): String = withContext(Dispatchers.IO) {
        val now = LocalDateTime.now()
        val entity = PlaylistEntity(
            name = title.ifBlank { "Spotify Playlist" },
            bookmarkedAt = now,
            lastUpdateTime = now,
            thumbnailUrl = thumbnailUrl,
            isEditable = true,
        )
        database.withTransaction {
            insert(entity)
            tracks.forEachIndexed { index, meta ->
                insert(meta)
                insert(
                    PlaylistSongMap(
                        playlistId = entity.id,
                        songId = meta.id,
                        position = index,
                        setVideoId = meta.setVideoId,
                    )
                )
            }
        }
        entity.id
    }

    private data class MatchSearchOutcome(
        val metadata: MediaMetadata? = null,
        val hadNetworkError: Boolean = false,
        val rateLimited: Boolean = false,
    )

    private fun isRateLimitError(err: Throwable?): Boolean {
        val msg = err?.message.orEmpty()
        return msg.contains("403") || msg.contains("429") || msg.contains("automated queries", ignoreCase = true)
    }

    private suspend fun searchAndScoreTrack(track: SpotifyTrack): MatchSearchOutcome {
        val queries = SpotifyMapper.buildSearchQueries(track).take(2)
        val spotifyArtist = track.artists.joinToString(" ") { it.name }
        var bestCandidate: SongItem? = null
        var bestScore = -1.0
        var hadNetworkError = false

        fun considerCandidates(candidates: List<SongItem>) {
            for (candidate in candidates.distinctBy { it.id }) {
                val score = SpotifyMapper.matchScore(
                    spotifyTitle = track.name,
                    spotifyArtist = spotifyArtist,
                    spotifyDurationMs = track.durationMs,
                    candidateTitle = candidate.title,
                    candidateArtist = candidate.artists.joinToString(" ") { it.name },
                    candidateDurationSec = candidate.duration,
                )
                if (score > bestScore) {
                    bestScore = score
                    bestCandidate = candidate
                }
            }
        }

        for (query in queries) {
            val res = YouTube.search(
                query = query,
                filter = YouTube.SearchFilter.FILTER_SONG,
            )
            if (res.isFailure) {
                hadNetworkError = true
                if (isRateLimitError(res.exceptionOrNull())) {
                    return MatchSearchOutcome(metadata = null, hadNetworkError = true, rateLimited = true)
                }
                continue
            }
            val songs = res.getOrNull()?.items?.filterIsInstance<SongItem>().orEmpty()
            if (songs.isNotEmpty()) {
                considerCandidates(songs)
                val strong = bestCandidate
                if (bestScore >= STRONG_MATCH_THRESHOLD && strong != null) {
                    return MatchSearchOutcome(strong.toMediaMetadata(), hadNetworkError = false)
                }
            }
        }

        // Single FILTER_VIDEO fallback only if FILTER_SONG returned 0 usable candidates (and not rate-limited)
        val primaryQuery = queries.firstOrNull().orEmpty()
        if (bestCandidate == null && primaryQuery.isNotBlank()) {
            val videoRes = YouTube.search(
                query = primaryQuery,
                filter = YouTube.SearchFilter.FILTER_VIDEO,
            )
            if (videoRes.isFailure) {
                hadNetworkError = true
                if (isRateLimitError(videoRes.exceptionOrNull())) {
                    return MatchSearchOutcome(metadata = null, hadNetworkError = true, rateLimited = true)
                }
            } else {
                val videoSongs = videoRes.getOrNull()?.items?.filterIsInstance<SongItem>().orEmpty()
                if (videoSongs.isNotEmpty()) considerCandidates(videoSongs)
            }
        }

        val finalCandidate = bestCandidate
        return if (finalCandidate != null) {
            MatchSearchOutcome(finalCandidate.toMediaMetadata(), hadNetworkError = false)
        } else {
            MatchSearchOutcome(metadata = null, hadNetworkError = hadNetworkError)
        }
    }

    private suspend fun fetchAllLikedTracks(): List<SpotifyTrack> {
        val out = ArrayList<SpotifyTrack>()
        var offset = 0
        val limit = 100
        while (offset < MAX_SONGS) {
            val page = callWithRetry { Spotify.likedSongs(limit = limit, offset = offset).getOrThrow() }
            if (page.items.isEmpty()) break
            out += page.items.map { it.track }.filter { it.name.isNotBlank() }
            offset += page.items.size
            if (offset >= page.total || page.items.size < limit) break
        }
        return out
    }

    private suspend fun fetchAllPlaylistTracks(playlistId: String): List<SpotifyTrack> {
        val out = ArrayList<SpotifyTrack>()
        var offset = 0
        val limit = 100
        while (offset < MAX_SONGS) {
            val page = callWithRetry {
                Spotify.playlistTracks(playlistId = playlistId, limit = limit, offset = offset).getOrThrow()
            }
            if (page.items.isEmpty()) break
            out += page.items.mapNotNull { it.track }.filter { it.name.isNotBlank() }
            offset += page.items.size
            if (offset >= page.total || page.items.size < limit) break
        }
        return out
    }

    private suspend fun ensureAuthenticated() = authMutex.withLock {
        val prefs = context.dataStore.data.first()
        val token = prefs[SpotifyAccessTokenKey].orEmpty()
        val expiresAt = prefs[SpotifyAccessTokenExpiresAtKey] ?: 0L
        if (token.isNotBlank() && expiresAt > System.currentTimeMillis() + TOKEN_EXPIRY_GRACE_MS) {
            Spotify.accessToken = token
            return@withLock
        }
        val spDc = prefs[SpotifySpDcKey].orEmpty()
        if (spDc.isBlank()) throw IllegalStateException(context.getString(R.string.spotify_not_connected))
        refreshToken(spDc, prefs[SpotifySpKeyKey].orEmpty()).getOrThrow()
    }

    private suspend fun refreshToken(spDc: String, spKey: String): Result<Unit> =
        SpotifyAuth.fetchAccessToken(spDc = spDc, spKey = spKey)
            .mapCatching { token ->
                Spotify.accessToken = token.accessToken
                context.dataStore.edit { prefs ->
                    prefs[SpotifyAccessTokenKey] = token.accessToken
                    prefs[SpotifyAccessTokenExpiresAtKey] = token.accessTokenExpirationTimestampMs
                }
                refreshProfile()
            }

    private suspend fun refreshProfile() {
        Spotify.me().onSuccess { user ->
            val name = user.displayName.orEmpty()
            val avatar = user.images.firstOrNull()?.url
            context.dataStore.edit { prefs ->
                prefs[SpotifyAccountNameKey] = name
                if (avatar != null) prefs[SpotifyAccountAvatarUrlKey] = avatar
                else prefs.remove(SpotifyAccountAvatarUrlKey)
            }
            _session.value = _session.value.copy(
                isConnected = true,
                accountName = name,
                accountAvatarUrl = avatar,
                problem = null,
            )
        }
    }

    private suspend fun <T> callWithRetry(block: suspend () -> T): T =
        runCatching { block() }.getOrElse { err ->
            if ((err as? Spotify.SpotifyException)?.statusCode != 401) throw err
            val prefs = context.dataStore.data.first()
            val spDc = prefs[SpotifySpDcKey].orEmpty()
            if (spDc.isBlank()) throw err
            refreshToken(spDc, prefs[SpotifySpKeyKey].orEmpty()).getOrThrow()
            block()
        }

    private suspend fun ensureMatchCacheLoaded() {
        if (cacheLoaded) return
        cacheMutex.withLock {
            if (cacheLoaded) return@withLock
            val raw = context.dataStore.data.first()[SpotifyMatchCacheJsonKey].orEmpty()
            if (raw.isNotBlank()) {
                runCatching {
                    val map = json.decodeFromString<Map<String, CachedTrackMatchEntry>>(raw)
                    matchCache.putAll(map)
                }
            }
            cacheLoaded = true
        }
    }

    private suspend fun persistMatchCache(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastCachePersistMs < CACHE_PERSIST_DEBOUNCE_MS) return
        cacheMutex.withLock {
            val lockedNow = System.currentTimeMillis()
            if (!force && lockedNow - lastCachePersistMs < CACHE_PERSIST_DEBOUNCE_MS) return
            lastCachePersistMs = lockedNow
            if (matchCache.size > MAX_CACHED_MATCHES) {
                val oldestKeys = matchCache.entries
                    .sortedBy { it.value.cachedAt }
                    .take(matchCache.size - MAX_CACHED_MATCHES)
                    .map { it.key }
                oldestKeys.forEach { matchCache.remove(it) }
            }
            runCatching {
                val encoded = json.encodeToString(matchCache.toMap())
                context.dataStore.edit { it[SpotifyMatchCacheJsonKey] = encoded }
            }
        }
    }

    private suspend fun loadCachedPlaylists() {
        if (_playlists.value.isNotEmpty()) return
        val raw = context.dataStore.data.first()[SpotifyPlaylistsCacheJsonKey].orEmpty()
        if (raw.isNotBlank()) {
            runCatching {
                _playlists.value = json.decodeFromString<List<LiveSpotifyPlaylistSummary>>(raw)
            }
        }
    }

    private suspend fun saveCachedPlaylists(list: List<LiveSpotifyPlaylistSummary>) {
        runCatching {
            context.dataStore.edit { it[SpotifyPlaylistsCacheJsonKey] = json.encodeToString(list) }
        }
    }

    private fun matchCacheKey(track: SpotifyTrack): String {
        val id = track.id.takeIf { it.isNotBlank() }
        return if (id != null) {
            "sp:$id"
        } else {
            "t:${track.name}|${track.artists.joinToString(",") { it.name }}|${track.durationMs}".lowercase()
        }
    }

    companion object {
        const val LIKED_ID = "liked"
        private const val MAX_CONCURRENT_MATCHES = 2
        private const val MATCH_PACE_DELAY_MS = 220L
        private const val RATE_LIMIT_BACKOFF_MS = 2_000L
        private const val RATE_LIMIT_ABORT_STREAK = 3
        private const val STRONG_MATCH_THRESHOLD = 0.58
        private const val CACHE_PERSIST_DEBOUNCE_MS = 2_500L
        private const val PLAYLIST_CACHE_TTL_MS = 5L * 60_000L
        private const val MAX_PLAYLISTS = 500
        private const val MAX_SONGS = 2000
        private const val TOKEN_EXPIRY_GRACE_MS = 60_000L
        private const val FOUND_TTL_MS = 30L * 86_400_000L
        private const val MISSED_TTL_MS = 2L * 3_600_000L
        private const val MAX_CACHED_MATCHES = 5000
    }
}
