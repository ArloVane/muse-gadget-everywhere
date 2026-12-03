package ai.muse.gadgeteverywhere.asta.avatar

import android.view.Choreographer

/**
 * Thin wrapper over [Choreographer.postFrameCallback] that skips frames through a
 * [FramePacer] (design D4). Main-thread (Looper thread) only. No ValueAnimator runs
 * forever: when [stop] is called, no further callback is posted.
 */
class FrameClock(private val pacerFactory: () -> FramePacer) {
    private var minIntervalNanos: Long = -1L
    private var pacer: FramePacer? = null
    private var onFrame: ((Long) -> Unit)? = null

    var isRunning: Boolean = false
        private set

    private val callback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isRunning) return
            val p = pacer
            val cb = onFrame
            if (p != null && cb != null && p.shouldDraw(frameTimeNanos)) cb(frameTimeNanos)
            // cb may have called stop().
            if (isRunning) Choreographer.getInstance().postFrameCallback(this)
        }
    }

    fun start(onFrame: (nowNanos: Long) -> Unit) {
        this.onFrame = onFrame
        pacer = if (minIntervalNanos >= 0L) FramePacer(minIntervalNanos) else pacerFactory()
        if (isRunning) return
        isRunning = true
        Choreographer.getInstance().postFrameCallback(callback)
    }

    fun stop() {
        if (!isRunning) return
        isRunning = false
        Choreographer.getInstance().removeFrameCallback(callback)
        onFrame = null
    }

    /** Changes the draw cap; takes effect immediately (a fresh pacer draws its first frame). */
    fun setMinIntervalNanos(v: Long) {
        minIntervalNanos = v
        pacer = FramePacer(v)
    }
}
