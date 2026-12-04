package ai.muse.gadgeteverywhere.asta.commands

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
 * The table starts empty on purpose: each command (`glance.set`, `timer`, `note`, `quick_actions`,
 * `mood`) is registered here in the same change that adds its `commands.py` catalog entry, so the
 * catalog never advertises a command that has no handler.
 */
object AstaCommands {
    private val router = CommandRouter<Context>(
        emptyMap(),
    )

    /** Command names routed here; read by `DeviceBridge.dispatch`. */
    val NAMES: Set<String> get() = router.names

    fun dispatch(app: Context, command: String, params: JSONObject): JSONObject =
        router.dispatch(app, command, params)
}
