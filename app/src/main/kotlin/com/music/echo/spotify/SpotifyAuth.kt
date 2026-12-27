/*
 * EchoMusic (2026)
 * © Chartreux Westia — github.com/koiverse
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package iad1tya.echo.music.spotify

import iad1tya.echo.music.spotify.models.SpotifyImage
import iad1tya.echo.music.spotify.models.SpotifyInternalToken
import iad1tya.echo.music.spotify.models.SpotifyPlaylist
import iad1tya.echo.music.spotify.models.SpotifyPlaylistOwner
import iad1tya.echo.music.spotify.models.SpotifyPlaylistTracksRef
import iad1tya.echo.music.spotify.models.SpotifySimpleAlbum
import iad1tya.echo.music.spotify.models.SpotifySimpleArtist
import iad1tya.echo.music.spotify.models.SpotifyTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.floor

/**
 * Handles Spotify authentication using the web player's internal token endpoint.
 * Uses sp_dc cookies (extracted from WebView login) to obtain access tokens
 * without requiring a Spotify Developer Client ID.
 *
 * Primarily extracts the live TOTP secret and GraphQL persisted-query hashes
 * directly from Spotify's open.spotify.com web-player bundle (mirroring Gaan iOS),
 * falling back to the community-maintained GitHub Gist if scraping fails.
 */
object SpotifyAuth {
    private const val WEB_URL = "https://open.spotify.com"
    private const val TOKEN_URL = "https://open.spotify.com/api/token"
    private const val SERVER_TIME_URL = "https://open.spotify.com/api/server-time"
    private const val NUANCE_GIST_URL =
        "https://gist.githubusercontent.com/sonic-liberation/22ed9c6ba463899e933427f7de1f0eef/raw/"
    const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    const val LOGIN_URL = "https://accounts.spotify.com/login?continue=https%3A%2F%2Fopen.spotify.com%2F"

    private val json = Json {
        isLenient = true
        ignoreUnknownKeys = true
    }

    private val webPlayerMutex = Mutex()
    @Volatile
    private var cachedPlayerSecret: WebPlayerSecret? = null

    private data class WebPlayerSecret(
        val version: Int,
        val secret: String,
    )

    @Serializable
    private data class Nuance(val s: String, val v: Int)

    @Serializable
    private data class ServerTimeResponse(val serverTime: Long)

    data class PublicEmbedPlaylist(
        val playlist: SpotifyPlaylist,
        val tracks: List<SpotifyTrack>,
        val embedAccessToken: String?,
    )

    /**
     * Fetches an internal web-player access token using session cookies and TOTP.
     * Uses Spotify's live web-player secret first (like Gaan iOS), falling back to the Gist.
     */
    suspend fun fetchAccessToken(
        spDc: String,
        spKey: String = "",
    ): Result<SpotifyInternalToken> = runCatching {
        val cookieHeader = buildString {
            append("sp_dc=$spDc")
            if (spKey.isNotEmpty()) {
                append("; sp_key=$spKey")
            }
        }

        // 1. Try live web-player TOTP (same mechanism as Gaan iOS)
        val liveAttempt = runCatching {
            mintFromWebPlayerSecret(cookieHeader, forceRefresh = false)
        }
        val token = liveAttempt.getOrElse {
            // Retry once with freshly scraped web-player script
            runCatching {
                mintFromWebPlayerSecret(cookieHeader, forceRefresh = true)
            }.getOrElse {
                // 2. Fallback to community Gist + server-time
                mintFromGist(cookieHeader)
            }
        }

        if (token.isAnonymous || token.accessToken.isBlank()) {
            throw Spotify.SpotifyException(
                401,
                "Received anonymous token — sp_dc cookie is invalid or expired",
            )
        }

        token
    }

    private suspend fun mintFromWebPlayerSecret(
        cookieHeader: String,
        forceRefresh: Boolean,
    ): SpotifyInternalToken {
        val playerSecret = getOrFetchWebPlayerSecret(forceRefresh)
            ?: throw Spotify.SpotifyException(503, "No web player secret found")
        val totp = generatePlayerTotp(playerSecret.secret, System.currentTimeMillis())
        val tokenUrl = buildString {
            append(TOKEN_URL)
            append("?reason=init")
            append("&productType=web-player")
            append("&totp=$totp")
            append("&totpServer=$totp")
            append("&totpVer=${playerSecret.version}")
        }
        val body = withContext(Dispatchers.IO) {
            httpGet(tokenUrl, mapOf("Cookie" to cookieHeader))
        }
        return json.decodeFromString<SpotifyInternalToken>(body)
    }

