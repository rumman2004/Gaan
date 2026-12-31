package iad1tya.echo.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.ArtistItem
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import iad1tya.echo.music.constants.HideVideoSongsKey
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.db.entities.EventWithSong
import iad1tya.echo.music.db.entities.Song
import iad1tya.echo.music.stats.ReplayFormat
import iad1tya.echo.music.stats.ReplayPeriod
import iad1tya.echo.music.stats.ReplaySummaryUi
import iad1tya.echo.music.stats.ReplayUiAlbum
import iad1tya.echo.music.stats.ReplayUiArtist
import iad1tya.echo.music.stats.ReplayUiSong
import iad1tya.echo.music.supabase.ReplayBucket
import iad1tya.echo.music.supabase.SupabaseAuthManager
import iad1tya.echo.music.supabase.SupabaseSyncRepository
import iad1tya.echo.music.ui.utils.resize
import iad1tya.echo.music.utils.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

data class ResolvedArtistMeta(
    val id: String? = null,
    val thumb: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val database: MusicDatabase,
    private val supabaseAuthManager: SupabaseAuthManager,
    private val supabaseSyncRepository: SupabaseSyncRepository,
) : ViewModel() {

    private val _period = MutableStateFlow(ReplayPeriod.MONTH)
    val period: StateFlow<ReplayPeriod> = _period.asStateFlow()

    private val _archiveMonthOffset = MutableStateFlow(1)
    val archiveMonthOffset: StateFlow<Int> = _archiveMonthOffset.asStateFlow()

    private val _calMonthOffset = MutableStateFlow(0)
    val calMonthOffset: StateFlow<Int> = _calMonthOffset.asStateFlow()

    private val _selectedDayTip = MutableStateFlow<String?>(null)
    val selectedDayTip: StateFlow<String?> = _selectedDayTip.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val artistCache = ConcurrentHashMap<String, ResolvedArtistMeta>()
    private val artistInFlight = Collections.synchronizedSet(mutableSetOf<String>())
    private val deezerSemaphore = Semaphore(2)
    private val ytmFallbackSemaphore = Semaphore(2)
    private val artistPrefs by lazy {
        context.getSharedPreferences("replay_artist_meta_cache", Context.MODE_PRIVATE)
    }
    private val _resolvedArtists = MutableStateFlow<Map<String, ResolvedArtistMeta>>(loadCachedArtists())
    val resolvedArtists: StateFlow<Map<String, ResolvedArtistMeta>> = _resolvedArtists.asStateFlow()

    private fun loadCachedArtists(): Map<String, ResolvedArtistMeta> {
        val loaded = linkedMapOf<String, ResolvedArtistMeta>()
        runCatching {
            val raw = artistPrefs.getString("entries_v2", null) ?: return@runCatching
            val obj = JSONObject(raw)
            val now = System.currentTimeMillis()
            val ttlMs = 14L * 86_400_000L
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val item = obj.optJSONObject(k) ?: continue
                val at = item.optLong("at", 0L)
                if (now - at > ttlMs) continue
                val id = item.optString("id").takeIf { it.isNotBlank() }
                val thumb = item.optString("thumb").takeIf { it.isNotBlank() }
                if (thumb != null || id != null) {
                    val meta = ResolvedArtistMeta(id = id, thumb = thumb)
                    artistCache[k] = meta
                    loaded[k] = meta
                }
            }
        }
        return loaded
    }

    @Synchronized
    private fun persistArtistCache(key: String, meta: ResolvedArtistMeta) {
        if (meta.thumb.isNullOrBlank() && meta.id.isNullOrBlank()) return
        runCatching {
            val raw = artistPrefs.getString("entries_v2", null)
            val obj = if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
            obj.put(
                key,
                JSONObject().apply {
                    if (!meta.id.isNullOrBlank()) put("id", meta.id)
                    if (!meta.thumb.isNullOrBlank()) put("thumb", meta.thumb)
                    put("at", System.currentTimeMillis())
                },
            )
            artistPrefs.edit().putString("entries_v2", obj.toString()).apply()
        }
    }

    val syncStatus = supabaseSyncRepository.syncStatus

    init {
        viewModelScope.launch(Dispatchers.IO) {
            var lastUserId: String? = null
            supabaseAuthManager.session.collect { session ->
                if (session.isSignedInAccount && session.userId != null && session.userId != lastUserId) {
                    lastUserId = session.userId
                    supabaseSyncRepository.syncNow(isNewAccount = false, force = false)
                } else if (!session.isSignedInAccount) {
                    lastUserId = null
                }
            }
        }
    }

    fun selectPeriod(next: ReplayPeriod) {
        _period.value = next
        if (next == ReplayPeriod.LAST_MONTH) {
            _archiveMonthOffset.value = 1
            _calMonthOffset.value = 1
        } else {
            _calMonthOffset.value = 0
        }
        _selectedDayTip.value = null
    }

    fun stepArchiveMonth(delta: Int) {
        val maxBack = (oldestMonthOffset.value).coerceAtLeast(1)
        val next = (_archiveMonthOffset.value + delta).coerceIn(1, maxBack)
        _archiveMonthOffset.value = next
        _calMonthOffset.value = next
        _selectedDayTip.value = null
    }

    fun openArchiveMonth(monthOffset: Int) {
        val maxBack = (oldestMonthOffset.value).coerceAtLeast(monthOffset.coerceIn(1, 35))
        val target = monthOffset.coerceIn(1, maxBack.coerceAtLeast(1))
        _period.value = ReplayPeriod.LAST_MONTH
        _archiveMonthOffset.value = target
        _calMonthOffset.value = target
        _selectedDayTip.value = null
    }

    fun stepCalendarMonth(delta: Int) {
        val maxBack = maxOf(oldestMonthOffset.value, 1).coerceIn(1, 35)
        _calMonthOffset.value = (_calMonthOffset.value + delta).coerceIn(0, maxBack)
        _selectedDayTip.value = null
    }

    fun setSelectedDayTip(tip: String?) {
        _selectedDayTip.value = tip
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            _isRefreshing.value = true
            try {
                if (supabaseAuthManager.session.value.isSignedInAccount) {
                    supabaseSyncRepository.syncNow(isNewAccount = false, force = true)
                }
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    private val hideVideoFlow = context.dataStore.data
        .map { it[HideVideoSongsKey] ?: false }
        .distinctUntilChanged()

    private val cloudReplayAndCheckpoints = combine(
        supabaseSyncRepository.cloudReplayBuckets,
        supabaseSyncRepository.syncedReplayDays,
        supabaseSyncRepository.syncedReplayHours,
        supabaseSyncRepository.cloudImportedEventKeys,
        supabaseSyncRepository.cloudArtistMeta,
    ) { buckets, syncedDays, syncedHours, importedKeys, cloudArtists ->
        CloudReplayState(buckets, syncedDays, syncedHours, importedKeys, cloudArtists)
    }

    private data class CloudReplayState(
        val buckets: List<ReplayBucket>,
        val syncedDays: Map<String, Long>,
        val syncedHours: Map<String, Long>,
        val importedEventKeys: Set<String>,
        val cloudArtistMeta: Map<String, iad1tya.echo.music.supabase.CloudArtistMetaRecord>,
    )

    private val allTimeReplayFlow: StateFlow<ReplaySummaryUi> = combine(
        cloudReplayAndCheckpoints,
        database.events(),
        hideVideoFlow,
        _resolvedArtists,
    ) { cloudState, events, hideVideos, artistMeta ->
        buildReplaySummary(
            period = ReplayPeriod.ALL,
            buckets = cloudState.buckets,
            syncedDays = cloudState.syncedDays,
            syncedHours = cloudState.syncedHours,
            importedEventKeys = cloudState.importedEventKeys,
            cloudArtistMeta = cloudState.cloudArtistMeta,
            events = events,
            hideVideos = hideVideos,
            artistMeta = artistMeta,
        )
    }.stateIn(viewModelScope, SharingStarted.Lazily, ReplaySummaryUi(period = ReplayPeriod.ALL))

    val allTimeDays: StateFlow<Map<String, Long>> = allTimeReplayFlow
        .map { it.days }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

    val allTimeStats: StateFlow<ReplaySummaryUi> = allTimeReplayFlow

    val oldestMonthOffset: StateFlow<Int> = allTimeReplayFlow
        .map { summary ->
            val currentYm = YearMonth.now()
            val earliestFromMonths = summary.months
                .mapNotNull { runCatching { YearMonth.parse(it) }.getOrNull() }
                .minOrNull()
            val earliestFromDays = summary.days.entries
                .filter { it.value > 0L }
                .mapNotNull { runCatching { YearMonth.from(LocalDate.parse(it.key)) }.getOrNull() }
                .minOrNull()
            val earliest = listOfNotNull(earliestFromMonths, earliestFromDays).minOrNull()
            if (earliest == null || !earliest.isBefore(currentYm)) {
                1
            } else {
                val monthsBetween = ((currentYm.year - earliest.year) * 12 + (currentYm.monthValue - earliest.monthValue))
                monthsBetween.coerceIn(1, 35)
            }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, 1)

    val replaySummary: StateFlow<ReplaySummaryUi> = combine(
        _period,
        _archiveMonthOffset,
        cloudReplayAndCheckpoints,
        database.events(),
        hideVideoFlow,
        _resolvedArtists,
        allTimeDays,
    ) { args ->
        val selectedPeriod = args[0] as ReplayPeriod
        val archiveOffset = args[1] as Int
        val cloudState = args[2] as CloudReplayState
        @Suppress("UNCHECKED_CAST")
        val events = args[3] as List<EventWithSong>
        val hideVideos = args[4] as Boolean
        @Suppress("UNCHECKED_CAST")
        val artistMeta = args[5] as Map<String, ResolvedArtistMeta>
        @Suppress("UNCHECKED_CAST")
        val allDays = args[6] as Map<String, Long>

        val summary = buildReplaySummary(
            period = selectedPeriod,
            archiveMonthOffset = archiveOffset,
            buckets = cloudState.buckets,
            syncedDays = cloudState.syncedDays,
            syncedHours = cloudState.syncedHours,
            importedEventKeys = cloudState.importedEventKeys,
            cloudArtistMeta = cloudState.cloudArtistMeta,
            events = events,
            hideVideos = hideVideos,
            artistMeta = artistMeta,
        )
        if (selectedPeriod == ReplayPeriod.ALL) {
            summary
        } else if (allDays.isNotEmpty()) {
            val liveStreak = ReplayFormat.streakNow(allDays)
            summary.copy(
                currentStreak = liveStreak.current,
                streakActiveToday = liveStreak.activeToday,
                longestStreak = maxOf(summary.longestStreak, liveStreak.best),
            )
        } else {
            summary
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, ReplaySummaryUi(period = ReplayPeriod.MONTH))

    init {
        viewModelScope.launch {
            replaySummary.collect { summary ->
                val cloudArtists = supabaseSyncRepository.cloudArtistMeta.value
                val toResolve = summary.artists
                    .take(25)
                    .filter { ar ->
                        val cleanName = ReplayFormat.cleanArtistName(ar.name)
                        val key = cleanName.lowercase()
                        val cloudHit = cloudArtists[key]
                        val needsRealPortrait = ar.isFallbackThumb ||
                            ar.thumb.isNullOrBlank() ||
                            ar.artistId?.startsWith("UC") != true
                        cleanName.isNotBlank() &&
                            !artistCache.containsKey(key) &&
                            !artistInFlight.contains(key) &&
                            (cloudHit == null || cloudHit.thumb.isNullOrBlank()) &&
                            needsRealPortrait
                    }
                if (toResolve.isEmpty()) return@collect

                toResolve.forEach { ar ->
                    resolveArtistInBackground(ar.name, ar.artistId)
                }
            }
        }
    }

    private fun resolveArtistInBackground(rawName: String, knownArtistId: String?) {
        val name = ReplayFormat.cleanArtistName(rawName)
        if (name.isBlank()) return
        val key = name.lowercase()
        if (artistCache.containsKey(key) || !artistInFlight.add(key)) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // 1. Check Desktop/iOS synced `artist-meta-cache` from Supabase first
                val cloudHit = supabaseSyncRepository.cloudArtistMeta.value[key]
                if (cloudHit != null && !cloudHit.thumb.isNullOrBlank()) {
                    val meta = ResolvedArtistMeta(id = cloudHit.id, thumb = cloudHit.thumb)
                    artistCache[key] = meta
                    persistArtistCache(key, meta)
                    _resolvedArtists.value = artistCache.toMap()
                    return@launch
                }

                // 2. Check Room ArtistEntity (case-insensitive) only when it has a real UC... YouTube channel ID
                val localArtist = runCatching { database.artistByName(name) }.getOrNull()
                val localUcId = localArtist?.id?.takeIf { it.startsWith("UC") }
                var foundId = cloudHit?.id ?: localUcId ?: knownArtistId?.takeIf { it.startsWith("UC") }
                var foundThumb = localArtist?.thumbnailUrl?.takeIf { localUcId != null && it.isNotBlank() }

                if (foundThumb != null && foundId != null) {
                    val meta = ResolvedArtistMeta(id = foundId, thumb = foundThumb)
                    artistCache[key] = meta
                    persistArtistCache(key, meta)
                    _resolvedArtists.value = artistCache.toMap()
                    return@launch
                }

                // 3. Direct YTM channel lookup if we already have a UC... ID
                if (foundThumb.isNullOrBlank() && foundId != null && foundId.startsWith("UC")) {
                    ytmFallbackSemaphore.withPermit {
                        YouTube.artist(foundId).onSuccess { artistPage ->
                            val rawPic = artistPage.artist.thumbnail
                            if (!rawPic.isNullOrBlank()) {
                                foundThumb = rawPic.resize(544, 544)
                                if (localArtist != null) {
                                    runCatching { database.update(localArtist, artistPage) }
                                }
                            }
                        }
                        delay(150)
                    }
                }

                // 4. YouTube Music artist search FIRST (matches Desktop `resolveArtistMeta` accuracy)
                if (foundThumb.isNullOrBlank() || foundId.isNullOrBlank()) {
                    ytmFallbackSemaphore.withPermit {
                        YouTube.search(name, YouTube.SearchFilter.FILTER_ARTIST).onSuccess { res ->
                            val artists = res.items.filterIsInstance<ArtistItem>()
                            val bestMatch = artists.firstOrNull {
                                ReplayFormat.cleanArtistName(it.title).equals(name, ignoreCase = true)
                            } ?: artists.firstOrNull {
                                val t = ReplayFormat.cleanArtistName(it.title)
                                t.contains(name, ignoreCase = true) || name.contains(t, ignoreCase = true)
                            } ?: artists.firstOrNull()
                            if (bestMatch != null) {
                                foundId = foundId ?: bestMatch.id
                                if (foundThumb.isNullOrBlank()) {
                                    foundThumb = bestMatch.thumbnail?.takeIf { it.isNotBlank() }?.resize(544, 544)
                                }
                                if (foundThumb != null) {
                                    supabaseSyncRepository.cacheCloudArtistMeta(
                                        rawName = name,
                                        id = bestMatch.id,
                                        displayName = bestMatch.title,
                                        thumb = foundThumb,
                                    )
                                }
                            }
                        }
                        delay(200)
                    }
                }

                // 5. Strict exact-name Deezer fallback ONLY when YouTube Music returned no photo
                if (foundThumb.isNullOrBlank()) {
                    deezerSemaphore.withPermit {
                        foundThumb = fetchDeezerArtistThumb(name)
                    }
                }

                val resolved = ResolvedArtistMeta(id = foundId, thumb = foundThumb)
                artistCache[key] = resolved
                if (!resolved.thumb.isNullOrBlank()) {
                    persistArtistCache(key, resolved)
                    if (localArtist != null && localArtist.thumbnailUrl.isNullOrBlank()) {
                        runCatching { database.update(localArtist.copy(thumbnailUrl = resolved.thumb)) }
                    }
                }
                _resolvedArtists.value = artistCache.toMap()
            } finally {
                artistInFlight.remove(key)
            }
        }
    }

    private fun fetchDeezerArtistThumb(artistName: String): String? = runCatching {
        val encoded = URLEncoder.encode(artistName, "UTF-8")
        val conn = (URL("https://api.deezer.com/search/artist?q=$encoded&limit=5").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5_000
            readTimeout = 5_000
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (conn.responseCode !in 200..299) return@runCatching null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val data = JSONObject(body).optJSONArray("data") ?: return@runCatching null
            val normQuery = artistName.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")
            for (i in 0 until data.length()) {
                val obj = data.optJSONObject(i) ?: continue
                val candidateName = obj.optString("name").trim()
                val normCand = candidateName.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")
                val pic = obj.optString("picture_big")
                    .ifBlank { obj.optString("picture_medium") }
                    .ifBlank { obj.optString("picture_xl") }
                if (pic.isBlank() || pic.contains("/artist//")) continue
                if (normCand == normQuery) {
                    return@runCatching pic
                }
            }
            null
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    private fun buildReplaySummary(
        period: ReplayPeriod,
        archiveMonthOffset: Int = 1,
        buckets: List<ReplayBucket>,
        syncedDays: Map<String, Long>,
        syncedHours: Map<String, Long>,
        importedEventKeys: Set<String>,
        cloudArtistMeta: Map<String, iad1tya.echo.music.supabase.CloudArtistMetaRecord>,
        events: List<EventWithSong>,
        hideVideos: Boolean,
        artistMeta: Map<String, ResolvedArtistMeta>,
    ): ReplaySummaryUi {
        val today = LocalDate.now()
        val ymFmt = DateTimeFormatter.ofPattern("yyyy-MM")
        val isoFmt = DateTimeFormatter.ISO_LOCAL_DATE

        val (fromDate, toDate) = when (period) {
            ReplayPeriod.WEEK -> today.minusDays(6) to today
            ReplayPeriod.MONTH -> today.withDayOfMonth(1) to today
            ReplayPeriod.LAST_MONTH -> {
                val prev = today.minusMonths(archiveMonthOffset.coerceAtLeast(1).toLong())
                prev.withDayOfMonth(1) to prev.withDayOfMonth(prev.lengthOfMonth())
            }
            ReplayPeriod.YEAR -> today.withDayOfYear(1) to today
            ReplayPeriod.ALL -> LocalDate.of(2000, 1, 1) to today
        }

        val matchingBuckets = when (period) {
            ReplayPeriod.WEEK -> {
                val monthsSet = setOf(fromDate.format(ymFmt), toDate.format(ymFmt))
                buckets.filter { it.month in monthsSet }
            }
            ReplayPeriod.MONTH -> {
                val m = today.format(ymFmt)
                buckets.filter { it.month == m }
            }
            ReplayPeriod.LAST_MONTH -> {
                val m = today.minusMonths(archiveMonthOffset.coerceAtLeast(1).toLong()).format(ymFmt)
                buckets.filter { it.month == m }
            }
            ReplayPeriod.YEAR -> {
                val y = "${today.year}-"
                buckets.filter { it.month.startsWith(y) }
            }
            ReplayPeriod.ALL -> buckets
        }

        val filteredEvents = events.filter { ev ->
            val d = ev.event.timestamp.toLocalDate()
            !d.isBefore(fromDate) && !d.isAfter(toDate) &&
                (!hideVideos || !ev.song.song.isVideo)
        }

        // Batch-imported sync events and recorded cloud-imported timestamps are already in cloudReplayBuckets;
        // exclude them here so synced listening never stacks onto local Android stats or inflates today.
        val tsCounts = filteredEvents.groupingBy { it.event.timestamp.withNano(0) }.eachCount()
        val liveLocalEvents = filteredEvents.filter { ev ->
            val epochMs = ev.event.timestamp.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val eventKey = "${ev.song.id}@$epochMs"
            if (eventKey in importedEventKeys) return@filter false
            val batchCluster = (tsCounts[ev.event.timestamp.withNano(0)] ?: 0) >= 3
            val maxEventMs = maxOf(
                900_000L,
                ev.song.song.duration.toLong().coerceAtLeast(0L) * 1000L + 60_000L,
            ).coerceAtMost(7_200_000L)
            !batchCluster && ev.event.playTime in 1L..maxEventMs
        }

        val localSongsById = HashMap<String, Song>()
        val localArtistByName = linkedMapOf<String, ResolvedArtistMeta>()
        for (ev in events) {
            localSongsById.putIfAbsent(ev.song.id, ev.song)
            for (ar in ev.song.artists) {
                val ak = ReplayFormat.cleanArtistName(ar.name).lowercase()
                val prev = localArtistByName[ak]
                localArtistByName[ak] = ResolvedArtistMeta(
                    id = prev?.id ?: ar.id,
                    thumb = prev?.thumb ?: ar.thumbnailUrl,
                )
            }
        }

        // Accumulate cloud buckets for non-WEEK periods cleanly
        val songMap = linkedMapOf<String, ReplayUiSong>()
        val artistRawMap = linkedMapOf<String, ReplayUiArtist>()
        val albumMap = linkedMapOf<String, ReplayUiAlbum>()
        val hours = LongArray(24)
        val days = linkedMapOf<String, Long>()
        val monthsSeen = LinkedHashSet<String>()

        var cloudTotalMs = 0L
        var cloudPlays = 0L

        if (period != ReplayPeriod.WEEK) {
            for (b in matchingBuckets) {
                monthsSeen += b.month
                for (t in b.tracks) {
                    val local = localSongsById[t.id]
                    if (hideVideos && local?.song?.isVideo == true) continue
                    val prev = songMap[t.id]
                    songMap[t.id] = if (prev == null) {
                        ReplayUiSong(
                            id = t.id,
                            title = t.title,
                            artist = t.artist.ifBlank { local?.artists?.joinToString(", ") { it.name }.orEmpty() },
                            thumb = t.thumb.ifBlank { local?.song?.thumbnailUrl.orEmpty() }.ifBlank { null },
                            albumName = local?.song?.albumName ?: local?.album?.title,
                            durationSec = local?.song?.duration ?: 0,
                            ms = t.ms,
                            plays = t.plays,
                            localSong = local,
                        )
                    } else {
                        prev.copy(
                            thumb = prev.thumb ?: t.thumb.ifBlank { null },
                            ms = prev.ms + t.ms,
                            plays = prev.plays + t.plays,
                        )
                    }
                    cloudTotalMs += t.ms
                    cloudPlays += t.plays
                }
                for (ar in b.artists) {
                    val k = ar.name.lowercase()
                    val prev = artistRawMap[k]
                    val resolved = artistMeta[k]
                    artistRawMap[k] = if (prev == null) {
                        ReplayUiArtist(
                            name = ar.name,
                            artistId = resolved?.id,
                            thumb = ar.thumb ?: resolved?.thumb,
                            ms = ar.ms,
                            plays = ar.plays,
                        )
                    } else {
                        prev.copy(
                            artistId = prev.artistId ?: resolved?.id,
                            thumb = prev.thumb ?: ar.thumb ?: resolved?.thumb,
                            ms = prev.ms + ar.ms,
                            plays = prev.plays + ar.plays,
                        )
                    }
                }
                for (al in b.albums) {
                    val k = "${al.name.lowercase()}|${al.artist.orEmpty().lowercase()}"
                    val prev = albumMap[k]
                    albumMap[k] = if (prev == null) {
                        ReplayUiAlbum(
                            name = al.name,
                            artist = al.artist.orEmpty(),
                            thumb = al.thumb,
                            ms = al.ms,
                            plays = al.plays,
                        )
                    } else {
                        prev.copy(
                            thumb = prev.thumb ?: al.thumb,
                            ms = prev.ms + al.ms,
                            plays = prev.plays + al.plays,
                        )
                    }
                }
                for (h in 0 until 24) {
                    hours[h] += b.hours.getOrNull(h) ?: 0L
                }
                for ((dayStr, ms) in b.days) {
                    if (ms > 0L) days[dayStr] = (days[dayStr] ?: 0L) + ms
                }
            }
        }

        // Fold local Room events for WEEK (7-day journal) or when cloud buckets don't yet have these plays
        val localEventSongs = linkedMapOf<String, ReplayUiSong>()
        val localEventArtists = linkedMapOf<String, ReplayUiArtist>()
        val localEventAlbums = linkedMapOf<String, ReplayUiAlbum>()
        val localHours = LongArray(24)
        val localDays = linkedMapOf<String, Long>()
        var localTotalMs = 0L
        var localPlays = 0L

        for (ev in liveLocalEvents) {
            val s = ev.song
            val playMs = ev.event.playTime.coerceAtLeast(30_000L)
            val ts = ev.event.timestamp
            val dayStr = ts.toLocalDate().format(isoFmt)
            monthsSeen += ts.format(ymFmt)

            localTotalMs += playMs
            localPlays += 1L
            localHours[ts.hour.coerceIn(0, 23)] += playMs
            localDays[dayStr] = (localDays[dayStr] ?: 0L) + playMs

            val prevSong = localEventSongs[s.id]
            val artistStr = s.artists.joinToString(", ") { it.name }
            localEventSongs[s.id] = if (prevSong == null) {
                ReplayUiSong(
                    id = s.id,
                    title = s.song.title,
                    artist = artistStr,
                    thumb = s.song.thumbnailUrl,
                    albumName = s.song.albumName ?: s.album?.title,
                    durationSec = s.song.duration,
                    ms = playMs,
                    plays = 1L,
                    localSong = s,
                )
            } else {
                prevSong.copy(ms = prevSong.ms + playMs, plays = prevSong.plays + 1L)
            }

            for (ar in s.artists) {
                val ak = ar.name.lowercase()
                val resolved = artistMeta[ak]
                val prevA = localEventArtists[ak]
                localEventArtists[ak] = if (prevA == null) {
                    ReplayUiArtist(
                        name = ar.name,
                        artistId = ar.id,
                        thumb = ar.thumbnailUrl ?: resolved?.thumb,
                        ms = playMs,
                        plays = 1L,
                    )
                } else {
                    prevA.copy(
                        artistId = prevA.artistId ?: ar.id,
                        thumb = prevA.thumb ?: ar.thumbnailUrl ?: resolved?.thumb,
                        ms = prevA.ms + playMs,
                        plays = prevA.plays + 1L,
                    )
                }
            }

            val albumTitle = s.album?.title ?: s.song.albumName
            if (!albumTitle.isNullOrBlank()) {
                val alk = "${albumTitle.lowercase()}|${artistStr.lowercase()}"
                val prevAl = localEventAlbums[alk]
                localEventAlbums[alk] = if (prevAl == null) {
                    ReplayUiAlbum(
                        name = albumTitle,
                        artist = artistStr,
                        albumId = s.album?.id,
                        thumb = s.album?.thumbnailUrl ?: s.song.thumbnailUrl,
                        ms = playMs,
                        plays = 1L,
                    )
                } else {
                    prevAl.copy(ms = prevAl.ms + playMs, plays = prevAl.plays + 1L)
                }
            }
        }

        if (period == ReplayPeriod.WEEK) {
            // Merge 7-day local events + any cloud tracks played in the last 7 days
            val startOf7DaysMs = fromDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            songMap.putAll(localEventSongs)
            for (b in matchingBuckets) {
                for (t in b.tracks) {
                    if (t.lastAt >= startOf7DaysMs) {
                        val local = localSongsById[t.id]
                        if (hideVideos && local?.song?.isVideo == true) continue
                        val prev = songMap[t.id]
                        if (prev == null || t.ms > prev.ms) {
                            songMap[t.id] = ReplayUiSong(
                                id = t.id,
                                title = t.title,
                                artist = t.artist,
                                thumb = t.thumb.ifBlank { local?.song?.thumbnailUrl.orEmpty() }.ifBlank { null },
                                albumName = local?.song?.albumName ?: local?.album?.title,
                                durationSec = local?.song?.duration ?: 0,
                                ms = maxOf(prev?.ms ?: 0L, t.ms),
                                plays = maxOf(prev?.plays ?: 0L, t.plays),
                                localSong = local,
                            )
                        }
                    }
                }
                for ((dStr, ms) in b.days) {
                    val d = runCatching { LocalDate.parse(dStr, isoFmt) }.getOrNull() ?: continue
                    if (!d.isBefore(fromDate) && !d.isAfter(toDate)) {
                        days[dStr] = maxOf(days[dStr] ?: 0L, ms)
                    }
                }
                for (h in 0 until 24) {
                    hours[h] = maxOf(hours[h], b.hours.getOrNull(h) ?: 0L)
                }
            }
            for ((dStr, localMs) in localDays) {
                val syncedMs = syncedDays[dStr] ?: 0L
                val unpushedMs = (localMs - syncedMs).coerceAtLeast(0L)
                val cloudMs = days[dStr] ?: 0L
                val combinedMs = if (cloudMs > 0L) cloudMs + unpushedMs else maxOf(localMs, cloudMs)
                if (combinedMs > 0L) {
                    days[dStr] = combinedMs
                }
            }
            for (h in 0 until 24) hours[h] = maxOf(hours[h], localHours[h])
            artistRawMap.putAll(localEventArtists)
            for (s in songMap.values) {
                if (localEventSongs.containsKey(s.id)) continue
                val ak = s.artist.lowercase()
                if (ak.isNotBlank()) {
                    val prev = artistRawMap[ak]
                    val resolved = artistMeta[ak]
                    artistRawMap[ak] = prev?.copy(
                        ms = maxOf(prev.ms, s.ms),
                        plays = maxOf(prev.plays, s.plays),
                        artistId = prev.artistId ?: resolved?.id,
                        thumb = prev.thumb ?: resolved?.thumb,
                    ) ?: ReplayUiArtist(
                        name = s.artist,
                        artistId = resolved?.id,
                        thumb = resolved?.thumb,
                        ms = s.ms,
                        plays = s.plays,
                    )
                }
            }
            albumMap.putAll(localEventAlbums)
            for (s in songMap.values) {
                if (localEventSongs.containsKey(s.id)) continue
                val albumTitle = s.albumName?.takeIf { it.isNotBlank() } ?: continue
                val alk = "${albumTitle.lowercase()}|${s.artist.lowercase()}"
                if (!albumMap.containsKey(alk)) {
                    albumMap[alk] = ReplayUiAlbum(
                        name = albumTitle,
                        artist = s.artist,
                        thumb = s.thumb,
                        ms = s.ms,
                        plays = s.plays,
                    )
                }
            }
        } else {
            // Merge local Room events into cloud buckets without inflating duplicate tracks
            for ((id, lSong) in localEventSongs) {
                val cSong = songMap[id]
                if (cSong == null || lSong.ms > cSong.ms) {
                    songMap[id] = lSong.copy(
                        ms = maxOf(cSong?.ms ?: 0L, lSong.ms),
                        plays = maxOf(cSong?.plays ?: 0L, lSong.plays),
                        thumb = lSong.thumb ?: cSong?.thumb,
                    )
                }
            }
            if (artistRawMap.isEmpty()) {
                artistRawMap.putAll(localEventArtists)
            } else {
                for ((ak, lArt) in localEventArtists) {
                    val cArt = artistRawMap[ak]
                    if (cArt == null) artistRawMap[ak] = lArt
                    else if (lArt.ms > cArt.ms) {
                        artistRawMap[ak] = cArt.copy(
                            ms = lArt.ms,
                            plays = maxOf(cArt.plays, lArt.plays),
                            artistId = cArt.artistId ?: lArt.artistId,
                            thumb = cArt.thumb ?: lArt.thumb,
                        )
                    } else if (cArt.artistId == null || cArt.thumb == null) {
                        artistRawMap[ak] = cArt.copy(
                            artistId = cArt.artistId ?: lArt.artistId,
                            thumb = cArt.thumb ?: lArt.thumb,
                        )
                    }
                }
            }
            if (albumMap.isEmpty()) {
                albumMap.putAll(localEventAlbums)
            } else {
                for ((alk, lAl) in localEventAlbums) {
                    val cAl = albumMap[alk]
                    if (cAl == null) {
                        albumMap[alk] = lAl
                    } else {
                        albumMap[alk] = cAl.copy(
                            ms = maxOf(cAl.ms, lAl.ms),
                            plays = maxOf(cAl.plays, lAl.plays),
                            albumId = cAl.albumId ?: lAl.albumId,
                            thumb = cAl.thumb ?: lAl.thumb,
                        )
                    }
                }
            }
            // Combine cloud days (Desktop + iOS + synced Android) with any unpushed local Android listening today
            for ((dStr, localMs) in localDays) {
                val syncedMs = syncedDays[dStr] ?: 0L
                val unpushedMs = (localMs - syncedMs).coerceAtLeast(0L)
                val cloudMs = days[dStr] ?: 0L
                val combinedMs = if (cloudMs > 0L) cloudMs + unpushedMs else localMs
                if (combinedMs > 0L) {
                    days[dStr] = combinedMs
                }
            }
            val periodMonthPrefix = when (period) {
                ReplayPeriod.MONTH -> today.format(ymFmt)
                ReplayPeriod.LAST_MONTH -> today.minusMonths(archiveMonthOffset.coerceAtLeast(1).toLong()).format(ymFmt)
                else -> null
            }
            if (hours.sum() == 0L) {
                for (h in 0 until 24) hours[h] = localHours[h]
            } else if (periodMonthPrefix != null) {
                for (h in 0 until 24) {
                    val syncedH = syncedHours["$periodMonthPrefix:$h"] ?: 0L
                    val unpushedH = (localHours[h] - syncedH).coerceAtLeast(0L)
                    hours[h] += unpushedH
                }
            } else {
                val unpushedByHour = LongArray(24)
                val localByMonthHour = HashMap<String, Long>()
                for (ev in liveLocalEvents) {
                    val key = "${ev.event.timestamp.format(ymFmt)}:${ev.event.timestamp.hour.coerceIn(0, 23)}"
                    val playMs = ev.event.playTime.coerceAtLeast(30_000L)
                    localByMonthHour[key] = (localByMonthHour[key] ?: 0L) + playMs
                }
                for ((key, localMs) in localByMonthHour) {
                    val h = key.substringAfter(':').toIntOrNull()?.coerceIn(0, 23) ?: continue
                    val syncedH = syncedHours[key] ?: 0L
                    unpushedByHour[h] += (localMs - syncedH).coerceAtLeast(0L)
                }
                for (h in 0 until 24) {
                    hours[h] += unpushedByHour[h]
                }
            }
        }

        val sortedSongs = songMap.values.sortedWith(
            compareByDescending<ReplayUiSong> { it.ms }.thenByDescending { it.plays }
        )
        val songFallbackThumbByArtist = linkedMapOf<String, String>()
        for (song in sortedSongs) {
            val thumb = song.thumb?.takeIf { it.isNotBlank() } ?: continue
            for (name in ReplayFormat.creditNames(song.artist)) {
                songFallbackThumbByArtist.putIfAbsent(name.lowercase(), thumb)
            }
        }

        // Split collab credits first, THEN enrich each credited artist with Desktop/cloud artist-meta-cache + YTM profile metadata
        val creditedArtists = ReplayFormat.creditArtists(artistRawMap.values.toList()).map { ar ->
            val key = ar.name.lowercase()
            val cloudMeta = cloudArtistMeta[key]
            val resolved = artistMeta[key]
            val localMeta = localArtistByName[key]
            val realId = resolved?.id
                ?: cloudMeta?.id
                ?: ar.artistId
                ?: localMeta?.id
            val realThumb = resolved?.thumb?.takeIf { it.isNotBlank() }
                ?: cloudMeta?.thumb?.takeIf { it.isNotBlank() }
                ?: ar.thumb?.takeIf { it.isNotBlank() }
                ?: localMeta?.thumb?.takeIf { it.isNotBlank() && localMeta.id?.startsWith("UC") == true }
            val effectiveThumb = realThumb ?: songFallbackThumbByArtist[key]
            ar.copy(
                artistId = realId,
                thumb = effectiveThumb,
                isFallbackThumb = realThumb == null,
            )
        }
        val sortedAlbums = albumMap.values.sortedWith(
            compareByDescending<ReplayUiAlbum> { it.ms }.thenByDescending { it.plays }
        )

        val effectiveTotalMs = maxOf(
            days.values.sum(),
            sortedSongs.sumOf { it.ms },
            cloudTotalMs,
            localTotalMs,
        )
        val effectivePlays = maxOf(
            sortedSongs.sumOf { it.plays },
            cloudPlays,
            localPlays,
        )

        val (activeDaysCount, _) = ReplayFormat.streaks(days)
        val streakStatus = ReplayFormat.streakNow(days, today)
        val bestDayEntry = days.entries
            .filter { it.value > 0L }
            .maxByOrNull { it.value }
            ?.let { e ->
                runCatching { LocalDate.parse(e.key, isoFmt) to e.value }.getOrNull()
            }

        return ReplaySummaryUi(
            period = period,
            periodSubtitle = ReplayFormat.periodSubtitle(period, monthsSeen.toList(), today, archiveMonthOffset),
            totalMs = effectiveTotalMs,
            plays = effectivePlays,
            songs = sortedSongs,
            artists = creditedArtists,
            albums = sortedAlbums,
            hours = hours.toList(),
            days = days,
            months = monthsSeen.toList().sorted(),
            uniqueSongs = sortedSongs.size,
            uniqueArtists = creditedArtists.size,
            uniqueAlbums = sortedAlbums.size,
            activeDays = activeDaysCount,
            longestStreak = streakStatus.best,
            currentStreak = streakStatus.current,
            streakActiveToday = streakStatus.activeToday,
            peakHour = ReplayFormat.peakHour(hours.toList()),
            biggestDay = bestDayEntry,
        )
    }
}
