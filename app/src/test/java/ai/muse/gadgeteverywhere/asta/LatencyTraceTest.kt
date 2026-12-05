package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.voice.LatencyCsv
import ai.muse.gadgeteverywhere.asta.voice.LatencyLog
import ai.muse.gadgeteverywhere.asta.voice.LatencyTrace
import ai.muse.gadgeteverywhere.asta.voice.Mark
import ai.muse.gadgeteverywhere.asta.voice.VoiceMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Task 5.1: pure latency markers T0–T5, CSV row, 500-row cap, numbers only (spec voice-loop). */
class LatencyTraceTest {
    @get:Rule val tmp = TemporaryFolder()

    private var now = 1_000L
    private fun trace(mode: VoiceMode = VoiceMode.CLOUD) = LatencyTrace(mode) { now }

    private fun markAt(t: LatencyTrace, m: Mark, at: Long) { now = at; t.mark(m) }

    @Test fun header_is_exactly_the_spec_columns() {
        assertEquals("waktu_epoch,mode,T1-T0,T2-T1,T3-T2,T4-T3,T5-T4,T5-T0,sukses", LatencyCsv.HEADER)
    }

    @Test fun cloud_success_row_has_all_stages_and_total_equals_sum() {
        val t = trace()
        markAt(t, Mark.T0, 1_000); markAt(t, Mark.T1, 1_120); markAt(t, Mark.T2, 1_150)
        markAt(t, Mark.T3, 1_900); markAt(t, Mark.T4, 4_400); markAt(t, Mark.T5, 4_700)
        val row = t.row(1_733_400_000_000L, success = true)
        assertEquals("1733400000000,cloud,120,30,750,2500,300,3700,1", row)
        val cols = row.split(",")
        val stages = cols.subList(2, 7).sumOf { it.toLong() }
        assertTrue(Math.abs(stages - cols[7].toLong()) <= 5)
    }

    @Test fun only_the_first_value_of_a_marker_counts() {
        val t = trace()
        markAt(t, Mark.T4, 500)
        now = 900
        assertFalse(t.mark(Mark.T4)) // a second speech.say never moves T4
        assertEquals(500L, t.at(Mark.T4))
        assertTrue(t.has(Mark.T4))
        assertFalse(t.has(Mark.T5))
    }

    @Test fun no_answer_row_has_no_t4_t5_and_sukses_0() {
        val t = trace()
        markAt(t, Mark.T0, 0); markAt(t, Mark.T1, 100); markAt(t, Mark.T2, 130)
        assertEquals("5,cloud,100,30,,,,,0", t.row(5, success = false))
    }

    @Test fun missing_t3_leaves_both_neighbouring_columns_empty_but_keeps_the_total() {
        val t = trace()
        markAt(t, Mark.T0, 0); markAt(t, Mark.T1, 100); markAt(t, Mark.T2, 150)
        markAt(t, Mark.T4, 3_150); markAt(t, Mark.T5, 3_400)
        assertEquals("9,cloud,100,50,,,250,3400,1", t.row(9, success = true))
    }

    @Test fun local_mode_uses_lokal_and_never_has_t3() {
        val t = trace(VoiceMode.LOCAL)
        markAt(t, Mark.T0, 0); markAt(t, Mark.T1, 900); markAt(t, Mark.T2, 950)
        markAt(t, Mark.T4, 2_950); markAt(t, Mark.T5, 3_200)
        assertEquals("7,lokal,900,50,,,250,3200,1", t.row(7, success = true))
    }

    @Test fun negative_differences_are_never_written() {
        assertEquals("1,cloud,,,,,,,0", LatencyCsv.row(1, VoiceMode.CLOUD, 500, 100, null, null, null, null, false))
    }

    @Test fun row_holds_numbers_and_mode_only() {
        val t = trace()
        for ((i, m) in Mark.values().withIndex()) markAt(t, m, 1_000L + i * 10)
        val row = t.row(1_733_400_000_000L, success = true)
        assertTrue(row, Regex("[0-9]+,(cloud|lokal)(,[0-9]*){6},[01]").matches(row))
        assertFalse(row.contains("voice/"))
    }

    @Test fun csv_keeps_header_and_the_newest_500_rows() {
        var lines: List<String> = emptyList()
        for (i in 1..520) lines = LatencyCsv.append(lines, "$i,cloud,1,1,,,1,3,1")
        assertEquals(501, lines.size)
        assertEquals(LatencyCsv.HEADER, lines.first())
        assertTrue(lines[1].startsWith("21,"))
        assertTrue(lines.last().startsWith("520,"))
        // A header in the middle or blank lines never count as data.
        val again = LatencyCsv.append(listOf("", LatencyCsv.HEADER, "1,cloud,,,,,,,0"), "2,cloud,,,,,,,0")
        assertEquals(listOf(LatencyCsv.HEADER, "1,cloud,,,,,,,0", "2,cloud,,,,,,,0"), again)
    }

    @Test fun log_file_appends_and_caps() {
        val file = tmp.root.resolve("asta-state").resolve(LatencyLog.NAME)
        val log = LatencyLog(file)
        for (i in 1..503) log.write("$i,lokal,1,1,,,1,3,1")
        val lines = file.readLines()
        assertEquals(LatencyCsv.HEADER, lines.first())
        assertEquals(500, lines.size - 1)
        assertTrue(lines[1].startsWith("4,"))
        assertFalse(tmp.root.resolve("asta-state").resolve(LatencyLog.NAME + ".tmp").exists())
    }
}
