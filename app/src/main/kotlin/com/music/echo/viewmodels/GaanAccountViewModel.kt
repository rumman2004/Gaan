package iad1tya.echo.music.viewmodels

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import iad1tya.echo.music.supabase.AccountValidators
import iad1tya.echo.music.supabase.CloudSyncStatus
import iad1tya.echo.music.supabase.GaanSessionInfo
import iad1tya.echo.music.supabase.SupabaseAuthManager
import iad1tya.echo.music.supabase.SupabaseSyncRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class UsernameCheckState {
    IDLE,
    CHECKING,
    AVAILABLE,
    TAKEN,
    INVALID,
    UNKNOWN,
}

@HiltViewModel
class GaanAccountViewModel @Inject constructor(
    private val authManager: SupabaseAuthManager,
    private val syncRepository: SupabaseSyncRepository,
) : ViewModel() {

    val session: StateFlow<GaanSessionInfo> = authManager.session
    val syncStatus: StateFlow<CloudSyncStatus> = syncRepository.syncStatus

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _usernameCheck = MutableStateFlow(UsernameCheckState.IDLE)
    val usernameCheck: StateFlow<UsernameCheckState> = _usernameCheck.asStateFlow()

    private var usernameCheckJob: Job? = null

    fun clearNotices() {
        _error.value = null
        _message.value = null
    }

    fun checkUsernameAvailability(rawUsername: String) {
        usernameCheckJob?.cancel()
        val clean = AccountValidators.normalizeUsername(rawUsername)
        if (clean.isEmpty()) {
            _usernameCheck.value = UsernameCheckState.IDLE
            return
        }
        if (AccountValidators.usernameProblem(clean) != null) {
            _usernameCheck.value = UsernameCheckState.INVALID
            return
        }
        _usernameCheck.value = UsernameCheckState.CHECKING
        usernameCheckJob = viewModelScope.launch {
            delay(400)
            val result = authManager.isUsernameAvailable(clean)
            _usernameCheck.value = result.fold(
                onSuccess = { free -> if (free) UsernameCheckState.AVAILABLE else UsernameCheckState.TAKEN },
                onFailure = { UsernameCheckState.UNKNOWN },
            )
        }
    }

    fun continueAsGuest(username: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            authManager.continueAsGuest(username).fold(
                onSuccess = {
                    _message.value = "Continuing as ${it.effectiveName}"
                    onDone()
                },
                onFailure = { _error.value = it.message ?: "Couldn't save guest name." },
            )
            _busy.value = false
        }
    }

    fun signIn(usernameOrEmail: String, password: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            authManager.signIn(usernameOrEmail, password).fold(
                onSuccess = { info ->
                    syncRepository.onSignedIn(info)
                    _message.value = "Signed in as ${info.effectiveName}"
                    onDone()
                },
                onFailure = { _error.value = it.message ?: "Sign-in failed." },
            )
            _busy.value = false
        }
    }

    fun signUp(
        username: String,
        password: String,
        displayName: String,
        email: String?,
        onDone: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            authManager.signUp(
                username = username,
                password = password,
                displayName = displayName,
                email = email,
            ).fold(
                onSuccess = { info ->
                    syncRepository.onSignedIn(info)
                    _message.value = "Account created for @${info.username}"
                    onDone()
                },
                onFailure = { _error.value = it.message ?: "Sign-up failed." },
            )
            _busy.value = false
        }
    }

    fun continueWithGoogle(activityContext: Context, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            authManager.startGoogleSignIn(activityContext).fold(
                onSuccess = { info ->
                    syncRepository.onSignedIn(info)
                    if (!info.needsUsername) {
                        _message.value = "Signed in with Google as ${info.effectiveName}"
                        onDone()
                    }
                },
                onFailure = { _error.value = it.message ?: "Google sign-in failed." },
            )
            _busy.value = false
        }
    }

    fun claimUsername(username: String, displayName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            authManager.claimUsername(username, displayName).fold(
                onSuccess = {
                    _message.value = "Saved username @${it.username}"
                    onDone()
                },
                onFailure = { _error.value = it.message ?: "Could not save username." },
            )
            _busy.value = false
        }
    }

    fun skipUsernameClaim(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            authManager.skipUsernameClaim()
            onDone()
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            _busy.value = true
            _error.value = null
            authManager.updateDisplayName(name).fold(
                onSuccess = { _message.value = "Updated display name" },
                onFailure = { _error.value = it.message ?: "Couldn't update display name." },
            )
            _busy.value = false
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _error.value = null
            syncRepository.syncNow(isNewAccount = false, force = true).fold(
                onSuccess = { _message.value = "Cloud library synced" },
                onFailure = { _error.value = it.message ?: "Sync failed" },
            )
        }
    }

    fun signOut() {
        viewModelScope.launch {
            _busy.value = true
            authManager.signOut()
            syncRepository.clearSessionCache()
            _message.value = "Signed out of GAAN Cloud"
            _busy.value = false
        }
    }

    fun markOnboardingSeen() {
        viewModelScope.launch {
            authManager.markOnboardingSeen()
        }
    }
}
