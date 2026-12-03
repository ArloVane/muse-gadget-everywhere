package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.layout.Insets
import ai.muse.gadgeteverywhere.asta.layout.Layout
import ai.muse.gadgeteverywhere.asta.layout.LayoutSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutSpecTest {
    private val none = Insets(0f, 0f, 0f, 0f)
    private val d = 0.01f

    @Test
    fun landscape_left_cutout_grid() {
        val l = LayoutSpec.compute(817f, 393f, Insets(32f, 0f, 0f, 0f), none)
        assertEquals(Layout.LANDSCAPE, l.kind)
        assertEquals(737f, l.contentWidthDp, 1f)
        // stage = columns 1-7: 7 x 46 + 6 x 16
        assertEquals(7 * 46f + 6 * 16f, l.stage.r - l.stage.l, 2f)
        assertEquals(72f, l.stage.l, d) // 40 margin + 32 cutout
        val rail = l.rail
        assertNotNull(rail)
        assertEquals(777f, rail!!.r, d)
        assertTrue(rail.l >= l.stage.r + 16f)
    }

    @Test
    fun landscape_no_cutout_rail_is_columns_8_to_12() {
        val l = LayoutSpec.compute(817f, 393f, none, none)
        assertEquals(40f, l.stage.l, d)
        assertEquals(418f, l.stage.r - l.stage.l, 2f)
        val rail = l.rail!!
        assertEquals(777f, rail.r, d)
        assertEquals(5 * 46f + 4 * 16f, rail.r - rail.l, 4f) // about 296
        assertTrue(rail.l >= l.stage.r + 16f)
    }

    @Test
    fun cutout_swaps_side() {
        val base = LayoutSpec.compute(817f, 393f, none, none)
        val right = LayoutSpec.compute(817f, 393f, Insets(0f, 0f, 32f, 0f), none)
        assertEquals(base.stage, right.stage)
        assertEquals(745f, right.rail!!.r, d)
        assertTrue(right.rail!!.r < base.rail!!.r)
    }

    @Test
    fun portrait_cutout_top() {
        val l = LayoutSpec.compute(393f, 817f, Insets(0f, 32f, 0f, 0f), none)
        assertEquals(Layout.PORTRAIT, l.kind)
        assertNull(l.rail)
        assertEquals(56f, l.bar.t, d)
        assertEquals(88f, l.bar.b, d)
        assertEquals(320f, l.avatarBox.r - l.avatarBox.l, d)
        assertEquals(320f, l.avatarBox.b - l.avatarBox.t, d)
        assertTrue(l.clock.t >= 464f)
        assertEquals(640f, l.glance.t, d)
        assertEquals(769f, l.hintBottom.t, d)
        assertEquals(793f, l.hintBottom.b, d)
        assertEquals(345f, l.contentWidthDp, d)
        assertTrue(l.avatarBox.t < l.clock.t && l.clock.t < l.date.t && l.date.t < l.glance.t)
    }

    @Test
    fun portrait_upside_down_cutout_bottom() {
        val l = LayoutSpec.compute(393f, 817f, Insets(0f, 0f, 0f, 32f), none)
        assertEquals(24f, l.bar.t, d)
        assertEquals(761f, l.hintBottom.b, d) // bottom margin 56
    }

    @Test
    fun kind_from_ratio() {
        assertEquals(Layout.LANDSCAPE, LayoutSpec.compute(817f, 393f, none, none).kind)
        assertEquals(Layout.PORTRAIT, LayoutSpec.compute(393f, 817f, none, none).kind)
        assertEquals(Layout.LANDSCAPE, LayoutSpec.compute(600f, 600f, none, none).kind)
    }
}
