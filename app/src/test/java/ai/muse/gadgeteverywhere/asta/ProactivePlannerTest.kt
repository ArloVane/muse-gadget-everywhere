package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.data.ManualRange
import ai.muse.gadgeteverywhere.asta.data.QuietWindow
import ai.muse.gadgeteverywhere.asta.data.QuietWindows
import ai.muse.gadgeteverywhere.asta.proactive.Briefing
import ai.muse.gadgeteverywhere.asta.proactive.BriefingFile
import ai.muse.gadgeteverywhere.asta.proactive.Decision
import ai.muse.gadgeteverywhere.asta.proactive.GateResult
import ai.muse.gadgeteverywhere.asta.proactive.Ledger
import ai.muse.gadgeteverywhere.asta.proactive.LedgerOutcome
import ai.muse.gadgeteverywhere.asta.proactive.LedgerRecord
import ai.muse.gadgeteverywhere.asta.proactive.OwnerContext
import ai.muse.gadgeteverywhere.asta.proactive.Plan
import ai.muse.gadgeteverywhere.asta.proactive.ProactiveInputs
import ai.muse.gadgeteverywhere.asta.proactive.ProactiveKind
import ai.muse.gadgeteverywhere.asta.proactive.ProactivePlanner
import ai.muse.gadgeteverywhere.asta.proactive.ProactiveSwitches
import ai.muse.gadgeteverywhere.asta.proactive.ProactiveText
import ai.muse.gadgeteverywhere.asta.proactive.Reminders
import ai.muse.gadgeteverywhere.asta.proactive.RemindersFile
import ai.muse.gadgeteverywhere.asta.proactive.Winddown
import ai.muse.gadgeteverywhere.asta.proactive.WinddownFile
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tasks 4.4, 4.5, 4.9–4.11: ProactivePlanner scenarios from spec proactive-engine. */
class ProactivePlannerTest {
    private val zone = ZoneId.of("Asia/Tokyo")
    private val all = DayOfWeek.values().toSet()
    private val quiet23to7 = ManualRange(23 * 60, 7 * 60, all)
    private val noQuiet = ManualRange(0, 0, all)

    private fun at(s: String): ZonedDateTime = ZonedDateTime.of(LocalDateTime.parse(s), zone)
    private fun inst(s: String): Instant = at(s).toInstant()

    private fun briefing(
        updated: String = "2026-12-05T05:00:00+09:00",
        expires: String = "2026-12-05T12:00:00+09:00",
        speech: String? = "Selamat pagi. Hari ini cerah.",
        priv: Boolean = false,
        id: String = "2026-12-05",
    ): Briefing = BriefingFile.parse(JSONObject()
        .put("version", 1).put("id", id).put("updated_at", updated).put("expires_at", expires)
        .put("title", "Selamat pagi").put("lines", JSONArray().put(JSONObject().put("text", "Cerah, 12°")))
        .apply { if (speech != null) put("speech", speech) }
        .apply { if (priv) put("private", true) }
        .toString())!!

    private fun winddown(bedtime: String?, lead: Int? = null, message: String? = null, id: String = "tidur"): Winddown =
        WinddownFile.parse(JSONObject()
            .put("version", 1).put("id", id).put("updated_at", "2026-12-05T20:00:00+09:00")
            .put("expires_at", "2026-12-06T09:00:00+09:00")
            .apply { if (bedtime != null) put("bedtime", bedtime) }
            .apply { if (lead != null) put("lead_min", lead) }
            .apply { if (message != null) put("message", message) }
            .toString())!!

    private fun reminders(vararg items: JSONObject): Reminders = RemindersFile.parse(JSONObject()
        .put("version", 1).put("updated_at", "2026-12-05T08:00:00+09:00")
        .put("items", JSONArray().apply { items.forEach { put(it) } }).toString())!!

