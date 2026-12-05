package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.commands.QuickAction
import ai.muse.gadgeteverywhere.asta.layout.Layout

/**
 * Pure model of screen E (Alat) (task 3.13, design D8, DESIGN-BRIEF "E · Alat (v2)"): Muse's quick
 * actions (≤ 4) followed by the fixed local "Catatan" tile, ≤ [MAX_TILES] in total. Landscape =
 * 3 columns of 200×140 dp, portrait = 2 columns of 164×140 dp in the lower half; 16 dp gaps.
 */
internal object ToolsTiles {
    const val MAX_TILES = 6
    const val TILE_H_DP = 140f
    const val GAP_DP = 16f
    const val ICON_DP = 48f
    const val LABEL_SP = 24f
    const val NOTES_ID = "__notes__"
    const val NOTES_LABEL = "Catatan"
    const val NOTES_ICON = "edit_note"

    sealed class Tile {
        abstract val label: String
        abstract val icon: String
        data class Action(val action: QuickAction) : Tile() {
            override val label: String get() = action.label
            override val icon: String get() = action.icon
        }
        object Notes : Tile() {
            override val label: String = NOTES_LABEL
            override val icon: String = NOTES_ICON
        }
    }

    /** Quick actions in file order, then "Catatan" (always present, never pushed out). */
    fun tiles(actions: List<QuickAction>): List<Tile> =
        actions.take(MAX_TILES - 1).map<QuickAction, Tile> { Tile.Action(it) } + Tile.Notes

    fun columns(kind: Layout): Int = if (kind == Layout.PORTRAIT) 2 else 3

    fun specWidthDp(kind: Layout): Float = if (kind == Layout.PORTRAIT) 164f else 200f

    /** Tile width that fits [availableDp] (cutouts can narrow the content), never above the spec. */
    fun tileWidthDp(kind: Layout, availableDp: Float, count: Int): Float {
        val cols = minOf(columns(kind), maxOf(1, count))
        val fit = (availableDp - GAP_DP * (cols - 1)) / cols
        return minOf(specWidthDp(kind), fit)
    }

    fun rows(kind: Layout, count: Int): Int = (count + columns(kind) - 1) / columns(kind)

    /** Total grid height in dp for [count] tiles. */
    fun gridHeightDp(kind: Layout, count: Int): Float {
        val r = rows(kind, count)
        return if (r == 0) 0f else r * TILE_H_DP + (r - 1) * GAP_DP
    }
}
