package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.avatar.AvatarView
import ai.muse.gadgeteverywhere.asta.layout.AstaLayout
import ai.muse.gadgeteverywhere.asta.layout.RectDp
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

/**
 * One generation of the Home view tree (rebuilt on rotation / insets change). Tree:
 *
 *   root (owned by the controller; background = day/night colour)
 *   |- contentRoot            pixel-shifted as a whole
 *   |   |- dayLayer           status bar, clock, date, glance, edge hints
 *   |   |- nightLayer         night clock
 *   |   |- avatar             (shared AvatarView, re-parented per build)
 *   |   `- overlayLayer       Listening / Thinking / Speaking / Card / Error parts
 *   |- strip                  listening light strip on the bottom edge (not shifted: it moves)
 *   |- screenLayer            B-F and Frame (ScreenHost), pixel-shifted with the content
 *   |- dim                    software dimming layer (black, alpha 0..0.5)
 *   `- privacy                top-most, never hidden (also above screens)
 *
 * Everything in a layer is positioned absolutely (margins from [AstaLayout]), so showing or
 * hiding one element can never move another (Review: avatar must not jump when glance toggles).
 */
internal class HomeViews(val ctx: Context, val layout: AstaLayout, val avatar: AvatarView) {
    val contentRoot = FrameLayout(ctx)
    val dayLayer = FrameLayout(ctx)
    val nightLayer = FrameLayout(ctx)
    val statusBar = StatusBar(ctx)
    val hints = EdgeHints(ctx)
    val clock = ClockView(ctx)
    val date = TextView(ctx)
    val glance = GlanceCard(ctx)
    val nightClock = ClockView(ctx)
    val dim = View(ctx)
    val privacy = PrivacyIndicator(ctx)

    // Overlays (task 15) and screens (task 14).
    val overlayLayer = FrameLayout(ctx)
    val screenLayer = FrameLayout(ctx)
    val strip = ListeningStrip(ctx)
    val miniClock = ClockView(ctx)
    val overlayLabel: TextView = Kit.text(ctx, AstaTheme.text.title, Fonts.semibold(ctx), AstaTheme.colors.textPrimary, maxLines = 2)
    val cancelButton = Kit.iconButton(ctx, ai.muse.gadgeteverywhere.R.drawable.ic_close, AstaText.CANCEL_LISTENING)

    /** v2 recorder (K9): "Selesai" beside Batal while recording; "Ulang" under a voice error. */
    val doneButton = Kit.iconButton(ctx, ai.muse.gadgeteverywhere.R.drawable.ic_check_circle, AstaText.DONE_RECORDING)
    val retryButton: TextView = Kit.secondaryButton(ctx, AstaText.RETRY_VOICE)
    val arc = ThinkingArc(ctx)
    val caption = CaptionView(ctx, if (layout.kind == ai.muse.gadgeteverywhere.asta.layout.Layout.PORTRAIT) CaptionView.LINES_PORTRAIT else CaptionView.LINES_LANDSCAPE)
    val notice = NoticeCard(ctx)
    var card: CardOverlay? = null

    /** Where the avatar sits in day / night, in dp (night: 120 dp, bottom-right of the safe area). */
    val avatarDay: RectDp = layout.avatarBox
    val avatarNight: RectDp = RectDp(
        layout.bar.r - NIGHT_AVATAR_DP, layout.hintBottom.b - NIGHT_AVATAR_DP,
        layout.bar.r, layout.hintBottom.b,
    )

    /** Absolute FrameLayout params for [r] (dp). */
    fun lp(r: RectDp, gravity: Int = Gravity.TOP or Gravity.START): FrameLayout.LayoutParams =
        FrameLayout.LayoutParams(ViewKit.px(ctx, r.r - r.l), ViewKit.px(ctx, r.b - r.t)).also {
            it.gravity = gravity
            it.leftMargin = ViewKit.px(ctx, r.l)
            it.topMargin = ViewKit.px(ctx, r.t)
        }

    fun avatarParams(night: Boolean): FrameLayout.LayoutParams = lp(if (night) avatarNight else avatarDay)

    /** Style shared by both orientations; the orientation objects only position things. */
    fun styleCommon(clockAlignCenter: Boolean) {
        val c = AstaTheme.colors
        contentRoot.clipChildren = false
        dayLayer.clipChildren = false

        clock.configure(AstaTheme.text.clockHome, c.textPrimary, ViewKit.px(ctx, layout.clock.r - layout.clock.l))
        date.apply {
            textSize = AstaTheme.text.body
            typeface = Fonts.regular(ctx)
            setTextColor(c.textSecondary)
            includeFontPadding = false
            maxLines = 1
            gravity = if (clockAlignCenter) Gravity.CENTER_HORIZONTAL else Gravity.START
        }
        clock.gravity = if (clockAlignCenter) Gravity.CENTER_HORIZONTAL else Gravity.START

        nightClock.configure(AstaTheme.text.clockNight, c.nightClock, ViewKit.px(ctx, layout.bar.r - layout.bar.l))

        dim.setBackgroundColor(Color.BLACK)
        dim.alpha = 0f
        dim.visibility = View.GONE
        dim.isClickable = false

        // Bar: the label may not run into the centre (Inbox) hint.
        val barWidth = layout.bar.r - layout.bar.l
        statusBar.setLeftMaxWidthPx(ViewKit.px(ctx, barWidth / 2f - HINT_CENTER_HALF_DP - 8f))
    }