    private fun item(id: String, title: String = "Listrik", due: String = "2026-12-10", at: String? = null) = JSONObject()
        .put("id", id).put("kind", "bill").put("title", title).put("amount_text", "¥8.000").put("due", due)
        .apply { if (at != null) put("remind_at", at) }

    private fun inputs(
        briefing: Briefing? = null,
        winddown: Winddown? = null,
        reminders: Reminders? = null,
        manual: ManualRange = quiet23to7,
        dynamic: QuietWindows? = null,
    ) = ProactiveInputs(briefing, winddown, reminders, dynamic, manual, followDynamic = dynamic != null)

    private fun owner(guest: Boolean = false, touched: Instant? = null, overlay: Boolean = false) =
        OwnerContext(guest, touched, overlay)

    private fun plan(now: ZonedDateTime, inputs: ProactiveInputs, ledger: Ledger = Ledger.EMPTY, owner: OwnerContext = owner()): Plan =
        ProactivePlanner.plan(now, inputs, ledger, owner)

    private fun Plan.sent(): Decision? = toSend
    private fun sent(keys: List<String>, at: Instant) = LedgerRecord(keys, at.toEpochMilli(), LedgerOutcome.SENT)

    // ------------------------------------------------------------------ briefing (4.9)

    @Test
    fun briefing_without_interaction_shows_silently_at_quiet_end() {
        val p = plan(at("2026-12-05T07:00:10"), inputs(briefing = briefing()))
        val d = p.sent()!!
        assertEquals(ProactiveKind.BRIEFING, d.delivery.kind)
        assertEquals(GateResult.Send(false), d.result)
        assertEquals(listOf("briefing:2026-12-05:card"), d.delivery.keys)
        assertEquals(inst("2026-12-05T07:00"), d.delivery.dueAt)
    }

    @Test
    fun no_briefing_during_quiet_hours_without_owner() {
        assertTrue(plan(at("2026-12-05T06:59"), inputs(briefing = briefing())).decisions.isEmpty())
    }

    @Test
    fun wake_by_touch_shows_card_and_speaks() {
        // Card shown silently at 07:00 (trigger b); the owner touches the screen at 07:40 (trigger a).
        val ledger = Ledger.EMPTY.with(sent(listOf("briefing:2026-12-05:card"), inst("2026-12-05T07:00:10")))
        val touched = inst("2026-12-05T07:40:00")
        val p = plan(at("2026-12-05T07:40:01"), inputs(briefing = briefing()), ledger, owner(touched = touched))
        val d = p.sent()!!
        assertEquals(GateResult.Send(true), d.result)
        assertEquals("Selamat pagi. Hari ini cerah.", d.delivery.speech)
        assertTrue("briefing:2026-12-05:speech" in d.delivery.keys)
    }

    @Test
    fun touch_more_than_120s_ago_does_not_speak() {
        val ledger = Ledger.EMPTY.with(sent(listOf("briefing:2026-12-05:card"), inst("2026-12-05T07:00:10")))
        val p = plan(at("2026-12-05T07:43:00"), inputs(briefing = briefing()), ledger, owner(touched = inst("2026-12-05T07:40:00")))
        assertTrue(p.decisions.isEmpty())
    }

    @Test
    fun stale_briefing_is_never_shown() {
        // updated_at 20 h before now.
        val b = briefing(updated = "2026-12-04T11:00:00+09:00")
        assertTrue(plan(at("2026-12-05T07:00:10"), inputs(briefing = b)).decisions.isEmpty())
    }

    @Test
    fun missing_briefing_file_means_no_briefing() {
        assertTrue(plan(at("2026-12-05T07:00:10"), inputs()).decisions.isEmpty())
    }

    @Test
    fun private_briefing_waits_in_guest_mode() {
        val p = plan(at("2026-12-05T07:00:10"), inputs(briefing = briefing(priv = true)), owner = owner(guest = true))
        assertNull(p.sent())
        assertEquals("guest", (p.decisions.single().result as GateResult.Defer).reason)
        // Guest Mode off again: delivered.
        assertEquals(GateResult.Send(false), plan(at("2026-12-05T07:01:00"), inputs(briefing = briefing(priv = true))).sent()!!.result)
    }

