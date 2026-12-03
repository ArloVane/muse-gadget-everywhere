package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.avatar.FrameClock
import ai.muse.gadgeteverywhere.asta.avatar.FramePacer
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/** Pure geometry/timing of the thinking arc (DESIGN-BRIEF 2.7, spec overlays). */
object ArcMath {
    const val PERIOD_MS = 1600L
    const val SWEEP_DEG = 90f
    const val STROKE_DP = 4f

    /**
     * Head box in the 1200 px avatar canvas (brief 3.2: hair top <= y 120, head ~470 px wide,
     * chibi head ~40% of the body): centre (600, 355), so the arc circles it with a small gap.
     */
    const val HEAD_CX = 0.5f
    const val HEAD_CY = 0.296f
    const val RADIUS = 0.225f

    /** Start angle (deg, clockwise from 3 o'clock) at [tMs]: one turn per 1.6 s. */
    fun angle(tMs: Long): Float = Math.floorMod(tMs, PERIOD_MS).toFloat() / PERIOD_MS * 360f
}

/**
 * Gold 90-degree arc, 4 dp thick, turning around the avatar's head once per 1.6 s at <= 30 fps.
 * Sized like the avatar box it decorates (square, same bounds); stops drawing when hidden.
 */
class ThinkingArc(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = ArcMath.STROKE_DP * resources.displayMetrics.density
    }
    private val clock = FrameClock { FramePacer(33_333_333L) }
    private val oval = RectF()
    private var startMs = 0L
    private var angle = 0f

    init {
        isClickable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    fun setColor(color: Int) {
        paint.color = color
        invalidate()
    }

    fun start() {
        if (clock.isRunning) return
        startMs = nowMs()
        clock.start { _ ->
            angle = ArcMath.angle(nowMs() - startMs) - 90f
            invalidate()
        }
    }

    fun stop() = clock.stop()

    val isAnimating: Boolean get() = clock.isRunning

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val box = minOf(w, h).toFloat()
        val left = (w - box) / 2f
        val top = (h - box) / 2f
        val cx = left + box * ArcMath.HEAD_CX
        val cy = top + box * ArcMath.HEAD_CY
        val r = box * ArcMath.RADIUS
        oval.set(cx - r, cy - r, cx + r, cy + r)
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawArc(oval, angle, ArcMath.SWEEP_DEG, false, paint)
    }

    override fun onDetachedFromWindow() {
        stop()
        super.onDetachedFromWindow()
    }

    private fun nowMs(): Long = System.nanoTime() / 1_000_000L
}
