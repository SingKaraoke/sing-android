package io.github.yohann69.sing.protocol

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/** Mirrors the Swift types in SingCore/Protocol; see protocol/README.md in sing-apple. */
object SingProtocol {
    const val VERSION = 1
    const val DEFAULT_PORT = 47800
    const val SERVICE_TYPE = "_sing._tcp."
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }
}

@Serializable
enum class Readiness { new, queuedForProcessing, processing, ready, failed, missingFile }

@Serializable
enum class LyricsKind { plain, line, word, syllable }

@Serializable
enum class PlaybackState { idle, preparing, countdown, playing, paused, finished }

@Serializable
enum class PadRole { host, guest }

@Serializable
data class SongSummary(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Long,
    val year: Int? = null,
    val genre: String? = null,
    val language: String? = null,
    val isrc: String? = null,
    val hasArtwork: Boolean = false,
    val readiness: Readiness = Readiness.new,
    val progress: Double? = null,
    val lyricsKind: LyricsKind? = null,
    val isDuet: Boolean = false,
    val playCount: Int = 0,
    val palette: List<String>? = null,
)

@Serializable
data class Singer(val id: Long, val name: String, val emoji: String? = null, val colorHex: String, val prefs: SingerPrefs? = null, val isGuest: Boolean? = null)

@Serializable
data class SingerPrefs(
    val hideScore: Boolean = false,
    val hideFromLeaderboard: Boolean = false,
    val hideStats: Boolean = false,
    val micPreset: String? = null,
    val guideVocal: Double? = null,
    val keyOffset: Int = 0,
    val rangeLow: Double? = null,
    val rangeHigh: Double? = null,
    val nameStyle: String = "both",
    val hasPIN: Boolean = false,
)

@Serializable
data class YearInKaraoke(val year: Int, val songs: Int, val minutes: Int, val nights: Int, val topSong: String? = null, val topArtist: String? = null, val bestScore: Int? = null, val bestScoreSong: String? = null, val favoriteDuetPartner: String? = null)

@Serializable
data class SingerStats(val singer: Singer, val plays: Int, val year: YearInKaraoke? = null)

@Serializable
data class SmartKey(val semitones: Int, val reason: String)

@Serializable
data class SettingsProfile(val name: String)

@Serializable
data class AuditEntry(val at: Double, val who: String, val action: String)

@Serializable
data class QueueEntry(
    val id: String,
    val song: SongSummary,
    val singers: List<Singer>,
    val addedBy: String? = null,
    val addedAt: Double,
    val estimatedStart: Double? = null,
    /** Set when the singers compete on this song. */
    val battle: Boolean? = null,
    /** Everyone sings the whole song at the same time, each on their own mic. */
    val liveBattle: Boolean? = null,
)

@Serializable
data class NowPlaying(
    val entry: QueueEntry? = null,
    val state: PlaybackState = PlaybackState.idle,
    val positionMs: Long = 0,
    val positionAt: Double = 0.0,
    val guideVocal: Double = 0.0,
    val currentLine: String? = null,
    val nextLine: String? = null,
    val keyShift: Int = 0,
    val tempo: Double = 1.0,
    val lyricOffsetMs: Int = 0,
    val loopStartMs: Int? = null,
    val loopEndMs: Int? = null,
) {
    fun estimatedPositionMs(now0: Long = System.currentTimeMillis()): Long = (now0 + Clock.offsetMs).let { now ->
        if (state == PlaybackState.playing) positionMs + ((now - positionAt.toLong()).coerceAtLeast(0) * tempo).toLong() else positionMs }
}

