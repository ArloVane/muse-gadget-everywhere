package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.commands.TimerCommand
import ai.muse.gadgeteverywhere.asta.commands.TimerDelivery
import ai.muse.gadgeteverywhere.asta.commands.TimerEntry
import ai.muse.gadgeteverywhere.asta.commands.TimerFinish
import ai.muse.gadgeteverywhere.asta.commands.TimerSchedule
import ai.muse.gadgeteverywhere.asta.commands.TimerStore
import ai.muse.gadgeteverywhere.asta.data.AtomicJsonFile
import ai.muse.gadgeteverywhere.asta.data.QuietGate
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Tasks 3.3 (store), 3.4 (recovery), 3.5 (timing ±1 s), 3.6 (sentence), 3.7 (quiet exception), 3.8 (command). */
class TimerStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private val t0 = 1_800_000_000_000L
    private var n = 0
    private val ids: () -> String = { "auto${n++}" }

    private fun expectState(message: String, block: () -> Unit) {
        try {
            block()
            fail("expected $message")
        } catch (e: IllegalStateException) {
            assertEquals(message, e.message)
        }
    }

    // ---------------------------------------------------------------- 3.3 store

    @Test
    fun set_uses_default_label_and_end_time() {
        val (s, e) = TimerStore.EMPTY.set(null, null, 120, t0, ids)
        assertEquals("Timer", e.label)
        assertEquals(t0 + 120_000L, e.endEpochMs)
        assertEquals(listOf(e), s.timers)
    }

    @Test
    fun same_id_replaces_old_timer() {
        val (a, _) = TimerStore.EMPTY.set("x", "teh", 60, t0, ids)
        val (b, e) = a.set("x", "kopi", 300, t0, ids)
        assertEquals(1, b.timers.size)
        assertEquals("kopi", e.label)
        assertEquals(t0 + 300_000L, b.timers.single().endEpochMs)
    }

    @Test
    fun sixth_timer_rejected_but_replacing_at_five_allowed() {
        var s = TimerStore.EMPTY
        for (i in 1..5) s = s.set("t$i", null, 60L * i, t0, ids).first
        expectState("too_many_timers") { s.set("t6", null, 60, t0, ids) }
        expectState("too_many_timers") { s.set(null, null, 60, t0, ids) }
        assertEquals(5, s.set("t3", "baru", 10, t0, ids).first.timers.size)
    }

    @Test
    fun expired_unfired_entries_do_not_block_new_timers() {
        var s = TimerStore.EMPTY
        for (i in 1..5) s = s.set("t$i", null, 1, t0, ids).first
        assertEquals(6, s.set("t6", null, 60, t0 + 5_000L, ids).first.timers.size)
    }

    @Test
    fun bounds_seconds_label_id() {
        TimerStore.EMPTY.set(null, null, 1, t0, ids)
        TimerStore.EMPTY.set(null, null, 86_400, t0, ids)
        TimerStore.EMPTY.set(null, "a".repeat(40), 60, t0, ids)
        for (bad in listOf<() -> Unit>(
            { TimerStore.EMPTY.set(null, null, 0, t0, ids) },
            { TimerStore.EMPTY.set(null, null, 86_401, t0, ids) },
            { TimerStore.EMPTY.set(null, "a".repeat(41), 60, t0, ids) },
            { TimerStore.EMPTY.set(null, " ", 60, t0, ids) },
            { TimerStore.EMPTY.set("bad id", null, 60, t0, ids) },
            { TimerStore.EMPTY.set("x".repeat(25), null, 60, t0, ids) },
        )) {
            try {
                bad()
                fail()
            } catch (_: IllegalArgumentException) {}
        }
    }

    @Test
    fun cancel_and_status() {
        val s = TimerStore.EMPTY.set("a", "teh", 60, t0, ids).first.set("b", "nasi", 30, t0, ids).first
        val st = s.status(t0 + 10_500L)
        assertEquals(listOf("b", "a"), st.map { it.id })
        assertEquals(20L, st[0].remainingS) // 19.5 s rounds up
        assertEquals(listOf("b"), s.cancel("a").timers.map { it.id })
        expectState("timer_not_found") { s.cancel("zzz") }
    }

    @Test
    fun json_round_trip_and_lenient_parse() {
        val s = TimerStore.EMPTY.set("a", "ayam goreng", 120, t0, ids).first
        assertEquals(s, TimerStore.parse(JSONObject(s.toJson().toString())))
        val messy = JSONObject("""{"version":1,"timers":[{"id":"ok","label":"L","end_ms":5,"started_ms":1},
            {"id":"no end","label":"L"},{"id":"ok","label":"dup","end_ms":9},7]}""")
        assertEquals(listOf("ok"), TimerStore.parse(messy)!!.timers.map { it.id })
        assertNull(TimerStore.parse(JSONObject("""{"version":2,"timers":[]}""")))
        assertNull(TimerStore.parse(JSONObject("""{"version":1}""")))
    }

    @Test
    fun persisted_file_stays_under_4_kib_with_five_long_timers() {
        var s = TimerStore.EMPTY
        for (i in 1..5) s = s.set("x".repeat(23) + i, "é".repeat(40), 86_400, t0, ids).first
        val f = AtomicJsonFile(File(tmp.root, "asta/timers.json"), TimerStore.MAX_BYTES)
        f.write(s.toJson())
        assertEquals(s, TimerStore.parse((f.read() as AtomicJsonFile.Read.Ok).json))
    }

    // ---------------------------------------------------------------- 3.4 recovery

    private fun entry(end: Long) = TimerEntry("x", "ayam goreng", end, end - 120_000L)

    @Test
    fun killed_10s_before_end_and_back_30s_after_rings_once_late() {
        val end = t0 + 10_000L
        val e = entry(end)
        val revived = end + 30_000L
        val due = TimerSchedule.due(TimerStore(listOf(e)), revived)
        assertEquals(listOf(e), due)
        assertEquals(TimerFinish.LATE, TimerSchedule.finishKind(e, revived))
        // Once finished it is removed, so a second pass finds nothing (rings once).
        assertTrue(TimerSchedule.due(TimerStore(listOf(e)).without(due.map { it.id }), revived + 1).isEmpty())
    }

    @Test
    fun late_boundaries() {
        val e = entry(t0)
        assertEquals(TimerFinish.LATE, TimerSchedule.finishKind(e, t0 + 10 * 60_000L))
        assertEquals(TimerFinish.SILENT, TimerSchedule.finishKind(e, t0 + 10 * 60_000L + 1))
        assertEquals(TimerFinish.SILENT, TimerSchedule.finishKind(e, t0 + 3 * 3_600_000L))
    }

    // ---------------------------------------------------------------- 3.5 timing ±1 s

    @Test
    fun exact_delay_fires_on_time_within_one_second() {
        val (s, e) = TimerStore.EMPTY.set(null, "ayam goreng", 120, t0, ids)
        val delay = TimerSchedule.nextDelayMs(s, t0)!!
        assertEquals(120_000L, delay)
        assertTrue(TimerSchedule.due(s, t0 + delay - 1).isEmpty())
        for (jitter in listOf(0L, 500L, 1_000L)) {
            val fireAt = t0 + delay + jitter
            assertEquals(listOf(e), TimerSchedule.due(s, fireAt))
            assertEquals(TimerFinish.ON_TIME, TimerSchedule.finishKind(e, fireAt))
        }
        assertEquals(TimerFinish.LATE, TimerSchedule.finishKind(e, t0 + delay + 1_001L))
    }

    @Test
    fun next_delay_targets_nearest_and_never_negative() {
        val s = TimerStore.EMPTY.set("a", null, 300, t0, ids).first.set("b", null, 60, t0, ids).first
        assertEquals(60_000L, TimerSchedule.nextDelayMs(s, t0))
        assertEquals(0L, TimerSchedule.nextDelayMs(s, t0 + 61_000L))
        assertNull(TimerSchedule.nextDelayMs(TimerStore.EMPTY, t0))
        assertEquals("b", s.nearest(t0)!!.id)
        assertEquals("a", s.nearest(t0 + 61_000L)!!.id)
    }

    @Test
    fun countdown_format() {
        assertEquals("02:00", TimerSchedule.countdown(120_000L))
        assertEquals("01:59", TimerSchedule.countdown(119_000L))
        assertEquals("00:01", TimerSchedule.countdown(1L))
        assertEquals("00:00", TimerSchedule.countdown(-5L))
        assertEquals("59:59", TimerSchedule.countdown(3_599_000L))
        assertEquals("1:00:00", TimerSchedule.countdown(3_600_000L))
        assertEquals("24:00:00", TimerSchedule.countdown(86_400_000L))
    }

    // ---------------------------------------------------------------- 3.6 sentence

    @Test
    fun done_sentence() {
        assertEquals("Timer ayam goreng selesai", TimerSchedule.doneSentence("ayam goreng"))
        assertEquals("Timer selesai", TimerSchedule.doneSentence("Timer"))
    }

    // ---------------------------------------------------------------- 3.7 quiet-hours exception

    @Test
    fun timer_delivers_during_quiet_hours_but_waits_for_listening() {
        for (s in AvatarState.values()) {
            for (quiet in listOf(true, false)) {
                val expected = if (s == AvatarState.LISTENING) TimerDelivery.Decision.WAIT_FOR_LISTENING else TimerDelivery.Decision.DELIVER
                assertEquals("$s quiet=$quiet", expected, TimerDelivery.decide(s, quiet))
            }
        }
    }

    @Test
    fun quiet_gate_still_rejects_muse_speech_while_timer_is_exempt() {
        val gate = QuietGate(nowMs = { 1_000_000L }, isQuiet = { true }, lastUserInteractionMs = { 0L })
        expectState("quiet_hours") { gate.checkProactive("speech.say") }
        expectState("quiet_hours") { gate.checkProactive("screen.show") }
        gate.checkProactive("timer") // the command itself is never gated
        assertEquals(TimerDelivery.Decision.DELIVER, TimerDelivery.decide(AvatarState.SLEEP, quietHours = true))
    }

    // ---------------------------------------------------------------- 3.8 command

    @Test
    fun command_set_cancel_status() {
        val set = TimerCommand.run(JSONObject().put("seconds", 120).put("label", "ayam goreng").put("id", "x"), TimerStore.EMPTY, t0, ids)
        assertEquals("x", set.payload.getString("id"))
        assertEquals(120L, set.payload.getLong("remaining_s"))
        val store = set.store!!
        val status = TimerCommand.run(JSONObject().put("action", "status"), store, t0 + 60_000L, ids)
        assertNull(status.store)
        val first = status.payload.getJSONArray("timers").getJSONObject(0)
        assertEquals("ayam goreng", first.getString("label"))
        assertEquals(60L, first.getLong("remaining_s"))
        val cancel = TimerCommand.run(JSONObject().put("action", "cancel").put("id", "x"), store, t0, ids)
        assertTrue(cancel.store!!.timers.isEmpty())
    }

    @Test
    fun command_rejections() {
        for (p in listOf(
            JSONObject(), // set needs seconds
            JSONObject().put("seconds", 0),
            JSONObject().put("seconds", 10).put("volume", 1),
            JSONObject().put("action", "pause"),
            JSONObject().put("action", "cancel"),
        )) {
            try {
                TimerCommand.run(p, TimerStore.EMPTY, t0, ids)
                fail("$p")
            } catch (_: IllegalArgumentException) {}
        }
    }
}
