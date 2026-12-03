package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.data.ManualRange
import ai.muse.gadgeteverywhere.asta.settings.Accent
import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import ai.muse.gadgeteverywhere.asta.settings.NightSetting
import ai.muse.gadgeteverywhere.asta.settings.OrientationMode
import ai.muse.gadgeteverywhere.asta.settings.SettingsStore
import java.time.DayOfWeek
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AstaSettingsTest {
    private class FakeStore(initial: String = "{}") : SettingsStore {
        var json = JSONObject(initial)
        override fun read(): JSONObject = JSONObject(json.toString())
        override fun write(value: JSONObject) { json = JSONObject(value.toString()) }
    }

    @Test
    fun defaults() {
        val s = AstaSettings(FakeStore())
        assertEquals("Asta", s.name)
        assertEquals(Accent.GOLD, s.accent)
        assertTrue(s.clock24)
        assertEquals("", s.glanceText)
        assertEquals(0.6f, s.brightnessDay, 0f)
        assertEquals(0.1f, s.brightnessNight, 0f)
        assertEquals(NightSetting.AUTO, s.nightMode)
        assertFalse(s.clockOffAtNight)
        assertEquals(15, s.idleFps)
        assertEquals(OrientationMode.AUTO, s.orientation)
        assertTrue(s.quietFollowDynamic)
        assertEquals(ManualRange(1380, 420, DayOfWeek.values().toSet()), s.quietManual)
        assertEquals(15, s.sleepAfterMin)
    }

    @Test
    fun blank_name_rejected() {
        val s = AstaSettings(FakeStore())
        assertFalse(s.setName("   "))
        assertFalse(s.setName(""))
        assertEquals("Asta", s.name)
    }

    @Test
    fun long_name_rejected() {
        val s = AstaSettings(FakeStore())
        assertFalse(s.setName("A".repeat(17)))
        assertEquals("Asta", s.name)
        assertTrue(s.setName("A".repeat(16)))
        assertEquals("A".repeat(16), s.name)
    }

    @Test
    fun name_trimmed_and_counted_per_code_point() {
        val s = AstaSettings(FakeStore())
        assertTrue(s.setName("  Bintang  "))
        assertEquals("Bintang", s.name)
        val emoji16 = "😀".repeat(16) // 32 UTF-16 units, 16 code points
        assertTrue(s.setName(emoji16))
        assertFalse(s.setName("😀".repeat(17)))
        assertEquals(emoji16, s.name)
    }

    @Test
    fun legacy_keys_untouched() {
        val store = FakeStore("""{"token":"x"}""")
        val s = AstaSettings(store)
        assertTrue(s.setName("Bintang"))
        assertEquals("x", store.json.getString("token"))
        assertEquals("Bintang", store.json.getJSONObject("asta").getString("name"))
        assertEquals("Bintang", AstaSettings(store).name)
    }

    @Test
    fun values_round_trip() {
        val store = FakeStore()
        val s = AstaSettings(store)
        s.accent = Accent.GREEN
        s.clock24 = false
        s.nightMode = NightSetting.ALWAYS
        s.orientation = OrientationMode.LOCK_PORTRAIT
        s.idleFps = 30
        s.quietManual = ManualRange(60, 120, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY))
        val r = AstaSettings(store)
        assertEquals(Accent.GREEN, r.accent)
        assertFalse(r.clock24)
        assertEquals(NightSetting.ALWAYS, r.nightMode)
        assertEquals(OrientationMode.LOCK_PORTRAIT, r.orientation)
        assertEquals(30, r.idleFps)
        assertEquals(ManualRange(60, 120, setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY)), r.quietManual)
    }

    @Test
    fun corrupt_values_fall_back_to_defaults() {
        val store = FakeStore("""{"asta":{"accent":"purple","idleFps":99,"name":"  "}}""")
        val s = AstaSettings(store)
        assertEquals(Accent.GOLD, s.accent)
        assertEquals(15, s.idleFps)
        assertEquals("Asta", s.name)
    }
}
