package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.R
import ai.muse.gadgeteverywhere.asta.session.ErrorCause
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** One true sentence for the error overlay (spec overlays), named with the current nickname. */
object ErrorText {
    fun forCause(cause: ErrorCause, name: String): String = when (cause) {
        ErrorCause.MISHEARD -> AstaText.errorMisheard(name)
        ErrorCause.PERMISSION -> AstaText.errorPermission(name)
        ErrorCause.NO_RECOGNIZER -> AstaText.ERROR_NO_RECOGNIZER
        ErrorCause.SPEECH_OUTPUT -> AstaText.errorSpeech(name)
        ErrorCause.OFFLINE -> AstaText.OFFLINE_FULL
    }
}

/**
 * Card with an urgency ribbon in the glance slot: red (U2) for the Error overlay ("kartu berpita
 * merah", 8 s) and amber (U1) for the portrait Offline sentence. Radius 28, 6 dp left ribbon,
 * 1 dp line.subtle contour, no shadow, 28 dp icon, 22 sp text (max 3 lines).
 */
class NoticeCard(context: Context) : LinearLayout(context) {
    enum class Tone { RED, AMBER }

    private val c = AstaTheme.colors
    private val ribbon = View(context)
    private val icon = ImageView(context).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
    private val label: TextView = Kit.text(context, AstaTheme.text.body, Fonts.medium(context), c.u2Text, maxLines = 3)

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        clipToOutline = true
        addView(ribbon, LayoutParams(ViewKit.px(context, 6f), LayoutParams.MATCH_PARENT))
        val s = ViewKit.px(context, 28f)
        addView(icon, LayoutParams(s, s).also {
            it.leftMargin = ViewKit.px(context, 16f)
            it.rightMargin = ViewKit.px(context, 12f)
        })
        addView(label, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).also {
            it.topMargin = ViewKit.px(context, 16f)
            it.bottomMargin = ViewKit.px(context, 16f)
            it.rightMargin = ViewKit.px(context, 20f)
        })
        minimumHeight = ViewKit.px(context, 88f)
        bind(Tone.RED, "")
        visibility = View.GONE
    }

    fun bind(tone: Tone, text: String) {
        val (fill, line, ink, iconRes) = when (tone) {
            Tone.RED -> Quad(c.u2Fill, c.u2Line, c.u2Text, R.drawable.ic_warning)
            Tone.AMBER -> Quad(c.u1Fill, c.u1Line, c.u1Text, R.drawable.ic_wifi_off)
        }
        background = Kit.round(context, fill, AstaTheme.grid.radiusCardDp.toFloat(), c.lineSubtle)
        ribbon.setBackgroundColor(line)
        icon.setImageResource(iconRes)
        icon.setColorFilter(line)
        label.setTextColor(ink)
        label.text = text
        contentDescription = text
    }

    internal val textView: TextView get() = label

    private data class Quad(val fill: Int, val line: Int, val ink: Int, val icon: Int)
}