    /** Wires the layers into [root] in z-order. */
    fun assemble(root: FrameLayout) {
        dayLayer.addView(statusBar)
        dayLayer.addView(clock)
        dayLayer.addView(date)
        dayLayer.addView(glance)
        dayLayer.addView(hints)
        nightLayer.addView(nightClock) // params set by the orientation object (arrange)
        contentRoot.addView(dayLayer, FrameLayout.LayoutParams(-1, -1))
        contentRoot.addView(nightLayer, FrameLayout.LayoutParams(-1, -1))
        contentRoot.addView(avatar)
        placeOverlays()
        contentRoot.addView(overlayLayer, FrameLayout.LayoutParams(-1, -1))
        root.addView(contentRoot, FrameLayout.LayoutParams(-1, -1))
        root.addView(strip, FrameLayout.LayoutParams(-1, ViewKit.px(ctx, StripMath.MAX_DP), Gravity.BOTTOM))
        root.addView(screenLayer, FrameLayout.LayoutParams(-1, -1))
        root.addView(dim, FrameLayout.LayoutParams(-1, -1))
        root.addView(privacy)
    }

    /** Left edge of the landscape card: column 4 (brief: card spans 9 columns, centre-right). */
    val cardLeftDp: Float
        get() = if (layout.kind == ai.muse.gadgeteverywhere.asta.layout.Layout.PORTRAIT) layout.bar.l
        else layout.stage.l + 3 * (COL_DP + AstaTheme.grid.gutterDp)

    /** Card frame: landscape columns 4-12 centred between bar and bottom band; portrait under the stage. */
    fun cardParams(): FrameLayout.LayoutParams {
        val l = layout
        val portrait = l.kind == ai.muse.gadgeteverywhere.asta.layout.Layout.PORTRAIT
        val left = cardLeftDp
        return FrameLayout.LayoutParams(ViewKit.px(ctx, l.bar.r - left), FrameLayout.LayoutParams.WRAP_CONTENT).also {
            it.leftMargin = ViewKit.px(ctx, left)
            if (portrait) {
                it.gravity = Gravity.TOP or Gravity.START
                it.topMargin = ViewKit.px(ctx, l.stage.b)
            } else {
                it.gravity = Gravity.CENTER_VERTICAL or Gravity.START
                it.topMargin = ViewKit.px(ctx, l.bar.b + 8f)
                it.bottomMargin = ViewKit.px(ctx, l.heightDp - l.hintBottom.b)
            }
        }
    }

    /**
     * Overlay parts, positioned once per build (DESIGN-BRIEF 2.4 Overlay table, 6.2 portrait):
     * label / notice in the glance slot, small 28 sp clock in the rail corner (landscape) or the
     * top bar centre (portrait), caption panel in the rail / under the avatar, cancel button at
     * the rail bottom / bottom centre, thinking arc over the avatar box.
     */
    private fun placeOverlays() {
        val l = layout
        val c = AstaTheme.colors
        val portrait = l.kind == ai.muse.gadgeteverywhere.asta.layout.Layout.PORTRAIT
        overlayLayer.clipChildren = false

        overlayLabel.gravity = (if (portrait) Gravity.CENTER_HORIZONTAL else Gravity.START) or Gravity.CENTER_VERTICAL
        overlayLayer.addView(overlayLabel, lp(l.glance))

        notice.layoutParams = FrameLayout.LayoutParams(ViewKit.px(ctx, l.glance.r - l.glance.l), FrameLayout.LayoutParams.WRAP_CONTENT).also {
            it.leftMargin = ViewKit.px(ctx, l.glance.l)
            it.topMargin = ViewKit.px(ctx, l.glance.t)
        }
        overlayLayer.addView(notice)

        miniClock.configure(MINI_CLOCK_SP, c.textPrimary, 0)
        val mini = if (portrait) l.bar else RectDp(l.clock.l, l.clock.t, l.clock.r, l.clock.t + 40f)
        miniClock.gravity = (if (portrait) Gravity.CENTER_HORIZONTAL else Gravity.END) or Gravity.CENTER_VERTICAL
        overlayLayer.addView(miniClock, lp(mini))

        val capTop = if (portrait) l.clock.t else l.clock.t + 48f
        val capBottom = if (portrait) l.hintBottom.t else (l.rail?.b ?: l.hintBottom.t)
        overlayLayer.addView(caption, lp(RectDp(l.clock.l, capTop, l.clock.r, capBottom)))

        val b = Kit.BUTTON_DP
        val cancel = if (portrait) {
            val cx = (l.bar.l + l.bar.r) / 2f
            RectDp(cx - b / 2f, l.hintBottom.b - b, cx + b / 2f, l.hintBottom.b)
        } else {
            val railB = l.rail?.b ?: l.hintBottom.t
            RectDp(l.clock.l, railB - b, l.clock.l + b, railB)
        }
        overlayLayer.addView(cancelButton, lp(cancel))
        val gap = 16f
        overlayLayer.addView(doneButton, lp(RectDp(cancel.r + gap, cancel.t, cancel.r + gap + b, cancel.b)))
        overlayLayer.addView(retryButton, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, ViewKit.px(ctx, b)).also {
            it.gravity = Gravity.TOP or Gravity.START
            it.leftMargin = ViewKit.px(ctx, if (portrait) l.bar.l else cancel.l)
            it.topMargin = ViewKit.px(ctx, cancel.t)
        })

        overlayLayer.addView(arc, lp(l.avatarBox))

        for (v in listOf(overlayLabel, notice, miniClock, caption, cancelButton, doneButton, retryButton, arc)) v.visibility = View.GONE
        strip.visibility = View.GONE
    }

    companion object {
        const val NIGHT_AVATAR_DP = 120f
        const val MINI_CLOCK_SP = 28f
        private const val COL_DP = 46f

        /** Half the widest centre hint ("Inbox" + chevron + badge), used to cap the left label. */
        const val HINT_CENTER_HALF_DP = 52f
    }
}
