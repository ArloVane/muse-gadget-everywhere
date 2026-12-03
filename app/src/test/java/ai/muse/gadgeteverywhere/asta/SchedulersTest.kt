package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.BlinkScheduler
import ai.muse.gadgeteverywhere.asta.avatar.BreathCurve
import ai.muse.gadgeteverywhere.asta.avatar.SpeakMouthScheduler
import java.util.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SchedulersTest {

    @Test
    fun blink_delays_in_range() {
        val s = BlinkScheduler(Random(42))
        repeat(200) {
            val d = s.nextDelayMs()
            assertTrue("delay $d", d in 3000L..7000L)
        }
        assertEquals(120L, s.closedMs)
    }

    @Test
    fun double_blink_rate() {
        val s = BlinkScheduler(Random(42))
        val n = 10_000
        var doubles = 0
        repeat(n) { if (s.isDouble()) doubles++ }
        val p = doubles.toDouble() / n
        assertTrue("p=$p", p in 0.08..0.12)
    }

    @Test
    fun breath_bounds_and_period() {
        assertEquals(1.0f, BreathCurve.scaleY(0), 1e-4f)
        assertEquals(1.012f, BreathCurve.scaleY(2000), 1e-4f)
        assertEquals(1.0f, BreathCurve.scaleY(4000), 1e-4f)
        var t = 0L
        while (t <= 8000L) {
            val v = BreathCurve.scaleY(t)
            assertTrue("t=$t v=$v", v >= 1.0f - 1e-6f && v <= 1.012f + 1e-6f)
            t += 37
        }
    }

    @Test
    fun mouth_rate() {
        val s = SpeakMouthScheduler(Random(42))
        val n = 1000
        var totalMs = 0L
        repeat(n) { totalMs += s.nextSwapDelayMs() }
        val swapsPerSecond = n * 1000.0 / totalMs
        assertTrue("rate=$swapsPerSecond", swapsPerSecond in 6.0..8.0)
    }
}
