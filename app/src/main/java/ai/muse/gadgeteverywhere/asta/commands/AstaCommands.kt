package ai.muse.gadgeteverywhere.asta.commands

import ai.muse.gadgeteverywhere.asta.data.AtomicJsonFile
import ai.muse.gadgeteverywhere.asta.data.GlanceFile
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import android.content.Context
import org.json.JSONObject

/**
 * Name → handler table behind the single [AstaCommands] entry point (design D1). Generic over the
 * context type so the routing is unit-testable on the JVM without Android.
 */
class CommandRouter<C>(handlers: Map<String, (C, JSONObject) -> JSONObject>) {
    private val table: Map<String, (C, JSONObject) -> JSONObject> = handlers.toMap()

    val names: Set<String> get() = table.keys

    /** Unknown names fail exactly like `DeviceBridge.dispatch`'s own fallback. */
    fun dispatch(ctx: C, command: String, params: JSONObject): JSONObject {
        val handler = table[command] ?: error("unsupported native command")
        return handler(ctx, params)
    }
}

/**
 * Facade for Asta's custom commands. `DeviceBridge.dispatch` has one branch,
 * `in AstaCommands.NAMES -> AstaCommands.dispatch(...)`, so the upstream touch point stays tiny.
 *
 * Each name here has a matching `commands.py` CUSTOM_SPECS entry (same change), so the catalog never
 * advertises a command without a handler. Handlers run on the main thread (`DeviceBridge.onMain`):
 * pure parse/validate first (no side effect on any error), then the Android edge.
 */
object AstaCommands {
    /** The five v2 names (spec custom-commands); [NAMES] must equal this set. */
    val V2_NAMES: Set<String> = linkedSetOf(
        GlanceSetCommand.NAME, TimerCommand.NAME, NoteCommand.NAME, QuickActionsCommand.NAME, MoodMapper.NAME,
    )

    private val router = CommandRouter<Context>(
        mapOf(
            GlanceSetCommand.NAME to { ctx, p -> glanceSet(ctx, p) },
            TimerCommand.NAME to { _, p -> AstaTimers.command(p) },
            NoteCommand.NAME to { ctx, p -> note(ctx, p) },
            QuickActionsCommand.NAME to { ctx, p -> quickActions(ctx, p) },
            MoodMapper.NAME to { _, p -> MoodMapper.run(p) { pose, ttlMs -> AstaSession.setMood(pose, ttlMs) } },
        ),
    )

    /** Command names routed here; read by `DeviceBridge.dispatch`. */
    val NAMES: Set<String> get() = router.names

    /**
     * v2 voice loop (task 5.3): commands that block for a user-visible duration. They cannot run
     * inside `DeviceBridge.onMain` (8 s main-thread budget), so `DeviceBridge.invoke` routes them
     * here on its Python worker thread; they hop to main themselves for UI/recorder work.
     */
    val WORKER_NAMES: Set<String> = setOf(ai.muse.gadgeteverywhere.asta.voice.VoiceRecordPolicy.NAME)

    fun dispatchWorker(app: Context, command: String, params: JSONObject): JSONObject = when (command) {
        ai.muse.gadgeteverywhere.asta.voice.VoiceRecordPolicy.NAME -> ai.muse.gadgeteverywhere.asta.voice.VoiceTurns.record(params)
        else -> error("unsupported native command")
    }

    /** Local card length for "Catatan disimpan" (spec: ≤ 6 s). */
    const val NOTE_CARD_S = 6
    const val NOTE_SAVED = "Catatan disimpan"

    private var noteCounter = 0

    fun dispatch(app: Context, command: String, params: JSONObject): JSONObject =
        router.dispatch(app, command, params)

    fun notesFile(ctx: Context): AtomicJsonFile =
        AtomicJsonFile.forWorkspace(ctx, NoteStore.PATH, NoteStore.MAX_BYTES)

    fun quickActionsFile(ctx: Context): AtomicJsonFile =
        AtomicJsonFile.forWorkspace(ctx, QuickActionsFile.PATH, QuickActionsFile.MAX_BYTES)

    private fun glanceSet(ctx: Context, p: JSONObject): JSONObject {
        val file = AtomicJsonFile.forWorkspace(ctx, GlanceSetCommand.PATH, GlanceFile.MAX_BYTES)
        val out = GlanceSetCommand.run(p, file, System.currentTimeMillis())
        AstaSession.notifyDataChanged()
        return out
    }

    private fun note(ctx: Context, p: JSONObject): JSONObject {
        val now = System.currentTimeMillis()
        val r = NoteCommand.run(p, notesFile(ctx), now) { nextNoteId(now) }
        if (p.optString("action", "add") != "list") AstaSession.notifyDataChanged()
        val added = r.added ?: return r.payload
        val card = noteCard(added)
        val shown = AstaSession.cardHost?.showLocalCard(card) { } ?: false
        return r.payload.put("card", if (shown) "shown" else "not_visible")
    }

    /** Pure: the "Catatan disimpan" card request (6 s, no buttons). */
    fun noteCard(note: Note): JSONObject = JSONObject()
        .put("job_id", "local-note-" + note.id).put("mode", "card")
        .put("title", NOTE_SAVED).put("text", note.text).put("ttl_s", NOTE_CARD_S)

    private fun nextNoteId(nowMs: Long): String =
        "n" + java.lang.Long.toString(nowMs % 1_000_000_000L, 36) + (noteCounter++ % 100)

    private fun quickActions(ctx: Context, p: JSONObject): JSONObject {
        val out = QuickActionsCommand.run(p, quickActionsFile(ctx))
        if (p.optString("action") != "get") AstaSession.notifyDataChanged()
        return out
    }
}
