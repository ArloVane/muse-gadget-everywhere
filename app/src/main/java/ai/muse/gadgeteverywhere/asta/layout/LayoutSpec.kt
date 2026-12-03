package ai.muse.gadgeteverywhere.asta.layout

import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import kotlin.math.max
import kotlin.math.min

/** Insets in dp. */
data class Insets(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** Rectangle in dp, screen coordinates (l/t inclusive, r/b exclusive). */
data class RectDp(val l: Float, val t: Float, val r: Float, val b: Float)

enum class Layout { LANDSCAPE, PORTRAIT }

/**
 * Zones of the Home screen (DESIGN-BRIEF 2.1 landscape, 6.1 portrait), all in dp.
 * [widthDp]/[heightDp] are the screen size the layout was computed for (needed by GestureRouter).
 * [contentWidthDp] is the nominal grid width (screen width minus the two base margins), i.e.
 * 737 on 817 dp landscape and 345 on 393 dp portrait; cutout insets move zones, they do not
 * change this number.
 */
data class AstaLayout(
    val kind: Layout,
    val bar: RectDp,
    val stage: RectDp,
    val rail: RectDp?,
    val clock: RectDp,
    val date: RectDp,
    val glance: RectDp,
    val hintTop: RectDp,
    val hintBottom: RectDp,
    val avatarBox: RectDp,
    val contentWidthDp: Float,
    val widthDp: Float,
    val heightDp: Float,
)

object LayoutSpec {
    private const val COL_DP = 46f
    private const val BAR_H = 32f
    private const val HINT_H = 24f
    private const val CLOCK_H = 120f
    private const val DATE_H = 32f
    private const val GLANCE_H = 104f
    private const val GLANCE_H_LANDSCAPE = 88f
    private const val AVATAR_PORTRAIT = 320f
    private const val AVATAR_LANDSCAPE_MAX = 300f
    private const val PORTRAIT_STAGE_H = 352f
    private const val PORTRAIT_AVATAR_FOOT = 16f

    fun compute(widthDp: Float, heightDp: Float, cutout: Insets, gestureInsets: Insets): AstaLayout {
        val g = AstaTheme.grid
        val gutter = g.gutterDp.toFloat()
        val kind = if (heightDp > widthDp) Layout.PORTRAIT else Layout.LANDSCAPE
        val baseH = (if (kind == Layout.PORTRAIT) g.marginHPortraitDp else g.marginHLandscapeDp).toFloat()
        val mV = g.marginVDp.toFloat()

        val left = baseH + cutout.left
        val right = widthDp - baseH - cutout.right
        val marginTop = mV + cutout.top
        val marginBottom = mV + cutout.bottom
        val contentWidth = widthDp - 2f * baseH

        val bar = RectDp(left, marginTop, right, marginTop + BAR_H)
        // The bottom hint band sits above the system gesture inset.
        val hintBottomB = min(heightDp - marginBottom, heightDp - gestureInsets.bottom)
        val hintBottom = RectDp(left, hintBottomB - HINT_H, right, hintBottomB)

        return if (kind == Layout.PORTRAIT) {
            val stage = RectDp(left, bar.b, right, bar.b + PORTRAIT_STAGE_H)
            val cx = (left + right) / 2f
            val avBottom = stage.b - PORTRAIT_AVATAR_FOOT
            val avatar = RectDp(
                cx - AVATAR_PORTRAIT / 2f, avBottom - AVATAR_PORTRAIT,
                cx + AVATAR_PORTRAIT / 2f, avBottom,
            )
            val clockT = stage.b + 24f
            val clock = RectDp(left, clockT, right, clockT + CLOCK_H)
            val date = RectDp(left, clock.b, right, clock.b + DATE_H)
            val glanceT = date.b + 24f
            val glance = RectDp(left, glanceT, right, glanceT + GLANCE_H)
            AstaLayout(kind, bar, stage, null, clock, date, glance, bar, hintBottom, avatar,
                contentWidth, widthDp, heightDp)
        } else {
            // Stage = columns 1-7 (fixed width); rail = columns 8-12, right-aligned and
            // shrunk (never overlapping the stage) when a cutout eats into the row.
            val stageW = 7 * COL_DP + 6 * gutter
            val railW = 5 * COL_DP + 4 * gutter
            val stageTop = bar.b
            val stageBottom = hintBottom.t
            val stage = RectDp(left, stageTop, left + stageW, stageBottom)
            val railL = min(max(right - railW, stage.r + gutter), right)
            val rail = RectDp(railL, bar.b, right, hintBottom.t)
            val clockT = bar.b + 8f
            val clock = RectDp(railL, clockT, right, clockT + CLOCK_H)
            val date = RectDp(railL, clock.b, right, clock.b + DATE_H)
            val glanceT = date.b + 16f
            val glance = RectDp(railL, glanceT, right, glanceT + GLANCE_H_LANDSCAPE)
            val side = min(AVATAR_LANDSCAPE_MAX, min(stage.r - stage.l, stage.b - stage.t))
            val cx = (stage.l + stage.r) / 2f
            // Feet anchored to the stage baseline (spec home-screen: 24 dp from the bottom
            // edge = the bottom hint band), horizontally centred in the stage.
            val avatar = RectDp(cx - side / 2f, stage.b - side, cx + side / 2f, stage.b)
            AstaLayout(kind, bar, stage, rail, clock, date, glance, bar, hintBottom, avatar,
                contentWidth, widthDp, heightDp)
        }
    }
}
