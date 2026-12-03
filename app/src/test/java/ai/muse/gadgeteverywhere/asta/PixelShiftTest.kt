package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.layout.PixelShift
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class PixelShiftTest {
    @Test
    fun nine_distinct_positions() {
        val set = (0..8).map { PixelShift.offsetDp(it) }.toSet()
        assertEquals(9, set.size)
        for ((x, y) in set) {
            assertTrue(x in listOf(-6, 0, 6))
            assertTrue(y in listOf(-6, 0, 6))
        }
    }

    @Test
    fun cycle_27_min() {
        assertEquals(180_000L, PixelShift.INTERVAL_MS)
        var i = 0
        repeat(9) { i = PixelShift.next(i) }
        assertEquals(0, i)
        var j = 4
        repeat(27) { j = PixelShift.next(j) } // 27 steps = 3 full cycles
        assertEquals(4, j)
    }

    @Test
    fun never_exceeds_6dp() {
        for (i in -20..40) {
            val (x, y) = PixelShift.offsetDp(i)
            assertTrue(abs(x) <= 6 && abs(y) <= 6)
        }
    }
}
