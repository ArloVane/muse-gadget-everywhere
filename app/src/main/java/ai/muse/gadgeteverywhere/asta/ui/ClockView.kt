package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Paint
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView

/**
 * Clock text with tabular figures (stable width) and the clock tracking token. The text may hold a
 * line break ("07\n45") for the stacked portrait night clock. When a maximum width is given, the
 * size shrinks to fit instead of clipping (large font scale, narrow screens).
 */
@SuppressLint("AppCompatCustomView") // App intentionally has no AppCompat dependency; plain TextView is deliberate.
class ClockView(context: Context) : TextView(context) {
    private var baseSizePx = 0f
    private var maxWidthPx = 0

    init {
        includeFontPadding = false
        typeface = Fonts.medium(context)
        Fonts.applyTnum(this)
        letterSpacing = AstaTheme.text.clockSpacingEm
        gravity = Gravity.CENTER_HORIZONTAL
        maxLines = 1
    }

    /** [sizeSp] is a design token (sp); [maxWidthPx] <= 0 disables fitting. */
    fun configure(sizeSp: Float, color: Int, maxWidthPx: Int) {
        baseSizePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sizeSp, resources.displayMetrics)
        this.maxWidthPx = maxWidthPx
        setTextColor(color)
        fit()
    }

    fun setClockText(value: String) {
        if (text.toString() == value) return
        maxLines = value.count { it == '\n' } + 1
        text = value
        fit()
    }

    private fun fit() {
        if (baseSizePx <= 0f) return
        var size = baseSizePx
        if (maxWidthPx > 0) {
            val probe = Paint(paint)
            probe.textSize = baseSizePx
            val widest = text.toString().split('\n').maxOfOrNull { probe.measureText(it) } ?: 0f
            if (widest > maxWidthPx) size = baseSizePx * maxWidthPx / widest * 0.98f
        }
        if (Math.abs(textSize - size) > 0.5f) setTextSize(TypedValue.COMPLEX_UNIT_PX, size)
    }
}
