package ai.muse.gadgeteverywhere.asta.proactive

import ai.muse.gadgeteverywhere.asta.data.ManualRange
import ai.muse.gadgeteverywhere.asta.data.QuietHoursResolver
import ai.muse.gadgeteverywhere.asta.data.QuietWindows
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.TreeSet

/**
 * Pure "when did / will Jam Tenang switch" over the v1 resolver (same source of truth as Home and
 * QuietGate). The resolver's answer only changes at minute boundaries (manual range) and at the
 * dynamic windows' starts/ends and coverage edges, so evaluating exactly those points gives exact
 * transitions. Used by the planner for: the briefing wake (last quiet end), the wind-down target
 * (next quiet start) and the "deferred until quiet ends" time.
 */
class QuietTimeline(
    private val zone: ZoneId,
    private val manual: ManualRange,
    private val dynamic: QuietWindows?,
    private val followDynamic: Boolean,
) {
    fun isQuiet(at: Instant): Boolean =
        QuietHoursResolver.resolve(at.atZone(zone), manual, dynamic, followDynamic).quiet

    /** Latest instant in (now − lookback, now] where quiet switched on → off; null if none. */
    fun lastEnd(now: Instant, lookback: Duration = Duration.ofHours(24)): Instant? {
        var result: Instant? = null
        scan(now.minus(lookback), now) { prevQuiet, p, quiet -> if (prevQuiet && !quiet) result = p; false }
        return result
    }

    /** First instant in (from, from + lookahead] where quiet switches off → on; null if none. */
    fun nextStart(from: Instant, lookahead: Duration = Duration.ofHours(36)): Instant? {
        var result: Instant? = null
        scan(from, from.plus(lookahead)) { prevQuiet, p, quiet ->
            if (!prevQuiet && quiet) { result = p; true } else false
        }
        return result
    }

    /** First instant in (from, from + lookahead] where quiet switches on → off; null if none. */
    fun nextEnd(from: Instant, lookahead: Duration = Duration.ofHours(24)): Instant? {
        var result: Instant? = null
        scan(from, from.plus(lookahead)) { prevQuiet, p, quiet ->
            if (prevQuiet && !quiet) { result = p; true } else false
        }
        return result
    }

    /**
     * Walks the change points in (from, to] in order; [visit] gets (quiet just before, point, quiet
     * at point) and returns true to stop.
     */
    private fun scan(from: Instant, to: Instant, visit: (Boolean, Instant, Boolean) -> Boolean) {
        val points = TreeSet<Instant>()
        var m = from.truncatedTo(ChronoUnit.MINUTES).plus(1, ChronoUnit.MINUTES)
        while (!m.isAfter(to)) {
            points.add(m)
            m = m.plus(1, ChronoUnit.MINUTES)
        }
        val d = dynamic
        if (followDynamic && d != null) {
            val edges = ArrayList<Instant>()
            for (w in d.windows) { edges.add(w.start); edges.add(w.end) }
            edges.add(d.updatedAt)
            edges.add(d.updatedAt.plus(Duration.ofDays(7)).plusNanos(1)) // resolver: expired = after +7 d
            d.windows.maxOfOrNull { it.end }?.let { edges.add(it) }
            for (e in edges) if (e.isAfter(from) && !e.isAfter(to)) points.add(e)
        }
        var prev = isQuiet(from)
        for (p in points) {
            val q = isQuiet(p)
            if (visit(prev, p, q)) return
            prev = q
        }
    }
}
