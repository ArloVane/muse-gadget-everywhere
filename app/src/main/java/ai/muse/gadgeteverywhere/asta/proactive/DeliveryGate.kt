package ai.muse.gadgeteverywhere.asta.proactive

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

enum class ProactiveKind(val key: String) {
    BRIEFING("briefing"), WINDDOWN("winddown"), REMINDER("reminder"), SUMMARY("summary")
}

data class CardButton(val id: String, val label: String)

/** Wind-down bookkeeping carried by its card (button handling in the executor). */
data class WinddownMeta(val baseKey: String, val id: String, val bedtime: Instant, val acceptUntil: Instant)

/**
 * One proactive card (+ optional sentence). Built by the planner from the contract files; nothing
 * here is invented by the app (design D3) except fixed UI wording ([ProactiveText]).
 */
data class Delivery(
    val kind: ProactiveKind,
    /** Ledger keys covered by this delivery; recorded together, count once. */
    val keys: List<String>,
    val label: String,
    val title: String,
    val lines: List<String>,
    val speech: String?,
    /** May the sentence play inside the 120 s owner window during Jam Tenang? (briefing yes; reminders/wind-down no). */
    val speechInQuietWindow: Boolean,
    val isPrivate: Boolean,
    val dueAt: Instant,
    val expiresAt: Instant,
    val buttons: List<CardButton> = emptyList(),
    val winddown: WinddownMeta? = null,
)

/** Snapshot the gate decides on. [quietEndsAt] is when the current Jam Tenang ends (null = unknown). */
data class GateContext(
    val now: Instant,
    val zone: ZoneId,
    val quiet: Boolean,
    val quietEndsAt: Instant?,
    val lastInteraction: Instant?,
    val guest: Boolean,
    val overlayActive: Boolean,
)

sealed class GateResult {
    data class Send(val withSpeech: Boolean) : GateResult()
    data class Defer(val until: Instant, val reason: String) : GateResult()
    data class Drop(val reason: String) : GateResult()
}

/**
 * The single door for every proactive card or sentence (task 4.3, design D5, spec "Penjaga
 * pengiriman tunggal"). Pure. Order:
 *  0. preconditions: expired → drop `expired`; every key already sent → drop `already_sent`;
 *  1. Jam Tenang (v1 QuietGate rule: blocked unless the owner interacted in the last 120 s);
 *  2. Guest Mode for `private` content (deferred, never shown);
 *  3. frequency: ≤ 6 per local day (else next day or drop `daily_cap`), ≥ 10 min apart;
 *  4. never over an active Listening/Speaking/Thinking overlay (retry ≥ 15 s later).
 * There is deliberately NO owner-set exemption here: the timer is the only thing that may sound
 * during Jam Tenang and it has its own path (TimerDelivery); proactive deliveries never copy it.
 */
object DeliveryGate {
    /** Same window as QuietGate v1 (D8). */
    const val EXEMPT_MS = 120_000L
    const val DAILY_CAP = 6
    val MIN_GAP: Duration = Duration.ofMinutes(10)
    val OVERLAY_RETRY: Duration = Duration.ofSeconds(15)

    /** Retry for conditions with no known end (guest mode, unknown quiet end): next engine tick. */
    val RECHECK: Duration = Duration.ofSeconds(30)

    fun ownerPresent(ctx: GateContext): Boolean {
        val last = ctx.lastInteraction ?: return false
        val age = ctx.now.toEpochMilli() - last.toEpochMilli()
        return age in 0..EXEMPT_MS
    }

    fun check(d: Delivery, ctx: GateContext, ledger: Ledger): GateResult {
        val now = ctx.now
        if (!now.isBefore(d.expiresAt)) return GateResult.Drop("expired")
        if (d.keys.isEmpty() || d.keys.all { ledger.wasSent(it) }) return GateResult.Drop("already_sent")

        // (1) Jam Tenang
        val present = ownerPresent(ctx)
        if (ctx.quiet && !present) {
            val until = ctx.quietEndsAt?.takeIf { it.isAfter(now) } ?: now.plus(RECHECK)
            return defer(d, until, "quiet_hours")
        }

        // (2) Guest Mode: private content waits (spec: ditunda, bukan dibuang)
        if (ctx.guest && d.isPrivate) return defer(d, now.plus(RECHECK), "guest")

        // (3) frequency
        val today = now.atZone(ctx.zone).toLocalDate()
        if (ledger.sentOn(today, ctx.zone) >= DAILY_CAP) {
            val tomorrow = today.plusDays(1).atStartOfDay(ctx.zone).toInstant()
            return if (tomorrow.isBefore(d.expiresAt)) GateResult.Defer(tomorrow, "daily_cap") else GateResult.Drop("daily_cap")
        }
        val last = ledger.lastSentAt()
        if (last != null) {
            val free = last.plus(MIN_GAP)
            if (now.isBefore(free)) return defer(d, free, "min_gap")
        }

        // (4) never over Listening / Speaking / Thinking
        if (ctx.overlayActive) return defer(d, now.plus(OVERLAY_RETRY), "overlay_active")

        val speak = d.speech != null && (!ctx.quiet || d.speechInQuietWindow)
        return GateResult.Send(speak)
    }

    /**
     * Deferred, never dropped early: the item stays deliverable (e.g. in the 120 s owner window)
     * until it really expires; the expiry check above then drops it as `expired`.
     */
    private fun defer(d: Delivery, until: Instant, reason: String): GateResult =
        GateResult.Defer(if (until.isBefore(d.expiresAt)) until else d.expiresAt, reason)
}
