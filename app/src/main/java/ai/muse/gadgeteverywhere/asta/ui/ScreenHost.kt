package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.layout.AutoReturnTimer
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import java.time.ZonedDateTime

/** One non-Home screen (B-F, Frame). Built per layout generation; released on rebuild / leave. */
internal interface ScreenPage {
    val view: View
    fun start() {}
    fun stop() {}
    fun release() {}
    fun onMinute(now: ZonedDateTime) {}
    fun setNight(night: Boolean) {}
}

/**
 * Hosts the non-Home screens above the Home content (spec screen-navigation, design D1/D12).
 * Owned by [HomeController] for the Activity's lifetime, so the current screen and the
 * auto-return count survive rotation: [detach]/[attach] rebuild the page without animation and
 * without touching the timer (rotation never resets it). Screen slides take 280 ms with the
 * decelerate curve; at night every change is a cut. Main thread only.
 */
internal class ScreenHost(
    private val factory: (AstaScreen) -> ScreenPage?,
    private val listener: Listener,
) {
    interface Listener {
        /** Home content fully covered (true) or about to show again (false). */
        fun onHomeCovered(covered: Boolean)
        fun onScreenChanged(screen: AstaScreen)
    }

    private val timer = AutoReturnTimer()
    private val interpolator = PathInterpolator(0f, 0f, 0f, 1f)
    private var container: FrameLayout? = null
    private var page: ScreenPage? = null
    private var leaving: ScreenPage? = null
    private var started = false

    var current: AstaScreen = AstaScreen.HOME
        private set

    /** Night: cuts instead of slides; also forwarded to the page (Frame turns red). */
    var night: Boolean = false
        set(value) {
            field = value
            page?.setNight(value)
        }

    /** New layout generation: rebuild [restore] in place, no animation, timer untouched. */
    fun attach(container: FrameLayout, restore: AstaScreen) {
        this.container = container
        current = restore
        if (restore == AstaScreen.HOME) {
            listener.onHomeCovered(false)
            return
        }
        val p = factory(restore)
        if (p == null) {
            current = AstaScreen.HOME
            listener.onHomeCovered(false)
            listener.onScreenChanged(current)
            return
        }
        page = p
        container.addView(p.view, FrameLayout.LayoutParams(-1, -1))
        p.setNight(night)
        if (started) p.start()
        listener.onHomeCovered(true)
    }

    /** Before a rebuild: drop the page views (animations end at their destination). */
    fun detach() {
        finishLeaving()
        page?.let {
            it.view.animate().cancel()
            it.stop()
            it.release()
        }
        page = null
        container?.removeAllViews()
        container = null
    }

    fun start() {
        started = true
        page?.start()
    }

    fun stop() {
        started = false
        page?.stop()
        finishLeaving()
        page?.view?.let { v ->
            v.animate().cancel()
            v.translationX = 0f
            v.translationY = 0f
            v.alpha = 1f
        }
    }

    fun onTouch(nowMs: Long) = timer.onTouch(nowMs)

    /** Returns to Home when the current screen's idle period is over. */
    fun tickAutoReturn(nowMs: Long): Boolean {
        if (current == AstaScreen.HOME || !timer.isDue(nowMs)) return false
        show(AstaScreen.HOME, animate = true, nowMs = nowMs)
        return true
    }

    fun onMinute(now: ZonedDateTime) {
        page?.onMinute(now)
    }

    /** Navigates to [screen]; [animate] is ignored at night (cut). */
    fun show(screen: AstaScreen, animate: Boolean, nowMs: Long) {
        val box = container ?: return
        if (screen == current) {
            timer.onTouch(nowMs)
            return
        }
        val from = current
        val anim = animate && !night
        finishLeaving()
        val old = page
        page = null
        if (screen == AstaScreen.HOME) {
            current = screen
            timer.onShown(screen, nowMs)
            listener.onHomeCovered(false)
            listener.onScreenChanged(screen)
            if (old != null) leave(box, old, from, anim)
            return
        }
        val p = factory(screen) ?: return
        current = screen
        timer.onShown(screen, nowMs)
        page = p
        box.addView(p.view, FrameLayout.LayoutParams(-1, -1))
        p.setNight(night)
        if (started) p.start()
        listener.onScreenChanged(screen)
        if (old != null) {
            // Screen to screen (Settings <-> Frame): the new one fades in over the old.
            old.stop()
            old.release()
            box.removeView(old.view)
        }
        if (!anim) {
            listener.onHomeCovered(true)
            return
        }
        enter(box, p.view, screen) { if (page === p) listener.onHomeCovered(true) }
    }

    private fun enter(box: FrameLayout, v: View, screen: AstaScreen, end: () -> Unit) {
        val (dx, dy) = offset(box, screen)
        v.translationX = dx
        v.translationY = dy
        v.alpha = if (dx == 0f && dy == 0f) 0f else 1f
        v.animate().translationX(0f).translationY(0f).alpha(1f)
            .setDuration(AstaTheme.motion.screenSlideMs.toLong())
            .setInterpolator(interpolator)
            .withEndAction(end)
            .start()
    }

    private fun leave(box: FrameLayout, p: ScreenPage, screen: AstaScreen, anim: Boolean) {
        p.stop()
        if (!anim) {
            p.release()
            box.removeView(p.view)
            return
        }
        leaving = p
        val (dx, dy) = offset(box, screen)
        p.view.animate().translationX(dx).translationY(dy).alpha(if (dx == 0f && dy == 0f) 0f else 1f)
            .setDuration(AstaTheme.motion.screenSlideMs.toLong())
            .setInterpolator(interpolator)
            .withEndAction { if (leaving === p) finishLeaving() }
            .start()
    }

    private fun finishLeaving() {
        val p = leaving ?: return
        leaving = null
        p.view.animate().cancel()
        p.release()
        (p.view.parent as? FrameLayout)?.removeView(p.view)
    }

    /**
     * Where a screen sits when off-screen (brief 2.3): Inbox above (pulled down), Today on the
     * left (content moves right), Home & Media on the right, Tools below. Settings / Frame fade.
     */
    private fun offset(box: FrameLayout, screen: AstaScreen): Pair<Float, Float> {
        val w = (if (box.width > 0) box.width else box.resources.displayMetrics.widthPixels).toFloat()
        val h = (if (box.height > 0) box.height else box.resources.displayMetrics.heightPixels).toFloat()
        return when (screen) {
            AstaScreen.INBOX -> 0f to -h
            AstaScreen.TODAY -> -w to 0f
            AstaScreen.HOME_MEDIA -> w to 0f
            AstaScreen.TOOLS -> 0f to h
            else -> 0f to 0f
        }
    }

    internal val currentPage: ScreenPage? get() = page
}
