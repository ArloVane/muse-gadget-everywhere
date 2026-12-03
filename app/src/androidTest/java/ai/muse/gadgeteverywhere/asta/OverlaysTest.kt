package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.UiTestKit.controller
import ai.muse.gadgeteverywhere.asta.UiTestKit.dp
import ai.muse.gadgeteverywhere.asta.UiTestKit.launchAt
import ai.muse.gadgeteverywhere.asta.UiTestKit.onMain
import ai.muse.gadgeteverywhere.asta.UiTestKit.settle
import ai.muse.gadgeteverywhere.asta.UiTestKit.shown
import ai.muse.gadgeteverywhere.asta.avatar.AvatarEvent
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.TimeoutKind
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.session.OverlayKind
import ai.muse.gadgeteverywhere.asta.ui.AstaText
import android.view.View
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Spec overlays (tasks 7.3-7.7) on a Home built at the reference landscape size. */
@RunWith(AndroidJUnit4::class)
class OverlaysTest {
    private lateinit var timers: UiTestKit.Timers
    private val engine = FakeSpeechEngine()

    @Before fun setUp() {
        timers = UiTestKit.sessionAtIdle()
        onMain { AstaSession.attachSpeech(engine, hasPermission = { true }, hasRecognizer = { true }) }
    }

    @After fun tearDown() = UiTestKit.restoreSession()

