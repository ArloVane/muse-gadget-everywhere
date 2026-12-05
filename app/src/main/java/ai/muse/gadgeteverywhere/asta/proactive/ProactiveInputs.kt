package ai.muse.gadgeteverywhere.asta.proactive

import ai.muse.gadgeteverywhere.asta.data.ManualRange
import ai.muse.gadgeteverywhere.asta.data.QuietWindows
import ai.muse.gadgeteverywhere.asta.data.parseIsoInstant
import ai.muse.gadgeteverywhere.asta.theme.IconNames
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeParseException
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

// Pure parsers for the three proactive contract files (spec proactive-engine, task 4.1).
// Muse writes CONTENT (what to say/show and until when); the app decides WHEN (design D3).
// Every parser returns null for an invalid file; the caller (WorkspaceWatcher) then keeps the last
// valid content. Expiry is NOT checked here: it is evaluated against the system clock on every tick.

data class BriefingLine(val text: String, val icon: String?)

data class Briefing(
    val id: String,
    val updatedAt: Instant,
    val expiresAt: Instant,
    val title: String,
    val lines: List<BriefingLine>,
    val speech: String?,
    val isPrivate: Boolean,
)

data class Winddown(
    val id: String,
    val updatedAt: Instant,
    val expiresAt: Instant,
    val bedtime: Instant?,
    val leadMin: Int?,
    val message: String?,
)

enum class ReminderKind(val key: String) { BILL("bill"), SUBSCRIPTION("subscription") }

data class ReminderItem(
    val id: String,
    val kind: ReminderKind,
    val title: String,
    val amountText: String?,
    val due: LocalDate,
    val remindDaysBefore: List<Int>,
    val remindAt: LocalTime,
)

data class Reminders(val updatedAt: Instant, val items: List<ReminderItem>)

/** Per-event switches from AstaSettings.proactive.* (all on by default). */
data class ProactiveSwitches(val briefing: Boolean = true, val winddown: Boolean = true, val reminders: Boolean = true)

/** Everything the planner reads besides the ledger and the owner signals. */
data class ProactiveInputs(
    val briefing: Briefing?,
    val winddown: Winddown?,
    val reminders: Reminders?,
    val quietWindows: QuietWindows?,
    val manual: ManualRange,
    val followDynamic: Boolean,
    val switches: ProactiveSwitches = ProactiveSwitches(),
)

object ProactiveFiles {
    const val BRIEFING = "asta/briefing.json"
    const val WINDDOWN = "asta/winddown.json"
    const val REMINDERS = "asta/reminders.json"

    /** Same 8 KiB limit for all three files (spec). */
    const val MAX_BYTES = 8192
    const val MAX_ID = 40
}

/** Shared field readers (code-point lengths, like GlanceFile). */
internal object Fields {
    fun len(s: String): Int = s.codePointCount(0, s.length)

    fun obj(text: String, maxBytes: Int): JSONObject? {
        if (text.toByteArray(Charsets.UTF_8).size > maxBytes) return null
        val o = try { JSONObject(text) } catch (e: JSONException) { return null }
        val version = o.opt("version") as? Number ?: return null
        if (version.toDouble() != 1.0) return null
        return o
    }

    /** Required non-blank string of at most [max] code points, or null. */
    fun str(o: JSONObject, key: String, max: Int): String? {
        val s = o.opt(key) as? String ?: return null
        if (s.isBlank() || len(s) > max) return null
        return s
    }

    /** Absent → [Absent]; present but invalid → [Invalid]; else the value. */
    sealed class Opt<out T> {
        object Absent : Opt<Nothing>()
        object Invalid : Opt<Nothing>()
        data class Value<T>(val v: T) : Opt<T>()
    }

    fun optStr(o: JSONObject, key: String, max: Int): Opt<String> = when (val v = o.opt(key)) {
        null, JSONObject.NULL -> Opt.Absent
        is String -> if (v.isBlank() || len(v) > max) Opt.Invalid else Opt.Value(v)
        else -> Opt.Invalid
    }

