package ai.muse.gadgeteverywhere.asta.proactive

import ai.muse.gadgeteverywhere.DeviceBridge
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.data.QuietHoursFile
import ai.muse.gadgeteverywhere.asta.data.QuietWindows
import ai.muse.gadgeteverywhere.asta.data.WorkspaceFileSource
import ai.muse.gadgeteverywhere.asta.data.WorkspaceWatcher
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.settings.AppSettingsStore
import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import java.time.Instant
import java.time.ZonedDateTime
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import org.json.JSONObject

/**
 * Service-lifetime proactive engine (task 4.6, design D4). One single-thread scheduler ticks every
 * 30 s while [ai.muse.gadgeteverywhere.GadgetService] lives — not only while Home is visible — and:
 *  1. polls the three contract files + quiet-hours.json with its own [WorkspaceWatcher]s (v1
 *     pattern: last valid content kept, size limit, re-read on change → applied within ≤ 30 s);
 *  2. asks the pure [ProactivePlanner] (which runs every candidate through [DeliveryGate]);
 *  3. persists drops/skips to the [LedgerStore] and hands at most one Send to [DeliveryExecutor]
 *     on the main thread; the ledger records it only after the executor really presented it.
 * All state below is touched on the engine thread only, except the @Volatile flags.
 * [verifikasi di device] the tick survives Doze/battery optimisation (task 4.14, AlarmManager fallback).
 */
object ProactiveEngine {
    private const val TAG = "AstaProactive"
    const val TICK_MS = 30_000L

    /** Read by Home: wind-down window running or "Ya, tidur" accepted → night mode early. */
    @Volatile var earlyNight: Boolean = false
        private set

    @Volatile private var exec: ScheduledExecutorService? = null
    private var app: Context? = null
    private var store: LedgerStore? = null
    private var executor: DeliveryExecutor? = null
    private var briefingW: WorkspaceWatcher<Briefing>? = null
    private var winddownW: WorkspaceWatcher<Winddown>? = null
    private var remindersW: WorkspaceWatcher<Reminders>? = null
    private var quietW: WorkspaceWatcher<QuietWindows>? = null
    @Volatile private var inFlight = false
    private val main by lazy { Handler(Looper.getMainLooper()) }

