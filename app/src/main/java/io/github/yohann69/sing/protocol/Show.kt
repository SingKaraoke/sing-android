package io.github.yohann69.sing.protocol

import kotlinx.serialization.Serializable

/** "Le Grand Show". Mirrors SingCore/Models/Show.swift; see protocol/grand-show.md in sing-apple. */

@Serializable
enum class ShowKind { relay, battle, blind, evening }

@Serializable
enum class ShowSegmentKind { battle, relay, blind, ensemble, solo;
    val sung: Boolean get() = this == battle || this == relay || this == solo
}

@Serializable
enum class ShowPhase { lobby, title, countdown, singing, question, buzzed, reveal, singOffer, singNext, results, scoreboard, ceremony, gameOver, suspended }

@Serializable
enum class BlindKind { layers, riff, intro, helium, missingWords }

@Serializable
enum class BlindAnswerMode { choices, buzzer }

@Serializable
enum class ShowCommand { start, pause, resume, skip, replay, next, end }

@Serializable
data class ShowSettings(
    val joinSeconds: Double = 20.0,
    val difficulty: String = "normal",
    val soundsVolume: Double = 0.8,
    val titleSeconds: Double = 6.0,
    val resultSeconds: Double = 12.0,
    val relayMinLines: Int = 1,
    val relayMaxLines: Int = 3,
    val relayAnnounceSeconds: Double = 3.0,
    val relayGateMs: Int = 300,
    val relayLives: Int = 3,
    val relayElimination: Boolean = false,
    val blindKinds: List<String> = BlindKind.entries.map { it.name },
    val blindQuestions: Int = 10,
    val blindAnswer: BlindAnswerMode = BlindAnswerMode.choices,
    val buzzerAloud: Boolean = false,
    val answerSeconds: Double = 20.0,
    val buzzSeconds: Double = 8.0,
    val layerSeconds: Double = 6.0,
    val layerPoints: List<Int> = listOf(1000, 700, 400, 200),
    val riffSeconds: Double = 3.0,
    val introSeconds: Double = 10.0,
    val heliumSemitones: Int = 8,
    val heliumBacking: Double = 0.1,
    val missingWordsMax: Int = 2,
    val streakBonus: Int = 100,
    val singToDouble: Boolean = true,
    val eveningMinutes: Int = 60,
    val rankPoints: List<Int> = listOf(10, 6, 4, 2),
    val finaleDouble: Boolean = true,
    val eveningQuestions: Int = 6,
    val ensembleRounds: Int = 3,
)

@Serializable
data class ShowPlayer(
    val id: String,
    val name: String,
    val emoji: String? = null,
    val colorHex: String,
    val singerID: Long? = null,
    val padID: String? = null,
    val micSourceID: String? = null,
    val teamID: String? = null,
)

@Serializable
data class ShowTeam(val id: String, val name: String, val colorHex: String) {
    companion object {
        val presets = listOf(
            ShowTeam("t1", "Les Lampions", "#FFB547"), ShowTeam("t2", "Les Cigales", "#7BE07B"),
            ShowTeam("t3", "Les Comètes", "#B28DFF"), ShowTeam("t4", "Les Tambours", "#FF7A4D"),
        )
    }
}

@Serializable
data class ShowSetup(
    val kind: ShowKind,
    val players: List<ShowPlayer>,
    val teams: List<ShowTeam> = emptyList(),
    val songID: Long? = null,
    val elimination: Boolean? = null,
    val blindKinds: List<BlindKind>? = null,
    val questions: Int? = null,
    val answer: BlindAnswerMode? = null,
    val minutes: Int? = null,
    val seed: Long? = null,
)

@Serializable
data class ShowRank(val id: String, val name: String, val colorHex: String, val points: Int, val place: Int)

@Serializable
data class ShowTurn(val index: Int, val playerIDs: List<String>, val startMs: Long, val endMs: Long, val kind: String)

