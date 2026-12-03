package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.night.BrightnessPlan
import ai.muse.gadgeteverywhere.asta.night.DayNight
import ai.muse.gadgeteverywhere.asta.night.NightPolicy
import ai.muse.gadgeteverywhere.asta.settings.NightSetting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NightPolicyTest {
    @Test
    fun auto_quiet_is_night() = assertEquals(DayNight.NIGHT, NightPolicy.decide(NightSetting.AUTO, true))

    @Test
    fun auto_not_quiet_is_day() = assertEquals(DayNight.DAY, NightPolicy.decide(NightSetting.AUTO, false))

    @Test
    fun always_is_night() {
        assertEquals(DayNight.NIGHT, NightPolicy.decide(NightSetting.ALWAYS, false))
        assertEquals(DayNight.NIGHT, NightPolicy.decide(NightSetting.ALWAYS, true))
    }

    @Test
    fun off_quiet_is_day() {
        assertEquals(DayNight.DAY, NightPolicy.decide(NightSetting.OFF, true))
        assertEquals(DayNight.DAY, NightPolicy.decide(NightSetting.OFF, false))
    }

    @Test
    fun brightness_below_system_min_uses_overlay() {
        val r = BrightnessPlan.compute(0.10f, 0.60f, 0.10f)
        assertEquals(0.10f, r.windowBrightness, 0.0001f)
        assertTrue(r.overlayAlpha > 0f && r.overlayAlpha <= 0.5f)
        assertEquals(0.4f, r.overlayAlpha, 0.001f)
    }

    @Test
    fun brightness_above_system_min_no_overlay() {
        val r = BrightnessPlan.compute(0.60f, 0.60f, 0.10f)
        assertEquals(0f, r.overlayAlpha, 0f)
        assertEquals(0.36f, r.windowBrightness, 0.0001f)
    }

    @Test
    fun overlay_alpha_capped_at_half() {
        val r = BrightnessPlan.compute(0.01f, 0.60f, 0.10f)
        assertEquals(0.5f, r.overlayAlpha, 0f)
    }
}