    @Test
    fun not_repeated_after_restart() {
        val ledger = Ledger.EMPTY.with(sent(listOf("briefing:2026-12-05:card", "briefing:2026-12-05:speech"), inst("2026-12-05T07:40")))
        val p = plan(at("2026-12-05T09:00"), inputs(briefing = briefing()), ledger, owner(touched = inst("2026-12-05T08:59:50")))
        assertTrue(p.decisions.isEmpty())
    }

    @Test
    fun tomorrows_briefing_written_in_the_evening_waits_for_the_next_wake() {
        val b = briefing(updated = "2026-12-05T22:00:00+09:00", expires = "2026-12-06T12:00:00+09:00", id = "2026-12-06")
        assertTrue(plan(at("2026-12-05T22:05"), inputs(briefing = b)).decisions.isEmpty())
        val morning = plan(at("2026-12-06T07:00:10"), inputs(briefing = b)).sent()!!
        assertEquals(listOf("briefing:2026-12-06:card"), morning.delivery.keys)
    }

    @Test
    fun without_quiet_hours_the_first_touch_after_0400_wakes() {
        val i = inputs(briefing = briefing(), manual = noQuiet)
        assertTrue("no touch, no wake", plan(at("2026-12-05T08:00"), i).decisions.isEmpty())
        val p = plan(at("2026-12-05T08:00"), i, owner = owner(touched = inst("2026-12-05T07:59:30")))
        assertEquals(GateResult.Send(true), p.sent()!!.result)
    }

    @Test
    fun speech_waits_while_an_overlay_is_active() {
        val p = plan(at("2026-12-05T08:00"), inputs(briefing = briefing(), manual = noQuiet),
            owner = owner(touched = inst("2026-12-05T07:59:30"), overlay = true))
        assertEquals("overlay_active", (p.decisions.single().result as GateResult.Defer).reason)
    }

    @Test
    fun briefing_switch_off_means_nothing() {
        val i = inputs(briefing = briefing()).copy(switches = ProactiveSwitches(briefing = false))
        assertTrue(plan(at("2026-12-05T07:00:10"), i).decisions.isEmpty())
    }

    // ------------------------------------------------------------------ wind-down (4.10)

    private val dyn = QuietWindows(
        updatedAt = Instant.parse("2026-12-05T11:00:00Z"), // 20:00 JST
        windows = listOf(QuietWindow(Instant.parse("2026-12-05T16:30:00Z"), Instant.parse("2026-12-05T22:00:00Z"))), // 01:30–07:00 JST
    )

    @Test
    fun winddown_follows_the_dynamic_window() {
        val i = inputs(manual = noQuiet, dynamic = dyn)
        val before = plan(at("2026-12-06T00:59"), i)
        assertTrue(before.decisions.isEmpty())
        assertFalse(before.earlyNight)
        val p = plan(at("2026-12-06T01:00:10"), i)
        val d = p.sent()!!
        assertEquals(ProactiveKind.WINDDOWN, d.delivery.kind)
        assertTrue(p.earlyNight)
        assertEquals(ProactiveText.WINDDOWN_TITLE, d.delivery.title)
        assertEquals(listOf(ProactiveText.ID_SLEEP, ProactiveText.ID_SNOOZE), d.delivery.buttons.map { it.id })
        assertEquals(inst("2026-12-06T01:30"), d.delivery.winddown!!.bedtime)
        assertEquals("accept keeps night until the quiet end", inst("2026-12-06T07:00"), d.delivery.winddown!!.acceptUntil)
        assertTrue(d.delivery.keys.single().startsWith("winddown:auto:"))
    }

