package io.github.yohann69.sing.net

import android.content.Context
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import io.github.yohann69.sing.protocol.*
import io.github.yohann69.sing.protocol.ErrorBody
import io.github.yohann69.sing.protocol.Lyrics
import io.github.yohann69.sing.protocol.PairRequest
import io.github.yohann69.sing.protocol.PairResponse
import io.github.yohann69.sing.protocol.SearchResponse
import io.github.yohann69.sing.protocol.ServerMessage
import io.github.yohann69.sing.protocol.Singer
import io.github.yohann69.sing.protocol.SingProtocol
import io.github.yohann69.sing.protocol.StatsResponse
import io.github.yohann69.sing.protocol.Suggestion
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.timeout
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlin.math.min

data class Endpoint(val name: String, val host: String, val port: Int) {
    val base get() = "http://${if (host.contains(':')) "[$host]" else host}:$port"

    companion object {
        /** `sing://host:port?code=…` or the TV's `http://host:port/join?code=…`. */
        fun parse(link: String): Pair<Endpoint, String>? {
            val uri = runCatching { Uri.parse(link) }.getOrNull() ?: return null
            if (uri.scheme !in listOf("sing", "http", "https")) return null
            val host = uri.host ?: return null
            val code = uri.getQueryParameter("code") ?: return null
            val port = if (uri.port > 0) uri.port else SingProtocol.DEFAULT_PORT
            return Endpoint(uri.getQueryParameter("name") ?: host, host, port) to code
        }
    }
}

class ApiException(message: String, val code: String) : Exception(message)

/** HTTP calls to the Mac, plus the live WebSocket on the next port up. */
class SingClient(val endpoint: Endpoint, var token: String? = null) {
    /** From [unlockOwner], for owner-only calls when the Mac has an owner PIN. */
    var ownerToken: String? = null
    private val json = SingProtocol.json
    private val http = HttpClient(OkHttp) {
        // OkHttp runs the socket itself, so its own ping is what notices a Mac that went away.
        engine { config { pingInterval(10, java.util.concurrent.TimeUnit.SECONDS) } }
        install(WebSockets) { pingIntervalMillis = 10_000 }
        install(HttpTimeout) { requestTimeoutMillis = 10_000; connectTimeoutMillis = 5_000 }
    }

    private suspend fun check(r: HttpResponse): String {
        val text = r.bodyAsText()
        if (!r.status.isSuccess()) {
            val e = runCatching { json.decodeFromString<ErrorBody>(text) }.getOrNull()
            if (r.status.value == 401) throw ApiException(e?.message ?: "This device is no longer paired.", "unauthorized")
            throw ApiException(e?.message ?: "The Mac answered with an error (${r.status.value}).", e?.code ?: "http")
        }
        return text
    }

    private suspend inline fun <reified T> get(path: String, vararg q: Pair<String, Any?>): T {
        val r = http.get(endpoint.base + path) {
            token?.let { header("Authorization", "Bearer $it") }
            ownerToken?.let { header("X-Sing-Owner", it) }
            q.forEach { (k, v) -> if (v != null) parameter(k, v) }
        }
        return json.decodeFromString(check(r))
    }

