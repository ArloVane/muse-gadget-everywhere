package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.commands.QuickAction
import ai.muse.gadgeteverywhere.asta.commands.QuickActionsCommand
import ai.muse.gadgeteverywhere.asta.commands.QuickActionsFile
import ai.muse.gadgeteverywhere.asta.data.AtomicJsonFile
import ai.muse.gadgeteverywhere.asta.data.FileSource
import ai.muse.gadgeteverywhere.asta.data.FileStat
import ai.muse.gadgeteverywhere.asta.data.WorkspaceWatcher
import java.io.File
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Tasks 3.11 (QuickActionsFile) and 3.12 (`quick_actions` command). */
class QuickActionsTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun file() = AtomicJsonFile(File(tmp.root, "asta/quick-actions.json"), QuickActionsFile.MAX_BYTES)

    private fun item(id: String, label: String = "L", icon: String? = null) =
        JSONObject().put("id", id).put("label", label).apply { if (icon != null) put("icon", icon) }

    private fun set(vararg items: JSONObject) = JSONObject().put("action", "set").put("items", JSONArray(items.toList()))

    private fun rejected(f: AtomicJsonFile, p: JSONObject) {
        try {
            QuickActionsCommand.run(p, f)
            throw AssertionError("expected rejection of $p")
        } catch (_: IllegalArgumentException) {}
    }

    @Test
    fun spec_example_set_then_get() {
        val f = file()
        QuickActionsCommand.run(set(item("gym", "Mulai gym", "fitness_center")), f)
        val got = QuickActionsCommand.run(JSONObject().put("action", "get"), f).getJSONArray("items")
        assertEquals("gym", got.getJSONObject(0).getString("id"))
        assertEquals(listOf(QuickAction("gym", "Mulai gym", "fitness_center")), QuickActionsFile.parse(f.file.readText()))
    }

    @Test
    fun five_items_rejected_and_file_unchanged() {
        val f = file()
        QuickActionsCommand.run(set(item("a")), f)
        val before = f.file.readText()
        rejected(f, set(item("a"), item("b"), item("c"), item("d"), item("e")))
        assertEquals(before, f.file.readText())
        QuickActionsCommand.run(set(item("a"), item("b"), item("c"), item("d")), f) // 4 is fine
    }

    @Test
    fun duplicate_ids_and_bad_items_rejected() {
        val f = file()
        rejected(f, set(item("gym"), item("gym")))
        rejected(f, set()) // set needs 1..4
        rejected(f, set(item("x".repeat(25))))
        rejected(f, set(item("ok", "x".repeat(17))))
        rejected(f, set(item(" ")))
        rejected(f, set(item("ok").put("color", "red")))
        rejected(f, JSONObject().put("action", "set"))
        rejected(f, JSONObject().put("items", JSONArray())) // action is required
        assertFalse(f.file.exists())
    }

    @Test
    fun limits_inclusive_and_unknown_icon_falls_back_to_bolt() {
        val items = QuickActionsFile.items(JSONArray().put(item("x".repeat(24), "y".repeat(16), "rocket")).put(item("b", "B", "lock")), allowEmpty = false)
        assertEquals("bolt", items[0].icon)
        assertEquals("lock", items[1].icon)
        assertEquals("bolt", QuickActionsFile.items(JSONArray().put(item("c")), false)[0].icon)
    }

    @Test
    fun clear_writes_empty_list() {
        val f = file()
        QuickActionsCommand.run(set(item("a")), f)
        assertEquals(0, QuickActionsCommand.run(JSONObject().put("action", "clear"), f).getInt("items"))
        assertEquals(emptyList<QuickAction>(), QuickActionsFile.parse(f.file.readText()))
    }

    @Test
    fun file_parser_rejects_oversize_invalid_and_wrong_version() {
        val big = QuickActionsFile.toJson(listOf(QuickAction("a", "A", "bolt"))).put("pad", "x".repeat(3 * 1024)).toString()
        assertNull(QuickActionsFile.parse(big))
        assertNull(QuickActionsFile.parse("{"))
        assertNull(QuickActionsFile.parse("""{"version":2,"items":[]}"""))
        assertNull(QuickActionsFile.parse("""{"version":1,"items":[{"id":"a","label":"A"},{"id":"a","label":"B"}]}"""))
    }

    @Test
    fun oversize_rewrite_is_ignored_and_buttons_stay() {
        var text = QuickActionsFile.toJson(listOf(QuickAction("gym", "Mulai gym", "fitness_center"))).toString()
        var mtime = 1L
        val src = object : FileSource {
            override fun stat(relativePath: String) = FileStat(mtime, text.toByteArray().size.toLong())
            override fun readText(relativePath: String, maxBytes: Int) = text
        }
        val w = WorkspaceWatcher(src, QuickActionsFile.PATH, QuickActionsFile.MAX_BYTES) { QuickActionsFile.parse(it) }
        w.tick()
        val shown = w.current
        text = "x".repeat(3 * 1024)
        mtime = 2L
        assertFalse(w.tick())
        assertEquals(shown, w.current)
    }

    @Test
    fun get_on_corrupt_file_fails_honestly() {
        val f = file()
        f.file.parentFile!!.mkdirs()
        f.file.writeText("nope")
        try {
            QuickActionsCommand.run(JSONObject().put("action", "get"), f)
            throw AssertionError()
        } catch (e: IllegalStateException) {
            assertEquals("quick_actions_unreadable", e.message)
        }
    }
}
