package ai.muse.gadgeteverywhere.asta.avatar

import java.util.Random
import kotlin.math.PI
import kotlin.math.cos

/** Idle blink timing: 3-7 s pause, eyes closed 120 ms, 10% double blink. */
class BlinkScheduler(private val random: Random) {
    val closedMs: Long = 120L

    fun nextDelayMs(): Long = 3000L + random.nextInt(4001)

    fun isDouble(): Boolean = random.nextDouble() < 0.10
}

/** Breathing: scaleY 1.000..1.012, period 4000 ms, starts at 1.0. */
object BreathCurve {
    private const val PERIOD_MS = 4000L

    fun scaleY(tMs: Long): Float {
        val phase = Math.floorMod(tMs, PERIOD_MS).toDouble() / PERIOD_MS
        return (1.0 + 0.012 * (0.5 - 0.5 * cos(2.0 * PI * phase))).toFloat()
    }
}

/** Mouth swap delay while speaking: base 125..167 ms (6-8 swaps/s) +-30 ms jitter. */
class SpeakMouthScheduler(private val random: Random) {
    fun nextSwapDelayMs(): Long {
        val base = 125 + random.nextInt(43)
        val jitter = random.nextInt(61) - 30
        return (base + jitter).toLong()
    }
}
