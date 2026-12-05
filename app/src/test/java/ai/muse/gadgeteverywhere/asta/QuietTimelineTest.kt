package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.data.ManualRange
import ai.muse.gadgeteverywhere.asta.data.QuietWindow
import ai.muse.gadgeteverywhere.asta.data.QuietWindows
import ai.muse.gadgeteverywhere.asta.proactive.Delivery
import ai.muse.gadgeteverywhere.asta.proactive.CardButton
import ai.muse.gadgeteverywhere.asta.proactive.ProactiveCard
import ai.muse.gadgeteverywhere.asta.proactive.ProactiveKind
import ai.muse.gadgeteverywhere.asta.proactive.QuietTimeline
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Planner support: exact Jam Tenang transitions (same resolver as v1) and the card request (task 4.7). */
class QuietTimelineTest {
    private val zone = ZoneId.of("Asia/Tokyo")
    private val all = DayOfWeek.values().toSet()
    private fun inst(s: String): Instant = ZonedDateTime.of(LocalDateTime.parse(s), zone).toInstant()

    @Test
    fun manual_range_transitions() {
        val tl = QuietTimeline(zone, ManualRange(23 * 60, 7 * 60, all), null, followDynamic = false)
        assertEquals(inst("2026-12-05T07:00"), tl.lastEnd(inst("2026-12-05T08:00")))
        assertEquals(inst("2026-12-05T23:00"), tl.nextStart(inst("2026-12-05T08:00")))
        assertEquals(inst("2026-12-06T07:00"), tl.nextEnd(inst("2026-12-05T23:30")))
        assertTrue(tl.isQuiet(inst("2026-12-05T06:59")))
        assertFalse(tl.isQuiet(inst("2026-12-05T07:00")))
    }

    @Test
    fun dynamic_window_edges_are_exact_to_the_second() {
        val dyn = QuietWindows(
            updatedAt = inst("2026-12-05T20:00"),
            windows = listOf(QuietWindow(inst("2026-12-06T01:30").plusSeconds(15), inst("2026-12-06T06:45").plusSeconds(30))),
        )
        val tl = QuietTimeline(zone, ManualRange(0, 0, all), dyn, followDynamic = true)
        assertEquals(inst("2026-12-06T01:30").plusSeconds(15), tl.nextStart(inst("2026-12-05T21:00")))
        assertEquals(inst("2026-12-06T06:45").plusSeconds(30), tl.lastEnd(inst("2026-12-06T08:00")))
    }

    @Test
    fun never_quiet_has_no_transitions() {
        val tl = QuietTimeline(zone, ManualRange(0, 0, all), null, followDynamic = false)
        assertNull(tl.lastEnd(inst("2026-12-05T08:00")))
        assertNull(tl.nextStart(inst("2026-12-05T08:00")))
    }

    // ------------------------------------------------------------------ card request (4.7)

    private fun delivery(buttons: List<CardButton> = emptyList(), priv: Boolean = false, expires: Instant = inst("2026-12-05T23:30")) = Delivery(
        kind = ProactiveKind.WINDDOWN, keys = listOf("k"), label = "Menjelang tidur", title = "Waktunya tidur?",
        lines = listOf("Jam tidur pukul 23.30", "Besok kuliah."), speech = null, speechInQuietWindow = false,
        isPrivate = priv, dueAt = inst("2026-12-05T23:00"), expiresAt = expires, buttons = buttons,
    )

    @Test
    fun card_request_shape() {
        val now = inst("2026-12-05T23:00").toEpochMilli()
        val req = ProactiveCard.request(delivery(buttons = listOf(CardButton("sleep", "Ya, tidur"), CardButton("snooze", "Nanti 15 menit"))), now)
        assertEquals("card", req.getString("mode"))
        assertEquals("Waktunya tidur?", req.getString("title"))
        assertEquals("Jam tidur pukul 23.30\nBesok kuliah.", req.getString("text"))
        assertEquals(2, req.getJSONArray("buttons").length())
        assertEquals("wind-down card never outlives the bedtime", 600L, req.getLong("ttl_s"))
        assertFalse(req.has(ProactiveCard.PRIVATE_FLAG))

        val late = ProactiveCard.request(delivery(buttons = listOf(CardButton("sleep", "Ya, tidur"))), inst("2026-12-05T23:28").toEpochMilli())
        assertEquals(120L, late.getLong("ttl_s"))

        val plain = ProactiveCard.request(delivery(priv = true), now)
        assertFalse(plain.has("buttons"))
        assertEquals(ProactiveCard.READ_TTL_S.toLong(), plain.getLong("ttl_s"))
        assertTrue(plain.getBoolean(ProactiveCard.PRIVATE_FLAG))
        assertTrue(plain.getString("job_id").startsWith("local-proactive-winddown-"))
    }
}
