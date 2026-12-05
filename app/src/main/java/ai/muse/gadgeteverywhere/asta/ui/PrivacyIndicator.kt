package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.R
import ai.muse.gadgeteverywhere.asta.layout.AstaLayout
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout

/**
 * Mic / camera privacy indicator (K9): dot + icon at the top-left of the safe area (the bar's
 * left edge, which already includes the cutout inset). It lives in its own top-most layer of the
 * Home root, is never hidden by night mode, overlays or rotation, and ignores touches.
 * Visibility changes are immediate (no animation) so it is present on the first frame.
 */
class PrivacyIndicator(context: Context) : LinearLayout(context) {
    private val c = AstaTheme.colors
    private val dot = ViewKit.dot(context, 10f, c.privacyMic)
    private val icon: ImageView = ViewKit.icon(context, R.drawable.ic_mic, 20f, c.privacyMic)
    private var mic = false
    private var camera = false
    private var recording = false

    /** v2 recorder (K9): duration counter beside the badge, tabular digits. */
    private val elapsed: android.widget.TextView = Kit.text(context, AstaTheme.text.meta, Fonts.medium(context), c.accentRed).apply {
        Fonts.applyTnum(this)
        visibility = View.GONE
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        isClickable = false
        val dotLp = dot.layoutParams as LinearLayout.LayoutParams
        dotLp.rightMargin = ViewKit.px(context, 6f)
        addView(dot, dotLp)
        addView(icon)
        addView(elapsed, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).also { it.leftMargin = ViewKit.px(context, 8f) })
        visibility = View.GONE
        contentDescription = "Mikrofon aktif"
    }

    fun setMic(on: Boolean) {
        mic = on
        refresh()
    }

    /**
     * v2 cloud recording (audio leaves the device): red badge + duration counter [text]
     * ("0:00" from the first frame); null = back to the v1 look.
     */
    fun setRecording(text: String?) {
        recording = text != null
        elapsed.text = text ?: ""
        elapsed.visibility = if (recording) View.VISIBLE else View.GONE
        refresh()
    }

    fun setCamera(on: Boolean) {
        camera = on
        refresh()
    }

    val isActive: Boolean get() = mic || camera

    /** Fixed position from [layout]: bar left/top (dp), bar height. */
    fun place(layout: AstaLayout): FrameLayout.LayoutParams {
        val lp = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            ViewKit.px(context, layout.bar.b - layout.bar.t),
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.leftMargin = ViewKit.px(context, layout.bar.l)
        lp.topMargin = ViewKit.px(context, layout.bar.t)
        return lp
    }

    private fun refresh() {
        val color = if (mic && recording) c.accentRed else if (mic) c.privacyMic else c.privacyCamera
        (dot.background as android.graphics.drawable.GradientDrawable).setColor(color)
        icon.setImageResource(if (mic) R.drawable.ic_mic else R.drawable.ic_photo_camera)
        icon.setColorFilter(color)
        contentDescription = if (mic && recording) "Merekam suara ${elapsed.text}" else if (mic) "Mikrofon aktif" else "Kamera aktif"
        visibility = if (isActive) View.VISIBLE else View.GONE
    }
}
