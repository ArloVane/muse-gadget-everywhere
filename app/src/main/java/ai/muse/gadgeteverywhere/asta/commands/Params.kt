package ai.muse.gadgeteverywhere.asta.commands

import org.json.JSONArray
import org.json.JSONObject

/**
 * Strict readers for custom-command params (spec custom-commands: unknown parameters, wrong types
 * or out-of-range values are rejected with `{"ok":false,"error":<message>}` and no side effect).
 * Every failure is an [IllegalArgumentException]; `DeviceBridge.invoke` turns its message into the
 * error string. The Python catalog already checks names/types; this is the second, value-level fence.
 */
internal object Params {

    /** Rejects any key outside [allowed] (same message as the Python validator). */
    fun requireOnly(params: JSONObject, allowed: Set<String>) {
        val keys = params.keys()
        while (keys.hasNext()) {
            require(keys.next() in allowed) { "unknown parameters" }
        }
    }

    fun has(params: JSONObject, key: String): Boolean = params.has(key) && !params.isNull(key)

    fun string(params: JSONObject, key: String): String {
        require(has(params, key)) { "missing: $key" }
        return params.opt(key) as? String ?: throw IllegalArgumentException("$key must be string")
    }

    fun optString(params: JSONObject, key: String): String? =
        if (has(params, key)) string(params, key) else null

    /** Whole number (JSON 3 or 3.0); booleans and fractions are rejected. */
    fun long(params: JSONObject, key: String): Long {
        require(has(params, key)) { "missing: $key" }
        val n = params.opt(key) as? Number ?: throw IllegalArgumentException("$key must be integer")
        val d = n.toDouble()
        require(!d.isNaN() && !d.isInfinite() && d == Math.floor(d)) { "$key must be integer" }
        return n.toLong()
    }

    fun optLong(params: JSONObject, key: String): Long? = if (has(params, key)) long(params, key) else null

    fun optDouble(params: JSONObject, key: String): Double? {
        if (!has(params, key)) return null
        val n = params.opt(key) as? Number ?: throw IllegalArgumentException("$key must be number")
        val d = n.toDouble()
        require(!d.isNaN() && !d.isInfinite()) { "$key must be finite" }
        return d
    }

    fun optBoolean(params: JSONObject, key: String): Boolean? {
        if (!has(params, key)) return null
        return params.opt(key) as? Boolean ?: throw IllegalArgumentException("$key must be boolean")
    }

    fun array(params: JSONObject, key: String): JSONArray {
        require(has(params, key)) { "missing: $key" }
        return params.opt(key) as? JSONArray ?: throw IllegalArgumentException("$key must be array")
    }

    /** `action` with a default; anything outside [allowed] is rejected. */
    fun action(params: JSONObject, allowed: Set<String>, default: String?): String {
        val a = optString(params, "action") ?: default ?: throw IllegalArgumentException("missing: action")
        require(a in allowed) { "action must be one of ${allowed.joinToString("|")}" }
        return a
    }

    fun codePoints(s: String): Int = s.codePointCount(0, s.length)

    /** Non-blank text of 1..[max] code points. */
    fun text(s: String, key: String, max: Int): String {
        require(s.isNotBlank() && codePoints(s) <= max) { "$key must be 1..$max characters" }
        return s
    }
}