@Serializable
data class TVDisplaySettings(
    val showPreviousLine: Boolean = true,
    val showNextLine: Boolean = true,
    val showBackingVocals: Boolean = true,
    val showSingerNames: Boolean = true,
    val showSongInfo: Boolean = true,
    val showUpNext: Boolean = true,
    val showProgress: Boolean = true,
    val showPitchGuide: Boolean = true,
    val showLiveScore: Boolean = true,
    val showCountdown: Boolean = true,
    val showJoinQR: Boolean = true,
    val showTranslation: Boolean = false,
    val translationLanguage: String? = null,
    val showScoreReveal: Boolean = true,
    val showScoreDetails: Boolean = true,
    val showConfetti: Boolean = true,
    val immersiveReveal: Boolean = true,
    val showLeaderboard: Boolean = true,
    val showRomanization: Boolean = true,
    val showApplause: Boolean = true,
    val justForFun: Boolean = false,
    val lyricFont: String = "default",
    val contextLines: Int = 1,
    val showFunStats: Boolean = true,
    val showHostCode: Boolean = false,
    val estimatedWordWipe: Boolean = true,
    val resultSeconds: Double = 10.0,
    val lyricSize: Double = 96.0,
    val backgroundSpeed: Double = 28.0,
    val background: String = "artworkBlobs",
)

@Serializable
data class PlaybackSettings(
    val defaultGuideVocal: Double = 0.0,
    val countdownBetweenSongs: Boolean = true,
    val autoAdvance: Boolean = true,
    val micEnabled: Boolean = true,
    val micGain: Double = 0.8,
    val micReverb: Double = 0.35,
    val musicVolume: Double = 0.9,
    val playOriginalWhenNotReady: Boolean = false,
    val micPreset: String = "hall",
    val micEcho: Double = 0.0,
    val feedbackProtection: Boolean = true,
    val normalizeLoudness: Boolean = true,
    val difficulty: String = "normal",
    val separateMics: Boolean = false,
    val micChannelGains: List<Double> = listOf(1.0, 1.0, 1.0, 1.0),
    val micSlots: List<Int> = listOf(0, 1, 2, 3),
    val pitchCorrection: Double = 0.0,
    val crossfadeSeconds: Double = 0.0,
    val roundTripLatencyMs: Double = 0.0,
    val recordPerformances: Boolean = false,
    val keepRecordingsDays: Double = 30.0,
    val resultsMusic: Boolean = true,
    val resultsMusicVolume: Double = 0.6,
    val micSourceGains: Map<String, Double> = emptyMap(),
    val mutedMicSources: List<String> = emptyList(),
    val autoTune: Double = 0.0,
    val voicePitch: Double = 0.0,
    val doubler: Double = 0.0,
    val telephone: Double = 0.0,
    val robot: Double = 0.0,
)

/** A voice input on the Mac: one of its mic inputs ("input-<n>") or a phone or tablet ("phone-<padID>"). */
@Serializable
data class MicSource(
    val id: String, val name: String, val kind: String, val padID: String? = null, val gain: Double = 1.0, val muted: Boolean = false,
    /** This voice's colour on the TV pitch guide while several mics sing. */
    val colorHex: String? = null,
)

@Serializable
data class SingerScore(
    val id: String,
    val padID: String? = null,
    val singerID: Long? = null,
    val name: String,
    val colorHex: String? = null,
    val voice: String? = null,
    val total: Int,
    val grade: String,
    val title: String,
    val comment: String,
    val categories: List<ScoreCategory> = emptyList(),
)

@Serializable
data class PhoneMicStart(val singerID: Long? = null, val voice: String? = null)

@Serializable
data class QueueSettings(val fairRotation: Boolean = true, val autoFill: Boolean = false, val guestsCanQueue: Boolean = true, val guestsCanRemoveOwn: Boolean = true, val maxQueuedPerSinger: Int = 0, val readyFirst: Boolean = true)

/** What a host may correct on a song of the library. */
@Serializable
data class SongInfo(val title: String, val artist: String, val album: String? = null, val year: Int? = null, val genre: String? = null)

/** One look at everything before the party: the speakers, the TV and every mic. */
@Serializable
data class SoundCheck(val outputName: String? = null, val outputKind: String? = null, val musicVolume: Double = 1.0, val tvOn: Boolean = false, val mics: List<Mic> = emptyList()) {
    @Serializable
    data class Mic(val id: String, val name: String, val heard: Boolean = false, val level: Float = 0f, val problem: String? = null)
}