    @Test
    fun winddown_uses_bedtime_lead_and_speaks_message_once() {
        val w = winddown("2026-12-05T23:30:00+09:00", lead = 45, message = "Besok kuliah jam 9.")
        val i = inputs(winddown = w, manual = noQuiet)
        assertNull(plan(at("2026-12-05T22:44"), i).sent())
        val d = plan(at("2026-12-05T22:45:05"), i).sent()!!
        assertEquals(GateResult.Send(true), d.result)
        assertEquals("Besok kuliah jam 9.", d.delivery.speech)
        assertTrue(d.delivery.lines.contains(ProactiveText.bedtimeLine(java.time.LocalTime.of(23, 30))))
    }

    @Test
    fun winddown_snooze_twice_then_stops() {
        val w = winddown("2026-12-05T23:30:00+09:00")
        val i = inputs(winddown = w, manual = noQuiet)
        val first = plan(at("2026-12-05T23:00:05"), i).sent()!!.delivery
        val base = first.winddown!!.baseKey
        var l = Ledger.EMPTY.with(sent(first.keys, inst("2026-12-05T23:00:05")))
            .with(LedgerRecord(listOf(base), inst("2026-12-05T23:01").toEpochMilli(), LedgerOutcome.SNOOZED))
        assertNull("not before 15 min", plan(at("2026-12-05T23:15"), i, l).sent())
        val second = plan(at("2026-12-05T23:16:00"), i, l).sent()!!.delivery
        assertEquals("$base:1", second.keys.single())
        assertNull("no repeated sentence", second.speech)
        l = l.with(sent(second.keys, inst("2026-12-05T23:16"))).with(LedgerRecord(listOf(base), inst("2026-12-05T23:17").toEpochMilli(), LedgerOutcome.SNOOZED))
        val third = plan(at("2026-12-05T23:29:00"), i, l)
        assertNull("23:32 is after the bedtime: the last card never comes", third.sent())
        // With an earlier snooze the last card comes, offering no third snooze.
        var l2 = Ledger.EMPTY.with(sent(first.keys, inst("2026-12-05T23:00:05")))
            .with(LedgerRecord(listOf(base), inst("2026-12-05T23:00:30").toEpochMilli(), LedgerOutcome.SNOOZED))
            .with(sent(listOf("$base:1"), inst("2026-12-05T23:15:30")))
            .with(LedgerRecord(listOf(base), inst("2026-12-05T23:00:40").toEpochMilli(), LedgerOutcome.SNOOZED))
        val last = plan(at("2026-12-05T23:25:40"), i, l2).sent()!!.delivery
        assertEquals("$base:2", last.keys.single())
        assertEquals(listOf(ProactiveText.ID_SLEEP, ProactiveText.ID_DISMISS), last.buttons.map { it.id })
        l2 = l2.with(sent(last.keys, inst("2026-12-05T23:25:40")))
        assertNull(plan(at("2026-12-05T23:29"), i, l2).sent())
    }

    @Test
    fun winddown_skipped_when_quiet_already_on() {
        // Bedtime 01:30 from the file, but Jam Tenang (manual) starts 00:30.
        val w = winddown("2026-12-06T01:30:00+09:00")
        val i = inputs(winddown = w, manual = ManualRange(30, 7 * 60, all))
        val p = plan(at("2026-12-06T01:00:10"), i)
        assertNull(p.sent())
        val rec = p.records.single()
        assertEquals(LedgerOutcome.SKIPPED, rec.outcome)
        assertEquals("skipped_quiet", rec.reason)
        assertFalse(p.earlyNight)
        // Recorded once: with the record in the ledger nothing more is written.
        assertTrue(plan(at("2026-12-06T01:00:40"), i, Ledger.EMPTY.withAll(p.records)).records.isEmpty())
    }

