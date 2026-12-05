package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.proactive.Delivery
import ai.muse.gadgeteverywhere.asta.proactive.DeliveryGate
import ai.muse.gadgeteverywhere.asta.proactive.GateContext
import ai.muse.gadgeteverywhere.asta.proactive.GateResult
import ai.muse.gadgeteverywhere.asta.proactive.Ledger
import ai.muse.gadgeteverywhere.asta.proactive.LedgerOutcome
import ai.muse.gadgeteverywhere.asta.proactive.LedgerRecord
import ai.muse.gadgeteverywhere.asta.proactive.ProactiveKind
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/** Task 4.3: DeliveryGate matrix (Jam Tenang, Mode Tamu, cap 6/day, 10-min gap, once per key, overlay). */
class DeliveryGateTest {
    private val zone = ZoneId.of("Asia/Tokyo")
    private val now = Instant.parse("2026-12-05T01:00:00Z") // 10:00 JST
    private val quietEnd = Instant.parse("2026-12-05T02:00:00Z")

    private fun delivery(
        priv: Boolean = false,
        speech: String? = "Halo.",
        inQuietWindow: Boolean = true,
        expires: Instant = Instant.parse("2026-12-06T03:00:00Z"),
        keys: List<String> = listOf("k"),
    ) = Delivery(
        kind = ProactiveKind.BRIEFING, keys = keys, label = "L", title = "T", lines = listOf("a"),
        speech = speech, speechInQuietWindow = inQuietWindow, isPrivate = priv,
        dueAt = now, expiresAt = expires,
    )

    private fun ctx(
        quiet: Boolean = false,
        interactedAgoMs: Long? = null,
        guest: Boolean = false,
        overlay: Boolean = false,
    ) = GateContext(
        now = now, zone = zone, quiet = quiet, quietEndsAt = if (quiet) quietEnd else null,
        lastInteraction = interactedAgoMs?.let { now.minusMillis(it) }, guest = guest, overlayActive = overlay,
    )

    private fun sentAt(at: Instant, key: String = "other") = LedgerRecord(listOf(key), at.toEpochMilli(), LedgerOutcome.SENT)

    @Test
    fun free_path_sends_with_speech() {
        assertEquals(GateResult.Send(true), DeliveryGate.check(delivery(), ctx(), Ledger.EMPTY))
        assertEquals(GateResult.Send(false), DeliveryGate.check(delivery(speech = null), ctx(), Ledger.EMPTY))
    }

    @Test
    fun quiet_hours_defer_until_quiet_ends() {
        assertEquals(GateResult.Defer(quietEnd, "quiet_hours"), DeliveryGate.check(delivery(), ctx(quiet = true), Ledger.EMPTY))
        assertEquals(
            "121 s after the touch the window is closed",
            GateResult.Defer(quietEnd, "quiet_hours"),
            DeliveryGate.check(delivery(), ctx(quiet = true, interactedAgoMs = 121_000), Ledger.EMPTY),
        )
    }

    @Test
    fun owner_window_120s_lets_it_through() {
        // Scenario "Jendela 120 detik": touched 30 s ago → shown and (for a briefing) spoken.
        assertEquals(GateResult.Send(true), DeliveryGate.check(delivery(), ctx(quiet = true, interactedAgoMs = 30_000), Ledger.EMPTY))
        // Reminder / wind-down sentences never play in Jam Tenang: card only.
        assertEquals(
            GateResult.Send(false),
            DeliveryGate.check(delivery(inQuietWindow = false), ctx(quiet = true, interactedAgoMs = 30_000), Ledger.EMPTY),
        )
    }

    @Test
    fun guest_mode_defers_private_only() {
        val r = DeliveryGate.check(delivery(priv =true), ctx(guest = true), Ledger.EMPTY)
        assertEquals(GateResult.Defer(now.plus(DeliveryGate.RECHECK), "guest"), r)
        assertEquals(GateResult.Send(true), DeliveryGate.check(delivery(priv =false), ctx(guest = true), Ledger.EMPTY))
    }

    @Test
    fun quiet_is_checked_before_guest() {
        val r = DeliveryGate.check(delivery(priv =true), ctx(quiet = true, guest = true), Ledger.EMPTY)
        assertEquals("quiet_hours", (r as GateResult.Defer).reason)
    }

    @Test
    fun daily_cap_defers_to_tomorrow_or_drops() {
        var l = Ledger.EMPTY
        for (i in 1..6) l = l.with(sentAt(now.minusSeconds(3600L + i * 700), "s$i")) // today, > 10 min ago
        val tomorrow = Instant.parse("2026-12-05T15:00:00Z") // 00:00 JST Dec 6
        assertEquals(GateResult.Defer(tomorrow, "daily_cap"), DeliveryGate.check(delivery(), ctx(), l))
        val endOfToday = tomorrow
        assertEquals(GateResult.Drop("daily_cap"), DeliveryGate.check(delivery(expires = endOfToday), ctx(), l))
    }

    @Test
    fun five_sent_still_allows_the_sixth() {
        var l = Ledger.EMPTY
        for (i in 1..5) l = l.with(sentAt(now.minusSeconds(3600L + i * 700), "s$i"))
        assertEquals(GateResult.Send(true), DeliveryGate.check(delivery(), ctx(), l))
    }

    @Test
    fun ten_minute_gap() {
        val last = now.minusSeconds(300)
        val l = Ledger.EMPTY.with(sentAt(last))
        assertEquals(GateResult.Defer(last.plusSeconds(600), "min_gap"), DeliveryGate.check(delivery(), ctx(), l))
        val ok = Ledger.EMPTY.with(sentAt(now.minusSeconds(600)))
        assertEquals(GateResult.Send(true), DeliveryGate.check(delivery(), ctx(), ok))
    }

    @Test
    fun overlay_active_defers_at_least_15s() {
        val r = DeliveryGate.check(delivery(), ctx(overlay = true), Ledger.EMPTY) as GateResult.Defer
        assertEquals("overlay_active", r.reason)
        assertEquals(now.plusSeconds(15), r.until)
    }

    @Test
    fun once_per_key_and_expiry() {
        val l = Ledger.EMPTY.with(sentAt(now.minusSeconds(7200), "k"))
        assertEquals(GateResult.Drop("already_sent"), DeliveryGate.check(delivery(), ctx(), l))
        // A group with one unsent key still goes (the planner only groups unsent keys).
        assertEquals(GateResult.Send(true), DeliveryGate.check(delivery(keys = listOf("k", "k2")), ctx(), l))
        assertEquals(GateResult.Drop("expired"), DeliveryGate.check(delivery(expires = now), ctx(), Ledger.EMPTY))
    }

    @Test
    fun deferral_is_clamped_to_expiry_not_dropped_early() {
        val exp = now.plusSeconds(60) // expires before the quiet end
        val r = DeliveryGate.check(delivery(expires = exp), ctx(quiet = true), Ledger.EMPTY)
        assertEquals(GateResult.Defer(exp, "quiet_hours"), r)
    }
}
