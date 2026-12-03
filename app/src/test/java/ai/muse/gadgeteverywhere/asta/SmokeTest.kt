package ai.muse.gadgeteverywhere.asta

import java.time.Instant
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class SmokeTest {
    @Test
    fun json_and_java_time_work_on_jvm() {
        assertEquals(0, JSONObject("{}").length())
        val instant = Instant.parse("2026-12-04T00:00:00Z")
        assertEquals(1796342400L, instant.epochSecond)
    }
}