    @Test
    fun listening_shows_mic_indicator_label_cancel_and_strip() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            val t0 = System.nanoTime()
            onMain { AstaSession.startListening() }
            sc.onActivity {
                val v = c.views!!
                assertTrue("mic indicator within 200 ms", (System.nanoTime() - t0) / 1_000_000L <= 200L && shown(v.privacy))
                assertEquals(AstaText.LISTENING, v.overlayLabel.text.toString())
                assertTrue(shown(v.cancelButton))
                assertTrue(dp(v.cancelButton) >= 63.5f)
                assertTrue(shown(v.strip) && v.strip.isAnimating)
                assertEquals(OverlayKind.LISTENING, c.shownOverlay)
            }
        }
    }

    @Test
    fun listening_strip_pulses_1hz_without_rms() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            onMain { AstaSession.startListening() }
            val heights = ArrayList<Float>()
            repeat(10) {
                Thread.sleep(100L)
                sc.onActivity { heights += c.views!!.strip.currentHeightDp }
            }
            assertTrue("strip moves without RMS: $heights", heights.max() - heights.min() > 4f)
        }
    }

    @Test
    fun cancel_returns_idle_and_hides_indicator() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            onMain { AstaSession.startListening() }
            sc.onActivity { c.views!!.cancelButton.performClick() }
            settle()
            sc.onActivity {
                assertEquals(AvatarState.IDLE, AstaSession.machine.state)
                assertEquals(View.GONE, c.views!!.privacy.visibility)
                assertFalse(engine.isListening)
                assertFalse(c.views!!.strip.isAnimating)
            }
        }
    }

    @Test
    fun permission_denied_shows_error_then_idle() {
        onMain { AstaSession.attachSpeech(engine, hasPermission = { false }, hasRecognizer = { true }) }
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            onMain { AstaSession.startListening() }
            sc.onActivity {
                assertEquals(AvatarState.ERROR, AstaSession.machine.state)
                assertTrue(shown(c.views!!.notice))
                assertTrue(c.views!!.notice.textView.text.contains("izin mikrofon"))
                assertEquals(0, engine.startCount)
            }
            timers.fire(TimeoutKind.ERROR) // the 8 s hold, fired by hand
            sc.onActivity {
                assertEquals(AvatarState.IDLE, AstaSession.machine.state)
                assertFalse(shown(c.views!!.notice))
            }
        }
    }

    @Test
    fun thinking_arc_removed_when_speaking() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            onMain { AstaSession.startListening() }
            onMain { engine.deliver("jam berapa") }
            sc.onActivity {
                assertEquals(AvatarState.THINKING, AstaSession.machine.state)
                assertTrue(shown(c.views!!.arc) && c.views!!.arc.isAnimating)
                assertEquals(AstaText.thinking(AstaSession.settings?.name ?: "Asta"), c.views!!.overlayLabel.text.toString())
            }
            onMain { AstaSession.dispatch(AvatarEvent.TtsStarted) }
            settle(500L)
            sc.onActivity {
                assertFalse(shown(c.views!!.arc))
                assertFalse(c.views!!.arc.isAnimating)
            }
        }
    }

    @Test
    fun caption_advances_per_sentence_and_is_not_restarted_by_rebuild() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            onMain {
                AstaSession.beginCaption(listOf("Halo.", "Ini jawaban."))
                AstaSession.dispatch(AvatarEvent.TtsStarted) // proactive speech from IDLE
            }
            sc.onActivity {
                assertEquals(AvatarState.SPEAKING, AstaSession.machine.state)
                assertEquals("Halo.", c.views!!.caption.activeText.toString())
                assertTrue(shown(c.views!!.miniClock))
            }
            onMain { AstaSession.captionAt(1) }
            sc.onActivity {
                assertEquals("Ini jawaban.", c.views!!.caption.activeText.toString())
                assertEquals("Halo.", c.views!!.caption.previousText?.toString())
                c.detachAll()
                c.buildFor(393f, 852f, UiTestKit.zero, UiTestKit.zero) // rotate
                assertEquals("Ini jawaban.", c.views!!.caption.activeText.toString())
            }
        }
    }

    @Test
    fun card_shows_themed_and_closes_by_ttl() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            val req = JSONObject().put("mode", "card").put("job_id", "j1").put("title", "Tagihan").put("text", "Bayar besok.")
                .put("ttl_s", 1).put("buttons", JSONArray().put(JSONObject().put("id", "ok").put("label", "Oke")))
            sc.onActivity {
                assertTrue(c.cardHost.showCard(req))
                assertEquals(OverlayKind.CARD, c.shownOverlay)
                val card = c.views!!.card
                assertNotNull(card)
                assertEquals("Tagihan", card!!.titleView.text.toString())
                assertEquals(1, card.buttonRow.childCount)
                assertTrue(dp(card.buttonRow.getChildAt(0)) >= 63.5f)
            }
            settle(1_500L)
            sc.onActivity {
                assertNull(c.shownOverlay)
                assertNull(c.views!!.card)
            }
        }
    }

    @Test
    fun card_with_image_or_three_buttons_is_not_taken_by_home() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            sc.onActivity {
                assertFalse(c.cardHost.showCard(JSONObject().put("mode", "card").put("image", "asta/a.png")))
                val three = JSONArray()
                for (id in listOf("a", "b", "c")) three.put(JSONObject().put("id", id).put("label", id))
                assertFalse(c.cardHost.showCard(JSONObject().put("mode", "card").put("buttons", three)))
            }
        }
    }

    @Test
    fun offline_chip_shown_avatar_error_then_idle_and_reconnect_boots() {
        launchAt(817f, 393f).use { sc ->
            val c = controller(sc)
            onMain { AstaSession.onConnection(false) }
            sc.onActivity {
                assertEquals(AvatarState.ERROR, AstaSession.machine.state)
                assertTrue(shown(c.views!!.statusBar.offlineChipView))
                assertEquals(AstaText.OFFLINE_FULL, c.views!!.statusBar.offlineChipView.labelView.text.toString())
                assertNull("offline is not modal", c.shownOverlay)
            }
            timers.fire(TimeoutKind.ERROR)
            sc.onActivity {
                assertEquals(AvatarState.IDLE, AstaSession.machine.state)
                assertTrue(shown(c.views!!.statusBar.offlineChipView))
            }
            onMain { AstaSession.onConnection(true) }
            sc.onActivity {
                assertEquals(AvatarState.BOOT, AstaSession.machine.state)
                assertFalse(shown(c.views!!.statusBar.offlineChipView))
            }
            timers.fire(TimeoutKind.BOOT)
            sc.onActivity { assertEquals(AvatarState.IDLE, AstaSession.machine.state) }
        }
    }
}
