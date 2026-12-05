package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.commands.QuickAction
import ai.muse.gadgeteverywhere.asta.commands.TimerStore
import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.layout.Layout
import ai.muse.gadgeteverywhere.asta.theme.IconNames
import ai.muse.gadgeteverywhere.asta.ui.AstaText
import ai.muse.gadgeteverywhere.asta.ui.TimerGlance
import ai.muse.gadgeteverywhere.asta.ui.ToolsTiles
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tasks 3.13 (E tiles, both orientations), 3.5 (countdown in the glance), 3.14/3.15 strings. */
class ToolsScreenModelTest {
    private fun qa(n: Int) = (1..n).map { QuickAction("a$it", "Aksi $it", "bolt") }

    @Test fun notes_tile_is_always_last_and_total_at_most_six() {
        assertEquals(listOf(ToolsTiles.Tile.Notes), ToolsTiles.tiles(emptyList()))
        val four = ToolsTiles.tiles(qa(4))
        assertEquals(5, four.size)
        assertEquals(ToolsTiles.Tile.Notes, four.last())
        assertEquals(listOf("Aksi 1", "Aksi 2", "Aksi 3", "Aksi 4", "Catatan"), four.map { it.label })
        assertEquals(ToolsTiles.MAX_TILES, ToolsTiles.tiles(qa(9)).size)
        assertEquals(ToolsTiles.Tile.Notes, ToolsTiles.tiles(qa(9)).last())
    }

    @Test fun tiles_are_big_buttons_with_known_icons() {
        assertTrue(ToolsTiles.TILE_H_DP >= 64f)
        assertTrue(ToolsTiles.NOTES_ICON in IconNames.N5)
    }

    @Test fun landscape_three_columns_portrait_two() {
        assertEquals(3, ToolsTiles.columns(Layout.LANDSCAPE))
        assertEquals(2, ToolsTiles.columns(Layout.PORTRAIT))
        // 5 tiles: 2 rows either way (brief: 3x2 landscape, 2x3 portrait max).
        assertEquals(2, ToolsTiles.rows(Layout.LANDSCAPE, 5))
        assertEquals(3, ToolsTiles.rows(Layout.PORTRAIT, 5))
    }

    @Test fun grids_fit_reference_screens() {
        // Landscape 817x393: content 737 dp minus the 64 dp back button + gap; band ≈ 305 dp.
        val wl = ToolsTiles.tileWidthDp(Layout.LANDSCAPE, 737f - 64f - 16f, 5)
        assertEquals(200f, wl)
        assertTrue(ToolsTiles.gridHeightDp(Layout.LANDSCAPE, 5) <= 305f)
        // Portrait 393x817: content 345 dp → 2 x 164 + 16 = 344.
        assertEquals(164f, ToolsTiles.tileWidthDp(Layout.PORTRAIT, 345f, 5))
        assertTrue(ToolsTiles.gridHeightDp(Layout.PORTRAIT, 6) <= 817f / 2f + 60f)
        // A cutout narrowing the row shrinks tiles instead of overflowing.
        assertTrue(ToolsTiles.tileWidthDp(Layout.LANDSCAPE, 560f, 6) * 3 + 32f <= 560f)
    }

    @Test fun e_texts_have_no_numbers_and_no_generic_muse() {
        val digits = Regex("[0-9]")
        for (s in listOf(
            AstaText.emptySentence(AstaScreen.TOOLS), ToolsTiles.NOTES_LABEL, AstaText.NOTES_TITLE,
            AstaText.NOTES_EMPTY, AstaText.NOTES_UNREADABLE, AstaText.SENT, AstaText.NOT_SENT,
        )) {
            assertFalse(s, digits.containsMatchIn(s))
            assertFalse(s, s.contains("Muse"))
        }
    }

    @Test fun timer_glance_shows_nearest_countdown_then_disappears() {
        val t0 = 1_800_000_000_000L
        val ids = generateSequence(0) { it + 1 }.map { "t$it" }.iterator()
        val s = TimerStore.EMPTY.set(null, "ayam goreng", 120, t0) { ids.next() }.first
            .set(null, "teh", 3_700, t0) { ids.next() }.first
        val g = TimerGlance.content(s, t0 + 1_000L)!!
        assertEquals("01:59", g.text)
        assertEquals("ayam goreng · +1 timer", g.meta)
        assertEquals("timer", g.icon)
        val later = TimerGlance.content(s, t0 + 120_000L)!!
        assertEquals("59:40", later.text) // 3700 s - 120 s; first timer ended exactly now
        assertEquals("1:00:20", TimerGlance.content(s.cancel("t0"), t0 + 80_000L)!!.text) // H:MM:SS from one hour
        assertEquals("teh", later.meta)
        assertNull(TimerGlance.content(s, t0 + 3_700_000L))
        assertNull(TimerGlance.content(TimerStore.EMPTY, t0))
    }
}
