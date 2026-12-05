package ai.muse.gadgeteverywhere.asta.commands

import java.time.Instant
import org.json.JSONArray
import org.json.JSONObject

/**
 * `timer` (spec custom-commands, task 3.8): `action` = `set` (default) | `cancel` | `status`.
 * Pure: returns the new store (null = unchanged) and the payload; the runner persists and schedules.
 */
object TimerCommand {
    const val NAME = "timer"
    val PARAMS = setOf("action", "seconds", "label", "id")
    private val ACTIONS = setOf("set", "cancel", "status")

    data class Result(val store: TimerStore?, val payload: JSONObject)

    fun run(params: JSONObject, store: TimerStore, nowMs: Long, newId: () -> String): Result {
        Params.requireOnly(params, PARAMS)
        return when (Params.action(params, ACTIONS, "set")) {
            "set" -> {
                val seconds = Params.long(params, "seconds")
                val (next, entry) = store.set(Params.optString(params, "id"), Params.optString(params, "label"), seconds, nowMs, newId)
                Result(next, JSONObject().put("id", entry.id).put("label", entry.label)
                    .put("end", Instant.ofEpochMilli(entry.endEpochMs).toString())
                    .put("remaining_s", TimerStore.ceilSeconds(entry.endEpochMs - nowMs)))
            }
            "cancel" -> {
                val id = Params.string(params, "id")
                Result(store.cancel(id), JSONObject().put("cancelled", id))
            }
            else -> Result(null, statusPayload(store, nowMs))
        }
    }

    fun statusPayload(store: TimerStore, nowMs: Long): JSONObject = JSONObject().put("timers", JSONArray().apply {
        for (t in store.status(nowMs)) put(JSONObject().put("id", t.id).put("label", t.label).put("remaining_s", t.remainingS))
    })
}
