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

/** Every screen of "Le Grand Show" on a tablet and a phone, from made-up states, into app/build/show-screens. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1363dp-h909dp-land-200dpi")
class ShowScreensShots {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, ms: Long = 3200, content: @Composable () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.setContent { SingTheme(Room.Games) { androidx.compose.foundation.layout.Box { ShowBackdrop(); content() } } }
        rule.mainClock.advanceTimeBy(ms)
        val b = rule.onRoot().captureToImage().asAndroidBitmap()
        File("build/show-screens").apply { mkdirs() }.let { File(it, "$name.png") }.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val now get() = System.currentTimeMillis().toDouble()
    private val people = listOf(listOf("Léa", "🎤", "#FF8A3D", "t1"), listOf("Hugo", "🎸", "#7BE07B", "t2"), listOf("Inès", "🦊", "#FFC145", "t1"), listOf("Malik", "🕺", "#B28DFF", "t2"), listOf("Zoé", "🌈", "#C6F06B", "t1"), listOf("Camille", "🐙", "#E8D44D", "t2"))
        .mapIndexed { i, p -> ShowPlayer("p$i", p[0], p[1], p[2], (i + 1).toLong(), "pad$i", null, p[3]) }
    private val teams = ShowTeam.presets.take(2)
    private val ranks = listOf(0 to 8420, 1 to 7910, 5 to 7400, 3 to 6950, 2 to 6300, 4 to 5100).mapIndexed { i, (p, n) -> ShowRank("p$p", people[p].name, people[p].colorHex, n, i + 1) }
    private val teamRanks = listOf(ShowRank("t2", "Les Cigales", "#7BE07B", 7420, 1), ShowRank("t1", "Les Lampions", "#FFB547", 6607, 2))
    private val singers = people.map { Singer(it.singerID!!, it.name, it.emoji, it.colorHex) } + Singer(7, "Papi Jean", "👑", "#FF5E3A")
    private val lyrics = Lyrics(LyricsKind.word, "manual", lines = listOf("Sur la jetée les lampes vacillent", "Le vent du large a pris nos voix", "On danse encore quand tout s'éteint", "Et la marée revient vers toi", "Garde la lumière du phare").mapIndexed { i, t ->
        LyricLine(i, 10.0 + i * 4, 13.4 + i * 4, segments = t.split(" ").mapIndexed { k, w -> LyricSegment(w, 10.0 + i * 4 + k * 0.5, 10.4 + i * 4 + k * 0.5) }) })
    private fun state(kind: ShowKind, seg: ShowSegmentKind, phase: ShowPhase, end: Double? = null, on: Boolean = true) = ShowState("g", kind, seg, phase, now - 5000, end?.let { now + it * 1000 },
        if (on) people else people.map { it.copy(teamID = null) }, if (on) teams else emptyList(), ranking = ranks, teamRanking = if (on) teamRanks else emptyList(), song = QuizSong(7, "Le Phare de minuit", "Les Lampions", 1986))
    private val ui = ShowUi(singers = singers, mySinger = 1, myPadID = "pad0", lyrics = lyrics, library = ShowLibrary(mapOf("layers" to 38, "riff" to 71, "intro" to 54, "helium" to 88, "missingWords" to 86), 92), micOn = true)
    private val act = ShowAct(position = { 19.6 })
    private val choices = listOf(ShowChoice(0, "Valse des néons", "Clara Sauvage"), ShowChoice(1, "Le Phare de minuit", "Les Lampions"), ShowChoice(2, "Tango d'avril", "Orchestre Pastis"), ShowChoice(3, "Citron électrique", "Nina Volt"))
    private val layers = ShowBlindState(2, 10, BlindKind.layers, layer = 1, layerPoints = listOf(1000, 700, 400, 200), value = 700, choices = choices, answered = listOf("p1"))
    private val relay = state(ShowKind.relay, ShowSegmentKind.relay, ShowPhase.singing).copy(relay = ShowRelayState(ShowTurn(3, listOf("p3"), 18000, 21400, "solo"), ShowTurn(4, listOf("p0"), 22000, 25400, "solo"), 7, 9, 640, 2, 3, last = ShowTurnResult(2, "p1", true, 91, 151)))
    private val evening = ShowEveningState(listOf(ShowSegment("s1", ShowSegmentKind.blind, done = true), ShowSegment("s2", ShowSegmentKind.relay, done = true), ShowSegment("s3", ShowSegmentKind.solo, "t2"), ShowSegment("s4", ShowSegmentKind.ensemble), ShowSegment("s5", ShowSegmentKind.solo, "t1"), ShowSegment("s6", ShowSegmentKind.battle, finale = true)),
        2, listOf(ShowRank("t2", "Les Cigales", "#7BE07B", 20, 1), ShowRank("t1", "Les Lampions", "#FFB547", 16, 2)), mapOf("t2" to 10, "t1" to 6),
        listOf(ShowTrophy("singer", "Hugo", "#7BE07B", 87), ShowTrophy("chain", "", "#FFC145", 9), ShowTrophy("fastest", "Inès", "#FF8A3D", 1240)))

    @Test fun a01_home() = shot("01-home") { ShowScreens(ui.copy(resumable = true), act) }
    @Test fun a02_setup_evening() = shot("02-setup-evening") { ShowScreens(ui, act, ShowKind.evening) }
    @Test fun a03_setup_blind() = shot("03-setup-blind") { ShowScreens(ui, act, ShowKind.blind) }
    @Test fun a04_lobby() = shot("04-lobby") { ShowScreens(ui.copy(show = state(ShowKind.evening, ShowSegmentKind.blind, ShowPhase.lobby, 14.0).copy(micless = listOf("p4"))), act) }
    @Test fun a05_title() = shot("05-title") { ShowScreens(ui.copy(show = state(ShowKind.evening, ShowSegmentKind.relay, ShowPhase.title, 4.0)), act) }
    @Test fun a06_relay() = shot("06-relay") { ShowScreens(ui.copy(show = relay, myPadID = "pad5"), act) }
    @Test fun a07_takeover() = shot("07-relay-takeover") { RelayTakeover(ui.copy(show = relay), act) }
    @Test fun a08_battle() = shot("08-battle") { ShowScreens(ui.copy(show = state(ShowKind.battle, ShowSegmentKind.battle, ShowPhase.singing)), act) }
    @Test fun a09_layers() = shot("09-layers") { ShowScreens(ui.copy(show = state(ShowKind.blind, ShowSegmentKind.blind, ShowPhase.question, 14.0).copy(blind = layers)), act) }
    @Test fun a10_words() = shot("10-missing-words") { ShowScreens(ui.copy(show = state(ShowKind.blind, ShowSegmentKind.blind, ShowPhase.question, 14.0).copy(blind = layers.copy(kind = BlindKind.missingWords, layer = null, line = "Garde la ___ ___ jusqu'au matin", lineSong = "Le Phare de minuit · Les Lampions", choices = listOf("lumière du", "chanson des", "marée sans", "couleur au").mapIndexed { i, t -> ShowChoice(i, t) }))), act) }
    @Test fun a11_buzzer() = shot("11-buzzer") { ShowScreens(ui.copy(show = state(ShowKind.blind, ShowSegmentKind.blind, ShowPhase.question, 14.0).copy(blind = layers.copy(kind = BlindKind.helium, layer = null, mode = BlindAnswerMode.buzzer, choices = null))), act) }
    @Test fun a12_buzzed() = shot("12-buzzed-aloud") { ShowScreens(ui.copy(show = state(ShowKind.blind, ShowSegmentKind.blind, ShowPhase.buzzed, 6.0).copy(blind = layers.copy(kind = BlindKind.helium, layer = null, mode = BlindAnswerMode.buzzer, aloud = true, buzzed = "p1", choices = null))), act) }
    @Test fun a13_reveal() = shot("13-reveal") { ShowScreens(ui.copy(show = state(ShowKind.blind, ShowSegmentKind.blind, ShowPhase.reveal).copy(blind = layers.copy(correct = 1, answer = "Le Phare de minuit", song = QuizSong(7, "Le Phare de minuit", "Les Lampions"), gained = mapOf("p0" to 1100)))), act) }
    @Test fun a14_offer() = shot("14-sing-offer") { ShowScreens(ui.copy(show = state(ShowKind.blind, ShowSegmentKind.blind, ShowPhase.singOffer, 6.0).copy(blind = layers.copy(singer = "p0"))), act) }
    @Test fun a15_scoreboard() = shot("15-scoreboard") { ShowScreens(ui.copy(show = state(ShowKind.evening, ShowSegmentKind.solo, ShowPhase.scoreboard, 9.0).copy(evening = evening)), act) }
    @Test fun a16_podium() = shot("16-podium") { ShowScreens(ui.copy(show = state(ShowKind.battle, ShowSegmentKind.battle, ShowPhase.gameOver, on = false)), act) }
    @Test fun a17_ceremony() = shot("17-ceremony") { ShowScreens(ui.copy(show = state(ShowKind.evening, ShowSegmentKind.battle, ShowPhase.ceremony).copy(evening = evening)), act) }

    @Config(qualifiers = "w411dp-h891dp-port-280dpi") @Test fun p1_home() = shot("phone-1-home") { ShowScreens(ui, act) }
    @Config(qualifiers = "w411dp-h891dp-port-280dpi") @Test fun p2_layers() = shot("phone-2-layers") { ShowScreens(ui.copy(show = state(ShowKind.blind, ShowSegmentKind.blind, ShowPhase.question, 14.0).copy(blind = layers)), act) }
    @Config(qualifiers = "w411dp-h891dp-port-280dpi") @Test fun p3_relay() = shot("phone-3-relay") { ShowScreens(ui.copy(show = relay, myPadID = "pad5"), act) }
    @Config(qualifiers = "w411dp-h891dp-port-280dpi") @Test fun p4_scoreboard() = shot("phone-4-scoreboard") { ShowScreens(ui.copy(show = state(ShowKind.evening, ShowSegmentKind.solo, ShowPhase.scoreboard, 9.0).copy(evening = evening)), act) }
    @Config(qualifiers = "w411dp-h891dp-port-280dpi") @Test fun p5_podium() = shot("phone-5-podium") { ShowScreens(ui.copy(show = state(ShowKind.battle, ShowSegmentKind.battle, ShowPhase.gameOver, on = false)), act) }
    @Config(qualifiers = "w411dp-h891dp-port-280dpi") @Test fun p6_battle() = shot("phone-6-battle") { ShowScreens(ui.copy(show = state(ShowKind.battle, ShowSegmentKind.battle, ShowPhase.singing)), act) }
}
