package iad1tya.echo.music.supabase

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import androidx.datastore.preferences.core.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import iad1tya.echo.music.BuildConfig
import iad1tya.echo.music.constants.SupabaseAccessTokenKey
import iad1tya.echo.music.constants.SupabaseAuthModeKey
import iad1tya.echo.music.constants.SupabaseAvatarPathKey
import iad1tya.echo.music.constants.SupabaseDeviceIdKey
import iad1tya.echo.music.constants.SupabaseDisplayNameKey
import iad1tya.echo.music.constants.SupabaseEmailKey
import iad1tya.echo.music.constants.SupabaseNeedsUsernameKey
import iad1tya.echo.music.constants.SupabaseOnboardingSeenKey
import iad1tya.echo.music.constants.SupabasePkceVerifierKey
import iad1tya.echo.music.constants.SupabaseRefreshTokenKey
import iad1tya.echo.music.constants.SupabaseSessionExpiresAtKey
import iad1tya.echo.music.constants.SupabaseSuggestedDisplayNameKey
import iad1tya.echo.music.constants.SupabaseUserIdKey
import iad1tya.echo.music.constants.SupabaseUsernameKey
import iad1tya.echo.music.utils.dataStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import timber.log.Timber
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SupabaseAuthManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private val refreshMutex = Mutex()
    private val _session = MutableStateFlow(GaanSessionInfo())
    val session: StateFlow<GaanSessionInfo> = _session.asStateFlow()

    @Volatile
    private var pendingGoogleDeferred: CompletableDeferred<Result<GaanSessionInfo>>? = null

    val isConfigured: Boolean
        get() = BuildConfig.SUPABASE_URL.isNotBlank() && BuildConfig.SUPABASE_ANON_KEY.isNotBlank()

    private val baseUrl: String
        get() = BuildConfig.SUPABASE_URL.trimEnd('/')

    private val anonKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    internal val publicAnonKey: String
        get() = anonKey

    internal val realtimeUrl: String
        get() = "${baseUrl.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://")}/realtime/v1/websocket"

    internal suspend fun validAccessToken(): String? = ensureValidAccessToken()

    suspend fun restoreSession(): GaanSessionInfo = withContext(Dispatchers.IO) {
        val prefs = context.dataStore.data.first()
        if (prefs[SupabaseDeviceIdKey].isNullOrBlank()) {
            context.dataStore.edit { it[SupabaseDeviceIdKey] = "android_${UUID.randomUUID()}" }
        }
        val mode = parseMode(prefs[SupabaseAuthModeKey])
        if (mode == GaanAuthMode.NONE) {
            val empty = GaanSessionInfo(mode = GaanAuthMode.NONE)
            _session.value = empty
            return@withContext empty
        }
        if (mode == GaanAuthMode.GUEST) {
            val guest = GaanSessionInfo(
                mode = GaanAuthMode.GUEST,
                displayName = prefs[SupabaseDisplayNameKey],
            )
            _session.value = guest
            return@withContext guest
        }

        val userId = prefs[SupabaseUserIdKey].orEmpty()
        val username = prefs[SupabaseUsernameKey]
        val displayName = prefs[SupabaseDisplayNameKey]
        val email = prefs[SupabaseEmailKey]
        val avatarPath = prefs[SupabaseAvatarPathKey]
        val needsUsername = prefs[SupabaseNeedsUsernameKey] ?: false
        val suggested = prefs[SupabaseSuggestedDisplayNameKey]

        val info = GaanSessionInfo(
            mode = GaanAuthMode.ACCOUNT,
            userId = userId.ifBlank { null },
            username = username,
            email = email,
            displayName = displayName,
            avatarPath = avatarPath,
            needsUsername = needsUsername,
            suggestedDisplayName = suggested,
        )
        _session.value = info

        if (isConfigured && userId.isNotBlank()) {
            val token = ensureValidAccessToken()
            if (!token.isNullOrBlank()) {
                refreshProfileFromServer(userId, token)
            }
        }
        _session.value
    }

    suspend fun markOnboardingSeen() {
        context.dataStore.edit { it[SupabaseOnboardingSeenKey] = true }
    }

    suspend fun hasSeenOnboarding(): Boolean =
        context.dataStore.data.first()[SupabaseOnboardingSeenKey] ?: false

    suspend fun continueAsGuest(rawUsernameOrName: String): Result<GaanSessionInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = AccountValidators.normalizeDisplayName(rawUsernameOrName)
                val problem = if (clean.isEmpty()) "Enter a username or display name." else AccountValidators.displayNameProblem(clean)
                if (problem != null) throw IllegalArgumentException(problem)

                context.dataStore.edit { prefs ->
                    prefs[SupabaseAuthModeKey] = GaanAuthMode.GUEST.name
                    prefs[SupabaseDisplayNameKey] = clean
                    prefs[SupabaseOnboardingSeenKey] = true
                    prefs.remove(SupabaseUserIdKey)
                    prefs.remove(SupabaseUsernameKey)
                    prefs.remove(SupabaseEmailKey)
                    prefs.remove(SupabaseAccessTokenKey)
                    prefs.remove(SupabaseRefreshTokenKey)
                    prefs.remove(SupabaseSessionExpiresAtKey)
                    prefs.remove(SupabaseNeedsUsernameKey)
                    prefs.remove(SupabaseAvatarPathKey)
                }
                val info = GaanSessionInfo(mode = GaanAuthMode.GUEST, displayName = clean)
                _session.value = info
                info
            }
        }

    suspend fun isUsernameAvailable(rawUsername: String): Result<Boolean> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireConfigured()
                val clean = AccountValidators.normalizeUsername(rawUsername)
                AccountValidators.usernameProblem(clean)?.let { throw IllegalArgumentException(it) }
                val encoded = URLEncoder.encode(clean, "UTF-8")
                val res = executeRequest(
                    method = "GET",
                    url = "$baseUrl/rest/v1/profiles?select=username&username=eq.$encoded",
                    accessToken = null,
                )
                val arr = json.parseToJsonElement(res).jsonArray
                arr.isEmpty()
            }
        }

    suspend fun signUp(
        username: String,
        password: String,
        displayName: String = username,
        email: String? = null,
    ): Result<GaanSessionInfo> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            val cleanUsername = AccountValidators.normalizeUsername(username)
            val cleanDisplay = AccountValidators.normalizeDisplayName(displayName.ifBlank { cleanUsername })
            AccountValidators.usernameProblem(cleanUsername)?.let { throw IllegalArgumentException(it) }
            AccountValidators.passwordProblem(password)?.let { throw IllegalArgumentException(it) }
            AccountValidators.displayNameProblem(cleanDisplay)?.let { throw IllegalArgumentException(it) }

            val trimmedEmail = email?.trim().orEmpty()
            if (trimmedEmail.isNotEmpty() && !AccountValidators.isRealEmail(trimmedEmail)) {
                throw IllegalArgumentException("Enter a valid email address.")
            }
            val authEmail = trimmedEmail.ifEmpty { AccountValidators.syntheticEmail(cleanUsername) }

            val available = isUsernameAvailable(cleanUsername).getOrElse { true }
            if (!available) throw IllegalArgumentException("That username is already taken.")

            val body = buildJsonObject {
                put("email", authEmail)
                put("password", password)
                put("data", buildJsonObject {
                    put("user_name", cleanUsername)
                    put("full_name", cleanDisplay)
                })
            }
            val raw = executeRequest(
                method = "POST",
                url = "$baseUrl/auth/v1/signup",
                body = body.toString(),
                accessToken = null,
            )
            val obj = json.parseToJsonElement(raw).jsonObject
            val userObj = obj["user"]?.jsonObject ?: obj
            val userId = userObj.str("id")
                ?: throw IllegalStateException("Sign-up failed — no user ID returned.")
            val accessToken = obj.str("access_token")
            val refreshToken = obj.str("refresh_token")
            if (accessToken.isNullOrBlank() || refreshToken.isNullOrBlank()) {
                throw IllegalStateException(
                    "Account created, please verify your email in your inbox (or disable email confirmation in Supabase)."
                )
            }
            val expiresAt = computeExpiresAt(obj)

            // Claim username in public.profiles & display name in public.display_names
            claimProfileAndDisplayName(
                userId = userId,
                username = cleanUsername,
                displayName = cleanDisplay,
                accessToken = accessToken,
            )

            saveAccountSession(
                userId = userId,
                username = cleanUsername,
                displayName = cleanDisplay,
                email = trimmedEmail.ifEmpty { null },
                avatarPath = null,
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAt = expiresAt,
                needsUsername = false,
                suggestedDisplayName = null,
                isNewAccount = true,
            )
        }
    }

    suspend fun signIn(
        usernameOrEmail: String,
        password: String,
    ): Result<GaanSessionInfo> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            val trimmed = usernameOrEmail.trim()
            if (trimmed.isEmpty() || password.isEmpty()) {
                throw IllegalArgumentException("Enter your username or email and password.")
            }
            val authEmail = if (AccountValidators.isRealEmail(trimmed)) {
                trimmed
            } else {
                AccountValidators.syntheticEmail(trimmed)
            }
            val body = buildJsonObject {
                put("email", authEmail)
                put("password", password)
            }
            val raw = executeRequest(
                method = "POST",
                url = "$baseUrl/auth/v1/token?grant_type=password",
                body = body.toString(),
                accessToken = null,
            )
            val obj = json.parseToJsonElement(raw).jsonObject
            val accessToken = obj.str("access_token")
                ?: throw IllegalStateException("Wrong username/email or password.")
            val refreshToken = obj.str("refresh_token").orEmpty()
            val userObj = obj["user"]?.jsonObject
            val userId = userObj?.str("id")
                ?: throw IllegalStateException("Sign-in succeeded but user ID was missing.")
            val expiresAt = computeExpiresAt(obj)
            val fallbackUsername = if (AccountValidators.isRealEmail(trimmed)) null else AccountValidators.normalizeUsername(trimmed)

            val profileMeta = fetchProfileMeta(userId, accessToken)
            val username = profileMeta.username ?: fallbackUsername
            val displayName = profileMeta.displayName ?: username

            saveAccountSession(
                userId = userId,
                username = username,
                displayName = displayName,
                email = userObj.str("email")?.takeUnless { it.endsWith("@users.gaan.local") },
                avatarPath = profileMeta.avatarPath,
                accessToken = accessToken,
                refreshToken = refreshToken,
                expiresAt = expiresAt,
                needsUsername = false,
                suggestedDisplayName = null,
                isNewAccount = false,
            )
        }
    }

    suspend fun startGoogleSignIn(activityContext: Context): Result<GaanSessionInfo> {
        return try {
            requireConfigured()
            val verifier = generatePkceVerifier()
            val challenge = sha256Base64Url(verifier)
            context.dataStore.edit { it[SupabasePkceVerifierKey] = verifier }

            val redirectEncoded = URLEncoder.encode(AccountValidators.OAUTH_REDIRECT, "UTF-8")
            val challengeEncoded = URLEncoder.encode(challenge, "UTF-8")
            val authUrl = "$baseUrl/auth/v1/authorize" +
                "?provider=google" +
                "&redirect_to=$redirectEncoded" +
                "&code_challenge=$challengeEncoded" +
                "&code_challenge_method=s256" +
                "&prompt=select_account"

            val deferred = CompletableDeferred<Result<GaanSessionInfo>>()
            pendingGoogleDeferred?.cancel()
            pendingGoogleDeferred = deferred

            withContext(Dispatchers.Main) {
                val customTabs = CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build()
                try {
                    customTabs.launchUrl(activityContext, authUrl.toUri())
                } catch (_: Exception) {
                    val fallbackIntent = Intent(Intent.ACTION_VIEW, authUrl.toUri()).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    activityContext.startActivity(fallbackIntent)
                }
            }

            withTimeoutOrNull(5 * 60_000L) {
                deferred.await()
            } ?: Result.failure(IllegalStateException("Google sign-in timed out. Please try again."))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun handleOAuthCallback(uri: Uri): Boolean {
        if (uri.scheme != "gaan" || uri.host != "oauth" || !uri.path.orEmpty().startsWith("/callback")) {
            return false
        }
        val errorDesc = uri.getQueryParameter("error_description") ?: uri.getQueryParameter("error")
        if (!errorDesc.isNullOrBlank()) {
            val res = Result.failure<GaanSessionInfo>(IllegalStateException(errorDesc.take(300)))
            pendingGoogleDeferred?.complete(res)
            pendingGoogleDeferred = null
            return true
        }
        val code = uri.getQueryParameter("code") ?: return false

        val result = withContext(Dispatchers.IO) {
            runCatching {
                requireConfigured()
                val verifier = context.dataStore.data.first()[SupabasePkceVerifierKey].orEmpty()
                if (verifier.isBlank()) {
                    throw IllegalStateException("Google sign-in session expired. Please try again.")
                }
                context.dataStore.edit { it.remove(SupabasePkceVerifierKey) }

                val body = buildJsonObject {
                    put("auth_code", code)
                    put("code_verifier", verifier)
                }
                val raw = executeRequest(
                    method = "POST",
                    url = "$baseUrl/auth/v1/token?grant_type=pkce",
                    body = body.toString(),
                    accessToken = null,
                )
                val obj = json.parseToJsonElement(raw).jsonObject
                val accessToken = obj.str("access_token")
                    ?: throw IllegalStateException("Google sign-in returned no access token.")
                val refreshToken = obj.str("refresh_token").orEmpty()
                val userObj = obj["user"]?.jsonObject
                    ?: throw IllegalStateException("Google sign-in returned no user.")
                val userId = userObj.str("id")
                    ?: throw IllegalStateException("Google sign-in returned no user ID.")
                val expiresAt = computeExpiresAt(obj)
                val meta = userObj["user_metadata"]?.jsonObject
                val googleName = meta?.str("full_name") ?: meta?.str("name")
                val googleEmail = userObj.str("email")

                val existing = fetchProfileMeta(userId, accessToken)
                if (existing.username != null) {
                    saveAccountSession(
                        userId = userId,
                        username = existing.username,
                        displayName = existing.displayName ?: googleName ?: existing.username,
                        email = googleEmail,
                        avatarPath = existing.avatarPath,
                        accessToken = accessToken,
                        refreshToken = refreshToken,
                        expiresAt = expiresAt,
                        needsUsername = false,
                        suggestedDisplayName = null,
                        isNewAccount = false,
                    )
                } else {
                    val baseName = (meta?.str("user_name") ?: meta?.str("name") ?: "user")
                        .replace(Regex("[^a-zA-Z0-9]"), "")
                        .lowercase()
                        .take(15)
                        .let { if (it.length < 3) "user${userId.take(6).replace("-", "")}" else it }

                    var finalUsername = baseName
                    for (attempt in 0 until 5) {
                        val free = isUsernameAvailable(finalUsername).getOrElse { false }
                        if (free) break
                        finalUsername = "${baseName.take(14)}${(1000..9999).random()}"
                    }

                    val suggestedDisplay = context.dataStore.data.first()[SupabaseDisplayNameKey]
                        ?.takeIf { it.isNotBlank() }
                        ?: googleName?.let { AccountValidators.normalizeDisplayName(it).take(AccountValidators.DISPLAY_NAME_MAX) }
                        ?: finalUsername

                    claimProfileAndDisplayName(
                        userId = userId,
                        username = finalUsername,
                        displayName = suggestedDisplay,
                        accessToken = accessToken,
                    )

                    saveAccountSession(
                        userId = userId,
                        username = finalUsername,
                        displayName = suggestedDisplay,
                        email = googleEmail,
                        avatarPath = null,
                        accessToken = accessToken,
                        refreshToken = refreshToken,
                        expiresAt = expiresAt,
                        needsUsername = true,
                        suggestedDisplayName = suggestedDisplay,
                        isNewAccount = true,
                    )
                }
            }
        }

        pendingGoogleDeferred?.complete(result)
        pendingGoogleDeferred = null
        return true
    }

    suspend fun claimUsername(rawUsername: String, rawDisplayName: String? = null): Result<GaanSessionInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireConfigured()
                val current = _session.value
                val userId = current.userId ?: throw IllegalStateException("Sign in first.")
                val token = ensureValidAccessToken() ?: throw IllegalStateException("Session expired. Sign in again.")

                val cleanUsername = AccountValidators.normalizeUsername(rawUsername)
                AccountValidators.usernameProblem(cleanUsername)?.let { throw IllegalArgumentException(it) }

                val cleanDisplay = rawDisplayName?.let { AccountValidators.normalizeDisplayName(it) }
                if (cleanDisplay != null) {
                    AccountValidators.displayNameProblem(cleanDisplay)?.let { throw IllegalArgumentException(it) }
                }

                // Check availability excluding current user
                val encoded = URLEncoder.encode(cleanUsername, "UTF-8")
                val existing = executeRequest(
                    method = "GET",
                    url = "$baseUrl/rest/v1/profiles?select=id&username=eq.$encoded",
                    accessToken = token,
                )
                val rows = json.parseToJsonElement(existing).jsonArray
                val takenByOther = rows.any { it.jsonObject.str("id") != userId }
                if (takenByOther) throw IllegalArgumentException("That username is already in use.")

                executeRequest(
                    method = "PATCH",
                    url = "$baseUrl/rest/v1/profiles?id=eq.$userId",
                    body = buildJsonObject { put("username", cleanUsername) }.toString(),
                    accessToken = token,
                    extraHeaders = mapOf("Prefer" to "return=minimal"),
                )

                if (cleanDisplay != null) {
                    upsertDisplayName(userId, cleanDisplay, token)
                }

                context.dataStore.edit { prefs ->
                    prefs[SupabaseUsernameKey] = cleanUsername
                    prefs[SupabaseNeedsUsernameKey] = false
                    prefs.remove(SupabaseSuggestedDisplayNameKey)
                    if (cleanDisplay != null) prefs[SupabaseDisplayNameKey] = cleanDisplay
                }
                val updated = _session.value.copy(
                    username = cleanUsername,
                    displayName = cleanDisplay ?: _session.value.displayName,
                    needsUsername = false,
                    suggestedDisplayName = null,
                )
                _session.value = updated
                updated
            }
        }

    suspend fun skipUsernameClaim(): GaanSessionInfo {
        context.dataStore.edit { prefs ->
            prefs[SupabaseNeedsUsernameKey] = false
            prefs.remove(SupabaseSuggestedDisplayNameKey)
        }
        val updated = _session.value.copy(needsUsername = false, suggestedDisplayName = null)
        _session.value = updated
        return updated
    }

    suspend fun updateDisplayName(rawName: String): Result<GaanSessionInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = AccountValidators.normalizeDisplayName(rawName)
                AccountValidators.displayNameProblem(clean)?.let { throw IllegalArgumentException(it) }
                val current = _session.value
                if (current.mode == GaanAuthMode.GUEST) {
                    context.dataStore.edit { it[SupabaseDisplayNameKey] = clean }
                    val next = current.copy(displayName = clean)
                    _session.value = next
                    return@runCatching next
                }
                val userId = current.userId ?: throw IllegalStateException("Not signed in.")
                val token = ensureValidAccessToken() ?: throw IllegalStateException("Session expired.")
                upsertDisplayName(userId, clean, token)
                context.dataStore.edit { it[SupabaseDisplayNameKey] = clean }
                val next = current.copy(displayName = clean)
                _session.value = next
                next
            }
        }

    suspend fun signOut() {
        withContext(Dispatchers.IO) {
            val token = context.dataStore.data.first()[SupabaseAccessTokenKey]
            if (isConfigured && !token.isNullOrBlank()) {
                runCatching {
                    executeRequest(
                        method = "POST",
                        url = "$baseUrl/auth/v1/logout",
                        body = "{}",
                        accessToken = token,
                    )
                }
            }
            context.dataStore.edit { prefs ->
                prefs[SupabaseAuthModeKey] = GaanAuthMode.NONE.name
                prefs.remove(SupabaseUserIdKey)
                prefs.remove(SupabaseUsernameKey)
                prefs.remove(SupabaseDisplayNameKey)
                prefs.remove(SupabaseEmailKey)
                prefs.remove(SupabaseAccessTokenKey)
                prefs.remove(SupabaseRefreshTokenKey)
                prefs.remove(SupabaseSessionExpiresAtKey)
                prefs.remove(SupabaseNeedsUsernameKey)
                prefs.remove(SupabaseSuggestedDisplayNameKey)
                prefs.remove(SupabaseAvatarPathKey)
            }
            _session.value = GaanSessionInfo(mode = GaanAuthMode.NONE)
        }
    }

    suspend fun ensureValidAccessToken(): String? = refreshMutex.withLock {
        if (!isConfigured) return@withLock null
        val prefs = context.dataStore.data.first()
        if (parseMode(prefs[SupabaseAuthModeKey]) != GaanAuthMode.ACCOUNT) return@withLock null

        val token = prefs[SupabaseAccessTokenKey].orEmpty()
        val expiresAt = prefs[SupabaseSessionExpiresAtKey] ?: 0L
        if (token.isNotBlank() && expiresAt > System.currentTimeMillis() + 60_000L) {
            return@withLock token
        }

        val refreshToken = prefs[SupabaseRefreshTokenKey].orEmpty()
        if (refreshToken.isBlank()) return@withLock null

        return@withLock runCatching {
            val raw = executeRequest(
                method = "POST",
                url = "$baseUrl/auth/v1/token?grant_type=refresh_token",
                body = buildJsonObject { put("refresh_token", refreshToken) }.toString(),
                accessToken = null,
            )
            val obj = json.parseToJsonElement(raw).jsonObject
            val nextAccess = obj.str("access_token") ?: return@runCatching null
            val nextRefresh = obj.str("refresh_token") ?: refreshToken
            val nextExp = computeExpiresAt(obj)
            context.dataStore.edit { edit ->
                edit[SupabaseAccessTokenKey] = nextAccess
                edit[SupabaseRefreshTokenKey] = nextRefresh
                edit[SupabaseSessionExpiresAtKey] = nextExp
            }
            nextAccess
        }.onFailure {
            Timber.tag("SupabaseAuth").w(it, "Token refresh failed")
        }.getOrNull()
    }

    suspend fun invokeAiHomeRecs(
        systemPrompt: String,
        userPrompt: String,
    ): AiEdgeFunctionResult? = withContext(Dispatchers.IO) {
        if (!isConfigured) return@withContext null
        val token = ensureValidAccessToken() ?: return@withContext null
        runCatching {
            val body = buildJsonObject {
                put("systemPrompt", systemPrompt)
                put("userPrompt", userPrompt)
            }.toString()
            val raw = executeRequest(
                method = "POST",
                url = "$baseUrl/functions/v1/ai-home-recs",
                body = body,
                accessToken = token,
            )
            json.decodeFromString<AiEdgeFunctionResult>(raw)
        }.onFailure {
            Timber.tag("SupabaseAI").w(it, "ai-home-recs invocation failed")
        }.getOrNull()
    }

    internal suspend fun getUserDataRow(
        userId: String,
        storeName: String,
    ): SupabaseUserDataRow? = withContext(Dispatchers.IO) {
        val token = ensureValidAccessToken() ?: return@withContext null
        val encodedStore = URLEncoder.encode(storeName, "UTF-8")
        val raw = executeRequest(
            method = "GET",
            url = "$baseUrl/rest/v1/user_data?select=user_id,store_name,payload,updated_at&user_id=eq.$userId&store_name=eq.$encodedStore",
            accessToken = token,
        )
        val arr = json.parseToJsonElement(raw).jsonArray
        val first = arr.firstOrNull()?.jsonObject ?: return@withContext null
        json.decodeFromJsonElement(SupabaseUserDataRow.serializer(), first)
    }

    internal suspend fun getUserDataMeta(
        userId: String,
    ): Map<String, String> = withContext(Dispatchers.IO) {
        val token = ensureValidAccessToken() ?: return@withContext emptyMap()
        val raw = executeRequest(
            method = "GET",
            url = "$baseUrl/rest/v1/user_data?select=store_name,updated_at&user_id=eq.$userId&store_name=in.(library,listening-history,artist-meta-cache)",
            accessToken = token,
        )
        val arr = json.parseToJsonElement(raw).jsonArray
        val out = linkedMapOf<String, String>()
        for (el in arr) {
            val obj = el.jsonObject
            val store = obj.str("store_name") ?: continue
            val updated = obj.str("updated_at") ?: continue
            out[store] = updated
        }
        out
    }

    internal suspend fun upsertUserDataRow(
        userId: String,
        storeName: String,
        payload: JsonObject,
        updatedAtIso: String,
    ): String = withContext(Dispatchers.IO) {
        val token = ensureValidAccessToken() ?: throw IllegalStateException("Not authenticated")
        val row = buildJsonObject {
            put("user_id", userId)
            put("store_name", storeName)
            put("payload", payload)
            put("updated_at", updatedAtIso)
        }
        val raw = executeRequest(
            method = "POST",
            url = "$baseUrl/rest/v1/user_data?on_conflict=user_id,store_name",
            body = row.toString(),
            accessToken = token,
            extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates,return=representation"),
        )
        runCatching {
            val arr = json.parseToJsonElement(raw).jsonArray
            arr.firstOrNull()?.jsonObject?.str("updated_at")
        }.getOrNull() ?: updatedAtIso
    }

    private suspend fun claimProfileAndDisplayName(
        userId: String,
        username: String,
        displayName: String,
        accessToken: String,
    ) {
        val profileBody = buildJsonObject {
            put("id", userId)
            put("username", username)
        }
        runCatching {
            executeRequest(
                method = "POST",
                url = "$baseUrl/rest/v1/profiles?on_conflict=id",
                body = profileBody.toString(),
                accessToken = accessToken,
                extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
            )
        }.onFailure { err ->
            Timber.tag("SupabaseAuth").w(err, "profiles upsert failed")
        }
        runCatching {
            upsertDisplayName(userId, displayName, accessToken)
        }.onFailure { err ->
            Timber.tag("SupabaseAuth").w(err, "display_names upsert failed")
        }
    }

    private suspend fun upsertDisplayName(userId: String, displayName: String, accessToken: String) {
        val body = buildJsonObject {
            put("user_id", userId)
            put("name", displayName)
        }
        executeRequest(
            method = "POST",
            url = "$baseUrl/rest/v1/display_names?on_conflict=user_id",
            body = body.toString(),
            accessToken = accessToken,
            extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates,return=minimal"),
        )
    }

    private data class ProfileMeta(
        val username: String? = null,
        val displayName: String? = null,
        val avatarPath: String? = null,
    )

    private suspend fun fetchProfileMeta(userId: String, accessToken: String): ProfileMeta {
        val pRow = runCatching {
            val raw = executeRequest(
                method = "GET",
                url = "$baseUrl/rest/v1/profiles?select=username,avatar_path&id=eq.$userId",
                accessToken = accessToken,
            )
            json.parseToJsonElement(raw).jsonArray.firstOrNull()?.jsonObject
        }.getOrNull()

        val dRow = runCatching {
            val raw = executeRequest(
                method = "GET",
                url = "$baseUrl/rest/v1/display_names?select=name&user_id=eq.$userId",
                accessToken = accessToken,
            )
            json.parseToJsonElement(raw).jsonArray.firstOrNull()?.jsonObject
        }.getOrNull()

        return ProfileMeta(
            username = pRow?.str("username"),
            displayName = dRow?.str("name"),
            avatarPath = pRow?.str("avatar_path"),
        )
    }

    private suspend fun refreshProfileFromServer(userId: String, accessToken: String) {
        val meta = fetchProfileMeta(userId, accessToken)
        if (meta.username != null || meta.displayName != null || meta.avatarPath != null) {
            context.dataStore.edit { prefs ->
                meta.username?.let { prefs[SupabaseUsernameKey] = it }
                meta.displayName?.let { prefs[SupabaseDisplayNameKey] = it }
                if (meta.avatarPath != null) prefs[SupabaseAvatarPathKey] = meta.avatarPath
            }
            _session.value = _session.value.copy(
                username = meta.username ?: _session.value.username,
                displayName = meta.displayName ?: _session.value.displayName,
                avatarPath = meta.avatarPath ?: _session.value.avatarPath,
            )
        }
    }

    private suspend fun saveAccountSession(
        userId: String,
        username: String?,
        displayName: String?,
        email: String?,
        avatarPath: String?,
        accessToken: String,
        refreshToken: String,
        expiresAt: Long,
        needsUsername: Boolean,
        suggestedDisplayName: String?,
        isNewAccount: Boolean,
    ): GaanSessionInfo {
        context.dataStore.edit { prefs ->
            prefs[SupabaseAuthModeKey] = GaanAuthMode.ACCOUNT.name
            prefs[SupabaseUserIdKey] = userId
            prefs[SupabaseOnboardingSeenKey] = true
            if (username != null) prefs[SupabaseUsernameKey] = username else prefs.remove(SupabaseUsernameKey)
            if (displayName != null) prefs[SupabaseDisplayNameKey] = displayName else prefs.remove(SupabaseDisplayNameKey)
            if (email != null) prefs[SupabaseEmailKey] = email else prefs.remove(SupabaseEmailKey)
            if (avatarPath != null) prefs[SupabaseAvatarPathKey] = avatarPath else prefs.remove(SupabaseAvatarPathKey)
            prefs[SupabaseAccessTokenKey] = accessToken
            prefs[SupabaseRefreshTokenKey] = refreshToken
            prefs[SupabaseSessionExpiresAtKey] = expiresAt
            prefs[SupabaseNeedsUsernameKey] = needsUsername
            if (suggestedDisplayName != null) prefs[SupabaseSuggestedDisplayNameKey] = suggestedDisplayName
            else prefs.remove(SupabaseSuggestedDisplayNameKey)
        }
        val info = GaanSessionInfo(
            mode = GaanAuthMode.ACCOUNT,
            userId = userId,
            username = username,
            email = email,
            displayName = displayName,
            avatarPath = avatarPath,
            needsUsername = needsUsername,
            suggestedDisplayName = suggestedDisplayName,
            isNewAccount = isNewAccount,
        )
        _session.value = info
        return info
    }

    private fun executeRequest(
        method: String,
        url: String,
        body: String? = null,
        accessToken: String?,
        extraHeaders: Map<String, String> = emptyMap(),
    ): String {
        val builder = Request.Builder()
            .url(url)
            .addHeader("apikey", anonKey)
            .addHeader("Accept", "application/json")
        if (!accessToken.isNullOrBlank()) {
            builder.addHeader("Authorization", "Bearer $accessToken")
        } else {
            builder.addHeader("Authorization", "Bearer $anonKey")
        }
        extraHeaders.forEach { (k, v) -> builder.addHeader(k, v) }

        val mediaType = "application/json; charset=utf-8".toMediaType()
        when (method) {
            "GET" -> builder.get()
            "POST" -> builder.post((body ?: "{}").toRequestBody(mediaType))
            "PATCH" -> builder.patch((body ?: "{}").toRequestBody(mediaType))
            "DELETE" -> builder.delete(body?.toRequestBody(mediaType))
            else -> builder.method(method, body?.toRequestBody(mediaType))
        }

        http.newCall(builder.build()).execute().use { resp ->
            val respBody = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = extractErrorMessage(respBody) ?: "Supabase request failed (${resp.code})"
                throw IllegalStateException(msg)
            }
            return respBody
        }
    }

    private fun extractErrorMessage(raw: String): String? {
        if (raw.isBlank()) return null
        return runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            obj.str("msg")
                ?: obj.str("error_description")
                ?: obj.str("message")
                ?: obj.str("error")
        }.getOrNull()
    }

    private fun requireConfigured() {
        if (!isConfigured) {
            throw IllegalStateException("Supabase is not configured in this build.")
        }
    }

    private fun parseMode(raw: String?): GaanAuthMode =
        runCatching { GaanAuthMode.valueOf(raw.orEmpty()) }.getOrDefault(GaanAuthMode.NONE)

    private fun computeExpiresAt(obj: JsonObject): Long {
        val expiresAtSec = obj["expires_at"]?.jsonPrimitive?.longOrNull
        if (expiresAtSec != null && expiresAtSec > 0L) return expiresAtSec * 1000L
        val expiresInSec = obj["expires_in"]?.jsonPrimitive?.longOrNull ?: 3600L
        return System.currentTimeMillis() + expiresInSec * 1000L
    }

    private fun generatePkceVerifier(): String {
        val bytes = ByteArray(48)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun sha256Base64Url(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun JsonObject.str(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return el.jsonPrimitive.contentOrNull
    }
}