    suspend fun pair(code: String, deviceName: String, model: String, deviceID: String): PairResponse {
        val r = http.post(endpoint.base + "/v1/pair") {
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(PairRequest.serializer(), PairRequest(code.trim(), deviceName, model, deviceID = deviceID)))
        }
        return json.decodeFromString(check(r))
    }

    @Serializable private data class NewSinger(val name: String, val emoji: String?, val colorHex: String? = null)

    suspend fun search(q: String, readyOnly: Boolean = false, duetOnly: Boolean = false, favoritesOf: Long? = null, decade: Int? = null, genre: String? = null, sort: String? = null): SearchResponse =
        get("/v1/songs", "q" to q, "ready" to if (readyOnly) "1" else null, "duet" to if (duetOnly) "1" else null, "favorites" to favoritesOf, "decade" to decade, "genre" to genre, "sort" to sort)

    suspend fun browse(singer: Long?, shelf: String? = null, limit: Int = 20): io.github.yohann69.sing.protocol.BrowseResponse =
        get("/v1/browse", "singer" to singer, "shelf" to shelf, "limit" to limit)

    suspend fun humSearch(audio: ByteArray): List<SongSummary> {
        val r = http.post(endpoint.base + "/v1/hum") {
            token?.let { header("Authorization", "Bearer $it") }
            contentType(ContentType.parse("audio/mp4"))
            setBody(audio)
            timeout { requestTimeoutMillis = 30_000 }
        }
        return json.decodeFromString<SearchResponse>(check(r)).songs
    }

    suspend fun startPhoneMic(start: io.github.yohann69.sing.protocol.PhoneMicStart = io.github.yohann69.sing.protocol.PhoneMicStart()): PhoneMicSession =
        send(HttpMethod.Post, "/v1/mic/phone", json.encodeToString(io.github.yohann69.sing.protocol.PhoneMicStart.serializer(), start))
    suspend fun phoneMicLatency(): io.github.yohann69.sing.protocol.PhoneMicLatency = get("/v1/mic/phone/latency")
    suspend fun beepTest(): io.github.yohann69.sing.protocol.PhoneMicLatency {
        val r = http.post(endpoint.base + "/v1/mic/phone/latency") {
            token?.let { header("Authorization", "Bearer $it") }
            contentType(ContentType.Application.Json)
            setBody("{}")
            timeout { requestTimeoutMillis = 20_000 }
        }
        return json.decodeFromString<io.github.yohann69.sing.protocol.PhoneMicLatency>(check(r))
    }
    suspend fun stopPhoneMic() { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Delete, "/v1/mic/phone", "{}") }
    suspend fun searchLines(q: String): SearchResponse = get("/v1/lines", "q" to q)
    suspend fun ask(q: String): SearchResponse = get("/v1/ask", "q" to q)
    suspend fun duetSuggestions(a: Long, b: Long): List<Suggestion> = get("/v1/suggestions/duet", "a" to a, "b" to b)
    suspend fun smartKey(song: Long, singer: Long): SmartKey = get("/v1/songs/$song/smartkey", "singer" to singer)
    suspend fun singerStats(id: Long): SingerStats = get("/v1/stats/singers/$id")
    suspend fun showLibrary(): ShowLibrary = get("/v1/show/library")
    suspend fun quizStats(): io.github.yohann69.sing.protocol.QuizStats = get("/v1/quiz/stats")
    suspend fun updateSingerPrefs(id: Long, p: SingerPrefs) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Put, "/v1/singers/$id/prefs", json.encodeToString(SingerPrefs.serializer(), p)) }
    suspend fun updateSingerProfile(s: Singer) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Put, "/v1/singers/${s.id}/profile", json.encodeToString(Singer.serializer(), s)) }
    suspend fun setSingerPIN(id: Long, pin: String?) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Post, "/v1/singers/$id/pin", if (pin == null) "{}" else "{\"pin\":\"${pin.filter(Char::isDigit)}\"}") }
    suspend fun unlockSinger(id: Long, pin: String) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Post, "/v1/singers/$id/unlock", "{\"pin\":\"${pin.filter(Char::isDigit)}\"}") }
    suspend fun wishes(singer: Long): List<SongSummary> = get("/v1/singers/$singer/wishes")
    suspend fun setWish(singer: Long, song: Long, on: Boolean) { send<kotlinx.serialization.json.JsonElement>(if (on) HttpMethod.Put else HttpMethod.Delete, "/v1/singers/$singer/wishes/$song", "{}") }
    suspend fun queueNextWish(singer: Long): SearchResponse = send(HttpMethod.Post, "/v1/singers/$singer/wishes/next", "{}")
    suspend fun settingsProfiles(): List<SettingsProfile> = get("/v1/settings/profiles")
    suspend fun applySettingsProfile(name: String) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Post, "/v1/settings/profiles/${Uri.encode(name)}/apply", "{}") }
    suspend fun auditLog(): List<AuditEntry> = get("/v1/owner/audit")
    suspend fun displayPitch(id: Long): kotlinx.serialization.json.JsonElement = get("/v1/songs/$id/pitch")

    suspend fun info(): ServerInfo = get("/v1/info")
    suspend fun reportBadLyrics(id: Long) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Post, "/v1/songs/$id/lyrics/report", "{}") }
    suspend fun models(): List<ModelInfo> = get("/v1/owner/models")
    suspend fun removeModel(name: String) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Delete, "/v1/owner/models/$name", "{}") }
    suspend fun reinstallModels() { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Post, "/v1/owner/models/reinstall", "{}") }
    suspend fun checkCaches() { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Post, "/v1/owner/check", "{}") }

    suspend fun recap(): PartyRecap = get("/v1/recap")
    suspend fun songSettings(id: Long): SongSettings = get("/v1/songs/$id/settings")
    suspend fun updateSongSettings(id: Long, s: SongSettings): SongSettings = send(HttpMethod.Put, "/v1/songs/$id/settings", json.encodeToString(SongSettings.serializer(), s))
    suspend fun recordings(singer: Long?): List<RecordingInfo> = get("/v1/recordings", "singer" to singer)
    fun recordingAudioUrl(id: Long) = "${endpoint.base}/v1/recordings/$id/audio?token=${Uri.encode(token ?: "")}"
    fun shareUrl(r: RecordingInfo) = "${endpoint.base}/r/${r.shareToken}"
    suspend fun keepRecording(id: Long, keep: Boolean) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Post, "/v1/recordings/$id/${if (keep) "keep" else "unkeep"}", "{}") }
    suspend fun deleteRecording(id: Long) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Delete, "/v1/recordings/$id", "{}") }
    suspend fun replayRecording(id: Long) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Post, "/v1/recordings/$id/replay", "{}") }

    suspend fun ratings(singer: Long): List<SongRating> = get("/v1/ratings", "singer" to singer)
    suspend fun rate(r: SongRating): SongRating = send(HttpMethod.Post, "/v1/ratings", json.encodeToString(SongRating.serializer(), r))
    suspend fun unlockOwner(pin: String): OwnerSession = send(HttpMethod.Post, "/v1/owner/unlock", "{\"pin\":\"${pin.filter { it.isDigit() }}\"}")
    suspend fun ownerOverview(): OwnerOverview = get("/v1/owner")
    suspend fun clearCache(r: ClearCacheRequest): ClearCacheResult = send(HttpMethod.Post, "/v1/owner/storage/clear", json.encodeToString(ClearCacheRequest.serializer(), r))
    suspend fun updateOwnerSettings(s: SingSettings, base: SingSettings): SingSettings {
        val body = kotlinx.serialization.json.JsonObject((json.encodeToJsonElement(SingSettings.serializer(), s) as kotlinx.serialization.json.JsonObject) + ("base" to json.encodeToJsonElement(SingSettings.serializer(), base)))
        return send(HttpMethod.Put, "/v1/owner/settings", body.toString())
    }
    suspend fun editSong(id: Long, s: io.github.yohann69.sing.protocol.SongInfo) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Put, "/v1/songs/$id/info", json.encodeToString(io.github.yohann69.sing.protocol.SongInfo.serializer(), s)) }
    suspend fun removeSong(id: Long) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Delete, "/v1/songs/$id", "{}") }
    suspend fun soundCheck(): io.github.yohann69.sing.protocol.SoundCheck {
        val r = http.post(endpoint.base + "/v1/soundcheck") {
            token?.let { header("Authorization", "Bearer $it") }
            contentType(ContentType.Application.Json)
            setBody("{}")
            timeout { requestTimeoutMillis = 25_000 }
        }
        return json.decodeFromString<io.github.yohann69.sing.protocol.SoundCheck>(check(r))
    }
    /** This device leaves: its own pairing ends on the Mac. */
    suspend fun unpairSelf() { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Delete, "/v1/pad", "{}") }
    suspend fun unpair(padID: String) { send<kotlinx.serialization.json.JsonElement>(HttpMethod.Delete, "/v1/owner/pads/$padID", "{}") }

    private suspend inline fun <reified T> send(method: HttpMethod, path: String, body: String): T {
        val r = http.request(endpoint.base + path) {
            this.method = method
            token?.let { header("Authorization", "Bearer $it") }
            ownerToken?.let { header("X-Sing-Owner", it) }
            contentType(ContentType.Application.Json)
            setBody(body)
        }
        return json.decodeFromString(check(r))
    }
    suspend fun lyrics(id: Long, translateTo: String? = null): Lyrics = get("/v1/songs/$id/lyrics", "translate" to translateTo)

    @Serializable data class Language(val code: String, val name: String)
    suspend fun translationLanguages(): List<Language> = get("/v1/translation/languages")
    suspend fun stats(period: String): StatsResponse = get("/v1/stats", "period" to period)
    suspend fun suggestions(singer: Long?): List<Suggestion> = get("/v1/suggestions", "singer" to singer)
    suspend fun createSinger(name: String, emoji: String?, colorHex: String? = null): Singer {
        val r = http.post(endpoint.base + "/v1/singers") {
            token?.let { header("Authorization", "Bearer $it") }
            contentType(ContentType.Application.Json)
            setBody(json.encodeToString(NewSinger.serializer(), NewSinger(name, emoji, colorHex)))
        }
        return json.decodeFromString(check(r))
    }

    fun artworkUrl(id: Long) = "${endpoint.base}/v1/songs/$id/artwork?token=${Uri.encode(token ?: "")}"

    private val pending = Channel<String>(Channel.UNLIMITED)
    private val wake = Channel<Unit>(Channel.CONFLATED)
    @Volatile var online = false
        private set

    /** False when the Mac is out of reach: a command is never kept to fire minutes later. */
    fun send(message: String): Boolean = online && pending.trySend(message).isSuccess

    /** The network or the app came back: try again now instead of waiting for the next attempt. */
    fun reconnectNow() { wake.trySend(Unit) }

    /** Keeps the live socket open, reconnecting fast; messages are decoded off the main thread and land in [onMessage] on it, in order. */
    fun runLive(scope: CoroutineScope, onStatus: (Boolean) -> Unit, onMessage: (ServerMessage) -> Unit): Job = scope.launch(Dispatchers.Default) {
        var attempt = 0
        val wsHost = if (endpoint.host.contains(':')) "[${endpoint.host}]" else endpoint.host
        while (isActive) {
            runCatching {
                http.webSocket("ws://$wsHost:${endpoint.port + 1}/v1/live") {
                    send(Frame.Text(ClientMessage.auth(token ?: "")))
                    attempt = 0
                    while (pending.tryReceive().isSuccess) Unit
                    online = true
                    withContext(Dispatchers.Main.immediate) { onStatus(true) }
                    val sender = launch { for (m in pending) send(Frame.Text(m)) }
                    try {
                        for (frame in incoming) {
                            if (frame is Frame.Text) ServerMessage.parse(frame.readText())?.let { withContext(Dispatchers.Main.immediate) { onMessage(it) } }
                        }
                    } finally {
                        online = false
                        sender.cancel()
                    }
                }
            }
            online = false
            if (!isActive) break
            withContext(Dispatchers.Main.immediate) { onStatus(false) }
            withTimeoutOrNull(min(3_000L, 200L * (1L shl min(attempt, 4)))) { wake.receive() }
            attempt++
        }
    }

    fun close() = http.close()
}

/** Finds Macs advertising `_sing._tcp` with Android's built-in mDNS. */
class Discovery(context: Context) {
    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val _found = MutableStateFlow<List<Endpoint>>(emptyList())
    val found: StateFlow<List<Endpoint>> = _found
    private var listener: NsdManager.DiscoveryListener? = null

    fun start() {
        if (listener != null) return
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceLost(info: NsdServiceInfo) {
                _found.value = _found.value.filterNot { it.name == info.serviceName }
            }
            @Suppress("DEPRECATION")
            override fun onServiceFound(info: NsdServiceInfo) {
                nsd.resolveService(info, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                    override fun onServiceResolved(r: NsdServiceInfo) {
                        val host = r.host?.hostAddress?.substringBefore('%') ?: return
                        val ep = Endpoint(r.serviceName, host, r.port)
                        _found.value = (_found.value.filterNot { it.name == ep.name } + ep).sortedBy { it.name }
                    }
                })
            }
        }
        listener = l
        nsd.discoverServices(SingProtocol.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, l)
    }

    fun stop() {
        listener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        listener = null
    }
}
