package com.ishtiaquddin.hisaab.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Lightweight OkHttp WebSocket client for Pusher Channels protocol v7.
 * Provides instant (<100ms) real-time delivery of E2EE messages, typing indicators,
 * and read receipts while keeping existing HTTP polling as a resilient fallback.
 */
class PusherChatSocket(
    private val scope: CoroutineScope,
    private val authenticateChannel: suspend (socketId: String, channelName: String) -> Result<String>,
    private val onNewMessage: (fromUsername: String, message: ChatMessageItem) -> Unit,
    private val onTyping: (fromUsername: String, isTyping: Boolean) -> Unit,
    private val onMessagesRead: (byUsername: String) -> Unit,
    private val onMessagesDelivered: (byUsername: String) -> Unit = {},
    private val onMessageDeleted: (messageId: String) -> Unit = {}
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(45, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var webSocket: WebSocket? = null
    @Volatile
    private var shouldRun = false
    private var activeKey = ""
    private var activeCluster = ""
    private var activeChannel = ""
    private var reconnectJob: Job? = null
    private var pingJob: Job? = null
    private var reconnectAttempt = 0
    @Volatile
    private var connectionGeneration = 0L

    val isConnected: Boolean
        get() = shouldRun && webSocket != null

    fun connect(key: String, cluster: String, channelName: String) {
        if (key.isBlank() || cluster.isBlank() || channelName.isBlank()) return
        if (shouldRun && webSocket != null &&
            activeKey == key && activeCluster == cluster && activeChannel == channelName
        ) {
            return
        }
        disconnect()
        activeKey = key
        activeCluster = cluster
        activeChannel = channelName
        shouldRun = true
        reconnectAttempt = 0
        val gen = ++connectionGeneration
        openSocket(gen)
    }

    fun disconnect() {
        shouldRun = false
        connectionGeneration++
        reconnectJob?.cancel()
        reconnectJob = null
        pingJob?.cancel()
        pingJob = null
        webSocket?.close(1000, "Client closed")
        webSocket = null
    }

    private fun openSocket(gen: Long) {
        if (!shouldRun || gen != connectionGeneration) return
        val url = "wss://ws-$activeCluster.pusher.com/app/$activeKey?protocol=7&client=android&version=1.0"
        val req = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(req, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (gen != connectionGeneration || !shouldRun) return
                handleIncomingFrame(webSocket, text, gen)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (gen != connectionGeneration) return
                if (this@PusherChatSocket.webSocket === webSocket) this@PusherChatSocket.webSocket = null
                pingJob?.cancel()
                scheduleReconnect(gen)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (gen != connectionGeneration) return
                if (this@PusherChatSocket.webSocket === webSocket) this@PusherChatSocket.webSocket = null
                pingJob?.cancel()
                scheduleReconnect(gen)
            }
        })
    }

    private fun startPingLoop(ws: WebSocket, gen: Long) {
        pingJob?.cancel()
        pingJob = scope.launch(Dispatchers.IO) {
            while (isActive && shouldRun && gen == connectionGeneration && webSocket === ws) {
                delay(60_000L)
                if (!shouldRun || gen != connectionGeneration || webSocket !== ws) break
                runCatching { ws.send("""{"event":"pusher:ping","data":{}}""") }
            }
        }
    }

    private fun scheduleReconnect(gen: Long) {
        if (!shouldRun || gen != connectionGeneration) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch(Dispatchers.IO) {
            val delayMs = (2_000L * (1L shl reconnectAttempt.coerceAtMost(4))).coerceAtMost(30_000L)
            reconnectAttempt++
            delay(delayMs)
            if (shouldRun && isActive && gen == connectionGeneration && webSocket == null) {
                openSocket(gen)
            }
        }
    }

    private fun handleIncomingFrame(ws: WebSocket, raw: String, gen: Long) {
        if (!shouldRun || gen != connectionGeneration) return
        runCatching {
            val frame = JSONObject(raw)
            val event = frame.optString("event", "")
            val dataRaw = frame.optString("data", "")
            when (event) {
                "pusher:connection_established" -> {
                    reconnectAttempt = 0
                    startPingLoop(ws, gen)
                    val socketId = JSONObject(dataRaw).optString("socket_id", "")
                    if (socketId.isNotBlank()) {
                        val channel = activeChannel
                        scope.launch(Dispatchers.IO) {
                            authenticateChannel(socketId, channel).onSuccess { authToken ->
                                if (!shouldRun || gen != connectionGeneration || webSocket !== ws) return@onSuccess
                                val sub = JSONObject().apply {
                                    put("event", "pusher:subscribe")
                                    put("data", JSONObject().apply {
                                        put("channel", channel)
                                        put("auth", authToken)
                                    })
                                }.toString()
                                ws.send(sub)
                            }
                        }
                    }
                }
                "new-message" -> {
                    parseNewMessageEvent(dataRaw)?.let { (fromUser, msg) ->
                        onNewMessage(fromUser, msg)
                    }
                }
                "typing" -> {
                    parseTypingEvent(dataRaw)?.let { (fromUser, typing) ->
                        onTyping(fromUser, typing)
                    }
                }
                "messages-read" -> {
                    val byUser = JSONObject(dataRaw).optString("byUsername", "")
                    if (byUser.isNotBlank()) onMessagesRead(byUser)
                }
                "messages-delivered" -> {
                    val byUser = JSONObject(dataRaw).optString("byUsername", "")
                    if (byUser.isNotBlank()) onMessagesDelivered(byUser)
                }
                "message-deleted" -> {
                    val msgId = JSONObject(dataRaw).optString("messageId", "")
                    if (msgId.isNotBlank()) onMessageDeleted(msgId)
                }
            }
        }
    }

    companion object {
        internal fun parseNewMessageEvent(dataRaw: String): Pair<String, ChatMessageItem>? = runCatching {
            val obj = JSONObject(dataRaw)
            val fromUser = obj.optString("fromUsername", "")
            val m = obj.optJSONObject("message") ?: return null
            val item = ChatMessageItem(
                id = m.optString("id"),
                fromUsername = m.optString("fromUsername"),
                toUsername = m.optString("toUsername"),
                text = m.optString("text"),
                fromMe = m.optBoolean("fromMe", false),
                isRead = m.optBoolean("isRead", false),
                createdAtMs = m.optLong("createdAtMs", System.currentTimeMillis())
            )
            fromUser to item
        }.getOrNull()

        internal fun parseTypingEvent(dataRaw: String): Pair<String, Boolean>? = runCatching {
            val obj = JSONObject(dataRaw)
            val fromUser = obj.optString("fromUsername", "")
            if (fromUser.isBlank()) return null
            fromUser to obj.optBoolean("isTyping", false)
        }.getOrNull()
    }
}
