package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.ui.AstaText
import ai.muse.gadgeteverywhere.asta.ui.settings.HealthLevel
import ai.muse.gadgeteverywhere.asta.ui.settings.VoiceStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Task 5.7: read-only status lines of Pengaturan → Suara reflect the real conditions. */
class VoiceStatusTest {
    @Test fun default_language_is_first_and_id_id() {
        assertEquals("id-ID", VoiceStatus.LANGUAGES.first().first)
    }

    @Test fun engine_status() {
        assertEquals(HealthLevel.OK, VoiceStatus.engine(VoiceStatus.SHERPA_PACKAGE, true).second)
        assertEquals(HealthLevel.WARN, VoiceStatus.engine("com.google.android.tts", true).second)
        assertEquals(HealthLevel.WARN, VoiceStatus.engine("com.google.android.tts", false).second)
        assertEquals(HealthLevel.BAD, VoiceStatus.engine(null, false).second)
    }

    @Test fun language_status_reports_fallback_honestly() {
        assertEquals(HealthLevel.UNKNOWN, VoiceStatus.language("id-ID", null, false).second)
        assertEquals("id-ID" to HealthLevel.OK, VoiceStatus.language("id-ID", "id-ID", false))
        val fb = VoiceStatus.language("id-ID", "ja-JP", true)
        assertEquals(HealthLevel.WARN, fb.second)
        assertTrue(fb.first.contains("ja-JP") && fb.first.contains("id-ID"))
    }

    @Test fun muse_and_mic_status_never_promise_offline_conversation() {
        for (c in listOf(true, false, null)) assertFalse(VoiceStatus.muse(c).first.contains("offline", ignoreCase = true))
        assertEquals(HealthLevel.OK, VoiceStatus.muse(true).second)
        assertEquals(HealthLevel.BAD, VoiceStatus.muse(false).second)
        assertEquals(HealthLevel.OK, VoiceStatus.microphone(true).second)
        assertEquals(HealthLevel.WARN, VoiceStatus.microphone(false).second)
    }

    @Test fun whisper_is_marked_optional() {
        assertEquals("Tidak terpasang (opsional)", VoiceStatus.whisper(installed = false, backupOn = false).first)
        assertEquals(HealthLevel.BAD, VoiceStatus.whisper(installed = false, backupOn = true).second)
        assertEquals(HealthLevel.OK, VoiceStatus.whisper(installed = true, backupOn = false).second)
    }

    @Test fun backup_switch_label_is_the_spec_sentence() {
        assertEquals("Pengenal suara lokal (cadangan)", AstaText.VOICE_BACKUP)
        assertEquals("Cadangan manual. Akurasi lebih rendah dari mode biasa, dan Muse tetap diperlukan untuk menjawab.", AstaText.VOICE_BACKUP_META)
    }
}