    fun instant(o: JSONObject, key: String): Instant? = (o.opt(key) as? String)?.let(::parseIsoInstant)

    fun optInstant(o: JSONObject, key: String): Opt<Instant> = when (val v = o.opt(key)) {
        null, JSONObject.NULL -> Opt.Absent
        is String -> parseIsoInstant(v)?.let { Opt.Value(it) } ?: Opt.Invalid
        else -> Opt.Invalid
    }

    /** Integral JSON number (no fraction), else null. */
    fun int(v: Any?): Int? {
        val n = v as? Number ?: return null
        val d = n.toDouble()
        if (d.isNaN() || d != Math.floor(d) || d < Int.MIN_VALUE || d > Int.MAX_VALUE) return null
        return d.toInt()
    }
}

/** `workspace/asta/briefing.json`. */
object BriefingFile {
    const val MAX_TITLE = 40
    const val MAX_LINE = 80
    const val MAX_LINES = 5
    const val MAX_SPEECH = 400
    const val DEFAULT_TITLE = "Selamat pagi"

    /** A briefing older than this (by `updated_at`) is never delivered. */
    val MAX_AGE: Duration = Duration.ofHours(18)

    fun parse(text: String): Briefing? {
        val o = Fields.obj(text, ProactiveFiles.MAX_BYTES) ?: return null
        val id = Fields.str(o, "id", ProactiveFiles.MAX_ID) ?: return null
        val updatedAt = Fields.instant(o, "updated_at") ?: return null
        val expiresAt = Fields.instant(o, "expires_at") ?: return null
        val title = when (val t = Fields.optStr(o, "title", MAX_TITLE)) {
            is Fields.Opt.Value -> t.v
            Fields.Opt.Absent -> DEFAULT_TITLE
            Fields.Opt.Invalid -> return null
        }
        val arr = o.opt("lines") as? JSONArray ?: return null
        if (arr.length() < 1 || arr.length() > MAX_LINES) return null
        val lines = ArrayList<BriefingLine>()
        for (i in 0 until arr.length()) {
            val l = arr.opt(i) as? JSONObject ?: return null
            val t = Fields.str(l, "text", MAX_LINE) ?: return null
            // Unknown icon: dropped (the line stays valid), same spirit as glance.json.
            val icon = (l.opt("icon") as? String)?.takeIf { it in IconNames.N5 }
            lines.add(BriefingLine(t, icon))
        }
        val speech = when (val s = Fields.optStr(o, "speech", MAX_SPEECH)) {
            is Fields.Opt.Value -> s.v
            Fields.Opt.Absent -> null
            Fields.Opt.Invalid -> return null
        }
        val isPrivate = o.opt("private") == true
        return Briefing(id, updatedAt, expiresAt, title, lines, speech, isPrivate)
    }

    /** Not expired and `updated_at` at most 18 h old (and not in the future by more than 5 min). */
    fun isLive(b: Briefing, now: Instant): Boolean {
        if (!now.isBefore(b.expiresAt)) return false
        if (b.updatedAt.isAfter(now.plus(CLOCK_SKEW))) return false
        return Duration.between(b.updatedAt, now) <= MAX_AGE
    }

    private val CLOCK_SKEW: Duration = Duration.ofMinutes(5)
}

/** `workspace/asta/winddown.json`. */
object WinddownFile {
    const val MAX_MESSAGE = 120
    const val LEAD_MIN = 10
    const val LEAD_MAX = 120
    const val DEFAULT_LEAD = 30

