package ai.muse.gadgeteverywhere.asta.avatar

/** Caps draw rate: draws when at least [minIntervalNanos] passed since the last drawn frame. */
class FramePacer(private val minIntervalNanos: Long) {
    private var hasLast = false
    private var lastNanos = 0L

    private companion object {
        /** Vsync timestamps jitter; accept frames up to 2 ms early. */
        const val JITTER_NANOS = 2_000_000L
    }

    fun shouldDraw(nowNanos: Long): Boolean {
        // First frame, or clock went backwards: draw and re-anchor.
        if (!hasLast || nowNanos < lastNanos || nowNanos - lastNanos >= minIntervalNanos - JITTER_NANOS) {
            hasLast = true
            lastNanos = nowNanos
            return true
        }
        return false
    }
}
