package iad1tya.echo.music.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import iad1tya.echo.music.spotify.LiveSpotifyPlaylistSummary
import iad1tya.echo.music.spotify.LiveSpotifyRepository
import iad1tya.echo.music.spotify.LiveSpotifySession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LiveSpotifyViewModel @Inject constructor(
    private val repository: LiveSpotifyRepository,
) : ViewModel() {

    val session: StateFlow<LiveSpotifySession> = repository.session
    val playlists: StateFlow<List<LiveSpotifyPlaylistSummary>> = repository.playlists

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    init {
        viewModelScope.launch {
            val restored = repository.restoreSession()
            if (restored.isConnected) {
                refreshPlaylists(forceRefresh = false)
            }
        }
    }

    fun refreshPlaylists(forceRefresh: Boolean = true) {
        if (_isLoading.value) return
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            repository.loadUserPlaylists(forceRefresh = forceRefresh).onFailure { err ->
                _error.value = err.message ?: "Couldn't load Spotify playlists."
            }
            _isLoading.value = false
        }
    }

    fun connectWithCookies(spDc: String, spKey: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            repository.connectWithCookies(spDc = spDc, spKey = spKey).fold(
                onSuccess = {
                    repository.loadUserPlaylists(forceRefresh = true).onFailure { err ->
                        _error.value = err.message ?: "Couldn't load Spotify playlists."
                    }
                },
                onFailure = { err ->
                    _error.value = err.message ?: "Spotify login failed."
                },
            )
            _isLoading.value = false
        }
    }

    fun disconnect() {
        viewModelScope.launch {
            _error.value = null
            repository.disconnect()
        }
    }

    fun openPlaylistByLink(input: String, onResolved: (String) -> Unit) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            repository.resolvePlaylistInput(input).fold(
                onSuccess = { id -> onResolved(id) },
                onFailure = { err -> _error.value = err.message ?: "Invalid Spotify playlist link." },
            )
            _isLoading.value = false
        }
    }

    fun clearError() {
        _error.value = null
    }
}
