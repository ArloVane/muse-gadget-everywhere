package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.data.FileStat
import ai.muse.gadgeteverywhere.asta.data.FileSource
import ai.muse.gadgeteverywhere.asta.data.WorkspaceWatcher
import ai.muse.gadgeteverywhere.asta.proactive.BriefingFile
import ai.muse.gadgeteverywhere.asta.proactive.ProactiveFiles
import ai.muse.gadgeteverywhere.asta.proactive.ReminderKind
import ai.muse.gadgeteverywhere.asta.proactive.Reminders
import ai.muse.gadgeteverywhere.asta.proactive.RemindersFile
import ai.muse.gadgeteverywhere.asta.proactive.WinddownFile
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Task 4.1: pure parsers for briefing.json / winddown.json / reminders.json. */
class ProactiveInputsTest {

    private fun briefing(mutate: JSONObject.() -> Unit = {}): String = JSONObject()
        .put("version", 1).put("id", "2026-12-05")
        .put("updated_at", "2026-12-05T05:00:00+09:00").put("expires_at", "2026-12-05T12:00:00+09:00")
        .put("title", "Selamat pagi")
        .put("lines", JSONArray().put(JSONObject().put("text", "Cerah, 12°").put("icon", "cloud"))
            .put(JSONObject().put("text", "Kuliah 09.00")))
        .put("speech", "Selamat pagi. Hari ini cerah.")
        .apply(mutate).toString()

    // ------------------------------------------------------------------ briefing

    @Test
    fun briefing_valid_parses_all_fields() {
        val b = BriefingFile.parse(briefing())!!
        assertEquals("2026-12-05", b.id)
        assertEquals(Instant.parse("2026-12-04T20:00:00Z"), b.updatedAt)
        assertEquals(2, b.lines.size)
        assertEquals("cloud", b.lines[0].icon)
        assertNull(b.lines[1].icon)
        assertEquals("Selamat pagi. Hari ini cerah.", b.speech)
        assertFalse(b.isPrivate)
    }

    @Test
    fun briefing_invalid_files_are_rejected() {
        assertNull(BriefingFile.parse("{not json"))
        assertNull(BriefingFile.parse(briefing { put("version", 2) }))
        assertNull(BriefingFile.parse(briefing { remove("id") }))
        assertNull(BriefingFile.parse(briefing { put("id", "x".repeat(41)) }))
        assertNull(BriefingFile.parse(briefing { remove("expires_at") }))
        assertNull(BriefingFile.parse(briefing { put("updated_at", "2026-12-05T05:00:00") })) // no offset
        assertNull(BriefingFile.parse(briefing { put("lines", JSONArray()) }))
        assertNull(BriefingFile.parse(briefing {
            val arr = JSONArray(); repeat(6) { arr.put(JSONObject().put("text", "l$it")) }; put("lines", arr)
        }))
        assertNull(BriefingFile.parse(briefing { put("lines", JSONArray().put(JSONObject().put("text", "x".repeat(81)))) }))
        assertNull(BriefingFile.parse(briefing { put("title", "x".repeat(41)) }))
        assertNull(BriefingFile.parse(briefing { put("speech", "x".repeat(401)) }))
    }

    @Test
    fun briefing_oversize_is_rejected() {
        val big = briefing { put("pad", "x".repeat(ProactiveFiles.MAX_BYTES)) }
        assertNull(BriefingFile.parse(big))
    }

    @Test
    fun briefing_defaults_unknown_icon_and_private() {
        val b = BriefingFile.parse(briefing {
            remove("title"); remove("speech")
            put("lines", JSONArray().put(JSONObject().put("text", "a").put("icon", "no_such_icon")))
            put("private", "true") // only a JSON true counts
        })!!
        assertEquals(BriefingFile.DEFAULT_TITLE, b.title)
        assertNull(b.speech)
        assertNull(b.lines[0].icon)
        assertFalse(b.isPrivate)
        assertTrue(BriefingFile.parse(briefing { put("private", true) })!!.isPrivate)
    }

    @Test
    fun briefing_live_window_expiry_and_18h_age() {
        val b = BriefingFile.parse(briefing { put("expires_at", "2026-12-06T12:00:00+09:00") })!!
        val upd = b.updatedAt
        assertTrue(BriefingFile.isLive(b, upd.plusSeconds(18 * 3600)))
        assertFalse(BriefingFile.isLive(b, upd.plusSeconds(18 * 3600 + 1)))
        assertFalse("20 h old = stale", BriefingFile.isLive(b, upd.plusSeconds(20 * 3600)))
        val exp = BriefingFile.parse(briefing())!!
        assertFalse(BriefingFile.isLive(exp, exp.expiresAt))
        assertTrue(BriefingFile.isLive(exp, exp.expiresAt.minusSeconds(1)))
    }

    // ------------------------------------------------------------------ winddown

    private fun winddown(mutate: JSONObject.() -> Unit = {}): String = JSONObject()
        .put("version", 1).put("id", "tidur-2026-12-05")
        .put("updated_at", "2026-12-05T20:00:00+09:00").put("expires_at", "2026-12-06T03:00:00+09:00")
        .put("bedtime", "2026-12-06T00:30:00+09:00").put("lead_min", 45).put("message", "Besok kuliah jam 9.")
        .apply(mutate).toString()