    /** GadgetService.onCreate. Idempotent. */
    @Synchronized
    fun start(context: Context) {
        if (exec != null) return
        val ctx = context.applicationContext
        app = ctx
        val src = WorkspaceFileSource(ctx)
        briefingW = WorkspaceWatcher(src, ProactiveFiles.BRIEFING, ProactiveFiles.MAX_BYTES) { BriefingFile.parse(it) }
        winddownW = WorkspaceWatcher(src, ProactiveFiles.WINDDOWN, ProactiveFiles.MAX_BYTES) { WinddownFile.parse(it) }
        remindersW = WorkspaceWatcher(src, ProactiveFiles.REMINDERS, ProactiveFiles.MAX_BYTES) { RemindersFile.parse(it) }
        quietW = WorkspaceWatcher(src, "asta/quiet-hours.json", QuietHoursFile.MAX_BYTES) { QuietHoursFile.parse(it) }
        executor = DeliveryExecutor(ctx) { meta, id -> onButton(meta, id) }
        val e = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "asta-proactive").apply { isDaemon = true } }
        exec = e
        e.execute {
            store = LedgerStore(ctx.filesDir).also { it.load(Instant.now()) }
        }
        e.scheduleWithFixedDelay({ safeTick() }, 2_000L, TICK_MS, TimeUnit.MILLISECONDS)
        // An owner touch can be the briefing "wake" (a): evaluate at once instead of ≤ 30 s later.
        AstaSession.wakeHook = { poke() }
    }

    /** GadgetService.onDestroy. */
    @Synchronized
    fun stop() {
        AstaSession.wakeHook = null
        exec?.shutdownNow()
        exec = null
        inFlight = false
        setEarlyNight(false)
    }

    /** Evaluate now (owner touch, Guest Mode switched, card button). Thread-safe. */
    fun poke() {
        try { exec?.execute { safeTick() } } catch (_: java.util.concurrent.RejectedExecutionException) {}
    }

    private fun safeTick() {
        try {
            tick()
        } catch (e: Exception) {
            // Never let one bad tick kill the scheduler (a thrown task cancels fixed-delay repeats).
            Log.w(TAG, "tick failed: ${e.javaClass.simpleName}")
        }
    }

    private fun tick() {
        val ctx = app ?: return
        val ledgerStore = store ?: return
        briefingW?.tick(); winddownW?.tick(); remindersW?.tick()
        if (quietW?.tick() == true) AstaSession.quietWindows = quietW?.current
        val settings = AstaSession.settings ?: AstaSettings(AppSettingsStore(ctx))
        val now = ZonedDateTime.now()
        val inputs = ProactiveInputs(
            briefing = briefingW?.current,
            winddown = winddownW?.current,
            reminders = remindersW?.current,
            quietWindows = quietW?.current ?: AstaSession.quietWindows,
            manual = settings.quietManual,
            followDynamic = settings.quietFollowDynamic,
            switches = ProactiveSwitches(settings.proactiveBriefing, settings.proactiveWinddown, settings.proactiveReminders),
        )
        val owner = OwnerContext(
            guest = settings.guest,
            lastInteraction = AstaSession.lastUserInteractionMs.takeIf { it > 0L }?.let(Instant::ofEpochMilli),
            overlayActive = inFlight || voiceOverlayActive(),
        )
        val plan = ProactivePlanner.plan(now, inputs, ledgerStore.ledger, owner)
        ledgerStore.append(plan.records, now.toInstant())
        for (r in plan.records) Log.i(TAG, "${r.outcome.key} ${r.reason ?: ""} ${r.keys.size} key(s)")
        setEarlyNight(plan.earlyNight)

        val send = plan.toSend ?: return
        val withSpeech = (send.result as GateResult.Send).withSpeech
        val ex = executor ?: return
        inFlight = true
        main.post {
            val shown = try { ex.deliver(send.delivery, withSpeech) } catch (e: RuntimeException) { false }
            try {
                exec?.execute { afterDelivery(send.delivery, shown) } ?: run { inFlight = false }
            } catch (_: java.util.concurrent.RejectedExecutionException) {
                inFlight = false
            }
        }
    }

    private fun afterDelivery(d: Delivery, shown: Boolean) {
        inFlight = false
        if (!shown) return // nothing presented (Home hidden & no overlay right, guest switched on…): retry next tick
        store?.append(listOf(LedgerRecord(d.keys, System.currentTimeMillis(), LedgerOutcome.SENT)), Instant.now())
        Log.i(TAG, "sent ${d.kind.key} (${d.keys.size} key(s))")
    }

    /** Wind-down card buttons (main thread → engine thread). */
    private fun onButton(meta: WinddownMeta, id: String) {
        try {
            exec?.execute {
                val nowMs = System.currentTimeMillis()
                val rec = when (id) {
                    ProactiveText.ID_SLEEP -> LedgerRecord(listOf(meta.baseKey), nowMs, LedgerOutcome.ACCEPTED, untilMs = meta.acceptUntil.toEpochMilli())
                    ProactiveText.ID_SNOOZE -> LedgerRecord(listOf(meta.baseKey), nowMs, LedgerOutcome.SNOOZED)
                    ProactiveText.ID_DISMISS -> LedgerRecord(listOf(meta.baseKey), nowMs, LedgerOutcome.DISMISSED)
                    else -> null
                } ?: return@execute
                store?.append(listOf(rec), Instant.now())
                if (id == ProactiveText.ID_SLEEP) {
                    DeviceBridge.current?.emit(
                        "winddown.accepted",
                        JSONObject().put("id", meta.id).put("bedtime", meta.bedtime.toString()),
                        notify = true,
                    )
                }
                safeTick()
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {}
    }

    private fun voiceOverlayActive(): Boolean = when (AstaSession.machine.state) {
        AvatarState.LISTENING, AvatarState.SPEAKING, AvatarState.THINKING -> true
        else -> false
    }

    private fun setEarlyNight(v: Boolean) {
        if (earlyNight == v) return
        earlyNight = v
        AstaSession.notifyDataChanged() // Home re-evaluates day/night now
    }
}
