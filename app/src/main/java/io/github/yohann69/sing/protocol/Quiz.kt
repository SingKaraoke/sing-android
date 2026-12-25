package io.github.yohann69.sing.protocol

import kotlinx.serialization.Serializable

/** "La Suite !", the lyrics quiz. Mirrors SingCore/Models/Quiz.swift; see protocol/lyrics-quiz.md in sing-apple. */

@Serializable
enum class AppMode { karaoke, quiz, show }

@Serializable
enum class QuizFormat { match, parcours, duel, ensemble, entrainement;
    companion object { val playable = listOf(match, parcours, duel, ensemble, entrainement) }
}

@Serializable
enum class QuizMatchStage { themes, common, finale }

@Serializable
enum class QuizPhase { intro, board, songChoice, roundIntro, songReveal, playing, approach, stopped, answering, locked, suspense, reveal, outcome, playOut, finaleOffer, duelNext, gameOver, suspended;
    val isAnswering: Boolean get() = this == stopped || this == answering
}

@Serializable
enum class QuizJokerKind { deuxMots, initiales, reecoute }

@Serializable
enum class QuizStrictness { strict, fair, lenient }

@Serializable
enum class QuizRevealPace { suspense, quick }

@Serializable
enum class QuizCommand { pause, resume, skip, replay, end, next }

@Serializable
data class QuizJokerCounts(val deuxMots: Int = 1, val initiales: Int = 1, val reecoute: Int = 1) {
    operator fun get(k: QuizJokerKind): Int = when (k) {
        QuizJokerKind.deuxMots -> deuxMots
        QuizJokerKind.initiales -> initiales
        QuizJokerKind.reecoute -> reecoute
    }

    companion object {
        const val UNLIMITED = 99
        val none = QuizJokerCounts(0, 0, 0)
    }
}

@Serializable
data class QuizSettings(
    val levels: List<Int> = listOf(10, 20, 30, 40, 50),
    val wordsByLevel: Map<String, List<Int>> = defaultWords,
    val leadInSeconds: Double = 40.0,
    val answerSeconds: Double = 0.0,
    val playOutSeconds: Double = 20.0,
    val strictness: QuizStrictness = QuizStrictness.fair,
    val showLetterCount: Boolean = true,
    val showLiveGuessOnTV: Boolean = true,
    val jokers: QuizJokerCounts = QuizJokerCounts(),
    val finale: Boolean = true,
    val doubleOrNothing: Boolean = true,
    val championChallenge: Boolean = true,
    /** Default volume of the original singers' voice before the blank, 0 to 1. */
    val originalVoice: Double = 0.6,
    val replaysPerSong: Int = 1,
    val commonMaxWords: Int = 40,
    val partyRounds: Int = 8,
    val partialPoints: Boolean = false,
    val avoidRepeatsDays: Double = 30.0,
    val languages: List<String> = emptyList(),
    val soundsVolume: Double = 0.8,
    val tapeStop: Boolean = true,
    val holdToLock: Boolean = true,
    val revealPace: QuizRevealPace = QuizRevealPace.suspense,
    val spotlights: Boolean = true,
    val switchAfterSong: Boolean = false,
) {
    companion object {
        val defaultWords = mapOf("10" to listOf(3, 4), "20" to listOf(4, 5), "30" to listOf(5, 6), "40" to listOf(6, 8), "50" to listOf(8, 10), "finale" to listOf(10, 14))
    }
}

/** One side of the game: a person, or a team sharing one tablet. Colours are never pink or blue. */
@Serializable
data class QuizPlayer(
    val id: String,
    val name: String,
    val emoji: String? = null,
    val colorHex: String,
    val singerIDs: List<Long> = emptyList(),
    val padID: String? = null,
    val micSourceID: String? = null,
)

