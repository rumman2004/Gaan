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
import iad1tya.echo.music.utils.dataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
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

    private val _calMonthOffset = MutableStateFlow(0)
    val calMonthOffset: StateFlow<Int> = _calMonthOffset.asStateFlow()

    private val _selectedDayTip = MutableStateFlow<String?>(null)
    val selectedDayTip: StateFlow<String?> = _selectedDayTip.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val artistCache = ConcurrentHashMap<String, ResolvedArtistMeta>()
    private val _resolvedArtists = MutableStateFlow<Map<String, ResolvedArtistMeta>>(emptyMap())
    val resolvedArtists: StateFlow<Map<String, ResolvedArtistMeta>> = _resolvedArtists.asStateFlow()

    val syncStatus = supabaseSyncRepository.syncStatus

    init {
        if (supabaseAuthManager.session.value.isSignedInAccount) {
            viewModelScope.launch(Dispatchers.IO) {
                supabaseSyncRepository.syncNow(isNewAccount = false, force = false)
            }
        }
    }

    fun selectPeriod(next: ReplayPeriod) {
        _period.value = next
        _calMonthOffset.value = if (next == ReplayPeriod.LAST_MONTH) 1 else 0
        _selectedDayTip.value = null
    }

    fun stepCalendarMonth(delta: Int) {
        _calMonthOffset.value = (_calMonthOffset.value + delta).coerceIn(0, 35)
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

    private val allTimeReplayFlow: StateFlow<ReplaySummaryUi> = combine(
        supabaseSyncRepository.cloudReplayBuckets,
        database.events(),
        hideVideoFlow,
        _resolvedArtists,
    ) { buckets, events, hideVideos, artistMeta ->
        buildReplaySummary(
            period = ReplayPeriod.ALL,
            buckets = buckets,
            events = events,
            hideVideos = hideVideos,
            artistMeta = artistMeta,
        )
    }.stateIn(viewModelScope, SharingStarted.Lazily, ReplaySummaryUi(period = ReplayPeriod.ALL))

    val allTimeDays: StateFlow<Map<String, Long>> = allTimeReplayFlow
        .map { it.days }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyMap())

    val allTimeStats: StateFlow<ReplaySummaryUi> = allTimeReplayFlow

    val replaySummary: StateFlow<ReplaySummaryUi> = combine(
        _period,
        supabaseSyncRepository.cloudReplayBuckets,
        database.events(),
        hideVideoFlow,
        _resolvedArtists,
    ) { selectedPeriod, buckets, events, hideVideos, artistMeta ->
        buildReplaySummary(
            period = selectedPeriod,
            buckets = buckets,
            events = events,
            hideVideos = hideVideos,
            artistMeta = artistMeta,
        )
    }.stateIn(viewModelScope, SharingStarted.Lazily, ReplaySummaryUi(period = ReplayPeriod.MONTH))

    init {
        viewModelScope.launch {
            replaySummary.collect { summary ->
                val toResolve = summary.artists
                    .take(8)
                    .filter { ar ->
                        val cached = artistCache[ar.name.lowercase()]
                        (ar.thumb.isNullOrBlank() || ar.artistId.isNullOrBlank()) && cached == null
                    }
                if (toResolve.isEmpty()) return@collect

                toResolve.forEach { ar ->
                    resolveArtistInBackground(ar.name)
                }
            }
        }
    }

    private fun resolveArtistInBackground(name: String) {
        val key = name.lowercase()
        if (artistCache.containsKey(key)) return
        viewModelScope.launch(Dispatchers.IO) {
            val localArtist = runCatching { database.artistByName(name) }.getOrNull()
            if (localArtist != null && !localArtist.thumbnailUrl.isNullOrBlank()) {
                val meta = ResolvedArtistMeta(id = localArtist.id, thumb = localArtist.thumbnailUrl)
                artistCache[key] = meta
                _resolvedArtists.value = artistCache.toMap()
                return@launch
            }
            var foundMeta = ResolvedArtistMeta(id = localArtist?.id, thumb = localArtist?.thumbnailUrl)
            runCatching {
                YouTube.search(name, YouTube.SearchFilter.FILTER_ARTIST).onSuccess { res ->
                    val artistItem = res.items.filterIsInstance<ArtistItem>().firstOrNull()
                    if (artistItem != null) {
                        foundMeta = ResolvedArtistMeta(
                            id = foundMeta.id ?: artistItem.id,
                            thumb = foundMeta.thumb ?: artistItem.thumbnail,
                        )
                    }
                }
            }
            artistCache[key] = foundMeta
            _resolvedArtists.value = artistCache.toMap()
        }
    }

    private fun buildReplaySummary(
        period: ReplayPeriod,
        buckets: List<ReplayBucket>,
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
                val prev = today.minusMonths(1)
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
                val m = today.minusMonths(1).format(ymFmt)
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

        // Batch-imported sync events share the exact same second and/or aggregated multi-track playTime;
        // exclude them from day/hour histograms so synced totals never stack onto the import day.
        val tsCounts = filteredEvents.groupingBy { it.event.timestamp.withNano(0) }.eachCount()
        val liveLocalEvents = filteredEvents.filter { ev ->
            val batchCluster = (tsCounts[ev.event.timestamp.withNano(0)] ?: 0) >= 3
            !batchCluster && ev.event.playTime in 1L..900_000L
        }

        val localSongsById = HashMap<String, Song>()
        for (ev in events) {
            localSongsById.putIfAbsent(ev.song.id, ev.song)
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
            for ((dStr, ms) in localDays) {
                days[dStr] = maxOf(days[dStr] ?: 0L, ms)
            }
            for (h in 0 until 24) {
                hours[h] = maxOf(hours[h], localHours[h])
            }
            artistRawMap.putAll(localEventArtists)
            if (artistRawMap.isEmpty()) {
                for (s in songMap.values) {
                    val ak = s.artist.lowercase()
                    if (ak.isNotBlank()) {
                        val prev = artistRawMap[ak]
                        artistRawMap[ak] = prev?.copy(ms = prev.ms + s.ms, plays = prev.plays + s.plays)
                            ?: ReplayUiArtist(s.artist, ms = s.ms, plays = s.plays)
                    }
                }
            }
            albumMap.putAll(localEventAlbums)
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
            }
            for ((dStr, ms) in localDays) {
                if (!days.containsKey(dStr)) {
                    days[dStr] = ms
                }
            }
            if (hours.sum() == 0L) {
                for (h in 0 until 24) hours[h] = localHours[h]
            }
        }

        // Enrich all artists with resolved thumbs/IDs and apply credit splitting (same as Gaan iOS/Desktop)
        val enrichedArtists = artistRawMap.values.map { ar ->
            val resolved = artistMeta[ar.name.lowercase()]
            ar.copy(
                artistId = ar.artistId ?: resolved?.id,
                thumb = ar.thumb ?: resolved?.thumb,
            )
        }
        val creditedArtists = ReplayFormat.creditArtists(enrichedArtists)

        val sortedSongs = songMap.values.sortedWith(
            compareByDescending<ReplayUiSong> { it.ms }.thenByDescending { it.plays }
        )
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

        val (activeDaysCount, longestStreak) = ReplayFormat.streaks(days)
        val bestDayEntry = days.entries
            .filter { it.value > 0L }
            .maxByOrNull { it.value }
            ?.let { e ->
                runCatching { LocalDate.parse(e.key, isoFmt) to e.value }.getOrNull()
            }

        return ReplaySummaryUi(
            period = period,
            periodSubtitle = ReplayFormat.periodSubtitle(period, monthsSeen.toList(), today),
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
            longestStreak = longestStreak,
            peakHour = ReplayFormat.peakHour(hours.toList()),
            biggestDay = bestDayEntry,
        )
    }
}
