package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.R
import ai.muse.gadgeteverywhere.asta.layout.AstaLayout
import ai.muse.gadgeteverywhere.asta.layout.RectDp
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Four edge hints (top = Inbox in the bar centre; bottom band = Hari Ini, Alat, Rumah). Chevron
 * 20 dp + 16 sp label, 40% opacity as a whole. Purely visual: never intercepts touches. The owner
 * decides when to [show] (touch) and [hide] (10 s without interaction).
 */
class EdgeHints(context: Context) : FrameLayout(context) {

    private val inbox = Hint(context, R.drawable.ic_expand_more, HomeText.HINT_INBOX, iconFirst = true, badge = true)
    private val today = Hint(context, R.drawable.ic_chevron_left, HomeText.HINT_TODAY, iconFirst = true, badge = false)
    private val tools = Hint(context, R.drawable.ic_expand_less, HomeText.HINT_TOOLS, iconFirst = true, badge = false)
    private val homeMedia = Hint(context, R.drawable.ic_chevron_right, HomeText.HINT_HOME_MEDIA, iconFirst = false, badge = false)

    private var shown = true

    init {
        isClickable = false
        alpha = SHOWN_ALPHA
    }

    /** Positions the four hints from [layout] (all in dp) inside a parent of the layout's size. */
    fun place(layout: AstaLayout) {
        removeAllViews()
        val widthPx = ViewKit.px(context, layout.widthDp)
        add(inbox, layout.hintTop, widthPx, Gravity.CENTER_HORIZONTAL)
        add(today, layout.hintBottom, widthPx, Gravity.START)
        add(tools, layout.hintBottom, widthPx, Gravity.CENTER_HORIZONTAL)
        add(homeMedia, layout.hintBottom, widthPx, Gravity.END)
    }

    private fun add(h: Hint, r: RectDp, parentWidthPx: Int, hGravity: Int) {
        val lp = LayoutParams(LayoutParams.WRAP_CONTENT, ViewKit.px(context, r.b - r.t))
        lp.gravity = Gravity.TOP or hGravity
        lp.leftMargin = ViewKit.px(context, r.l)
        lp.rightMargin = (parentWidthPx - ViewKit.px(context, r.r)).coerceAtLeast(0)
        lp.topMargin = ViewKit.px(context, r.t)
        addView(h, lp)
    }

    /** Badge with the Inbox count; hidden when [count] <= 0 (always the case in v1). */
    fun setInboxCount(count: Int) = inbox.setBadge(count)

    /** True while the hints are meant to be visible (not faded out). */
    val hintsVisible: Boolean get() = shown

    fun show() {
        shown = true
        animate().cancel()
        visibility = View.VISIBLE
        alpha = SHOWN_ALPHA
    }

    fun hide() {
        if (!shown) return
        shown = false
        animate().cancel()
        animate().alpha(0f).setDuration(AstaTheme.motion.crossfadeMs.toLong()).withEndAction {
            if (!shown) visibility = View.INVISIBLE
        }
    }

    /** Stops a running fade (onStop / rotate). */
    fun cancelAnimation() {
        animate().cancel()
        if (!shown) {
            alpha = 0f
            visibility = View.INVISIBLE
        }
    }

    /**
     * Hides the top (Inbox) hint and/or the bottom row while an overlay or the Offline chip uses
     * that band; the gestures themselves keep working.
     */
    fun suppress(top: Boolean, bottom: Boolean) {
        inbox.visibility = if (top) View.INVISIBLE else View.VISIBLE
        val b = if (bottom) View.INVISIBLE else View.VISIBLE
        today.visibility = b
        tools.visibility = b
        homeMedia.visibility = b
    }

    internal val topHint: View get() = inbox
    internal val badgeView: View get() = inbox.badgeView

    private class Hint(
        context: Context,
        iconRes: Int,
        text: String,
        iconFirst: Boolean,
        badge: Boolean,
    ) : LinearLayout(context) {
        private val c = AstaTheme.colors
        val badgeView: TextView = TextView(context).apply {
            textSize = 14f
            typeface = Fonts.semibold(context)
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(c.bgBase)
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c.accentGold)
            }
            visibility = View.GONE
        }
        private val hasBadge = badge

        init {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val icon = ViewKit.icon(context, iconRes, 20f, c.textSecondary)
            val label = TextView(context).apply {
                this.text = text
                textSize = AstaTheme.text.labelCaps
                typeface = Fonts.medium(context)
                includeFontPadding = false
                maxLines = 1
                setTextColor(c.textSecondary)
            }
            val gap = ViewKit.px(context, 4f)
            val labelLp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            if (iconFirst) {
                addView(icon)
                labelLp.leftMargin = gap
                addView(label, labelLp)
            } else {
                addView(label, labelLp)
                (icon.layoutParams as LinearLayout.LayoutParams).leftMargin = gap
                addView(icon)
            }
            if (badge) {
                val size = ViewKit.px(context, 20f)
                val blp = LinearLayout.LayoutParams(size, size)
                blp.leftMargin = gap * 2
                addView(badgeView, blp)
            }
        }

        fun setBadge(count: Int) {
            if (!hasBadge) return
            if (count > 0) {
                badgeView.text = if (count > 99) "99" else count.toString()
                badgeView.visibility = View.VISIBLE
            } else {
                badgeView.visibility = View.GONE
            }
        }
    }

    companion object {
        const val SHOWN_ALPHA = 0.4f
    }
}
