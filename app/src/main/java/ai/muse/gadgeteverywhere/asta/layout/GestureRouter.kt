package ai.muse.gadgeteverywhere.asta.layout

import kotlin.math.abs
import kotlin.math.max

enum class AstaScreen { HOME, INBOX, TODAY, HOME_MEDIA, TOOLS, SETTINGS, FRAME }

/**
 * Pure gesture routing (screen-navigation spec). Returns the target screen or null (ignore).
 * Horizontal swipes start >= 32 dp from the edge; pull-down starts in the Inbox hint band (bar);
 * swipe-up starts in the bottom hint band; nothing starts inside the system gesture insets.
 * B-E only ever go back to HOME (no side-to-side).
 */
object GestureRouter {
    const val MIN_DISTANCE_DP = 80f
    const val EDGE_DP = 32f

    fun decide(
        screen: AstaScreen,
        startX: Float,
        startY: Float,
        dx: Float,
        dy: Float,
        layout: AstaLayout,
        gestureInsets: Insets,
    ): AstaScreen? {
        if (max(abs(dx), abs(dy)) < MIN_DISTANCE_DP) return null
        if (startX < gestureInsets.left || startX > layout.widthDp - gestureInsets.right) return null
        if (startY < gestureInsets.top || startY > layout.heightDp - gestureInsets.bottom) return null

        return if (abs(dy) > abs(dx)) {
            if (dy > 0f) {
                when (screen) {
                    AstaScreen.HOME -> if (inBand(startY, layout.hintTop)) AstaScreen.INBOX else null
                    AstaScreen.TOOLS -> AstaScreen.HOME
                    else -> null
                }
            } else {
                when (screen) {
                    AstaScreen.HOME -> if (inBand(startY, layout.hintBottom)) AstaScreen.TOOLS else null
                    AstaScreen.INBOX -> AstaScreen.HOME
                    else -> null
                }
            }
        } else {
            if (startX < EDGE_DP || startX > layout.widthDp - EDGE_DP) return null
            if (dx > 0f) {
                when (screen) {
                    AstaScreen.HOME -> AstaScreen.TODAY
                    AstaScreen.HOME_MEDIA -> AstaScreen.HOME
                    else -> null
                }
            } else {
                when (screen) {
                    AstaScreen.HOME -> AstaScreen.HOME_MEDIA
                    AstaScreen.TODAY -> AstaScreen.HOME
                    else -> null
                }
            }
        }
    }

    private fun inBand(y: Float, band: RectDp): Boolean = y >= band.t && y <= band.b
}
