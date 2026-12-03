package ai.muse.gadgeteverywhere.asta.layout

/** 3x3 pixel-shift pattern (+-6 dp), advanced every 3 minutes (27 min per 3 full cycles of 9). */
object PixelShift {
    const val INTERVAL_MS = 180_000L

    private const val S = 6
    private val POSITIONS: List<Pair<Int, Int>> = listOf(
        Pair(-S, -S), Pair(0, -S), Pair(S, -S),
        Pair(S, 0), Pair(0, 0), Pair(-S, 0),
        Pair(-S, S), Pair(0, S), Pair(S, S),
    )

    fun offsetDp(index: Int): Pair<Int, Int> = POSITIONS[Math.floorMod(index, POSITIONS.size)]

    fun next(index: Int): Int = Math.floorMod(index + 1, POSITIONS.size)
}
