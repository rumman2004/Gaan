

package iad1tya.echo.music.viewmodels

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import iad1tya.echo.music.constants.HideVideoSongsKey
import iad1tya.echo.music.constants.MyTopFilter
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.db.entities.ArtistEntity
import iad1tya.echo.music.db.entities.Song
import iad1tya.echo.music.db.entities.SongEntity
import iad1tya.echo.music.supabase.SupabaseAuthManager
import iad1tya.echo.music.supabase.SupabaseSyncRepository
import iad1tya.echo.music.utils.dataStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TopPlaylistViewModel
@Inject
constructor(
    @ApplicationContext context: Context,
    database: MusicDatabase,
    savedStateHandle: SavedStateHandle,
    private val supabaseAuthManager: SupabaseAuthManager,
    private val supabaseSyncRepository: SupabaseSyncRepository,
) : ViewModel() {
    val top = savedStateHandle.get<String>("top")!!

    val topPeriod = MutableStateFlow(MyTopFilter.ALL_TIME)

    init {
        if (supabaseAuthManager.session.value.isSignedInAccount) {
            viewModelScope.launch(Dispatchers.IO) {
                supabaseSyncRepository.syncNow(isNewAccount = false)
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val topSongs =
        combine(
            topPeriod,
            context.dataStore.data.map { it[HideVideoSongsKey] ?: false }.distinctUntilChanged(),
        ) { period, hideVideoSongs -> period to hideVideoSongs }
            .flatMapLatest { (period, hideVideoSongs) ->
                val fromMs = period.toTimeMillis()
                val limit = top.toIntOrNull() ?: 50
                combine(
                    database.mostPlayedSongs(fromMs, limit),
                    supabaseSyncRepository.cloudReplayTracks,
                ) { dbSongs, replayTracks ->
                    val filteredReplay = replayTracks
                        .filter { fromMs <= 0L || it.lastAt == 0L || it.lastAt >= fromMs }
                        .sortedByDescending { it.ms }
                    val existingIds = dbSongs.mapTo(HashSet()) { it.id }
                    val extraFromReplay = filteredReplay
                        .filter { it.id !in existingIds }
                        .map { rec ->
                            Song(
                                song = SongEntity(
                                    id = rec.id,
                                    title = rec.title,
                                    duration = 0,
                                    thumbnailUrl = rec.thumb.ifBlank { null },
                                    totalPlayTime = rec.ms,
                                ),
                                artists = rec.artist.split(",")
                                    .map { it.trim() }
                                    .filter { it.isNotEmpty() }
                                    .mapIndexed { idx, name ->
                                        ArtistEntity(id = "replay_${rec.id}_$idx", name = name)
                                    },
                                album = null,
                            )
                        }
                    val combined = (dbSongs + extraFromReplay).take(limit)
                    if (hideVideoSongs) combined.filter { !it.song.isVideo } else combined
                }
            }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
}
