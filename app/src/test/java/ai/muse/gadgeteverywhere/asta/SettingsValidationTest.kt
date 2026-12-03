package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import ai.muse.gadgeteverywhere.asta.settings.OrientationMode
import ai.muse.gadgeteverywhere.asta.ui.AstaText
import ai.muse.gadgeteverywhere.asta.ui.OrientationController
import ai.muse.gadgeteverywhere.asta.ui.settings.HealthFormatter
import ai.muse.gadgeteverywhere.asta.ui.settings.HealthLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure rules behind the Settings screen (spec settings, orientation-rotation, screen-navigation). */
class SettingsValidationTest {

    @Test
    fun temperature_null_is_unavailable() {
        assertEquals("tidak tersedia", HealthFormatter.temperature(null))
        assertEquals("tidak tersedia", HealthFormatter.temperature(Double.NaN))
        assertEquals("31,5 °C", HealthFormatter.temperature(31.5))
        assertEquals(HealthLevel.UNKNOWN, HealthFormatter.temperatureLevel(null))
        assertEquals(HealthLevel.WARN, HealthFormatter.temperatureLevel(40.0))
        assertEquals(HealthLevel.BAD, HealthFormatter.temperatureLevel(42.5))
    }

    @Test
    fun battery_format() {
        assertEquals("82% · mengisi", HealthFormatter.battery(82.0, true))
        assertEquals("15% · tidak mengisi", HealthFormatter.battery(15.4, false))
        assertEquals("50%", HealthFormatter.battery(50.0, null))
        assertEquals("tidak tersedia", HealthFormatter.battery(null, true))
        assertEquals(HealthLevel.OK, HealthFormatter.batteryLevel(5.0, true))
        assertEquals(HealthLevel.BAD, HealthFormatter.batteryLevel(5.0, false))
    }

    @Test
    fun uptime_format() {
        assertEquals("0 m", HealthFormatter.uptime(30_000L))
        assertEquals("2 j 15 m", HealthFormatter.uptime((2 * 60 + 15) * 60_000L))
        assertEquals("1 hari 3 j", HealthFormatter.uptime((27 * 60 + 5) * 60_000L))
        assertEquals("tidak tersedia", HealthFormatter.uptime(-1L))
    }

    @Test
    fun connection_values_never_zero() {
        assertEquals("tidak tersedia", HealthFormatter.connection(null))
        assertEquals(AstaText.CONNECTED, HealthFormatter.connection(true))
        assertEquals(AstaText.DISCONNECTED, HealthFormatter.connection(false))
    }

    @Test
    fun name_rules() {
        assertNull(AstaSettings.normalizeName(""))
        assertNull(AstaSettings.normalizeName("   "))
        assertNull(AstaSettings.normalizeName("x".repeat(17)))
        assertEquals("Bintang", AstaSettings.normalizeName("  Bintang "))
        // Counted per code point: 16 emoji (32 UTF-16 chars) is still a valid nickname.
        assertNotNull(AstaSettings.normalizeName("😀".repeat(16)))
        assertNull(AstaSettings.normalizeName("😀".repeat(17)))
        assertEquals("Ä-ß_ñ!", AstaSettings.normalizeName("Ä-ß_ñ!"))
    }

    @Test
    fun orientation_row_has_exactly_three_options_mapped_to_sensor_modes() {
        assertEquals(3, OrientationMode.values().size)
        // ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR = 10, SENSOR_LANDSCAPE = 6, SENSOR_PORTRAIT = 7.
        assertEquals(10, OrientationController.map(OrientationMode.AUTO))
        assertEquals(6, OrientationController.map(OrientationMode.LOCK_LANDSCAPE))
        assertEquals(7, OrientationController.map(OrientationMode.LOCK_PORTRAIT))
    }

    @Test
    fun empty_states_have_no_fake_data() {
        val digits = Regex("[0-9]")
        for (s in listOf(AstaScreen.INBOX, AstaScreen.TODAY, AstaScreen.HOME_MEDIA, AstaScreen.TOOLS)) {
            val sentence = AstaText.emptySentence(s)
            assertTrue(sentence.isNotBlank())
            assertFalse("$s sentence has numbers", digits.containsMatchIn(sentence))
            assertFalse(sentence.contains("Muse"))
            assertTrue(AstaText.screenTitle(s).isNotBlank())
        }
        assertEquals("Belum ada foto", AstaText.FRAME_EMPTY)
    }
}