@Serializable
data class QuizSetup(
    val format: QuizFormat,
    val players: List<QuizPlayer>,
    val songID: Long? = null,
    val levels: List<Int>? = null,
    val jokers: QuizJokerCounts? = null,
    val strictness: QuizStrictness? = null,
    val answerSeconds: Double? = null,
    val finale: Boolean? = null,
    val partyRounds: Int? = null,
    val seed: Long? = null,
)

@Serializable
data class QuizTheme(val id: String, val name: String, val kind: String, val symbol: String, val count: Int = 0, val points: Int? = null)

@Serializable
data class QuizSong(val id: Long, val title: String, val artist: String, val year: Int? = null, val hasArtwork: Boolean = false, val palette: List<String>? = null)

@Serializable
/** [playerID]: in the party game, the only player who paid for this hint. */
data class QuizHint(val index: Int, val text: String, val kind: String, val playerID: String? = null)

@Serializable
data class QuizBlank(val wordCount: Int, val letterCounts: List<Int> = emptyList(), val masks: List<String> = emptyList(), val startMs: Long = 0, val hints: List<QuizHint> = emptyList())

@Serializable
data class QuizGuess(val words: List<String> = emptyList(), val locked: Boolean = false, val lockedAt: Double? = null, val secondsToLock: Double? = null)

@Serializable
data class QuizLevelResult(val level: Int, val theme: String? = null, val right: Boolean? = null)

@Serializable
data class QuizChampion(val playerID: String, val name: String, val colorHex: String? = null, val singerIDs: List<Long> = emptyList(), val streak: Int = 0, val bestStreak: Int = 0, val cagnotte: Int? = null)

@Serializable
data class QuizRecognition(val available: Boolean = false, val locale: String? = null, val typingOnly: Boolean = false, val installing: Double? = null)

/** The song clock while the quiz plays music; `at` is milliseconds on the Mac's clock. */
@Serializable
data class QuizClock(val positionMs: Long, val at: Double, val running: Boolean) {
    fun positionSeconds(now0: Long = System.currentTimeMillis()): Double {
        val now = now0 + Clock.offsetMs
        return positionMs / 1000.0 + if (running) ((now - at) / 1000.0).coerceAtLeast(0.0) else 0.0
    }
}

@Serializable
data class QuizEvent(val kind: String, val playerID: String? = null, val text: String, val at: Double)