val micPresets = listOf("natural" to "Natural", "studio" to "Studio", "hall" to "Concert hall", "stadium" to "Stadium", "echo" to "Echo", "radio" to "Radio")

@Serializable
data class ThemeSettings(val preset: String = "ember")

/** Settings the pad does not edit are kept as raw JSON so they round-trip untouched. */
@Serializable
data class SingSettings(
    val tv: TVDisplaySettings = TVDisplaySettings(),
    val playback: PlaybackSettings = PlaybackSettings(),
    val theme: ThemeSettings = ThemeSettings(),
    val queue: QueueSettings = QueueSettings(),
    val services: JsonElement? = null,
    val storage: StorageSettings = StorageSettings(),
    val system: SystemSettings = SystemSettings(),
    val network: NetworkSettings = NetworkSettings(),
    val privacy: PrivacySettings = PrivacySettings(),
    val locks: Map<String, String> = emptyMap(),
    val quiz: QuizSettings = QuizSettings(),
    val show: ShowSettings = ShowSettings(),
)

@Serializable
data class PrivacySettings(val familyMode: Boolean = false, val keepHistory: Boolean = true, val guestsSeeStats: Boolean = true, val guestsCanRequest: Boolean = true, val guestsCanCreateSingers: Boolean = true, val guestsControlLive: Boolean = true, val appsJoinAsHost: Boolean = true)

@Serializable
data class SongSettings(val lyricOffsetMs: Int = 0, val defaultGuideVocal: Double? = null, val keyShift: Int = 0, val tempo: Double = 1.0, val hiddenInFamilyMode: Boolean = false, val pinned: Boolean = false)

@Serializable
data class StorageSettings(val limitGB: Double = 0.0, val stemsLimitGB: Double = 0.0, val lowDiskWarningGB: Double = 10.0, val autoFree: Boolean = true)

@Serializable
data class SystemSettings(
    val processLibraryInBackground: Boolean = true,
    val pauseProcessingWhileSinging: Boolean = true,
    val restAfterMinutes: Double = 0.0,
    /** Hour of the night (0 to 23) for heavy upkeep; JSON null is off. Kept as JSON so "off" goes back to the Mac as an explicit null. */
    val maintenanceHour: JsonElement = JsonPrimitive(4),
    /** Fill missing year, genre and artwork from MusicBrainz and the Cover Art Archive. */
    val musicBrainz: Boolean = true,
    /** Every screen asks "karaoke or quiz?" when Sing! opens; otherwise `lastMode` is used. Host pads only. */
    val askModeAtLaunch: Boolean = true,
    val lastMode: String = "karaoke",
)

@Serializable
data class NetworkSettings(val bonjourName: String = "", val port: Int = 47800, val maxPads: Int = 0)

@Serializable
data class SongRating(val songID: Long, val singerID: Long, val value: Int = 0, val favorite: Boolean = false, val neverSuggest: Boolean = false)

@Serializable
data class StorageCategory(val id: String, val name: String, val bytes: Long, val items: Int, val clearable: Boolean)

@Serializable
data class SongUsage(val id: Long, val title: String, val artist: String, val bytes: Long, val lastPlayedAt: Double? = null, val pinned: Boolean = false)

@Serializable
data class StorageReport(
    val categories: List<StorageCategory>,
    val totalBytes: Long,
    val diskFreeBytes: Long,
    val diskTotalBytes: Long,
    val limitBytes: Long? = null,
    val lowDisk: Boolean = false,
    val biggestSongs: List<SongUsage> = emptyList(),
)

@Serializable
data class ClearCacheRequest(val category: String? = null, val songID: Long? = null, val notPlayedForDays: Int? = null, val dryRun: Boolean = false)

@Serializable
data class ClearCacheResult(val freedBytes: Long, val songs: Int)

@Serializable
data class PadInfo(val id: String, val name: String, val model: String? = null, val role: PadRole, val pairedAt: Double, val lastSeenAt: Double? = null, val connected: Boolean = false)

