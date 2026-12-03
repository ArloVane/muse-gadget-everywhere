package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.session.ErrorCause
import ai.muse.gadgeteverywhere.asta.ui.ArcMath
import ai.muse.gadgeteverywhere.asta.ui.AstaText
import ai.muse.gadgeteverywhere.asta.ui.CardRules
import ai.muse.gadgeteverywhere.asta.ui.ErrorText
import ai.muse.gadgeteverywhere.asta.ui.StripMath
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure parts of the overlays (spec overlays; DESIGN-BRIEF 2.7). */
class OverlayMathTest {

    @Test
    fun strip_height_between_8_and_24_dp() {
        assertEquals(8f, StripMath.heightDp(0f), 0.001f)
        assertEquals(24f, StripMath.heightDp(1f), 0.001f)
        assertEquals(24f, StripMath.heightDp(5f), 0.001f)
        assertEquals(8f, StripMath.heightDp(-1f), 0.001f)
    }

    @Test
    fun rms_maps_into_unit_range_and_nan_is_silent() {
        assertEquals(0f, StripMath.levelFromRms(-10f), 0f)
        assertEquals(1f, StripMath.levelFromRms(30f), 0f)
        assertEquals(0f, StripMath.levelFromRms(Float.NaN), 0f)
        assertTrue(StripMath.levelFromRms(4f) in 0.4f..0.6f)
    }

    @Test
    fun pulse_is_1hz_when_no_rms() {
        // Low at 0 and 1000 ms, high at 500 ms: one full period per second.
        assertEquals(0f, StripMath.pulse(0L), 0.001f)
        assertEquals(1f, StripMath.pulse(500L), 0.001f)
        assertEquals(0f, StripMath.pulse(1000L), 0.001f)
        assertEquals(StripMath.pulse(250L), StripMath.pulse(1250L), 0.0001f)
        // Without any RMS the target follows the pulse (never stuck).
        assertEquals(StripMath.pulse(500L), StripMath.target(500L, 0L, 0.9f), 0.0001f)
    }

    @Test
    fun fresh_rms_wins_stale_rms_falls_back_to_pulse() {
        assertEquals(0.7f, StripMath.target(10_000L, 9_800L, 0.7f), 0f)
        assertEquals(StripMath.pulse(10_000L), StripMath.target(10_000L, 9_000L, 0.7f), 0.0001f)
    }

    @Test
    fun arc_turns_once_per_1600_ms() {
        assertEquals(0f, ArcMath.angle(0L), 0.001f)
        assertEquals(180f, ArcMath.angle(800L), 0.001f)
        assertEquals(0f, ArcMath.angle(1600L), 0.001f)
        assertEquals(90f, ArcMath.SWEEP_DEG, 0f)
        assertEquals(4f, ArcMath.STROKE_DP, 0f)
    }

    @Test
    fun card_without_image_and_two_buttons_fits_home() {
        val req = JSONObject().put("mode", "card").put("title", "T")
            .put("buttons", JSONArray().put(btn("a")).put(btn("b")))
        assertTrue(CardRules.fitsHome(req))
        assertFalse(CardRules.fitsHome(JSONObject(req.toString()).put("image", "asta/x.png")))
        assertFalse(CardRules.fitsHome(JSONObject(req.toString()).put("buttons", JSONArray().put(btn("a")).put(btn("b")).put(btn("c")))))
        assertFalse(CardRules.fitsHome(JSONObject().put("mode", "media")))
    }

    @Test
    fun card_closes_after_20s_only_without_buttons() {
        assertEquals(20_000L, CardRules.closeAfterMs(JSONObject().put("mode", "card")))
        assertNull(CardRules.closeAfterMs(JSONObject().put("buttons", JSONArray().put(btn("a")))))
        assertEquals(5_000L, CardRules.closeAfterMs(JSONObject().put("ttl_s", 5).put("buttons", JSONArray().put(btn("a")))))
    }

    @Test
    fun error_sentences_use_the_nickname_and_never_muse() {
        for (cause in ErrorCause.values()) {
            val s = ErrorText.forCause(cause, "Bintang")
            assertTrue(s.isNotBlank())
            assertFalse(s.contains("Muse"))
            assertFalse(s.contains("Asta"))
        }
        assertEquals("Bintang nggak nangkep, coba lagi ya", ErrorText.forCause(ErrorCause.MISHEARD, "Bintang"))
        assertEquals("Bintang mikir…", AstaText.thinking("Bintang"))
    }

    private fun btn(id: String) = JSONObject().put("id", id).put("label", id)
}
