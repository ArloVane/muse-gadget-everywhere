package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.data.QuietHoursFile
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class QuietHoursFileTest {
    private fun file(vararg windows: String, updatedAt: String = "2026-12-04T12:00:00+09:00") =
        """{"version":1,"updated_at":"$updatedAt","windows":[${windows.joinToString(",")}]}"""

    private fun w(start: String, end: String) = """{"start":"$start","end":"$end"}"""

    @Test
    fun spec_example_valid() {
        val q = QuietHoursFile.parse(
            file(w("2026-12-04T23:30:00+09:00", "2026-12-05T07:00:00+09:00")),
        )
        assertNotNull(q)
        q!!
        assertEquals(Instant.parse("2026-12-04T03:00:00Z"), q.updatedAt)
        assertEquals(1, q.windows.size)
        assertEquals(Instant.parse("2026-12-04T14:30:00Z"), q.windows[0].start)
        assertEquals(Instant.parse("2026-12-04T22:00:00Z"), q.windows[0].end)
    }

    @Test
    fun spec_example_without_seconds_parses_as_given_in_spec() {
        // Spec writes "2026-12-04T23:30+09:00" (no seconds); ISO offset parser accepts it.
        val q = QuietHoursFile.parse(
            file(w("2026-12-04T23:30+09:00", "2026-12-05T07:00+09:00")),
        )
        assertNotNull(q)
        assertEquals(Instant.parse("2026-12-04T14:30:00Z"), q!!.windows[0].start)
    }

    @Test
    fun end_before_start_dropped_others_kept() {
        val q = QuietHoursFile.parse(
            file(
                w("2026-12-05T07:00:00+09:00", "2026-12-04T23:30:00+09:00"),
                w("2026-12-05T23:30:00+09:00", "2026-12-06T07:00:00+09:00"),
                w("2026-12-06T23:30:00+09:00", "2026-12-06T23:30:00+09:00"),
            ),
        )!!
        assertEquals(1, q.windows.size)
        assertEquals(Instant.parse("2026-12-05T14:30:00Z"), q.windows[0].start)
    }

    @Test
    fun all_windows_invalid_null() {
        assertNull(QuietHoursFile.parse(file(w("2026-12-05T07:00:00+09:00", "2026-12-04T23:30:00+09:00"))))
    }

    @Test
    fun fifteen_windows_rejected() {
        val many = (1..15).map { d ->
            val day = (10 + d).toString().padStart(2, '0')
            w("2027-01-${day}T23:00:00+09:00", "2027-01-${day}T23:30:00+09:00")
        }
        assertNull(QuietHoursFile.parse(file(*many.toTypedArray())))
        assertNotNull(QuietHoursFile.parse(file(*many.take(14).toTypedArray())))
    }

    @Test
    fun empty_windows_null() {
        assertNull(QuietHoursFile.parse(file()))
    }

    @Test
    fun missing_updated_at_or_bad_version_null() {
        assertNull(QuietHoursFile.parse("""{"version":1,"windows":[${w("2026-12-04T23:30:00+09:00", "2026-12-05T07:00:00+09:00")}]}"""))
        assertNull(QuietHoursFile.parse("""{"version":2,"updated_at":"2026-12-04T12:00:00+09:00","windows":[${w("2026-12-04T23:30:00+09:00", "2026-12-05T07:00:00+09:00")}]}"""))
    }

    @Test
    fun broken_json_null() {
        assertNull(QuietHoursFile.parse("""{"version":1,"updated_at":"2026-12-04T12:00:00+09:00","windows":["""))
    }

    @Test
    fun oversize_null() {
        val base = file(w("2026-12-04T23:30:00+09:00", "2026-12-05T07:00:00+09:00"))
        val over = base + " ".repeat(8193 - base.toByteArray(Charsets.UTF_8).size)
        assertEquals(8193, over.toByteArray(Charsets.UTF_8).size)
        assertNull(QuietHoursFile.parse(over))
        val exact = base + " ".repeat(8192 - base.toByteArray(Charsets.UTF_8).size)
        assertNotNull(QuietHoursFile.parse(exact))
    }
}