@Serializable
data class OwnerSession(val ownerToken: String, val expiresAt: Double)

@Serializable
data class OwnerOverview(val pinRequired: Boolean, val services: JsonElement? = null, val storage: StorageReport, val pads: List<PadInfo>, val processingPaused: Boolean = false)

@Serializable
data class SessionInfo(val id: Long, val name: String? = null, val startedAt: Double, val playCount: Int)

@Serializable
data class CatalogTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationMs: Long = 0,
    val artworkURL: String? = null,
    val isrc: String? = null,
    val sources: List<String> = emptyList(),
    val year: Int? = null,
    val explicit: Boolean? = null,
)

@Serializable
data class SongRequest(val id: String, val track: CatalogTrack, val singers: List<Singer>, val requestedAt: Double, val votes: Int)

@Serializable
data class MicStatus(val state: String, val deviceName: String? = null, val level: Double = 0.0, val message: String? = null)

@Serializable
data class ScoreCategory(val name: String, val value: Int, val note: String)

@Serializable
data class RankedName(val name: String, val count: Int, val colorHex: String? = null)

@Serializable
data class PerformanceResult(
    val entryID: String,
    val songTitle: String,
    val artist: String,
    val singers: List<Singer>,
    val total: Int? = null,
    val grade: String? = null,
    val title: String,
    val comment: String,
    val categories: List<ScoreCategory> = emptyList(),
    val badges: List<String> = emptyList(),
    val leaderboard: List<RankedName> = emptyList(),
    val recordingID: Long? = null,
    val shareURL: String? = null,
    val perSinger: List<RankedName>? = null,
    val applause: Int? = null,
    val details: List<SingerScore>? = null,
    /** When the song ended, in milliseconds on the Mac's clock: the score show is timed from it. */
    val endedAt: Double = 0.0,
)

@Serializable
data class PartyRecap(
    val name: String? = null,
    val startedAt: Double,
    val endedAt: Double,
    val songs: Int,
    val minutes: Int,
    val singers: Int,
    val topSinger: RankedName? = null,
    val bestScore: RankedName? = null,
    val bestSong: String? = null,
    val topArtist: String? = null,
    val highlights: List<String> = emptyList(),
    val reelURL: String? = null,
)

@Serializable
data class LiveState(
    val nowPlaying: NowPlaying = NowPlaying(),
    val queue: List<QueueEntry> = emptyList(),
    val settings: SingSettings = SingSettings(),
    val singers: List<Singer> = emptyList(),
    val session: SessionInfo? = null,
    val requests: List<SongRequest> = emptyList(),
    val mic: MicStatus? = null,
    val result: PerformanceResult? = null,
    val leaderboard: List<RankedName>? = null,
    val funFacts: List<String>? = null,
    val joinURL: String? = null,
    val recap: PartyRecap? = null,
    val preparingByID: Map<String, Double> = emptyMap(),
    val micSources: List<MicSource>? = null,
    /** Absent until someone picks a mode; see `effectiveMode`. */
    val mode: AppMode? = null,
    val quiz: QuizState? = null,
    /** Always sent by Macs that know the quiz. */
    val quizResumable: Boolean? = null,
    val show: ShowState? = null,
    /** Always sent by Macs that know Le Grand Show. */
    val showResumable: Boolean? = null,
    val liveBattle: ShowScores? = null,
) {
    fun preparing(id: Long): Double? = preparingByID[id.toString()]

    /** null means "not chosen yet" only on a Mac that knows modes; older Macs are karaoke. */
    val effectiveMode: AppMode? get() = mode ?: if (quizResumable == null) AppMode.karaoke else null
}

@Serializable
data class ServerInfo(val name: String, val protocolVersion: Int, val minimumProtocolVersion: Int, val appVersion: String, val livePort: Int? = null, val time: Double? = null, val apkVersion: String? = null)

@Serializable
data class ModelInfo(val name: String, val task: String, val bytes: Long)

