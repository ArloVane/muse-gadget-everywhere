package ai.muse.gadgeteverywhere.asta.night

import ai.muse.gadgeteverywhere.asta.data.QuietDecision
import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import ai.muse.gadgeteverywhere.asta.settings.NightSetting
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.os.Handler
import android.os.Looper
import android.view.Window
import android.view.animation.LinearInterpolator
import kotlin.math.abs

// Pure parts first (JVM-testable); the window controller is at the bottom of the file.

enum class DayNight { DAY, NIGHT }

object NightPolicy {
    /** AUTO follows Quiet Hours; ALWAYS is always night; OFF is always day. */
    fun decide(setting: NightSetting, quiet: Boolean): DayNight = when (setting) {
        NightSetting.AUTO -> if (quiet) DayNight.NIGHT else DayNight.DAY
        NightSetting.ALWAYS -> DayNight.NIGHT
        NightSetting.OFF -> DayNight.DAY
    }
}

data class BrightnessResult(val windowBrightness: Float, val overlayAlpha: Float)

object BrightnessPlan {
    const val MAX_OVERLAY_ALPHA = 0.5f

    /**
     * Effective target = requested * daytimeMax. If it is below what the system can reach
     * ([systemMin]) the window is set to systemMin and a black overlay darkens the rest
     * (alpha = 1 - target/systemMin, capped at 0.5).
     */
    fun compute(requested: Float, daytimeMax: Float, systemMin: Float): BrightnessResult {
        val target = (requested * daytimeMax).coerceIn(0f, 1f)
        if (systemMin <= 0f || target >= systemMin) return BrightnessResult(target, 0f)
        val alpha = (1f - target / systemMin).coerceIn(0f, MAX_OVERLAY_ALPHA)
        return BrightnessResult(systemMin, alpha)
    }
}

/**
 * Window-level day/night controller (Tugas 12). Owns three things for one Activity window:
 *  - brightness via `window.attributes.screenBrightness` (+ a software dimming alpha reported
 *    through [overlayListener] when the target is below [systemMinBrightness]);
 *  - the 3 s linear day <-> night fade, reported through [progressListener] (0 = day, 1 = night).
 *    The first [apply] after construction / [onStop] is instant ("screen just came on");
 *  - day dimming (40% after 5 min without touch, restored on touch) and the night
 *    touch-to-see window (10 s) used by "Jam mati saat malam".
 *
 * Main-thread only. The fade is the only animator and it ends by itself; nothing repeats.
 * Brightness semantics (interpretation, [verifikasi di device]): the daytime setting is the
 * reference maximum, so night = brightnessNight x brightnessDay, dimmed day = 40% x brightnessDay.
 */
