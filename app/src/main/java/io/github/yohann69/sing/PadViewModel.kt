package io.github.yohann69.sing

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.yohann69.sing.net.Discovery
import io.github.yohann69.sing.net.Endpoint
import io.github.yohann69.sing.net.SingClient
import io.github.yohann69.sing.protocol.CatalogTrack
import io.github.yohann69.sing.protocol.Singer
import io.github.yohann69.sing.protocol.SongRating
import io.github.yohann69.sing.protocol.OwnerOverview
import io.github.yohann69.sing.protocol.ClearCacheRequest
import io.github.yohann69.sing.protocol.ClientMessage
import io.github.yohann69.sing.protocol.LiveState
import io.github.yohann69.sing.protocol.Lyrics
import io.github.yohann69.sing.protocol.PadRole
import io.github.yohann69.sing.protocol.ServerMessage
import io.github.yohann69.sing.protocol.SingSettings
import io.github.yohann69.sing.protocol.SongSummary
import io.github.yohann69.sing.protocol.AppMode
import io.github.yohann69.sing.protocol.QuizState
import io.github.yohann69.sing.protocol.QuizStats
import io.github.yohann69.sing.protocol.QuizTranscript
import io.github.yohann69.sing.protocol.NowPlaying
import io.github.yohann69.sing.protocol.PlaybackState
import android.net.ConnectivityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class Saved(val endpoint: Endpoint, val token: String, val role: PadRole, val padID: String)

class PadViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("sing", 0)
    val discovery = Discovery(app)

    private val _saved = MutableStateFlow(loadSaved())
    val saved: StateFlow<Saved?> = _saved.asStateFlow()
    private val _state = MutableStateFlow(LiveState())
    val state: StateFlow<LiveState> = _state.asStateFlow()
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()
    private val _lyrics = MutableStateFlow<Lyrics?>(null)
    val lyrics: StateFlow<Lyrics?> = _lyrics.asStateFlow()
    private val _toast = MutableStateFlow<String?>(null)
    val toast: StateFlow<String?> = _toast.asStateFlow()
    private val _singer = MutableStateFlow(prefs.getLong("singer", -1).takeIf { it >= 0 })
    val singerId: StateFlow<Long?> = _singer.asStateFlow()

    private val notifier = Notifier(app)
    private val phoneMic = PhoneMicSender(app)
    private val _phoneMicOn = MutableStateFlow(false)
    val phoneMicOn: StateFlow<Boolean> = _phoneMicOn.asStateFlow()

    /** Uses this phone as a wireless mic through the Mac's speakers. */
    fun togglePhoneMic(): Job { quizTurnedMicOn = false; return setPhoneMic(!_phoneMicOn.value) }

    /** The quiz turned the mic on by itself, so it turns it off when the quiz is over. */
    private var quizTurnedMicOn = false

    private val micLock = Mutex()

    private fun setPhoneMic(on: Boolean) = viewModelScope.launch {
        micLock.withLock {
            if (on == _phoneMicOn.value) return@withLock
            if (on) startPhoneMic(announce = true)
            else {
                _phoneMicOn.value = false
                withContext(Dispatchers.IO) { phoneMic.stop() }
                runCatching { client?.stopPhoneMic() }
            }
        }
    }

    private var micCheck: Job? = null

    /**
     * After a cut, or when Sing! restarted on the Mac, the Mac no longer knows this mic: it asks for a new key, so nobody
     * sings unheard while the button says the mic is on.
     */
    private fun restorePhoneMic(s: LiveState) {
        fun known(st: LiveState) = st.micSources == null || st.micSources.any { it.id == mySourceId }
        if (!_phoneMicOn.value || known(s) || micCheck?.isActive == true) return
        micCheck = viewModelScope.launch {
            // The state on its way may simply be older than the mic.
            kotlinx.coroutines.delay(1_200)
            micLock.withLock {
                if (!_phoneMicOn.value || !_connected.value || known(_state.value)) return@withLock
                if (!startPhoneMic(announce = false)) micLost()
            }
        }
    }

    private suspend fun micLost() {
        _phoneMicOn.value = false
        withContext(Dispatchers.IO) { phoneMic.stop() }
        showToast("This device's mic was cut. Turn it on again to sing.")
    }

    private var micSentFor: io.github.yohann69.sing.protocol.PhoneMicStart? = null

    private val _micDelay = MutableStateFlow<io.github.yohann69.sing.protocol.PhoneMicLatency?>(null)
    val micDelay: StateFlow<io.github.yohann69.sing.protocol.PhoneMicLatency?> = _micDelay.asStateFlow()
    private val _beeping = MutableStateFlow(false)
    val beeping: StateFlow<Boolean> = _beeping.asStateFlow()

    fun refreshMicDelay() = viewModelScope.launch {
        if (_phoneMicOn.value && !_beeping.value) runCatching { client?.phoneMicLatency() }.getOrNull()?.let { _micDelay.value = it }
    }

    /** Beeps through the speakers and times them back through this tablet's mic, to see what the TV adds. */
    fun beepTest() = viewModelScope.launch {
        if (!_phoneMicOn.value || _beeping.value) return@launch
        _beeping.value = true
        runCatching { client?.beepTest() }
            .onSuccess { r -> if (r != null) { _micDelay.value = r; if (r.beepHeard == false) showToast("The beep was not heard: pause the music, raise All voices and keep the tablet in the room") } }
            .onFailure { showToast(reason(it, "Could not measure the delay")) }
        _beeping.value = false
    }

    private suspend fun startPhoneMic(announce: Boolean): Boolean {
        val host = _saved.value?.endpoint?.host ?: return false
        val start = io.github.yohann69.sing.protocol.PhoneMicStart(_singer.value, myVoice())
        return runCatching { client?.startPhoneMic(start) }
            .onSuccess { s ->
                if (s != null) {
                    withContext(Dispatchers.IO) { phoneMic.start(host, s.port, s.key, s.sampleRate) }; _phoneMicOn.value = true; micSentFor = start
                    if (announce) showToast("This phone is now a mic. Keep it away from the speakers.")
                }
            }
            .onFailure { showToast(reason(it, "Could not start the mic")) }
            .getOrNull() != null
    }

    /** Tells the Mac again who sings into this phone when the singer or the duet part changes. */
    private fun syncPhoneMic() {
        if (!_phoneMicOn.value) return
        val now = io.github.yohann69.sing.protocol.PhoneMicStart(_singer.value, myVoice())
        if (now != micSentFor) { micSentFor = now; viewModelScope.launch { micLock.withLock { if (_phoneMicOn.value) startPhoneMic(announce = false) } } }
    }

    /** This device's own mic source on the Mac. */
    val mySourceId get() = "phone-${_saved.value?.padID}"

    private val _partChoice = MutableStateFlow<Pair<String, String>?>(null)
    /** The duet part picked on this device for the current song (entry id to voice id). */
    val partChoice: StateFlow<Pair<String, String>?> = _partChoice.asStateFlow()
    private val _onlyMyPart = MutableStateFlow(prefs.getBoolean("onlyMyPart", true))
    val onlyMyPart: StateFlow<Boolean> = _onlyMyPart.asStateFlow()

    fun setOnlyMyPart(on: Boolean) { _onlyMyPart.value = on; prefs.edit().putBoolean("onlyMyPart", on).apply() }

    fun choosePart(voice: String) {
        val entry = _state.value.nowPlaying.entry?.id ?: return
        _partChoice.value = entry to voice
        syncPhoneMic()
    }

    /** The part this device sings in a duet: the one picked here, else the one matching the singer's place in the queue entry. */
    fun myVoice(): String? {
        val voices = _lyrics.value?.voices ?: return null
        if (voices.size < 2) return null
        val entry = _state.value.nowPlaying.entry ?: return null
        _partChoice.value?.takeIf { it.first == entry.id }?.let { return it.second }
        val i = entry.singers.indexOfFirst { it.id == _singer.value }
        return if (i >= 0) voices.getOrNull(i) else null
    }

    private val _sourceLevels = MutableStateFlow<Map<String, Float>>(emptyMap())
    val sourceLevels: StateFlow<Map<String, Float>> = _sourceLevels.asStateFlow()

    fun setSourceGain(id: String, gain: Double) = updateSettings { it.copy(playback = it.playback.copy(micSourceGains = it.playback.micSourceGains + (id to gain.coerceIn(0.0, 1.5)))) }

    fun toggleMute(id: String) = updateSettings {
        val m = it.playback.mutedMicSources
        it.copy(playback = it.playback.copy(mutedMicSources = if (id in m) m - id else m + id))
    }

    override fun onCleared() {
        network?.let { runCatching { getApplication<Application>().getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(it) } }
        phoneMic.stop(); super.onCleared()
    }

    private val _showScores = MutableStateFlow<io.github.yohann69.sing.protocol.ShowScores?>(null)
    /** The live ranking of a battle, fresher than the one in the state. */
    val showScores: StateFlow<io.github.yohann69.sing.protocol.ShowScores?> = _showScores.asStateFlow()

    // MARK: La Suite !

    private val _quizTranscripts = MutableStateFlow<Map<String, QuizTranscript>>(emptyMap())
    /** What the Mac hears each quiz player answer, live. */
    val quizTranscripts: StateFlow<Map<String, QuizTranscript>> = _quizTranscripts.asStateFlow()
    val phoneMicLevel: Float get() = phoneMic.level
    val myPadID: String? get() = _saved.value?.padID

    fun myQuizPlayers(q: QuizState): List<String> = q.players.filter { it.padID != null && it.padID == myPadID }.map { it.id }

    /** The player this device answers for right now, if it is their turn. */
    fun answering(q: QuizState): String? = myQuizPlayers(q).let { mine -> q.currentPlayerIDs.firstOrNull { it in mine } }

    /** The player's device is their mic: turn it on unless the Mac listens to another mic for them. */
    fun quizMicOn(q: QuizState, playerID: String) {
        if (!_phoneMicOn.value && q.player(playerID)?.micSourceID == null && q.recognition?.typingOnly != true) { quizTurnedMicOn = true; setPhoneMic(true) }
    }

    /** Isolated during the shared song: this device hears nothing. */
    fun quizMicOff() { setPhoneMic(false) }

    fun quiz(message: String) { send(message) }

    /** Every command goes through here, so a lost connection says so at once. */
    private fun send(message: String): Boolean {
        val ok = client?.send(message) == true
        if (!ok) { client?.reconnectNow(); showToast("Reconnecting…") }
        return ok
    }

    fun setMode(mode: AppMode) = quiz(ClientMessage.setMode(mode))
    /** A game that is sung turns this device's mic on, and off again when the show is over. */
    fun showMicOn() { if (!_phoneMicOn.value) { quizTurnedMicOn = true; setPhoneMic(true) } }
    suspend fun showLibrary(): io.github.yohann69.sing.protocol.ShowLibrary? = runCatching { client?.showLibrary() }.getOrNull()
    suspend fun quizStats(): QuizStats? = runCatching { client?.quizStats() }.getOrNull()
    private val _update = MutableStateFlow<String?>(null)
    /** Set when the Mac runs a newer Sing! than this app. */
    val update: StateFlow<String?> = _update.asStateFlow()
    private var statusJob: Job? = null

    /** Clock sync, update check and a battery report every minute. */
    private fun afterConnect() {
        viewModelScope.launch {
            // The quickest of a few round trips gives the closest clock: lyrics and the score show follow it.
            var best = Long.MAX_VALUE
            var info: io.github.yohann69.sing.protocol.ServerInfo? = null
            repeat(5) {
                val t0 = System.currentTimeMillis()
                val i = runCatching { client?.info() }.getOrNull() ?: return@repeat
                val t1 = System.currentTimeMillis()
                info = i
                if (t1 - t0 < best) { best = t1 - t0; i.time?.let { io.github.yohann69.sing.protocol.Clock.offsetMs = it.toLong() - (t0 + t1) / 2 } }
            }
            val latest = info ?: return@launch
            val mine = getApplication<Application>().packageManager.getPackageInfo(getApplication<Application>().packageName, 0).versionName ?: "0"
            // Only the app the Mac really offers counts, not the Mac's own version.
            val offered = latest.apkVersion ?: return@launch
            if (newer(offered, mine)) _update.value = tr("Sing! {v} is ready for this device. Get it from {url}").replace("{v}", offered).replace("{url}", "${_saved.value?.endpoint?.base}/sing.apk")
        }
        statusJob?.cancel()
        statusJob = viewModelScope.launch {
            while (true) {
                val bm = getApplication<Application>().getSystemService(android.os.BatteryManager::class.java)
                val pct = bm?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
                client?.send(ClientMessage.deviceStatus(if (pct in 0..100) pct / 100.0 else null))
                kotlinx.coroutines.delay(60_000)
            }
        }
    }

    private fun newer(a: String, b: String): Boolean {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) { val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }; if (d != 0) return d > 0 }
        return false
    }
    fun dismissUpdate() { _update.value = null }
    fun reportBadLyrics(id: Long) = viewModelScope.launch { runCatching { client?.reportBadLyrics(id) }; showToast("Thanks, the Mac is looking for better lyrics") }

    private val _meters = MutableStateFlow<List<Float>>(emptyList())
    val meters: StateFlow<List<Float>> = _meters.asStateFlow()
    private val _myLiveScore = MutableStateFlow<Int?>(null)
    /** This tablet's own live score while several mics sing, from the TV's pitch lines. */
    val myLiveScore: StateFlow<Int?> = _myLiveScore.asStateFlow()
    private val _wishes = MutableStateFlow<Set<Long>>(emptySet())
    val wishes: StateFlow<Set<Long>> = _wishes.asStateFlow()
    private val _pinFor = MutableStateFlow<io.github.yohann69.sing.protocol.Singer?>(null)
    val pinFor: StateFlow<io.github.yohann69.sing.protocol.Singer?> = _pinFor.asStateFlow()

    fun loadWishes() = viewModelScope.launch {
        val id = _singer.value ?: return@launch run { _wishes.value = emptySet() }
        runCatching { client?.wishes(id) }.getOrNull()?.let { l -> _wishes.value = l.map { it.id }.toSet() }
    }

    fun toggleWish(song: Long) {
        val singer = _singer.value ?: return showToast("Pick who you are first")
        val on = song !in _wishes.value
        _wishes.update { if (on) it + song else it - song }
        viewModelScope.launch { runCatching { client?.setWish(singer, song, on) } }
    }

    /** Picks a profile, asking for its PIN first when it has one. */
    fun choose(s: io.github.yohann69.sing.protocol.Singer) {
        if (s.prefs?.hasPIN == true && !isHost) _pinFor.value = s else chooseSinger(s.id)
    }
    fun cancelPin() { _pinFor.value = null }
    fun unlock(pin: String) = viewModelScope.launch {
        val s = _pinFor.value ?: return@launch
        runCatching { client?.unlockSinger(s.id, pin) }
            .onSuccess { _pinFor.value = null; chooseSinger(s.id) }
            .onFailure { showToast(reason(it, "Wrong PIN")) }
    }

    var client: SingClient? = null
        private set
    private var live: Job? = null
    private var lyricsFor: Triple<Long, String, Int>? = null


    private fun loadSaved(): Saved? {
        val host = prefs.getString("host", null) ?: return null
        val token = prefs.getString("token", null) ?: return null
        return Saved(Endpoint(prefs.getString("name", host)!!, host, prefs.getInt("port", 47800)), token,
            PadRole.valueOf(prefs.getString("role", "guest")!!), prefs.getString("pad", "")!!)
    }

    private fun persist(s: Saved?) {
        prefs.edit().apply {
            if (s == null) clear() else {
                putString("host", s.endpoint.host); putString("name", s.endpoint.name); putInt("port", s.endpoint.port)
                putString("token", s.token); putString("role", s.role.name); putString("pad", s.padID)
            }
        }.apply()
    }

    val isHost get() = role == PadRole.host
    private var role by mutableStateOf(_saved.value?.role)
    private var guestsLive by mutableStateOf(true)
    /** Transport, volumes, effects, sync, key and queue: hosts, and guests when the owner allows it. */
    val canControlLive get() = isHost || guestsLive

    private val _lyricScale = MutableStateFlow(prefs.getFloat("lyricScale", 1f))
    val lyricScale: StateFlow<Float> = _lyricScale.asStateFlow()
    fun setLyricScale(v: Float) { _lyricScale.value = v.coerceIn(0.6f, 2.5f); prefs.edit().putFloat("lyricScale", _lyricScale.value).apply() }

    fun showToast(t: String) { _toast.value = trHost(t) }
    /** The Mac's own words when it answered; never a raw technical message. */
    private fun reason(e: Throwable, otherwise: String) = (e as? io.github.yohann69.sing.net.ApiException)?.message?.let(::trHost) ?: tr(otherwise)
    fun clearToast() { _toast.value = null }

    /** Kept for good on this device, apart from the pairing, so pairing again replaces the earlier one on the Mac. */
    private val deviceID: String by lazy {
        val p = getApplication<Application>().getSharedPreferences("device", 0)
        p.getString("id", null) ?: java.util.UUID.randomUUID().toString().also { p.edit().putString("id", it).apply() }
    }

    fun pair(endpoint: Endpoint, code: String, onDone: (String?) -> Unit) = viewModelScope.launch {
        runCatching { SingClient(endpoint).pair(code, Build.MODEL ?: "Android", "android", deviceID) }
            .onSuccess { r ->
                val s = Saved(endpoint.copy(name = r.server.name), r.token, r.role, r.padID)
                persist(s); _saved.value = s; role = s.role; connect(); onDone(null)
            }
            .onFailure { onDone(reason(it, "Could not reach the Mac")) }
    }

    fun joinLink(link: String) {
        val (ep, code) = Endpoint.parse(link) ?: return showToast("That code is not a Sing! link")
        pair(ep, code) { err -> err?.let(::showToast) }
    }

    fun connect() {
        val s = _saved.value ?: return
        live?.cancel(); client?.close()
        val c = SingClient(s.endpoint, s.token)
        client = c
        live = c.runLive(viewModelScope, onStatus = { _connected.value = it; if (!it) notifier.clear() }) { m -> handle(m) }
        loadRatings()
    }

    private val _ratings = MutableStateFlow<Map<Long, SongRating>>(emptyMap())
    /** The current singer's thumbs, favorites and never-suggest marks. */
    val ratings: StateFlow<Map<Long, SongRating>> = _ratings.asStateFlow()

    fun loadRatings() = viewModelScope.launch {
        val id = _singer.value ?: return@launch run { _ratings.value = emptyMap() }
        runCatching { client?.ratings(id) }.getOrNull()?.let { list -> _ratings.value = list.associateBy { it.songID } }
    }

    fun rate(songId: Long, change: (SongRating) -> SongRating) {
        val singer = _singer.value ?: return showToast("Pick who you are first")
        val r = change(_ratings.value[songId] ?: SongRating(songId, singer))
        _ratings.update { it + (songId to r) }
        viewModelScope.launch { runCatching { client?.rate(r) } }
    }

    private val _owner = MutableStateFlow<OwnerOverview?>(null)
    val owner: StateFlow<OwnerOverview?> = _owner.asStateFlow()
    private val _ownerLocked = MutableStateFlow(false)
    val ownerLocked: StateFlow<Boolean> = _ownerLocked.asStateFlow()

    fun loadOwner() = viewModelScope.launch {
        runCatching { client?.ownerOverview() }
            .onSuccess { _owner.value = it; _ownerLocked.value = false }
            .onFailure { e -> if ((e as? io.github.yohann69.sing.net.ApiException)?.code == "owner") _ownerLocked.value = true else showToast(reason(e, "Could not load")) }
    }

    fun unlockOwner(pin: String) = viewModelScope.launch {
        runCatching { client?.unlockOwner(pin) }
            .onSuccess { s -> client?.ownerToken = s?.ownerToken; loadOwner() }
            .onFailure { showToast(reason(it, "Wrong PIN")) }
    }

    fun clearCache(r: ClearCacheRequest) = viewModelScope.launch {
        runCatching { client?.clearCache(r) }.getOrNull()?.let { showToast(tr("Freed") + " ${android.text.format.Formatter.formatShortFileSize(getApplication(), it.freedBytes)}") }
        loadOwner()
    }

    fun saveSongSettings(id: Long, s: io.github.yohann69.sing.protocol.SongSettings) = viewModelScope.launch { runCatching { client?.updateSongSettings(id, s) } }

    fun unpair(padID: String) = viewModelScope.launch { runCatching { client?.unpair(padID) }; loadOwner() }

    fun updateOwnerSettings(change: (SingSettings) -> SingSettings) {
        val base = _state.value.settings
        val s = change(base)
        _state.update { it.copy(settings = s) }
        viewModelScope.launch { runCatching { client?.updateOwnerSettings(s, base) }.onFailure { showToast(reason(it, "Could not save")) } }
    }

    /** [leaving]: the person chose to go, so the Mac forgets this device too. */
    fun disconnect(leaving: Boolean = false) {
        notifier.clear()
        quizTurnedMicOn = false
        _phoneMicOn.value = false
        val old = client
        live?.cancel(); client = null
        viewModelScope.launch {
            withContext(Dispatchers.IO) { phoneMic.stop() }
            if (leaving) kotlinx.coroutines.withTimeoutOrNull(4_000) { runCatching { old?.unpairSelf() } }
            old?.close()
        }
        persist(null); prefs.edit().putString("translate", _language.value).apply(); _saved.value = null; role = null; _state.value = LiveState(); _connected.value = false
    }

    private fun handle(m: ServerMessage) {
        when (m) {
            is ServerMessage.State -> { _state.value = m.state; guestsLive = m.state.settings.privacy.guestsControlLive; if (m.state.show?.phase != io.github.yohann69.sing.protocol.ShowPhase.singing && m.state.liveBattle == null) _showScores.value = null; refreshLyrics(); notifier.update(m.state, _singer.value, true); syncPhoneMic(); restorePhoneMic(m.state)
                if (quizTurnedMicOn && m.state.mode != AppMode.quiz && m.state.mode != AppMode.show) { quizTurnedMicOn = false; setPhoneMic(false) }
            }
            is ServerMessage.Position -> _state.update { it.copy(nowPlaying = it.nowPlaying.copy(positionMs = m.positionMs, positionAt = m.at)) }
            is ServerMessage.Progress -> _state.update {
                val map = it.preparingByID.toMutableMap()
                if (m.readiness.name == "ready") map.remove(m.songID.toString()) else map[m.songID.toString()] = m.progress
                it.copy(preparingByID = map)
            }
            is ServerMessage.YoureUp -> if (m.singerID == _singer.value && m.songsAway <= 2)
                showToast(if (m.songsAway == 1) "You're up next! 🎤" else "${tr("You're up in")} ${m.songsAway} ${tr("songs")}")
            is ServerMessage.Toast -> showToast(m.message)
            is ServerMessage.Error -> { showToast(m.body.message); if (m.body.code == "unauthorized") disconnect() }
            is ServerMessage.Hello -> afterConnect()
            is ServerMessage.Meter -> { _meters.value = m.levels; _sourceLevels.value = m.sources }
            is ServerMessage.LivePitch -> _myLiveScore.value = m.voices.firstOrNull { it.id == mySourceId }?.score
            is ServerMessage.Scores -> _showScores.value = m.scores
            is ServerMessage.Transcript -> _quizTranscripts.update { it + (m.transcript.playerID to m.transcript) }
        }
    }

    private fun refreshLyrics() {
        val np = _state.value.nowPlaying
        val id = np.entry?.song?.id
        // Per performance, not per song: a battle shares the lines out between its singers.
        val key = np.entry?.let { Triple(it.song.id, it.id, np.lyricOffsetMs) }
        if (key == lyricsFor) return
        if (id != lyricsFor?.first) _lyrics.value = null
        lyricsFor = key
        if (id != null) viewModelScope.launch { _lyrics.value = runCatching { client?.lyrics(id, _language.value) }.getOrNull(); syncPhoneMic() }
    }

    private val _language = MutableStateFlow(prefs.getString("translate", null))
    val language: StateFlow<String?> = _language.asStateFlow()
    private val _languages = MutableStateFlow(emptyList<SingClient.Language>())
    val languages: StateFlow<List<SingClient.Language>> = _languages.asStateFlow()

    fun loadLanguages() = viewModelScope.launch {
        if (_languages.value.isEmpty()) runCatching { client?.translationLanguages() }.getOrNull()?.let { _languages.value = it }
    }

    /** This device's own translation language for the lyrics it shows. */
    fun setLanguage(code: String?) {
        _language.value = code
        prefs.edit().putString("translate", code).apply()
        lyricsFor = null
        refreshLyrics()
    }

    fun chooseSinger(id: Long) { _singer.value = id; prefs.edit().putLong("singer", id).apply(); loadRatings(); loadWishes(); syncPhoneMic() }

    /** Creates a singer (and picks them) or edits [existing]; [pin] null leaves the PIN alone, "" removes it. */
    fun saveSinger(existing: Singer?, name: String, emoji: String, colorHex: String, pin: String?, onDone: (String?) -> Unit) = viewModelScope.launch {
        val c = client ?: return@launch onDone("Not connected")
        runCatching {
            val s = if (existing == null) c.createSinger(name, emoji, colorHex) else existing.copy(name = name, emoji = emoji, colorHex = colorHex).also { c.updateSingerProfile(it) }
            if (pin != null && (existing == null && pin.isNotEmpty() || existing != null)) c.setSingerPIN(s.id, pin.ifEmpty { null })
            s
        }.onSuccess { s ->
            _state.update { st -> st.copy(singers = if (st.singers.any { it.id == s.id }) st.singers.map { if (it.id == s.id) s.copy(prefs = it.prefs) else it } else st.singers + s) }
            if (existing == null) chooseSinger(s.id)
            onDone(null)
        }.onFailure { onDone(reason(it, "Could not save")) }
    }

    fun createSinger(name: String, emoji: String? = null, colorHex: String? = null, onDone: (String?) -> Unit) = viewModelScope.launch {
        runCatching { client!!.createSinger(name, emoji, colorHex) }
            .onSuccess { chooseSinger(it.id); _state.update { st -> if (st.singers.any { s -> s.id == it.id }) st else st.copy(singers = st.singers + it) }; onDone(null) }
            .onFailure { onDone(it.message?.let(::trHost)) }
    }

    /** A song that is already waiting in the queue: added a second time only if the person really wants it. */
    data class Again(val song: SongSummary, val place: Int, val singers: String, val add: () -> Unit)
    private val _again = MutableStateFlow<Again?>(null)
    val again: StateFlow<Again?> = _again.asStateFlow()
    fun dismissAgain() { _again.value = null }

    fun enqueue(song: SongSummary, singers: List<Long>, playNext: Boolean, battle: Boolean = false, together: Boolean = false) {
        val place = _state.value.queue.indexOfFirst { it.song.id == song.id }
        if (place < 0) return addToQueue(song, singers, playNext, battle, together)
        _again.value = Again(song, place + 1, _state.value.queue[place].singers.joinToString(" & ") { it.name }) { addToQueue(song, singers, playNext, battle, together) }
    }

    fun seek(ms: Long) {
        if (send(ClientMessage.seek(ms))) play { it.copy(positionMs = ms, positionAt = (System.currentTimeMillis() + io.github.yohann69.sing.protocol.Clock.offsetMs).toDouble()) }
    }

    fun endParty() { send(ClientMessage.endParty()) }

    fun editSong(id: Long, s: io.github.yohann69.sing.protocol.SongInfo) = viewModelScope.launch {
        runCatching { client?.editSong(id, s) }.onSuccess { showToast("Song corrected") }.onFailure { showToast(reason(it, "Could not save")) }
    }

    fun removeSong(id: Long) = viewModelScope.launch {
        runCatching { client?.removeSong(id) }.onSuccess { showToast("Song removed from the library") }.onFailure { showToast(reason(it, "Could not remove the song")) }
    }

    private fun addToQueue(song: SongSummary, singers: List<Long>, playNext: Boolean, battle: Boolean, together: Boolean) {
        if (!send(ClientMessage.enqueue(song.id, singers, playNext, battle && singers.size >= 2, together && singers.size >= 2))) return
        showToast(if (playNext) "${song.title} plays next" else "${song.title} added to the queue")
    }

    fun dismissRequest(id: String) { send(ClientMessage.dismissRequest(id)) }

    fun replay(recording: Long) = viewModelScope.launch {
        runCatching { client?.replayRecording(recording) }.onSuccess { showToast("Playing it on the TV") }.onFailure { showToast(reason(it, "Could not replay")) }
    }

    fun queueWishOf(singer: Singer) = viewModelScope.launch {
        runCatching { client?.queueNextWish(singer.id) }.onSuccess { r -> showToast(r?.songs?.firstOrNull()?.let { "${it.title} → ${singer.name}" } ?: "${singer.name}: nothing on the list") }
            .onFailure { showToast(reason(it, "Could not queue")) }
    }

    fun request(track: CatalogTrack) {
        if (!send(ClientMessage.request(track, listOfNotNull(_singer.value)))) return
        showToast("${tr("Requested")} ${track.title}")
    }

    /** Shows the change here at once; the Mac's own state confirms it a moment later. */
    private fun play(change: (NowPlaying) -> NowPlaying) = _state.update { it.copy(nowPlaying = change(it.nowPlaying)) }

    fun remove(entryID: String) { if (send(ClientMessage.remove(entryID))) _state.update { st -> st.copy(queue = st.queue.filter { it.id != entryID }) } }
    fun move(entryID: String, to: Int) {
        if (send(ClientMessage.move(entryID, to))) _state.update { st ->
            val e = st.queue.firstOrNull { it.id == entryID } ?: return@update st
            st.copy(queue = (st.queue - e).toMutableList().apply { add(to.coerceIn(0, size), e) })
        }
    }
    fun transport(cmd: String) {
        if (!send(ClientMessage.transport(cmd)) || cmd !in listOf("play", "pause")) return
        play {
            val at = (System.currentTimeMillis() + io.github.yohann69.sing.protocol.Clock.offsetMs).toDouble()
            when (it.state) {
                PlaybackState.playing -> if (cmd == "pause") it.copy(state = PlaybackState.paused, positionMs = it.estimatedPositionMs(), positionAt = at) else it
                PlaybackState.paused -> if (cmd == "play") it.copy(state = PlaybackState.playing, positionAt = at) else it
                else -> it
            }
        }
    }
    /** Says what this person sees and wants, so two people pressing together do not cancel each other. */
    fun playOrPause() = transport(if (_state.value.nowPlaying.state == PlaybackState.playing) "pause" else "play")
    fun guideVocal(v: Double) { if (send(ClientMessage.setGuideVocal(v))) play { it.copy(guideVocal = v) } }
    fun setKey(k: Int) { val n = k.coerceIn(-6, 6); if (send(ClientMessage.setKey(n))) play { it.copy(keyShift = n) } }
    fun setLyricOffset(ms: Int) { val n = ms.coerceIn(-5000, 5000); if (send(ClientMessage.setLyricOffset(n))) play { it.copy(lyricOffsetMs = n) } }
    /** Loops [count] lyric lines from the one being sung, for practice. */
    fun loopLines(count: Int) {
        val l = _lyrics.value ?: return
        val t = _state.value.nowPlaying.estimatedPositionMs() / 1000.0
        val i = l.lineIndex(t) ?: l.lines.indexOfFirst { it.start > t }.takeIf { it >= 0 } ?: return
        val last = minOf(l.lines.size - 1, i + count - 1)
        send(ClientMessage.setLoop(((l.lines[i].start - 1.0).coerceAtLeast(0.0) * 1000).toInt(), ((l.lines[last].end + 0.6) * 1000).toInt()))
    }
    fun stopLoop() { send(ClientMessage.setLoop(null, null)) }

    fun humSearch(file: java.io.File, onResult: (List<SongSummary>) -> Unit) = viewModelScope.launch {
        runCatching { client?.humSearch(file.readBytes()) }.onSuccess { onResult(it ?: emptyList()) }.onFailure { showToast(reason(it, "Could not search")) }
    }

    /** How late the mic hears the speakers, used by the Mac to line the voice up with the pitch guide. */
    fun setVoiceDelay(ms: Double) = updateSettings { it.copy(playback = it.playback.copy(roundTripLatencyMs = ms.coerceIn(0.0, 600.0))) }

    fun setTempo(t: Double) { send(ClientMessage.setTempo(t.coerceIn(0.75, 1.25))) }
    fun updateSettings(change: (SingSettings) -> SingSettings) {
        val base = _state.value.settings
        val s = change(base)
        if (send(ClientMessage.updateSettings(s, base))) _state.update { it.copy(settings = s) }
    }

    // Last, so every flow above exists before the connection starts using them.
    private var network: ConnectivityManager.NetworkCallback? = null

    /** The app is on screen again, or the Wi-Fi is back. */
    fun wake() { if (!_connected.value) client?.reconnectNow() }

    init {
        if (_saved.value != null) connect()
        val cb = object : ConnectivityManager.NetworkCallback() { override fun onAvailable(network: android.net.Network) = wake() }
        runCatching { app.getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(cb); network = cb }
    }
}

/**
 * One part of the live state. The screen redraws only when that part really changes, not on every message from the
 * Mac (positions, progress and meters arrive many times a second).
 */
@Composable
fun <T> PadViewModel.watch(key: Any? = null, pick: (LiveState) -> T): T {
    val held = remember(this, key) { mutableStateOf(pick(state.value), structuralEqualityPolicy()) }
    LaunchedEffect(this, key) { state.collect { held.value = pick(it) } }
    return held.value
}

/** The song on stage without its moving position: read the position from `state` while drawing. */
@Composable
fun PadViewModel.watchPlaying(): NowPlaying = watch { it.nowPlaying.copy(positionMs = 0, positionAt = 0.0) }
