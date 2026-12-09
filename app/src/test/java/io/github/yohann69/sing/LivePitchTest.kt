package io.github.yohann69.sing

import io.github.yohann69.sing.protocol.MicSource
import io.github.yohann69.sing.protocol.ServerMessage
import io.github.yohann69.sing.protocol.SingProtocol
import io.github.yohann69.sing.protocol.SystemSettings
import kotlinx.serialization.json.JsonNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePitchTest {
    private val json = SingProtocol.json

    @Test fun parsesEachSingersLine() {
        val text = """{"type":"livePitch","data":{"points":[[1.2,60.5,1]],"score":72,"voices":[{"id":"phone-ab","name":"Ana","emoji":"🎤","colorHex":"#3DDBB0","points":[[1.2,61,0]],"score":55}]}}"""
        val m = ServerMessage.parse(text) as ServerMessage.LivePitch
        assertEquals(72, m.score)
        assertEquals("#3DDBB0", m.voices.single().colorHex)
        assertEquals(55, m.voices.single().score)
    }

    @Test fun micSourceCarriesItsColour() {
        val s = json.decodeFromString<MicSource>("""{"id":"phone-ab","name":"Ana","kind":"phone","gain":1,"muted":false,"colorHex":"#FFAA00"}""")
        assertEquals("#FFAA00", s.colorHex)
    }

    @Test fun maintenanceOffGoesBackAsNull() {
        val off = json.decodeFromString<SystemSettings>("""{"maintenanceHour":null}""")
        assertEquals(JsonNull, off.maintenanceHour)
        assertTrue(json.encodeToString(SystemSettings.serializer(), off).contains("\"maintenanceHour\":null"))
        val missing = json.decodeFromString<SystemSettings>("{}")
        assertTrue(json.encodeToString(SystemSettings.serializer(), missing).contains("\"maintenanceHour\":4"))
    }
}
