package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.UiTestKit.controller
import ai.muse.gadgeteverywhere.asta.UiTestKit.dp
import ai.muse.gadgeteverywhere.asta.UiTestKit.findText
import ai.muse.gadgeteverywhere.asta.UiTestKit.launchAt
import ai.muse.gadgeteverywhere.asta.UiTestKit.onMain
import ai.muse.gadgeteverywhere.asta.UiTestKit.settle
import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.ui.AstaText
import ai.muse.gadgeteverywhere.asta.ui.FrameScreen
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Spec screen-navigation (tasks 6.3, 6.4). */
@RunWith(AndroidJUnit4::class)
class NavigationTest {
    @Before fun setUp() { UiTestKit.sessionAtIdle() }
    @After fun tearDown() = UiTestKit.restoreSession()

    /** Feeds a straight swipe (dp, window coordinates) through the root detector. */
    private fun swipe(c: ai.muse.gadgeteverywhere.asta.ui.HomeController, x0: Float, y0: Float, dx: Float, dy: Float, density: Float) {
        val t = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x0 * density, y0 * density, 0)
        val move = MotionEvent.obtain(t, t + 50, MotionEvent.ACTION_MOVE, (x0 + dx) * density, (y0 + dy) * density, 0)
        val up = MotionEvent.obtain(t, t + 80, MotionEvent.ACTION_UP, (x0 + dx) * density, (y0 + dy) * density, 0)
        c.interceptTouch(down)
        c.interceptTouch(move)
        c.interceptTouch(up)
        down.recycle(); move.recycle(); up.recycle()
    }

    @Test
    fun swipe_left_opens_media_within_600ms() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            sc.onActivity { swipe(c, 400f, 200f, -150f, 0f, it.resources.displayMetrics.density) }
            settle(600L)
            sc.onActivity {
                assertEquals(AstaScreen.HOME_MEDIA, c.screens.current)
                assertEquals(View.INVISIBLE, c.views!!.contentRoot.visibility) // fully covered
            }
        }
    }

    @Test
    fun back_only_to_home() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            sc.onActivity { c.navigate(AstaScreen.TODAY) }
            settle()
            sc.onActivity { swipe(c, 400f, 200f, -150f, 0f, it.resources.displayMetrics.density) }
            settle()
            sc.onActivity { assertEquals(AstaScreen.HOME, c.screens.current) }
        }
    }

    @Test
    fun system_gesture_edge_ignored() {
        launchAt(393f, 852f).use { sc ->
            val c = controller(sc)
            sc.onActivity { swipe(c, 4f, 400f, 150f, 0f, it.resources.displayMetrics.density) }
            settle()
            sc.onActivity { assertEquals(AstaScreen.HOME, c.screens.current) }
        }
    }

    @Test
    fun auto_return_c_60s() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            onMain {
                val t0 = 1_000_000L
                c.screens.show(AstaScreen.TODAY, animate = false, nowMs = t0)
                assertFalse(c.screens.tickAutoReturn(t0 + 59_999L))
                assertTrue(c.screens.tickAutoReturn(t0 + 60_000L))
                assertEquals(AstaScreen.HOME, c.screens.current)
            }
        }
    }

    @Test
    fun empty_states_have_no_fake_data_and_a_64dp_back_button() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            for (s in listOf(AstaScreen.INBOX, AstaScreen.TODAY, AstaScreen.HOME_MEDIA, AstaScreen.TOOLS)) {
                sc.onActivity { c.navigate(s) }
                settle()
                sc.onActivity {
                    val page = c.screens.currentPage!!.view
                    val back = findText(page, AstaText.BACK)
                    assertNotNull("$s back button", back)
                    assertTrue("$s back >= 64 dp", dp(back!!) >= 63.5f)
                    val texts = UiTestKit.allViews(page).filterIsInstance<TextView>().map { it.text.toString() }
                    assertTrue(texts.contains(AstaText.screenTitle(s)))
                    assertFalse("$s shows numbers", texts.any { Regex("[0-9]").containsMatchIn(it) })
                    c.navigate(AstaScreen.HOME)
                }
                settle()
            }
        }
    }

    @Test
    fun frame_empty_state_text_and_tap_returns_to_settings() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            sc.onActivity { c.navigate(AstaScreen.SETTINGS) }
            settle()
            sc.onActivity { c.navigate(AstaScreen.FRAME) }
            settle()
            sc.onActivity {
                val page = c.screens.currentPage!!.view
                if (FrameScreen.countPhotos(it) == 0) assertNotNull(findText(page, AstaText.FRAME_EMPTY))
                page.performClick()
            }
            settle()
            sc.onActivity { assertEquals(AstaScreen.SETTINGS, c.screens.current) }
        }
    }
}
