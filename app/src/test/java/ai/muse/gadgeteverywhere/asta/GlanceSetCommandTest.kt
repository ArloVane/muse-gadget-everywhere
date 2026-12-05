package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.commands.GlanceSetCommand
import ai.muse.gadgeteverywhere.asta.data.AtomicJsonFile
import ai.muse.gadgeteverywhere.asta.data.GlanceFile
import ai.muse.gadgeteverywhere.asta.data.GlanceSelector
import ai.muse.gadgeteverywhere.asta.data.Urgency
import java.io.File
import java.time.Instant
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Tasks 3.1 (glance.set limits 80/60/ttl) and 3.2 (`private` + guest mode). */
class GlanceSetCommandTest {
    @get:Rule val tmp = TemporaryFolder()

    private val now = Instant.parse("2026-12-05T09:00:00Z").toEpochMilli()

    private fun file() = AtomicJsonFile(File(tmp.root, "asta/glance.json"), GlanceFile.MAX_BYTES)

    private fun rejects(params: JSONObject, message: String? = null) {
        try {
            GlanceSetCommand.build(params, now)
            fail("expected rejection of $params")
        } catch (e: IllegalArgumentException) {
            if (message != null) assertEquals(message, e.message)
        }
    }

    @Test
    fun spec_example_writes_v1_contract_readable_by_parser() {
        val f = file()
        GlanceSetCommand.run(JSONObject().put("text", "Shift baito 18:00").put("urgency", "U1").put("ttl_s", 3600), f, now)
        val raw = f.file.readText()
        val obj = JSONObject(raw)
        assertEquals(1, obj.getInt("version"))
        assertEquals("U1", obj.getString("urgency"))
        assertEquals(Instant.ofEpochMilli(now + 3_600_000L).toString(), obj.getString("expires_at"))
        val parsed = GlanceFile.parse(raw)!!
        assertEquals("Shift baito 18:00", parsed.text)
        assertEquals(Urgency.U1, parsed.urgency)
        assertEquals(Instant.ofEpochMilli(now + 3_600_000L), parsed.expiresAt)
        assertFalse(parsed.isPrivate)
    }

    @Test
    fun text_limit_80_code_points() {
        GlanceSetCommand.build(JSONObject().put("text", "a".repeat(80)), now)
        GlanceSetCommand.build(JSONObject().put("text", "😀".repeat(80)), now) // 80 code points, 160 chars
        rejects(JSONObject().put("text", "a".repeat(81)), "text must be 1..80 characters")
        rejects(JSONObject().put("text", ""))
        rejects(JSONObject().put("text", "   "))
        rejects(JSONObject(), "missing: text")
    }

    @Test
    fun too_long_text_leaves_file_unchanged() {
        val f = file()
        GlanceSetCommand.run(JSONObject().put("text", "lama"), f, now)
        val before = f.file.readText()
        try {
            GlanceSetCommand.run(JSONObject().put("text", "x".repeat(81)), f, now)
            fail()
        } catch (_: IllegalArgumentException) {}
        assertEquals(before, f.file.readText())
    }

    @Test
    fun meta_limit_60() {
        GlanceSetCommand.build(JSONObject().put("text", "t").put("meta", "m".repeat(60)), now)
        rejects(JSONObject().put("text", "t").put("meta", "m".repeat(61)))
    }

    @Test
    fun ttl_bounds_1_to_86400() {
        GlanceSetCommand.build(JSONObject().put("text", "t").put("ttl_s", 1), now)
        GlanceSetCommand.build(JSONObject().put("text", "t").put("ttl_s", 86_400), now)
        rejects(JSONObject().put("text", "t").put("ttl_s", 0), "ttl_s must be 1..86400")
        rejects(JSONObject().put("text", "t").put("ttl_s", 86_401), "ttl_s must be 1..86400")
        rejects(JSONObject().put("text", "t").put("ttl_s", 1.5), "ttl_s must be integer")
    }

    @Test
    fun no_ttl_means_no_expiry() {
        assertFalse(GlanceSetCommand.build(JSONObject().put("text", "t"), now).has("expires_at"))
    }

    @Test
    fun icon_urgency_progress_validated() {
        val ok = GlanceSetCommand.build(
            JSONObject().put("text", "t").put("icon", "alarm").put("urgency", "success").put("progress", 0.5), now,
        )
        assertEquals("alarm", ok.getString("icon"))
        assertEquals("success", ok.getString("urgency"))
        assertEquals(Urgency.SUCCESS, GlanceFile.parse(ok.toString())!!.urgency)
        rejects(JSONObject().put("text", "t").put("icon", "rocket"), "unknown icon")
        rejects(JSONObject().put("text", "t").put("urgency", "U3"))
        rejects(JSONObject().put("text", "t").put("progress", 1.01), "progress must be 0..1")
        rejects(JSONObject().put("text", "t").put("progress", -0.1), "progress must be 0..1")
    }

    @Test
    fun unknown_parameter_rejected() {
        rejects(JSONObject().put("text", "t").put("speak", true), "unknown parameters")
    }

    @Test
    fun private_defaults_false_and_round_trips() {
        assertFalse(GlanceSetCommand.build(JSONObject().put("text", "t"), now).getBoolean("private"))
        val priv = GlanceSetCommand.build(JSONObject().put("text", "Tagihan sewa ¥62.000").put("private", true), now)
        assertTrue(GlanceFile.parse(priv.toString())!!.isPrivate)
        rejects(JSONObject().put("text", "t").put("private", "yes"), "private must be boolean")
    }

    // ---- 3.2: GlanceFile `private` + GlanceSelector guest mode

    @Test
    fun parser_reads_private_only_when_true() {
        assertTrue(GlanceFile.parse("""{"version":1,"text":"x","private":true}""")!!.isPrivate)
        assertFalse(GlanceFile.parse("""{"version":1,"text":"x","private":false}""")!!.isPrivate)
        assertFalse(GlanceFile.parse("""{"version":1,"text":"x"}""")!!.isPrivate)
        assertFalse(GlanceFile.parse("""{"version":1,"text":"x","private":"true"}""")!!.isPrivate)
    }

    @Test
    fun guest_mode_hides_private_glance_and_falls_back_to_manual_text() {
        val t = Instant.ofEpochMilli(now)
        val priv = GlanceFile.parse("""{"version":1,"text":"Tagihan sewa ¥62.000","private":true}""")!!
        assertNull(GlanceSelector.select(priv, "", t, guest = true))
        assertEquals("Belajar Jepang", GlanceSelector.select(priv, "Belajar Jepang", t, guest = true)!!.text)
        assertEquals(priv, GlanceSelector.select(priv, "Belajar Jepang", t, guest = false))
    }

    @Test
    fun guest_mode_keeps_public_glance_and_v1_overload_ignores_guest() {
        val t = Instant.ofEpochMilli(now)
        val pub = GlanceFile.parse("""{"version":1,"text":"Shift baito"}""")!!
        assertEquals(pub, GlanceSelector.select(pub, "", t, guest = true))
        val priv = GlanceFile.parse("""{"version":1,"text":"Rahasia","private":true}""")!!
        assertNotNull(GlanceSelector.select(priv, "", t)) // v1 call path = not guest
    }
}
