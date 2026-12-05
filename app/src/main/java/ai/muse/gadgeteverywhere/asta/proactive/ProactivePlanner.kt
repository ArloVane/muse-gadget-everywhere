package ai.muse.gadgeteverywhere.asta.proactive

import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.TreeMap

/** Owner-side signals the engine samples each tick (wall-clock instants). */
data class OwnerContext(val guest: Boolean, val lastInteraction: Instant?, val overlayActive: Boolean)

data class Decision(val delivery: Delivery, val result: GateResult)

data class Plan(
    /** Every candidate in priority order with its gate result; at most one is a Send. */
    val decisions: List<Decision>,
    /** To persist now: drops (with reason) and `skipped_quiet`. */
    val records: List<LedgerRecord>,
    /** Wind-down window running or "Ya, tidur" accepted: Home goes to night early. */
    val earlyNight: Boolean,
) {
    val toSend: Decision? get() = decisions.firstOrNull { it.result is GateResult.Send }
}

/**
 * Pure proactive planner (task 4.4/4.5, design D4). Given the time, the parsed contract files, the
 * ledger and the owner signals, it returns what to deliver now, what waits (and until when) and
 * what is dropped (with a reason). No Android, no clock reads, no I/O — the engine does those.
 */
object ProactivePlanner {
    /** A briefing updated more than this after the wake is "for the next morning", not for today. */
    val MORNING_GRACE: Duration = Duration.ofHours(3)
    val SNOOZE: Duration = Duration.ofMinutes(15)
    const val MAX_SNOOZES = 2

    /** Reminder items whose due date is more than this many days past are ignored. */
    const val STALE_DUE_DAYS = 2L

    /** "Ya, tidur" without a known quiet end keeps the night this long after the bedtime. */
    val ACCEPT_FALLBACK: Duration = Duration.ofHours(8)

    const val SUMMARY_MAX_LINES = 5

    fun plan(now: ZonedDateTime, inputs: ProactiveInputs, ledger: Ledger, owner: OwnerContext): Plan {
        val zone = now.zone
        val t = now.toInstant()
        val tl = QuietTimeline(zone, inputs.manual, inputs.quietWindows, inputs.followDynamic)
        val quiet = tl.isQuiet(t)
        val ctx = GateContext(
            now = t, zone = zone, quiet = quiet,
            quietEndsAt = if (quiet) tl.nextEnd(t) else null,
            lastInteraction = owner.lastInteraction, guest = owner.guest, overlayActive = owner.overlayActive,
        )
        val records = ArrayList<LedgerRecord>()
        val candidates = ArrayList<Delivery>()

        val wd = winddown(t, zone, inputs, ledger, tl, quiet, records)
        wd.first?.let(candidates::add)
        briefing(t, zone, inputs, ledger, ctx, tl)?.let(candidates::add)
        candidates += coalesce(reminders(t, zone, inputs, ledger), tl.lastEnd(t), quiet, t)

        // Gate in priority order against a simulated ledger: after one Send the rest see the
        // 10-minute gap, so a single tick never delivers twice.
        var sim = ledger
        val decisions = candidates.map { d ->
            val r = DeliveryGate.check(d, ctx, sim)
            when (r) {
                is GateResult.Send -> sim = sim.with(LedgerRecord(d.keys, t.toEpochMilli(), LedgerOutcome.SENT))
                is GateResult.Drop -> if (r.reason != "already_sent") {
                    records += LedgerRecord(d.keys, t.toEpochMilli(), LedgerOutcome.DROPPED, r.reason)
                }
                is GateResult.Defer -> Unit
            }
            Decision(d, r)
        }
        return Plan(decisions, records, wd.second)
    }

    // ------------------------------------------------------------------ briefing (4.9)

    /** Most recent 04:00 local at or before [t]. */
    internal fun last0400(t: Instant, zone: ZoneId): Instant {
        val z = t.atZone(zone)
        val today = z.toLocalDate().atTime(4, 0).atZone(zone).toInstant()
        return if (t.isBefore(today)) z.toLocalDate().minusDays(1).atTime(4, 0).atZone(zone).toInstant() else today
    }

