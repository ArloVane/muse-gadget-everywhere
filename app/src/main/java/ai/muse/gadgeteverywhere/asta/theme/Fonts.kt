package ai.muse.gadgeteverywhere.asta.theme

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.widget.TextView
import ai.muse.gadgeteverywhere.R

/**
 * Inter (OFL 1.1) loaded from res/font. Typefaces are cached process-wide.
 * API < 26 cannot read res/font via Resources.getFont, so it falls back to the system
 * sans-serif family (same weight steps) — the target device runs API 35.
 */
object Fonts {
    @Volatile private var regular: Typeface? = null
    @Volatile private var medium: Typeface? = null
    @Volatile private var semibold: Typeface? = null

    fun regular(ctx: Context): Typeface =
        regular ?: load(ctx, R.font.inter_regular, "sans-serif", Typeface.NORMAL).also { regular = it }

    fun medium(ctx: Context): Typeface =
        medium ?: load(ctx, R.font.inter_medium, "sans-serif-medium", Typeface.NORMAL).also { medium = it }

    fun semibold(ctx: Context): Typeface =
        semibold ?: load(ctx, R.font.inter_semibold, "sans-serif-medium", Typeface.BOLD).also { semibold = it }

    /** Tabular figures so clock digits do not jitter. */
    fun applyTnum(view: TextView) {
        view.fontFeatureSettings = "tnum"
    }

    private fun load(ctx: Context, resId: Int, fallbackFamily: String, fallbackStyle: Int): Typeface {
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                ctx.applicationContext.resources.getFont(resId).let { return it }
            } catch (_: Exception) {
                // fall through to system font
            }
        }
        return Typeface.create(fallbackFamily, fallbackStyle)
    }
}
