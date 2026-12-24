package io.github.yohann69.sing.ui

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import io.github.yohann69.sing.protocol.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders every quiz screen at the tablet's real size (3408 × 2272, 400 dpi, landscape) from made-up states, into
 * app/build/quiz-screens. Run: ./gradlew :app:testDebugUnitTest --tests '*QuizScreensShots*'
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1363dp-h909dp-land-400dpi")
class QuizScreensShots {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, ms: Long = 2600, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent(content)
        rule.mainClock.advanceTimeBy(ms)
        val b = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/quiz-screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Composable private fun Screen(ui: QuizUi, act: QuizAct, step: HomeStep = HomeStep.formats, format: QuizFormat = QuizFormat.match) = SingTheme(Room.Quiz) {
        androidx.compose.foundation.layout.Box { ShowBackdrop(); QuizStage(ui, act, step, format); QuizShows(ui) }
    }

    private val now get() = System.currentTimeMillis().toDouble()
    private val lea = QuizPlayer("lea", "Léa", null, "#FF8A3D", listOf(1), "pad")
    private val hugo = QuizPlayer("hugo", "Hugo", null, "#9BE564", listOf(2), null)
    private val ines = QuizPlayer("ines", "Inès", null, "#FFC145", listOf(3), null)
    private val malik = QuizPlayer("malik", "Malik", null, "#4FD08A", listOf(4), null)
    private val singers = listOf(Singer(1, "Léa", null, "#FF8A3D"), Singer(2, "Hugo", null, "#9BE564"), Singer(3, "Inès", null, "#FFC145"), Singer(4, "Malik", null, "#4FD08A"), Singer(5, "Zoé", null, "#F2A541"))
    private val stats = QuizStats(games = 12, wordAccuracy = 0.74, roundAccuracy = 0.58, bestScore = 120, longestStreak = 6, holderName = "Hugo", holderWins = 3, holderCagnotte = 7000, holderSingerIDs = listOf(2), averageSecondsToLock = 4.2, jokersUsed = 9)
    private val song = QuizSong(7, "Le Phare de minuit", "Les Lampions", 1986)
    private val song2 = QuizSong(8, "Valse des néons", "Clara Sauvage", 2004)
    private val themes = listOf(
        QuizTheme("t1", "Années 80", "decade", "calendar", 40, 10), QuizTheme("t2", "Chansons d'amour", "mood", "heart", 30, 20),
        QuizTheme("t3", "Ça danse", "genre", "dance", 25, 30), QuizTheme("t4", "Duos mythiques", "people", "person.2", 18, 40), QuizTheme("t5", "Génériques", "tv", "sparkles", 12, 50))
    private fun line(id: Int, start: Double, text: String) = LyricLine(id, start, start + 3.5, segments = text.split(" ").mapIndexed { i, w -> LyricSegment(w, start + i * 0.4, start + i * 0.4 + 0.35) })
    private val lines = listOf(
        line(0, 10.0, "Sur la jetée les lampes vacillent"), line(1, 14.0, "Le vent du large a pris nos voix"),
        line(2, 18.0, "On danse encore quand tout s'éteint"), line(3, 22.0, "Et la marée revient vers toi"),
        line(4, 26.0, "Garde la lumière du phare"), line(5, 30.0, "Jusqu'au matin, jusqu'à demain"))
    private val blank = QuizBlank(5, listOf(5, 2, 7, 3, 5), listOf("_____", "__", "_______", "___", "_____"))
    private fun match(phase: QuizPhase, age: Double = 2500.0) = QuizState(
        "g1", phase, now - age, QuizFormat.match, players = listOf(hugo, lea), scores = mapOf("hugo" to 30, "lea" to 50), currentPlayerIDs = listOf("lea"),
        themes = themes, song = song, stage = QuizMatchStage.themes, holderID = "hugo", voiceVolume = 0.6, lines = lines, blank = blank,
        clock = QuizClock(20_500, now, false), jokersLeft = mapOf("lea" to QuizJokerCounts(0, 0, 1)), songChoices = listOf(song, song2))
    private val host = QuizUi(singers = singers, mySinger = 1, myPadID = "pad", stats = stats)
    private val leaUi = host.copy(me = "lea", myPlayers = listOf("lea"), micOn = true)

