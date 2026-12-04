package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.data.AtomicJsonFile
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Task 2.6: atomic write, .bak, size limits, workspace fence. */
class AtomicJsonFileTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun target(name: String = "notes.json", max: Int = 64) =
        AtomicJsonFile(File(tmp.root, name), max)

    @Test
    fun missing_file_reads_missing() {
        assertTrue(target().read() is AtomicJsonFile.Read.Missing)
        assertNull(target().current())
    }

    @Test
    fun write_then_read_round_trips_and_leaves_no_partial() {
        val f = target()
        f.write(JSONObject("""{"version":1}"""))
        val r = f.read() as AtomicJsonFile.Read.Ok
        assertEquals(1, r.json.getInt("version"))
        assertEquals(listOf("notes.json"), tmp.root.list()!!.sorted())
    }

    @Test
    fun write_replaces_existing_without_bak() {
        val f = target()
        f.write(JSONObject("""{"a":1}"""))
        f.write(JSONObject("""{"a":2}"""))
        assertEquals(2, (f.read() as AtomicJsonFile.Read.Ok).json.getInt("a"))
        assertFalse(f.backupFile.exists())
    }

    @Test
    fun creates_missing_parent_directory() {
        val f = AtomicJsonFile(File(tmp.root, "asta/quick-actions.json"), 64)
        f.write(JSONObject("""{"ok":true}"""))
        assertTrue(File(tmp.root, "asta/quick-actions.json").isFile)
    }

    @Test
    fun oversize_write_is_rejected_and_target_untouched() {
        val f = target(max = 20)
        f.write(JSONObject("""{"a":1}"""))
        try {
            f.write(JSONObject().put("text", "x".repeat(50)))
            fail("expected rejection")
        } catch (e: IllegalArgumentException) {
            assertEquals("file_too_large", e.message)
        }
        assertEquals(1, (f.read() as AtomicJsonFile.Read.Ok).json.getInt("a"))
        assertEquals(listOf("notes.json"), tmp.root.list()!!.sorted())
    }

    @Test
    fun exact_limit_is_allowed() {
        val body = """{"a":"xxxxxxxx"}"""
        val f = target(max = body.length)
        f.write(JSONObject(body))
        assertTrue(f.read() is AtomicJsonFile.Read.Ok)
    }

    @Test
    fun oversize_file_on_disk_is_unreadable_and_last_valid_kept() {
        val f = target(max = 20)
        f.write(JSONObject("""{"a":1}"""))
        f.file.writeText("""{"a":"${"y".repeat(40)}"}""")
        val r = f.read()
        assertEquals("oversize", (r as AtomicJsonFile.Read.Unreadable).reason)
        assertEquals(1, f.current()!!.getInt("a"))
    }

    @Test
    fun invalid_json_is_unreadable_and_last_valid_kept() {
        val f = target()
        f.write(JSONObject("""{"a":1}"""))
        f.file.writeText("{not json")
        assertEquals("invalid_json", (f.read() as AtomicJsonFile.Read.Unreadable).reason)
        assertEquals(1, f.current()!!.getInt("a"))
    }

    @Test
    fun non_object_json_is_unreadable() {
        val f = target()
        f.file.writeText("[1,2]")
        assertTrue(f.read() is AtomicJsonFile.Read.Unreadable)
    }

    @Test
    fun write_over_corrupt_file_keeps_a_bak_copy() {
        val f = target()
        f.file.writeText("{broken")
        f.write(JSONObject("""{"fresh":true}"""))
        assertEquals("{broken", f.backupFile.readText())
        assertTrue((f.read() as AtomicJsonFile.Read.Ok).json.getBoolean("fresh"))
    }

    @Test
    fun newer_corruption_replaces_older_bak() {
        val f = target()
        f.file.writeText("{one")
        f.write(JSONObject("""{"a":1}"""))
        f.file.writeText("{two")
        f.write(JSONObject("""{"a":2}"""))
        assertEquals("{two", f.backupFile.readText())
    }

    @Test
    fun stale_partial_file_does_not_break_write() {
        val f = target()
        File(tmp.root, ".notes.json.tmp").writeText("half")
        f.write(JSONObject("""{"a":1}"""))
        assertEquals(listOf("notes.json"), tmp.root.list()!!.sorted().filter { !it.startsWith(".") } )
        assertFalse(File(tmp.root, ".notes.json.tmp").exists())
    }

    @Test
    fun workspace_fence_errors_propagate_and_ok_paths_resolve() {
        val fence: (String) -> File = { rel ->
            require(!rel.split('/').any { it.startsWith('.') } && !rel.startsWith("/")) { "reserved workspace path" }
            File(tmp.root, rel)
        }
        try {
            AtomicJsonFile.forWorkspace("../escape.json", 64) { throw IllegalArgumentException("path is outside the workspace") }
            fail("expected fence error")
        } catch (e: IllegalArgumentException) {
            assertEquals("path is outside the workspace", e.message)
        }
        try {
            AtomicJsonFile.forWorkspace("asta/.hidden.json", 64, fence)
            fail("expected fence error")
        } catch (e: IllegalArgumentException) {
            assertEquals("reserved workspace path", e.message)
        }
        val f = AtomicJsonFile.forWorkspace("asta/timers.json", 64, fence)
        assertEquals(File(tmp.root, "asta/timers.json"), f.file)
    }
}
