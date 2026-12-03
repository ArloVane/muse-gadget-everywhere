package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.AvatarView
import ai.muse.gadgeteverywhere.asta.avatar.BoundedAssetCache
import android.content.Context
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AvatarViewTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val maxBytes = 16L * 1024 * 1024

    private fun fakeLoader(failOn: Set<String> = emptySet()): (String) -> Bitmap = { name ->
        if (name in failOn) throw java.io.IOException("missing $name")
        Bitmap.createBitmap(880, 880, Bitmap.Config.ARGB_8888)
    }

    private fun newCache(loader: (String) -> Bitmap) =
        BoundedAssetCache<Bitmap>(maxBytes, { it.byteCount.toLong() }, loader)

    private fun newView(cache: BoundedAssetCache<Bitmap>, loader: (String) -> Bitmap): AvatarView {
        var v: AvatarView? = null
        instrumentation.runOnMainSync { v = AvatarView(context, cache, loader) }
        return v!!
    }

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync { block() }

    private fun waitUntil(timeoutMs: Long = 3000, cond: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            if (cond()) return true
            Thread.sleep(20)
        }
        return cond()
    }

    private fun settle(view: AvatarView, state: AvatarState, animate: Boolean) {
        onMain { view.showState(state, animate) }
        assertTrue("transition to $state did not finish", waitUntil { view.lastTransitionMs >= 0 })
    }

    @Test
    fun transition_idle_to_listening_within_500ms() {
        val loader = fakeLoader()
        val view = newView(newCache(loader), loader)
        settle(view, AvatarState.IDLE, false)
        settle(view, AvatarState.LISTENING, true)
        assertTrue("took ${view.lastTransitionMs} ms", view.lastTransitionMs <= 500)
    }

    @Test
    fun cache_total_le_16mb_after_transition() {
        val loader = fakeLoader()
        val cache = newCache(loader)
        val view = newView(cache, loader)
        settle(view, AvatarState.IDLE, false)
        settle(view, AvatarState.LISTENING, true)
        // Old pair is released once the transition is over (retain runs on the decode thread).
        assertTrue(
            "idle pair still cached",
            waitUntil { !cache.contains("asta_idle_base") && !cache.contains("asta_idle_blink") },
        )
        assertTrue(cache.totalBytes <= 16L * 1024 * 1024)
        assertTrue(cache.contains("asta_listen_base"))
    }

    @Test
    fun missing_asset_falls_back_to_idle() {
        val loader = fakeLoader(failOn = setOf("asta_think_base"))
        val view = newView(newCache(loader), loader)
        settle(view, AvatarState.IDLE, false)
        settle(view, AvatarState.THINKING, true) // must not crash
        assertEquals("asta_idle_base", view.shownAsset)
        // The Log.e("AvatarView", "avatar asset failed: asta_think_base") line is checked in logcat on device.
    }

    @Test
    fun missing_idle_asset_blanks_without_crash() {
        val loader = fakeLoader(failOn = setOf("asta_idle_base", "asta_listen_base"))
        val view = newView(newCache(loader), loader)
        settle(view, AvatarState.LISTENING, false)
        assertEquals(null, view.shownAsset)
    }

    @Test
    fun no_frames_when_stopped() {
        val loader = fakeLoader()
        val view = newView(newCache(loader), loader)
        settle(view, AvatarState.IDLE, false)
        assertTrue("clock should run while idle", waitUntil { view.frameClock.isRunning })
        onMain { view.onStopped() }
        assertFalse(view.frameClock.isRunning)
    }

    @Test
    fun night_filter_matrix() {
        val m = AvatarView.nightMatrix()
        assertEquals(20, m.size)
        val eps = 1e-4f
        // Red row = luminance weights scaled by 0.35 (sum 0.35 for a grey input).
        assertEquals(0.35f, m[0] + m[1] + m[2], eps)
        // Green and blue rows = red row x 0.15.
        for (i in 0..2) {
            assertEquals(m[i] * 0.15f, m[5 + i], eps)
            assertEquals(m[i] * 0.15f, m[10 + i], eps)
        }
        // Alpha untouched.
        assertEquals(1f, m[18], eps)
        assertEquals(0f, m[15] + m[16] + m[17] + m[19], eps)
        // The view accepts the filter without crashing.
        val loader = fakeLoader()
        val view = newView(newCache(loader), loader)
        onMain { view.setNightFilter(true) }
        onMain { view.setNightFilter(false) }
    }

    @Test
    fun breath_scale_reset_outside_idle() {
        val loader = fakeLoader()
        val view = newView(newCache(loader), loader)
        settle(view, AvatarState.IDLE, false)
        assertTrue("breathing never started", waitUntil(4000) { view.breathScaleY > 1.0005f })
        settle(view, AvatarState.LISTENING, true)
        Thread.sleep(300) // more frames must not re-apply breathing
        assertEquals(1f, view.breathScaleY, 0f)
        settle(view, AvatarState.SLEEP, false)
        assertEquals(1f, view.breathScaleY, 0f)
    }

    @Test
    fun no_decode_on_reshow_same_state() {
        val loader = fakeLoader()
        val cache = newCache(loader)
        val view = newView(cache, loader)
        settle(view, AvatarState.IDLE, false)
        // Wait for the blink partner to be decoded too, so the count is stable.
        assertTrue(waitUntil { cache.contains("asta_idle_blink") })
        val before = cache.decodeCount
        onMain { view.showState(AvatarState.IDLE, true) }
        Thread.sleep(200)
        assertEquals(before, cache.decodeCount)
        assertNotNull(view.shownAsset)
    }
}
