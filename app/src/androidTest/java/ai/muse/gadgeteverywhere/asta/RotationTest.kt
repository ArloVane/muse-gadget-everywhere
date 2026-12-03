package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.UiTestKit.controller
import ai.muse.gadgeteverywhere.asta.UiTestKit.onMain
import ai.muse.gadgeteverywhere.asta.UiTestKit.settle
import ai.muse.gadgeteverywhere.asta.UiTestKit.zero
import ai.muse.gadgeteverywhere.asta.avatar.AvatarEvent
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.data.ManualRange
import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.layout.Insets
import ai.muse.gadgeteverywhere.asta.layout.Layout
import ai.muse.gadgeteverywhere.asta.layout.PixelShift
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.session.SpeechOutcome
import ai.muse.gadgeteverywhere.asta.settings.AppSettingsStore
import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import ai.muse.gadgeteverywhere.asta.settings.NightSetting
import ai.muse.gadgeteverywhere.asta.ui.HomeActivity
import ai.muse.gadgeteverywhere.asta.ui.settings.SettingsScreen
import ai.muse.gadgeteverywhere.asta.ui.settings.SettingsSection
import android.content.pm.ActivityInfo
import android.os.SystemClock
import android.view.View
import android.view.WindowManager
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Spec orientation-rotation (tasks 9.1-9.3, plan task 17 R1-R6). Tests that need a real
 * configuration change turn the device with requestedOrientation; the others call
 * [ai.muse.gadgeteverywhere.asta.ui.HomeController.rebuild] directly, which is exactly what
 * HomeActivity.onConfigurationChanged does.
 */
@RunWith(AndroidJUnit4::class)
class RotationTest {
    private val ctx = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var timers: UiTestKit.Timers
    private val engine = FakeSpeechEngine()

    @Before fun setUp() {
        timers = UiTestKit.sessionAtIdle()
        onMain { AstaSession.attachSpeech(engine, hasPermission = { true }, hasRecognizer = { true }) }
    }

    @After fun tearDown() = UiTestKit.restoreSession()

    private fun rebuild(sc: ActivityScenario<HomeActivity>) {
        sc.onActivity { it.controller.rebuild(it.resources.configuration, null) }
    }

    /** Runs [block] in guaranteed day (no night mode, no quiet hours) whatever the clock says. */
    private fun withDay(block: () -> Unit) {
        val settings = AstaSettings(AppSettingsStore(ctx))
        val oldNight = settings.nightMode
        val oldFollow = settings.quietFollowDynamic
        val oldManual = settings.quietManual
        settings.nightMode = NightSetting.OFF
        settings.quietFollowDynamic = false
        settings.quietManual = ManualRange(oldManual.startMin, oldManual.endMin, emptySet()) // never active
        try {
            block()
        } finally {
            settings.nightMode = oldNight
            settings.quietFollowDynamic = oldFollow
            settings.quietManual = oldManual
        }
    }

    private fun turn(sc: ActivityScenario<HomeActivity>, orientation: Int) {
        sc.onActivity { it.requestedOrientation = orientation }
        settle(1500L)
    }

