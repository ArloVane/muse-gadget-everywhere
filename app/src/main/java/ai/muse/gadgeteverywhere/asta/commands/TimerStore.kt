package ai.muse.gadgeteverywhere.asta.commands

import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

data class TimerEntry(val id: String, val label: String, val endEpochMs: Long, val startedEpochMs: Long)

data class TimerStatus(val id: String, val label: String, val remainingS: Long)

/**
 * Pure, immutable timer list persisted as `workspace/asta/timers.json` (task 3.3, design D7):
 * `{"version":1,"timers":[{"id","label","end_ms","started_ms"}]}`. Wall-clock epoch ms so a timer
 * survives a process restart. Max [MAX_ACTIVE] running timers; a finished timer is removed by the
 * runner the moment it fires, so it can never ring twice.
 */
class TimerStore(val timers: List<TimerEntry>) {

    /**
     * New or replacing timer. Same [id] replaces the old one (no count change); a 6th running timer
     * with a new id is rejected `too_many_timers`. Already-due entries do not count (they fire now).
     */
    fun set(id: String?, label: String?, seconds: Long, nowMs: Long, newId: () -> String): Pair<TimerStore, TimerEntry> {
        require(seconds in 1..MAX_SECONDS) { "seconds must be 1..$MAX_SECONDS" }
        val l = label ?: DEFAULT_LABEL
        require(l.isNotBlank() && Params.codePoints(l) <= MAX_LABEL) { "label must be 1..$MAX_LABEL characters" }
        val tid = id ?: generateSequence(newId).first { candidate -> timers.none { it.id == candidate } }
        require(ID_PATTERN.matches(tid)) { "id must be 1..$MAX_ID letters, digits, _ or -" }
        val others = timers.filter { it.id != tid }
        check(others.count { it.endEpochMs > nowMs } < MAX_ACTIVE) { "too_many_timers" }
        val entry = TimerEntry(tid, l, nowMs + seconds * 1000L, nowMs)
        return TimerStore((others + entry).sortedBy { it.endEpochMs }) to entry
    }

    fun cancel(id: String): TimerStore {
        check(timers.any { it.id == id }) { "timer_not_found" }
        return TimerStore(timers.filter { it.id != id })
    }

    fun without(ids: Collection<String>): TimerStore = TimerStore(timers.filter { it.id !in ids })

    /** Running timers, nearest first, with whole seconds left (rounded up, never below 0). */
    fun status(nowMs: Long): List<TimerStatus> = timers.sortedBy { it.endEpochMs }.map {
        TimerStatus(it.id, it.label, ceilSeconds(it.endEpochMs - nowMs))
    }

    /** Nearest timer still running at [nowMs], or null. */
    fun nearest(nowMs: Long): TimerEntry? = timers.filter { it.endEpochMs > nowMs }.minByOrNull { it.endEpochMs }

    fun toJson(): JSONObject = JSONObject().put("version", 1).put("timers", JSONArray().apply {
        for (t in timers) put(JSONObject().put("id", t.id).put("label", t.label).put("end_ms", t.endEpochMs).put("started_ms", t.startedEpochMs))
    })

    override fun equals(other: Any?): Boolean = other is TimerStore && other.timers == timers
    override fun hashCode(): Int = timers.hashCode()

    companion object {
        const val PATH = "asta/timers.json"
        const val MAX_BYTES = 4096
        const val MAX_ACTIVE = 5
        const val MAX_SECONDS = 86_400L
        const val MAX_LABEL = 40
        const val MAX_ID = 24
        const val DEFAULT_LABEL = "Timer"
        private val ID_PATTERN = Regex("[A-Za-z0-9_-]{1,$MAX_ID}")

        val EMPTY = TimerStore(emptyList())

        fun ceilSeconds(ms: Long): Long = if (ms <= 0) 0 else (ms + 999) / 1000

        /**
         * File → store. Wrong version / no `timers` array → null (caller keeps the last valid list).
         * Malformed items are dropped; more than [MAX_ACTIVE] keeps the nearest ones.
         */
        fun parse(obj: JSONObject): TimerStore? {
            if ((obj.opt("version") as? Number)?.toDouble() != 1.0) return null
            val arr = obj.opt("timers") as? JSONArray ?: return null
            val out = ArrayList<TimerEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.opt(i) as? JSONObject ?: continue
                val id = o.opt("id") as? String ?: continue
                val label = o.opt("label") as? String ?: continue
                val end = (o.opt("end_ms") as? Number)?.toLong() ?: continue
                val started = (o.opt("started_ms") as? Number)?.toLong() ?: end
                if (!ID_PATTERN.matches(id) || label.isBlank() || Params.codePoints(label) > MAX_LABEL) continue
                if (out.any { it.id == id }) continue
                out += TimerEntry(id, label, end, started)
            }
            return TimerStore(out.sortedBy { it.endEpochMs }.take(MAX_ACTIVE))
        }
    }
}

/** How a timer that reached its end is finished (tasks 3.4, 3.5). */
enum class TimerFinish {
    /** Fired within [TimerSchedule.ON_TIME_MS] of `end`: ring + speech + card. */
    ON_TIME,
    /** Found up to 10 min after `end` (process was dead / device asleep): ring once, marked late. */
    LATE,
    /** Found more than 10 min after `end`: no sound, the card only says it finished. */
    SILENT,
}

/** Pure timing rules for the runner (design D7). */
object TimerSchedule {
    const val ON_TIME_MS = 1_000L
    const val LATE_LIMIT_MS = 10 * 60_000L

    fun finishKind(entry: TimerEntry, nowMs: Long): TimerFinish {
        val overdue = nowMs - entry.endEpochMs
        return when {
            overdue <= ON_TIME_MS -> TimerFinish.ON_TIME
            overdue <= LATE_LIMIT_MS -> TimerFinish.LATE
            else -> TimerFinish.SILENT
        }
    }

    /** Entries whose end is at or before [nowMs] (to finish now), oldest first. */
    fun due(store: TimerStore, nowMs: Long): List<TimerEntry> =
        store.timers.filter { it.endEpochMs <= nowMs }.sortedBy { it.endEpochMs }

    /** Delay for the one exact `Handler.postDelayed` (null when nothing is pending). */
    fun nextDelayMs(store: TimerStore, nowMs: Long): Long? =
        store.timers.minOfOrNull { it.endEpochMs }?.let { maxOf(0L, it - nowMs) }

    /** Countdown text for the glance: `MM:SS` below one hour, `H:MM:SS` from one hour. */
    fun countdown(remainingMs: Long): String {
        val total = TimerStore.ceilSeconds(remainingMs)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s) else String.format(Locale.ROOT, "%02d:%02d", m, s)
    }

    /** "Timer ayam goreng selesai"; the default label is not doubled ("Timer selesai"). */
    fun doneSentence(label: String): String =
        if (label.trim().equals(TimerStore.DEFAULT_LABEL, ignoreCase = true)) "Timer selesai" else "Timer $label selesai"
}

/**
 * Owner-set timers bypass quiet hours (spec quiet-hours exception, design D5/D12 "ownerSet"),
 * but never draw over the Listening overlay: while the mic is open the finish waits. This is the
 * timer branch of the future `DeliveryGate` (tasks 4.3); `QuietGate` itself is not changed.
 */
object TimerDelivery {
    enum class Decision { DELIVER, WAIT_FOR_LISTENING }

    @Suppress("UNUSED_PARAMETER")
    fun decide(avatar: AvatarState, quietHours: Boolean): Decision =
        if (avatar == AvatarState.LISTENING) Decision.WAIT_FOR_LISTENING else Decision.DELIVER
}