    private suspend fun mintFromGist(cookieHeader: String): SpotifyInternalToken {
        val nuance = fetchNuance()
        val serverTimeSec = fetchServerTime()
        val totp = generateTotp(nuance.s, serverTimeSec)

        val tokenUrl = buildString {
            append(TOKEN_URL)
            append("?reason=transport")
            append("&productType=web-player")
            append("&totp=$totp")
            append("&totpServer=$totp")
            append("&totpVer=${nuance.v}")
        }

        val body = withContext(Dispatchers.IO) {
            httpGet(tokenUrl, mapOf("Cookie" to cookieHeader))
        }
        return json.decodeFromString<SpotifyInternalToken>(body)
    }

    private suspend fun getOrFetchWebPlayerSecret(forceRefresh: Boolean): WebPlayerSecret? =
        webPlayerMutex.withLock {
            if (!forceRefresh && cachedPlayerSecret != null) {
                return@withLock cachedPlayerSecret
            }
            withContext(Dispatchers.IO) {
                runCatching {
                    val pageHtml = httpGet("$WEB_URL/", emptyMap())
                    val scriptUrl = Regex("""https://open\.spotifycdn\.com/cdn/build/web-player/web-player\.[0-9a-f]+\.js""")
                        .find(pageHtml)?.value ?: return@runCatching null
                    val script = httpGet(scriptUrl, emptyMap())

                    // Update SpotifyHashProvider hashes dynamically if present in web-player bundle
                    val remoteHashes = mutableMapOf<String, SpotifyHashProvider.RemoteHashEntry>()
                    SpotifyHashProvider.getAll().keys.forEach { op ->
                        val regex = Regex("""["']$op["']\s*,\s*["']query["']\s*,\s*["']([0-9a-f]{64})["']""")
                        regex.find(script)?.groupValues?.getOrNull(1)?.let { hash ->
                            remoteHashes[op] = SpotifyHashProvider.RemoteHashEntry(hash = hash)
                        }
                    }
                    if (remoteHashes.isNotEmpty()) {
                        SpotifyHashProvider.updateHashes(remoteHashes, SpotifyHashProvider.HashSource.REMOTE)
                    }

                    // Extract {secret:'...',version:123}
                    val secretMatches = Regex("""\{secret:(['"])((?:\\.|(?!\1).)*)\1,version:(\d+)\}""")
                        .findAll(script)
                        .mapNotNull { m ->
                            val ver = m.groupValues[3].toIntOrNull() ?: return@mapNotNull null
                            val unescaped = unescapeJsString(m.groupValues[2])
                            WebPlayerSecret(version = ver, secret = unescaped)
                        }
                        .toList()
                    val best = secretMatches.maxByOrNull { it.version }
                    if (best != null) {
                        cachedPlayerSecret = best
                    }
                    best
                }.getOrNull()
            }
        }

