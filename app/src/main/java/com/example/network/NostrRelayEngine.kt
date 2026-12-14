package com.example.network

import android.util.Log
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

class NostrRelayEngine(
    private val relayUrls: List<String> = DEFAULT_RELAYS
) {
    companion object {
        private const val TAG = "NostrRelayEngine"

        val DEFAULT_RELAYS = listOf(
            "wss://relay.damus.io",
            "wss://nos.lol",
            "wss://relay.primal.net",
            "wss://relay.nostr.band",
            "wss://nostr.mom",
            "wss://relay.snort.social"
        )
    }

    private val client = OkHttpClient.Builder()
        .pingInterval(25, TimeUnit.SECONDS)
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val sockets = ConcurrentHashMap<String, WebSocket>()
    private val openRelays = ConcurrentHashMap.newKeySet<String>()
    private val seenEventIds = ConcurrentHashMap.newKeySet<String>()
    private val activeSubscriptions = ConcurrentHashMap<String, JSONObject>()
    private val pendingOutbound = CopyOnWriteArrayList<NostrEvent>()

    private data class OneShotQuery(
        val results: CopyOnWriteArrayList<NostrEvent> = CopyOnWriteArrayList(),
        val eoseCount: MutableStateFlow<Int> = MutableStateFlow(0),
        val firstMatchDeferred: CompletableDeferred<Unit> = CompletableDeferred()
    )

    private val oneShotQueries = ConcurrentHashMap<String, OneShotQuery>()

    private val _connectedCount = MutableStateFlow(0)
    val connectedCount: StateFlow<Int> = _connectedCount.asStateFlow()
    val totalRelayCount: Int get() = relayUrls.size

    private val _incomingEvents = MutableSharedFlow<NostrEvent>(
        replay = 0,
        extraBufferCapacity = 256,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )
    val incomingEvents: SharedFlow<NostrEvent> = _incomingEvents.asSharedFlow()

    @Volatile
    private var started = false

    fun start() {
        if (started) return
        started = true
        relayUrls.forEach { url ->
            if (url.startsWith("wss://")) {
                connectRelay(url, attempt = 0)
            }
        }
    }

    fun reconnectDisconnected() {
        if (!started) {
            start()
            return
        }
        relayUrls.forEach { url ->
            if (url.startsWith("wss://") && !openRelays.contains(url)) {
                sockets.remove(url)?.cancel()
                connectRelay(url, attempt = 0)
            }
        }
    }

    fun shutdown() {
        started = false
        sockets.values.forEach { it.close(1000, "shutdown") }
        sockets.clear()
        openRelays.clear()
        _connectedCount.value = 0
        scope.cancel()
    }

    fun subscribePersistent(subId: String, filter: JSONObject) {
        activeSubscriptions[subId] = filter
        val frame = NostrProtocol.buildReqFrame(subId, filter)
        sockets.values.forEach { ws ->
            ws.send(frame)
        }
    }

    fun unsubscribePersistent(subId: String) {
        activeSubscriptions.remove(subId)
        val frame = NostrProtocol.buildCloseFrame(subId)
        sockets.values.forEach { ws ->
            ws.send(frame)
        }
    }

    fun publishEvent(event: NostrEvent) {
        seenEventIds.add(event.id)
        val frame = NostrProtocol.buildEventFrame(event)
        var sentCount = 0
        sockets.values.forEach { ws ->
            if (ws.send(frame)) sentCount++
        }
        if (sentCount == 0) {
            if (pendingOutbound.size > 60) {
                pendingOutbound.removeAt(0)
            }
            pendingOutbound.add(event)
        }
    }

    suspend fun queryOnce(
        filter: JSONObject,
        timeoutMs: Long = 3500L,
        returnOnFirstMatch: Boolean = false
    ): List<NostrEvent> = withContext(Dispatchers.IO) {
        if (openRelays.isEmpty()) {
            withTimeoutOrNull(2500L) {
                _connectedCount.first { it > 0 }
            }
        }

        val subId = "q_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val query = OneShotQuery()
        oneShotQueries[subId] = query

        val frame = NostrProtocol.buildReqFrame(subId, filter)
        val targetCount = sockets.values.count { it.send(frame) }.coerceAtLeast(1)

        try {
            withTimeoutOrNull(timeoutMs) {
                if (returnOnFirstMatch) {
                    val waitFirst = async { query.firstMatchDeferred.await() }
                    val waitAllEose = async {
                        query.eoseCount.first { it >= targetCount }
                    }
                    try {
                        while (!waitFirst.isCompleted && !waitAllEose.isCompleted) {
                            delay(50)
                        }
                    } finally {
                        waitFirst.cancel()
                        waitAllEose.cancel()
                    }
                } else {
                    query.eoseCount.first { it >= targetCount }
                }
            }
        } finally {
            oneShotQueries.remove(subId)
            val closeFrame = NostrProtocol.buildCloseFrame(subId)
            sockets.values.forEach { it.send(closeFrame) }
        }

        query.results.distinctBy { it.id }.sortedByDescending { it.createdAt }
    }

    private fun connectRelay(url: String, attempt: Int) {
        if (!started) return
        val request = Request.Builder().url(url).build()
        val ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                sockets[url] = webSocket
                openRelays.add(url)
                _connectedCount.value = openRelays.size
                Log.d(TAG, "Connected to relay: $url (${openRelays.size}/$totalRelayCount)")

                activeSubscriptions.forEach { (subId, filter) ->
                    webSocket.send(NostrProtocol.buildReqFrame(subId, filter))
                }
                pendingOutbound.toList().forEach { ev ->
                    webSocket.send(NostrProtocol.buildEventFrame(ev))
                }
                if (openRelays.isNotEmpty()) {
                    pendingOutbound.clear()
                }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleRelayMessage(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
                handleDisconnect(url, attempt)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                handleDisconnect(url, attempt)
            }
        })
        sockets[url] = ws
    }

    private fun handleDisconnect(url: String, attempt: Int) {
        sockets.remove(url)
        openRelays.remove(url)
        _connectedCount.value = openRelays.size
        if (!started) return
        val backoffMs = (1500L shl attempt.coerceAtMost(4)).coerceAtMost(25_000L)
        scope.launch {
            delay(backoffMs)
            if (started && !openRelays.contains(url)) {
                connectRelay(url, attempt + 1)
            }
        }
    }

    private fun handleRelayMessage(raw: String) {
        try {
            val arr = JSONArray(raw)
            if (arr.length() < 2) return
            when (arr.optString(0)) {
                "EVENT" -> {
                    if (arr.length() < 3) return
                    val subId = arr.optString(1)
                    val evObj = arr.optJSONObject(2) ?: return
                    val verified = NostrProtocol.parseAndVerifyEvent(evObj) ?: return

                    oneShotQueries[subId]?.let { query ->
                        query.results.add(verified)
                        query.firstMatchDeferred.complete(Unit)
                        return
                    }

                    if (seenEventIds.size > 4000) {
                        seenEventIds.clear()
                    }
                    if (seenEventIds.add(verified.id)) {
                        _incomingEvents.tryEmit(verified)
                    }
                }

                "EOSE" -> {
                    val subId = arr.optString(1)
                    oneShotQueries[subId]?.let { query ->
                        query.eoseCount.value += 1
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    private suspend fun <T> StateFlow<T>.first(predicate: (T) -> Boolean): T {
        val deferred = CompletableDeferred<T>()
        val job = scope.launch {
            collect { value ->
                if (predicate(value)) {
                    deferred.complete(value)
                    cancel()
                }
            }
        }
        return try {
            deferred.await()
        } finally {
            job.cancel()
        }
    }
}
