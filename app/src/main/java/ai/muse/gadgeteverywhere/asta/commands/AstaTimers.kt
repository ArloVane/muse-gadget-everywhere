package ai.muse.gadgeteverywhere.asta.commands

import ai.muse.gadgeteverywhere.DeviceBridge
import ai.muse.gadgeteverywhere.asta.data.AtomicJsonFile
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject

/**
 * App-lifetime timer runner (tasks 3.3–3.7, design D7). Owns the in-memory [TimerStore] mirrored to
 * `workspace/asta/timers.json`, one exact `Handler.postDelayed` for the nearest end (±1 s while the
 * process lives) plus a 30 s safety re-check (stands in for the ProactiveEngine tick of section 4),
 * and the finish: alarm tone + "Timer <label> selesai" + local card + `timer.done` event.
 *
 * Owner-set timers ignore quiet hours but never draw over the Listening overlay ([TimerDelivery]).
 * Started from [AstaSession.init] at every process start, so timers are restored after a kill
 * ([TimerSchedule.finishKind]: ≤ 10 min late rings once marked late, > 10 min only a card).
 * Main thread only (commands arrive on main via `DeviceBridge.onMain`).
 */
object AstaTimers {
    private const val SAFETY_TICK_MS = 30_000L
    private const val LISTEN_RECHECK_MS = 500L
    private const val BRIDGE_RETRY_MS = 2_000L
    private const val BRIDGE_RETRIES = 15
    private const val SPEAK_RETRY_MS = 1_000L
    private const val SPEAK_RETRIES = 10

    private var app: Context? = null
    private var file: AtomicJsonFile? = null
    private var alarm: TimerAlarm? = null
    private val handler by lazy { Handler(Looper.getMainLooper()) }

    /** Current timers (read from any thread for the glance; replaced, never mutated). */
    @Volatile var store: TimerStore = TimerStore.EMPTY
        private set

    private val waiting = ArrayList<Pair<TimerEntry, TimerFinish>>() // finishes held back by Listening
    private val pendingCards = ArrayList<JSONObject>() // finish cards waiting for Home
    private var idCounter = 0
    private var firing = false
    private var fileOutOfSync = false

    private val check = Runnable { fireDue() }
    private val listenRecheck = Runnable { releaseWaiting() }

    fun init(context: Context) {
        // (Re)installed every time: a session reset (tests) clears the hook, the runner stays.
        AstaSession.interactionHook = { stopAlarm() }
        if (app != null) return
        app = context
        alarm = TimerAlarm(context)
        file = AtomicJsonFile.forWorkspace(context, TimerStore.PATH, TimerStore.MAX_BYTES)
        adoptFile()
        fireDue() // recovery: anything already due is finished now (ring once / silent card)
    }

    /** `timer` command entry (main thread). */
    fun command(params: JSONObject): JSONObject {
        val f = file ?: error("timers_unavailable")
        val now = System.currentTimeMillis()
        val r = TimerCommand.run(params, store, now) { newId(now) }
        r.store?.let { next ->
            f.write(next.toJson()) // persist first: a crash after this cannot lose or repeat a timer
            store = next
            fileOutOfSync = false
            reschedule()
            postDataChanged()
        }
        return r.payload
    }

    /** Muse may also write `timers.json` with `file.write`; Home's 5 s poll calls this. */
    fun pollFile() {
        val f = file ?: return
        if (firing) return // re-entered through notifyDataChanged → Home.pollFiles
        if (fileOutOfSync) {
            // Last write failed: the file still holds timers that already rang. Never adopt it
            // (that would ring them again); retry writing memory instead.
            try {
                f.write(store.toJson())
                fileOutOfSync = false
            } catch (_: Exception) {}
            return
        }
        if (adoptFile()) {
            fireDue()
            postDataChanged()
        }
    }

    /** Observers re-read files; posted so it never re-enters the runner on the same stack. */
    private fun postDataChanged() {
        handler.post { AstaSession.notifyDataChanged() }
    }

    /** Home became visible: show finish cards that waited for it. */
    fun onHomeResumed() {
        handler.post { flushCards() }
    }

    fun stopAlarm() {
        alarm?.stop()
    }

    // ------------------------------------------------------------------ internals

    private fun newId(nowMs: Long): String = "t" + java.lang.Long.toString(nowMs % 1_000_000_000L, 36) + (idCounter++ % 100)

    /** Reads the file into [store] when it holds something valid and different. */
    private fun adoptFile(): Boolean {
        val f = file ?: return false
        val parsed = (f.read() as? AtomicJsonFile.Read.Ok)?.let { TimerStore.parse(it.json) } ?: return false
        if (parsed == store) return false
        store = parsed
        reschedule()
        return true
    }

    private fun reschedule() {
        handler.removeCallbacks(check)
        val delay = TimerSchedule.nextDelayMs(store, System.currentTimeMillis()) ?: return
        handler.postDelayed(check, minOf(delay, SAFETY_TICK_MS))
    }

