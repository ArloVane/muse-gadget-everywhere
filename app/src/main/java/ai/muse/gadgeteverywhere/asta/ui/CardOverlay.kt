package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

/** What Home can show itself (design D14): no image and at most two buttons (brief: <= 2 big buttons). */
object CardRules {
    const val MAX_BUTTONS = 2
    const val AUTO_CLOSE_MS = 20_000L

    fun fitsHome(request: JSONObject): Boolean {
        if (request.optString("image").isNotBlank()) return false
        if (request.optString("mode", "card") != "card") return false
        return (request.optJSONArray("buttons")?.length() ?: 0) <= MAX_BUTTONS
    }

    /** ttl_s when given, else 20 s without buttons, else no auto-close (null). */
    fun closeAfterMs(request: JSONObject): Long? = when {
        request.has("ttl_s") -> request.optLong("ttl_s", 0L).takeIf { it > 0 }?.times(1000L)
        (request.optJSONArray("buttons")?.length() ?: 0) == 0 -> AUTO_CLOSE_MS
        else -> null
    }
}

/**
 * Themed `screen.show` card (DESIGN-BRIEF 2.4 Kartu, 2.7 Kartu konten): radius 28, padding 24,
 * surface2 (focus) with 1 dp line.subtle, label caps 16 sp, title 32 sp, body 22 sp (4 lines
 * landscape / 6 portrait, then ellipsis), up to two 64 dp buttons (first = primary).
 * Pure view: the controller owns the request, timers and the event contract.
 */
class CardOverlay(context: Context, portrait: Boolean, private val accent: Int) : LinearLayout(context) {
    private val c = AstaTheme.colors
    private val label = Kit.capsLabel(context, "", c.textSecondary)
    private val title: TextView = Kit.text(context, AstaTheme.text.glance, Fonts.medium(context), c.textPrimary, maxLines = 1)
    private val body: TextView = Kit.text(
        context, AstaTheme.text.body, Fonts.regular(context), c.textSecondary,
        maxLines = if (portrait) 6 else 4,
    ).apply { setLineSpacing(0f, 1.15f) }
    private val buttons = LinearLayout(context).apply { orientation = HORIZONTAL }

    init {
        orientation = VERTICAL
        val pad = ViewKit.px(context, 24f)
        setPadding(pad, pad, pad, pad)
        background = Kit.round(context, c.bgSurface2, AstaTheme.grid.radiusCardDp.toFloat(), c.lineSubtle)
        isClickable = true // taps on the card never reach the "tap outside closes" handler
        addView(label, wrap())
        addView(title, wrap().also { it.topMargin = ViewKit.px(context, 8f) })
        addView(body, wrap().also { it.topMargin = ViewKit.px(context, 8f) })
        addView(buttons, wrap().also { it.topMargin = ViewKit.px(context, 16f) })
    }

    /** [onAction] gets the button id (contract: screen.action {job_id, id}). */
    fun bind(request: JSONObject, name: String, onAction: (String) -> Unit) {
        label.text = request.optString("label").ifBlank { name }
        val t = request.optString("title").ifBlank { name }
        title.text = t
        val text = request.optString("text")
        body.text = text
        body.visibility = if (text.isBlank()) View.GONE else View.VISIBLE
        contentDescription = t
        buttons.removeAllViews()
        val list = request.optJSONArray("buttons") ?: JSONArray()
        val n = minOf(list.length(), CardRules.MAX_BUTTONS)
        for (i in 0 until n) {
            val b = list.optJSONObject(i) ?: continue
            val id = b.optString("id")
            val view = if (i == 0) Kit.primaryButton(context, b.optString("label"), accent) else Kit.secondaryButton(context, b.optString("label"))
            view.setOnClickListener { onAction(id) }
            val lp = LayoutParams(0, ViewKit.px(context, Kit.BUTTON_DP), 1f)
            if (i > 0) lp.leftMargin = ViewKit.px(context, 16f)
            buttons.addView(view, lp)
        }
        buttons.visibility = if (n == 0) View.GONE else View.VISIBLE
    }

    internal val titleView: TextView get() = title
    internal val buttonRow: LinearLayout get() = buttons

    private fun wrap() = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).also { it.gravity = Gravity.START }
}
