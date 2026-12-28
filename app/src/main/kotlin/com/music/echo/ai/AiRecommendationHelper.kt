package iad1tya.echo.music.ai

import android.content.Context
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import dagger.hilt.android.EntryPointAccessors
import iad1tya.echo.music.constants.AiProviderKey
import iad1tya.echo.music.constants.OpenRouterApiKey
import iad1tya.echo.music.constants.OpenRouterBaseUrlKey
import iad1tya.echo.music.constants.OpenRouterModelKey
import iad1tya.echo.music.db.entities.PlaylistEntity
import iad1tya.echo.music.db.entities.PlaylistSongMap
import iad1tya.echo.music.db.entities.Song
import iad1tya.echo.music.di.SupabaseEntryPoint
import iad1tya.echo.music.models.toMediaMetadata
import iad1tya.echo.music.utils.dataStore
import iad1tya.echo.music.utils.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.util.Calendar
import java.util.concurrent.TimeUnit

object AiRecommendationHelper {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private const val PLAYLIST_NAME = "Recommended by AI"

    private data class SuggestedTrackItem(
        val title: String,
        val artist: String,
    )

    suspend fun generateRecommendations(
        context: Context,
        onLog: (suspend (String) -> Unit)? = null
    ) = withContext(Dispatchers.IO) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            SupabaseEntryPoint::class.java,
        )
        val database = entryPoint.musicDatabase()
        val authManager = entryPoint.supabaseAuthManager()

        onLog?.invoke("Analyzing your listening history...")
        val topSongs: List<Song> = database.topSongs(20).firstOrNull() ?: emptyList()
        val likedSongs: List<Song> = database.likedSongsByPlayTimeAsc().firstOrNull()?.take(20) ?: emptyList()
        val recentEvents = database.events().firstOrNull()?.take(15)?.map { it.song } ?: emptyList()

        val combined = (topSongs + likedSongs + recentEvents).distinctBy { it.song.id }
        if (combined.isEmpty()) {
            onLog?.invoke("Not enough listening history found.")
            return@withContext
        }

        val tasteList = combined.take(25).map { songObj ->
            val artists = songObj.artists.joinToString(", ") { it.name }.ifBlank { "Unknown Artist" }
            "${songObj.song.title} by $artists"
        }
        val avoidList = recentEvents.take(10).map { songObj ->
            "${songObj.song.title} by ${songObj.artists.joinToString(", ") { it.name }}"
        }
        val period = timeOfDayLabel()

        val systemPrompt =
            "You are GAAN's personal music curator. Recommend 16 varied, specific songs tailored to the listener's taste and time of day ($period). Avoid songs in the recently played list. Return strictly valid JSON with a \"songs\" array where each item has \"title\" and \"artist\"."

        val userPrompt = JSONObject().apply {
            put("timeOfDay", period)
            put("likedAndTop", JSONArray(tasteList))
            put("recentlyPlayedToAvoid", JSONArray(avoidList))
            put("count", 16)
        }.toString()

        // 1. Try shared Supabase Edge Function (`ai-home-recs`) first when signed into GAAN Cloud
        var suggestions: List<SuggestedTrackItem> = emptyList()
        if (authManager.isConfigured) {
            authManager.restoreSession()
            if (authManager.session.value.isSignedInAccount) {
                onLog?.invoke("Requesting curated picks from GAAN Cloud AI...")
                val edgeResult = authManager.invokeAiHomeRecs(
                    systemPrompt = systemPrompt,
                    userPrompt = userPrompt,
                )
                if (edgeResult?.data != null) {
                    suggestions = parseSuggestionsFromJsonElement(edgeResult.data)
                    if (suggestions.isNotEmpty() && !edgeResult.provider.isNullOrBlank()) {
                        onLog?.invoke("Received ${suggestions.size} picks via ${edgeResult.provider}...")
                    }
                }
            }
        }

        // 2. Fallback to user-configured direct AI provider in AI Settings
        if (suggestions.isEmpty()) {
            onLog?.invoke("Connecting to configured AI provider...")
            suggestions = queryConfiguredDirectProvider(context, "$systemPrompt\n\n$userPrompt", onLog)
        }

        // 3. Resolve with InnerTube (YouTube Music) concurrently, or fall back to taste-based related picks
        val resolvedSongs: List<SongItem> = if (suggestions.isNotEmpty()) {
            onLog?.invoke("Found ${suggestions.size} songs. Searching YouTube Music...")
            val semaphore = Semaphore(4)
            coroutineScope {
                suggestions.mapIndexed { idx, item ->
                    async {
                        semaphore.withPermit {
                            onLog?.invoke("Searching [${idx + 1}/${suggestions.size}]: ${item.title} - ${item.artist}")
                            val query = "${item.title} ${item.artist}".trim()
                            val result = YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                            result?.items?.firstOrNull() as? SongItem
                        }
                    }
                }.awaitAll().filterNotNull().distinctBy { it.id }
            }
        } else {
            onLog?.invoke("Building personalized picks from your listening taste...")
            resolveFallbackFromSeeds(combined, recentEvents)
        }

        if (resolvedSongs.isEmpty()) {
            onLog?.invoke("Failed to find any recommended songs.")
            return@withContext
        }

        // 4. Automatically update the "Recommended by AI" playlist (reusing existing one cleanly)
        onLog?.invoke("Updating \"Recommended by AI\" playlist...")
        val now = LocalDateTime.now()
        val matchingPlaylists = database.searchPlaylists(PLAYLIST_NAME).firstOrNull()
            ?.filter { it.playlist.name == PLAYLIST_NAME }
            .orEmpty()
        var playlist = matchingPlaylists
            .sortedWith(compareByDescending<iad1tya.echo.music.db.entities.Playlist> { it.songCount }
                .thenByDescending { it.playlist.lastUpdateTime ?: it.playlist.createdAt })
            .firstOrNull()?.playlist

        database.withTransaction {
            if (playlist == null) {
                playlist = PlaylistEntity(
                    name = PLAYLIST_NAME,
                    bookmarkedAt = now,
                    lastUpdateTime = now,
                    isLocal = true,
                    isEditable = true,
                )
                insert(playlist!!)
            } else {
                clearPlaylist(playlist!!.id)
                update(playlist!!.copy(lastUpdateTime = now))
            }

            resolvedSongs.forEachIndexed { index, songItem ->
                insert(songItem.toMediaMetadata())
                insert(PlaylistSongMap(playlistId = playlist!!.id, songId = songItem.id, position = index))
            }
        }

        onLog?.invoke("Done! Added ${resolvedSongs.size} AI picks to \"$PLAYLIST_NAME\".")
    }

    private suspend fun resolveFallbackFromSeeds(
        seeds: List<Song>,
        avoidRecent: List<Song>,
    ): List<SongItem> = coroutineScope {
        val avoidIds = avoidRecent.mapTo(HashSet()) { it.song.id }
        val picked = java.util.Collections.synchronizedList(mutableListOf<SongItem>())
        val seedSubset = seeds.shuffled().take(4)
        seedSubset.map { seed ->
            async(Dispatchers.IO) {
                val ep = YouTube.next(com.music.innertube.models.WatchEndpoint(videoId = seed.id))
                    .getOrNull()?.relatedEndpoint ?: return@async
                YouTube.related(ep).onSuccess { page ->
                    page.songs.filter { it.id !in avoidIds }.take(6).forEach { picked.add(it) }
                }
            }
        }.awaitAll()
        picked.distinctBy { it.id }.shuffled().take(16)
    }

    private suspend fun queryConfiguredDirectProvider(
        context: Context,
        prompt: String,
        onLog: (suspend (String) -> Unit)?,
    ): List<SuggestedTrackItem> {
        val aiProvider = context.dataStore.get(AiProviderKey, "OpenRouter")
        if (aiProvider == "Puter") return emptyList()

        val apiKey = context.dataStore.get(OpenRouterApiKey, "")
        val baseUrl = context.dataStore.get(OpenRouterBaseUrlKey, "https://openrouter.ai/api/v1/chat/completions")
        val model = context.dataStore.get(OpenRouterModelKey, "google/gemini-2.5-flash-lite")

        if (apiKey.isEmpty()) {
            onLog?.invoke("Sign in to GAAN Cloud or add an AI API key in Settings.")
            return emptyList()
        }

        val requestBody = JSONObject().apply {
            put("model", model)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", prompt)
                })
            })
        }.toString().toRequestBody("application/json".toMediaType())

        val request = Request.Builder()
            .url(baseUrl)
            .addHeader("Authorization", "Bearer $apiKey")
            .post(requestBody)
            .build()

        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            onLog?.invoke("AI Request failed: ${response.code}")
            return emptyList()
        }

        val responseString = response.body?.string() ?: return emptyList()
        val responseJson = JSONObject(responseString)
        val choices = responseJson.optJSONArray("choices") ?: return emptyList()
        val rawContent = choices.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty()
        return parseSuggestionsFromRawString(rawContent)
    }

    private fun parseSuggestionsFromJsonElement(element: JsonElement): List<SuggestedTrackItem> {
        val arr = when (element) {
            is JsonArray -> element
            is JsonObject -> (element["songs"] as? JsonArray)
                ?: (element["recommendations"] as? JsonArray)
                ?: return emptyList()
            else -> return emptyList()
        }
        return arr.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val title = (obj["title"] ?: obj["song"])?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            val artist = obj["artist"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
            if (title.isNotEmpty() && artist.isNotEmpty()) SuggestedTrackItem(title, artist) else null
        }
    }

    private fun parseSuggestionsFromRawString(raw: String): List<SuggestedTrackItem> {
        val clean = raw.replace("```json", "").replace("```", "").trim()
        return runCatching {
            val arr = if (clean.startsWith("{")) {
                JSONObject(clean).optJSONArray("songs") ?: JSONArray()
            } else {
                JSONArray(clean)
            }
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    val artist = obj.optString("artist").trim()
                    if (title.isNotEmpty()) add(SuggestedTrackItem(title, artist))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun timeOfDayLabel(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when {
            hour in 5..11 -> "morning"
            hour in 12..16 -> "afternoon"
            hour in 17..21 -> "evening"
            else -> "late night"
        }
    }
}