    /**
     * Wake = the earlier of (b) the end of Jam Tenang and (a) the owner's first interaction since
     * then (or since 04:00 when there was no Jam Tenang that day). (b) alone shows the card
     * silently; (a) with the owner present (≤ 120 s) shows it with `speech` — once per id each.
     */
    private fun briefing(t: Instant, zone: ZoneId, inputs: ProactiveInputs, ledger: Ledger, ctx: GateContext, tl: QuietTimeline): Delivery? {
        if (!inputs.switches.briefing) return null
        val b = inputs.briefing?.takeIf { BriefingFile.isLive(it, t) } ?: return null
        val day0400 = last0400(t, zone)
        // Only a quiet end of "this day" (since local midnight before the last 04:00) counts.
        val lastEnd = tl.lastEnd(t, Duration.between(day0400.minus(Duration.ofHours(4)), t))
        val boundary = lastEnd ?: day0400
        val interaction = ctx.lastInteraction?.takeIf { !it.isBefore(boundary) && !it.isAfter(t) }
        val wake = lastEnd ?: interaction ?: return null
        if (b.updatedAt.isAfter(wake.plus(MORNING_GRACE))) return null // written for the next morning

        val cardKey = "briefing:${b.id}:card"
        val speechKey = "briefing:${b.id}:speech"
        val present = interaction != null && DeliveryGate.ownerPresent(ctx)
        fun make(keys: List<String>, speech: String?, due: Instant) = Delivery(
            kind = ProactiveKind.BRIEFING, keys = keys, label = ProactiveText.LABEL_BRIEFING,
            title = b.title, lines = b.lines.map { it.text }, speech = speech, speechInQuietWindow = true,
            isPrivate = b.isPrivate, dueAt = due, expiresAt = b.expiresAt,
        )
        if (present && b.speech != null && !ledger.isClosed(speechKey)) return make(listOf(cardKey, speechKey), b.speech, interaction!!)
        if (!ledger.isClosed(cardKey)) return make(listOf(cardKey), null, wake)
        return null
    }

    // ------------------------------------------------------------------ wind-down (4.10)

    private fun winddown(
        t: Instant, zone: ZoneId, inputs: ProactiveInputs, ledger: Ledger, tl: QuietTimeline, quiet: Boolean,
        records: MutableList<LedgerRecord>,
    ): Pair<Delivery?, Boolean> {
        val nowMs = t.toEpochMilli()
        val forced = ledger.records.any { it.outcome == LedgerOutcome.ACCEPTED && (it.untilMs ?: 0L) > nowMs }
        if (!inputs.switches.winddown) return null to forced
        val w = inputs.winddown?.takeIf { WinddownFile.isLive(it, t) }
        // Target: winddown.json bedtime, else the next Jam Tenang start (dynamic, then manual).
        val target: Instant = w?.bedtime ?: (if (quiet) null else tl.nextStart(t)) ?: return null to forced
        val lead = Duration.ofMinutes((w?.leadMin ?: WinddownFile.DEFAULT_LEAD).toLong())
        val start = target.minus(lead)
        if (t.isBefore(start) || !t.isBefore(target)) return null to forced

        val base = "winddown:${w?.id ?: "auto"}:${target.epochSecond}"
        if (ledger.isClosed(base) || ledger.has(base, LedgerOutcome.ACCEPTED) || ledger.has(base, LedgerOutcome.DISMISSED)) {
            return null to forced
        }
        if (quiet) {
            // Jam Tenang already on: wind-down stops / is skipped (recorded once, before any card).
            val anyCard = (0..MAX_SNOOZES).any { ledger.wasSent("$base:$it") }
            if (!anyCard) records += LedgerRecord(listOf(base), nowMs, LedgerOutcome.SKIPPED, "skipped_quiet")
            return null to forced
        }
        val snoozes = ledger.all(base, LedgerOutcome.SNOOZED)
        val n = snoozes.size
        if (n > MAX_SNOOZES) return null to true
        val due = if (n == 0) start else Instant.ofEpochMilli(snoozes.maxOf { it.atMs }).plus(SNOOZE)
        val key = "$base:$n"
        if (ledger.isClosed(key) || t.isBefore(due)) return null to true

        val acceptUntil = tl.nextEnd(target)?.takeIf { it.isAfter(target) } ?: target.plus(ACCEPT_FALLBACK)
        val bedLocal: LocalTime = target.atZone(zone).toLocalTime()
        val lines = listOfNotNull(ProactiveText.bedtimeLine(bedLocal), w?.message)
        val buttons = listOf(
            CardButton(ProactiveText.ID_SLEEP, ProactiveText.BTN_SLEEP),
            if (n < MAX_SNOOZES) CardButton(ProactiveText.ID_SNOOZE, ProactiveText.BTN_SNOOZE)
            else CardButton(ProactiveText.ID_DISMISS, ProactiveText.BTN_DISMISS),
        )
        val d = Delivery(
            kind = ProactiveKind.WINDDOWN, keys = listOf(key), label = ProactiveText.LABEL_WINDDOWN,
            title = ProactiveText.WINDDOWN_TITLE, lines = lines,
            speech = if (n == 0) w?.message else null, // once, at the start, never in Jam Tenang
            speechInQuietWindow = false, isPrivate = false, dueAt = due, expiresAt = target,
            buttons = buttons, winddown = WinddownMeta(base, w?.id ?: "auto", target, acceptUntil),
        )
        return d to true
    }

