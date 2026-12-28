

package iad1tya.echo.music.viewmodels

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.music.innertube.YouTube
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.filterExplicit
import com.music.innertube.models.filterVideoSongs
import com.music.innertube.models.filterYoutubeShorts
import com.music.innertube.pages.ArtistPage
import iad1tya.echo.music.constants.HideExplicitKey
import iad1tya.echo.music.constants.HideVideoSongsKey
import iad1tya.echo.music.constants.HideYoutubeShortsKey
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.extensions.filterExplicit
import iad1tya.echo.music.extensions.filterExplicitAlbums
import iad1tya.echo.music.stats.ReplayFormat
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.get
import iad1tya.echo.music.utils.reportException
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.inject.Inject
import iad1tya.echo.music.extensions.filterVideoSongs as filterVideoSongsLocal
import iad1tya.echo.music.artistvideo.ArtistVideoCanvasProvider

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ArtistViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: MusicDatabase,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val rawArtistArg = savedStateHandle.get<String>("artistId")!!
    private val isNameRoute = rawArtistArg.startsWith("name_")
    private val activeArtistIdFlow = MutableStateFlow(rawArtistArg)

    var artistId by mutableStateOf(rawArtistArg)
        private set
    var resolvedArtistName by mutableStateOf(
        if (isNameRoute) ReplayFormat.cleanArtistName(Uri.decode(rawArtistArg.removePrefix("name_"))) else null
    )
        private set
    var resolvedFallbackThumb by mutableStateOf<String?>(null)
        private set
    var artistNotFound by mutableStateOf(false)
        private set
    var artistPage by mutableStateOf<ArtistPage?>(null)
    
    private val _artistVideoUrl = MutableStateFlow<String?>(null)
    val artistVideoUrl: StateFlow<String?> = _artistVideoUrl

    private val _artistVideoSong = MutableStateFlow<com.music.innertube.models.SongItem?>(null)
    val artistVideoSong: StateFlow<com.music.innertube.models.SongItem?> = _artistVideoSong
    
    val libraryArtist = activeArtistIdFlow
        .flatMapLatest { id -> database.artist(id) }
        .stateIn(viewModelScope, SharingStarted.Lazily, null)
    val librarySongs = combine(
        activeArtistIdFlow,
        context.dataStore.data
            .map { (it[HideExplicitKey] ?: false) to (it[HideVideoSongsKey] ?: false) }
            .distinctUntilChanged(),
    ) { id, prefs -> id to prefs }
        .flatMapLatest { (id, prefs) ->
            database.artistSongsPreview(id).map {
                it.filterExplicit(prefs.first).filterVideoSongsLocal(prefs.second)
            }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
    val libraryAlbums = combine(
        activeArtistIdFlow,
        context.dataStore.data
            .map { it[HideExplicitKey] ?: false }
            .distinctUntilChanged(),
    ) { id, hideExplicit -> id to hideExplicit }
        .flatMapLatest { (id, hideExplicit) ->
            database.artistAlbumsPreview(id).map { it.filterExplicitAlbums(hideExplicit) }
        }
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    init {
        
        viewModelScope.launch {
            context.dataStore.data
                .map {
                    Triple(
                        it[HideExplicitKey] ?: false,
                        it[HideVideoSongsKey] ?: false,
                        it[HideYoutubeShortsKey] ?: false
                    )
                }
                .distinctUntilChanged()
                .collect {
                    fetchArtistsFromYTM()
                }
        }
    }

    fun fetchArtistsFromYTM() {
        viewModelScope.launch {
            artistNotFound = false
            val hideExplicit = context.dataStore.get(HideExplicitKey, false)
            val hideVideoSongs = context.dataStore.get(HideVideoSongsKey, false)
            val hideYoutubeShorts = context.dataStore.get(HideYoutubeShortsKey, false)

            val ytmArtistId = resolveYouTubeArtistId()
            if (ytmArtistId.isNullOrBlank()) {
                artistNotFound = true
                return@launch
            }
            artistId = ytmArtistId
            activeArtistIdFlow.value = ytmArtistId

            YouTube.artist(ytmArtistId)
                .onSuccess { page ->
                    val filteredSections = page.sections
                        .map { section ->
                            section.copy(items = section.items.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs).filterYoutubeShorts(hideYoutubeShorts))
                        }
                        .filter { section -> section.items.isNotEmpty() }

                    artistPage = page.copy(sections = filteredSections)
                    artistNotFound = false
                    
                    val topSongsSection = page.sections.find { it.items.firstOrNull() is com.music.innertube.models.SongItem }
                    topSongsSection?.items?.forEach { item ->
                        if (item is com.music.innertube.models.SongItem) {
                            val canvas = ArtistVideoCanvasProvider.getBySongArtist(
                                song = item.title,
                                artist = page.artist?.title ?: ""
                            )
                            if (canvas?.preferredAnimationUrl != null) {
                                _artistVideoUrl.value = canvas.preferredAnimationUrl
                                _artistVideoSong.value = item
                                return@forEach
                            }
                        }
                    }
                }.onFailure {
                    artistNotFound = true
                    reportException(it)
                }
        }
    }

    private suspend fun resolveYouTubeArtistId(): String? = withContext(Dispatchers.IO) {
        val raw = rawArtistArg
        val isLocalOnlyId = raw.startsWith("name_") || raw.startsWith("LA") || raw.startsWith("replay_")
        if (!isLocalOnlyId) return@withContext raw

        val queryName = if (raw.startsWith("name_")) {
            ReplayFormat.cleanArtistName(Uri.decode(raw.removePrefix("name_")))
        } else {
            runCatching { database.getArtistById(raw)?.name }.getOrNull()?.let(ReplayFormat::cleanArtistName)
        }.orEmpty()

        if (queryName.isNotBlank()) {
            withContext(Dispatchers.Main) { resolvedArtistName = queryName }

            // Load cached Replay portrait if any so fallback header looks great
            runCatching {
                val rawCache = context.getSharedPreferences("replay_artist_meta_cache", Context.MODE_PRIVATE)
                    .getString("entries", null)
                if (!rawCache.isNullOrBlank()) {
                    val item = JSONObject(rawCache).optJSONObject(queryName.lowercase())
                    val cachedThumb = item?.optString("thumb")?.takeIf { it.isNotBlank() }
                    val cachedId = item?.optString("id")?.takeIf {
                        it.isNotBlank() && !it.startsWith("LA") && !it.startsWith("replay_")
                    }
                    if (cachedThumb != null) {
                        withContext(Dispatchers.Main) { resolvedFallbackThumb = cachedThumb }
                    }
                    if (cachedId != null) return@withContext cachedId
                }
            }

            // Check Room for a real YTM artist ID stored under this name
            val dbArtist = runCatching { database.artistByName(queryName) }.getOrNull()
            if (dbArtist != null) {
                if (!dbArtist.thumbnailUrl.isNullOrBlank()) {
                    withContext(Dispatchers.Main) {
                        resolvedFallbackThumb = resolvedFallbackThumb ?: dbArtist.thumbnailUrl
                    }
                }
                if (!dbArtist.id.startsWith("LA") && !dbArtist.id.startsWith("replay_")) {
                    activeArtistIdFlow.value = dbArtist.id
                    return@withContext dbArtist.id
                }
            }

            // Resolve real YTM channel ID via Artist Search -> Summary Search
            YouTube.search(queryName, YouTube.SearchFilter.FILTER_ARTIST).onSuccess { res ->
                val items = res.items.filterIsInstance<ArtistItem>()
                val best = items.firstOrNull { it.title.equals(queryName, ignoreCase = true) }
                    ?: items.firstOrNull {
                        it.title.contains(queryName, ignoreCase = true) || queryName.contains(it.title, ignoreCase = true)
                    }
                    ?: items.firstOrNull()
                if (best != null) {
                    if (!best.thumbnail.isNullOrBlank()) {
                        withContext(Dispatchers.Main) { resolvedFallbackThumb = resolvedFallbackThumb ?: best.thumbnail }
                    }
                    return@withContext best.id
                }
            }

            YouTube.searchSummary(queryName).onSuccess { res ->
                val items = res.summaries.flatMap { it.items }.filterIsInstance<ArtistItem>()
                val best = items.firstOrNull { it.title.equals(queryName, ignoreCase = true) }
                    ?: items.firstOrNull()
                if (best != null) {
                    if (!best.thumbnail.isNullOrBlank()) {
                        withContext(Dispatchers.Main) { resolvedFallbackThumb = resolvedFallbackThumb ?: best.thumbnail }
                    }
                    return@withContext best.id
                }
            }
        }
        null
    }
}