    /**
     * Resolves a spotify.link short URL into a Spotify playlist ID.
     */
    suspend fun resolveShortPlaylistLink(shortLink: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val connection = URL(shortLink.trim()).openConnection() as HttpURLConnection
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.setRequestProperty("User-Agent", USER_AGENT)
                val location = connection.getHeaderField("Location")
                val body = if (location.isNullOrBlank()) {
                    runCatching { connection.inputStream.bufferedReader().use { it.readText() } }.getOrNull().orEmpty()
                } else ""
                connection.disconnect()
                val target = location ?: Regex("""https://open\.spotify\.com/[^"'\s<>]+""").find(body)?.value.orEmpty()
                extractPlaylistId(target)
            }.getOrNull()
        }

    fun extractPlaylistId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        Regex("""^spotify:(?:user:[^:\s]+:)?playlist:([A-Za-z0-9]{22})$""").find(trimmed)?.let {
            return it.groupValues[1]
        }
        Regex("""open\.spotify\.com/(?:intl-[a-zA-Z-]+/)?playlist/([A-Za-z0-9]{22})""").find(trimmed)?.let {
            return it.groupValues[1]
        }
        if (Regex("""^[A-Za-z0-9]{22}$""").matches(trimmed)) return trimmed
        return null
    }

    /**
     * Fetches a public Spotify playlist via Spotify's embed page without requiring user cookies.
     */
    suspend fun fetchPublicEmbedPlaylist(playlistId: String): Result<PublicEmbedPlaylist> =
        withContext(Dispatchers.IO) {
            runCatching {
                val html = httpGet("$WEB_URL/embed/playlist/$playlistId", emptyMap())
                val nextData = Regex("""<script id="__NEXT_DATA__" type="application/json">([\s\S]*?)</script>""")
                    .find(html)?.groupValues?.getOrNull(1)
                    ?: throw Spotify.SpotifyException(404, "That playlist is private or unavailable.")
                val root = json.parseToJsonElement(nextData).jsonObject
                val state = root["props"]?.jsonObject
                    ?.get("pageProps")?.jsonObject
                    ?.get("state")?.jsonObject
                    ?: throw Spotify.SpotifyException(500, "Unexpected Spotify embed structure.")
                val entity = state["data"]?.jsonObject?.get("entity")?.jsonObject
                    ?: throw Spotify.SpotifyException(404, "That playlist is private or no longer exists.")

                val title = entity.str("name") ?: entity.str("title") ?: "Spotify playlist"
                val subtitle = entity.str("subtitle")
                val coverUrl = largestCoverUrl(entity["coverArt"]?.jsonObject?.get("sources") as? JsonArray)
                val accessToken = state["settings"]?.jsonObject
                    ?.get("session")?.jsonObject
                    ?.str("accessToken")

                val tracks = (entity["trackList"] as? JsonArray)?.mapNotNull { item ->
                    val obj = item as? JsonObject ?: return@mapNotNull null
                    val trackTitle = obj.str("title") ?: return@mapNotNull null
                    val uri = obj.str("uri").orEmpty()
                    val trackId = Regex("""^spotify:track:([A-Za-z0-9]{22})$""").find(uri)?.groupValues?.get(1)
                        ?: return@mapNotNull null
                    val artistText = obj.str("subtitle").orEmpty()
                    val durationMs = obj["duration"]?.jsonPrimitive?.intOrNull ?: 0
                    val explicit = obj["isExplicit"]?.jsonPrimitive?.booleanOrNull ?: false
                    SpotifyTrack(
                        id = trackId,
                        name = trackTitle,
                        uri = uri,
                        durationMs = durationMs,
                        explicit = explicit,
                        artists = artistText.split(",")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                            .map { SpotifySimpleArtist(id = "", name = it) },
                        album = coverUrl?.let {
                            SpotifySimpleAlbum(
                                id = "",
                                name = "",
                                images = listOf(SpotifyImage(url = it)),
                            )
                        },
                    )
                }.orEmpty()

                val playlist = SpotifyPlaylist(
                    id = playlistId,
                    name = title,
                    images = coverUrl?.let { listOf(SpotifyImage(url = it)) } ?: emptyList(),
                    owner = subtitle?.let { SpotifyPlaylistOwner(id = "", displayName = it) },
                    tracks = SpotifyPlaylistTracksRef(total = tracks.size),
                )

                PublicEmbedPlaylist(
                    playlist = playlist,
                    tracks = tracks,
                    embedAccessToken = accessToken,
                )
            }
        }

    private fun largestCoverUrl(sources: JsonArray?): String? {
        sources ?: return null
        return sources.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val url = obj.str("url")?.takeIf { it.startsWith("https://") } ?: return@mapNotNull null
            val width = obj["width"]?.jsonPrimitive?.intOrNull ?: 0
            url to width
        }.maxByOrNull { it.second }?.first
    }

    private fun JsonObject.str(key: String): String? {
        val el = this[key] ?: return null
        if (el is JsonNull) return null
        return el.jsonPrimitive.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun unescapeJsString(body: String): String {
        val sb = StringBuilder(body.length)
        var i = 0
        while (i < body.length) {
            val c = body[i]
            if (c == '\\' && i + 1 < body.length) {
                val next = body[i + 1]
                when (next) {
                    'n' -> { sb.append('\n'); i += 2 }
                    'r' -> { sb.append('\r'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    'b' -> { sb.append('\b'); i += 2 }
                    'f' -> { sb.append('\u000C'); i += 2 }
                    'x' -> if (i + 3 < body.length) {
                        val code = body.substring(i + 2, i + 4).toIntOrNull(16)
                        if (code != null) { sb.append(code.toChar()); i += 4 } else { sb.append(next); i += 2 }
                    } else { sb.append(next); i += 2 }
                    'u' -> if (i + 2 < body.length && body[i + 2] == '{') {
                        val end = body.indexOf('}', i + 3)
                        if (end > i + 3) {
                            val cp = body.substring(i + 3, end).toIntOrNull(16)
                            if (cp != null) { sb.appendCodePoint(cp); i = end + 1 } else { sb.append(next); i += 2 }
                        } else { sb.append(next); i += 2 }
                    } else if (i + 5 < body.length) {
                        val code = body.substring(i + 2, i + 6).toIntOrNull(16)
                        if (code != null) { sb.append(code.toChar()); i += 6 } else { sb.append(next); i += 2 }
                    } else { sb.append(next); i += 2 }
                    else -> { sb.append(next); i += 2 }
                }
            } else {
                sb.append(c)
                i++
            }
        }
        return sb.toString()
    }

    private fun generatePlayerTotp(secret: String, epochMs: Long): String {
        val transformed = secret.mapIndexed { i, ch ->
            (ch.code xor ((i % 33) + 9)).toChar()
        }.joinToString("")
        val key = transformed.toByteArray(Charsets.UTF_8)
        return hotp(key, epochMs / 30_000L)
    }

    private fun hotp(key: ByteArray, counter: Long): String {
        val timeBytes = ByteArray(8)
        var value = counter
        for (i in 7 downTo 0) {
            timeBytes[i] = (value and 0xFF).toByte()
            value = value shr 8
        }
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "HmacSHA1"))
        val hash = mac.doFinal(timeBytes)
        val offset = hash[hash.size - 1].toInt() and 0x0F
        val code = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        return (code % 1_000_000).toString().padStart(6, '0')
    }

    private suspend fun fetchNuance(): Nuance = withContext(Dispatchers.IO) {
        val body = try {
            httpGet(NUANCE_GIST_URL, emptyMap())
        } catch (e: Exception) {
            throw Spotify.SpotifyException(
                503,
                "Failed to fetch TOTP secret from gist: ${e.message}",
            )
        }
        val nuances = json.decodeFromString<List<Nuance>>(body)
        nuances.maxByOrNull { it.v }
            ?: throw Spotify.SpotifyException(500, "No nuance data found in gist")
    }

    private suspend fun fetchServerTime(): Long = withContext(Dispatchers.IO) {
        val body = try {
            httpGet(SERVER_TIME_URL, emptyMap())
        } catch (e: Exception) {
            throw Spotify.SpotifyException(
                503,
                "Failed to fetch Spotify server time: ${e.message}",
            )
        }
        val response = json.decodeFromString<ServerTimeResponse>(body)
        response.serverTime
    }

    /**
     * Generates a 6-digit TOTP using HMAC-SHA1 (RFC 6238).
     * @param secret Base32-encoded shared secret
     * @param serverTimeSec Spotify server time in seconds since epoch
     */
    private fun generateTotp(secret: String, serverTimeSec: Long): String {
        val key = base32Decode(secret)
        val interval = 30L
        val timeStep = floor(serverTimeSec.toDouble() / interval).toLong()

        val timeBytes = ByteArray(8)
        var value = timeStep
        for (i in 7 downTo 0) {
            timeBytes[i] = (value and 0xFF).toByte()
            value = value shr 8
        }

        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "HmacSHA1"))
        val hash = mac.doFinal(timeBytes)

        val offset = hash[hash.size - 1].toInt() and 0x0F
        val code = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)

        val otp = code % 1_000_000
        return otp.toString().padStart(6, '0')
    }

    private fun base32Decode(input: String): ByteArray {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        val cleaned = input.uppercase().replace("=", "")

        val output = mutableListOf<Byte>()
        var buffer = 0
        var bitsLeft = 0

        for (c in cleaned) {
            val value = alphabet.indexOf(c)
            if (value < 0) continue
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                output.add(((buffer shr bitsLeft) and 0xFF).toByte())
            }
        }

        return output.toByteArray()
    }

    private fun httpGet(urlString: String, extraHeaders: Map<String, String>): String {
        val connection = URL(urlString).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "GET"
            connection.instanceFollowRedirects = true
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("User-Agent", USER_AGENT)
            connection.setRequestProperty("Accept", "application/json, text/plain, */*")
            connection.setRequestProperty("Accept-Language", "en")
            for ((key, value) in extraHeaders) {
                connection.setRequestProperty(key, value)
            }

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                val errorBody = connection.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                throw Spotify.SpotifyException(
                    responseCode,
                    "HTTP $responseCode: $errorBody",
                )
            }

            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }


}
