package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.DeviceBridge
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
import android.widget.TextView
import java.time.ZonedDateTime

/**
 * Frame screen shell A'' (spec screen-navigation): small 56 sp clock bottom-left and an honest
 * state - "Belum ada foto" when `workspace/asta/frame/` holds no photo. v1 never shows a
 * slideshow nor a peeking avatar; any tap returns to Settings. Follows night (red only),
 * rotation and pixel shift (it lives in the shifted screen layer).
 */
internal class FrameScreen(
    private val ctx: Context,
    private val layout: AstaLayout,
    private val clock24: () -> Boolean,
    private val onExit: () -> Unit,
) : ScreenPage {
    private val c = AstaTheme.colors
    private val root = FrameLayout(ctx)
    private val icon = ImageView(ctx).apply {
        setImageResource(R.drawable.ic_photo_camera)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val title: TextView = Kit.text(ctx, AstaTheme.text.title, Fonts.semibold(ctx), c.textSecondary, maxLines = 2)
    private val meta: TextView = Kit.text(ctx, AstaTheme.text.meta, Fonts.regular(ctx), c.textTertiary, maxLines = 2)
    private val clock = ClockView(ctx)

    override val view: View = root

    init {
        root.isClickable = true
        root.setOnClickListener { onExit() }
        val count = countPhotos(ctx)
        title.text = if (count == 0) AstaText.FRAME_EMPTY else "$count foto tersimpan"
        meta.text = if (count == 0) AstaText.FRAME_EMPTY_META else "Tampilan foto hadir di versi berikutnya · ketuk untuk kembali"
        title.gravity = Gravity.CENTER_HORIZONTAL
        meta.gravity = Gravity.CENTER_HORIZONTAL

        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val s = ViewKit.px(ctx, 48f)
        column.addView(icon, LinearLayout.LayoutParams(s, s))
        column.addView(title, LinearLayout.LayoutParams(-2, -2).also { it.topMargin = ViewKit.px(ctx, 16f) })
        column.addView(meta, LinearLayout.LayoutParams(-2, -2).also { it.topMargin = ViewKit.px(ctx, 8f) })
        root.addView(column, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER).also {
            it.leftMargin = ViewKit.px(ctx, layout.bar.l)
            it.rightMargin = ViewKit.px(ctx, layout.widthDp - layout.bar.r)
        })

        clock.configure(CLOCK_SP, c.textPrimary, 0)
        clock.gravity = Gravity.START
        root.addView(clock, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).also {
            it.leftMargin = ViewKit.px(ctx, layout.bar.l)
            it.bottomMargin = ViewKit.px(ctx, layout.heightDp - layout.hintBottom.b)
        })
        onMinute(ZonedDateTime.now())
        setNight(false)
    }

    override fun onMinute(now: ZonedDateTime) {
        clock.setClockText(HomeText.time(now.hour, now.minute, clock24()))
    }

    override fun setNight(night: Boolean) {
        root.setBackgroundColor(if (night) c.nightBg else c.bgBase)
        clock.setTextColor(if (night) c.nightClock else c.textPrimary)
        val second = if (night) c.nightSecondary else c.textSecondary
        title.setTextColor(second)
        meta.setTextColor(if (night) c.nightSecondary else c.textTertiary)
        icon.setColorFilter(if (night) c.nightSecondary else c.textTertiary)
    }

    companion object {
        const val CLOCK_SP = 56f
        private val PHOTO_EXT = setOf("jpg", "jpeg", "png", "webp")

        /** Photos directly in workspace/asta/frame (dotfiles = partial writes, ignored). */
        fun countPhotos(ctx: Context): Int = try {
            DeviceBridge.workspaceFile(ctx, "asta/frame").listFiles()
                ?.count { it.isFile && !it.name.startsWith(".") && it.extension.lowercase() in PHOTO_EXT } ?: 0
        } catch (_: Exception) {
            0
        }
    }
}
