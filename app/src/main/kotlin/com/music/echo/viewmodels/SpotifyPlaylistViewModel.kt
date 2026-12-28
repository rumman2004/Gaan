package iad1tya.echo.music.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import iad1tya.echo.music.constants.PauseListenHistoryKey
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.db.entities.Event
import iad1tya.echo.music.extensions.toMediaItem
import iad1tya.echo.music.models.MediaMetadata
import iad1tya.echo.music.playback.PlayerConnection
import iad1tya.echo.music.playback.queues.ListQueue
import iad1tya.echo.music.spotify.LiveSpotifyPlaylistPayload
import iad1tya.echo.music.spotify.LiveSpotifyRepository
import iad1tya.echo.music.spotify.models.SpotifyTrack
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.net.URLDecoder
import java.time.LocalDateTime
import javax.inject.Inject

sealed interface SpotifyTrackMatchState {
    data object Matching : SpotifyTrackMatchState
    data class Matched(val metadata: MediaMetadata) : SpotifyTrackMatchState
    data object Unavailable : SpotifyTrackMatchState
}

data class SpotifyLiveTrackItem(
    val index: Int,
    val spotifyTrack: SpotifyTrack,
    val matchState: SpotifyTrackMatchState = SpotifyTrackMatchState.Matching,
)

