package ai.muse.gadgeteverywhere.asta.commands

import ai.muse.gadgeteverywhere.asta.data.AtomicJsonFile
import ai.muse.gadgeteverywhere.asta.data.GlanceFile
import ai.muse.gadgeteverywhere.asta.theme.IconNames
import java.time.Instant
import org.json.JSONObject

/**
 * `glance.set` (spec custom-commands, task 3.1): validates params and writes
 * `workspace/asta/glance.json` atomically in the v1 contract (+ v2 `private`). Silent and passive:
 * never speaks and never goes through `QuietGate`.
 */
object GlanceSetCommand {
    const val NAME = "glance.set"
    const val PATH = "asta/glance.json"
    const val MAX_TTL_S = 86_400L

    val PARAMS = setOf("text", "meta", "icon", "urgency", "progress", "ttl_s", "private")
    private val URGENCIES = mapOf("u0" to "U0", "u1" to "U1", "u2" to "U2", "success" to "success")

    /** Pure: params → file content. Throws [IllegalArgumentException] on any invalid value. */
    fun build(params: JSONObject, nowMs: Long): JSONObject {
        Params.requireOnly(params, PARAMS)
        val text = Params.text(Params.string(params, "text"), "text", GlanceFile.MAX_TEXT)
        val out = JSONObject().put("version", 1).put("text", text)

        Params.optString(params, "meta")?.let { meta ->
            require(Params.codePoints(meta) <= GlanceFile.MAX_META) { "meta must be at most ${GlanceFile.MAX_META} characters" }
            if (meta.isNotEmpty()) out.put("meta", meta)
        }
        Params.optString(params, "icon")?.let { icon ->
            require(icon in IconNames.N5) { "unknown icon" }
            out.put("icon", icon)
        }
        Params.optString(params, "urgency")?.let { u ->
            out.put("urgency", URGENCIES[u.lowercase()] ?: throw IllegalArgumentException("urgency must be U0|U1|U2|success"))
        }
        Params.optDouble(params, "progress")?.let { p ->
            require(p in 0.0..1.0) { "progress must be 0..1" }
            out.put("progress", p)
        }
        Params.optLong(params, "ttl_s")?.let { ttl ->
            require(ttl in 1..MAX_TTL_S) { "ttl_s must be 1..$MAX_TTL_S" }
            out.put("expires_at", Instant.ofEpochMilli(nowMs + ttl * 1000L).toString())
        }
        out.put("private", Params.optBoolean(params, "private") ?: false)
        return out
    }

    /** Validates first, then writes; an invalid request leaves the file untouched. */
    fun run(params: JSONObject, file: AtomicJsonFile, nowMs: Long): JSONObject {
        val content = build(params, nowMs)
        file.write(content)
        return JSONObject().put("path", PATH).put("written", true).apply {
            content.optString("expires_at").takeIf { it.isNotEmpty() }?.let { put("expires_at", it) }
            put("private", content.getBoolean("private"))
        }
    }
}
