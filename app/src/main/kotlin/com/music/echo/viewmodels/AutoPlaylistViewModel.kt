

package iad1tya.echo.music.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import iad1tya.echo.music.constants.ExportedSongIdsKey
import iad1tya.echo.music.constants.HideExplicitKey
import iad1tya.echo.music.constants.HideVideoSongsKey
import iad1tya.echo.music.constants.SongSortDescendingKey
import iad1tya.echo.music.constants.SongSortType
import iad1tya.echo.music.constants.SongSortTypeKey
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.db.entities.ArtistEntity
import iad1tya.echo.music.db.entities.Song
import iad1tya.echo.music.db.entities.SongEntity
import iad1tya.echo.music.extensions.filterExplicit
import iad1tya.echo.music.extensions.filterVideoSongs
import iad1tya.echo.music.extensions.toEnum
import iad1tya.echo.music.supabase.SupabaseAuthManager
import iad1tya.echo.music.supabase.SupabaseSyncRepository
import iad1tya.echo.music.utils.SyncUtils
import iad1tya.echo.music.utils.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AutoPlaylistViewModel
@Inject
constructor(
    @ApplicationContext context: Context,
    private val database: MusicDatabase,
    savedStateHandle: SavedStateHandle,
    private val syncUtils: SyncUtils,
    private val supabaseAuthManager: SupabaseAuthManager,
    private val supabaseSyncRepository: SupabaseSyncRepository,
) : ViewModel() {
    val playlist = savedStateHandle.get<String>("playlist")!!

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing = _isRefreshing.asStateFlow()

    init {
        if (playlist == "liked" && supabaseAuthManager.session.value.isSignedInAccount) {
            viewModelScope.launch(Dispatchers.IO) {
                supabaseSyncRepository.syncNow(isNewAccount = false)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val likedSongs =
        context.dataStore.data
            .map {
                Triple(
                    Triple(
                        it[SongSortTypeKey].toEnum(SongSortType.CREATE_DATE) to (it[SongSortDescendingKey] ?: true),
                        it[HideExplicitKey] ?: false,
                        it[HideVideoSongsKey] ?: false
                    ),
                    it[ExportedSongIdsKey] ?: "",
                    Unit
                )
            }
            .distinctUntilChanged()
            .flatMapLatest { (triple, exportedSongIds, _) ->
                val (sortDesc, hideExplicit, hideVideoSongs) = triple
                val (sortType, descending) = sortDesc
                when (playlist) {
                    "liked" -> combine(
                        database.likedSongs(sortType, descending),
                        supabaseSyncRepository.cloudLiked,
                    ) { dbSongs, cloudSongs ->
                        val existingIds = dbSongs.mapTo(HashSet()) { it.id }
                        val extraFromCloud = cloudSongs
                            .filter { it.id !in existingIds }
                            .map { rec ->
                                Song(
                                    song = SongEntity(
                                        id = rec.id,
                                        title = rec.title,
                                        duration = rec.duration,
                                        thumbnailUrl = rec.thumb.ifBlank { null },
                                        albumName = rec.album,
                                        explicit = rec.explicit,
                                        liked = true,
                                        likedDate = if (rec.addedAt > 0L) {
                                            LocalDateTime.ofInstant(Instant.ofEpochMilli(rec.addedAt), ZoneId.systemDefault())
                                        } else {
                                            LocalDateTime.now()
                                        },
                                    ),
                                    artists = rec.artist.split(",")
                                        .map { it.trim() }
                                        .filter { it.isNotEmpty() }
                                        .mapIndexed { idx, name ->
                                            ArtistEntity(id = "cloud_${rec.id}_$idx", name = name)
                                        },
                                    album = null,
                                )
                            }
                        val merged = if (extraFromCloud.isEmpty()) {
                            dbSongs
                        } else {
                            val combined = dbSongs + extraFromCloud
                            val sorted = when (sortType) {
                                SongSortType.CREATE_DATE -> combined.sortedBy { it.song.likedDate ?: LocalDateTime.MIN }
                                SongSortType.NAME -> combined.sortedBy { it.song.title.lowercase() }
                                SongSortType.ARTIST -> combined.sortedBy { s -> s.artists.joinToString("") { it.name }.lowercase() }
                                SongSortType.PLAY_TIME -> combined.sortedBy { it.song.totalPlayTime }
                            }
                            if (descending) sorted.asReversed() else sorted
                        }
                        merged.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs)
                    }

                    "downloaded" -> database.downloadedSongs(sortType, descending)
                        .map { it.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs) }

                    "uploaded" -> database.uploadedSongs(sortType, descending)
                        .map { it.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs) }

                    "exported" -> {
                        val ids = exportedSongIds.split(",").filter { it.isNotBlank() }
                        database.getSongsByIdsFlow(ids)
                            .map { it.filterExplicit(hideExplicit).filterVideoSongs(hideVideoSongs) }
                    }

                    else -> kotlinx.coroutines.flow.flowOf(emptyList())
                }
            }
            .stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.Lazily, emptyList())

    fun syncLikedSongs() {
        viewModelScope.launch(Dispatchers.IO) {
            if (supabaseAuthManager.session.value.isSignedInAccount) {
                supabaseSyncRepository.syncNow(isNewAccount = false)
            }
            syncUtils.syncLikedSongs()
        }
    }

    fun syncUploadedSongs() {
        viewModelScope.launch(Dispatchers.IO) { syncUtils.syncUploadedSongs() }
    }

    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            _isRefreshing.value = true
            when (playlist) {
                "liked" -> {
                    if (supabaseAuthManager.session.value.isSignedInAccount) {
                        supabaseSyncRepository.syncNow(isNewAccount = false)
                    }
                    syncUtils.syncLikedSongsSuspend()
                }
                "uploaded" -> syncUtils.syncUploadedSongsSuspend()
            }
            _isRefreshing.value = false
        }
    }
}
