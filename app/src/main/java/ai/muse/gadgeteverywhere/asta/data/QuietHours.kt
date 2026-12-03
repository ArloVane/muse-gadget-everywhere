package ai.muse.gadgeteverywhere.asta.data

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZonedDateTime
import java.time.format.DateTimeParseException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Manual quiet-hours range. [startMin]/[endMin] are minutes after local midnight;
 * a range with endMin <= startMin crosses midnight and belongs to the day it starts.
 * startMin == endMin disables the range; empty [days] means never active.
 */
data class ManualRange(val startMin: Int, val endMin: Int, val days: Set<DayOfWeek>)

data class QuietWindow(val start: Instant, val end: Instant)

data class QuietWindows(val updatedAt: Instant, val windows: List<QuietWindow>)

enum class QuietSource { DYNAMIC, MANUAL }

/** [dynamicCoveredUntil] is the end of the last dynamic window when source == DYNAMIC, else null. */
data class QuietDecision(val quiet: Boolean, val source: QuietSource, val dynamicCoveredUntil: Instant?)

/** ISO-8601 with mandatory offset (or Z) -> Instant, or null when malformed. */
internal fun parseIsoInstant(s: String): Instant? = try {
    OffsetDateTime.parse(s).toInstant()
} catch (e: DateTimeParseException) {
    null
}

/** Parser for workspace/asta/quiet-hours.json. */
object QuietHoursFile {
    const val MAX_BYTES = 8192
    const val MAX_WINDOWS = 14

    fun parse(text: String): QuietWindows? {
        if (text.toByteArray(Charsets.UTF_8).size > MAX_BYTES) return null
        val obj = try {
            JSONObject(text)
        } catch (e: JSONException) {
            return null
        }
        val version = obj.opt("version") as? Number ?: return null
        if (version.toDouble() != 1.0) return null
        val updatedAt = (obj.opt("updated_at") as? String)?.let(::parseIsoInstant) ?: return null
        val arr = obj.opt("windows") as? JSONArray ?: return null
        if (arr.length() < 1 || arr.length() > MAX_WINDOWS) return null

        val windows = ArrayList<QuietWindow>()
        for (idx in 0 until arr.length()) {
            val w = arr.opt(idx) as? JSONObject ?: continue
            val start = (w.opt("start") as? String)?.let(::parseIsoInstant) ?: continue
            val end = (w.opt("end") as? String)?.let(::parseIsoInstant) ?: continue
            if (!end.isAfter(start)) continue
            windows.add(QuietWindow(start, end))
        }
        if (windows.isEmpty()) return null
        windows.sortBy { it.start }
        return QuietWindows(updatedAt, windows)
    }
}

object QuietHoursResolver {
    private val EXPIRY: Duration = Duration.ofDays(7)

    fun resolve(
        now: ZonedDateTime,
        manual: ManualRange,
        dynamic: QuietWindows?,
        followDynamic: Boolean,
    ): QuietDecision {
        if (followDynamic && dynamic != null && dynamic.windows.isNotEmpty()) {
            val t = now.toInstant()
            val lastEnd = dynamic.windows.maxOf { it.end }
            val expired = t.isAfter(dynamic.updatedAt.plus(EXPIRY))
            val covered = !t.isBefore(dynamic.updatedAt) && t.isBefore(lastEnd)
            if (!expired && covered) {
                val inWindow = dynamic.windows.any { !t.isBefore(it.start) && t.isBefore(it.end) }
                return QuietDecision(inWindow, QuietSource.DYNAMIC, lastEnd)
            }
        }
        return QuietDecision(manualActive(now, manual), QuietSource.MANUAL, null)
    }

    private fun manualActive(now: ZonedDateTime, m: ManualRange): Boolean {
        if (m.startMin == m.endMin || m.days.isEmpty()) return false
        val minNow = now.hour * 60 + now.minute
        val today = now.dayOfWeek
        return if (m.startMin < m.endMin) {
            today in m.days && minNow >= m.startMin && minNow < m.endMin
        } else {
            // Crosses midnight: evening part belongs to today, morning part to the day before.
            (today in m.days && minNow >= m.startMin) ||
                (today.minus(1) in m.days && minNow < m.endMin)
        }
    }
}
