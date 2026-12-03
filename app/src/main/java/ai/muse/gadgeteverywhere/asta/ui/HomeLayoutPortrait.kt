package ai.muse.gadgeteverywhere.asta.ui

import android.view.Gravity
import android.widget.FrameLayout

/**
 * Portrait Home (DESIGN-BRIEF 6.2): vertical stack bar > avatar (320 dp box) > clock > date >
 * glance > hints. Positions come from [ai.muse.gadgeteverywhere.asta.layout.LayoutSpec] and are
 * absolute, so an empty glance leaves the avatar, clock and date exactly where they are.
 * Night (A'): clock stacked hour over minute at 168 sp, block centred at ~37% of the height.
 */
internal object HomeLayoutPortrait {
    /** Vertical centre of the stacked night clock, as a fraction of the screen height (35-40%). */
    const val NIGHT_CLOCK_CENTER = 0.37f

    /** Height of two lines of 168 sp (line height ~1.21 em) in dp, used to centre the block. */
    private const val NIGHT_BLOCK_DP = 2f * 168f * 1.21f

    fun arrange(v: HomeViews) {
        val l = v.layout
        v.styleCommon(clockAlignCenter = true)

        v.statusBar.layoutParams = v.lp(l.bar)
        v.clock.layoutParams = v.lp(l.clock)
        v.date.layoutParams = v.lp(l.date)
        v.glance.layoutParams = v.lp(l.glance)
        v.hints.layoutParams = FrameLayout.LayoutParams(-1, -1)
        v.hints.place(l)

        // Night: stacked clock, never above the safe top.
        val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        lp.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        lp.leftMargin = ViewKit.px(v.ctx, l.bar.l)
        lp.rightMargin = ViewKit.px(v.ctx, l.widthDp - l.bar.r)
        val top = maxOf(l.bar.t, l.heightDp * NIGHT_CLOCK_CENTER - NIGHT_BLOCK_DP / 2f)
        lp.topMargin = ViewKit.px(v.ctx, top)
        v.nightClock.layoutParams = lp

        v.privacy.layoutParams = v.privacy.place(l)
    }

    fun nightText(hour: Int, minute: Int, clock24: Boolean): String = HomeText.timeStacked(hour, minute, clock24)
}
