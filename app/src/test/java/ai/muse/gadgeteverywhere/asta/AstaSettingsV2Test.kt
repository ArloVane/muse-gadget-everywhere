package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import ai.muse.gadgeteverywhere.asta.settings.SettingsStore
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v2 keys (task 2.2): ttsLanguage, guest, proactive.*. Old AstaSettingsTest is untouched. */
class AstaSettingsV2Test {
    private class FakeStore(initial: String = "{}") : SettingsStore {
        var json = JSONObject(initial)
        override fun read(): JSONObject = JSONObject(json.toString())
        override fun write(value: JSONObject) { json = JSONObject(value.toString()) }
    }

    @Test
    fun defaults() {
        val s = AstaSettings(FakeStore())
        assertEquals("id-ID", s.ttsLanguage)
        assertFalse(s.guest)
        assertTrue(s.proactiveBriefing)
        assertTrue(s.proactiveWinddown)
        assertTrue(s.proactiveReminders)
    }

    @Test
    fun restored_after_restart() {
        val store = FakeStore()
        AstaSettings(store).apply {
            ttsLanguage = "ja-JP"
            guest = true
            proactiveBriefing = false
            proactiveReminders = false
        }
        // A fresh instance over the same backing JSON simulates a process restart.
        val r = AstaSettings(store)
        assertEquals("ja-JP", r.ttsLanguage)
        assertTrue(r.guest)
        assertFalse(r.proactiveBriefing)
        assertTrue(r.proactiveWinddown)
        assertFalse(r.proactiveReminders)
    }

    @Test
    fun blank_tts_language_reads_as_default() {
        val store = FakeStore("""{"asta":{"ttsLanguage":"  "}}""")
        assertEquals("id-ID", AstaSettings(store).ttsLanguage)
        val s = AstaSettings(store)
        s.ttsLanguage = ""
        assertEquals("id-ID", s.ttsLanguage)
    }

    @Test
    fun writes_preserve_other_keys() {
        val store = FakeStore("""{"notify_muse":true,"asta":{"name":"Rin"}}""")
        val s = AstaSettings(store)
        s.guest = true
        s.proactiveWinddown = false
        assertTrue(store.json.getBoolean("notify_muse"))
        assertEquals("Rin", s.name)
        assertFalse(s.proactiveWinddown)
        assertTrue(s.proactiveBriefing)
    }

    @Test
    fun malformed_proactive_object_reads_as_defaults() {
        val store = FakeStore("""{"asta":{"proactive":"nope","guest":"x"}}""")
        val s = AstaSettings(store)
        assertTrue(s.proactiveBriefing)
        assertFalse(s.guest)
    }
}
