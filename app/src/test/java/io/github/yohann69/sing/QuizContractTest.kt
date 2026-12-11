package io.github.yohann69.sing

import io.github.yohann69.sing.protocol.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Quiz payloads written by sing-apple's QuizContractTests; the client messages must match the strings listed there. */
class QuizContractTest {
    private fun fixture(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()
    private val json = SingProtocol.json

    @Test fun liveStateWithQuiz() {
        val s = json.decodeFromString<LiveState>(fixture("quiz_state.json"))
        assertEquals(AppMode.quiz, s.effectiveMode)
        val q = s.quiz!!
        assertEquals(QuizPhase.reveal, q.phase)
        assertEquals(QuizFormat.match, q.format)
        assertEquals(QuizMatchStage.common, q.stage)
        assertEquals("a", q.holderID)
        assertEquals(listOf("b"), q.isolatedIDs)
        assertTrue(q.isIsolated("b"))
        assertEquals(listOf(5, 6, 4), q.segmentWords)
        assertEquals(true, q.bellRang)
        assertEquals(2000, q.finaleSecured)
        assertEquals(null, q.finaleStake)
        assertEquals(5000, q.copy(stage = QuizMatchStage.finale).finaleStake)
        assertEquals(30, q.themes.first().points)
        assertEquals(5000, q.champion?.cagnotte)
        assertEquals("Autre", q.songChoices?.first()?.title)
        assertEquals(listOf("a", "b"), q.matchPlayers.map { it.id })
        assertEquals("pad-1", q.player("a")?.padID)
        assertEquals("usb-1", q.player("b")?.micSourceID)
        assertEquals(listOf(true, true, false), q.verdicts?.get("a"))
        assertEquals(99, q.jokersLeft["a"]?.reecoute)
        assertEquals("word", q.blank?.hints?.first()?.kind)
        assertEquals(61_000L, q.clock?.positionMs)
        assertEquals(1_800_000_000_000.0, q.clock!!.at, 0.5)
        assertEquals(4.5, q.guesses["a"]?.secondsToLock)
        assertEquals("Légende", q.title)
        assertEquals(2, q.champion?.streak)
        assertEquals("fr-FR", q.recognition?.locale)
        assertEquals(1, q.lines?.size)
        assertEquals(q, json.decodeFromString<QuizState>(json.encodeToString(QuizState.serializer(), q)))
    }

    /** The last missing word used to vanish with the result: every revealed slot, the last included, keeps its verdict. */
    @Test fun lastRevealedWordKeepsItsVerdict() {
        val base = json.decodeFromString<LiveState>(fixture("quiz_state.json")).quiz!!
        val q = base.copy(revealedCount = 3, phase = QuizPhase.outcome)
        assertTrue(io.github.yohann69.sing.ui.slotFlipped(q, "a", 2))
        assertTrue(!io.github.yohann69.sing.ui.slotFlipped(base.copy(revealedCount = 2), "a", 2))
        assertTrue(!io.github.yohann69.sing.ui.slotFlipped(q.copy(verdicts = null), "a", 0))
    }

    @Test fun olderMacsStayInKaraoke() {
        val s = json.decodeFromString<LiveState>(fixture("state.json"))
        assertNull(s.quizResumable)
        assertEquals(AppMode.karaoke, s.effectiveMode)
        assertEquals(QuizSettings(), s.settings.quiz)
        val undecided = json.decodeFromString<LiveState>("""{"quizResumable":false}""")
        assertNull(undecided.effectiveMode)
    }

    @Test fun settingsRoundTrip() {
        val s = json.decodeFromString<SingSettings>(fixture("quiz_settings.json"))
        assertEquals(QuizStrictness.strict, s.quiz.strictness)
        assertEquals(listOf(10, 20, 30), s.quiz.levels)
        assertEquals(false, s.system.askModeAtLaunch)
        assertEquals("quiz", s.system.lastMode)
        assertEquals(2, s.quiz.replaysPerSong)
        assertEquals(true, s.quiz.doubleOrNothing)
        assertEquals(s, json.decodeFromString<SingSettings>(json.encodeToString(SingSettings.serializer(), s)))
        val partial = json.decodeFromString<QuizSettings>("""{"strictness":"lenient","jokers":{"deuxMots":2}}""")
        assertEquals(QuizSettings(strictness = QuizStrictness.lenient, jokers = QuizJokerCounts(deuxMots = 2)), partial)
    }

    @Test fun statsAndTranscript() {
        val st = json.decodeFromString<QuizStats>(fixture("quiz_stats.json"))
        assertEquals(3, st.games)
        assertEquals("Amour", st.favouriteThemes.first().name)
        assertEquals(QuizFormat.match, st.recent.first().format)
        // A Mac before 0.5.10 may still send the old formats.
        assertEquals(QuizFormat.parcours, json.decodeFromString<QuizFormat>("\"parcours\""))
        assertEquals(5.5, st.averageSecondsToLock)
        val m = ServerMessage.parse(fixture("quiz_transcript.json"))
        assertTrue(m is ServerMessage.Transcript)
        assertEquals(listOf("je", "t'aime"), (m as ServerMessage.Transcript).transcript.words)
    }

    @Test fun clientMessages() {
        val ana = QuizPlayer("a", "Ana", null, "#FFB547", listOf(1), "pad-1")
        val bob = QuizPlayer("b", "Bob", null, "#7BE07B", listOf(2))
        assertEquals("""{"type":"setMode","data":{"mode":"quiz"}}""", ClientMessage.setMode(AppMode.quiz))
        assertEquals("""{"type":"quizStart","data":{"format":"match","players":[{"id":"a","name":"Ana","colorHex":"#FFB547","singerIDs":[1],"padID":"pad-1"},{"id":"b","name":"Bob","colorHex":"#7BE07B","singerIDs":[2]}],"strictness":"lenient","answerSeconds":30.0,"finale":true}}""",
            ClientMessage.quizStart(QuizSetup(QuizFormat.match, listOf(ana, bob), strictness = QuizStrictness.lenient, answerSeconds = 30.0, finale = true)))
        assertEquals("""{"type":"quizResume","data":{}}""", ClientMessage.quizResume())
        assertEquals("""{"type":"quizChooseTheme","data":{"themeID":"t1"}}""", ClientMessage.quizChooseTheme("t1"))
        assertEquals("""{"type":"quizChooseTheme","data":{"themeID":"song-42"}}""", ClientMessage.quizChooseSong(42))
        assertEquals("""{"type":"quizGuess","data":{"words":["je","t'aime"],"playerID":"a"}}""", ClientMessage.quizGuess(listOf("je", "t'aime"), "a"))
        assertEquals("""{"type":"quizEditWord","data":{"index":1,"text":"fort","playerID":"a"}}""", ClientMessage.quizEditWord(1, "fort", "a"))
        assertEquals("""{"type":"quizResing","data":{"playerID":"a"}}""", ClientMessage.quizResing("a"))
        assertEquals("""{"type":"quizLock","data":{}}""", ClientMessage.quizLock())
        assertEquals("""{"type":"quizJoker","data":{"kind":"initiales","playerID":"a"}}""", ClientMessage.quizJoker(QuizJokerKind.initiales, "a"))
        assertEquals("""{"type":"quizFinale","data":{"play":true}}""", ClientMessage.quizFinale(true))
        assertEquals("""{"type":"quizOverride","data":{"playerID":"a","index":2,"correct":true}}""", ClientMessage.quizOverride("a", 2, true))
        assertEquals("""{"type":"quizControl","data":{"command":"pause"}}""", ClientMessage.quizControl(QuizCommand.pause))
        assertEquals("""{"type":"quizClaim","data":{"playerID":"b"}}""", ClientMessage.quizClaim("b"))
    }
}