    // ------------------------------------------------------------------ reminders (4.11)

    private fun reminders(t: Instant, zone: ZoneId, inputs: ProactiveInputs, ledger: Ledger): List<Delivery> {
        if (!inputs.switches.reminders) return emptyList()
        val r = inputs.reminders ?: return emptyList()
        val today = t.atZone(zone).toLocalDate()
        val bySlot = TreeMap<Instant, MutableList<Pair<ReminderItem, Int>>>()
        for (item in r.items) {
            if (item.due.isBefore(today.minusDays(STALE_DUE_DAYS))) continue
            for (n in item.remindDaysBefore) {
                val slot = item.due.minusDays(n.toLong()).atTime(item.remindAt).atZone(zone).toInstant()
                if (slot.isAfter(t)) continue
                if (ledger.isClosed(key(item, n))) continue
                bySlot.getOrPut(slot) { ArrayList() }.add(item to n)
            }
        }
        return bySlot.map { (slot, list) -> reminderDelivery(slot, list, zone) }
    }

    /** Ledger key: (kind, id, offset) + due date, so a reused id for next month's bill is a new key. */
    internal fun key(item: ReminderItem, n: Int): String = "reminder:${item.id}:${item.due}:$n"

    private fun reminderDelivery(slot: Instant, list: List<Pair<ReminderItem, Int>>, zone: ZoneId): Delivery {
        val day = slot.atZone(zone).toLocalDate()
        val rels = list.map { (item, _) -> item to ProactiveText.dueRelative(item.due, day) }
        return Delivery(
            kind = ProactiveKind.REMINDER,
            keys = list.map { (item, n) -> key(item, n) },
            label = ProactiveText.LABEL_REMINDER,
            title = ProactiveText.reminderTitle(list.size, list[0].first.title),
            lines = rels.map { (item, rel) -> ProactiveText.reminderLine(item.title, item.amountText, rel) },
            speech = ProactiveText.reminderSpeech(rels.map { (item, rel) -> item.title to rel }),
            speechInQuietWindow = false, // spec: a sentence only when it is not Jam Tenang
            isPrivate = true, // reminders are always private
            dueAt = slot,
            expiresAt = day.plusDays(1).atStartOfDay(zone).toInstant(), // "jendela hari itu"
        )
    }

    // ------------------------------------------------------------------ post-quiet summary (4.5)

    /**
     * Reminders that fell due during the Jam Tenang that just ended become ONE summary card
     * (no flood, no sentence). Expired ones are left alone so the gate drops them with a reason.
     */
    internal fun coalesce(groups: List<Delivery>, lastEnd: Instant?, quiet: Boolean, t: Instant): List<Delivery> {
        if (quiet || lastEnd == null) return groups
        val held = groups.filter { t.isBefore(it.expiresAt) && it.dueAt.isBefore(lastEnd) }
        if (held.size < 2 && held.sumOf { it.keys.size } < 2) return groups
        val lines = held.flatMap { it.lines }
        val shown = if (lines.size > SUMMARY_MAX_LINES) {
            lines.take(SUMMARY_MAX_LINES - 1) + ProactiveText.more(lines.size - (SUMMARY_MAX_LINES - 1))
        } else lines
        val summary = Delivery(
            kind = ProactiveKind.SUMMARY,
            keys = held.flatMap { it.keys },
            label = ProactiveText.LABEL_SUMMARY,
            title = ProactiveText.summaryTitle(lines.size),
            lines = shown,
            speech = null,
            speechInQuietWindow = false,
            isPrivate = held.any { it.isPrivate },
            dueAt = lastEnd,
            expiresAt = held.minOf { it.expiresAt },
        )
        return listOf(summary) + groups.filter { it !in held }
    }
}