    private fun fireDue() {
        if (firing) return
        firing = true
        try {
            val now = System.currentTimeMillis()
            val due = TimerSchedule.due(store, now)
            if (due.isNotEmpty()) {
                val next = store.without(due.map { it.id })
                try {
                    file?.write(next.toJson())
                    fileOutOfSync = false
                } catch (e: Exception) {
                    // Keep going: ringing matters more than the file. Memory is the truth; pollFile
                    // retries the write and never re-adopts the stale file (no double ring).
                    fileOutOfSync = true
                }
                store = next
                postDataChanged()
                for (t in due) deliver(t, TimerSchedule.finishKind(t, now))
            }
            reschedule()
        } finally {
            firing = false
        }
    }

    private fun deliver(t: TimerEntry, kind: TimerFinish) {
        if (kind == TimerFinish.SILENT) {
            emitDone(t, kind)
            queueCard(card(t, kind))
            return
        }
        when (TimerDelivery.decide(AstaSession.machine.state, quietHours = true)) {
            TimerDelivery.Decision.WAIT_FOR_LISTENING -> {
                waiting += t to kind
                handler.removeCallbacks(listenRecheck)
                handler.postDelayed(listenRecheck, LISTEN_RECHECK_MS)
            }
            TimerDelivery.Decision.DELIVER -> ring(t, kind)
        }
    }

    private fun releaseWaiting() {
        if (waiting.isEmpty()) return
        if (TimerDelivery.decide(AstaSession.machine.state, quietHours = true) == TimerDelivery.Decision.WAIT_FOR_LISTENING) {
            handler.postDelayed(listenRecheck, LISTEN_RECHECK_MS)
            return
        }
        val list = ArrayList(waiting)
        waiting.clear()
        for ((t, kind) in list) ring(t, kind)
    }

    private fun ring(t: TimerEntry, kind: TimerFinish) {
        alarm?.start()
        withBridge(BRIDGE_RETRIES) { bridge ->
            bridge.emit("timer.done", doneData(t, kind), notify = true)
            speakDone(bridge, TimerSchedule.doneSentence(t.label), SPEAK_RETRIES)
        }
        queueCard(card(t, kind))
    }

    /**
     * Direct NativeMedia call: owner-set timers are exempt from QuietGate (spec quiet-hours).
     * After a process restart TTS may still be initializing: retry every second for a while.
     */
    private fun speakDone(bridge: DeviceBridge, sentence: String, attempts: Int) {
        val ready = try { bridge.media.speechStatus().optBoolean("ready") } catch (_: Exception) { false }
        if (ready) {
            try { bridge.media.speak(JSONObject().put("text", sentence)) } catch (_: Exception) {}
            return
        }
        if (attempts > 0) handler.postDelayed({ speakDone(bridge, sentence, attempts - 1) }, SPEAK_RETRY_MS)
    }

    private fun emitDone(t: TimerEntry, kind: TimerFinish) =
        withBridge(BRIDGE_RETRIES) { it.emit("timer.done", doneData(t, kind), notify = true) }

    private fun doneData(t: TimerEntry, kind: TimerFinish): JSONObject =
        JSONObject().put("id", t.id).put("label", t.label).put("late", kind != TimerFinish.ON_TIME)
            .apply { if (kind == TimerFinish.SILENT) put("silent", true) }

    /** After a process restart the service (bridge) may come up a few seconds later. */
    private fun withBridge(attempts: Int, block: (DeviceBridge) -> Unit) {
        val b = DeviceBridge.current
        if (b != null) {
            try { block(b) } catch (_: RuntimeException) {}
            return
        }
        if (attempts > 0) handler.postDelayed({ withBridge(attempts - 1, block) }, BRIDGE_RETRY_MS)
    }

    private fun card(t: TimerEntry, kind: TimerFinish): JSONObject {
        val req = JSONObject().put("job_id", "local-timer-" + t.id).put("mode", "card")
            .put("title", TimerSchedule.doneSentence(t.label))
        when (kind) {
            TimerFinish.ON_TIME -> req.put("text", TimerText.TOUCH_TO_STOP)
            TimerFinish.LATE -> req.put("text", TimerText.LATE)
            TimerFinish.SILENT -> req.put("text", TimerText.MISSED).put("ttl_s", 60)
        }
        if (kind != TimerFinish.SILENT) {
            req.put("buttons", JSONArray().put(JSONObject().put("id", "stop").put("label", TimerText.STOP)))
            req.put("ttl_s", TimerAlarm.MAX_RING_MS / 1000 * 2)
        }
        return req
    }

    private fun queueCard(req: JSONObject) {
        pendingCards += req
        flushCards()
    }

    private fun flushCards() {
        val host = AstaSession.cardHost ?: return
        val iter = pendingCards.iterator()
        while (iter.hasNext()) {
            val req = iter.next()
            if (host.showLocalCard(req) { stopAlarm() }) iter.remove() else return
        }
    }

    /** Pending finish cards (tests / diagnostics). */
    internal val pendingCardCount: Int get() = pendingCards.size
}

/** User-facing timer strings (Bahasa Indonesia, no "Muse"). */
object TimerText {
    const val TOUCH_TO_STOP = "Sentuh layar untuk mematikan bunyi"
    const val LATE = "Terlambat — selesai saat aplikasi tidak aktif"
    const val MISSED = "Sudah selesai lebih dari 10 menit lalu"
    const val STOP = "Matikan"
}