/** Milliseconds the Mac's clock is ahead of this device's; set on each connection. */
object Clock { @Volatile var offsetMs: Long = 0 }

@Serializable
data class PairRequest(val code: String, val deviceName: String, val deviceModel: String, val protocolVersion: Int = SingProtocol.VERSION, val deviceID: String? = null)

@Serializable
data class PairResponse(val token: String, val padID: String, val role: PadRole, val server: ServerInfo)

@Serializable
data class SearchResponse(val songs: List<SongSummary>, val total: Int, val catalog: List<CatalogTrack> = emptyList())

@Serializable
data class Shelf(val kind: String, val songs: List<SongSummary> = emptyList())

@Serializable
data class BrowseResponse(val shelves: List<Shelf> = emptyList(), val genres: List<RankedName> = emptyList(), val decades: List<RankedName> = emptyList())

@Serializable
data class Suggestion(val song: SongSummary, val reason: String)

@Serializable
data class RankedSong(val song: SongSummary, val count: Int)

@Serializable
data class NightSummary(val id: Long, val startedAt: Double, val plays: Int, val singers: Int)

@Serializable
data class StatsResponse(
    val period: String,
    val totalPlays: Int = 0,
    val totalMinutes: Int = 0,
    val distinctSongs: Int = 0,
    val topSongs: List<RankedSong> = emptyList(),
    val topArtists: List<RankedName> = emptyList(),
    val topSingers: List<RankedName> = emptyList(),
    val mostSkipped: List<RankedSong> = emptyList(),
    val busiestNights: List<NightSummary> = emptyList(),
    val decades: List<RankedName> = emptyList(),
    val genres: List<RankedName>? = null,
    val duetPairs: List<RankedName>? = null,
    val scoreTrend: List<RankedName>? = null,
    val history: List<PlayedSong>? = null,
)

@Serializable
data class PlayedSong(val song: SongSummary, val singers: List<Singer> = emptyList(), val startedAt: Double, val score: Int? = null, val recordingID: Long? = null)

@Serializable
data class ErrorBody(val code: String, val message: String)

@Serializable
data class LyricSegment(val text: String, val start: Double, val end: Double, val endsWord: Boolean = true)

@Serializable
data class LyricLine(
    val id: Int,
    val start: Double,
    val end: Double,
    val agent: String? = null,
    val segments: List<LyricSegment>,
    val background: List<LyricSegment> = emptyList(),
    val translation: String? = null,
    val romanization: String? = null,
) {
    val text: String get() = segments.joinToString("") { it.text + if (it.endsWord) " " else "" }.trim()
}

@Serializable
data class Agent(val id: String, val name: String? = null, val isGroup: Boolean = false)

/** Colors for the voices of a song with several singers: no pink or blue. */
val voicePalette = listOf(0xFFFFB547, 0xFF7BE07B, 0xFFB28DFF, 0xFFFF7A4D, 0xFFFFE45C, 0xFFC6F06B, 0xFFE89A5B, 0xFF9FD8A8)

@Serializable
data class Lyrics(val kind: LyricsKind, val source: String, val language: String? = null, val agents: List<Agent> = emptyList(), val lines: List<LyricLine>) {
    /** Singer voices in order of appearance, everyone-together lines left out. */
    val voices: List<String> by lazy {
        val groups = agents.filter { it.isGroup }.map { it.id }.toSet()
        lines.mapNotNull { it.agent }.filter { it !in groups }.distinct()
    }

    /** During a pause of several seconds, how far through it we are (0 to 1); null while singing or just before the next line. */
    fun breakProgress(t: Double): Double? {
        val next = lines.indexOfFirst { it.start > t }.takeIf { it >= 0 } ?: return null
        if (!hasBreak(next)) return null
        val start = if (next > 0) lines[next - 1].end + 0.4 else 0.0
        val resume = lines[next].start - 1.0
        if (t < start || t >= resume) return null
        return (t - start) / maxOf(0.5, resume - start)
    }