@HiltViewModel
class SpotifyPlaylistViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    savedStateHandle: SavedStateHandle,
    private val repository: LiveSpotifyRepository,
    private val database: MusicDatabase,
) : ViewModel() {

    private val rawId: String = savedStateHandle.get<String>("playlistId").orEmpty()
    val playlistId: String = runCatching { URLDecoder.decode(rawId, "UTF-8") }.getOrDefault(rawId)

    private val _playlist = MutableStateFlow<LiveSpotifyPlaylistPayload?>(null)
    val playlist: StateFlow<LiveSpotifyPlaylistPayload?> = _playlist.asStateFlow()

    private val _tracks = MutableStateFlow<List<SpotifyLiveTrackItem>>(emptyList())
    val tracks: StateFlow<List<SpotifyLiveTrackItem>> = _tracks.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _resolvingIndex = MutableStateFlow<Int?>(null)
    val resolvingIndex: StateFlow<Int?> = _resolvingIndex.asStateFlow()

    private val _isRetryingUnavailable = MutableStateFlow(false)
    val isRetryingUnavailable: StateFlow<Boolean> = _isRetryingUnavailable.asStateFlow()

    private var matchingJob: Job? = null
    private var retryJob: Job? = null

    init {
        load()
    }

    fun load() {
        matchingJob?.cancel()
        retryJob?.cancel()
        _isRetryingUnavailable.value = false
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            repository.loadPlaylistTracks(playlistId).fold(
                onSuccess = { payload ->
                    _playlist.value = payload
                    val initialItems = payload.tracks.mapIndexed { idx, track ->
                        val cached = repository.getCachedMatch(track)
                        SpotifyLiveTrackItem(
                            index = idx,
                            spotifyTrack = track,
                            matchState = if (cached != null) {
                                SpotifyTrackMatchState.Matched(cached)
                            } else {
                                SpotifyTrackMatchState.Matching
                            },
                        )
                    }
                    _tracks.value = initialItems
                    _isLoading.value = false
                    startBackgroundMatching(payload.tracks, initialItems)
                },
                onFailure = { err ->
                    _isLoading.value = false
                    _error.value = err.message ?: "Couldn't load Spotify playlist."
                },
            )
        }
    }

    private fun startBackgroundMatching(
        spotifyTracks: List<SpotifyTrack>,
        initialItems: List<SpotifyLiveTrackItem>,
    ) {
        val pendingIndices = initialItems
            .filter { it.matchState !is SpotifyTrackMatchState.Matched }
            .map { it.index }
        if (pendingIndices.isEmpty()) return

        matchingJob?.cancel()
        matchingJob = viewModelScope.launch {
            val pendingTracks = pendingIndices.map { spotifyTracks[it] }
            repository.matchTracksConcurrently(pendingTracks) { localIdx, resolved ->
                val actualIdx = pendingIndices[localIdx]
                updateTrackMatch(actualIdx, resolved)
            }
        }
    }

    fun retryUnavailable() {
        if (_isRetryingUnavailable.value) return
        val current = _tracks.value
        val toRetry = current.filter { it.matchState is SpotifyTrackMatchState.Unavailable }
        if (toRetry.isEmpty()) return

        val updated = current.toMutableList()
        toRetry.forEach { item ->
            updated[item.index] = item.copy(matchState = SpotifyTrackMatchState.Matching)
        }
        _tracks.value = updated

        retryJob?.cancel()
        retryJob = viewModelScope.launch {
            _isRetryingUnavailable.value = true
            try {
                val tracksToMatch = toRetry.map { it.spotifyTrack }
                repository.matchTracksConcurrently(
                    tracks = tracksToMatch,
                    forceRefresh = true,
                ) { localIdx, resolved ->
                    updateTrackMatch(toRetry[localIdx].index, resolved)
                }
            } finally {
                _isRetryingUnavailable.value = false
            }
        }
    }

    private fun updateTrackMatch(index: Int, resolved: MediaMetadata?) {
        val current = _tracks.value.toMutableList()
        if (index !in current.indices) return
        val existing = current[index]
        current[index] = existing.copy(
            matchState = if (resolved != null) {
                SpotifyTrackMatchState.Matched(resolved)
            } else {
                SpotifyTrackMatchState.Unavailable
            },
        )
        _tracks.value = current
    }

    fun playAll(playerConnection: PlayerConnection, shuffle: Boolean = false) {
        val matched = _tracks.value.mapNotNull { (it.matchState as? SpotifyTrackMatchState.Matched)?.metadata }
        if (matched.isNotEmpty()) {
            val items = if (shuffle) matched.shuffled() else matched
            recordHistoryEvent(items.first())
            playerConnection.playQueue(
                ListQueue(
                    title = _playlist.value?.title ?: "Spotify",
                    items = items.map { it.toMediaItem() },
                    startIndex = 0,
                )
            )
            return
        }
        // Nothing matched yet: immediately resolve the first (or random) track and start playing
        val list = _tracks.value
        if (list.isEmpty()) return
        val pickIdx = if (shuffle) list.indices.random() else 0
        playTrackAt(pickIdx, playerConnection)
    }

    fun playTrackAt(index: Int, playerConnection: PlayerConnection) {
        val currentList = _tracks.value
        if (index !in currentList.indices) return
        val clicked = currentList[index]

        val matchedSoFar = currentList.mapNotNull { item ->
            val m = (item.matchState as? SpotifyTrackMatchState.Matched)?.metadata ?: return@mapNotNull null
            item.index to m
        }

        val alreadyMatched = (clicked.matchState as? SpotifyTrackMatchState.Matched)?.metadata
        if (alreadyMatched != null) {
            recordHistoryEvent(alreadyMatched)
            val queueItems = matchedSoFar.map { it.second }
            val startAt = matchedSoFar.indexOfFirst { it.first == index }.coerceAtLeast(0)
            playerConnection.playQueue(
                ListQueue(
                    title = _playlist.value?.title ?: "Spotify",
                    items = queueItems.map { it.toMediaItem() },
                    startIndex = startAt,
                )
            )
            return
        }

        // Priority on-demand resolve so the user can play (or retry an Unavailable track) immediately
        viewModelScope.launch {
            val wasUnavailable = clicked.matchState is SpotifyTrackMatchState.Unavailable
            if (wasUnavailable) {
                val current = _tracks.value.toMutableList()
                if (index in current.indices) {
                    current[index] = current[index].copy(matchState = SpotifyTrackMatchState.Matching)
                    _tracks.value = current
                }
            }
            _resolvingIndex.value = index
            val resolved = repository.matchTrack(
                track = clicked.spotifyTrack,
                forceRefresh = wasUnavailable,
                persistImmediately = true,
            )
            _resolvingIndex.value = null
            updateTrackMatch(index, resolved)
            if (resolved != null) {
                recordHistoryEvent(resolved)
                val refreshed = _tracks.value.mapNotNull { item ->
                    val m = (item.matchState as? SpotifyTrackMatchState.Matched)?.metadata ?: return@mapNotNull null
                    item.index to m
                }
                val queueItems = refreshed.map { it.second }
                val startAt = refreshed.indexOfFirst { it.first == index }.coerceAtLeast(0)
                playerConnection.playQueue(
                    ListQueue(
                        title = _playlist.value?.title ?: "Spotify",
                        items = (queueItems.ifEmpty { listOf(resolved) }).map { it.toMediaItem() },
                        startIndex = startAt.coerceAtMost((queueItems.size - 1).coerceAtLeast(0)),
                    )
                )
            }
        }
    }

    private fun recordHistoryEvent(metadata: MediaMetadata) {
        if (context.dataStore.get(PauseListenHistoryKey, false)) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                database.withTransaction {
                    if (getSongById(metadata.id) == null) {
                        insert(metadata)
                    }
                    insert(
                        Event(
                            songId = metadata.id,
                            timestamp = LocalDateTime.now(),
                            playTime = (metadata.duration.coerceAtLeast(1) * 1000L),
                        )
                    )
                }
            }
        }
    }

    fun saveToLocalLibrary(onSaved: (localPlaylistId: String, savedCount: Int) -> Unit) {
        val payload = _playlist.value ?: return
        val matched = _tracks.value.mapNotNull { (it.matchState as? SpotifyTrackMatchState.Matched)?.metadata }
        if (matched.isEmpty()) return
        viewModelScope.launch {
            val localId = repository.savePlaylistToLocalLibrary(
                title = payload.title,
                thumbnailUrl = payload.thumbnailUrl,
                tracks = matched,
            )
            onSaved(localId, matched.size)
        }
    }
}