    fun parse(text: String): Winddown? {
        val o = Fields.obj(text, ProactiveFiles.MAX_BYTES) ?: return null
        val id = Fields.str(o, "id", ProactiveFiles.MAX_ID) ?: return null
        val updatedAt = Fields.instant(o, "updated_at") ?: return null
        val expiresAt = Fields.instant(o, "expires_at") ?: return null
        val bedtime = when (val b = Fields.optInstant(o, "bedtime")) {
            is Fields.Opt.Value -> b.v
            Fields.Opt.Absent -> null
            Fields.Opt.Invalid -> return null
        }
        val lead: Int? = when (val raw = o.opt("lead_min")) {
            null, JSONObject.NULL -> null
            else -> Fields.int(raw)?.takeIf { it in LEAD_MIN..LEAD_MAX } ?: return null
        }
        val message = when (val m = Fields.optStr(o, "message", MAX_MESSAGE)) {
            is Fields.Opt.Value -> m.v
            Fields.Opt.Absent -> null
            Fields.Opt.Invalid -> return null
        }
        return Winddown(id, updatedAt, expiresAt, bedtime, lead, message)
    }

    fun isLive(w: Winddown, now: Instant): Boolean = now.isBefore(w.expiresAt)
}

/** `workspace/asta/reminders.json`. Bad items are skipped; the rest is used. */
object RemindersFile {
    const val MAX_ITEMS = 30
    const val MAX_TITLE = 40
    const val MAX_AMOUNT = 20
    const val MAX_DAYS_BEFORE = 14
    val DEFAULT_DAYS_BEFORE: List<Int> = listOf(1, 0)
    val DEFAULT_REMIND_AT: LocalTime = LocalTime.of(10, 0)

    private val DATE = Regex("""\d{4}-\d{2}-\d{2}""")
    private val TIME = Regex("""([01]\d|2[0-3]):[0-5]\d""")

    fun parse(text: String): Reminders? {
        val o = Fields.obj(text, ProactiveFiles.MAX_BYTES) ?: return null
        val updatedAt = Fields.instant(o, "updated_at") ?: return null
        val arr = o.opt("items") as? JSONArray ?: return null
        if (arr.length() > MAX_ITEMS) return null
        val items = ArrayList<ReminderItem>()
        val seen = HashSet<String>()
        for (i in 0 until arr.length()) {
            val item = (arr.opt(i) as? JSONObject)?.let(::parseItem) ?: continue
            if (seen.add(item.id)) items.add(item) // duplicate id: first one wins
        }
        return Reminders(updatedAt, items)
    }

    internal fun parseItem(o: JSONObject): ReminderItem? {
        val id = Fields.str(o, "id", ProactiveFiles.MAX_ID) ?: return null
        val kind = ReminderKind.values().firstOrNull { it.key == o.opt("kind") } ?: return null
        val title = Fields.str(o, "title", MAX_TITLE) ?: return null
        val amount = when (val a = Fields.optStr(o, "amount_text", MAX_AMOUNT)) {
            is Fields.Opt.Value -> a.v
            Fields.Opt.Absent -> null
            Fields.Opt.Invalid -> return null
        }
        val dueRaw = o.opt("due") as? String ?: return null
        if (!DATE.matches(dueRaw)) return null
        val due = try { LocalDate.parse(dueRaw) } catch (e: DateTimeParseException) { return null }
        val days: List<Int> = when (val d = o.opt("remind_days_before")) {
            null, JSONObject.NULL -> DEFAULT_DAYS_BEFORE
            is JSONArray -> {
                if (d.length() < 1) return null
                val out = ArrayList<Int>()
                for (k in 0 until d.length()) {
                    val n = Fields.int(d.opt(k)) ?: return null
                    if (n !in 0..MAX_DAYS_BEFORE) return null
                    if (n !in out) out.add(n)
                }
                out.sortedDescending()
            }
            else -> return null
        }
        val at: LocalTime = when (val t = o.opt("remind_at")) {
            null, JSONObject.NULL -> DEFAULT_REMIND_AT
            is String -> if (TIME.matches(t)) LocalTime.parse(t) else return null
            else -> return null
        }
        return ReminderItem(id, kind, title, amount, due, days, at)
    }
}