    /** True when the dots stand between line i - 1 and line i (or before the first line). */
    fun hasBreak(i: Int): Boolean {
        val line = lines.getOrNull(i) ?: return false
        val prevEnd = if (i > 0) lines[i - 1].end else 0.0
        return line.start - prevEnd >= 4.5
    }

    /** Which voice sings this line when there are two or more; null otherwise. */
    fun voiceIndex(line: LyricLine): Int? = if (voices.size < 2) null else line.agent?.let { voices.indexOf(it).takeIf { i -> i >= 0 } }

    fun lineIndex(t: Double): Int? {
        var found: Int? = null
        for ((i, l) in lines.withIndex()) { if (l.start <= t) found = i else break }
        return found
    }
}

/** Live messages: `{"type": "...", "data": {...}}` in both directions. */
/** One singer's line in a livePitch frame: their mic source id ("phone-<padID>" or "input-<n>"), colour and live score. */
@Serializable
data class LiveVoiceFrame(
    val id: String,
    val name: String,
    val emoji: String? = null,
    val colorHex: String,
    val points: List<List<Double>> = emptyList(),
    val score: Int? = null,
)

sealed interface ServerMessage {
    data class Hello(val server: ServerInfo, val role: PadRole, val padID: String) : ServerMessage
    data class State(val state: LiveState) : ServerMessage
    data class Position(val positionMs: Long, val at: Double) : ServerMessage
    data class Progress(val songID: Long, val progress: Double, val readiness: Readiness) : ServerMessage
    data class YoureUp(val songsAway: Int, val entryID: String, val singerID: Long) : ServerMessage
    data class Toast(val message: String) : ServerMessage
    data class Error(val body: ErrorBody) : ServerMessage
    data class Meter(val levels: List<Float>, val sources: Map<String, Float> = emptyMap()) : ServerMessage
    /** The newest stretch of the TV's live pitch lines; points are [time, midi, onTarget 0/1]. */
    data class LivePitch(val points: List<List<Double>>, val score: Int?, val voices: List<LiveVoiceFrame>) : ServerMessage
    /** What the Mac hears a quiz player answer. */
    data class Transcript(val transcript: QuizTranscript) : ServerMessage
    /** The live ranking of a battle. */
    data class Scores(val scores: ShowScores) : ServerMessage

    companion object {
        @Serializable private data class HelloData(val server: ServerInfo, val role: PadRole, val padID: String)
        @Serializable private data class PositionData(val positionMs: Long, val at: Double)
        @Serializable private data class ProgressData(val songID: Long, val progress: Double, val readiness: Readiness)
        @Serializable private data class YoureUpData(val songsAway: Int, val entryID: String, val singerID: Long)
        @Serializable private data class ToastData(val message: String)
        @Serializable private data class MeterData(val levels: List<Float>, val sources: Map<String, Float>? = null)
        @Serializable private data class LivePitchData(val points: List<List<Double>> = emptyList(), val score: Int? = null, val voices: List<LiveVoiceFrame> = emptyList())

        fun parse(text: String): ServerMessage? {
            val j = SingProtocol.json
            val obj = runCatching { j.parseToJsonElement(text).jsonObject }.getOrNull() ?: return null
            val data = obj["data"] ?: return null
            return runCatching {
                when (obj["type"]?.jsonPrimitive?.content) {
                    "hello" -> j.decodeFromJsonElement<HelloData>(data).let { Hello(it.server, it.role, it.padID) }
                    "state" -> State(j.decodeFromJsonElement(data))
                    "position" -> j.decodeFromJsonElement<PositionData>(data).let { Position(it.positionMs, it.at) }
                    "progress" -> j.decodeFromJsonElement<ProgressData>(data).let { Progress(it.songID, it.progress, it.readiness) }
                    "youreUp" -> j.decodeFromJsonElement<YoureUpData>(data).let { YoureUp(it.songsAway, it.entryID, it.singerID) }
                    "toast" -> Toast(j.decodeFromJsonElement<ToastData>(data).message)
                    "error" -> Error(j.decodeFromJsonElement(data))
                    "meter" -> j.decodeFromJsonElement<MeterData>(data).let { Meter(it.levels, it.sources ?: emptyMap()) }
                    "livePitch" -> j.decodeFromJsonElement<LivePitchData>(data).let { LivePitch(it.points, it.score, it.voices) }
                    "quizTranscript" -> Transcript(j.decodeFromJsonElement(data))
                    "showScores" -> Scores(j.decodeFromJsonElement(data))
                    else -> null
                }
            }.getOrNull()
        }
    }
}

