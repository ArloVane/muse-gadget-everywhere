package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.data.ManualRange
import ai.muse.gadgeteverywhere.asta.data.QuietHoursResolver
import ai.muse.gadgeteverywhere.asta.data.QuietSource
import ai.muse.gadgeteverywhere.asta.data.QuietWindow
import ai.muse.gadgeteverywhere.asta.data.QuietWindows
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuietHoursResolverTest {
    private val tokyo = ZoneId.of("Asia/Tokyo")
    private val jakarta = ZoneId.of("Asia/Jakarta")
    private val allDays = DayOfWeek.values().toSet()
    private val defaultManual = ManualRange(23 * 60, 7 * 60, allDays)

    // 2026-12-04 is a Friday, 2026-12-05 Saturday, 2026-12-07 Monday.
    private fun tokyoAt(day: Int, h: Int, m: Int) = ZonedDateTime.of(2026, 12, day, h, m, 0, 0, tokyo)

    private fun i(s: String) = Instant.parse(s)

    private fun dyn(updatedAt: Instant, vararg w: Pair<String, String>) =
        QuietWindows(updatedAt, w.map { QuietWindow(Instant.parse(it.first), Instant.parse(it.second)) })

    // 23:30+09:00 Dec 4 = 14:30Z ; 07:00+09:00 Dec 5 = 22:00Z (Dec 4)
    private val spec = dyn(i("2026-12-04T03:00:00Z"), "2026-12-04T14:30:00Z" to "2026-12-04T22:00:00Z")

    @Test
    fun sanity_weekdays() {
        assertEquals(DayOfWeek.FRIDAY, tokyoAt(4, 12, 0).dayOfWeek)
        assertEquals(DayOfWeek.SATURDAY, tokyoAt(5, 12, 0).dayOfWeek)
        assertEquals(DayOfWeek.MONDAY, tokyoAt(7, 12, 0).dayOfWeek)
    }

    @Test
    fun dynamic_active() {
        val at0100 = QuietHoursResolver.resolve(tokyoAt(5, 1, 0), defaultManual, spec, true)
        assertTrue(at0100.quiet)
        assertEquals(QuietSource.DYNAMIC, at0100.source)
        assertEquals(i("2026-12-04T22:00:00Z"), at0100.dynamicCoveredUntil)

        val at2000 = QuietHoursResolver.resolve(tokyoAt(4, 20, 0), defaultManual, spec, true)
        assertFalse(at2000.quiet)
        assertEquals(QuietSource.DYNAMIC, at2000.source)
    }

    @Test
    fun dynamic_overrides_manual() {
        // window tonight 02:00-09:00 (Dec 5, +09:00) = 17:00Z-00:00Z
        val d = dyn(i("2026-12-04T13:00:00Z"), "2026-12-04T17:00:00Z" to "2026-12-05T00:00:00Z")
        val r = QuietHoursResolver.resolve(tokyoAt(4, 23, 30), defaultManual, d, true)
        assertFalse(r.quiet)
        assertEquals(QuietSource.DYNAMIC, r.source)
    }

    @Test
    fun expired_after_7d() {
        val now = tokyoAt(4, 23, 30)
        val updated = now.toInstant().minus(Duration.ofDays(7)).minus(Duration.ofMinutes(1))
        val d = QuietWindows(
            updated,
            listOf(QuietWindow(now.toInstant().minusSeconds(3600), now.toInstant().plusSeconds(3600))),
        )
        val manualOff = ManualRange(9 * 60, 10 * 60, allDays)
        val r = QuietHoursResolver.resolve(now, manualOff, d, true)
        assertEquals(QuietSource.MANUAL, r.source)
        assertFalse(r.quiet)

        // 6 days 23 h old is still valid
        val fresh = QuietWindows(now.toInstant().minus(Duration.ofDays(7)).plusSeconds(60), d.windows)
        val r2 = QuietHoursResolver.resolve(now, manualOff, fresh, true)
        assertEquals(QuietSource.DYNAMIC, r2.source)
        assertTrue(r2.quiet)
    }

    @Test
    fun after_last_window_falls_to_manual() {
        // window ends 05:00 Dec 5 (+09:00) = 20:00Z Dec 4; now 06:00 Tokyo, manual 23:00-07:00 -> quiet
        val d = dyn(i("2026-12-04T03:00:00Z"), "2026-12-04T16:00:00Z" to "2026-12-04T20:00:00Z")
        val r = QuietHoursResolver.resolve(tokyoAt(5, 6, 0), defaultManual, d, true)
        assertEquals(QuietSource.MANUAL, r.source)
        assertTrue(r.quiet)
    }

    @Test
    fun before_updated_at_is_outside_coverage() {
        val d = dyn(i("2026-12-04T13:00:00Z"), "2026-12-04T14:30:00Z" to "2026-12-04T22:00:00Z")
        // 21:00 Tokyo = 12:00Z, before updated_at -> manual (23:00-07:00 says not quiet)
        val r = QuietHoursResolver.resolve(tokyoAt(4, 21, 0), defaultManual, d, true)
        assertEquals(QuietSource.MANUAL, r.source)
    }

    @Test
    fun follow_off_uses_manual() {
        val r = QuietHoursResolver.resolve(tokyoAt(4, 20, 0), ManualRange(19 * 60, 21 * 60, allDays), spec, false)
        assertEquals(QuietSource.MANUAL, r.source)
        assertTrue(r.quiet)
        assertEquals(null, r.dynamicCoveredUntil)
    }

    @Test
    fun no_dynamic_uses_manual() {
        val r = QuietHoursResolver.resolve(tokyoAt(5, 2, 0), defaultManual, null, true)
        assertEquals(QuietSource.MANUAL, r.source)
        assertTrue(r.quiet)
    }

    @Test
    fun manual_crosses_midnight() {
        val sat0200 = QuietHoursResolver.resolve(tokyoAt(5, 2, 0), defaultManual, null, true)
        assertTrue(sat0200.quiet)
        assertTrue(QuietHoursResolver.resolve(tokyoAt(4, 23, 0), defaultManual, null, true).quiet)
        assertTrue(QuietHoursResolver.resolve(tokyoAt(5, 6, 59), defaultManual, null, true).quiet)
        assertFalse(QuietHoursResolver.resolve(tokyoAt(5, 7, 0), defaultManual, null, true).quiet)
        assertFalse(QuietHoursResolver.resolve(tokyoAt(4, 22, 59), defaultManual, null, true).quiet)
    }

    @Test
    fun manual_day_pills() {
        val weekdays = ManualRange(
            23 * 60, 7 * 60,
            setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
        )
        assertFalse(QuietHoursResolver.resolve(tokyoAt(5, 23, 30), weekdays, null, true).quiet) // Sat 23:30
        assertTrue(QuietHoursResolver.resolve(tokyoAt(4, 23, 30), weekdays, null, true).quiet) // Fri 23:30
        assertTrue(QuietHoursResolver.resolve(tokyoAt(5, 2, 0), weekdays, null, true).quiet) // Sat 02:00, started Fri
        assertFalse(QuietHoursResolver.resolve(tokyoAt(7, 2, 0), weekdays, null, true).quiet) // Mon 02:00, started Sun
    }

    @Test
    fun manual_empty_days_never_active() {
        val none = ManualRange(23 * 60, 7 * 60, emptySet())
        assertFalse(QuietHoursResolver.resolve(tokyoAt(5, 2, 0), none, null, true).quiet)
        assertFalse(QuietHoursResolver.resolve(tokyoAt(4, 23, 30), none, null, true).quiet)
    }

    @Test
    fun manual_same_day_range() {
        val r = ManualRange(13 * 60, 15 * 60, allDays)
        assertTrue(QuietHoursResolver.resolve(tokyoAt(4, 14, 0), r, null, true).quiet)
        assertFalse(QuietHoursResolver.resolve(tokyoAt(4, 15, 0), r, null, true).quiet)
        assertFalse(QuietHoursResolver.resolve(tokyoAt(4, 2, 0), r, null, true).quiet)
    }

    @Test
    fun manual_start_equals_end_disabled() {
        val r = ManualRange(23 * 60, 23 * 60, allDays)
        assertFalse(QuietHoursResolver.resolve(tokyoAt(5, 2, 0), r, null, true).quiet)
        assertFalse(QuietHoursResolver.resolve(tokyoAt(4, 23, 0), r, null, true).quiet)
    }

    @Test
    fun dst_free_timezone_change() {
        val instant = ZonedDateTime.of(2026, 12, 4, 15, 0, 0, 0, ZoneId.of("UTC")) // Tokyo 00:00 Sat, Jakarta 22:00 Fri
        val inTokyo = QuietHoursResolver.resolve(instant.withZoneSameInstant(tokyo), defaultManual, null, true)
        val inJakarta = QuietHoursResolver.resolve(instant.withZoneSameInstant(jakarta), defaultManual, null, true)
        assertTrue(inTokyo.quiet)
        assertFalse(inJakarta.quiet)
        assertEquals(inTokyo.source, inJakarta.source)
    }

    @Test
    fun dynamic_decision_is_zone_independent() {
        val instant = ZonedDateTime.of(2026, 12, 4, 16, 0, 0, 0, ZoneId.of("UTC")) // inside spec window (14:30Z-22:00Z)
        assertTrue(QuietHoursResolver.resolve(instant.withZoneSameInstant(tokyo), defaultManual, spec, true).quiet)
        assertTrue(QuietHoursResolver.resolve(instant.withZoneSameInstant(jakarta), defaultManual, spec, true).quiet)
    }
}
