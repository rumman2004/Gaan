package iad1tya.echo.music.supabase

import iad1tya.echo.music.BuildConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

enum class GaanAuthMode {
    NONE,
    GUEST,
    ACCOUNT,
}

data class GaanSessionInfo(
    val mode: GaanAuthMode = GaanAuthMode.NONE,
    val userId: String? = null,
    val username: String? = null,
    val email: String? = null,
    val displayName: String? = null,
    val avatarPath: String? = null,
    val needsUsername: Boolean = false,
    val suggestedDisplayName: String? = null,
    val isNewAccount: Boolean = false,
) {
    val isSignedInAccount: Boolean get() = mode == GaanAuthMode.ACCOUNT && !userId.isNullOrBlank()
    val isGuest: Boolean get() = mode == GaanAuthMode.GUEST
    val isConfiguredSession: Boolean get() = mode != GaanAuthMode.NONE

    val effectiveName: String
        get() = displayName?.takeIf { it.isNotBlank() }
            ?: username?.takeIf { it.isNotBlank() }
            ?: "Guest"

    val avatarUrl: String?
        get() {
            val path = avatarPath?.takeIf { it.isNotBlank() } ?: return null
            val base = BuildConfig.SUPABASE_URL.trimEnd('/')
            if (base.isBlank()) return null
            return "$base/storage/v1/object/public/avatars/$path"
        }
}

enum class CloudSyncState {
    IDLE,
    SYNCING,
    ERROR,
}

data class CloudSyncStatus(
    val state: CloudSyncState = CloudSyncState.IDLE,
    val lastSyncAt: Long = 0L,
    val lastError: String? = null,
    val syncedLikedCount: Int = 0,
    val syncedHistoryCount: Int = 0,
    val syncedPlaylistCount: Int = 0,
)

@Serializable
data class AiEdgeFunctionResult(
    val data: kotlinx.serialization.json.JsonElement? = null,
    val provider: String? = null,
    val model: String? = null,
    val error: String? = null,
)

@Serializable
data class SyncedTrackRecord(
    val id: String,
    val title: String,
    val artist: String = "",
    val thumb: String = "",
    val duration: Int = 0,
    val album: String? = null,
    val explicit: Boolean = false,
    val addedAt: Long = 0L,
)

@Serializable
data class ReplayTrackRecord(
    val id: String,
    val title: String,
    val artist: String = "",
    val thumb: String = "",
    val ms: Long = 0L,
    val plays: Long = 0L,
    val lastAt: Long = 0L,
)

@Serializable
data class ReplayNameRecord(
    val name: String,
    val artist: String? = null,
    val thumb: String? = null,
    val ms: Long = 0L,
    val plays: Long = 0L,
)

@Serializable
data class CloudArtistMetaRecord(
    val id: String,
    val name: String? = null,
    val thumb: String? = null,
    val resolvedAt: Long = 0L,
)

@Serializable
data class ReplayBucket(
    val month: String,
    val tracks: List<ReplayTrackRecord> = emptyList(),
    val artists: List<ReplayNameRecord> = emptyList(),
    val albums: List<ReplayNameRecord> = emptyList(),
    val hours: List<Long> = List(24) { 0L },
    val days: Map<String, Long> = emptyMap(),
)

@Serializable
data class CachedReplayStore(
    val userId: String,
    val buckets: List<ReplayBucket> = emptyList(),
)

@Serializable
data class CachedArtistMetaStore(
    val userId: String,
    val byName: Map<String, CloudArtistMetaRecord> = emptyMap(),
)

@Serializable
data class SyncedPlaylistRecord(
    val id: String,
    val name: String,
    val browseId: String? = null,
    val thumb: String = "",
    val createdAt: Long = 0L,
    val orderedAt: Long = 0L,
    val tracks: List<SyncedTrackRecord> = emptyList(),
)

@Serializable
data class DeletionSyncState(
    val schema: Int = 1,
    val clock: Long = 0L,
    val floor: Long = 0L,
    val adds: MutableMap<String, Long> = mutableMapOf(),
    val deletes: MutableMap<String, Long> = mutableMapOf(),
    val edits: MutableMap<String, Long> = mutableMapOf(),
    val clears: MutableMap<String, Long> = mutableMapOf(),
)

@Serializable
data class LocalSyncSnapshot(
    val snapshotVersion: Int = 1,
    val lastUserId: String? = null,
    val likedIds: Set<String> = emptySet(),
    val historyIds: Set<String> = emptySet(),
    val playlistIds: Set<String> = emptySet(),
    val playlistTrackIds: Map<String, Set<String>> = emptyMap(),
    val deletionSync: DeletionSyncState = DeletionSyncState(),
    val syncedReplayDays: Map<String, Long> = emptyMap(),
    val syncedReplayHours: Map<String, Long> = emptyMap(),
    val syncedReplayTrackMs: Map<String, Long> = emptyMap(),
    val syncedReplayArtistMs: Map<String, Long> = emptyMap(),
    val syncedReplayAlbumMs: Map<String, Long> = emptyMap(),
    val cloudImportedEventKeys: Set<String> = emptySet(),
)

@Serializable
internal data class SupabaseUserDataRow(
    val user_id: String? = null,
    val store_name: String? = null,
    val payload: JsonObject? = null,
    val updated_at: String? = null,
)

object AccountValidators {
    const val USERNAME_MIN = 3
    const val USERNAME_MAX = 20
    const val PASSWORD_MIN = 8
    const val DISPLAY_NAME_MAX = 30
    const val OAUTH_REDIRECT = "gaan://oauth/callback"

    private val USERNAME_RE = Regex("^[a-zA-Z0-9_@]+$")
    private val EMAIL_RE = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    fun normalizeUsername(raw: String): String = raw.trim().lowercase()

    fun normalizeDisplayName(raw: String): String =
        raw.replace(Regex("[\\u0000-\\u001f\\u007f-\\u009f]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    fun isRealEmail(raw: String): Boolean = EMAIL_RE.matches(raw.trim())

    fun syntheticEmail(username: String): String = "${normalizeUsername(username)}@users.gaan.local"

    fun usernameProblem(username: String): String? {
        val clean = normalizeUsername(username)
        if (clean.length < USERNAME_MIN) return "Username must be at least $USERNAME_MIN characters."
        if (clean.length > USERNAME_MAX) return "Username must be at most $USERNAME_MAX characters."
        if (!USERNAME_RE.matches(clean)) return "Use letters, numbers, _ and @ only."
        return null
    }

    fun passwordProblem(password: String): String? {
        if (password.length < PASSWORD_MIN) return "Password must be at least $PASSWORD_MIN characters."
        return null
    }

    fun displayNameProblem(name: String): String? {
        val clean = normalizeDisplayName(name)
        if (clean.isEmpty()) return "Enter a display name."
        if (clean.codePointCount(0, clean.length) > DISPLAY_NAME_MAX) {
            return "Display name can be up to $DISPLAY_NAME_MAX characters."
        }
        return null
    }
}
