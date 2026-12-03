package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.layout.GestureRouter
import ai.muse.gadgeteverywhere.asta.layout.Insets
import ai.muse.gadgeteverywhere.asta.layout.LayoutSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GestureRouterTest {
    private val gi = Insets(24f, 0f, 24f, 24f)
    private val layout = LayoutSpec.compute(393f, 817f, Insets(0f, 32f, 0f, 0f), gi)

    private fun decide(screen: AstaScreen, x: Float, y: Float, dx: Float, dy: Float) =
        GestureRouter.decide(screen, x, y, dx, dy, layout, gi)

    @Test
    fun down_from_inbox_hint_band_opens_inbox() =
        assertEquals(AstaScreen.INBOX, decide(AstaScreen.HOME, 196f, 70f, 0f, 120f))

    @Test
    fun down_from_screen_edge_ignored() =
        assertNull(decide(AstaScreen.HOME, 196f, 2f, 0f, 120f))

    @Test
    fun horizontal_from_edge_ignored() =
        assertNull(decide(AstaScreen.HOME, 10f, 400f, 150f, 0f))

    @Test
    fun horizontal_outside_gesture_inset_but_under_32_ignored() =
        assertNull(decide(AstaScreen.HOME, 30f, 400f, 150f, 0f))

    @Test
    fun horizontal_from_content_right_opens_today() =
        assertEquals(AstaScreen.TODAY, decide(AstaScreen.HOME, 100f, 400f, 150f, 0f))

    @Test
    fun left_swipe_opens_media() =
        assertEquals(AstaScreen.HOME_MEDIA, decide(AstaScreen.HOME, 300f, 400f, -150f, 0f))

    @Test
    fun up_from_bottom_hint_opens_tools() =
        assertEquals(AstaScreen.TOOLS, decide(AstaScreen.HOME, 196f, 780f, 0f, -120f))

    @Test
    fun up_from_system_gesture_inset_ignored() =
        assertNull(decide(AstaScreen.HOME, 196f, 805f, 0f, -120f))

    @Test
    fun up_from_content_outside_hint_band_ignored() =
        assertNull(decide(AstaScreen.HOME, 196f, 400f, 0f, -120f))

    @Test
    fun side_to_side_forbidden() {
        assertEquals(AstaScreen.HOME, decide(AstaScreen.TODAY, 300f, 400f, -150f, 0f))
        assertNull(decide(AstaScreen.TODAY, 100f, 400f, 150f, 0f))
        assertEquals(AstaScreen.HOME, decide(AstaScreen.HOME_MEDIA, 100f, 400f, 150f, 0f))
        assertNull(decide(AstaScreen.HOME_MEDIA, 300f, 400f, -150f, 0f))
    }

    @Test
    fun back_from_vertical_screens() {
        assertEquals(AstaScreen.HOME, decide(AstaScreen.INBOX, 196f, 600f, 0f, -120f))
        assertEquals(AstaScreen.HOME, decide(AstaScreen.TOOLS, 196f, 300f, 0f, 120f))
    }

    @Test
    fun below_threshold_null() {
        assertNull(decide(AstaScreen.HOME, 100f, 400f, 40f, 0f))
        assertNull(decide(AstaScreen.HOME, 196f, 70f, 0f, 40f))
    }

    @Test
    fun vertical_dominant_over_horizontal() =
        assertEquals(AstaScreen.TOOLS, decide(AstaScreen.HOME, 196f, 780f, 100f, -120f))

    @Test
    fun settings_and_frame_have_no_swipe_routes() {
        assertNull(decide(AstaScreen.SETTINGS, 100f, 400f, 150f, 0f))
        assertNull(decide(AstaScreen.FRAME, 196f, 780f, 0f, -120f))
    }
}
