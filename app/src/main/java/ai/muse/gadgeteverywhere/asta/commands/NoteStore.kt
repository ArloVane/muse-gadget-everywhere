package ai.muse.gadgeteverywhere.asta.commands

import ai.muse.gadgeteverywhere.asta.data.AtomicJsonFile
import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

data class Note(val id: String, val text: String, val createdEpochMs: Long)

/**
 * Pure, immutable note list for `workspace/asta/notes.json` (task 3.9):
 * `{"version":1,"notes":[{"id","text","created_ms"}]}`, stored oldest first. At most [MAX_NOTES]
 * notes and [MAX_BYTES] encoded; a new note pushes out the oldest.
 */
class NoteStore(val notes: List<Note>) {

    fun add(text: String, nowMs: Long, newId: () -> String): Pair<NoteStore, Note> {
        Params.text(text, "text", MAX_TEXT)
        val id = generateSequence(newId).first { candidate -> notes.none { it.id == candidate } }
        val note = Note(id, text, nowMs)
        var list = notes + note
        while (list.size > MAX_NOTES) list = list.drop(1)
        // 20 x 280 multi-byte characters can exceed 8 KiB: drop the oldest until it fits.
        while (list.size > 1 && NoteStore(list).encodedSize() > MAX_BYTES) list = list.drop(1)
        return NoteStore(list) to note
    }

    fun delete(id: String): NoteStore {
        check(notes.any { it.id == id }) { "note_not_found" }
        return NoteStore(notes.filter { it.id != id })
    }

    /** Newest first; equal timestamps keep file order (later in the file = newer). */
    fun newestFirst(): List<Note> = notes.withIndex()
        .sortedWith(compareByDescending<IndexedValue<Note>> { it.value.createdEpochMs }.thenByDescending { it.index })
        .map { it.value }

    fun toJson(): JSONObject = JSONObject().put("version", 1).put("notes", JSONArray().apply {
        for (n in notes) put(JSONObject().put("id", n.id).put("text", n.text).put("created_ms", n.createdEpochMs))
    })

    fun encodedSize(): Int = toJson().toString().toByteArray(Charsets.UTF_8).size

    override fun equals(other: Any?): Boolean = other is NoteStore && other.notes == notes
    override fun hashCode(): Int = notes.hashCode()

    companion object {
        const val PATH = "asta/notes.json"
        const val MAX_BYTES = 8192
        const val MAX_NOTES = 20
        const val MAX_TEXT = 280
        val EMPTY = NoteStore(emptyList())

        /** Wrong version / no `notes` array → null. Malformed items are dropped. */
        fun parse(obj: JSONObject): NoteStore? {
            if ((obj.opt("version") as? Number)?.toDouble() != 1.0) return null
            val arr = obj.opt("notes") as? JSONArray ?: return null
            val out = ArrayList<Note>()
            for (i in 0 until arr.length()) {
                val o = arr.opt(i) as? JSONObject ?: continue
                val id = o.opt("id") as? String ?: continue
                val text = o.opt("text") as? String ?: continue
                val created = (o.opt("created_ms") as? Number)?.toLong() ?: 0L
                if (id.isBlank() || text.isBlank() || Params.codePoints(text) > MAX_TEXT || out.any { it.id == id }) continue
                out += Note(id, text, created)
            }
            return NoteStore(out.takeLast(MAX_NOTES))
        }

        /**
         * Reads the file: missing → empty; unreadable (bad JSON, oversize, wrong shape) → null.
         * A null result must never be overwritten silently (spec "Berkas rusak").
         */
        fun read(file: AtomicJsonFile): NoteStore? = when (val r = file.read()) {
            is AtomicJsonFile.Read.Missing -> EMPTY
            is AtomicJsonFile.Read.Ok -> parse(r.json)
            is AtomicJsonFile.Read.Unreadable -> null
        }
    }
}

/**
 * `note` (task 3.10): `action` = `add` (default) | `list` | `delete` | `clear`. Silent. A corrupt
 * `notes.json` makes `list`/`delete`/`clear` fail `notes_unreadable`; `add` starts a new file and
 * [AtomicJsonFile.write] first moves the corrupt one to `notes.json.bak`.
 */
object NoteCommand {
    const val NAME = "note"
    val PARAMS = setOf("action", "text", "id")
    private val ACTIONS = setOf("add", "list", "delete", "clear")

    data class Result(val payload: JSONObject, val added: Note?)

    fun run(params: JSONObject, file: AtomicJsonFile, nowMs: Long, newId: () -> String): Result {
        Params.requireOnly(params, PARAMS)
        val action = Params.action(params, ACTIONS, "add")
        val current = NoteStore.read(file)
        return when (action) {
            "add" -> {
                val text = Params.string(params, "text")
                if (current == null && file.read() is AtomicJsonFile.Read.Ok) {
                    // Valid JSON in the wrong shape: AtomicJsonFile only backs up unparsable files, so
                    // keep this one ourselves before it is replaced.
                    file.file.copyTo(file.backupFile, overwrite = true)
                }
                val base = current ?: NoteStore.EMPTY
                val (next, note) = base.add(text, nowMs, newId)
                writeAsObject(file, next)
                Result(JSONObject().put("id", note.id).put("count", next.notes.size), note)
            }
            "list" -> {
                val store = current ?: error("notes_unreadable")
                Result(JSONObject().put("notes", JSONArray().apply {
                    for (n in store.newestFirst()) put(JSONObject().put("id", n.id).put("text", n.text)
                        .put("created_at", Instant.ofEpochMilli(n.createdEpochMs).toString()))
                }), null)
            }
            "delete" -> {
                val id = Params.string(params, "id")
                val store = current ?: error("notes_unreadable")
                writeAsObject(file, store.delete(id))
                Result(JSONObject().put("deleted", id), null)
            }
            else -> {
                val store = current ?: error("notes_unreadable")
                writeAsObject(file, NoteStore.EMPTY)
                Result(JSONObject().put("cleared", store.notes.size), null)
            }
        }
    }

    /** UI path (E → Catatan → delete). Returns false when the file is unreadable or the id is gone. */
    fun deleteFromUi(file: AtomicJsonFile, id: String): Boolean {
        val store = NoteStore.read(file) ?: return false
        if (store.notes.none { it.id == id }) return false
        writeAsObject(file, store.delete(id))
        return true
    }

    private fun writeAsObject(file: AtomicJsonFile, store: NoteStore) = file.write(store.toJson())
}
