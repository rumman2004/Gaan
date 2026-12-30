package iad1tya.echo.music.supabase

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import timber.log.Timber
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

internal class SupabaseRealtimeClient(
    private val authManager: SupabaseAuthManager,
    private val onRemoteChange: (storeName: String?) -> Unit,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val refCounter = AtomicInteger(1)
    private val active = AtomicBoolean(false)

    @Volatile
    private var currentUserId: String? = null
    @Volatile
    private var ws: WebSocket? = null
    @Volatile
    private var connected = false
    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var connectAttempt = 0

    fun start(userId: String) {
        if (userId.isBlank() || !authManager.isConfigured) return
        val changedUser = currentUserId != userId
        currentUserId = userId
        active.set(true)
        if (changedUser) {
            disconnectSocket()
        }
        if (ws == null) {
            connectNow()
        }
    }

    fun stop() {
        active.set(false)
        reconnectJob?.cancel()
        reconnectJob = null
        connectAttempt = 0
        disconnectSocket()
    }

    fun sendSyncPing(storeName: String) {
        val uid = currentUserId ?: return
        val socket = ws ?: return
        if (!connected) return
        val msg = buildJsonObject {
            put("topic", "realtime:gaan-sync:$uid")
            put("event", "broadcast")
            put("payload", buildJsonObject {
                put("type", "broadcast")
                put("event", "sync_ping")
                put("payload", buildJsonObject {
                    put("store", storeName)
                    put("at", System.currentTimeMillis())
                })
            })
            put("ref", refCounter.getAndIncrement().toString())
        }.toString()
        runCatching { socket.send(msg) }
    }

    private fun connectNow() {
        val uid = currentUserId ?: return
        if (!active.get()) return
        reconnectJob?.cancel()
        scope.launch {
            val token = authManager.validAccessToken()
            if (token.isNullOrBlank()) {
                scheduleReconnect()
                return@launch
            }
            disconnectSocket()

            val encodedKey = URLEncoder.encode(authManager.publicAnonKey, "UTF-8")
            val wsUrl = "${authManager.realtimeUrl}?apikey=$encodedKey&vsn=1.0.0"
            val req = Request.Builder().url(wsUrl).build()

            ws = client.newWebSocket(
                req,
                object : WebSocketListener() {
                    override fun onOpen(webSocket: WebSocket, response: Response) {
                        response.close()
                        connected = true
                        connectAttempt = 0
                        joinChannels(webSocket, uid, token)
                        startHeartbeat(webSocket)
                        Timber.tag(TAG).d("Supabase Realtime connected")
                    }

                    override fun onMessage(webSocket: WebSocket, text: String) {
                        handleMessage(text)
                    }

                    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                        connected = false
                        stopHeartbeat()
                        ws = null
                        if (active.get()) scheduleReconnect()
                    }

                    override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                        connected = false
                        stopHeartbeat()
                        ws = null
                        if (active.get()) scheduleReconnect()
                    }

                    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                        response?.close()
                        connected = false
                        stopHeartbeat()
                        ws = null
                        Timber.tag(TAG).v(t, "Supabase Realtime disconnected")
                        if (active.get()) scheduleReconnect()
                    }
                },
            )
        }
    }

    private fun joinChannels(webSocket: WebSocket, userId: String, token: String) {
        val dbJoin = buildJsonObject {
            put("topic", "realtime:public:user_data:user_id=eq.$userId")
            put("event", "phx_join")
            put("payload", buildJsonObject {
                put("config", buildJsonObject {
                    put("broadcast", buildJsonObject { put("self", false) })
                    put("presence", buildJsonObject { put("key", "") })
                    put("postgres_changes", buildJsonArray {
                        add(buildJsonObject {
                            put("event", "*")
                            put("schema", "public")
                            put("table", "user_data")
                            put("filter", "user_id=eq.$userId")
                        })
                    })
                })
                put("access_token", token)
            })
            put("ref", refCounter.getAndIncrement().toString())
        }.toString()

        val broadcastJoin = buildJsonObject {
            put("topic", "realtime:gaan-sync:$userId")
            put("event", "phx_join")
            put("payload", buildJsonObject {
                put("config", buildJsonObject {
                    put("private", true)
                    put("broadcast", buildJsonObject { put("self", false) })
                })
                put("access_token", token)
            })
            put("ref", refCounter.getAndIncrement().toString())
        }.toString()

        webSocket.send(dbJoin)
        webSocket.send(broadcastJoin)
    }

    private fun startHeartbeat(webSocket: WebSocket) {
        stopHeartbeat()
        heartbeatJob = scope.launch {
            while (isActive && active.get() && connected) {
                delay(25_000L)
                val hb = buildJsonObject {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", buildJsonObject {})
                    put("ref", refCounter.getAndIncrement().toString())
                }.toString()
                val ok = runCatching { webSocket.send(hb) }.getOrDefault(false)
                if (!ok) break
            }
        }
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
    }

    private fun scheduleReconnect() {
        if (!active.get()) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val backoff = when {
                connectAttempt < 2 -> 2_500L
                connectAttempt < 5 -> 6_000L
                else -> 15_000L
            }
            connectAttempt++
            delay(backoff)
            if (active.get()) connectNow()
        }
    }

    private fun disconnectSocket() {
        connected = false
        stopHeartbeat()
        val socket = ws
        ws = null
        runCatching { socket?.close(1000, "stop") }
    }

    private fun handleMessage(raw: String) {
        runCatching {
            val obj = json.parseToJsonElement(raw).jsonObject
            val event = obj["event"]?.jsonPrimitive?.contentOrNull ?: return
            when (event) {
                "postgres_changes" -> {
                    val data = obj["payload"]?.jsonObject?.get("data")?.jsonObject
                    val record = data?.get("record")?.jsonObject ?: data?.get("old_record")?.jsonObject
                    val store = record?.get("store_name")?.jsonPrimitive?.contentOrNull
                    onRemoteChange(store)
                }
                "broadcast" -> {
                    val payloadObj = obj["payload"]?.jsonObject
                    if (payloadObj?.get("event")?.jsonPrimitive?.contentOrNull == "sync_ping") {
                        val store = payloadObj["payload"]?.jsonObject?.get("store")?.jsonPrimitive?.contentOrNull
                        onRemoteChange(store)
                    }
                }
            }
        }
    }

    companion object {
        private const val TAG = "SupabaseRealtime"
    }
}