    @Test
    fun winddown_rescheduled_when_bedtime_moves() {
        val early = inputs(winddown = winddown("2026-12-05T23:00:00+09:00"), manual = noQuiet)
        val late = inputs(winddown = winddown("2026-12-06T01:00:00+09:00"), manual = noQuiet)
        val shown = plan(at("2026-12-05T22:31"), early).sent()!!.delivery
        assertNull("the new bedtime is 2 h later: nothing at 22:31", plan(at("2026-12-05T22:31"), late).sent())
        val l = Ledger.EMPTY.with(sent(shown.keys, inst("2026-12-05T22:31")))
        val moved = plan(at("2026-12-06T00:30:10"), late, l).sent()!!.delivery
        assertEquals(inst("2026-12-06T01:00"), moved.winddown!!.bedtime)
    }

    @Test
    fun accepted_keeps_early_night_after_the_window() {
        val l = Ledger.EMPTY.with(LedgerRecord(listOf("winddown:tidur:1"), inst("2026-12-05T23:05").toEpochMilli(), LedgerOutcome.ACCEPTED,
            untilMs = inst("2026-12-06T07:00").toEpochMilli()))
        assertTrue(plan(at("2026-12-06T02:00"), inputs(manual = noQuiet), l).earlyNight)
        assertFalse(plan(at("2026-12-06T07:00:01"), inputs(manual = noQuiet), l).earlyNight)
    }

    // ------------------------------------------------------------------ reminders (4.11)

    @Test
    fun reminder_h_minus_1_and_due_day_once_each() {
        val i = inputs(reminders = reminders(item("listrik")), manual = noQuiet)
        assertNull(plan(at("2026-12-09T09:59"), i).sent())
        val h1 = plan(at("2026-12-09T10:00:05"), i).sent()!!
        assertEquals(listOf("reminder:listrik:2026-12-10:1"), h1.delivery.keys)
        assertTrue(h1.delivery.isPrivate)
        assertEquals(GateResult.Send(true), h1.result)
        assertEquals("Pengingat: Listrik jatuh tempo besok.", h1.delivery.speech)
        assertEquals("Listrik · ¥8.000 · jatuh tempo besok", h1.delivery.lines.single())

        val l = Ledger.EMPTY.with(sent(h1.delivery.keys, inst("2026-12-09T10:00:05")))
        assertNull("not again the same day", plan(at("2026-12-09T15:00"), i, l).sent())
        val h0 = plan(at("2026-12-10T10:00:05"), i, l).sent()!!
        assertEquals(listOf("reminder:listrik:2026-12-10:0"), h0.delivery.keys)
        assertEquals("Pengingat: Listrik jatuh tempo hari ini.", h0.delivery.speech)
    }

    @Test
    fun reminder_in_guest_mode_is_not_shown_at_all() {
        val p = plan(at("2026-12-09T10:00:05"), inputs(reminders = reminders(item("listrik")), manual = noQuiet), owner = owner(guest = true))
        assertNull(p.sent())
        assertEquals("guest", (p.decisions.single().result as GateResult.Defer).reason)
    }

    @Test
    fun two_bills_in_one_slot_make_one_card() {
        val i = inputs(reminders = reminders(item("listrik"), item("internet", title = "Internet")), manual = noQuiet)
        val d = plan(at("2026-12-09T10:00:05"), i).sent()!!.delivery
        assertEquals(2, d.keys.size)
        assertEquals(2, d.lines.size)
        assertEquals("2 pengingat", d.title)
        assertEquals("Pengingat: Listrik jatuh tempo besok dan Internet jatuh tempo besok.", d.speech)
    }

    @Test
    fun broken_item_is_ignored_the_rest_is_sent() {
        val r = reminders(item("rusak").apply { remove("due") }, item("listrik"))
        val d = plan(at("2026-12-09T10:00:05"), inputs(reminders = r, manual = noQuiet)).sent()!!.delivery
        assertEquals(listOf("reminder:listrik:2026-12-10:1"), d.keys)
    }

