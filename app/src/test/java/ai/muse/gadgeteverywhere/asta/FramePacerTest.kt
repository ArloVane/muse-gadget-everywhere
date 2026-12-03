package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.FramePacer
import org.junit.Assert.assertTrue
import org.junit.Test

class FramePacerTest {

    /** Simulates a 60 Hz display for one second; returns frames drawn. */
    private fun drawsAt60Hz(minIntervalNanos: Long): Int {
        val pacer = FramePacer(minIntervalNanos)
        var drawn = 0
        for (i in 0 until 60) {
            if (pacer.shouldDraw(i * 1_000_000_000L / 60)) drawn++
        }
        return drawn
    }

    @Test
    fun limits_to_15fps() {
        val n = drawsAt60Hz(66_666_666L)
        assertTrue("drawn=$n", n in 14..16)
    }

    @Test
    fun limits_to_30fps() {
        val n = drawsAt60Hz(33_333_333L)
        assertTrue("drawn=$n", n in 29..31)
    }

    @Test
    fun tolerates_2ms_jitter() {
        val p = FramePacer(66_666_666L)
        assertTrue(p.shouldDraw(0L))
        assertTrue(p.shouldDraw(65_000_000L))
    }

    @Test
    fun first_frame_is_drawn() {
        assertTrue(FramePacer(66_666_666L).shouldDraw(0L))
    }
}