    @Test
    fun winddown_valid_and_optional_fields() {
        val w = WinddownFile.parse(winddown())!!
        assertEquals(Instant.parse("2026-12-05T15:30:00Z"), w.bedtime)
        assertEquals(45, w.leadMin)
        assertEquals("Besok kuliah jam 9.", w.message)
        val bare = WinddownFile.parse(winddown { remove("bedtime"); remove("lead_min"); remove("message") })!!
        assertNull(bare.bedtime)
        assertNull(bare.leadMin)
        assertNull(bare.message)
    }

    @Test
    fun winddown_invalid_files_are_rejected() {
        assertNull(WinddownFile.parse(winddown { remove("id") }))
        assertNull(WinddownFile.parse(winddown { remove("expires_at") }))
        assertNull(WinddownFile.parse(winddown { put("lead_min", 5) }))
        assertNull(WinddownFile.parse(winddown { put("lead_min", 121) }))
        assertNull(WinddownFile.parse(winddown { put("lead_min", 30.5) }))
        assertNull(WinddownFile.parse(winddown { put("bedtime", "tonight") }))
        assertNull(WinddownFile.parse(winddown { put("message", "x".repeat(121)) }))
        assertNull(WinddownFile.parse(winddown { put("pad", "x".repeat(ProactiveFiles.MAX_BYTES)) }))
    }

    @Test
    fun winddown_expiry() {
        val w = WinddownFile.parse(winddown())!!
        assertTrue(WinddownFile.isLive(w, w.expiresAt.minusSeconds(1)))
        assertFalse(WinddownFile.isLive(w, w.expiresAt))
    }

    // ------------------------------------------------------------------ reminders

    private fun item(id: String, mutate: JSONObject.() -> Unit = {}): JSONObject = JSONObject()
        .put("id", id).put("kind", "bill").put("title", "Listrik").put("amount_text", "¥8.000").put("due", "2026-12-10")
        .apply(mutate)

    private fun reminders(vararg items: JSONObject): String = JSONObject()
        .put("version", 1).put("updated_at", "2026-12-05T08:00:00+09:00")
        .put("items", JSONArray().apply { items.forEach { put(it) } }).toString()

    @Test
    fun reminders_valid_with_defaults() {
        val r = RemindersFile.parse(reminders(item("listrik")))!!
        val i = r.items.single()
        assertEquals(ReminderKind.BILL, i.kind)
        assertEquals(LocalDate.of(2026, 12, 10), i.due)
        assertEquals(listOf(1, 0), i.remindDaysBefore)
        assertEquals(LocalTime.of(10, 0), i.remindAt)
        assertEquals("¥8.000", i.amountText)
    }

    @Test
    fun reminders_bad_item_is_skipped_others_kept() {
        val r = RemindersFile.parse(reminders(
            item("a") { remove("due") },
            item("b") { put("kind", "loan") },
            item("c") { put("remind_at", "25:00") },
            item("d") { put("remind_days_before", JSONArray().put(15)) },
            item("e") { put("due", "2026-13-01") },
            item("f") { put("amount_text", "x".repeat(21)) },
            item("g") { put("title", "") },
            item("ok") { put("kind", "subscription").put("remind_days_before", JSONArray().put(0).put(3).put(3)).put("remind_at", "08:30") },
            item("ok") { put("title", "duplicate id: ignored") },
        ))!!
        val ok = r.items.single()
        assertEquals("ok", ok.id)
        assertEquals(ReminderKind.SUBSCRIPTION, ok.kind)
        assertEquals(listOf(3, 0), ok.remindDaysBefore)
        assertEquals(LocalTime.of(8, 30), ok.remindAt)
    }

    @Test
    fun reminders_invalid_files_are_rejected() {
        assertNull(RemindersFile.parse("[]"))
        assertNull(RemindersFile.parse(JSONObject().put("version", 1).put("items", JSONArray()).toString())) // no updated_at
        val many = Array(31) { item("i$it") }
        assertNull(RemindersFile.parse(reminders(*many)))
        val big = JSONObject(reminders(item("a"))).put("pad", "x".repeat(ProactiveFiles.MAX_BYTES)).toString()
        assertNull(RemindersFile.parse(big))
        assertNotNull(RemindersFile.parse(reminders())) // empty list is valid (nothing to remind)
    }

    /** Spec "Tulis setengah jalan": a broken rewrite keeps the last valid content. */
    @Test
    fun half_written_file_keeps_last_valid_content() {
        val fs = object : FileSource {
            var text = reminders(item("listrik"))
            var mtime = 1L
            override fun stat(relativePath: String) = FileStat(mtime, text.length.toLong())
            override fun readText(relativePath: String, maxBytes: Int) = text
        }
        val w = WorkspaceWatcher<Reminders>(fs, ProactiveFiles.REMINDERS, ProactiveFiles.MAX_BYTES) { RemindersFile.parse(it) }
        assertTrue(w.tick())
        fs.text = """{"version":1,"updated_at":"2026-12-05T09:00:00+09:00","items":[{"id":"""
        fs.mtime = 2L
        assertFalse(w.tick())
        assertEquals("listrik", w.current!!.items.single().id)
    }
}
