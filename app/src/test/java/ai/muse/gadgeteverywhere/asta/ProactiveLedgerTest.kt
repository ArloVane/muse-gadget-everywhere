package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.proactive.Ledger
import ai.muse.gadgeteverywhere.asta.proactive.LedgerOutcome
import ai.muse.gadgeteverywhere.asta.proactive.LedgerRecord
import ai.muse.gadgeteverywhere.asta.proactive.LedgerStore
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Task 4.2: proactive ledger — at most once per key, survives restart, 14-day cleanup. */
class ProactiveLedgerTest {
    @get:Rule val tmp = TemporaryFolder()

    private val zone = ZoneId.of("Asia/Tokyo")
    private val now = Instant.parse("2026-12-05T01:00:00Z") // 10:00 JST
    private fun sent(vararg keys: String, at: Instant = now) = LedgerRecord(keys.toList(), at.toEpochMilli(), LedgerOutcome.SENT)

    @Test
    fun sent_closed_and_counts() {
        val l = Ledger.EMPTY
            .with(sent("a", "b"))
            .with(LedgerRecord(listOf("c"), now.toEpochMilli(), LedgerOutcome.DROPPED, "expired"))
            .with(LedgerRecord(listOf("w"), now.toEpochMilli(), LedgerOutcome.SNOOZED))
        assertTrue(l.wasSent("a") && l.wasSent("b"))
        assertFalse(l.wasSent("c"))
        assertTrue(l.isClosed("c"))
        assertFalse("a snooze does not close a key", l.isClosed("w"))
        assertEquals("a grouped delivery counts once", 1, l.sentOn(LocalDate.of(2026, 12, 5), zone))
        assertEquals(now, l.lastSentAt())
    }

    @Test
    fun day_count_uses_local_calendar_day() {
        // 23:59 JST on Dec 4 and 00:01 JST on Dec 5.
        val l = Ledger.EMPTY.with(sent("x", at = Instant.parse("2026-12-04T14:59:00Z")))
            .with(sent("y", at = Instant.parse("2026-12-04T15:01:00Z")))
        assertEquals(1, l.sentOn(LocalDate.of(2026, 12, 4), zone))
        assertEquals(1, l.sentOn(LocalDate.of(2026, 12, 5), zone))
    }

    @Test
    fun json_round_trip() {
        val l = Ledger.EMPTY.with(sent("a"))
            .with(LedgerRecord(listOf("w"), 5L, LedgerOutcome.ACCEPTED, untilMs = 99L))
            .with(LedgerRecord(listOf("r"), 6L, LedgerOutcome.DROPPED, "daily_cap"))
        assertEquals(l, Ledger.fromJson(l.toJson()))
    }

    @Test
    fun survives_restart() {
        val dir = tmp.newFolder("files")
        val a = LedgerStore(dir)
        a.load(now)
        assertTrue(a.append(listOf(sent("briefing:2026-12-05:card")), now))
        assertTrue(File(dir, "asta-state/proactive-ledger.json").isFile)

        val b = LedgerStore(dir) // new process
        assertTrue(b.load(now).wasSent("briefing:2026-12-05:card"))
    }

    @Test
    fun entries_older_than_14_days_are_pruned() {
        val dir = tmp.newFolder("files")
        val s = LedgerStore(dir)
        s.load(now)
        val old = now.minusSeconds(15L * 86_400)
        val recent = now.minusSeconds(13L * 86_400)
        s.append(listOf(sent("old", at = old), sent("recent", at = recent)), old)
        val reloaded = LedgerStore(dir).load(now)
        assertFalse(reloaded.wasSent("old"))
        assertTrue(reloaded.wasSent("recent"))
    }

    @Test
    fun corrupt_file_reads_empty_and_is_backed_up_on_next_save() {
        val dir = tmp.newFolder("files")
        val f = File(dir, "asta-state/proactive-ledger.json")
        f.parentFile!!.mkdirs()
        f.writeText("{broken")
        val s = LedgerStore(dir)
        assertTrue(s.load(now).records.isEmpty())
        assertTrue(s.append(listOf(sent("a")), now))
        assertTrue(File(dir, "asta-state/proactive-ledger.json.bak").isFile)
        assertTrue(LedgerStore(dir).load(now).wasSent("a"))
    }

    @Test
    fun size_guard_keeps_newest_and_fits() {
        val dir = tmp.newFolder("files")
        val s = LedgerStore(dir)
        s.load(now)
        val longKey = "reminder:" + "x".repeat(300)
        for (i in 0 until 300) s.append(listOf(sent("$longKey:$i", at = now.plusMillis(i.toLong()))), now)
        val f = File(dir, "asta-state/proactive-ledger.json")
        assertTrue(f.length() <= LedgerStore.MAX_BYTES)
        val reloaded = LedgerStore(dir).load(now)
        assertTrue(reloaded.wasSent("$longKey:299"))
        assertFalse(reloaded.wasSent("$longKey:0"))
    }

    @Test
    fun last_sent_is_null_when_nothing_sent() {
        assertNull(Ledger.EMPTY.lastSentAt())
    }
}
