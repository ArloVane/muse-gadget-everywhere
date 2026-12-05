package ai.muse.gadgeteverywhere.asta.commands

import ai.muse.gadgeteverywhere.asta.data.AtomicJsonFile
import ai.muse.gadgeteverywhere.asta.theme.IconNames
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class QuickAction(val id: String, val label: String, val icon: String)

/**
 * `workspace/asta/quick-actions.json` (task 3.11): `{"version":1,"items":[{"id","label","icon"}]}`,
 * ≤ [MAX_ITEMS] items, unique ids, known icon (unknown → `bolt`), ≤ [MAX_BYTES] bytes. The same
 * rules check `quick_actions set` and a file Muse wrote directly with `file.write`.
 */
object QuickActionsFile {
    const val PATH = "asta/quick-actions.json"
    const val MAX_BYTES = 2048
    const val MAX_ITEMS = 4
    const val MAX_ID = 24
    const val MAX_LABEL = 16
    const val DEFAULT_ICON = "bolt"

    /** Strict: throws [IllegalArgumentException] with a reason. [allowEmpty] for the file form. */
    fun items(arr: JSONArray, allowEmpty: Boolean): List<QuickAction> {
        val min = if (allowEmpty) 0 else 1
        require(arr.length() in min..MAX_ITEMS) { "items must have $min..$MAX_ITEMS entries" }
        val out = ArrayList<QuickAction>()
        for (i in 0 until arr.length()) {
            val o = arr.opt(i) as? JSONObject ?: throw IllegalArgumentException("items[$i] must be object")
            Params.requireOnly(o, setOf("id", "label", "icon"))
            val id = Params.text(Params.string(o, "id"), "id", MAX_ID)
            val label = Params.text(Params.string(o, "label"), "label", MAX_LABEL)
            val icon = (o.opt("icon") as? String)?.takeIf { it in IconNames.N5 } ?: DEFAULT_ICON
            require(out.none { it.id == id }) { "duplicate id" }
            out += QuickAction(id, label, icon)
        }
        return out
    }

    /** Lenient reader for the watcher: anything invalid or oversize → null (keep what is shown). */
    fun parse(text: String): List<QuickAction>? {
        if (text.toByteArray(Charsets.UTF_8).size > MAX_BYTES) return null
        return try {
            val obj = JSONObject(text)
            if ((obj.opt("version") as? Number)?.toDouble() != 1.0) return null
            items(obj.opt("items") as? JSONArray ?: return null, allowEmpty = true)
        } catch (e: JSONException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    fun toJson(items: List<QuickAction>): JSONObject = JSONObject().put("version", 1).put("items", JSONArray().apply {
        for (a in items) put(JSONObject().put("id", a.id).put("label", a.label).put("icon", a.icon))
    })
}

/** `quick_actions` (task 3.12): `action` = `set` | `get` | `clear` (required). */
object QuickActionsCommand {
    const val NAME = "quick_actions"
    val PARAMS = setOf("action", "items")
    private val ACTIONS = setOf("set", "get", "clear")

    fun run(params: JSONObject, file: AtomicJsonFile): JSONObject {
        Params.requireOnly(params, PARAMS)
        return when (Params.action(params, ACTIONS, null)) {
            "set" -> {
                val items = QuickActionsFile.items(Params.array(params, "items"), allowEmpty = false)
                file.write(QuickActionsFile.toJson(items))
                JSONObject().put("items", items.size)
            }
            "clear" -> {
                file.write(QuickActionsFile.toJson(emptyList()))
                JSONObject().put("items", 0)
            }
            else -> {
                val items = when (val r = file.read()) {
                    is AtomicJsonFile.Read.Missing -> emptyList()
                    is AtomicJsonFile.Read.Ok -> QuickActionsFile.parse(r.json.toString()) ?: error("quick_actions_unreadable")
                    is AtomicJsonFile.Read.Unreadable -> error("quick_actions_unreadable")
                }
                QuickActionsFile.toJson(items).let { JSONObject().put("items", it.getJSONArray("items")) }
            }
        }
    }
}
