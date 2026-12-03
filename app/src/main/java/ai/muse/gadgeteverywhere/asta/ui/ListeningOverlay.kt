package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.avatar.FrameClock
import ai.muse.gadgeteverywhere.asta.avatar.FramePacer
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.view.View
import kotlin.math.PI
import kotlin.math.cos

/** Pure maths of the listening strip (spec overlays: 8-24 dp from mic level, 1 Hz pulse fallback). */
object StripMath {
    const val MIN_DP = 8f
    const val MAX_DP = 24f

    /** Without a level report for this long the strip pulses on its own. */
    const val RMS_STALE_MS = 600L
    const val PULSE_PERIOD_MS = 1000L

    /** SpeechRecognizer RMS dB (roughly -2..10) -> 0..1. */
    fun levelFromRms(rms: Float): Float = if (rms.isNaN()) 0f else ((rms + 2f) / 12f).coerceIn(0f, 1f)

    /** 1 Hz pulse 0..1..0 (cosine, starts low). */
    fun pulse(tMs: Long): Float {
        val phase = Math.floorMod(tMs, PULSE_PERIOD_MS).toDouble() / PULSE_PERIOD_MS
        return (0.5 - 0.5 * cos(2.0 * PI * phase)).toFloat()
    }

    fun heightDp(level: Float): Float = MIN_DP + (MAX_DP - MIN_DP) * level.coerceIn(0f, 1f)

    /** One smoothing step toward [target] (per drawn frame at <= 30 fps). */
    fun smooth(current: Float, target: Float, alpha: Float = 0.35f): Float = current + (target - current) * alpha

    /** Level to draw at [nowMs]: mic level when fresh, else the pulse. */
    fun target(nowMs: Long, lastRmsAtMs: Long, rmsLevel: Float): Float =
        if (lastRmsAtMs > 0L && nowMs - lastRmsAtMs <= RMS_STALE_MS) rmsLevel else pulse(nowMs)
}

/**
 * Full-width green light strip on the bottom edge (DESIGN-BRIEF 2.7): height 8 -> 24 dp from the
 * mic level, horizontal gradient accent.green 0% -> 60% -> 0%, <= 30 fps, stopped when hidden.
 * The view is [StripMath.MAX_DP] tall and draws from its bottom edge.
 */
class ListeningStrip(context: Context) : View(context) {
    private val green = AstaTheme.colors.accentGreen
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clock = FrameClock { FramePacer(NANOS_30_FPS) }
    private val density = resources.displayMetrics.density
    private var level = 0f
    private var rmsLevel = 0f
    private var lastRmsAt = 0L

    init {
        isClickable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    /** Mic level from the session (any value; NaN-safe). */
    fun onRms(rms: Float) {
        rmsLevel = StripMath.levelFromRms(rms)
        lastRmsAt = nowMs()
    }

    fun start() {
        if (clock.isRunning) return
        clock.start { _ ->
            level = StripMath.smooth(level, StripMath.target(nowMs(), lastRmsAt, rmsLevel))
            invalidate()
        }
    }

    fun stop() {
        clock.stop()
    }

    /** True while frames are being drawn (tests). */
    val isAnimating: Boolean get() = clock.isRunning

    /** Current drawn height in dp (tests: varies within a second without RMS). */
    val currentHeightDp: Float get() = StripMath.heightDp(level)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val clear = ViewKit.withAlpha(green, 0f)
        paint.shader = LinearGradient(
            0f, 0f, w.toFloat(), 0f,
            intArrayOf(clear, ViewKit.withAlpha(green, 0.6f), clear),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP,
        )
    }

    override fun onDraw(canvas: Canvas) {
        val h = StripMath.heightDp(level) * density
        canvas.drawRect(0f, height - h, width.toFloat(), height.toFloat(), paint)
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private fun nowMs(): Long = System.nanoTime() / 1_000_000L

    companion object {
        private const val NANOS_30_FPS = 33_333_333L
    }
}
