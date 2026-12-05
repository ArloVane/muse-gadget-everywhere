package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.commands.AstaCommands
import ai.muse.gadgeteverywhere.asta.commands.Note
import ai.muse.gadgeteverywhere.asta.commands.NoteCommand
import ai.muse.gadgeteverywhere.asta.commands.NoteStore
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

/** Tasks 3.9 (NoteStore) and 3.10 (`note` command + "Catatan disimpan" card). */
class NoteStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private var n = 0
    private val ids: () -> String = { "n${n++}" }
    private var clock = 1_800_000_000_000L

    private fun file() = AtomicJsonFile(File(tmp.root, "asta/notes.json"), NoteStore.MAX_BYTES)

    private fun run(f: AtomicJsonFile, p: JSONObject) = NoteCommand.run(p, f, clock++, ids)

    @Test
    fun add_then_list_newest_first() {
        val f = file()
        run(f, JSONObject().put("text", "beli beras"))
        val add = run(f, JSONObject().put("text", "beli sabun cuci"))
        assertEquals(2, add.payload.getInt("count"))
        assertEquals("beli sabun cuci", add.added!!.text)
        val list = run(f, JSONObject().put("action", "list")).payload.getJSONArray("notes")
        assertEquals("beli sabun cuci", list.getJSONObject(0).getString("text"))
        assertEquals("beli beras", list.getJSONObject(1).getString("text"))
    }

    @Test
    fun twenty_first_note_pushes_out_the_oldest() {
        val f = file()
        for (i in 1..20) run(f, JSONObject().put("text", "catatan $i"))
        run(f, JSONObject().put("text", "baru"))
        val list = run(f, JSONObject().put("action", "list")).payload.getJSONArray("notes")
        assertEquals(20, list.length())
        assertEquals("baru", list.getJSONObject(0).getString("text"))
        assertEquals("catatan 2", list.getJSONObject(19).getString("text"))
    }

    @Test
    fun text_limit_280() {
        NoteStore.EMPTY.add("a".repeat(280), clock, ids)
        for (bad in listOf("a".repeat(281), "", "  ")) {
            try {
                NoteStore.EMPTY.add(bad, clock, ids)
                fail(bad)
            } catch (e: IllegalArgumentException) {
                assertEquals("text must be 1..280 characters", e.message)
            }
        }
    }

    @Test
    fun file_never_exceeds_8_kib_even_with_multibyte_notes() {
        var s = NoteStore.EMPTY
        for (i in 1..20) s = s.add("あ".repeat(280), clock + i, ids).first
        assertTrue(s.encodedSize() <= NoteStore.MAX_BYTES)
        assertTrue(s.notes.size < 20)
        assertEquals(s.notes.last().createdEpochMs, clock + 20) // newest kept
    }

    @Test
    fun delete_and_clear() {
        val f = file()
        val id = run(f, JSONObject().put("text", "hapus aku")).added!!.id
        run(f, JSONObject().put("text", "tetap"))
        assertEquals(id, run(f, JSONObject().put("action", "delete").put("id", id)).payload.getString("deleted"))
        try {
            run(f, JSONObject().put("action", "delete").put("id", id))
            fail()
        } catch (e: IllegalStateException) {
            assertEquals("note_not_found", e.message)
        }
        assertEquals(1, run(f, JSONObject().put("action", "clear")).payload.getInt("cleared"))
        assertEquals(0, run(f, JSONObject().put("action", "list")).payload.getJSONArray("notes").length())
    }

    @Test
    fun corrupt_file_list_fails_honestly_and_add_backs_it_up_first() {
        val f = file()
        f.file.parentFile!!.mkdirs()
        f.file.writeText("{ not json")
        try {
            run(f, JSONObject().put("action", "list"))
            fail()
        } catch (e: IllegalStateException) {
            assertEquals("notes_unreadable", e.message)
        }
        assertEquals("{ not json", f.file.readText()) // not overwritten silently
        assertFalse(f.backupFile.exists())

        run(f, JSONObject().put("text", "baru"))
        assertEquals("{ not json", f.backupFile.readText())
        assertEquals(listOf("baru"), NoteStore.read(f)!!.notes.map { it.text })
    }

    @Test
    fun wrong_shape_json_is_also_backed_up_before_add() {
        val f = file()
        f.file.parentFile!!.mkdirs()
        f.file.writeText("""{"version":7}""")
        assertNull(NoteStore.read(f))
        run(f, JSONObject().put("text", "baru"))
        assertEquals("""{"version":7}""", f.backupFile.readText())
    }

    @Test
    fun unknown_param_and_action_rejected_without_writing() {
        val f = file()
        for (p in listOf(JSONObject().put("text", "x").put("speak", true), JSONObject().put("action", "edit"))) {
            try {
                run(f, p)
                fail()
            } catch (_: IllegalArgumentException) {}
        }
        assertFalse(f.file.exists())
    }

    @Test
    fun ui_delete_helper() {
        val f = file()
        val id = run(f, JSONObject().put("text", "x")).added!!.id
        assertTrue(NoteCommand.deleteFromUi(f, id))
        assertFalse(NoteCommand.deleteFromUi(f, id))
    }

    @Test
    fun saved_card_is_six_seconds_without_buttons() {
        val card = AstaCommands.noteCard(Note("n1", "beli sabun cuci", 0L))
        assertEquals("Catatan disimpan", card.getString("title"))
        assertEquals("beli sabun cuci", card.getString("text"))
        assertEquals(6, card.getInt("ttl_s"))
        assertFalse(card.has("buttons"))
    }

    @Test
    fun parse_is_lenient_per_item() {
        val s = NoteStore.parse(JSONObject("""{"version":1,"notes":[{"id":"a","text":"ok","created_ms":1},{"id":"b"},5,{"id":"a","text":"dup"}]}"""))!!
        assertEquals(listOf("a"), s.notes.map { it.id })
    }
}