@Serializable
data class ShowTurnResult(val index: Int, val playerID: String, val passed: Boolean, val accuracy: Int, val points: Int)

@Serializable
data class ShowRelayState(
    val current: ShowTurn? = null,
    val next: ShowTurn? = null,
    val chain: Int = 0,
    val bestChain: Int = 0,
    val points: Int = 0,
    val lives: Int = 3,
    val maxLives: Int = 3,
    val elimination: Boolean = false,
    val out: List<String> = emptyList(),
    val last: ShowTurnResult? = null,
)

@Serializable
data class ShowBattleState(val voices: Map<String, String> = emptyMap(), val silent: List<String> = emptyList())

@Serializable
data class ShowChoice(val id: Int, val title: String, val detail: String? = null)

/** The blind test; `correct`, `answer` and `song` come with the reveal only. */
@Serializable
data class ShowBlindState(
    val index: Int,
    val total: Int,
    val kind: BlindKind,
    val mode: BlindAnswerMode = BlindAnswerMode.choices,
    val aloud: Boolean = false,
    val layer: Int? = null,
    val layerPoints: List<Int>? = null,
    val value: Int = 0,
    val choices: List<ShowChoice>? = null,
    val line: String? = null,
    val lineSong: String? = null,
    val answered: List<String> = emptyList(),
    val buzzed: String? = null,
    val lockedOut: List<String> = emptyList(),
    val correct: Int? = null,
    val answer: String? = null,
    val song: QuizSong? = null,
    val gained: Map<String, Int>? = null,
    val streaks: Map<String, Int> = emptyMap(),
    val singer: String? = null,
    val doubled: Boolean? = null,
    val words: List<String>? = null,
    val expected: String? = null,
)

@Serializable
data class ShowSegment(val id: String, val kind: ShowSegmentKind, val teamID: String? = null, val done: Boolean = false, val skipped: Boolean = false, val finale: Boolean = false)

@Serializable
data class ShowTrophy(val kind: String, val name: String = "", val colorHex: String, val value: Int)

@Serializable
data class ShowEveningState(
    val segments: List<ShowSegment> = emptyList(),
    val index: Int = 0,
    val board: List<ShowRank> = emptyList(),
    val gained: Map<String, Int> = emptyMap(),
    val trophies: List<ShowTrophy>? = null,
)

@Serializable
data class ShowState(
    val gameID: String,
    val kind: ShowKind,
    val segment: ShowSegmentKind,
    val phase: ShowPhase = ShowPhase.lobby,
    val phaseStartedAt: Double = 0.0,
    val timerEndsAt: Double? = null,
    val players: List<ShowPlayer> = emptyList(),
    val teams: List<ShowTeam> = emptyList(),
    val micless: List<String> = emptyList(),
    val sharedMic: Boolean = false,
    val singers: List<String> = emptyList(),
    val song: QuizSong? = null,
    val ranking: List<ShowRank> = emptyList(),
    val teamRanking: List<ShowRank> = emptyList(),
    val relay: ShowRelayState? = null,
    val battle: ShowBattleState? = null,
    val blind: ShowBlindState? = null,
    val evening: ShowEveningState? = null,
    val event: QuizEvent? = null,
    val paused: Boolean = false,
    val suspended: Boolean = false,
) {
    fun player(id: String?): ShowPlayer? = players.firstOrNull { it.id == id }
    fun team(id: String?): ShowTeam? = teams.firstOrNull { it.id == id }
    fun members(teamID: String): List<ShowPlayer> = players.filter { it.teamID == teamID }
    /** Teams when there are some, players otherwise. */
    val board: List<ShowRank> get() = if (teams.isEmpty()) ranking else teamRanking
}

@Serializable
data class ShowScores(val ranking: List<ShowRank> = emptyList(), val teamRanking: List<ShowRank> = emptyList())

@Serializable
data class ShowLibrary(val ready: Map<String, Int> = emptyMap(), val songs: Int = 0, val preparing: Boolean = false)
