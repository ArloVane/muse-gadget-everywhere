package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.data.QuietGate
import ai.muse.gadgeteverywhere.asta.voice.RecFile
import ai.muse.gadgeteverywhere.asta.voice.RecordGate
import ai.muse.gadgeteverywhere.asta.voice.RecordRefusal
import ai.muse.gadgeteverywhere.asta.voice.VoiceRecordPolicy
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tasks 5.2/5.3: pure recorder limits, naming, retention, metadata and voice.record refusals. */
class VoiceRecordPolicyTest {

    // ------------------------------------------------------------------ max_seconds

    @Test fun max_seconds_default_and_bounds() {
        assertEquals(15, VoiceRecordPolicy.parseMaxSeconds(JSONObject()))
        assertEquals(1, VoiceRecordPolicy.parseMaxSeconds(JSONObject().put("max_seconds", 1)))
        assertEquals(30, VoiceRecordPolicy.parseMaxSeconds(JSONObject().put("max_seconds", 30)))
        assertEquals(10, VoiceRecordPolicy.parseMaxSeconds(JSONObject().put("max_seconds", 10.0)))
    }

    @Test fun invalid_max_seconds_is_rejected() {
        for (bad in listOf<Any>(0, 31, -5, "10", 10.5, true)) {
            assertThrows("$bad", IllegalArgumentException::class.java) {
                VoiceRecordPolicy.parseMaxSeconds(JSONObject().put("max_seconds", bad))
            }
        }
        val e = assertThrows(IllegalArgumentException::class.java) {
            VoiceRecordPolicy.parseMaxSeconds(JSONObject().put("seconds", 5))
        }
        assertEquals("unknown parameters", e.message)
    }

    // ------------------------------------------------------------------ naming

    @Test fun file_names_are_neutral_and_recognised() {
        val name = VoiceRecordPolicy.fileName(1_733_400_000_000L, 7)
        assertEquals("rec-1733400000000-7.ogg", name)
        assertEquals("voice/rec-1733400000000-7.ogg", VoiceRecordPolicy.relativePath(name))
        assertTrue(VoiceRecordPolicy.isRecording(name))
        assertTrue(VoiceRecordPolicy.isRecording(VoiceRecordPolicy.fileName(5, 12_345))) // seq wraps to 4 digits
        for (other in listOf(".rec-1-0.ogg.part", "rec-1-0.wav", "halo-asta.ogg", "rec-abc-1.ogg", "notes.json")) {
            assertFalse(other, VoiceRecordPolicy.isRecording(other))
        }
    }

    // ------------------------------------------------------------------ retention

    private val min = 60_000L

    @Test fun files_older_than_ten_minutes_are_deleted() {
        val now = 100 * min
        val files = listOf(RecFile("rec-1-0.ogg", now - 11 * min), RecFile("rec-2-1.ogg", now - 9 * min))
        assertEquals(listOf("rec-1-0.ogg"), VoiceRecordPolicy.toDelete(files, now).map { it.name })
    }

    @Test fun more_than_three_files_drop_the_oldest() {
        val now = 100 * min
        val files = (1..5).map { RecFile("rec-$it-$it.ogg", now - (6 - it) * 1_000L) }
        assertEquals(setOf("rec-1-1.ogg", "rec-2-2.ogg"), VoiceRecordPolicy.toDelete(files, now).map { it.name }.toSet())
    }

    @Test fun other_workspace_files_are_never_touched() {
        val now = 100 * min
        val files = listOf(RecFile("notes.json", 0L), RecFile(".rec-9-0.ogg.part", 0L), RecFile("photo.jpg", 0L))
        assertTrue(VoiceRecordPolicy.toDelete(files, now).isEmpty())
    }

    // ------------------------------------------------------------------ metadata / empty

    @Test fun result_payload_matches_the_spec() {
        val r = VoiceRecordPolicy.result("voice/rec-1-0.ogg", 4_010, 9_876)
        assertEquals(setOf("ok", "path", "duration_ms", "size_bytes", "format", "sample_rate", "channels"), r.keys().asSequence().toSet())
        assertEquals(true, r.get("ok"))
        assertEquals("ogg/opus", r.getString("format"))
        assertEquals(16_000, r.getInt("sample_rate"))
        assertEquals(1, r.getInt("channels"))
    }

    @Test fun event_data_carries_only_path_and_metadata() {
        val d = VoiceRecordPolicy.eventData("voice/rec-1-0.ogg", 4_010, 9_876)
        assertEquals(setOf("path", "duration_ms", "size_bytes"), d.keys().asSequence().toSet())
    }

    @Test fun empty_recordings_are_detected() {
        assertTrue(VoiceRecordPolicy.isEmpty(299, 1_000, 10_000)) // < 300 ms
        assertTrue(VoiceRecordPolicy.isEmpty(2_000, 0, 10_000)) // no bytes
        assertTrue(VoiceRecordPolicy.isEmpty(2_000, 1_000, 100)) // silence
        assertFalse(VoiceRecordPolicy.isEmpty(300, 1_000, VoiceRecordPolicy.MIN_PEAK_AMPLITUDE))
    }

    @Test fun duration_is_clamped_to_max_plus_200ms() {
        assertEquals(4_000L, VoiceRecordPolicy.durationMs(1_000, 5_000, 10))
        assertEquals(8_200L, VoiceRecordPolicy.durationMs(0, 8_900, 8))
        assertEquals(0L, VoiceRecordPolicy.durationMs(5_000, 4_000, 8))
    }

    // ------------------------------------------------------------------ refusals

    private fun gate(
        api: Boolean = true, perm: Boolean = true, rec: Boolean = false,
        quiet: Boolean = false, busy: Boolean = false, visible: Boolean = true,
    ) = RecordGate.check(api, perm, rec, quiet, busy, visible)

    @Test fun refusals_in_order() {
        assertNull(gate())
        assertEquals(RecordRefusal.UNSUPPORTED, gate(api = false, perm = false))
        assertEquals(RecordRefusal.PERMISSION, gate(perm = false, rec = true))
        assertEquals(RecordRefusal.IN_PROGRESS, gate(rec = true, quiet = true))
        assertEquals(RecordRefusal.QUIET, gate(quiet = true, busy = true))
        assertEquals(RecordRefusal.MIC_BUSY, gate(busy = true, visible = false))
        assertEquals(RecordRefusal.NO_INDICATOR, gate(visible = false))
        assertEquals("recording in progress", RecordRefusal.IN_PROGRESS.message)
        assertEquals("quiet_hours", RecordRefusal.QUIET.message)
    }

    @Test fun quiet_hours_block_recording_unless_owner_interacted_within_120s() {
        val now = 1_000_000L
        fun q(quiet: Boolean, last: Long) = QuietGate(nowMs = { now }, isQuiet = { quiet }, lastUserInteractionMs = { last })
        val e = assertThrows(IllegalStateException::class.java) { q(true, 0L).checkRecording() }
        assertEquals("quiet_hours", e.message)
        q(true, now - 120_000).checkRecording()
        q(true, now - 5_000).checkRecording()
        q(false, 0L).checkRecording()
        assertThrows(IllegalStateException::class.java) { q(true, now - 120_001).checkRecording() }
    }
}
