package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.R
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 32 dp status bar: state indicator (10 dp dot + 16 sp label) on the left, the Inbox edge hint is
 * drawn centred over it by [EdgeHints], settings gear on the right. The label is capped so it can
 * never run into the centre hint; a long name is ellipsized, never wrapped.
 */
class StatusBar(context: Context) : LinearLayout(context) {

    enum class Kind { NONE, NAME, THINKING, OFFLINE, ERROR }

    private val c = AstaTheme.colors
    private val handler = Handler(Looper.getMainLooper())

    private val dot = ViewKit.dot(context, 10f, c.accentGold)
    private val label = TextView(context).apply {
        textSize = AstaTheme.text.labelCaps
        typeface = Fonts.medium(context)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        includeFontPadding = false
        setTextColor(c.textTertiary)
    }
    private val left = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
    }
    private val gear = ImageView(context).apply {
        setImageResource(R.drawable.ic_settings)
        setColorFilter(c.textSecondary)
        alpha = 0.4f
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        val pad = ViewKit.px(context, 6f)
        setPadding(pad, pad, pad, pad)
        contentDescription = "Pengaturan"
    }

    // Declared before init: setIndicator (called from init) reads it.
    private val offlineChip = OfflineChip(context).apply { visibility = View.GONE }

    /** v2 Guest Mode chip (spec proactive-engine "Mode Tamu"): neutral pill, lock icon, beside the gear. */
    private val guestLabel = TextView(context).apply {
        textSize = AstaTheme.text.labelCaps
        typeface = Fonts.medium(context)
        maxLines = 1
        includeFontPadding = false
        setTextColor(c.textSecondary)
        text = ai.muse.gadgeteverywhere.asta.proactive.ProactiveText.GUEST_CHIP
    }
    private val guestChip = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val pad = ViewKit.px(context, 12f)
        setPadding(pad, 0, pad, 0)
        background = Kit.pill(context, c.bgSurface1, c.lineSubtle)
        val icon = ImageView(context).apply {
            setImageResource(R.drawable.ic_lock)
            setColorFilter(c.textSecondary)
        }
        val s = ViewKit.px(context, 20f)
        addView(icon, LayoutParams(s, s).also { it.rightMargin = ViewKit.px(context, 4f) })
        addView(guestLabel, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        contentDescription = ai.muse.gadgeteverywhere.asta.proactive.ProactiveText.GUEST_CHIP
        visibility = View.GONE
    }

    /** Called when the bar is held for [HOLD_MS] (null = disabled; the control panel lives in Settings). */
    var onHold: (() -> Unit)? = null

    /** Settings gear tap; wired by the settings task (null = no-op). */
    var onSettings: (() -> Unit)? = null

    private var downX = 0f
    private var downY = 0f
    private var holdFired = false
    private val holdRunnable = Runnable {
        holdFired = true
        onHold?.invoke()
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isClickable = true
        val dotLp = dot.layoutParams as LinearLayout.LayoutParams
        dotLp.rightMargin = ViewKit.px(context, 8f)
        left.addView(dot, dotLp)
        left.addView(label, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        addView(left, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
        addView(guestChip, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT)
            .also { it.rightMargin = ViewKit.px(context, 8f) })
        addView(gear, LinearLayout.LayoutParams(ViewKit.px(context, 40f), ViewKit.px(context, 32f)))
        setIndicator(Kind.NONE, "")
    }

    /** Caps the width of the state label (px, including the dot) so it stays clear of the centre hint. */
    fun setLeftMaxWidthPx(px: Int) {
        label.maxWidth = (px - ViewKit.px(context, 18f)).coerceAtLeast(0)
    }

    /**
     * Offline chip ([text] non-null) replaces the dot + label until reconnected (spec overlays).
     * [maxWidthPx] caps the chip; the caller widens it when the centre hint is suppressed.
     */
    fun setOffline(text: String?, maxWidthPx: Int) {
        if (offlineChip.parent == null) {
            left.addView(offlineChip, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT,
            ))
        }
        if (text == null) {
            offlineChip.visibility = View.GONE
            return
        }
        offlineChip.setText(text)
        offlineChip.labelView.maxWidth = (maxWidthPx - ViewKit.px(context, 48f)).coerceAtLeast(0)
        offlineChip.visibility = View.VISIBLE
        dot.visibility = View.GONE
        label.visibility = View.GONE
        left.visibility = View.VISIBLE
    }

    internal val offlineChipView: OfflineChip get() = offlineChip

    /** v2: Guest Mode chip on/off (shown in ≤ 1 s: Home calls this on every settings change). */
    fun setGuest(on: Boolean) {
        guestChip.visibility = if (on) View.VISIBLE else View.GONE
    }

    internal val guestChipView: View get() = guestChip

    fun setIndicator(kind: Kind, name: String) {
        if (offlineChip.visibility == View.VISIBLE) return // the chip says it all
        label.visibility = View.VISIBLE
        when (kind) {
            Kind.NONE -> left.visibility = View.INVISIBLE
            Kind.NAME -> show(null, name, c.textTertiary)
            Kind.THINKING -> show(c.accentGold, HomeText.STATE_THINKING, c.textSecondary)
            Kind.OFFLINE -> show(c.u1Line, HomeText.STATE_OFFLINE, c.textSecondary)
            Kind.ERROR -> show(c.accentRed, HomeText.STATE_ERROR, c.textSecondary)
        }
    }

    internal val labelView: TextView get() = label
    internal val leftCluster: View get() = left

    private fun show(dotColor: Int?, text: String, textColor: Int) {
        left.visibility = View.VISIBLE
        label.text = text
        label.setTextColor(textColor)
        if (dotColor == null) {
            dot.visibility = View.GONE
        } else {
            dot.visibility = View.VISIBLE
            (dot.background as GradientDrawable).setColor(dotColor)
        }
    }

    /** Cancels a pending hold (activity stop / detach). */
    fun cancelHold() {
        handler.removeCallbacks(holdRunnable)
    }

    override fun onDetachedFromWindow() {
        cancelHold()
        super.onDetachedFromWindow()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                holdFired = false
                handler.removeCallbacks(holdRunnable)
                if (onHold != null) handler.postDelayed(holdRunnable, HOLD_MS)
            }
            MotionEvent.ACTION_MOVE -> {
                val slop = ViewConfiguration.get(context).scaledTouchSlop
                if (Math.abs(event.x - downX) > slop || Math.abs(event.y - downY) > slop) cancelHold()
            }
            MotionEvent.ACTION_UP -> {
                cancelHold()
                val onGear = event.x >= width - gear.width
                if (!holdFired && onGear) onSettings?.invoke()
            }
            MotionEvent.ACTION_CANCEL -> cancelHold()
        }
        return true
    }

    companion object {
        const val HOLD_MS = 2000L
    }
}
