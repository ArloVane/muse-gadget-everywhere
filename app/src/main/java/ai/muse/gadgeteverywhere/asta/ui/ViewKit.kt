package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.R
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.ImageView

/** Small helpers shared by the Home components (programmatic Views, no XML layouts). */
internal object ViewKit {
    fun px(ctx: Context, dp: Float): Int = Math.round(dp * ctx.resources.displayMetrics.density)

    /** Alpha (0..1) applied on top of an opaque colour. */
    fun withAlpha(color: Int, alpha: Float): Int =
        (color and 0x00FFFFFF) or ((alpha.coerceIn(0f, 1f) * 255f).toInt() shl 24)

    fun lerpColor(from: Int, to: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        fun ch(shift: Int): Int {
            val a = (from ushr shift) and 0xFF
            val b = (to ushr shift) and 0xFF
            return (a + (b - a) * f).toInt().coerceIn(0, 255)
        }
        return (ch(24) shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Drawable id for an N5 icon name ("mic" -> R.drawable.ic_mic), falling back to schedule. */
    fun iconRes(ctx: Context, name: String): Int {
        val id = ctx.resources.getIdentifier("ic_$name", "drawable", ctx.packageName)
        return if (id != 0) id else R.drawable.ic_schedule
    }

    fun icon(ctx: Context, resId: Int, sizeDp: Float, color: Int): ImageView =
        ImageView(ctx).apply {
            setImageResource(resId)
            setColorFilter(color)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = android.widget.LinearLayout.LayoutParams(px(ctx, sizeDp), px(ctx, sizeDp))
        }

    fun dot(ctx: Context, sizeDp: Float, color: Int): View =
        View(ctx).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
            }
            layoutParams = android.widget.LinearLayout.LayoutParams(px(ctx, sizeDp), px(ctx, sizeDp))
        }
}
