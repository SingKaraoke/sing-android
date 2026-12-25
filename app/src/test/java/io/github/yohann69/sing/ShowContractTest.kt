package io.github.yohann69.sing

import io.github.yohann69.sing.protocol.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The show as sing-apple's ShowContractTests write it; the client messages must match the strings listed there. */
class ShowContractTest {
    private val json = SingProtocol.json
    private val live = json.decodeFromString<LiveState>(javaClass.classLoader!!.getResource("show_state.json")!!.readText())

    @Test fun liveStateWithShow() {
        assertEquals(AppMode.show, live.effectiveMode)
        assertEquals(false, live.showResumable)
        val s = live.show!!
        assertEquals(ShowKind.evening, s.kind)
        assertEquals(ShowPhase.singing, s.phase)
        assertEquals("p1", s.relay?.next?.playerIDs?.single())
        assertEquals(98, s.relay?.last?.points)
        assertEquals(listOf("p1"), s.battle?.silent)
        assertEquals(700, s.blind?.value)
        assertNull(s.blind?.correct)
        assertNull(s.blind?.song)
        assertEquals("t1", s.evening?.board?.single()?.id)
        assertTrue(s.evening!!.segments.last().finale)
        assertEquals(listOf("p0", "p1"), s.ranking.map { it.id })
        assertEquals(live, json.decodeFromString<LiveState>(json.encodeToString(LiveState.serializer(), live)))
    }

    /** A field missing here would be reset on the Mac each time a tablet changes a setting. */
    @Test fun everySettingOfTheMacIsKept() {
        val raw = json.parseToJsonElement(javaClass.classLoader!!.getResource("show_state.json")!!.readText())
        fun keys(e: kotlinx.serialization.json.JsonElement) = (e as kotlinx.serialization.json.JsonObject).keys
        val mac = keys((keysOf(raw, "settings", "show")))
        val here = keys(json.encodeToJsonElement(ShowSettings.serializer(), ShowSettings()))
        assertEquals(mac, here)
        assertEquals(ShowSettings(), live.settings.show)
    }

    private fun keysOf(e: kotlinx.serialization.json.JsonElement, vararg path: String) = path.fold(e) { x, k -> (x as kotlinx.serialization.json.JsonObject).getValue(k) }

    @Test fun clientMessages() {
        assertEquals("""{"type":"showStart","data":{"kind":"relay","players":[{"id":"p0","name":"P0","colorHex":"#FFB547"}],"teams":[],"elimination":true}}""",
            ClientMessage.showStart(ShowSetup(ShowKind.relay, listOf(ShowPlayer("p0", "P0", colorHex = "#FFB547")), elimination = true)))
        assertEquals("""{"type":"showJoin","data":{"singerID":3}}""", ClientMessage.showJoin(singerID = 3))
        assertEquals("""{"type":"showLeave","data":{"playerID":"p0"}}""", ClientMessage.showLeave("p0"))
        assertEquals("""{"type":"showTeam","data":{"playerID":"p0","teamID":"t2"}}""", ClientMessage.showTeam("p0", "t2"))
        assertEquals("""{"type":"showAnswer","data":{"choice":2,"playerID":"p0","index":4}}""", ClientMessage.showAnswer(2, "p0", 4))
        assertEquals("""{"type":"showBuzz","data":{"at":1000,"playerID":"p0","index":4}}""", ClientMessage.showBuzz(1000, "p0", 4))
        assertEquals("""{"type":"showJudge","data":{"right":true}}""", ClientMessage.showJudge(true))
        assertEquals("""{"type":"showSing","data":{"yes":false,"playerID":"p0"}}""", ClientMessage.showSing(false, "p0"))
        assertEquals("""{"type":"showControl","data":{"command":"next"}}""", ClientMessage.showControl(ShowCommand.next))
        assertEquals("""{"type":"showProgram","data":{"action":"replace","segmentID":"s2","kind":"relay"}}""", ClientMessage.showProgram("replace", "s2", kind = ShowSegmentKind.relay))
        assertEquals("""{"type":"enqueue","data":{"songID":1,"singerIDs":[1,2],"playNext":false,"liveBattle":true}}""", ClientMessage.enqueue(1, listOf(1, 2), false, liveBattle = true))
        val s = ServerMessage.parse("""{"type":"showScores","data":{"ranking":[{"id":"p0","name":"A","colorHex":"#FFB547","points":120,"place":1}],"teamRanking":[]}}""")
        assertEquals(120, (s as ServerMessage.Scores).scores.ranking.single().points)
    }
}