object ClientMessage {
    private fun msg(type: String, data: JsonElement?): String =
        buildJsonObject { put("type", type); if (data != null) put("data", data) }.toString()

    private inline fun <reified T> enc(v: T) = SingProtocol.json.encodeToJsonElement(v)

    fun auth(token: String) = msg("auth", buildJsonObject { put("token", token) })
    fun enqueue(songID: Long, singerIDs: List<Long>, playNext: Boolean, battle: Boolean = false, liveBattle: Boolean = false) =
        msg("enqueue", buildJsonObject { put("songID", songID); put("singerIDs", enc(singerIDs)); put("playNext", playNext); if (battle) put("battle", true); if (liveBattle) put("liveBattle", true) })
    fun deviceStatus(battery: Double?) = msg("deviceStatus", buildJsonObject { battery?.let { put("battery", it) } })
    fun setLoop(startMs: Int?, endMs: Int?) = msg("setLoop", buildJsonObject { startMs?.let { put("startMs", it) }; endMs?.let { put("endMs", it) } })
    fun remove(entryID: String) = msg("remove", buildJsonObject { put("entryID", entryID) })
    fun move(entryID: String, toIndex: Int) = msg("move", buildJsonObject { put("entryID", entryID); put("toIndex", toIndex) })
    fun transport(command: String) = msg("transport", buildJsonObject { put("command", command) })
    fun setGuideVocal(v: Double) = msg("setGuideVocal", buildJsonObject { put("value", v) })
    /** [base]: the settings seen before the change, so the Mac only applies the difference. */
    fun updateSettings(s: SingSettings, base: SingSettings) = buildJsonObject { put("type", "updateSettings"); put("data", enc(s)); put("base", enc(base)) }.toString()
    fun request(track: CatalogTrack, singerIDs: List<Long>) =
        msg("request", buildJsonObject { put("track", enc(track)); put("singerIDs", enc(singerIDs)) })
    fun seek(ms: Long) = msg("seek", buildJsonObject { put("positionMs", ms) })
    fun endParty() = msg("endParty", null)
    fun dismissRequest(id: String) = msg("dismissRequest", buildJsonObject { put("entryID", id) })
    fun setKey(semitones: Int) = msg("setKey", buildJsonObject { put("semitones", semitones) })
    fun setTempo(v: Double) = msg("setTempo", buildJsonObject { put("value", v) })
    fun setLyricOffset(ms: Int) = msg("setLyricOffset", buildJsonObject { put("ms", ms) })
    fun ping() = msg("ping", null)

