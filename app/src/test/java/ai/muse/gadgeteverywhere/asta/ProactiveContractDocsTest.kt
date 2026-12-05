package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.proactive.BriefingFile
import ai.muse.gadgeteverywhere.asta.proactive.RemindersFile
import ai.muse.gadgeteverywhere.asta.proactive.WinddownFile
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Task 4.12: the example files in docs/proactive/ must always pass the app's parsers. */
class ProactiveContractDocsTest {
    /** Gradle runs unit tests from the module dir (app/); fall back to the repo root. */
    private fun doc(name: String): String {
        val f = listOf(File("../docs/proactive", name), File("docs/proactive", name)).firstOrNull { it.isFile }
        assertNotNull("docs/proactive/$name not found from ${File(".").absolutePath}", f)
        return f!!.readText(Charsets.UTF_8)
    }

    @Test
    fun briefing_example_is_valid() {
        val b = BriefingFile.parse(doc("briefing.json"))
        assertNotNull(b)
        assertEquals(4, b!!.lines.size)
        assertNotNull(b.speech)
    }

    @Test
    fun winddown_example_is_valid() {
        val w = WinddownFile.parse(doc("winddown.json"))
        assertNotNull(w)
        assertNotNull(w!!.bedtime)
    }

    @Test
    fun reminders_example_is_valid_with_every_item() {
        val r = RemindersFile.parse(doc("reminders.json"))
        assertNotNull(r)
        assertEquals(2, r!!.items.size)
        assertTrue(r.items.any { it.remindDaysBefore == listOf(3, 0) })
    }
}
