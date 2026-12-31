package iad1tya.echo.music.supabase

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.room.InvalidationTracker
import dagger.hilt.android.qualifiers.ApplicationContext
import iad1tya.echo.music.constants.SongSortDescendingKey
import iad1tya.echo.music.constants.SortOrderArrowFixedV1Key
import iad1tya.echo.music.constants.SupabaseCachedArtistMetaJsonKey
import iad1tya.echo.music.constants.SupabaseCachedReplayBucketsJsonKey
import iad1tya.echo.music.constants.SupabaseLastSyncAtKey
import iad1tya.echo.music.constants.SupabaseSyncMetaJsonKey
import iad1tya.echo.music.db.InternalDatabase
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.db.entities.Event
import iad1tya.echo.music.db.entities.PlaylistEntity
import iad1tya.echo.music.db.entities.PlaylistSongMap
import iad1tya.echo.music.db.entities.Song
import iad1tya.echo.music.models.MediaMetadata
import iad1tya.echo.music.utils.dataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import timber.log.Timber
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@OptIn(FlowPreview::class)
@Singleton
class SupabaseSyncRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
    private val internalDatabase: InternalDatabase,
    private val authManager: SupabaseAuthManager,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val syncMutex = Mutex()
    private val applyingRemote = AtomicBoolean(false)
    @Volatile
    private var lastRemoteApplyEndMs = 0L
    @Volatile
    private var localDirty = false
    @Volatile
    private var isForeground = false
    @Volatile
    private var lastPollAttemptMs = 0L
    @Volatile
    private var lastRemoteLibraryUpdatedAt: String? = null
    @Volatile
    private var lastRemoteReplayUpdatedAt: String? = null
    @Volatile
    private var lastRemoteArtistMetaUpdatedAt: String? = null
    @Volatile
    private var artistMetaDirty = false

    private val pendingLocalArtistMeta = java.util.concurrent.ConcurrentHashMap<String, CloudArtistMetaRecord>()

    private var observerStarted = false
    private var observerJob: Job? = null
    private var realtimeJob: Job? = null
    private var livePollJob: Job? = null

    private val localMutationSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    private val remoteChangeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    private val realtimeClient = SupabaseRealtimeClient(authManager) {
        remoteChangeSignal.tryEmit(Unit)
    }

    private val _syncStatus = MutableStateFlow(CloudSyncStatus())
    val syncStatus: StateFlow<CloudSyncStatus> = _syncStatus.asStateFlow()

    private val _cloudHistory = MutableStateFlow<List<SyncedTrackRecord>>(emptyList())
    val cloudHistory: StateFlow<List<SyncedTrackRecord>> = _cloudHistory.asStateFlow()

    private val _cloudLiked = MutableStateFlow<List<SyncedTrackRecord>>(emptyList())
    val cloudLiked: StateFlow<List<SyncedTrackRecord>> = _cloudLiked.asStateFlow()

    private val _cloudReplayTracks = MutableStateFlow<List<ReplayTrackRecord>>(emptyList())
    val cloudReplayTracks: StateFlow<List<ReplayTrackRecord>> = _cloudReplayTracks.asStateFlow()

    private val _cloudReplayBuckets = MutableStateFlow<List<ReplayBucket>>(emptyList())
    val cloudReplayBuckets: StateFlow<List<ReplayBucket>> = _cloudReplayBuckets.asStateFlow()

    private val _syncedReplayDays = MutableStateFlow<Map<String, Long>>(emptyMap())
    val syncedReplayDays: StateFlow<Map<String, Long>> = _syncedReplayDays.asStateFlow()

    private val _syncedReplayHours = MutableStateFlow<Map<String, Long>>(emptyMap())
    val syncedReplayHours: StateFlow<Map<String, Long>> = _syncedReplayHours.asStateFlow()

    private val _cloudImportedEventKeys = MutableStateFlow<Set<String>>(emptySet())
    val cloudImportedEventKeys: StateFlow<Set<String>> = _cloudImportedEventKeys.asStateFlow()

    private val _cloudArtistMeta = MutableStateFlow<Map<String, CloudArtistMetaRecord>>(emptyMap())
    val cloudArtistMeta: StateFlow<Map<String, CloudArtistMetaRecord>> = _cloudArtistMeta.asStateFlow()

    fun cacheCloudArtistMeta(
        rawName: String,
        id: String?,
        displayName: String?,
        thumb: String?,
    ) {
        val key = cleanMetaKey(rawName)
        val cleanId = id?.trim()?.takeIf { it.isNotBlank() } ?: return
        val cleanThumb = thumb?.trim()?.let(::sanitizeHttpsUrl)?.takeIf { it.isNotBlank() }
        val rec = CloudArtistMetaRecord(
            id = cleanId,
            name = displayName?.trim()?.takeIf { it.isNotBlank() },
            thumb = cleanThumb,
            resolvedAt = System.currentTimeMillis(),
        )
        pendingLocalArtistMeta[key] = rec
        val mergedMap = LinkedHashMap(_cloudArtistMeta.value)
        mergedMap[key] = rec
        _cloudArtistMeta.value = mergedMap
        artistMetaDirty = true
        if (authManager.session.value.isSignedInAccount) {
            localMutationSignal.tryEmit(Unit)
        }
    }

    fun startAutoSync() {
        if (observerStarted) return
        observerStarted = true

        // React to ANY Room change across song (likes), playlist, playlist_song_map (tracks inside playlists), and event (history)
        internalDatabase.invalidationTracker.addObserver(
            object : InvalidationTracker.Observer(arrayOf("song", "playlist", "playlist_song_map", "event")) {
                override fun onInvalidated(tables: Set<String>) {
                    if (applyingRemote.get()) return
                    if (System.currentTimeMillis() - lastRemoteApplyEndMs < ECHO_GUARD_MS) return
                    if (!authManager.session.value.isSignedInAccount) return
                    localDirty = true
                    localMutationSignal.tryEmit(Unit)
                }
            }
        )

        scope.launch {
            val prefs = context.dataStore.data.first()
            if (prefs[SortOrderArrowFixedV1Key] != true) {
                context.dataStore.edit {
                    it[SongSortDescendingKey] = true
                    it[SortOrderArrowFixedV1Key] = true
                }
            }
            val lastAt = prefs[SupabaseLastSyncAtKey] ?: 0L
            _syncStatus.value = _syncStatus.value.copy(lastSyncAt = lastAt)

            val session = authManager.restoreSession()
            if (session.isSignedInAccount) {
                session.userId?.let { uid ->
                    hydrateCachedReplayForUser(uid)
                    if (isForeground) realtimeClient.start(uid)
                }
                syncNow(isNewAccount = false, force = true)
            } else {
                clearSessionCache()
            }
        }

        observerJob?.cancel()
        observerJob = scope.launch {
            localMutationSignal
                .debounce(PUSH_DEBOUNCE_MS)
                .collectLatest {
                    if (!authManager.session.value.isSignedInAccount) return@collectLatest
                    syncNow(isNewAccount = false, force = true)
                }
        }

        realtimeJob?.cancel()
        realtimeJob = scope.launch {
            remoteChangeSignal
                .debounce(250L)
                .collectLatest {
                    if (!authManager.session.value.isSignedInAccount) return@collectLatest
                    syncNow(isNewAccount = false, force = true)
                }
        }
    }

    fun setAppForeground(foreground: Boolean) {
        isForeground = foreground
        if (!observerStarted) startAutoSync()
        if (foreground) {
            val session = authManager.session.value
            if (session.isSignedInAccount && !session.userId.isNullOrBlank()) {
                realtimeClient.start(session.userId)
            }
            scope.launch {
                if (authManager.session.value.isSignedInAccount) {
                    val now = System.currentTimeMillis()
                    if (now - lastPollAttemptMs >= RESUME_SYNC_MIN_GAP_MS) {
                        lastPollAttemptMs = now
                        syncNow(isNewAccount = false, force = false)
                    }
                }
            }
            startForegroundPolling()
        } else {
            realtimeClient.stop()
            livePollJob?.cancel()
            livePollJob = null
        }
    }

    private fun startForegroundPolling() {
        livePollJob?.cancel()
        livePollJob = scope.launch {
            while (isActive && isForeground) {
                delay(LIVE_SYNC_POLL_MS)
                if (!isForeground) break
                val session = authManager.session.value
                val userId = session.userId
                if (session.isSignedInAccount && !userId.isNullOrBlank()) {
                    lastPollAttemptMs = System.currentTimeMillis()
                    // Lightweight metadata check (~150 bytes) — only pull full rows when timestamps differ or local is dirty
                    val meta = runCatching { authManager.getUserDataMeta(userId) }.getOrNull()
                    if (meta != null && !localDirty && !artistMetaDirty && lastRemoteLibraryUpdatedAt != null) {
                        val libUpdated = meta[STORE_LIBRARY]
                        val replayUpdated = meta[STORE_LISTENING_HISTORY]
                        val artistMetaUpdated = meta[STORE_ARTIST_META]
                        if (timestampsMatch(libUpdated, lastRemoteLibraryUpdatedAt) &&
                            timestampsMatch(replayUpdated, lastRemoteReplayUpdatedAt) &&
                            timestampsMatch(artistMetaUpdated, lastRemoteArtistMetaUpdatedAt)
                        ) {
                            continue
                        }
                    }
                    syncNow(isNewAccount = false, force = false)
                }
            }
        }
    }

    suspend fun onSignedIn(session: GaanSessionInfo) {
        if (!session.isSignedInAccount) return
        lastRemoteLibraryUpdatedAt = null
        lastRemoteReplayUpdatedAt = null
        lastRemoteArtistMetaUpdatedAt = null
        session.userId?.let { hydrateCachedReplayForUser(it) }
        if (isForeground) {
            session.userId?.let { realtimeClient.start(it) }
        }
        syncNow(isNewAccount = session.isNewAccount, force = true)
    }

    suspend fun clearSessionCache() {
        lastRemoteLibraryUpdatedAt = null
        lastRemoteReplayUpdatedAt = null
        lastRemoteArtistMetaUpdatedAt = null
        localDirty = false
        artistMetaDirty = false
        pendingLocalArtistMeta.clear()
        _cloudHistory.value = emptyList()
        _cloudLiked.value = emptyList()
        _cloudReplayTracks.value = emptyList()
        _cloudReplayBuckets.value = emptyList()
        _syncedReplayDays.value = emptyMap()
        _syncedReplayHours.value = emptyMap()
        _cloudImportedEventKeys.value = emptySet()
        _cloudArtistMeta.value = emptyMap()
        runCatching {
            context.dataStore.edit {
                it.remove(SupabaseCachedReplayBucketsJsonKey)
                it.remove(SupabaseCachedArtistMetaJsonKey)
            }
        }
    }

    suspend fun syncNow(
        isNewAccount: Boolean = false,
        force: Boolean = false,
    ): Result<CloudSyncStatus> =
        scope.async {
            syncMutex.withLock {
                val session = authManager.session.value
                val userId = session.userId
                if (!session.isSignedInAccount || userId.isNullOrBlank()) {
                    return@withLock Result.failure(IllegalStateException("Sign in with a GAAN account to sync."))
                }

                _syncStatus.value = _syncStatus.value.copy(state = CloudSyncState.SYNCING, lastError = null)

                try {
                    val nowMs = System.currentTimeMillis()
                    val prevSnapshot = loadSnapshot()
                    val isSameUser = prevSnapshot.lastUserId == userId
                    val isFirstLinkOrMigration = prevSnapshot.lastUserId == null || isNewAccount
                    val dirtyBeforePull = localDirty

                    // Fetch remote library & listening-history (Replay) rows from Supabase `user_data`
                    val remoteRow = authManager.getUserDataRow(userId, STORE_LIBRARY)
                    val remoteReplayResult = runCatching {
                        authManager.getUserDataRow(userId, STORE_LISTENING_HISTORY)
                    }
                    val remoteReplayFetchFailed = remoteReplayResult.isFailure
                    if (remoteReplayFetchFailed) {
                        Timber.tag("SupabaseSync").w(
                            remoteReplayResult.exceptionOrNull(),
                            "listening-history fetch failed; preserving cached cloud buckets"
                        )
                    }
                    val remoteReplayRow = remoteReplayResult.getOrNull()
                    val remoteArtistMetaRow = runCatching {
                        authManager.getUserDataRow(userId, STORE_ARTIST_META)
                    }.getOrNull()

                    val remoteLibUpdated = remoteRow?.updated_at
                    val remoteReplayUpdated = remoteReplayRow?.updated_at
                    val remoteArtistMetaUpdated = remoteArtistMetaRow?.updated_at

                    // Fast no-op exit on background polls when neither side changed
                    if (!force &&
                        !dirtyBeforePull &&
                        !artistMetaDirty &&
                        isSameUser &&
                        remoteLibUpdated != null &&
                        timestampsMatch(remoteLibUpdated, lastRemoteLibraryUpdatedAt) &&
                        timestampsMatch(remoteReplayUpdated, lastRemoteReplayUpdatedAt) &&
                        timestampsMatch(remoteArtistMetaUpdated, lastRemoteArtistMetaUpdatedAt) &&
                        (_cloudLiked.value.isNotEmpty() || _cloudHistory.value.isNotEmpty() || prevSnapshot.playlistIds.isNotEmpty())
                    ) {
                        val idleStatus = _syncStatus.value.copy(state = CloudSyncState.IDLE, lastError = null)
                        _syncStatus.value = idleStatus
                        return@withLock Result.success(idleStatus)
                    }

                    val prevCloudImported = if (isSameUser) prevSnapshot.cloudImportedEventKeys else emptySet()
                    _cloudImportedEventKeys.value = prevCloudImported

                    // Read current local state from Room (all user playlists including unbookmarked old local ones)
                    val localData = readLocalSyncableState(nowMs)
                    val localReplayData = buildLocalReplayMonthMap(prevCloudImported)

                    // Only record deletions if we're continuing the SAME account on v2+ canonical key snapshots
                    val isLegacySnapshotUpgrade = isSameUser && prevSnapshot.snapshotVersion < 2
                    val deletions = when {
                        isSameUser && !isLegacySnapshotUpgrade -> computeUpdatedDeletions(prevSnapshot, localData, nowMs)
                        isFirstLinkOrMigration || isLegacySnapshotUpgrade -> seedAdditionsOnly(localData, nowMs)
                        else -> DeletionSyncState(schema = 1, clock = nowMs)
                    }

                    val remoteEnvelope = remoteRow?.payload
                    val remoteState = remoteEnvelope?.get("state")?.let { it as? JsonObject }

                    val merged = mergeStates(
                        local = localData,
                        localDeletions = deletions,
                        remoteState = remoteState,
                        allowLocalMigrate = isSameUser || isFirstLinkOrMigration,
                        nowMs = nowMs,
                    )

                    val remoteReplayState = remoteReplayRow?.payload?.get("state") as? JsonObject
                    val remoteBuckets = when {
                        remoteReplayRow != null -> parseReplayBuckets(remoteReplayState)
                        remoteReplayFetchFailed && isSameUser -> serializeTypedReplayBuckets(_cloudReplayBuckets.value)
                        else -> emptyList()
                    }
                    val replayMergeResult = mergeReplayBuckets(
                        remoteBuckets = remoteBuckets,
                        localHistory = localData.history,
                        localByMonth = localReplayData,
                        prevSyncedDays = if (isSameUser) prevSnapshot.syncedReplayDays else emptyMap(),
                        prevSyncedHours = if (isSameUser) prevSnapshot.syncedReplayHours else emptyMap(),
                        prevSyncedTracks = if (isSameUser) prevSnapshot.syncedReplayTrackMs else emptyMap(),
                        prevSyncedArtists = if (isSameUser) prevSnapshot.syncedReplayArtistMs else emptyMap(),
                        prevSyncedAlbums = if (isSameUser) prevSnapshot.syncedReplayAlbumMs else emptyMap(),
                    )
                    val mergedReplay = replayMergeResult.buckets
                    val typedMergedBuckets = parseTypedReplayBuckets(mergedReplay)
                    val aggregatedReplay = aggregateReplayTracks(mergedReplay)

                    _cloudLiked.value = merged.liked
                    _cloudReplayTracks.value = aggregatedReplay
                    _cloudReplayBuckets.value = typedMergedBuckets
                    _syncedReplayDays.value = replayMergeResult.syncedDays
                    _syncedReplayHours.value = replayMergeResult.syncedHours

                    _cloudHistory.value = merged.history

                    // Apply remote-merged records into Room without triggering echo sync
                    var roomMutated = false
                    val addedEventKeys = LinkedHashSet<String>(prevCloudImported)
                    applyingRemote.set(true)
                    try {
                        val applyResult = applyMergedStateToRoom(merged, localData, aggregatedReplay, nowMs)
                        roomMutated = applyResult.first
                        addedEventKeys.addAll(applyResult.second)
                    } finally {
                        if (roomMutated) {
                            lastRemoteApplyEndMs = System.currentTimeMillis()
                        }
                        applyingRemote.set(false)
                    }
                    val trimmedImportedKeys = if (addedEventKeys.size > MAX_IMPORTED_EVENT_KEYS) {
                        addedEventKeys.toList().takeLast(MAX_IMPORTED_EVENT_KEYS).toSet()
                    } else {
                        addedEventKeys.toSet()
                    }
                    _cloudImportedEventKeys.value = trimmedImportedKeys

                    // Push merged library & listening-history back to Supabase only when data actually differs, local changed, or cloud deletionSync lacks schema=1
                    val remoteDeletionSchemaOk = (remoteState?.get("deletionSync") as? JsonObject)
                        ?.get("schema")?.jsonPrimitive?.intOrNull == 1
                    val shouldPushLibrary =
                        dirtyBeforePull ||
                            remoteRow == null ||
                            isFirstLinkOrMigration ||
                            !remoteDeletionSchemaOk ||
                            libraryDiffersFromRemote(remoteState, merged)
                    var nextLibUpdatedAt = remoteLibUpdated
                    if (shouldPushLibrary) {
                        val payloadToPush = buildCloudEnvelope(merged)
                        val iso = Instant.ofEpochMilli(nowMs).toString()
                        nextLibUpdatedAt = authManager.upsertUserDataRow(
                            userId = userId,
                            storeName = STORE_LIBRARY,
                            payload = payloadToPush,
                            updatedAtIso = iso,
                        )
                        realtimeClient.sendSyncPing(STORE_LIBRARY)
                    }

                    val shouldPushReplay =
                        !remoteReplayFetchFailed &&
                            (dirtyBeforePull ||
                                remoteReplayRow == null ||
                                replayDiffersFromRemote(remoteBuckets, mergedReplay))
                    var nextReplayUpdatedAt = remoteReplayUpdated
                    if (shouldPushReplay) {
                        try {
                            val replayEnvelope = buildReplayEnvelope(mergedReplay, remoteReplayState)
                            val iso = Instant.ofEpochMilli(nowMs).toString()
                            nextReplayUpdatedAt = authManager.upsertUserDataRow(
                                userId = userId,
                                storeName = STORE_LISTENING_HISTORY,
                                payload = replayEnvelope,
                                updatedAtIso = iso,
                            )
                            realtimeClient.sendSyncPing(STORE_LISTENING_HISTORY)
                        } catch (err: Throwable) {
                            if (err is CancellationException) throw err
                            Timber.tag("SupabaseSync").w(err, "listening-history sync failed")
                        }
                    }

                    val remoteArtistMetaMap = parseArtistMetaCache(remoteArtistMetaRow?.payload?.get("state") as? JsonObject)
                    val mergedArtistMeta = mergeArtistMetaMaps(
                        existing = if (isSameUser) _cloudArtistMeta.value else emptyMap(),
                        remote = remoteArtistMetaMap,
                        localPending = pendingLocalArtistMeta,
                    )
                    _cloudArtistMeta.value = mergedArtistMeta

                    val shouldPushArtistMeta =
                        artistMetaDirty && pendingLocalArtistMeta.isNotEmpty()
                    var nextArtistMetaUpdatedAt = remoteArtistMetaUpdated
                    if (shouldPushArtistMeta) {
                        runCatching {
                            val artistEnvelope = buildArtistMetaEnvelope(mergedArtistMeta)
                            val iso = Instant.ofEpochMilli(nowMs).toString()
                            nextArtistMetaUpdatedAt = authManager.upsertUserDataRow(
                                userId = userId,
                                storeName = STORE_ARTIST_META,
                                payload = artistEnvelope,
                                updatedAtIso = iso,
                            )
                            pendingLocalArtistMeta.clear()
                            artistMetaDirty = false
                            realtimeClient.sendSyncPing(STORE_ARTIST_META)
                        }.onFailure { err ->
                            Timber.tag("SupabaseSync").w(err, "artist-meta-cache sync failed")
                        }
                    }

                    localDirty = false
                    lastRemoteLibraryUpdatedAt = nextLibUpdatedAt
                    lastRemoteReplayUpdatedAt = nextReplayUpdatedAt
                    lastRemoteArtistMetaUpdatedAt = nextArtistMetaUpdatedAt

                    val updatedSnapshot = LocalSyncSnapshot(
                        snapshotVersion = 4,
                        lastUserId = userId,
                        likedIds = merged.liked.map { it.id }.toSet(),
                        historyIds = merged.history.map { it.id }.toSet(),
                        playlistIds = merged.playlists.map { it.id }.toSet(),
                        playlistTrackIds = merged.playlists.associate { p -> p.id to p.tracks.map { it.id }.toSet() },
                        deletionSync = merged.deletionSync,
                        syncedReplayDays = replayMergeResult.syncedDays,
                        syncedReplayHours = replayMergeResult.syncedHours,
                        syncedReplayTrackMs = replayMergeResult.syncedTracks,
                        syncedReplayArtistMs = replayMergeResult.syncedArtists,
                        syncedReplayAlbumMs = replayMergeResult.syncedAlbums,
                        cloudImportedEventKeys = trimmedImportedKeys,
                    )
                    saveSnapshot(updatedSnapshot)
                    saveCachedReplayAndArtists(userId, typedMergedBuckets, mergedArtistMeta)

                    context.dataStore.edit { it[SupabaseLastSyncAtKey] = nowMs }
                    val status = CloudSyncStatus(
                        state = CloudSyncState.IDLE,
                        lastSyncAt = nowMs,
                        lastError = null,
                        syncedLikedCount = merged.liked.size,
                        syncedHistoryCount = merged.history.size,
                        syncedPlaylistCount = merged.playlists.size,
                    )
                    _syncStatus.value = status
                    if (shouldPushLibrary || shouldPushReplay || force) {
                        Timber.tag("SupabaseSync").d(
                            "Sync OK (pushed lib=%s replay=%s): liked=%d history=%d playlists=%d replay=%d",
                            shouldPushLibrary,
                            shouldPushReplay,
                            merged.liked.size,
                            merged.history.size,
                            merged.playlists.size,
                            aggregatedReplay.size,
                        )
                    }
                    Result.success(status)
                } catch (err: Throwable) {
                    if (err is CancellationException) throw err
                    Timber.tag("SupabaseSync").w(err, "Cloud sync failed")
                    _syncStatus.value = _syncStatus.value.copy(
                        state = CloudSyncState.ERROR,
                        lastError = err.message ?: "Cloud sync failed",
                    )
                    Result.failure(err)
                }
            }
        }.await()

    private data class LocalLibraryState(
        val liked: List<SyncedTrackRecord>,
        val history: List<SyncedTrackRecord>,
        val playlists: List<SyncedPlaylistRecord>,
    )

    private data class MergedLibraryState(
        val liked: List<SyncedTrackRecord>,
        val history: List<SyncedTrackRecord>,
        val playlists: List<SyncedPlaylistRecord>,
        val deletionSync: DeletionSyncState,
        val preservedExtraFields: Map<String, JsonElement>,
    )

    private suspend fun readLocalSyncableState(nowMs: Long): LocalLibraryState {
        // Order newest-liked first so Supabase `liked[0]` matches Gaan iOS / Desktop convention
        val rawLiked = database.likedSongsByCreateDateAsc().first()
            .asReversed()
            .filter { !it.song.isLocal && !it.song.id.startsWith("local:") }
        val likedSongs = rawLiked.mapIndexed { idx, song ->
            val rawMs = song.song.likedDate?.toEpochMillis() ?: 0L
            val normalizedMs = normalizeEpochMillis(rawMs, nowMs, fallback = nowMs - idx.toLong())
            song.toSyncedTrack(addedAt = normalizedMs)
        }

        val events = database.events().first()
        val seenHistory = HashSet<String>()
        val historyTracks = ArrayList<SyncedTrackRecord>()
        for (ev in events) {
            val song = ev.song
            if (song.song.isLocal || song.song.id.startsWith("local:")) continue
            if (!seenHistory.add(song.id)) continue
            historyTracks += song.toSyncedTrack(addedAt = ev.event.timestamp.toEpochMillis())
            if (historyTracks.size >= MAX_HISTORY_SYNC) break
        }

        val allPlaylists = database.allPlaylistsIncludingUnbookmarked().first()
        val syncablePlaylists = ArrayList<SyncedPlaylistRecord>()
        for (pl in allPlaylists) {
            val entity = pl.playlist
            if (!isPlaylistSyncable(entity)) continue
            val tracks = database.playlistSongs(entity.id).first()
                .map { it.song }
                .filter { !it.song.isLocal && !it.song.id.startsWith("local:") }
                .map { it.toSyncedTrack(addedAt = entity.lastUpdateTime?.toEpochMillis() ?: nowMs) }
                .take(MAX_PLAYLIST_SONGS_SYNC)

            // Skip playlists that contain ONLY local-device audio files
            if (pl.songCount > 0 && tracks.isEmpty()) continue

            syncablePlaylists += SyncedPlaylistRecord(
                id = entity.id,
                name = entity.name,
                browseId = entity.browseId,
                thumb = sanitizeHttpsUrl(entity.thumbnailUrl.orEmpty()),
                createdAt = entity.createdAt?.toEpochMillis()?.takeIf { it > 0L } ?: nowMs,
                orderedAt = entity.lastUpdateTime?.toEpochMillis()?.takeIf { it > 0L } ?: nowMs,
                tracks = tracks,
            )
        }

        return LocalLibraryState(
            liked = likedSongs,
            history = historyTracks,
            playlists = syncablePlaylists,
        )
    }

    private fun isPlaylistSyncable(entity: PlaylistEntity): Boolean {
        if (entity.id.startsWith("SPOTIFY_")) return false
        if (entity.id == PlaylistEntity.LIKED_PLAYLIST_ID || entity.id == PlaylistEntity.DOWNLOADED_PLAYLIST_ID) return false
        if (entity.name == "Recommended by AI" || entity.id.startsWith("LP_AI")) return false
        if (entity.isLocal) return false
        return true
    }

    private fun deletionKey(group: String, id: String, parent: String? = null): String =
        if (group == "tracks") {
            json.encodeToString(listOf("tracks", parent.orEmpty(), id))
        } else {
            json.encodeToString(listOf(group, id))
        }

    private fun seedAdditionsOnly(
        local: LocalLibraryState,
        nowMs: Long,
    ): DeletionSyncState {
        val adds = mutableMapOf<String, Long>()
        local.liked.forEach { t ->
            adds[deletionKey("liked", t.id)] = if (t.addedAt > 0L) minOf(t.addedAt, nowMs) else nowMs
        }
        local.history.forEach { t ->
            adds[deletionKey("history", t.id)] = if (t.addedAt > 0L) minOf(t.addedAt, nowMs) else nowMs
        }
        local.playlists.forEach { pl ->
            adds[deletionKey("playlists", pl.id)] = if (pl.createdAt > 0L) minOf(pl.createdAt, nowMs) else nowMs
            pl.tracks.forEach { t ->
                adds[deletionKey("tracks", t.id, pl.id)] = if (t.addedAt > 0L) minOf(t.addedAt, nowMs) else nowMs
            }
        }
        return DeletionSyncState(schema = 1, clock = nowMs, floor = 0L, adds = adds)
    }

    private fun computeUpdatedDeletions(
        prev: LocalSyncSnapshot,
        local: LocalLibraryState,
        nowMs: Long,
    ): DeletionSyncState {
        val adds = prev.deletionSync.adds.toMutableMap()
        val deletes = prev.deletionSync.deletes.toMutableMap()
        val edits = prev.deletionSync.edits.toMutableMap()
        val clears = prev.deletionSync.clears.toMutableMap()
        val at = maxOf(nowMs, prev.deletionSync.clock + 1L)

        val curLiked = local.liked.map { it.id }.toSet()
        for (t in local.liked) {
            val k = deletionKey("liked", t.id)
            if (t.id !in prev.likedIds) {
                adds[k] = at
            } else {
                adds.putIfAbsent(k, if (t.addedAt > 0L) minOf(t.addedAt, at) else at)
            }
        }
        for (oldId in prev.likedIds) {
            if (oldId !in curLiked) deletes[deletionKey("liked", oldId)] = at
        }

        val curHistory = local.history.map { it.id }.toSet()
        for (t in local.history) {
            val k = deletionKey("history", t.id)
            if (t.id !in prev.historyIds) adds[k] = at
            else adds.putIfAbsent(k, if (t.addedAt > 0L) minOf(t.addedAt, at) else at)
        }
        for (oldId in prev.historyIds) {
            if (oldId !in curHistory) deletes[deletionKey("history", oldId)] = at
        }

        val curPlaylists = local.playlists.map { it.id }.toSet()
        for (pl in local.playlists) {
            val k = deletionKey("playlists", pl.id)
            if (pl.id !in prev.playlistIds) adds[k] = at
            else adds.putIfAbsent(k, if (pl.createdAt > 0L) minOf(pl.createdAt, at) else at)
        }
        for (oldId in prev.playlistIds) {
            if (oldId !in curPlaylists) deletes[deletionKey("playlists", oldId)] = at
        }

        for (pl in local.playlists) {
            val curTracks = pl.tracks.map { it.id }.toSet()
            val oldTracks = prev.playlistTrackIds[pl.id].orEmpty()
            for (t in pl.tracks) {
                val k = deletionKey("tracks", t.id, pl.id)
                if (t.id !in oldTracks) adds[k] = at
                else adds.putIfAbsent(k, if (t.addedAt > 0L) minOf(t.addedAt, at) else at)
            }
            for (oldTid in oldTracks) {
                if (oldTid !in curTracks) deletes[deletionKey("tracks", oldTid, pl.id)] = at
            }
        }

        return DeletionSyncState(
            schema = 1,
            clock = at,
            floor = prev.deletionSync.floor,
            adds = adds,
            deletes = deletes,
            edits = edits,
            clears = clears,
        )
    }

    private fun mergeStates(
        local: LocalLibraryState,
        localDeletions: DeletionSyncState,
        remoteState: JsonObject?,
        allowLocalMigrate: Boolean,
        nowMs: Long,
    ): MergedLibraryState {
        val remoteDeletions = parseDeletionSync(remoteState?.get("deletionSync"))
        val remoteLiked = parseTrackArray(remoteState?.get("liked")).map { track ->
            val addTs = remoteDeletions.adds[deletionKey("liked", track.id)] ?: 0L
            if (addTs > track.addedAt) track.copy(addedAt = addTs) else track
        }
        val remoteHistory = parseTrackArray(remoteState?.get("history")).map { track ->
            val addTs = remoteDeletions.adds[deletionKey("history", track.id)] ?: 0L
            if (addTs > track.addedAt) track.copy(addedAt = addTs) else track
        }
        val remotePlaylists = parsePlaylistArray(remoteState?.get("playlists")).map { pl ->
            pl.copy(
                tracks = pl.tracks.map { t ->
                    val addTs = remoteDeletions.adds[deletionKey("tracks", t.id, pl.id)] ?: 0L
                    if (addTs > t.addedAt) t.copy(addedAt = addTs) else t
                }
            )
        }

        val effLocal = if (allowLocalMigrate) local else LocalLibraryState(emptyList(), emptyList(), emptyList())

        val joinedAdds = mutableMapOf<String, Long>().apply {
            putAll(remoteDeletions.adds)
            localDeletions.adds.forEach { (k, v) -> put(k, maxOf(this[k] ?: 0L, v)) }
        }
        val joinedDeletes = mutableMapOf<String, Long>().apply {
            putAll(remoteDeletions.deletes)
            localDeletions.deletes.forEach { (k, v) -> put(k, maxOf(this[k] ?: 0L, v)) }
        }
        val joinedEdits = mutableMapOf<String, Long>().apply {
            putAll(remoteDeletions.edits)
            localDeletions.edits.forEach { (k, v) -> put(k, maxOf(this[k] ?: 0L, v)) }
        }
        val joinedClears = mutableMapOf<String, Long>().apply {
            putAll(remoteDeletions.clears)
            localDeletions.clears.forEach { (k, v) -> put(k, maxOf(this[k] ?: 0L, v)) }
        }
        val joinedFloor = maxOf(localDeletions.floor, remoteDeletions.floor)

        fun survives(scope: String, id: String, parent: String?, onLocal: Boolean, onRemote: Boolean): Boolean {
            val key = deletionKey(scope, id, parent)
            val delAt = joinedDeletes[key] ?: 0L
            val clearAt = if (scope == "history") (joinedClears["history"] ?: 0L) else 0L
            val addAt = joinedAdds[key] ?: 0L
            if (delAt > 0L && delAt >= addAt) return false
            if (clearAt > 0L && clearAt >= addAt) return false
            if (joinedFloor > 0L) {
                val localAdd = localDeletions.adds[key] ?: 0L
                val remoteAdd = remoteDeletions.adds[key] ?: 0L
                val localSurvivesFloor = onLocal && (localDeletions.floor >= joinedFloor || localAdd > joinedFloor)
                val remoteSurvivesFloor = onRemote && (
                    remoteDeletions.schema != 1 ||
                        remoteDeletions.floor >= joinedFloor ||
                        remoteAdd > joinedFloor
                    )
                if (!localSurvivesFloor && !remoteSurvivesFloor) return false
            }
            return onLocal || onRemote
        }

        val mergedLiked = mergeTrackLists(
            local = effLocal.liked,
            remote = remoteLiked,
            preferNewerAddedAt = true,
        ) { id, onL, onR ->
            survives("liked", id, null, onL, onR)
        }.let { list ->
            val normalized = list.mapIndexed { idx, t ->
                val rawAdded = t.addedAt
                val fallbackTs = nowMs - idx.toLong()
                val cleanAddedAt = if (rawAdded > 0L) {
                    normalizeEpochMillis(rawAdded, nowMs, fallback = fallbackTs)
                } else {
                    0L
                }
                IndexedValue(idx, t.copy(addedAt = cleanAddedAt))
            }
            normalized
                .sortedWith(
                    compareByDescending<IndexedValue<SyncedTrackRecord>> { it.value.addedAt }
                        .thenBy { it.index }
                )
                .map { it.value }
        }
        val mergedHistory = mergeTrackLists(effLocal.history, remoteHistory, preferNewerAddedAt = true) { id, onL, onR ->
            survives("history", id, null, onL, onR)
        }.take(MAX_HISTORY_SYNC)

        val localPlMap = effLocal.playlists.associateBy { it.id }
        val remotePlMap = remotePlaylists.associateBy { it.id }
        val allPlIds = (localPlMap.keys + remotePlMap.keys).distinct()
        val mergedPlaylists = ArrayList<SyncedPlaylistRecord>()

        for (pid in allPlIds) {
            val lp = localPlMap[pid]
            val rp = remotePlMap[pid]
            if (!survives("playlists", pid, null, lp != null, rp != null)) continue

            val mergedTracks = mergeTrackLists(lp?.tracks.orEmpty(), rp?.tracks.orEmpty()) { tid, onL, onR ->
                survives("tracks", tid, pid, onL, onR)
            }.take(MAX_PLAYLIST_SONGS_SYNC)

            val newer = when {
                lp == null -> rp!!
                rp == null -> lp
                lp.orderedAt >= rp.orderedAt -> lp
                else -> rp
            }
            mergedPlaylists += newer.copy(
                thumb = newer.thumb.ifBlank { lp?.thumb.orEmpty().ifBlank { rp?.thumb.orEmpty() } },
                tracks = mergedTracks,
            )
        }

        val preservedExtras = mutableMapOf<String, JsonElement>()
        remoteState?.forEach { (k, v) ->
            if (k !in MANAGED_LIBRARY_KEYS) {
                preservedExtras[k] = v
            }
        }

        // Compact deletionSync metadata identically to Desktop (`deletion-sync.ts`) while preserving extra groups
        val liveKeys = HashSet<String>()
        mergedLiked.forEach { liveKeys += deletionKey("liked", it.id) }
        mergedHistory.forEach { liveKeys += deletionKey("history", it.id) }
        mergedPlaylists.forEach { pl ->
            liveKeys += deletionKey("playlists", pl.id)
            pl.tracks.forEach { t -> liveKeys += deletionKey("tracks", t.id, pl.id) }
        }
        // Preserve keys belonging to desktop-only groups (folders, followedArtists)
        val extraGroupsPrefix = listOf("[\"folders\",", "[\"followedArtists\",")
        joinedAdds.keys.forEach { k ->
            if (extraGroupsPrefix.any { k.startsWith(it) }) liveKeys += k
        }
        // Ensure every live item in `liked`, `history`, `playlists`, `tracks` has a monotonic `adds` timestamp
        val baseClock = maxOf(
            localDeletions.clock,
            remoteDeletions.clock,
            joinedFloor,
            nowMs,
        )
        mergedLiked.forEachIndexed { idx, t ->
            val k = deletionKey("liked", t.id)
            if ((joinedAdds[k] ?: 0L) <= 0L) {
                joinedAdds[k] = if (t.addedAt > 0L) t.addedAt else (nowMs - idx.toLong())
            }
        }
        mergedHistory.forEachIndexed { idx, t ->
            val k = deletionKey("history", t.id)
            if ((joinedAdds[k] ?: 0L) <= 0L) {
                joinedAdds[k] = if (t.addedAt > 0L) t.addedAt else (nowMs - idx.toLong())
            }
        }
        mergedPlaylists.forEach { pl ->
            val pk = deletionKey("playlists", pl.id)
            if ((joinedAdds[pk] ?: 0L) <= 0L) {
                joinedAdds[pk] = if (pl.createdAt > 0L) pl.createdAt else nowMs
            }
            pl.tracks.forEachIndexed { idx, t ->
                val tk = deletionKey("tracks", t.id, pl.id)
                if ((joinedAdds[tk] ?: 0L) <= 0L) {
                    joinedAdds[tk] = if (t.addedAt > 0L) t.addedAt else (nowMs - idx.toLong())
                }
            }
        }

        val sortedDeletes = joinedDeletes.entries.sortedWith(
            compareByDescending<Map.Entry<String, Long>> { it.value }.thenBy { it.key }
        )
        var compactedFloor = joinedFloor
        for (entry in sortedDeletes.drop(TOMBSTONE_LIMIT)) {
            compactedFloor = maxOf(compactedFloor, entry.value)
        }
        val compactedDeletes = sortedDeletes
            .filter { it.value > compactedFloor }
            .associate { it.key to it.value }
            .toMutableMap()
        val compactedAdds = joinedAdds.filterKeys { it in liveKeys }.toMutableMap()
        val compactedEdits = joinedEdits.filterKeys { it in liveKeys }.toMutableMap()

        var maxClock = maxOf(baseClock, compactedFloor)
        compactedAdds.values.forEach { if (it > maxClock) maxClock = it }
        compactedDeletes.values.forEach { if (it > maxClock) maxClock = it }
        compactedEdits.values.forEach { if (it > maxClock) maxClock = it }
        joinedClears.values.forEach { if (it > maxClock) maxClock = it }

        return MergedLibraryState(
            liked = mergedLiked,
            history = mergedHistory,
            playlists = mergedPlaylists,
            deletionSync = DeletionSyncState(
                schema = 1,
                clock = maxClock,
                floor = compactedFloor,
                adds = compactedAdds,
                deletes = compactedDeletes,
                edits = compactedEdits,
                clears = joinedClears,
            ),
            preservedExtraFields = preservedExtras,
        )
    }

    private fun mergeTrackLists(
        local: List<SyncedTrackRecord>,
        remote: List<SyncedTrackRecord>,
        preferNewerAddedAt: Boolean = false,
        keep: (id: String, onLocal: Boolean, onRemote: Boolean) -> Boolean,
    ): List<SyncedTrackRecord> {
        val localMap = local.associateBy { it.id }
        val remoteMap = remote.associateBy { it.id }
        val out = ArrayList<SyncedTrackRecord>()
        val seen = HashSet<String>()

        for (item in local + remote) {
            if (!seen.add(item.id)) continue
            val l = localMap[item.id]
            val r = remoteMap[item.id]
            if (!keep(item.id, l != null, r != null)) continue
            val chosen = when {
                l == null -> r!!
                r == null -> l
                preferNewerAddedAt && r.addedAt > l.addedAt -> r.copy(
                    addedAt = r.addedAt,
                )
                else -> l
            }
            out += chosen.copy(
                thumb = chosen.thumb.ifBlank { r?.thumb.orEmpty().ifBlank { l?.thumb.orEmpty() } },
                artist = chosen.artist.ifBlank { r?.artist.orEmpty().ifBlank { l?.artist.orEmpty() } },
                addedAt = if (preferNewerAddedAt) {
                    maxOf(l?.addedAt ?: 0L, r?.addedAt ?: 0L)
                } else {
                    chosen.addedAt
                },
            )
        }
        return out
    }

    private suspend fun applyMergedStateToRoom(
        merged: MergedLibraryState,
        localBefore: LocalLibraryState,
        replayTracks: List<ReplayTrackRecord>,
        nowMs: Long,
    ): Pair<Boolean, Set<String>> {
        val now = LocalDateTime.now()
        var mutated = false
        val importedKeys = LinkedHashSet<String>()
        database.withTransaction {
            // 1. Apply Liked Songs (preserve newest-first timestamps and avoid identical timestamp collisions)
            val mergedLikedIds = merged.liked.map { it.id }.toSet()
            val localDateCounts = localBefore.liked.groupingBy { it.addedAt }.eachCount()
            var lastAssignedMillis = Long.MAX_VALUE
            merged.liked.forEachIndexed { idx, track ->
                val rawTarget = if (track.addedAt > 0L) {
                    normalizeEpochMillis(track.addedAt, nowMs, fallback = nowMs - idx.toLong())
                } else {
                    nowMs - idx.toLong()
                }
                val uniqueMillis = minOf(rawTarget, lastAssignedMillis - 1L).coerceAtLeast(1L)
                lastAssignedMillis = uniqueMillis
                val targetLikedDate = uniqueMillis.toLocalDateTimeOr(now)

                val existing = getSongById(track.id)
                val existingMs = existing?.song?.likedDate?.toEpochMillis() ?: 0L
                val existingCollides = existingMs > 0L && (localDateCounts[existingMs] ?: 0) > 1
                if (existing == null) {
                    insert(track.toMediaMetadata(liked = true, likedDate = targetLikedDate))
                    mutated = true
                } else if (!existing.song.liked || existing.song.likedDate == null ||
                    existingCollides || existingMs > nowMs + 120_000L || rawTarget > existingMs + 1_000L
                ) {
                    update(
                        existing.song.copy(
                            liked = true,
                            likedDate = targetLikedDate,
                            inLibrary = existing.song.inLibrary ?: targetLikedDate,
                        )
                    )
                    mutated = true
                }
            }
            for (oldLocalLiked in localBefore.liked) {
                if (oldLocalLiked.id !in mergedLikedIds) {
                    getSongById(oldLocalLiked.id)?.let { song ->
                        if (song.song.liked) {
                            update(song.song.copy(liked = false, likedDate = null))
                            mutated = true
                        }
                    }
                }
            }

            // 2. Apply Listening History (sync genuinely played songs & propagate deletions/clears without injecting Replay buckets)
            val historyClearAt = merged.deletionSync.clears["history"] ?: 0L
            val existingRoomEvents = events().first()
            for (evWithSong in existingRoomEvents) {
                val evMs = evWithSong.event.timestamp.toEpochMillis()
                val itemDelAt = merged.deletionSync.deletes[deletionKey("history", evWithSong.song.id)] ?: 0L
                val itemAddAt = merged.deletionSync.adds[deletionKey("history", evWithSong.song.id)] ?: 0L
                val invalidatedByClear = historyClearAt > 0L && historyClearAt >= evMs && itemAddAt <= historyClearAt
                val invalidatedByDelete = itemDelAt > 0L && itemDelAt >= evMs && itemAddAt <= itemDelAt
                if (invalidatedByClear || invalidatedByDelete) {
                    delete(evWithSong.event)
                    mutated = true
                }
            }

            val latestLocalTsBySongId = LinkedHashMap<String, Long>()
            for (t in localBefore.history) {
                val itemDelAt = merged.deletionSync.deletes[deletionKey("history", t.id)] ?: 0L
                if ((historyClearAt > 0L && t.addedAt <= historyClearAt) || (itemDelAt > 0L && t.addedAt <= itemDelAt)) {
                    continue
                }
                val cur = latestLocalTsBySongId[t.id] ?: 0L
                if (t.addedAt > cur) latestLocalTsBySongId[t.id] = t.addedAt
            }
            for (track in merged.history.reversed()) {
                val rawTs = track.addedAt
                val ts = if (rawTs > 0L) normalizeEpochMillis(rawTs, nowMs, nowMs) else 1_700_000_000_000L
                val itemDelAt = merged.deletionSync.deletes[deletionKey("history", track.id)] ?: 0L
                if ((historyClearAt > 0L && ts <= historyClearAt) || (itemDelAt > 0L && ts <= itemDelAt)) {
                    continue
                }
                if (getSongById(track.id) == null) {
                    insert(track.toMediaMetadata(liked = track.id in mergedLikedIds, likedDate = null))
                    mutated = true
                }
                val existingTs = latestLocalTsBySongId[track.id]
                val isNewPlayFromCloud = existingTs == null || (rawTs > 0L && ts > existingTs + 10_000L && ts <= nowMs + 60_000L)
                if (isNewPlayFromCloud) {
                    val eventTime = ts.toLocalDateTimeOr(now)
                    insert(
                        Event(
                            songId = track.id,
                            timestamp = eventTime,
                            playTime = (track.duration.coerceAtLeast(30)) * 1000L,
                        )
                    )
                    latestLocalTsBySongId[track.id] = ts
                    importedKeys += "${track.id}@${eventTime.toEpochMillis()}"
                    mutated = true
                }
            }
            for (replay in replayTracks.take(150)) {
                val existing = getSongById(replay.id)
                if (existing == null) {
                    insert(
                        SyncedTrackRecord(
                            id = replay.id,
                            title = replay.title,
                            artist = replay.artist,
                            thumb = replay.thumb,
                            duration = 0,
                        ).toMediaMetadata(liked = replay.id in mergedLikedIds, likedDate = null)
                    )
                    mutated = true
                    getSongById(replay.id)?.let { inserted ->
                        if (replay.ms > inserted.song.totalPlayTime) {
                            update(inserted.song.copy(totalPlayTime = replay.ms))
                            mutated = true
                        }
                    }
                } else if (replay.ms > existing.song.totalPlayTime) {
                    update(existing.song.copy(totalPlayTime = replay.ms))
                    mutated = true
                }
            }

            // 3. Apply Playlists & Songs inside Playlists (only rewrite if changed!)
            val localPlMap = localBefore.playlists.associateBy { it.id }
            val mergedPlaylistIds = merged.playlists.map { it.id }.toSet()
            for (pl in merged.playlists) {
                val existing = getPlaylistById(pl.id)
                val existingLocalTracks = localPlMap[pl.id]?.tracks?.map { it.id }
                val targetTrackIds = pl.tracks.map { it.id }
                val needsMetaUpdate = existing == null ||
                    existing.playlist.name != pl.name ||
                    existing.playlist.bookmarkedAt == null ||
                    (pl.thumb.isNotBlank() && existing.playlist.thumbnailUrl != pl.thumb)
                val needsTracksUpdate = existing == null || existingLocalTracks != targetTrackIds

                if (needsMetaUpdate) {
                    val entity = existing?.playlist?.copy(
                        name = pl.name,
                        browseId = pl.browseId,
                        thumbnailUrl = pl.thumb.ifBlank { existing.playlist.thumbnailUrl },
                        bookmarkedAt = existing.playlist.bookmarkedAt ?: pl.createdAt.toLocalDateTimeOr(now),
                        lastUpdateTime = pl.orderedAt.toLocalDateTimeOr(now),
                    ) ?: PlaylistEntity(
                        id = pl.id,
                        name = pl.name,
                        browseId = pl.browseId,
                        createdAt = pl.createdAt.toLocalDateTimeOr(now),
                        lastUpdateTime = pl.orderedAt.toLocalDateTimeOr(now),
                        isEditable = true,
                        bookmarkedAt = pl.createdAt.toLocalDateTimeOr(now),
                        thumbnailUrl = pl.thumb.ifBlank { null },
                    )
                    if (existing == null) insert(entity) else update(entity)
                    mutated = true
                }

                if (needsTracksUpdate) {
                    clearPlaylist(pl.id)
                    pl.tracks.forEachIndexed { idx, track ->
                        if (getSongById(track.id) == null) {
                            insert(track.toMediaMetadata(liked = track.id in mergedLikedIds, likedDate = null))
                        }
                        insert(
                            PlaylistSongMap(
                                playlistId = pl.id,
                                songId = track.id,
                                position = idx,
                            )
                        )
                    }
                    mutated = true
                }
            }

            // Remove local playlists that were deleted on another device
            for (oldPl in localBefore.playlists) {
                if (oldPl.id !in mergedPlaylistIds) {
                    getPlaylistById(oldPl.id)?.let {
                        delete(it.playlist)
                        mutated = true
                    }
                }
            }
        }
        return mutated to importedKeys
    }

    private fun buildCloudEnvelope(merged: MergedLibraryState): JsonObject =
        buildJsonObject {
            put("version", 1)
            put("state", buildJsonObject {
                merged.preservedExtraFields.forEach { (k, v) -> put(k, v) }
                put("liked", buildJsonArray { merged.liked.forEach { add(it.toJson()) } })
                put("history", buildJsonArray { merged.history.forEach { add(it.toJson()) } })
                put("playlists", buildJsonArray {
                    merged.playlists.forEach { pl ->
                        add(buildJsonObject {
                            put("id", pl.id)
                            put("name", pl.name)
                            pl.browseId?.let { put("browseId", it) }
                            put("thumb", pl.thumb)
                            put("createdAt", pl.createdAt.coerceAtLeast(1L))
                            put("orderedAt", pl.orderedAt.coerceAtLeast(1L))
                            put("tracks", buildJsonArray { pl.tracks.forEach { add(it.toJson()) } })
                        })
                    }
                })
                put("deletionSync", buildJsonObject {
                    put("schema", merged.deletionSync.schema)
                    put("clock", merged.deletionSync.clock)
                    put("floor", merged.deletionSync.floor)
                    put("adds", buildJsonObject {
                        merged.deletionSync.adds.toSortedMap().forEach { (k, v) -> put(k, v) }
                    })
                    put("deletes", buildJsonObject {
                        merged.deletionSync.deletes.toSortedMap().forEach { (k, v) -> put(k, v) }
                    })
                    put("edits", buildJsonObject {
                        merged.deletionSync.edits.toSortedMap().forEach { (k, v) -> put(k, v) }
                    })
                    put("clears", buildJsonObject {
                        merged.deletionSync.clears.toSortedMap().forEach { (k, v) -> put(k, v) }
                    })
                })
            })
        }

    private fun SyncedTrackRecord.toJson(): JsonObject = buildJsonObject {
        put("id", id)
        put("title", title)
        put("artist", artist)
        put("thumb", sanitizeHttpsUrl(thumb))
        put("duration", duration.coerceAtLeast(0))
        album?.let { put("album", it) }
        if (explicit) put("explicit", true)
        if (addedAt > 0L) put("addedAt", addedAt)
    }

    private fun parseTrackArray(element: JsonElement?): List<SyncedTrackRecord> {
        val arr = element as? JsonArray ?: return emptyList()
        return arr.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val id = obj.str("id")?.takeIf { it.isNotBlank() && !it.startsWith("local:") } ?: return@mapNotNull null
            val title = obj.str("title") ?: return@mapNotNull null
            val dur = obj["duration"]?.jsonPrimitive?.intOrNull
                ?: obj["duration"]?.jsonPrimitive?.doubleOrNull?.roundToInt()
                ?: 0
            SyncedTrackRecord(
                id = id,
                title = title,
                artist = obj.str("artist").orEmpty(),
                thumb = sanitizeHttpsUrl(obj.str("thumb").orEmpty()),
                duration = dur.coerceAtLeast(0),
                album = obj.str("album"),
                explicit = obj["explicit"]?.jsonPrimitive?.booleanOrNull ?: false,
                addedAt = obj["addedAt"]?.jsonPrimitive?.longOrNull ?: 0L,
            )
        }
    }

    private fun parsePlaylistArray(element: JsonElement?): List<SyncedPlaylistRecord> {
        val arr = element as? JsonArray ?: return emptyList()
        return arr.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val id = obj.str("id")?.takeIf { it.isNotBlank() && !it.startsWith("SPOTIFY_") } ?: return@mapNotNull null
            val name = obj.str("name") ?: return@mapNotNull null
            SyncedPlaylistRecord(
                id = id,
                name = name,
                browseId = obj.str("browseId"),
                thumb = sanitizeHttpsUrl(obj.str("thumb").orEmpty()),
                createdAt = obj["createdAt"]?.jsonPrimitive?.longOrNull ?: 0L,
                orderedAt = obj["orderedAt"]?.jsonPrimitive?.longOrNull ?: 0L,
                tracks = parseTrackArray(obj["tracks"]),
            )
        }
    }

    private fun normalizeDeletionKey(rawKey: String): String? {
        if (rawKey.startsWith("[")) {
            return rawKey
        }
        val colonIdx = rawKey.indexOf(':')
        if (colonIdx <= 0) return null
        val group = rawKey.substring(0, colonIdx)
        val rest = rawKey.substring(colonIdx + 1)
        return when (group) {
            "liked", "history", "playlists", "folders", "followedArtists", "searches" -> {
                if (rest.isBlank()) null else deletionKey(group, rest)
            }
            "tracks" -> {
                val sep = rest.indexOf(':')
                if (sep <= 0 || sep >= rest.length - 1) null
                else deletionKey("tracks", rest.substring(sep + 1), rest.substring(0, sep))
            }
            else -> null
        }
    }

    private fun parseDeletionMap(el: JsonElement?, normalizeKeys: Boolean = true): MutableMap<String, Long> {
        val obj = el as? JsonObject ?: return mutableMapOf()
        val out = mutableMapOf<String, Long>()
        for ((rawKey, v) in obj) {
            val ts = v.jsonPrimitive.longOrNull ?: continue
            if (ts <= 0L) continue
            val key = if (normalizeKeys) normalizeDeletionKey(rawKey) ?: continue else rawKey
            out[key] = maxOf(out[key] ?: 0L, ts)
        }
        return out
    }

    private fun parseDeletionSync(element: JsonElement?): DeletionSyncState {
        val obj = element as? JsonObject ?: return DeletionSyncState(schema = 0)
        val schema = obj["schema"]?.jsonPrimitive?.intOrNull ?: 0
        val clock = obj["clock"]?.jsonPrimitive?.longOrNull ?: 0L
        val floor = obj["floor"]?.jsonPrimitive?.longOrNull ?: 0L
        val adds = parseDeletionMap(obj["adds"], normalizeKeys = true)
        val deletes = parseDeletionMap(obj["deletes"], normalizeKeys = true)
        val edits = parseDeletionMap(obj["edits"], normalizeKeys = true)
        val clears = parseDeletionMap(obj["clears"], normalizeKeys = false)
        return DeletionSyncState(
            schema = schema,
            clock = clock,
            floor = floor,
            adds = adds,
            deletes = deletes,
            edits = edits,
            clears = clears,
        )
    }

    private fun parseReplayBuckets(state: JsonObject?): List<JsonObject> {
        val arr = state?.get("buckets") as? JsonArray ?: return emptyList()
        return arr.mapNotNull { it as? JsonObject }
    }

    private data class LocalMonthAccum(
        val days: MutableMap<String, Long> = linkedMapOf(),
        val hours: LongArray = LongArray(24),
        val tracks: MutableMap<String, ReplayTrackRecord> = linkedMapOf(),
        val artists: MutableMap<String, ReplayNameRecord> = linkedMapOf(),
        val albums: MutableMap<String, ReplayNameRecord> = linkedMapOf(),
    )

    private data class ReplayMergeOutput(
        val buckets: List<JsonObject>,
        val syncedDays: Map<String, Long>,
        val syncedHours: Map<String, Long>,
        val syncedTracks: Map<String, Long>,
        val syncedArtists: Map<String, Long>,
        val syncedAlbums: Map<String, Long>,
    )

    private suspend fun buildLocalReplayMonthMap(
        cloudImportedKeys: Set<String> = emptySet(),
    ): Map<String, LocalMonthAccum> {
        val allEvents = database.events().first()
        if (allEvents.isEmpty()) return emptyMap()

        val tsCounts = allEvents.groupingBy { it.event.timestamp.withNano(0) }.eachCount()
        val liveEvents = allEvents.filter { ev ->
            val song = ev.song
            if (song.song.isLocal || song.song.id.startsWith("local:")) return@filter false
            val eventKey = "${song.id}@${ev.event.timestamp.toEpochMillis()}"
            if (eventKey in cloudImportedKeys) return@filter false
            val batchCluster = (tsCounts[ev.event.timestamp.withNano(0)] ?: 0) >= 3
            val maxEventMs = maxOf(
                900_000L,
                song.song.duration.toLong().coerceAtLeast(0L) * 1000L + 60_000L,
            ).coerceAtMost(7_200_000L)
            !batchCluster && ev.event.playTime in 1L..maxEventMs
        }

        val ymFmt = DateTimeFormatter.ofPattern("yyyy-MM")
        val isoFmt = DateTimeFormatter.ISO_LOCAL_DATE
        val byMonth = linkedMapOf<String, LocalMonthAccum>()

        for (ev in liveEvents) {
            val s = ev.song
            val ts = ev.event.timestamp
            val month = ts.format(ymFmt)
            val dayStr = ts.toLocalDate().format(isoFmt)
            val hour = ts.hour.coerceIn(0, 23)
            val playMs = ev.event.playTime.coerceAtLeast(30_000L)
            val lastAt = ts.toEpochMillis()

            val acc = byMonth.getOrPut(month) { LocalMonthAccum() }
            acc.days[dayStr] = (acc.days[dayStr] ?: 0L) + playMs
            acc.hours[hour] += playMs

            val artistLine = s.artists.joinToString(", ") { it.name }
            val thumb = sanitizeHttpsUrl(s.song.thumbnailUrl.orEmpty())

            val prevTrack = acc.tracks[s.id]
            acc.tracks[s.id] = if (prevTrack == null) {
                ReplayTrackRecord(
                    id = s.id,
                    title = s.song.title,
                    artist = artistLine,
                    thumb = thumb,
                    ms = playMs,
                    plays = 1L,
                    lastAt = lastAt,
                )
            } else {
                prevTrack.copy(
                    thumb = prevTrack.thumb.ifBlank { thumb },
                    ms = prevTrack.ms + playMs,
                    plays = prevTrack.plays + 1L,
                    lastAt = maxOf(prevTrack.lastAt, lastAt),
                )
            }

            for (ar in s.artists) {
                val ak = ar.name.trim().lowercase()
                if (ak.isBlank()) continue
                val arThumb = ar.thumbnailUrl?.let(::sanitizeHttpsUrl)?.takeIf { it.isNotBlank() }
                val prevA = acc.artists[ak]
                acc.artists[ak] = if (prevA == null) {
                    ReplayNameRecord(name = ar.name.trim(), thumb = arThumb, ms = playMs, plays = 1L)
                } else {
                    prevA.copy(
                        thumb = prevA.thumb ?: arThumb,
                        ms = prevA.ms + playMs,
                        plays = prevA.plays + 1L,
                    )
                }
            }

            val albumTitle = (s.album?.title ?: s.song.albumName)?.trim()
            if (!albumTitle.isNullOrBlank()) {
                val alk = "${albumTitle.lowercase()}|${artistLine.lowercase()}"
                val alThumb = (s.album?.thumbnailUrl ?: s.song.thumbnailUrl)?.let(::sanitizeHttpsUrl)?.takeIf { it.isNotBlank() }
                val prevAl = acc.albums[alk]
                acc.albums[alk] = if (prevAl == null) {
                    ReplayNameRecord(
                        name = albumTitle,
                        artist = artistLine.ifBlank { null },
                        thumb = alThumb,
                        ms = playMs,
                        plays = 1L,
                    )
                } else {
                    prevAl.copy(
                        thumb = prevAl.thumb ?: alThumb,
                        ms = prevAl.ms + playMs,
                        plays = prevAl.plays + 1L,
                    )
                }
            }
        }

        return byMonth
    }

    private fun mergeReplayBuckets(
        remoteBuckets: List<JsonObject>,
        localHistory: List<SyncedTrackRecord>,
        localByMonth: Map<String, LocalMonthAccum>,
        prevSyncedDays: Map<String, Long>,
        prevSyncedHours: Map<String, Long>,
        prevSyncedTracks: Map<String, Long>,
        prevSyncedArtists: Map<String, Long>,
        prevSyncedAlbums: Map<String, Long>,
    ): ReplayMergeOutput {
        val byMonth = linkedMapOf<String, JsonObject>()
        for (bucket in remoteBuckets) {
            val month = bucket.str("month") ?: continue
            byMonth[month] = bucket
        }

        val currentMonth = DateTimeFormatter.ofPattern("yyyy-MM").format(LocalDateTime.now())
        val allMonths = (byMonth.keys + localByMonth.keys + setOfNotNull(if (localHistory.isNotEmpty()) currentMonth else null))
            .distinct()
            .sorted()

        val nextSyncedDays = linkedMapOf<String, Long>()
        val nextSyncedHours = linkedMapOf<String, Long>()
        val nextSyncedTracks = linkedMapOf<String, Long>()
        val nextSyncedArtists = linkedMapOf<String, Long>()
        val nextSyncedAlbums = linkedMapOf<String, Long>()

        val resultBuckets = ArrayList<JsonObject>(allMonths.size)

        for (month in allMonths) {
            val existingBucket = byMonth[month]
            val localAcc = localByMonth[month]

            val mergedDays = mutableMapOf<String, Long>()
            (existingBucket?.get("days") as? JsonObject)?.forEach { (d, el) ->
                val ms = (el as? JsonPrimitive)?.longOrNull ?: 0L
                if (ms > 0L) mergedDays[d] = ms
            }
            localAcc?.days?.forEach { (d, localMs) ->
                val prevSynced = prevSyncedDays[d] ?: 0L
                val delta = (localMs - prevSynced).coerceAtLeast(0L)
                val combined = (mergedDays[d] ?: 0L) + delta
                if (combined > 0L) mergedDays[d] = combined
                nextSyncedDays[d] = localMs
            }

            val existingHours = (existingBucket?.get("hours") as? JsonArray)?.map {
                (it as? JsonPrimitive)?.longOrNull ?: 0L
            }.orEmpty()
            val mergedHours = LongArray(24) { idx -> existingHours.getOrNull(idx) ?: 0L }
            if (localAcc != null) {
                for (h in 0 until 24) {
                    val hKey = "$month:$h"
                    val localMs = localAcc.hours[h]
                    if (localMs > 0L) {
                        val prevSynced = prevSyncedHours[hKey] ?: 0L
                        val delta = (localMs - prevSynced).coerceAtLeast(0L)
                        mergedHours[h] += delta
                        nextSyncedHours[hKey] = localMs
                    }
                }
            }

            val mergedTracks = (existingBucket?.get("tracks") as? JsonObject)?.toMutableMap() ?: mutableMapOf()
            localAcc?.tracks?.forEach { (tid, rec) ->
                val tKey = "$month|$tid"
                val prevSynced = prevSyncedTracks[tKey] ?: 0L
                val deltaMs = (rec.ms - prevSynced).coerceAtLeast(0L)
                val prevObj = mergedTracks[tid] as? JsonObject
                val prevMs = prevObj?.get("ms")?.jsonPrimitive?.longOrNull ?: 0L
                val prevPlays = prevObj?.get("plays")?.jsonPrimitive?.longOrNull ?: 0L
                val prevLastAt = prevObj?.get("lastAt")?.jsonPrimitive?.longOrNull ?: 0L
                val mergedMs = prevMs + deltaMs
                val mergedPlays = if (prevObj == null) rec.plays else maxOf(prevPlays, rec.plays)
                mergedTracks[tid] = buildJsonObject {
                    put("title", rec.title)
                    put("artist", rec.artist)
                    put("thumb", rec.thumb.ifBlank { sanitizeHttpsUrl(prevObj?.str("thumb").orEmpty()) })
                    put("ms", mergedMs)
                    put("plays", mergedPlays)
                    put("lastAt", maxOf(prevLastAt, rec.lastAt))
                }
                nextSyncedTracks[tKey] = rec.ms
            }

            if (month == currentMonth) {
                for (track in localHistory) {
                    if (localAcc?.tracks?.containsKey(track.id) == true) continue
                    val prev = mergedTracks[track.id] as? JsonObject
                    val prevMs = prev?.get("ms")?.jsonPrimitive?.longOrNull ?: 0L
                    val prevPlays = prev?.get("plays")?.jsonPrimitive?.longOrNull ?: 0L
                    val prevLastAt = prev?.get("lastAt")?.jsonPrimitive?.longOrNull ?: 0L
                    val addedMs = maxOf(prevMs, (track.duration.coerceAtLeast(30)) * 1000L)
                    val addedPlays = maxOf(prevPlays, 1L)
                    val lastAt = maxOf(prevLastAt, track.addedAt.takeIf { it > 0L } ?: System.currentTimeMillis())

                    mergedTracks[track.id] = buildJsonObject {
                        put("title", track.title)
                        put("artist", track.artist)
                        put("thumb", sanitizeHttpsUrl(track.thumb))
                        put("ms", addedMs)
                        put("plays", addedPlays)
                        put("lastAt", lastAt)
                    }
                }
            }

            val mergedArtists = (existingBucket?.get("artists") as? JsonObject)?.toMutableMap() ?: mutableMapOf()
            localAcc?.artists?.forEach { (ak, rec) ->
                val aKey = "$month|$ak"
                val prevSynced = prevSyncedArtists[aKey] ?: 0L
                val deltaMs = (rec.ms - prevSynced).coerceAtLeast(0L)
                val prevObj = mergedArtists[ak] as? JsonObject
                val prevMs = prevObj?.get("ms")?.jsonPrimitive?.longOrNull ?: 0L
                val prevPlays = prevObj?.get("plays")?.jsonPrimitive?.longOrNull ?: 0L
                mergedArtists[ak] = buildJsonObject {
                    put("name", prevObj?.str("name") ?: rec.name)
                    val bestThumb = prevObj?.str("thumb")?.takeIf { it.isNotBlank() } ?: rec.thumb
                    if (!bestThumb.isNullOrBlank()) put("thumb", bestThumb)
                    put("ms", prevMs + deltaMs)
                    put("plays", if (prevObj == null) rec.plays else maxOf(prevPlays, rec.plays))
                }
                nextSyncedArtists[aKey] = rec.ms
            }

            val mergedAlbums = (existingBucket?.get("albums") as? JsonObject)?.toMutableMap() ?: mutableMapOf()
            localAcc?.albums?.forEach { (alk, rec) ->
                val alKey = "$month|$alk"
                val prevSynced = prevSyncedAlbums[alKey] ?: 0L
                val deltaMs = (rec.ms - prevSynced).coerceAtLeast(0L)
                val prevObj = mergedAlbums[alk] as? JsonObject
                val prevMs = prevObj?.get("ms")?.jsonPrimitive?.longOrNull ?: 0L
                val prevPlays = prevObj?.get("plays")?.jsonPrimitive?.longOrNull ?: 0L
                mergedAlbums[alk] = buildJsonObject {
                    put("name", prevObj?.str("name") ?: rec.name)
                    val artistVal = prevObj?.str("artist") ?: rec.artist
                    if (!artistVal.isNullOrBlank()) put("artist", artistVal)
                    val bestThumb = prevObj?.str("thumb")?.takeIf { it.isNotBlank() } ?: rec.thumb
                    if (!bestThumb.isNullOrBlank()) put("thumb", bestThumb)
                    put("ms", prevMs + deltaMs)
                    put("plays", if (prevObj == null) rec.plays else maxOf(prevPlays, rec.plays))
                }
                nextSyncedAlbums[alKey] = rec.ms
            }

            resultBuckets += buildJsonObject {
                existingBucket?.forEach { (k, v) ->
                    if (k !in setOf("month", "tracks", "artists", "albums", "hours", "days")) put(k, v)
                }
                put("month", month)
                put("tracks", JsonObject(mergedTracks))
                put("artists", JsonObject(mergedArtists))
                put("albums", JsonObject(mergedAlbums))
                put("hours", buildJsonArray { mergedHours.forEach { add(JsonPrimitive(it)) } })
                put("days", buildJsonObject {
                    mergedDays.entries.sortedBy { it.key }.forEach { (d, ms) -> put(d, ms) }
                })
            }
        }

        return ReplayMergeOutput(
            buckets = resultBuckets,
            syncedDays = nextSyncedDays,
            syncedHours = nextSyncedHours,
            syncedTracks = nextSyncedTracks,
            syncedArtists = nextSyncedArtists,
            syncedAlbums = nextSyncedAlbums,
        )
    }

    private fun aggregateReplayTracks(buckets: List<JsonObject>): List<ReplayTrackRecord> {
        val map = linkedMapOf<String, ReplayTrackRecord>()
        for (bucket in buckets) {
            val tracks = bucket["tracks"] as? JsonObject ?: continue
            for ((trackId, el) in tracks) {
                if (trackId.isBlank() || trackId.startsWith("local:")) continue
                val obj = el as? JsonObject ?: continue
                val title = obj.str("title") ?: obj.str("name") ?: continue
                val artist = obj.str("artist").orEmpty()
                val thumb = sanitizeHttpsUrl(obj.str("thumb").orEmpty())
                val ms = obj["ms"]?.jsonPrimitive?.longOrNull ?: 0L
                val plays = obj["plays"]?.jsonPrimitive?.longOrNull ?: 0L
                val lastAt = obj["lastAt"]?.jsonPrimitive?.longOrNull ?: 0L
                val prev = map[trackId]
                map[trackId] = if (prev == null) {
                    ReplayTrackRecord(trackId, title, artist, thumb, ms, plays, lastAt)
                } else {
                    prev.copy(
                        title = prev.title.ifBlank { title },
                        artist = prev.artist.ifBlank { artist },
                        thumb = prev.thumb.ifBlank { thumb },
                        ms = prev.ms + ms,
                        plays = prev.plays + plays,
                        lastAt = maxOf(prev.lastAt, lastAt),
                    )
                }
            }
        }
        return map.values.sortedByDescending { it.ms }
    }

    private fun parseTypedReplayBuckets(buckets: List<JsonObject>): List<ReplayBucket> {
        val out = ArrayList<ReplayBucket>()
        for (bucket in buckets) {
            val month = bucket.str("month") ?: continue
            val tracks = (bucket["tracks"] as? JsonObject)?.entries?.mapNotNull { (tid, el) ->
                if (tid.isBlank() || tid.startsWith("local:")) return@mapNotNull null
                val obj = el as? JsonObject ?: return@mapNotNull null
                val title = obj.str("title") ?: obj.str("name") ?: return@mapNotNull null
                ReplayTrackRecord(
                    id = tid,
                    title = title,
                    artist = obj.str("artist").orEmpty(),
                    thumb = sanitizeHttpsUrl(obj.str("thumb").orEmpty()),
                    ms = obj["ms"]?.jsonPrimitive?.longOrNull ?: 0L,
                    plays = obj["plays"]?.jsonPrimitive?.longOrNull ?: 0L,
                    lastAt = obj["lastAt"]?.jsonPrimitive?.longOrNull ?: 0L,
                )
            }.orEmpty()

            val artists = (bucket["artists"] as? JsonObject)?.entries?.mapNotNull { (_, el) ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val name = obj.str("name") ?: return@mapNotNull null
                ReplayNameRecord(
                    name = name,
                    thumb = obj.str("thumb")?.let(::sanitizeHttpsUrl)?.takeIf { it.isNotBlank() },
                    ms = obj["ms"]?.jsonPrimitive?.longOrNull ?: 0L,
                    plays = obj["plays"]?.jsonPrimitive?.longOrNull ?: 0L,
                )
            }.orEmpty()

            val albums = (bucket["albums"] as? JsonObject)?.entries?.mapNotNull { (_, el) ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val name = obj.str("name") ?: return@mapNotNull null
                ReplayNameRecord(
                    name = name,
                    artist = obj.str("artist"),
                    thumb = obj.str("thumb")?.let(::sanitizeHttpsUrl)?.takeIf { it.isNotBlank() },
                    ms = obj["ms"]?.jsonPrimitive?.longOrNull ?: 0L,
                    plays = obj["plays"]?.jsonPrimitive?.longOrNull ?: 0L,
                )
            }.orEmpty()

            val rawHours = (bucket["hours"] as? JsonArray)?.map {
                (it as? JsonPrimitive)?.longOrNull ?: 0L
            }.orEmpty()
            val hours = if (rawHours.size == 24) rawHours else List(24) { i -> rawHours.getOrNull(i) ?: 0L }

            val days = (bucket["days"] as? JsonObject)?.entries?.mapNotNull { (day, el) ->
                val ms = (el as? JsonPrimitive)?.longOrNull ?: return@mapNotNull null
                if (ms > 0L) day to ms else null
            }?.toMap().orEmpty()

            out += ReplayBucket(
                month = month,
                tracks = tracks,
                artists = artists,
                albums = albums,
                hours = hours,
                days = days,
            )
        }
        return out.sortedBy { it.month }
    }

    private fun buildReplayEnvelope(
        buckets: List<JsonObject>,
        remoteState: JsonObject?,
    ): JsonObject = buildJsonObject {
        put("version", 1)
        put("state", buildJsonObject {
            remoteState?.forEach { (k, v) ->
                if (k != "buckets") put(k, v)
            }
            put("buckets", JsonArray(buckets))
        })
    }

    private suspend fun loadSnapshot(): LocalSyncSnapshot {
        val raw = context.dataStore.data.first()[SupabaseSyncMetaJsonKey].orEmpty()
        if (raw.isBlank()) return LocalSyncSnapshot()
        return runCatching { json.decodeFromString<LocalSyncSnapshot>(raw) }.getOrDefault(LocalSyncSnapshot())
    }

    private suspend fun saveSnapshot(snapshot: LocalSyncSnapshot) {
        context.dataStore.edit {
            it[SupabaseSyncMetaJsonKey] = json.encodeToString(snapshot)
        }
    }

    private suspend fun hydrateCachedReplayForUser(userId: String) {
        val prefs = context.dataStore.data.first()
        val snapRaw = prefs[SupabaseSyncMetaJsonKey].orEmpty()
        val snap = if (snapRaw.isNotBlank()) {
            runCatching { json.decodeFromString<LocalSyncSnapshot>(snapRaw) }.getOrNull()
        } else {
            null
        }
        if (snap != null && snap.lastUserId == userId) {
            if (_syncedReplayDays.value.isEmpty() && snap.syncedReplayDays.isNotEmpty()) {
                _syncedReplayDays.value = snap.syncedReplayDays
            }
            if (_syncedReplayHours.value.isEmpty() && snap.syncedReplayHours.isNotEmpty()) {
                _syncedReplayHours.value = snap.syncedReplayHours
            }
            if (_cloudImportedEventKeys.value.isEmpty() && snap.cloudImportedEventKeys.isNotEmpty()) {
                _cloudImportedEventKeys.value = snap.cloudImportedEventKeys
            }
        }

        val replayRaw = prefs[SupabaseCachedReplayBucketsJsonKey].orEmpty()
        if (replayRaw.isNotBlank()) {
            val cached = runCatching { json.decodeFromString<CachedReplayStore>(replayRaw) }.getOrNull()
            if (cached != null && cached.userId == userId && cached.buckets.isNotEmpty() && _cloudReplayBuckets.value.isEmpty()) {
                val sortedBuckets = cached.buckets.sortedBy { it.month }
                _cloudReplayBuckets.value = sortedBuckets
                _cloudReplayTracks.value = aggregateReplayTracks(serializeTypedReplayBuckets(sortedBuckets))
            }
        }

        val artistRaw = prefs[SupabaseCachedArtistMetaJsonKey].orEmpty()
        if (artistRaw.isNotBlank()) {
            val cachedArtists = runCatching { json.decodeFromString<CachedArtistMetaStore>(artistRaw) }.getOrNull()
            if (cachedArtists != null && cachedArtists.userId == userId && cachedArtists.byName.isNotEmpty() && _cloudArtistMeta.value.isEmpty()) {
                _cloudArtistMeta.value = cachedArtists.byName
            }
        }
    }

    private suspend fun saveCachedReplayAndArtists(
        userId: String,
        buckets: List<ReplayBucket>,
        artistMeta: Map<String, CloudArtistMetaRecord>,
    ) {
        runCatching {
            val replayJson = json.encodeToString(CachedReplayStore(userId = userId, buckets = buckets))
            val artistJson = json.encodeToString(CachedArtistMetaStore(userId = userId, byName = artistMeta))
            context.dataStore.edit {
                it[SupabaseCachedReplayBucketsJsonKey] = replayJson
                it[SupabaseCachedArtistMetaJsonKey] = artistJson
            }
        }
    }

    private fun serializeTypedReplayBuckets(buckets: List<ReplayBucket>): List<JsonObject> =
        buckets.map { b ->
            buildJsonObject {
                put("month", b.month)
                put("tracks", buildJsonObject {
                    for (t in b.tracks) {
                        put(t.id, buildJsonObject {
                            put("title", t.title)
                            put("artist", t.artist)
                            put("thumb", t.thumb)
                            put("ms", t.ms)
                            put("plays", t.plays)
                            put("lastAt", t.lastAt)
                        })
                    }
                })
                put("artists", buildJsonObject {
                    for (a in b.artists) {
                        put(a.name.lowercase(), buildJsonObject {
                            put("name", a.name)
                            a.thumb?.takeIf { it.isNotBlank() }?.let { put("thumb", it) }
                            put("ms", a.ms)
                            put("plays", a.plays)
                        })
                    }
                })
                put("albums", buildJsonObject {
                    for (al in b.albums) {
                        val key = "${al.name.lowercase()}|${al.artist.orEmpty().lowercase()}"
                        put(key, buildJsonObject {
                            put("name", al.name)
                            al.artist?.takeIf { it.isNotBlank() }?.let { put("artist", it) }
                            al.thumb?.takeIf { it.isNotBlank() }?.let { put("thumb", it) }
                            put("ms", al.ms)
                            put("plays", al.plays)
                        })
                    }
                })
                put("hours", buildJsonArray {
                    for (i in 0 until 24) add(JsonPrimitive(b.hours.getOrNull(i) ?: 0L))
                })
                put("days", buildJsonObject {
                    b.days.entries.sortedBy { it.key }.forEach { (d, ms) -> put(d, ms) }
                })
            }
        }

    private fun Song.toSyncedTrack(addedAt: Long): SyncedTrackRecord =
        SyncedTrackRecord(
            id = song.id,
            title = song.title,
            artist = artists.joinToString(", ") { it.name },
            thumb = sanitizeHttpsUrl(song.thumbnailUrl.orEmpty()),
            duration = song.duration.coerceAtLeast(0),
            album = song.albumName ?: album?.title,
            explicit = song.explicit,
            addedAt = addedAt,
        )

    private fun SyncedTrackRecord.toMediaMetadata(liked: Boolean, likedDate: LocalDateTime?): MediaMetadata =
        MediaMetadata(
            id = id,
            title = title,
            artists = artist.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { MediaMetadata.Artist(id = null, name = it) },
            duration = duration,
            thumbnailUrl = thumb.ifBlank { null },
            album = album?.let { MediaMetadata.Album(id = "album_$id", title = it) },
            explicit = explicit,
            liked = liked,
            likedDate = likedDate,
            inLibrary = if (liked) likedDate ?: LocalDateTime.now() else null,
        )

    private fun sanitizeHttpsUrl(url: String): String =
        if (url.startsWith("https://") || url.startsWith("http://")) url else ""

    private fun LocalDateTime.toEpochMillis(): Long =
        atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun Long.toLocalDateTimeOr(fallback: LocalDateTime): LocalDateTime =
        if (this > 0L) LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault()) else fallback

    private fun normalizeEpochMillis(rawMs: Long, nowMs: Long, fallback: Long): Long {
        if (rawMs <= 0L) return fallback
        // Recover timestamps written earlier when local wall-clock time was mistakenly interpreted as UTC
        if (rawMs > nowMs + 120_000L) {
            val zoneOffsetMs = ZoneId.systemDefault().rules.getOffset(Instant.ofEpochMilli(nowMs)).totalSeconds * 1000L
            val shifted = if (zoneOffsetMs > 0L) rawMs - zoneOffsetMs else rawMs
            return minOf(shifted, nowMs).coerceAtLeast(1L)
        }
        return rawMs
    }

    private fun JsonObject.str(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return el.jsonPrimitive.contentOrNull
    }

    private fun timestampsMatch(a: String?, b: String?): Boolean {
        if (a == null && b == null) return true
        if (a == null || b == null) return false
        if (a == b) return true
        val msA = runCatching { Instant.parse(a).toEpochMilli() }.getOrNull()
        val msB = runCatching { Instant.parse(b).toEpochMilli() }.getOrNull()
        return msA != null && msB != null && msA == msB
    }

    private fun libraryDiffersFromRemote(
        remoteState: JsonObject?,
        merged: MergedLibraryState,
    ): Boolean {
        if (remoteState == null) return true
        val remoteLikedIds = parseTrackArray(remoteState["liked"]).map { it.id }
        if (remoteLikedIds != merged.liked.map { it.id }) return true

        val remoteHistoryIds = parseTrackArray(remoteState["history"]).map { it.id }
        if (remoteHistoryIds != merged.history.map { it.id }) return true

        val remotePlaylists = parsePlaylistArray(remoteState["playlists"])
        if (remotePlaylists.size != merged.playlists.size) return true
        val mergedById = merged.playlists.associateBy { it.id }
        for (rp in remotePlaylists) {
            val mp = mergedById[rp.id] ?: return true
            if (rp.name != mp.name) return true
            if (rp.tracks.map { it.id } != mp.tracks.map { it.id }) return true
        }
        return false
    }

    private fun replayDiffersFromRemote(
        remoteBuckets: List<JsonObject>,
        mergedBuckets: List<JsonObject>,
    ): Boolean {
        if (remoteBuckets.size != mergedBuckets.size) return true
        val rAgg = aggregateReplayTracks(remoteBuckets).associateBy { it.id }
        val mAgg = aggregateReplayTracks(mergedBuckets).associateBy { it.id }
        if (rAgg.keys != mAgg.keys) return true
        for ((id, m) in mAgg) {
            val r = rAgg[id] ?: return true
            if (m.ms != r.ms || m.plays != r.plays) return true
        }
        val rTyped = parseTypedReplayBuckets(remoteBuckets).associateBy { it.month }
        val mTyped = parseTypedReplayBuckets(mergedBuckets).associateBy { it.month }
        if (rTyped.keys != mTyped.keys) return true
        for ((month, mb) in mTyped) {
            val rb = rTyped[month] ?: return true
            if (mb.days != rb.days || mb.hours != rb.hours) return true
            if (mb.artists.size != rb.artists.size || mb.albums.size != rb.albums.size) return true
        }
        return false
    }

    private fun cleanMetaKey(raw: String): String =
        raw.replace(INVISIBLE_CHARS_RE, "").trim().lowercase()

    private fun parseArtistMetaCache(state: JsonObject?): Map<String, CloudArtistMetaRecord> {
        val byName = state?.get("byName") as? JsonObject ?: return emptyMap()
        val out = linkedMapOf<String, CloudArtistMetaRecord>()
        for ((rawKey, el) in byName) {
            val key = cleanMetaKey(rawKey)
            if (key.isBlank()) continue
            val obj = el as? JsonObject ?: continue
            val id = obj.str("id")?.takeIf { it.isNotBlank() } ?: continue
            val resolvedAt = obj["resolvedAt"]?.jsonPrimitive?.longOrNull ?: 0L
            val rec = CloudArtistMetaRecord(
                id = id,
                name = obj.str("name"),
                thumb = obj.str("thumb")?.let(::sanitizeHttpsUrl)?.takeIf { it.isNotBlank() },
                resolvedAt = resolvedAt,
            )
            val prev = out[key]
            if (prev == null || rec.resolvedAt > prev.resolvedAt) {
                out[key] = rec
            }
        }
        return out
    }

    private fun mergeArtistMetaMaps(
        existing: Map<String, CloudArtistMetaRecord>,
        remote: Map<String, CloudArtistMetaRecord>,
        localPending: Map<String, CloudArtistMetaRecord>,
    ): Map<String, CloudArtistMetaRecord> {
        val combined = linkedMapOf<String, CloudArtistMetaRecord>()
        for (source in listOf(existing, remote, localPending)) {
            for ((key, rec) in source) {
                val cur = combined[key]
                if (cur == null || rec.resolvedAt >= cur.resolvedAt) {
                    combined[key] = if (cur != null && rec.thumb.isNullOrBlank()) {
                        rec.copy(thumb = cur.thumb)
                    } else {
                        rec
                    }
                }
            }
        }
        if (combined.size <= MAX_ARTIST_META_ENTRIES) return combined
        return combined.entries
            .sortedByDescending { it.value.resolvedAt }
            .take(MAX_ARTIST_META_ENTRIES)
            .associate { it.key to it.value }
    }

    private fun buildArtistMetaEnvelope(map: Map<String, CloudArtistMetaRecord>): JsonObject =
        buildJsonObject {
            put("version", 1)
            put("state", buildJsonObject {
                put("byName", buildJsonObject {
                    map.entries
                        .sortedByDescending { it.value.resolvedAt }
                        .take(MAX_ARTIST_META_ENTRIES)
                        .forEach { (key, rec) ->
                            put(key, buildJsonObject {
                                put("id", rec.id)
                                rec.name?.let { put("name", it) }
                                put("thumb", rec.thumb.orEmpty())
                                put("resolvedAt", rec.resolvedAt)
                            })
                        }
                })
            })
        }

    companion object {
        private const val STORE_LIBRARY = "library"
        private const val STORE_LISTENING_HISTORY = "listening-history"
        private const val STORE_ARTIST_META = "artist-meta-cache"
        private const val PUSH_DEBOUNCE_MS = 1_000L
        private const val ECHO_GUARD_MS = 350L
        private const val LIVE_SYNC_POLL_MS = 4_000L
        private const val RESUME_SYNC_MIN_GAP_MS = 2_500L
        private const val MAX_HISTORY_SYNC = 200
        private const val MAX_PLAYLIST_SONGS_SYNC = 400
        private const val MAX_IMPORTED_EVENT_KEYS = 5_000
        private const val MAX_ARTIST_META_ENTRIES = 400
        private const val TOMBSTONE_LIMIT = 512
        private val INVISIBLE_CHARS_RE = Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2066-\\u2069\\uFEFF]")
        private val MANAGED_LIBRARY_KEYS = setOf("liked", "history", "playlists", "deletionSync")
    }
}
