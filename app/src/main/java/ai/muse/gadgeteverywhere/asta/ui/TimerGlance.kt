package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.commands.TimerSchedule
import ai.muse.gadgeteverywhere.asta.commands.TimerStore
import ai.muse.gadgeteverywhere.asta.data.GlanceContent
import ai.muse.gadgeteverywhere.asta.data.Urgency

/**
 * Pure: the glance card while a timer runs (task 3.5, spec `timer` "kartu glance menampilkan timer
 * terdekat dengan sisa waktu MM:SS / H:MM:SS"). Main line = countdown, meta = label (+ how many
 * other timers run). Null when no timer runs, so the file/manual glance shows again.
 */
internal object TimerGlance {
    const val ICON = "timer"

    fun content(store: TimerStore, nowMs: Long): GlanceContent? {
        val running = store.timers.filter { it.endEpochMs > nowMs }
        val next = running.minByOrNull { it.endEpochMs } ?: return null
        val others = running.size - 1
        val meta = if (others > 0) "${next.label} · +$others timer" else next.label
        return GlanceContent(
            text = TimerSchedule.countdown(next.endEpochMs - nowMs),
            meta = meta,
            icon = ICON,
            urgency = Urgency.U0,
            progress = null,
            expiresAt = null,
        )
    }
}
