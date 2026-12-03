package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.layout.AutoReturnTimer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoReturnTimerTest {
    private fun dueAt(screen: AstaScreen, periodMs: Long) {
        val t = AutoReturnTimer()
        t.onShown(screen, 1_000L)
        assertFalse(screen.name + " before", t.isDue(1_000L + periodMs - 1))
        assertTrue(screen.name + " at", t.isDue(1_000L + periodMs))
    }

    @Test
    fun periods() {
        dueAt(AstaScreen.INBOX, 30_000L)
        dueAt(AstaScreen.TODAY, 60_000L)
        dueAt(AstaScreen.HOME_MEDIA, 60_000L)
        dueAt(AstaScreen.TOOLS, 30_000L)
        dueAt(AstaScreen.SETTINGS, 120_000L)
        for (s in listOf(AstaScreen.HOME, AstaScreen.FRAME)) {
            val t = AutoReturnTimer()
            t.onShown(s, 0L)
            assertFalse(t.isDue(10_000_000L))
        }
    }

    @Test
    fun touch_resets() {
        val t = AutoReturnTimer()
        t.onShown(AstaScreen.TOOLS, 0L)
        t.onTouch(25_000L)
        assertFalse(t.isDue(30_000L))
        assertFalse(t.isDue(54_999L))
        assertTrue(t.isDue(55_000L))
    }

    @Test
    fun not_due_before_any_screen_shown() {
        assertFalse(AutoReturnTimer().isDue(10_000_000L))
    }

    @Test
    fun no_api_for_rotation() {
        val names = (AutoReturnTimer::class.java.methods + AutoReturnTimer::class.java.declaredMethods)
            .map { it.name }
        assertFalse(names.contains("onRotate"))
        assertEquals(emptyList<String>(), names.filter { it.contains("rotat", ignoreCase = true) })
    }
}
