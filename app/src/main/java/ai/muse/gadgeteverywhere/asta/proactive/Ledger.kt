package ai.muse.gadgeteverywhere.asta.proactive

import ai.muse.gadgeteverywhere.asta.data.AtomicJsonFile
import java.io.File
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.json.JSONArray
import org.json.JSONObject

/** What happened to one or more ledger keys (spec: kirim / buang dengan alasan / dilewati). */
enum class LedgerOutcome(val key: String) {
    /** Delivered (counts against the daily cap and the 10-minute gap). */
    SENT("sent"),

    /** Dropped by the gate, with [LedgerRecord.reason] (expired, daily_cap, ...). */
    DROPPED("dropped"),

    /** Wind-down skipped because Jam Tenang was already on (`skipped_quiet`). */
    SKIPPED("skipped"),

    /** Wind-down: "Nanti 15 menit" pressed. */
    SNOOZED("snoozed"),

    /** Wind-down: "Ya, tidur" pressed; [LedgerRecord.untilMs] = forced night until. */
    ACCEPTED("accepted"),

    /** Wind-down: last card closed with "Tidak sekarang". */
    DISMISSED("dismissed");

    companion object {
        fun fromKey(k: String?): LedgerOutcome? = values().firstOrNull { it.key == k }
    }
}

/**
 * One ledger line. A grouped delivery (several reminders in one card, the post-quiet summary)
 * is ONE record with several [keys], so it counts once against the cap.
 */
data class LedgerRecord(
    val keys: List<String>,
    val atMs: Long,
    val outcome: LedgerOutcome,
    val reason: String? = null,
    val untilMs: Long? = null,
)

/**
 * Immutable proactive ledger (task 4.2, spec "Batas frekuensi"). Pure; persisted by [LedgerStore]
 * in `filesDir/asta-state/proactive-ledger.json` — outside the workspace, so Muse's `file.write`
 * cannot reach it (design D2).
 */
class Ledger(val records: List<LedgerRecord>) {

    /** Delivered at least once (per-key "at most once"). */
    fun wasSent(key: String): Boolean = records.any { it.outcome == LedgerOutcome.SENT && key in it.keys }

    /** Sent, dropped or skipped: the planner never offers a closed key again. */
    fun isClosed(key: String): Boolean = records.any {
        key in it.keys && (it.outcome == LedgerOutcome.SENT || it.outcome == LedgerOutcome.DROPPED || it.outcome == LedgerOutcome.SKIPPED)
    }

    fun has(key: String, outcome: LedgerOutcome): Boolean = records.any { it.outcome == outcome && key in it.keys }

    fun all(key: String, outcome: LedgerOutcome): List<LedgerRecord> = records.filter { it.outcome == outcome && key in it.keys }

    /** Deliveries on the local calendar day [day] in [zone]. */
    fun sentOn(day: LocalDate, zone: ZoneId): Int {
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return records.count { it.outcome == LedgerOutcome.SENT && it.atMs >= start && it.atMs < end }
    }

    fun lastSentAt(): Instant? = records.filter { it.outcome == LedgerOutcome.SENT }.maxOfOrNull { it.atMs }?.let(Instant::ofEpochMilli)

    fun with(record: LedgerRecord): Ledger = Ledger(records + record)

    fun withAll(more: List<LedgerRecord>): Ledger = if (more.isEmpty()) this else Ledger(records + more)

    /** Drops records older than 14 days (and keeps at most [MAX_RECORDS], newest first). */
    fun pruned(now: Instant): Ledger {
        val cutoff = now.minus(RETENTION).toEpochMilli()
        val kept = records.filter { it.atMs >= cutoff }.sortedBy { it.atMs }.takeLast(MAX_RECORDS)
        return if (kept == records) this else Ledger(kept)
    }

    fun toJson(): JSONObject {
        val arr = JSONArray()
        for (r in records) {
            val o = JSONObject().put("keys", JSONArray(r.keys)).put("at", r.atMs).put("outcome", r.outcome.key)
            r.reason?.let { o.put("reason", it) }
            r.untilMs?.let { o.put("until", it) }
            arr.put(o)
        }
        return JSONObject().put("version", 1).put("records", arr)
    }

    override fun equals(other: Any?): Boolean = other is Ledger && other.records == records
    override fun hashCode(): Int = records.hashCode()

    companion object {
        val RETENTION: Duration = Duration.ofDays(14)
        const val MAX_RECORDS = 400
        val EMPTY = Ledger(emptyList())

        /** Lenient: bad records are skipped; a wrong version or shape gives null. */
        fun fromJson(o: JSONObject): Ledger? {
            if ((o.opt("version") as? Number)?.toInt() != 1) return null
            val arr = o.opt("records") as? JSONArray ?: return null
            val out = ArrayList<LedgerRecord>()
            for (i in 0 until arr.length()) {
                val r = arr.opt(i) as? JSONObject ?: continue
                val keysArr = r.opt("keys") as? JSONArray ?: continue
                val keys = (0 until keysArr.length()).mapNotNull { keysArr.opt(it) as? String }
                if (keys.isEmpty()) continue
                val at = (r.opt("at") as? Number)?.toLong() ?: continue
                val outcome = LedgerOutcome.fromKey(r.opt("outcome") as? String) ?: continue
                out.add(LedgerRecord(keys, at, outcome, r.opt("reason") as? String, (r.opt("until") as? Number)?.toLong()))
            }
            return Ledger(out)
        }
    }
}

/**
 * Durable ledger: [AtomicJsonFile] (atomic rename, `.bak` for a corrupt file, size limit).
 * Not thread-safe by itself: the engine uses it from its single thread only.
 */
class LedgerStore(private val file: AtomicJsonFile) {
    constructor(filesDir: File) : this(AtomicJsonFile(File(File(filesDir, DIR), NAME), MAX_BYTES))

    var ledger: Ledger = Ledger.EMPTY
        private set

    /** Reads the file (missing/corrupt = empty; a corrupt file is moved to `.bak` on the next save). */
    fun load(now: Instant): Ledger {
        val read = file.read()
        ledger = ((read as? AtomicJsonFile.Read.Ok)?.json?.let(Ledger::fromJson) ?: Ledger.EMPTY).pruned(now)
        return ledger
    }

    /** Appends, prunes and writes. A write failure keeps memory (never re-sends in this process). */
    fun append(records: List<LedgerRecord>, now: Instant): Boolean {
        if (records.isEmpty()) return true
        var next = ledger.withAll(records).pruned(now)
        var json = next.toJson()
        // Size guard: drop the oldest records until the file fits (never the ones just added).
        while (json.toString().toByteArray(Charsets.UTF_8).size > file.maxBytes && next.records.size > records.size) {
            next = Ledger(next.records.drop(1))
            json = next.toJson()
        }
        ledger = next
        return try {
            file.write(json)
            true
        } catch (e: Exception) {
            false
        }
    }

    companion object {
        const val DIR = "asta-state"
        const val NAME = "proactive-ledger.json"
        const val MAX_BYTES = 64 * 1024
    }
}