    fun setMode(mode: AppMode) = msg("setMode", buildJsonObject { put("mode", mode.name) })
    fun quizStart(setup: QuizSetup) = msg("quizStart", enc(setup))
    fun quizResume() = msg("quizResume", buildJsonObject {})
    fun quizChooseTheme(themeID: String) = msg("quizChooseTheme", buildJsonObject { put("themeID", themeID) })
    /** One of the two offered songs: the same message, the id prefixed by "song-". */
    fun quizChooseSong(songID: Long) = quizChooseTheme("song-$songID")
    fun quizGuess(words: List<String>, playerID: String? = null) = msg("quizGuess", buildJsonObject { put("words", enc(words)); playerID?.let { put("playerID", it) } })
    fun quizEditWord(index: Int, text: String, playerID: String? = null) = msg("quizEditWord", buildJsonObject { put("index", index); put("text", text); playerID?.let { put("playerID", it) } })
    fun quizResing(playerID: String? = null) = msg("quizResing", buildJsonObject { playerID?.let { put("playerID", it) } })
    fun quizLock(playerID: String? = null) = msg("quizLock", buildJsonObject { playerID?.let { put("playerID", it) } })
    fun quizJoker(kind: QuizJokerKind, playerID: String? = null) = msg("quizJoker", buildJsonObject { put("kind", kind.name); playerID?.let { put("playerID", it) } })
    fun quizFinale(play: Boolean) = msg("quizFinale", buildJsonObject { put("play", play) })
    fun quizOverride(playerID: String, index: Int, correct: Boolean) = msg("quizOverride", buildJsonObject { put("playerID", playerID); put("index", index); put("correct", correct) })
    fun quizControl(command: QuizCommand) = msg("quizControl", buildJsonObject { put("command", command.name) })
    fun quizClaim(playerID: String) = msg("quizClaim", buildJsonObject { put("playerID", playerID) })
    fun quizVoice(volume: Double) = msg("quizVoice", buildJsonObject { put("volume", volume) })

    fun showStart(setup: ShowSetup) = msg("showStart", enc(setup))
    fun showResume() = msg("showResume", buildJsonObject {})
    fun showJoin(playerID: String? = null, singerID: Long? = null, name: String? = null, teamID: String? = null) =
        msg("showJoin", buildJsonObject { playerID?.let { put("playerID", it) }; singerID?.let { put("singerID", it) }; name?.let { put("name", it) }; teamID?.let { put("teamID", it) } })
    fun showLeave(playerID: String) = msg("showLeave", buildJsonObject { put("playerID", playerID) })
    fun showTeam(playerID: String, teamID: String) = msg("showTeam", buildJsonObject { put("playerID", playerID); put("teamID", teamID) })
    fun showAnswer(choice: Int, playerID: String?, index: Int) = msg("showAnswer", buildJsonObject { put("choice", choice); playerID?.let { put("playerID", it) }; put("index", index) })
    /** [at]: when the button was pressed, on the Mac's clock. */
    fun showBuzz(at: Long, playerID: String?, index: Int) = msg("showBuzz", buildJsonObject { put("at", at); playerID?.let { put("playerID", it) }; put("index", index) })
    fun showJudge(right: Boolean) = msg("showJudge", buildJsonObject { put("right", right) })
    fun showSing(yes: Boolean, playerID: String?) = msg("showSing", buildJsonObject { put("yes", yes); playerID?.let { put("playerID", it) } })
    fun showControl(command: ShowCommand) = msg("showControl", buildJsonObject { put("command", command.name) })
    fun showProgram(action: String, segmentID: String? = null, toIndex: Int? = null, kind: ShowSegmentKind? = null) =
        msg("showProgram", buildJsonObject { put("action", action); segmentID?.let { put("segmentID", it) }; toIndex?.let { put("toIndex", it) }; kind?.let { put("kind", it.name) } })
}

fun JsonObject.str(key: String) = this[key]?.jsonPrimitive?.content

@Serializable
data class RecordingInfo(
    val id: Long,
    val songID: Long? = null,
    val songTitle: String,
    val artist: String = "",
    val singers: List<Singer> = emptyList(),
    val recordedAt: Double,
    val durationMs: Long = 0,
    val score: Int? = null,
    val kept: Boolean = false,
    val shareToken: String = "",
)

@Serializable
data class PhoneMicSession(val port: Int, val key: String, val sampleRate: Int = 24000, val samplesPerPacket: Int = 480)

/** Where this tablet's voice loses time on its way to the room, in ms; null where it could not be measured. */
@Serializable
data class PhoneMicLatency(
    val captureMs: Double? = null,
    val networkMs: Double? = null,
    val bufferMs: Double = 0.0,
    val macMs: Double = 0.0,
    val speakersMs: Double? = null,
    val totalMs: Double = 0.0,
    val outputName: String? = null,
    val outputKind: String? = null,
    val beepHeard: Boolean? = null,
)