    // R3 + R4 + no "flipped" reaction.
    @Test
    fun rotation_does_not_recreate_activity_nor_touch_connection() {
        ActivityScenario.launch(HomeActivity::class.java).use { sc ->
            var first: HomeActivity? = null
            sc.onActivity { first = it }
            repeat(5) {
                turn(sc, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
                turn(sc, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
            }
            sc.onActivity { assertSame("configChanges: no recreate", first, it) }
            assertEquals(true, AstaSession.connected)
            assertEquals("rotation is not a reaction", AvatarState.IDLE, AstaSession.machine.state)
        }
    }

    // R1: the mic keeps recording through real rotations and the indicator is on the first frame.
    @Test
    fun rotation_while_listening_keeps_session() {
        val outcomes = mutableListOf<SpeechOutcome>()
        ActivityScenario.launch(HomeActivity::class.java).use { sc ->
            onMain {
                AstaSession.outcomeHandler = { outcomes += it }
                AstaSession.startListening()
            }
            assertTrue(engine.isListening)
            // Same main-thread step as the rebuild: the new tree already shows the indicator.
            sc.onActivity {
                it.controller.rebuild(it.resources.configuration, null)
                assertEquals(View.VISIBLE, it.controller.views!!.privacy.visibility)
            }
            turn(sc, ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
            turn(sc, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
            sc.onActivity { assertEquals(View.VISIBLE, it.controller.views!!.privacy.visibility) }
            assertTrue(engine.isListening)
            assertEquals(1, engine.startCount)
            assertEquals(0, engine.errorCount)
            onMain { engine.deliver("jam berapa") }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
            assertEquals(AvatarState.THINKING, AstaSession.machine.state)
        }
    }

    // R2 (caption part): the active sentence survives a rebuild and is not restarted.
    @Test
    fun caption_not_restarted_by_rotation() = withDay {
        ActivityScenario.launch(HomeActivity::class.java).use { sc ->
            onMain {
                AstaSession.beginCaption(listOf("Halo.", "Ini jawaban."))
                AstaSession.dispatch(AvatarEvent.TtsStarted) // IDLE -> SPEAKING (proactive speech)
                AstaSession.captionAt(1)
            }
            rebuild(sc)
            sc.onActivity {
                assertEquals(AvatarState.SPEAKING, AstaSession.machine.state)
                assertEquals(1, AstaSession.ui.captionIndex)
                assertEquals("Ini jawaban.", it.controller.views!!.caption.activeText.toString())
            }
        }
    }

    @Test
    fun settings_section_preserved() {
        ActivityScenario.launch(HomeActivity::class.java).use { sc ->
            onMain { AstaSession.ui = AstaSession.ui.copy(settingsSection = SettingsSection.DISPLAY.key) }
            sc.onActivity { it.controller.showScreen(AstaScreen.SETTINGS) }
            settle()
            rebuild(sc)
            sc.onActivity {
                val c = it.controller
                assertEquals(AstaScreen.SETTINGS, c.screens.current)
                val page = c.screens.currentPage as SettingsScreen
                assertEquals(SettingsSection.DISPLAY, page.openSection)
            }
        }
    }

    @Test
    fun auto_return_not_reset_by_rotation() {
        ActivityScenario.launch(HomeActivity::class.java).use { sc ->
            val t0 = SystemClock.elapsedRealtime()
            sc.onActivity { it.controller.screens.show(AstaScreen.INBOX, animate = false, nowMs = t0) }
            settle(300L)
            rebuild(sc)
            sc.onActivity {
                val s = it.controller.screens
                assertEquals(AstaScreen.INBOX, s.current)
                assertFalse("B: 30 s not over yet", s.tickAutoReturn(t0 + 29_000L))
                // Counted from t0, not from the rebuild 300 ms later.
                assertTrue(s.tickAutoReturn(t0 + 30_001L))
                assertEquals(AstaScreen.HOME, s.current)
            }
        }
    }

    @Test
    fun pixel_shift_index_preserved() {
        onMain {
            AstaSession.pixelShiftIndex = 3
            AstaSession.pixelShiftAtMs = SystemClock.elapsedRealtime()
        }
        ActivityScenario.launch(HomeActivity::class.java).use { sc ->
            rebuild(sc)
            sc.onActivity {
                assertEquals(3, AstaSession.pixelShiftIndex)
                val (dx, dy) = PixelShift.offsetDp(3)
                val d = it.resources.displayMetrics.density
                val root = it.controller.views!!.contentRoot
                assertEquals(dx * d, root.translationX, 0.5f)
                assertEquals(dy * d, root.translationY, 0.5f)
            }
        }
    }

    @Test
    fun avatar_decode_count_zero_on_rotation() {
        ActivityScenario.launch(HomeActivity::class.java).use { sc ->
            settle(800L) // first decode of the idle pair
            val before = controller(sc).avatarCache.decodeCount
            repeat(3) {
                rebuild(sc)
                settle(300L)
            }
            assertEquals(before, controller(sc).avatarCache.decodeCount)
        }
    }

    @Test
    fun day_rotation_hops_once_and_crossfades() = withDay {
        ActivityScenario.launch(HomeActivity::class.java).use { sc ->
            settle()
            sc.onActivity {
                assertEquals(
                    WindowManager.LayoutParams.ROTATION_ANIMATION_CROSSFADE,
                    it.window.attributes.rotationAnimation,
                )
                it.controller.rebuild(it.resources.configuration, null)
                assertTrue("hop started", it.controller.views!!.avatar.translationY < 0f)
            }
        }
    }

    // R6: night rotation is a cut: same brightness, jump-cut window animation, no hop.
    @Test
    fun night_rotation_cuts_without_wake() {
        val settings = AstaSettings(AppSettingsStore(ctx))
        val oldNight = settings.nightMode
        settings.nightMode = NightSetting.ALWAYS
        try {
            ActivityScenario.launch(HomeActivity::class.java).use { sc ->
                settle()
                sc.onActivity {
                    val before = it.window.attributes.screenBrightness
                    assertEquals(
                        WindowManager.LayoutParams.ROTATION_ANIMATION_JUMPCUT,
                        it.window.attributes.rotationAnimation,
                    )
                    it.controller.rebuild(it.resources.configuration, null)
                    assertEquals(before, it.window.attributes.screenBrightness, 0.0001f)
                    assertEquals(0f, it.controller.views!!.avatar.translationY, 0.0001f)
                }
            }
        } finally {
            settings.nightMode = oldNight
        }
    }

    // Spec: "Pada Mode Malam/Jam Tenang rotasi SHALL berupa potong langsung" - also with night mode off.
    @Test
    fun quiet_hours_rotation_cuts_even_with_night_mode_off() {
        val settings = AstaSettings(AppSettingsStore(ctx))
        val oldNight = settings.nightMode
        val oldFollow = settings.quietFollowDynamic
        val oldManual = settings.quietManual
        val now = java.time.LocalTime.now()
        val minute = now.hour * 60 + now.minute
        settings.nightMode = NightSetting.OFF
        settings.quietFollowDynamic = false
        settings.quietManual = ManualRange(
            Math.floorMod(minute - 60, 1440), Math.floorMod(minute + 60, 1440),
            java.time.DayOfWeek.values().toSet(),
        )
        try {
            ActivityScenario.launch(HomeActivity::class.java).use { sc ->
                settle()
                sc.onActivity {
                    assertEquals(
                        WindowManager.LayoutParams.ROTATION_ANIMATION_JUMPCUT,
                        it.window.attributes.rotationAnimation,
                    )
                    it.controller.rebuild(it.resources.configuration, null)
                    assertEquals(0f, it.controller.views!!.avatar.translationY, 0.0001f)
                }
            }
        } finally {
            settings.nightMode = oldNight
            settings.quietFollowDynamic = oldFollow
            settings.quietManual = oldManual
        }
    }

    @Test
    fun detach_all_stops_frame_clock_and_handlers() {
        ActivityScenario.launch(HomeActivity::class.java).use { sc ->
            onMain { AstaSession.startListening() }
            sc.onActivity {
                val c = it.controller
                val old = c.views!!
                assertTrue(old.strip.isAnimating)
                c.detachAll()
                assertFalse(old.strip.isAnimating)
                assertFalse(old.arc.isAnimating)
                assertEquals(null, c.views)
                assertEquals(0, c.rootView.childCount)
                c.build(it.resources.configuration, null)
                assertNotNull(c.views)
            }
            onMain { AstaSession.cancelListening() }
        }
    }

    // Layout comes from the aspect ratio; reverse portrait puts the cutout at the bottom.
    @Test
    fun layout_follows_aspect_not_name() {
        ActivityScenario.launch(HomeActivity::class.java).use { sc ->
            sc.onActivity {
                val c = it.controller
                c.detachAll()
                c.buildFor(393f, 817f, Insets(0f, 0f, 0f, 30f), zero)
                val l = c.views!!.layout
                assertEquals(Layout.PORTRAIT, l.kind)
                assertTrue("nothing in the bottom cutout band", l.hintBottom.b <= 817f - 30f)
                c.detachAll()
                c.buildFor(817f, 393f, zero, zero)
                assertEquals(Layout.LANDSCAPE, c.views!!.layout.kind)
            }
        }
    }
}
