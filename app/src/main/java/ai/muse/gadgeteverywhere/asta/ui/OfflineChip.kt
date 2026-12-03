package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.R
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Amber Offline chip for the status bar (spec overlays: not modal, stays until reconnected).
 * Pill in the U1 colours with a 20 dp wifi_off icon. Brief 2.7 chips are 44 dp, but the chip
 * lives inside the 32 dp bar, so it takes the bar height (padding 12 dp, text 16 sp like the
 * bar's state label). Landscape shows the full sentence; portrait shrinks to "Offline".
 */
class OfflineChip(context: Context) : LinearLayout(context) {
    private val c = AstaTheme.colors
    private val label: TextView = TextView(context).apply {
        textSize = AstaTheme.text.labelCaps
        typeface = Fonts.medium(context)
        setTextColor(c.u1Text)
        includeFontPadding = false
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val pad = ViewKit.px(context, 12f)
        setPadding(pad, 0, pad, 0)
        background = Kit.pill(context, c.u1Fill, c.u1Line)
        val icon = ImageView(context).apply {
            setImageResource(R.drawable.ic_wifi_off)
            setColorFilter(c.u1Line)
        }
        val s = ViewKit.px(context, 20f)
        addView(icon, LayoutParams(s, s).also { it.rightMargin = ViewKit.px(context, 4f) })
        addView(label, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
    }

    fun setText(value: String) {
        label.text = value
        contentDescription = value
    }

    internal val labelView: TextView get() = label
}
