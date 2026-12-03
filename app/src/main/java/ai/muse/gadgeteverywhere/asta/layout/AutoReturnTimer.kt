package ai.muse.gadgeteverywhere.asta.layout

import ai.muse.gadgeteverywhere.asta.theme.AstaTheme

/**
 * Auto-return countdown for non-Home screens. Only a new screen or a touch (re)starts it;
 * there is deliberately no rotation entry point (rotation must not reset the count).
 */
class AutoReturnTimer {
    private var screen: AstaScreen? = null
    private var lastActivityMs: Long = 0L

    fun onShown(screen: AstaScreen, nowMs: Long) {
        this.screen = screen
        lastActivityMs = nowMs
    }

    fun onTouch(nowMs: Long) {
        if (screen != null) lastActivityMs = nowMs
    }

    fun isDue(nowMs: Long): Boolean {
        val s = screen ?: return false
        val period = periodMs(s) ?: return false
        return nowMs - lastActivityMs >= period
    }

    private fun periodMs(s: AstaScreen): Long? {
        val m = AstaTheme.motion
        return when (s) {
            AstaScreen.INBOX -> m.autoReturnBMs
            AstaScreen.TODAY -> m.autoReturnCMs
            AstaScreen.HOME_MEDIA -> m.autoReturnDMs
            AstaScreen.TOOLS -> m.autoReturnEMs
            AstaScreen.SETTINGS -> m.autoReturnFMs
            AstaScreen.HOME, AstaScreen.FRAME -> null
        }
    }
}