    @Test fun s01_home() = shot("01-home") { Screen(host, QuizAct()) }
    @Test fun s02_players_match() = shot("02-players-match") { Screen(host, QuizAct(), HomeStep.players, QuizFormat.match) }
    @Test fun s03_players_ensemble() = shot("03-players-ensemble") { Screen(host, QuizAct(), HomeStep.players, QuizFormat.ensemble) }
    @Test fun s04_intro() = shot("04-intro") { Screen(leaUi.copy(quiz = match(QuizPhase.intro)), QuizAct()) }
    @Test fun s05_board() = shot("05-theme-board") { Screen(leaUi.copy(quiz = match(QuizPhase.board)), QuizAct()) }
    @Test fun s06_board_chosen() = shot("06-theme-chosen") { Screen(leaUi.copy(quiz = match(QuizPhase.board).copy(chosenThemeID = "t3")), QuizAct()) }
    @Test fun s07_songs() = shot("07-song-choice") { Screen(leaUi.copy(quiz = match(QuizPhase.songChoice).copy(chosenThemeID = "t3")), QuizAct()) }
    @Test fun s08_song() = shot("08-song-reveal") { Screen(leaUi.copy(quiz = match(QuizPhase.songReveal).copy(chosenThemeID = "t3")), QuizAct()) }
    @Test fun s09_playing() = shot("09-playing") { Screen(leaUi.copy(quiz = match(QuizPhase.playing).copy(chosenThemeID = "t3")), QuizAct()) }
    @Test fun s10_approach() = shot("10-approach") { Screen(leaUi.copy(quiz = match(QuizPhase.approach).copy(chosenThemeID = "t3", clock = QuizClock(25_000, now, false))), QuizAct()) }
    @Test fun s11_answer() = shot("11-answer") {
        Screen(leaUi.copy(quiz = match(QuizPhase.answering).copy(chosenThemeID = "t3", listening = mapOf("lea" to true), lines = lines.take(4)),
            transcripts = mapOf("lea" to QuizTranscript("lea", listOf("garde", "la", "lumière")))), QuizAct(micLevel = { 0.6f }))
    }
    @Test fun s12_answer_locked() = shot("12-answer-locked") {
        Screen(leaUi.copy(quiz = match(QuizPhase.locked).copy(chosenThemeID = "t3", lines = lines.take(4), guesses = mapOf("lea" to QuizGuess(listOf("garde", "la", "lumière", "du", "phare"), true)))), QuizAct())
    }
    @Test fun s13_reveal() = shot("13-reveal", 3500) {
        Screen(leaUi.copy(quiz = match(QuizPhase.reveal).copy(chosenThemeID = "t3", lines = lines.take(4), guesses = mapOf("lea" to QuizGuess(listOf("garde", "la", "lumiere", "des", "phares"), true)),
            verdicts = mapOf("lea" to listOf(true, true, true, false, false)), expectedWords = listOf("garde", "la", "lumière", "du", "phare"), revealedCount = 5)), QuizAct())
    }
    @Test fun s14_watch() = shot("14-spectator-answer") {
        Screen(host.copy(quiz = match(QuizPhase.answering).copy(chosenThemeID = "t3", lines = lines.take(4), guesses = mapOf("lea" to QuizGuess(listOf("garde", "la"), false)))), QuizAct())
    }
    @Test fun s15_ensemble() = shot("15-ensemble-reveal") {
        val q = QuizState("g2", QuizPhase.reveal, now - 2000, QuizFormat.ensemble, players = listOf(lea, hugo, ines, malik), scores = mapOf("lea" to 40, "hugo" to 20, "ines" to 60, "malik" to 10),
            currentPlayerIDs = listOf("lea", "hugo", "ines", "malik"), levels = listOf(10, 20, 30, 40, 50), round = 2, blank = blank, song = song, lines = lines.take(4),
            guesses = mapOf("lea" to QuizGuess(listOf("garde", "la", "lumière", "du", "phare"), true), "hugo" to QuizGuess(listOf("garde", "ta", "lumière", "", "phare"), true),
                "ines" to QuizGuess(listOf("garde", "la", "lumière", "du", "phare"), true), "malik" to QuizGuess(listOf("prends", "la", "lumière"), true)),
            verdicts = mapOf("lea" to List(5) { true }, "hugo" to listOf(true, false, true, false, true), "ines" to List(5) { true }, "malik" to listOf(false, true, true, false, false)),
            expectedWords = listOf("garde", "la", "lumière", "du", "phare"), revealedCount = 4, roundPoints = mapOf("lea" to 30, "ines" to 30))
        Screen(host.copy(quiz = q), QuizAct())
    }
    @Test fun s16_booth() = shot("16-isolation") {
        val q = match(QuizPhase.playing).copy(stage = QuizMatchStage.common, isolatedIDs = listOf("hugo"), players = listOf(hugo.copy(padID = "pad"), lea.copy(padID = "other")))
        Screen(host.copy(quiz = q, myPlayers = listOf("hugo")), QuizAct())
    }
    @Test fun s17_finale() = shot("17-finale-offer") {
        val q = match(QuizPhase.finaleOffer).copy(stage = QuizMatchStage.finale, finaleValues = listOf(1000, 2000, 5000, 10000, 20000), finaleStep = 2, finaleSecured = 2000,
            jokersLeft = mapOf("lea" to QuizJokerCounts(0, 1, 0)))
        Screen(leaUi.copy(quiz = q), QuizAct())
    }
    @Test fun s18_finale_playing() = shot("18-finale-playing") {
        val q = match(QuizPhase.playing).copy(stage = QuizMatchStage.finale, finaleValues = listOf(1000, 2000, 5000, 10000, 20000), finaleStep = 2, finaleSecured = 2000)
        Screen(leaUi.copy(quiz = q), QuizAct())
    }
    @Test fun s19_parcours() = shot("19-parcours-board") {
        val q = QuizState("g3", QuizPhase.board, now - 2000, QuizFormat.parcours, players = listOf(lea), scores = mapOf("lea" to 30), currentPlayerIDs = listOf("lea"),
            levels = listOf(10, 20, 30, 40, 50), levelIndex = 2, themes = themes.take(2).map { it.copy(points = null) },
            ladder = listOf(QuizLevelResult(10, "Années 80", true), QuizLevelResult(20, "Ça danse", true), QuizLevelResult(30), QuizLevelResult(40), QuizLevelResult(50)),
            jokersLeft = mapOf("lea" to QuizJokerCounts()))
        Screen(leaUi.copy(quiz = q), QuizAct())
    }
    @Test fun s20_duel() = shot("20-duel-next") {
        val q = QuizState("g4", QuizPhase.duelNext, now - 2000, QuizFormat.duel, players = listOf(lea, hugo), scores = mapOf("lea" to 3, "hugo" to 2), currentPlayerIDs = listOf("hugo"), duelWords = 5, song = song)
        Screen(host.copy(quiz = q), QuizAct())
    }
    @Test fun s21_outcome() = shot("21-outcome-win", 2200) {
        Screen(leaUi.copy(quiz = match(QuizPhase.outcome, 2200.0).copy(chosenThemeID = "t3", guesses = mapOf("lea" to QuizGuess(listOf("garde", "la", "lumière", "du", "phare"), true)),
            verdicts = mapOf("lea" to List(5) { true }), expectedWords = listOf("garde", "la", "lumière", "du", "phare"), revealedCount = 5, roundPoints = mapOf("lea" to 30))), QuizAct())
    }
    @Test fun s22_gameover() = shot("22-game-over-show", 3500) {
        Screen(leaUi.copy(quiz = match(QuizPhase.gameOver, 3500.0).copy(scores = mapOf("hugo" to 30, "lea" to 80), winnerIDs = listOf("lea"), title = "Nouvelle tenante du titre")), QuizAct())
    }
    @Test fun s23_results() = shot("23-results", 3500) {
        val q = QuizState("g2", QuizPhase.gameOver, now - 20000, QuizFormat.ensemble, players = listOf(lea, hugo, ines, malik), scores = mapOf("lea" to 140, "hugo" to 90, "ines" to 170, "malik" to 40), winnerIDs = listOf("ines"))
        Screen(host.copy(quiz = q), QuizAct())
    }
}
