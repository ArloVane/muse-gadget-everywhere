package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.data.GlanceContent
import ai.muse.gadgeteverywhere.asta.data.GlanceFile
import ai.muse.gadgeteverywhere.asta.data.GlanceSelector
import ai.muse.gadgeteverywhere.asta.data.Urgency
import ai.muse.gadgeteverywhere.asta.theme.IconNames
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GlanceFileTest {
    private val specExample =
        """{"version":1,"text":"Shift baito 18:00","meta":"dalam 2 j 15 m","icon":"schedule","urgency":"U1","progress":0.4}"""

    private fun content(
        text: String = "Dari berkas",
        expiresAt: Instant? = null,
    ) = GlanceContent(text, null, "schedule", Urgency.U0, null, expiresAt)

    @Test
    fun valid_full_example() {
        val c = GlanceFile.parse(specExample)
        assertNotNull(c)
        c!!
        assertEquals("Shift baito 18:00", c.text)
        assertEquals("dalam 2 j 15 m", c.meta)
        assertEquals("schedule", c.icon)
        assertEquals(Urgency.U1, c.urgency)
        assertEquals(0.4f, c.progress!!, 1e-6f)
        assertNull(c.expiresAt)
    }

    @Test
    fun valid_with_expires_at_and_success_urgency() {
        val c = GlanceFile.parse(
            """{"version":1,"text":"Selesai","urgency":"success","expires_at":"2026-12-05T07:00:00+09:00"}""",
        )!!
        assertEquals(Urgency.SUCCESS, c.urgency)
        assertEquals(Instant.parse("2026-12-04T22:00:00Z"), c.expiresAt)
        assertNull(c.meta)
        assertNull(c.progress)
        assertEquals("schedule", c.icon)
    }

    @Test
    fun urgency_defaults_to_u0() {
        assertEquals(Urgency.U0, GlanceFile.parse("""{"version":1,"text":"a"}""")!!.urgency)
    }

    @Test
    fun broken_json_null() {
        assertNull(GlanceFile.parse("""{"version":1,"text":"Shift"""))
        assertNull(GlanceFile.parse(""))
        assertNull(GlanceFile.parse("bukan json"))
    }

    @Test
    fun wrong_version_null() {
        assertNull(GlanceFile.parse("""{"version":2,"text":"a"}"""))
        assertNull(GlanceFile.parse("""{"text":"a"}"""))
    }

    @Test
    fun empty_text_null() {
        assertNull(GlanceFile.parse("""{"version":1,"text":""}"""))
        assertNull(GlanceFile.parse("""{"version":1}"""))
    }

    @Test
    fun oversize_null() {
        val base = """{"version":1,"text":"x"}"""
        val over = base + " ".repeat(4097 - base.length)
        assertEquals(4097, over.toByteArray(Charsets.UTF_8).size)
        assertNull(GlanceFile.parse(over))
        val exact = base + " ".repeat(4096 - base.length)
        assertNotNull(GlanceFile.parse(exact))
    }

    @Test
    fun text_81_chars_null() {
        assertNull(GlanceFile.parse("""{"version":1,"text":"${"a".repeat(81)}"}"""))
        assertNotNull(GlanceFile.parse("""{"version":1,"text":"${"a".repeat(80)}"}"""))
    }

    @Test
    fun text_length_counts_code_points() {
        val emoji = "😀"
        assertNotNull(GlanceFile.parse("""{"version":1,"text":"${emoji.repeat(80)}"}"""))
        assertNull(GlanceFile.parse("""{"version":1,"text":"${emoji.repeat(81)}"}"""))
    }

    @Test
    fun progress_out_of_range_null() {
        assertNull(GlanceFile.parse("""{"version":1,"text":"a","progress":1.5}"""))
        assertNull(GlanceFile.parse("""{"version":1,"text":"a","progress":-0.1}"""))
        assertEquals(1.0f, GlanceFile.parse("""{"version":1,"text":"a","progress":1}""")!!.progress!!, 0f)
        assertEquals(0.0f, GlanceFile.parse("""{"version":1,"text":"a","progress":0}""")!!.progress!!, 0f)
    }

    @Test
    fun unknown_icon_falls_back() {
        assertEquals("schedule", GlanceFile.parse("""{"version":1,"text":"a","icon":"rocket"}""")!!.icon)
        assertEquals("bolt", GlanceFile.parse("""{"version":1,"text":"a","icon":"bolt"}""")!!.icon)
    }

    @Test
    fun icon_list_has_39_names() {
        assertEquals(39, IconNames.N5.size)
    }

    @Test
    fun selector_priority_file_beats_manual() {
        val now = Instant.parse("2026-12-04T10:00:00Z")
        val picked = GlanceSelector.select(content("Dari berkas"), "Belajar Jepang", now)
        assertEquals("Dari berkas", picked!!.text)
    }

    @Test
    fun selector_priority_manual_as_fallback() {
        val now = Instant.parse("2026-12-04T10:00:00Z")
        val picked = GlanceSelector.select(null, "Belajar Jepang", now)!!
        assertEquals("Belajar Jepang", picked.text)
        assertEquals(Urgency.U0, picked.urgency)
        assertEquals("schedule", picked.icon)
        assertNull(picked.meta)
        assertNull(picked.progress)
    }

    @Test
    fun selector_priority_nothing() {
        val now = Instant.parse("2026-12-04T10:00:00Z")
        assertNull(GlanceSelector.select(null, "", now))
        assertNull(GlanceSelector.select(null, "   ", now))
    }

    @Test
    fun expired_file_ignored() {
        val now = Instant.parse("2026-12-04T10:00:00Z")
        val expired = content(expiresAt = now.minusSeconds(1))
        assertEquals("Manual", GlanceSelector.select(expired, "Manual", now)!!.text)
        assertNull(GlanceSelector.select(expired, "", now))
        // exactly at expiry counts as expired
        assertNull(GlanceSelector.select(content(expiresAt = now), "", now))
        // not yet expired
        assertEquals(
            "Dari berkas",
            GlanceSelector.select(content(expiresAt = now.plusSeconds(1)), "Manual", now)!!.text,
        )
    }
}