    @Test
    fun reminder_in_quiet_hours_waits_and_has_no_sentence() {
        val i = inputs(reminders = reminders(item("listrik", at = "06:00")))
        val p = plan(at("2026-12-09T06:00:30"), i)
        assertEquals(GateResult.Defer(inst("2026-12-09T07:00"), "quiet_hours"), p.decisions.single().result)
        // Owner touched 30 s ago (120 s window): card, but no sentence in Jam Tenang.
        val touched = plan(at("2026-12-09T06:00:30"), i, owner = owner(touched = inst("2026-12-09T06:00:00")))
        assertEquals(GateResult.Send(false), touched.sent()!!.result)
    }

    @Test
    fun stale_items_are_dropped() {
        val i = inputs(reminders = reminders(item("lama", due = "2026-12-02")), manual = noQuiet)
        assertTrue(plan(at("2026-12-05T10:00"), i).decisions.isEmpty())
    }

    @Test
    fun past_day_window_is_dropped_with_reason() {
        val i = inputs(reminders = reminders(item("listrik")), manual = noQuiet)
        // H-1 slot (Dec 9) was never delivered; on Dec 10 09:00 its day is over.
        val p = plan(at("2026-12-10T09:00"), i)
        val rec = p.records.single()
        assertEquals(LedgerOutcome.DROPPED, rec.outcome)
        assertEquals("expired", rec.reason)
        assertEquals(listOf("reminder:listrik:2026-12-10:1"), rec.keys)
    }

    @Test
    fun daily_cap_drops_a_reminder_whose_day_ends() {
        var l = Ledger.EMPTY
        for (n in 1..6) l = l.with(sent(listOf("x$n"), inst("2026-12-09T0${n}:00")))
        val p = plan(at("2026-12-09T10:00:05"), inputs(reminders = reminders(item("listrik")), manual = noQuiet), l)
        assertNull(p.sent())
        assertEquals(GateResult.Drop("daily_cap"), p.decisions.single().result)
        assertEquals("daily_cap", p.records.single().reason)
    }

    // ------------------------------------------------------------------ post-quiet summary (4.5)

    @Test
    fun three_held_reminders_become_one_summary_card() {
        val r = reminders(
            item("a", title = "Listrik", at = "05:00"),
            item("b", title = "Internet", at = "05:30"),
            item("c", title = "Netflix", at = "06:00"),
        )
        val p = plan(at("2026-12-09T07:00:10"), inputs(reminders = r))
        val sends = p.decisions.filter { it.result is GateResult.Send }
        assertEquals(1, sends.size)
        val d = sends.single().delivery
        assertEquals(ProactiveKind.SUMMARY, d.kind)
        assertEquals(3, d.keys.size)
        assertEquals(3, d.lines.size)
        assertNull("summary is silent", d.speech)
        assertTrue(d.isPrivate)
        assertEquals("no other reminder card besides the summary", 1, p.decisions.size)
    }

    @Test
    fun a_single_held_reminder_stays_a_normal_card() {
        val p = plan(at("2026-12-09T07:00:10"), inputs(reminders = reminders(item("a", at = "05:00"))))
        assertEquals(ProactiveKind.REMINDER, p.sent()!!.delivery.kind)
    }

    @Test
    fun one_send_per_tick_rest_waits_for_the_gap() {
        val i = inputs(briefing = briefing(), reminders = reminders(item("a", at = "05:00"), item("b", at = "05:30")))
        val p = plan(at("2026-12-09T07:00:10").withDayOfMonth(9), i.copy(briefing = briefing(
            updated = "2026-12-09T05:00:00+09:00", expires = "2026-12-09T12:00:00+09:00", id = "2026-12-09")))
        assertEquals(1, p.decisions.count { it.result is GateResult.Send })
        assertEquals(ProactiveKind.BRIEFING, p.sent()!!.delivery.kind)
        val summary = p.decisions.single { it.delivery.kind == ProactiveKind.SUMMARY }
        assertEquals("min_gap", (summary.result as GateResult.Defer).reason)
    }
}
