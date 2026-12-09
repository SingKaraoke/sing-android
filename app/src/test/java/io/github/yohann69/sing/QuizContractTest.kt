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
        assertEquals(QuizFormat.duel, q.format)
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
        assertEquals(true, q.challengeAvailable)
        assertEquals(q, json.decodeFromString<QuizState>(json.encodeToString(QuizState.serializer(), q)))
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
        assertEquals(s, json.decodeFromString<SingSettings>(json.encodeToString(SingSettings.serializer(), s)))
        val partial = json.decodeFromString<QuizSettings>("""{"strictness":"lenient","jokers":{"deuxMots":2}}""")
        assertEquals(QuizSettings(strictness = QuizStrictness.lenient, jokers = QuizJokerCounts(deuxMots = 2)), partial)
    }

    @Test fun statsAndTranscript() {
        val st = json.decodeFromString<QuizStats>(fixture("quiz_stats.json"))
        assertEquals(3, st.games)
        assertEquals("Amour", st.favouriteThemes.first().name)
        assertEquals(QuizFormat.parcours, st.recent.first().format)
        assertEquals(5.5, st.averageSecondsToLock)
        val m = ServerMessage.parse(fixture("quiz_transcript.json"))
        assertTrue(m is ServerMessage.Transcript)
        assertEquals(listOf("je", "t'aime"), (m as ServerMessage.Transcript).transcript.words)
    }

    @Test fun clientMessages() {
        val ana = QuizPlayer("a", "Ana", null, "#FFB547", listOf(1), "pad-1")
        assertEquals("""{"type":"setMode","data":{"mode":"quiz"}}""", ClientMessage.setMode(AppMode.quiz))
        assertEquals("""{"type":"quizStart","data":{"format":"parcours","players":[{"id":"a","name":"Ana","colorHex":"#FFB547","singerIDs":[1],"padID":"pad-1"}],"strictness":"lenient","answerSeconds":30.0,"finale":true}}""",
            ClientMessage.quizStart(QuizSetup(QuizFormat.parcours, listOf(ana), strictness = QuizStrictness.lenient, answerSeconds = 30.0, finale = true)))
        assertEquals("""{"type":"quizResume","data":{}}""", ClientMessage.quizResume())
        assertEquals("""{"type":"quizChooseTheme","data":{"themeID":"t1"}}""", ClientMessage.quizChooseTheme("t1"))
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
