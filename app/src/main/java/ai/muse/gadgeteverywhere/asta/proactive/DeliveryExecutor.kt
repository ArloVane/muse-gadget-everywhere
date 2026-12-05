package ai.muse.gadgeteverywhere.asta.proactive

import ai.muse.gadgeteverywhere.DeviceBridge
import ai.muse.gadgeteverywhere.DisplayActivity
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.ui.CardRules
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject

/** Pure card request for a [Delivery] (same shape as a `screen.show` card; JVM-testable). */
object ProactiveCard {
    /** Cards without buttons stay this long (CardRules' 20 s default is too short to read a briefing). */
    const val READ_TTL_S = 120
    /** Wind-down card: at most this long, never past the bedtime. */
    const val WINDDOWN_TTL_S = 600

    /** Marks a card whose content must disappear when Guest Mode is switched on. */
    const val PRIVATE_FLAG = "asta_private"

    fun request(d: Delivery, nowMs: Long): JSONObject {
        val req = JSONObject()
            .put("job_id", "local-proactive-${d.kind.key}-${d.dueAt.epochSecond}")
            .put("mode", "card")
            .put("label", d.label)
            .put("title", d.title)
            .put("text", d.lines.joinToString("\n"))
        if (d.buttons.isNotEmpty()) {
            val arr = JSONArray()
            for (b in d.buttons) arr.put(JSONObject().put("id", b.id).put("label", b.label))
            req.put("buttons", arr)
            val untilExpiry = ((d.expiresAt.toEpochMilli() - nowMs) / 1000L).coerceAtLeast(1L)
            req.put("ttl_s", minOf(WINDDOWN_TTL_S.toLong(), untilExpiry))
        } else {
            req.put("ttl_s", READ_TTL_S)
        }
        if (d.isPrivate) req.put(PRIVATE_FLAG, true)
        return req
    }
}

/**
 * Android side of a Send (task 4.7): card via Home's themed [ai.muse.gadgeteverywhere.asta.ui.CardOverlay]
 * (local card: no `screen.*` traffic to Muse, buttons handled here), sentence via
 * `NativeMedia.speak` (v1 TTS path: caption + SPEAKING), early night via Home reading
 * [ProactiveEngine.earlyNight] (NightController, v1 3 s fade). Main thread only.
 *
 * When Home is not resumed, a card without buttons uses the path `DeviceBridge.canPresent` allows
 * (DisplayActivity, like `screen.show`); a wind-down card (buttons) waits for Home. Returns false
 * when nothing was presented, so the engine does not mark it sent and retries next tick.
 */
class DeliveryExecutor(
    private val app: Context,
    private val onWinddownButton: (WinddownMeta, String) -> Unit,
) {
    fun deliver(d: Delivery, withSpeech: Boolean): Boolean {
        // Re-check what may have changed since the engine planned (state is main-thread owned).
        val settings = AstaSession.settings
        if (d.isPrivate && settings?.guest == true) return false
        when (AstaSession.machine.state) {
            AvatarState.LISTENING, AvatarState.SPEAKING, AvatarState.THINKING -> return false
            else -> Unit
        }
        val req = ProactiveCard.request(d, System.currentTimeMillis())
        val host = AstaSession.cardHost
        val shown = when {
            host != null && CardRules.fitsHome(req) -> host.showLocalCard(req) { id -> onAction(d, id) }
            d.buttons.isEmpty() && DeviceBridge.current?.canPresent() == true -> openDisplay(req)
            else -> false
        }
        if (!shown) return false
        if (withSpeech && d.speech != null) speak(d.speech)
        return true
    }

    private fun onAction(d: Delivery, id: String) {
        val meta = d.winddown ?: return
        onWinddownButton(meta, id)
    }

    private fun openDisplay(req: JSONObject): Boolean = try {
        app.startActivity(
            Intent(app, DisplayActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("request", req.toString()),
        )
        true
    } catch (e: RuntimeException) {
        false
    }

    /** Gate already allowed it; TTS not ready → card only (honest, no retry storm). */
    private fun speak(text: String) {
        val bridge = DeviceBridge.current ?: return
        try {
            if (!bridge.media.speechStatus().optBoolean("ready")) return
            bridge.media.speak(JSONObject().put("text", text))
        } catch (_: RuntimeException) {}
    }
}