class NightController(
    private val window: Window,
    private val settings: AstaSettings,
    private val systemMinBrightness: Float = DEFAULT_SYSTEM_MIN,
) {
    /** 0 = full day, 1 = full night; called on every fade step and on snaps. */
    var progressListener: ((Float) -> Unit)? = null

    /** Software dimming layer alpha (0..0.5). */
    var overlayListener: ((Float) -> Unit)? = null

    /** Touch-to-see: true while the night clock must be shown although "clock off at night" is on. */
    var revealListener: ((Boolean) -> Unit)? = null

    var progress: Float = 0f
        private set

    /** Last decision passed to [apply] (Jam Tenang status), for the owner's use. */
    var lastQuiet: QuietDecision? = null
        private set

    private val handler = Handler(Looper.getMainLooper())
    private var target: DayNight? = null
    private var dimmed = false
    private var revealed = false
    private var animator: ValueAnimator? = null

    val isNight: Boolean get() = target == DayNight.NIGHT
    val isRevealed: Boolean get() = revealed
    val isFading: Boolean get() = animator != null

    private val dimRunnable = Runnable {
        dimmed = true
        applyBrightness()
    }
    private val hideRunnable = Runnable {
        revealed = false
        revealListener?.invoke(false)
    }

    /** Applies [mode]. First call (or first after [onStop]) is instant; later changes fade 3 s. */
    fun apply(mode: DayNight, quiet: QuietDecision) {
        lastQuiet = quiet
        val first = target == null
        val changed = target != mode
        target = mode
        if (mode == DayNight.NIGHT) {
            handler.removeCallbacks(dimRunnable)
            dimmed = false
        } else {
            clearReveal()
            scheduleDim()
        }
        when {
            first -> snap(mode)
            changed -> animateTo(mode)
            animator == null -> applyBrightness() // same mode: settings may have changed
        }
    }

    /** Owner touched the screen. */
    fun onUserTouch() {
        when (target) {
            DayNight.DAY -> {
                if (dimmed) {
                    dimmed = false
                    applyBrightness() // restore at once (spec: <= 400 ms)
                }
                scheduleDim()
            }
            DayNight.NIGHT -> if (settings.clockOffAtNight) {
                revealed = true
                revealListener?.invoke(true)
                handler.removeCallbacks(hideRunnable)
                handler.postDelayed(hideRunnable, REVEAL_MS)
            }
            null -> Unit
        }
    }

    /** Re-reads brightness settings (after the settings screen changed them). */
    fun refreshBrightness() {
        if (animator == null) applyBrightness()
    }

    /**
     * Live slider preview (spec settings: the window follows the slider while dragging; the value
     * is written on finger up). Only the brightness of the mode in effect is previewed.
     */
    fun preview(day: Boolean, value: Float) {
        if (animator != null || target == null) return
        val isNightNow = target == DayNight.NIGHT
        if (day == isNightNow) return
        val r = if (day) {
            BrightnessPlan.compute(1f, value, systemMinBrightness)
        } else {
            BrightnessPlan.compute(value, settings.brightnessDay, systemMinBrightness)
        }
        setWindowBrightness(r.windowBrightness)
        overlayListener?.invoke(r.overlayAlpha)
    }

    /** Ends a running fade at its destination immediately (rotation: night cuts, no animation). */
    fun finishFade() {
        val a = animator ?: return
        animator = null
        a.removeAllListeners()
        a.cancel()
        snap(target ?: DayNight.DAY)
    }

    /** Activity stop: cancel everything; the next [apply] is instant again. */
    fun onStop() {
        handler.removeCallbacks(dimRunnable)
        clearReveal()
        val mode = target ?: DayNight.DAY
        animator?.let {
            animator = null
            it.removeAllListeners()
            it.cancel()
        }
        dimmed = false
        snap(mode)
        target = null
    }

    // ------------------------------------------------------------------ internals

    private fun clearReveal() {
        handler.removeCallbacks(hideRunnable)
        if (revealed) {
            revealed = false
            revealListener?.invoke(false)
        }
    }

    private fun scheduleDim() {
        handler.removeCallbacks(dimRunnable)
        if (target == DayNight.DAY) handler.postDelayed(dimRunnable, DIM_AFTER_MS)
    }

    private fun dayPlan(dim: Boolean): BrightnessResult =
        BrightnessPlan.compute(if (dim) DIM_FACTOR else 1f, settings.brightnessDay, systemMinBrightness)

    private fun nightPlan(): BrightnessResult =
        BrightnessPlan.compute(settings.brightnessNight, settings.brightnessDay, systemMinBrightness)

    private fun snap(mode: DayNight) {
        progress = if (mode == DayNight.NIGHT) 1f else 0f
        applyBrightness()
        progressListener?.invoke(progress)
    }

    private fun applyBrightness() {
        val r = if (target == DayNight.NIGHT) nightPlan() else dayPlan(dimmed)
        setWindowBrightness(r.windowBrightness)
        overlayListener?.invoke(r.overlayAlpha)
    }

    private fun animateTo(mode: DayNight) {
        animator?.let {
            it.removeAllListeners()
            it.cancel()
        }
        val to = if (mode == DayNight.NIGHT) 1f else 0f
        val from = progress
        if (from == to) {
            animator = null
            applyBrightness()
            return
        }
        val day = dayPlan(false)
        val night = nightPlan()
        val a = ValueAnimator.ofFloat(from, to)
        a.duration = (FADE_MS * abs(to - from)).toLong().coerceAtLeast(1L)
        a.interpolator = LinearInterpolator()
        a.addUpdateListener {
            val p = it.animatedValue as Float
            progress = p
            setWindowBrightness(day.windowBrightness + (night.windowBrightness - day.windowBrightness) * p)
            overlayListener?.invoke(day.overlayAlpha + (night.overlayAlpha - day.overlayAlpha) * p)
            progressListener?.invoke(p)
        }
        a.addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                if (animator === a) {
                    animator = null
                    snap(mode)
                }
            }
        })
        animator = a
        a.start()
    }

    private fun setWindowBrightness(value: Float) {
        val lp = window.attributes
        lp.screenBrightness = value.coerceIn(MIN_WINDOW_BRIGHTNESS, 1f)
        window.attributes = lp
    }

    companion object {
        const val FADE_MS = 3000L
        const val DIM_AFTER_MS = 5L * 60L * 1000L
        const val DIM_FACTOR = 0.4f
        const val REVEAL_MS = 10_000L

        /** Never 0: on some devices 0.0 turns the backlight fully off. */
        const val MIN_WINDOW_BRIGHTNESS = 0.004f

        /** Lowest window brightness the system reaches. [verifikasi di device] beryllium / LineageOS 22.2. */
        const val DEFAULT_SYSTEM_MIN = 0.05f
    }
}
