package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.voice.SpeechLanguage
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Task 2.3: default id-ID, language_fallback, explicit-unavailable rejection. */
class SpeechLanguageTest {
    private val sys = Locale.forLanguageTag("en-US")
    private fun only(vararg tags: String): (Locale) -> Boolean {
        val ok = tags.map { Locale.forLanguageTag(it) }.toSet()
        return { it in ok }
    }

    @Test
    fun no_language_uses_configured_default() {
        val c = SpeechLanguage.resolve(null, "id-ID", sys, only("id-ID", "en-US"))
        assertEquals(Locale.forLanguageTag("id-ID"), c.locale)
        assertFalse(c.fallback)
    }

    @Test
    fun configured_default_follows_setting() {
        val c = SpeechLanguage.resolve(null, "ja-JP", sys, only("id-ID", "ja-JP"))
        assertEquals(Locale.forLanguageTag("ja-JP"), c.locale)
    }

    @Test
    fun id_unavailable_falls_back_to_system_and_flags_it() {
        val c = SpeechLanguage.resolve(null, "id-ID", sys, only("en-US"))
        assertEquals(sys, c.locale)
        assertTrue(c.fallback)
    }

    @Test
    fun explicit_language_wins_without_fallback_flag() {
        val c = SpeechLanguage.resolve("zh-TW", "id-ID", sys, only("zh-TW", "id-ID"))
        assertEquals(Locale.forLanguageTag("zh-TW"), c.locale)
        assertFalse(c.fallback)
    }

    @Test
    fun explicit_unavailable_is_rejected_even_if_default_exists() {
        try {
            SpeechLanguage.resolve("xx-YY", "id-ID", sys, only("id-ID", "en-US"))
            fail("expected rejection")
        } catch (e: IllegalArgumentException) {
            assertEquals("requested TTS language is unavailable", e.message)
        }
    }

    @Test
    fun nothing_available_is_rejected() {
        try {
            SpeechLanguage.resolve(null, "id-ID", sys, only())
            fail("expected rejection")
        } catch (e: IllegalArgumentException) {
            assertEquals(SpeechLanguage.UNAVAILABLE, e.message)
        }
    }
}
