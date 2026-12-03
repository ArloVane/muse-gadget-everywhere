package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.data.GlanceContent
import ai.muse.gadgeteverywhere.asta.data.Urgency
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Glance card (Live Activity pattern): 28 dp icon, one ellipsized 32 sp line, optional 20 sp
 * meta and 6 dp progress. Colours follow the urgency scale. GONE when there is nothing to show
 * (the Home layouts use absolute positions, so toggling it never moves anything else).
 */
class GlanceCard(context: Context) : LinearLayout(context) {
    private val c = AstaTheme.colors
    private val icon = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
    private val title = TextView(context).apply {
        textSize = AstaTheme.text.glance
        typeface = Fonts.medium(context)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        includeFontPadding = false
    }
    private val meta = TextView(context).apply {
        textSize = AstaTheme.text.meta
        typeface = Fonts.regular(context)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        includeFontPadding = false
    }
    private val progress = ProgressStrip(context)
    private val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val padH = ViewKit.px(context, 20f) // brief 2.7: padding 20 (h) / 16 (v); v trimmed to fit 88 dp
        val padV = ViewKit.px(context, 6f)
        setPadding(padH, padV, padH, padV)
        val iconSize = ViewKit.px(context, 28f)
        addView(icon, LinearLayout.LayoutParams(iconSize, iconSize).also { it.rightMargin = ViewKit.px(context, 12f) })
        column.addView(title, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        column.addView(meta, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        column.addView(
            progress,
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, ViewKit.px(context, 6f)).also {
                it.topMargin = ViewKit.px(context, 4f)
            },
        )
        addView(column, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        visibility = View.GONE
    }

    /** Null -> hidden. */
    fun bind(content: GlanceContent?) {
        if (content == null) {
            visibility = View.GONE
            return
        }
        val (fill, line, text) = when (content.urgency) {
            Urgency.U0 -> Triple(c.u0Fill, c.u0Line, c.u0Text)
            Urgency.U1 -> Triple(c.u1Fill, c.u1Line, c.u1Text)
            Urgency.U2 -> Triple(c.u2Fill, c.u2Line, c.u2Text)
            Urgency.SUCCESS -> Triple(c.successFill, c.successLine, c.successText)
        }
        background = GradientDrawable().apply {
            setColor(fill)
            cornerRadius = ViewKit.px(context, AstaTheme.grid.radiusCardDp.toFloat()).toFloat()
            // Brief 2.7: no shadow, 1 dp contour in line.subtle; the urgency colour lives in fill + icon.
            setStroke(ViewKit.px(context, 1f), c.lineSubtle)
        }
        icon.setImageResource(ViewKit.iconRes(context, content.icon))
        icon.setColorFilter(line)
        title.text = content.text
        title.setTextColor(text)
        val m = content.meta
        if (m == null) {
            meta.visibility = View.GONE
        } else {
            meta.visibility = View.VISIBLE
            meta.text = m
            meta.setTextColor(ViewKit.withAlpha(text, 0.8f))
        }
        val p = content.progress
        if (p == null) {
            progress.visibility = View.GONE
        } else {
            progress.visibility = View.VISIBLE
            progress.set(p, line, c.lineSubtle)
        }
        visibility = View.VISIBLE
    }

    internal val titleView: TextView get() = title

    private class ProgressStrip(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()
        private var fraction = 0f
        private var fillColor = 0
        private var trackColor = 0

        fun set(fraction: Float, fill: Int, track: Int) {
            this.fraction = fraction.coerceIn(0f, 1f)
            fillColor = fill
            trackColor = track
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val h = height.toFloat()
            val r = h / 2f
            paint.color = trackColor
            rect.set(0f, 0f, width.toFloat(), h)
            canvas.drawRoundRect(rect, r, r, paint)
            if (fraction > 0f) {
                paint.color = fillColor
                rect.set(0f, 0f, maxOf(h, width * fraction), h)
                canvas.drawRoundRect(rect, r, r, paint)
            }
        }
    }
}
