package ai.muse.gadgeteverywhere.asta.ui

import android.view.Gravity
import android.widget.FrameLayout

/**
 * Landscape Home (DESIGN-BRIEF 2.4): avatar in stage columns 1-7, clock / date / glance in the
 * rail (columns 8-12), status bar on top, edge hints in the bottom band. Night (A'): one centred
 * clock line; the avatar goes to the bottom-right (see [HomeViews.avatarNight]).
 */
internal object HomeLayoutLandscape {
    fun arrange(v: HomeViews) {
        val l = v.layout
        v.styleCommon(clockAlignCenter = false)

        v.statusBar.layoutParams = v.lp(l.bar)
        v.clock.layoutParams = v.lp(l.clock)
        v.date.layoutParams = v.lp(l.date)
        v.glance.layoutParams = v.lp(l.glance)
        v.hints.layoutParams = FrameLayout.LayoutParams(-1, -1)
        v.hints.place(l)

        // Night: single line centred in the safe area (bar left/right, bar top .. bottom hint band).
        val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        lp.gravity = Gravity.CENTER_HORIZONTAL or Gravity.CENTER_VERTICAL
        lp.leftMargin = ViewKit.px(v.ctx, l.bar.l)
        lp.rightMargin = ViewKit.px(v.ctx, l.widthDp - l.bar.r)
        lp.topMargin = ViewKit.px(v.ctx, l.bar.t)
        lp.bottomMargin = ViewKit.px(v.ctx, l.heightDp - l.hintBottom.b)
        v.nightClock.layoutParams = lp

        v.privacy.layoutParams = v.privacy.place(l)
    }

    /** Night clock text for this orientation. */
    fun nightText(hour: Int, minute: Int, clock24: Boolean): String = HomeText.time(hour, minute, clock24)
}