@Serializable
data class QuizState(
    val gameID: String,
    val phase: QuizPhase,
    val phaseStartedAt: Double,
    val format: QuizFormat,
    val players: List<QuizPlayer> = emptyList(),
    val scores: Map<String, Int> = emptyMap(),
    val currentPlayerIDs: List<String> = emptyList(),
    val levels: List<Int> = emptyList(),
    val ladder: List<QuizLevelResult> = emptyList(),
    val levelIndex: Int = 0,
    val round: Int = 0,
    val themes: List<QuizTheme> = emptyList(),
    val chosenThemeID: String? = null,
    val song: QuizSong? = null,
    val blank: QuizBlank? = null,
    val guesses: Map<String, QuizGuess> = emptyMap(),
    val verdicts: Map<String, List<Boolean>>? = null,
    val expectedWords: List<String>? = null,
    val revealedCount: Int = 0,
    val jokersLeft: Map<String, QuizJokerCounts> = emptyMap(),
    val timerEndsAt: Double? = null,
    val finaleOffered: Boolean = false,
    val inFinale: Boolean = false,
    val champion: QuizChampion? = null,
    val suspended: Boolean = false,
    val paused: Boolean = false,
    val listening: Map<String, Boolean> = emptyMap(),
    val recognition: QuizRecognition? = null,
    val lines: List<LyricLine>? = null,
    val blankLineIndex: Int? = null,
    val clock: QuizClock? = null,
    val roundPoints: Map<String, Int>? = null,
    val title: String? = null,
    val winnerIDs: List<String>? = null,
    val duelWords: Int? = null,
    val event: QuizEvent? = null,
    val challengeAvailable: Boolean? = null,
    val stage: QuizMatchStage? = null,
    val holderID: String? = null,
    val turn: Int? = null,
    val songChoices: List<QuizSong>? = null,
    val turnOrder: List<String>? = null,
    val isolatedIDs: List<String>? = null,
    val segment: Int? = null,
    val segmentWords: List<Int>? = null,
    val bellRang: Boolean? = null,
    val finaleStep: Int? = null,
    val finaleSecured: Int? = null,
    val finaleValues: List<Int>? = null,
    val doubleOffered: Boolean? = null,
    val banks: Map<String, Int>? = null,
    /** Volume of the original singers' voice before the blank for this game, 0 to 1. */
    val voiceVolume: Double? = null,
) {
    val practice: Boolean get() = format == QuizFormat.entrainement
    val isMatch: Boolean get() = format == QuizFormat.match
    val currentLevel: Int? get() = when {
        isMatch -> if (stage == QuizMatchStage.themes) themes.firstOrNull { it.id == chosenThemeID }?.points else null
        format == QuizFormat.parcours -> if (inFinale) null else levels.getOrNull(levelIndex)
        format == QuizFormat.ensemble -> levels.getOrNull(round) ?: levels.lastOrNull()
        else -> null
    }
    fun player(id: String?): QuizPlayer? = players.firstOrNull { it.id == id }
    /** Final order: whoever won first (a tie keeps the title with its holder), then by points. */
    val ranking: List<QuizPlayer> get() = players.sortedWith(compareByDescending<QuizPlayer> { it.id in winnerIDs.orEmpty() }.thenByDescending { scores[it.id] ?: 0 })
    /** The title holder, recognised by their singers: a player gets a new id in each game. */
    fun holdsTitle(p: QuizPlayer): Boolean = champion?.let { it.playerID == p.id || (p.singerIDs.isNotEmpty() && it.singerIDs.toSet() == p.singerIDs.toSet()) } == true
    fun isIsolated(id: String): Boolean = isolatedIDs?.contains(id) == true
    /** Holder first, then the challenger. */
    val matchPlayers: List<QuizPlayer> get() = player(holderID)?.let { h -> listOf(h) + players.filter { it.id != h.id } } ?: players
    /** Finale: what the step in play would secure (the double for the extra step). */
    val finaleStake: Int? get() {
        if (stage != QuizMatchStage.finale) return null
        val step = finaleStep ?: return null
        return finaleValues?.getOrNull(step) ?: ((finaleSecured ?: 0) * 2)
    }
    val doubleStep: Boolean get() = (finaleStep ?: 0) >= (finaleValues?.size ?: 5)
}

/** Words missing for each theme value of the match. */
val matchThemeWords = mapOf(10 to 2..2, 20 to 3..3, 30 to 4..5, 40 to 6..7, 50 to 8..9)

@Serializable
data class QuizTranscript(val playerID: String, val words: List<String> = emptyList(), val final: Boolean = false)

@Serializable
data class QuizGameSummary(val id: Long, val format: QuizFormat, val startedAt: Double, val players: List<RankedName> = emptyList(), val winner: String? = null, val rounds: Int = 0, val rightRounds: Int = 0)

@Serializable
data class QuizStats(
    val games: Int = 0,
    val rounds: Int = 0,
    val bestScore: Int = 0,
    val bestScorer: String? = null,
    val wordAccuracy: Double = 0.0,
    val roundAccuracy: Double = 0.0,
    val longestStreak: Int = 0,
    val streakHolder: String? = null,
    val favouriteThemes: List<RankedName> = emptyList(),
    val topPlayers: List<RankedName> = emptyList(),
    val jokersUsed: Int = 0,
    val averageSecondsToLock: Double? = null,
    val recent: List<QuizGameSummary> = emptyList(),
    val holderName: String? = null,
    val holderWins: Int? = null,
    val holderCagnotte: Int? = null,
    val holderSingerIDs: List<Long>? = null,
    val cagnottes: List<RankedName>? = null,
)
