package ai.muse.gadgeteverywhere.asta.voice

import ai.muse.gadgeteverywhere.AppSettings
import ai.muse.gadgeteverywhere.DeviceBridge
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.TimeoutKind
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.session.SessionObserver
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import org.json.JSONObject
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * App-lifetime executor of the cloud voice loop (spec voice-loop, D17; tasks 5.2-5.5). One
 * recorder serves both the owner's tap turn and the `voice.record` command. All state lives on the
 * main thread; entry points from other threads hop there. Latency markers are taken at the call
 * (monotonic clock) and written as one CSV row per conversation — numbers only.
 *
 * K9: the microphone opens only after Home has drawn the recording indicator (LISTENING overlay,
 * red mic badge, duration counter, Selesai/Batal) — see [Host.afterNextFrame]; without a visible
 * Home there is no indicator, so there is no recording.
 */
object VoiceTurns : SessionObserver {

    /** Home while resumed: draws the indicator and tells us when it is on screen. */
    interface Host {
        /** Run [block] after the next frame has been drawn (indicator visible). */
        fun afterNextFrame(block: () -> Unit)
        /** Recording started/stopped: show/hide Selesai and the duration counter now. */
        fun recordingChanged()
    }

    @Volatile var host: Host? = null

    /** No `speech.say` within this time after `voice.audio` → honest error + "Ulang" (spec). */
    const val ANSWER_TIMEOUT_MS = 30_000L

    private enum class Kind { TAP, COMMAND }

    private class Active(val kind: Kind, val name: String, val maxSeconds: Int, private val done: (Result<JSONObject>) -> Unit) {
        /** Set once the turn has an outcome; later recorder callbacks for it are ignored. */
        var ended = false
            private set

        fun end(result: Result<JSONObject>) {
            if (ended) return
            ended = true
            done(result)
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    private val lock = Any()
    private var app: Context? = null
    private var recorder: VoiceRecorder? = null
    private var active: Active? = null
    private var log: LatencyLog? = null
    private var seq = 0

    // Conversation trace (guarded by [lock]; touched from TTS / bridge threads).
    private var trace: LatencyTrace? = null
    private var awaitingPath: String? = null

    private fun clock(): Long = SystemClock.elapsedRealtime()

    fun init(context: Context) {
        if (app != null) return
        app = context.applicationContext
        log = LatencyLog(File(File(context.filesDir, LatencyLog.DIR), LatencyLog.NAME))
        AstaSession.addObserver(this)
        AstaSession.timeoutHold = { kind -> hold(kind) }
        prune()
    }

    // ------------------------------------------------------------------ state for Home

    val isRecording: Boolean get() = active != null

    /** Elapsed recording time for the counter; 0 until audio capture actually started. */
    fun elapsedMs(): Long {
        val start = recorder?.startedAtMs ?: 0L
        return if (start > 0L) clock() - start else 0L
    }

    /** Machine timeouts the loop owns (see [AstaSession.timeoutHold]). */
    private fun hold(kind: TimeoutKind): Boolean = when (kind) {
        TimeoutKind.LISTENING -> active != null
        TimeoutKind.THINKING -> synchronized(lock) { trace?.let { it.mode == VoiceMode.CLOUD && it.has(Mark.T2) && !it.has(Mark.T4) } ?: false }
        else -> false
    }

    // ------------------------------------------------------------------ owner tap (cloud pipeline)

    /** Avatar / mic tap with the backup switch off. Main thread. */
    fun startTap() {
        val ctx = app ?: return
        if (active != null) return
        if (AstaSession.connected != true || DeviceBridge.current == null) { AstaSession.failVoice(VoiceError.NO_MUSE); return }
        if (!AppSettings.read(ctx).optBoolean("notify_muse", false)) { AstaSession.failVoice(VoiceError.EVENTS_OFF); return }
        val refusal = gate(ctx)
        if (refusal != null) { AstaSession.failVoice(VoiceError.from(refusal)); return }
        if (AstaSession.machine.state == AvatarState.ERROR) AstaSession.dismissError()
        if (!AstaSession.beginRecording()) return // speaking/thinking: a tap does nothing (v1)
        begin(Kind.TAP, VoiceRecordPolicy.DEFAULT_SECONDS) { }
    }

    /** "Selesai". Main thread. */
    fun finish() { recorder?.finish() }

    /** "Batal" (also: leaving LISTENING for anything but THINKING). Main thread. */
    fun cancel() {
        val a = active ?: return
        val r = recorder
        if (r != null && r.isActive) { r.cancel(); return } // → finished(Cancelled)
        // Mic not open yet (waiting for the indicator frame): end the turn without a file.
        active = null
        host?.recordingChanged()
        if (a.kind == Kind.TAP) clearTrace()
        AstaSession.endRecording(toThinking = false)
        a.end(Result.failure(IllegalStateException("recording cancelled")))
    }

    // ------------------------------------------------------------------ voice.record (worker thread)

    /**
     * `voice.record` (task 5.3): validates, records with the same executor and returns the
     * metadata; blocks the calling worker thread (never the main thread) until done.
     */
    fun record(params: JSONObject): JSONObject {
        val max = VoiceRecordPolicy.parseMaxSeconds(params) // invalid → IllegalArgumentException, mic untouched
        check(Looper.myLooper() !== Looper.getMainLooper()) { "voice.record must not run on the main thread" }
        val latch = CountDownLatch(1)
        var outcome: Result<JSONObject> = Result.failure(IllegalStateException("recording failed"))
        main.post {
            startCommand(max) { r -> outcome = r; latch.countDown() }
        }
        if (!latch.await(max * 1000L + 15_000L, TimeUnit.MILLISECONDS)) {
            main.post { active?.takeIf { it.kind == Kind.COMMAND }?.let { cancel() } }
            throw IllegalStateException("recording timed out")
        }
        return outcome.getOrThrow()
    }

    private fun startCommand(max: Int, done: (Result<JSONObject>) -> Unit) {
        val ctx = app ?: return done(Result.failure(IllegalStateException("voice loop not ready")))
        val refusal = gate(ctx)
            ?: if (AstaSession.machine.state == AvatarState.THINKING || AstaSession.machine.state == AvatarState.SPEAKING) RecordRefusal.BUSY else null
        if (refusal != null) return done(Result.failure(IllegalStateException(refusal.message)))
        if (AstaSession.machine.state == AvatarState.ERROR) AstaSession.dismissError()
        if (!AstaSession.beginRecording()) return done(Result.failure(IllegalStateException(RecordRefusal.BUSY.message)))
        begin(Kind.COMMAND, max, done)
    }

    // ------------------------------------------------------------------ shared executor

    private fun gate(ctx: Context): RecordRefusal? {
        val quietBlocked = try { AstaSession.quietGate.checkRecording(); false } catch (_: IllegalStateException) { true }
        return RecordGate.check(
            apiSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
            hasPermission = ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
            recording = active != null || AstaSession.machine.state == AvatarState.LISTENING,
            quietBlocked = quietBlocked,
            micBusy = VoiceRecorder.micBusy(ctx),
            indicatorVisible = host != null,
        )
    }

    /** Session is LISTENING (indicator drawn this frame); open the mic after that frame. */
    private fun begin(kind: Kind, maxSeconds: Int, onResult: (Result<JSONObject>) -> Unit) {
        val a = Active(kind, VoiceRecordPolicy.fileName(System.currentTimeMillis(), seq++), maxSeconds, onResult)
        active = a
        host?.recordingChanged()
        val h = host
        if (h == null) { abort(a, VoiceError.RECORDER, RecordRefusal.NO_INDICATOR.message); return }
        h.afterNextFrame { if (active === a) openMic(a) }
    }

    private fun openMic(a: Active) {
        val ctx = app ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) { abort(a, VoiceError.UNSUPPORTED, RecordRefusal.UNSUPPORTED.message); return }
        val r = recorder ?: VoiceRecorder(ctx, main).also { recorder = it }
        val dir = voiceDir(ctx)
        try {
            r.start(dir, a.name, a.maxSeconds, object : VoiceRecorder.Listener {
                override fun onStopped() {
                    if (a.kind == Kind.TAP) synchronized(lock) {
                        trace = LatencyTrace(VoiceMode.CLOUD) { clock() }.also { it.mark(Mark.T0) }
                        awaitingPath = null
                    }
                }
                override fun onLevel(amplitude: Int) = AstaSession.level(VoiceRecorder.stripRms(amplitude))
                override fun onOutcome(outcome: VoiceRecorder.Outcome) = finished(a, outcome)
            })
            host?.recordingChanged()
        } catch (e: IllegalStateException) {
            abort(a, VoiceError.RECORDER, e.message ?: "microphone could not be opened")
        }
    }

    private fun finished(a: Active, outcome: VoiceRecorder.Outcome) {
        if (a.ended) return
        // Only a tap turn is a conversation; a voice.record command never touches the trace.
        if (outcome is VoiceRecorder.Outcome.Done && a.kind == Kind.TAP) synchronized(lock) { trace?.mark(Mark.T1) }
        active = null
        host?.recordingChanged()
        prune()
        main.removeCallbacks(pruneLater)
        main.postDelayed(pruneLater, VoiceRecordPolicy.RETENTION_MS + 1_000L)
        when (outcome) {
            is VoiceRecorder.Outcome.Cancelled -> {
                if (a.kind == Kind.TAP) clearTrace()
                AstaSession.endRecording(toThinking = false)
                a.end(Result.failure(IllegalStateException("recording cancelled")))
            }
            is VoiceRecorder.Outcome.Failed -> abort(a, VoiceError.RECORDER, outcome.reason)
            is VoiceRecorder.Outcome.Empty -> abort(a, VoiceError.EMPTY, "recording is empty")
            is VoiceRecorder.Outcome.Done -> {
                val path = VoiceRecordPolicy.relativePath(a.name)
                if (a.kind == Kind.COMMAND) {
                    AstaSession.endRecording(toThinking = false)
                    a.end(Result.success(VoiceRecordPolicy.result(path, outcome.durationMs, outcome.sizeBytes)))
                    return
                }
                if (VoiceRecordPolicy.isEmpty(outcome.durationMs, outcome.sizeBytes, outcome.peakAmplitude)) {
                    outcome.file.delete()
                    abort(a, VoiceError.EMPTY, "recording is empty") // no voice.audio (spec: Rekaman kosong)
                    return
                }
                val bridge = DeviceBridge.current
                if (bridge == null || AstaSession.connected != true) {
                    outcome.file.delete()
                    abort(a, VoiceError.NO_MUSE, "no Muse connection")
                    return
                }
                // Locked contract: the event carries ONLY path + metadata; Muse fetches the file itself.
                bridge.emit("voice.audio", VoiceRecordPolicy.eventData(path, outcome.durationMs, outcome.sizeBytes), notify = true)
                synchronized(lock) {
                    trace?.mark(Mark.T2)
                    awaitingPath = path
                }
                AstaSession.endRecording(toThinking = true) // Thinking until the first speech.say
                main.removeCallbacks(noAnswer)
                main.postDelayed(noAnswer, ANSWER_TIMEOUT_MS)
                a.end(Result.success(VoiceRecordPolicy.result(path, outcome.durationMs, outcome.sizeBytes)))
            }
        }
    }

    /** Ends a recording turn with an honest failure (tap: error card; command: error result). */
    private fun abort(a: Active, error: VoiceError, message: String) {
        if (a.ended) return
        a.end(Result.failure(IllegalStateException(message)))
        if (active === a) {
            active = null
            if (recorder?.isActive == true) recorder?.cancel() // its Cancelled callback is ignored (ended)
            host?.recordingChanged()
        }
        if (a.kind == Kind.TAP) clearTrace()
        if (a.kind == Kind.TAP) AstaSession.failVoice(error) else AstaSession.endRecording(toThinking = false)
    }

    private val noAnswer = Runnable {
        val failed = synchronized(lock) {
            val t = trace ?: return@synchronized null
            if (!t.has(Mark.T2) || t.has(Mark.T4)) return@synchronized null
            trace = null
            awaitingPath = null
            t
        } ?: return@Runnable
        write(failed.row(System.currentTimeMillis(), success = false)) // sukses=0, no T4/T5
        // Cloud: honest error + "Ulang". Lokal keeps the v1 behaviour (THINKING times out to idle).
        if (failed.mode == VoiceMode.CLOUD) AstaSession.failVoice(VoiceError.NO_ANSWER)
    }

    // ------------------------------------------------------------------ latency markers (any thread)

    /** T3: the first `file.read` of the awaited recording (Python runtime hook; optional). */
    @JvmStatic
    fun noteFileRead(path: String?) {
        if (path == null) return
        synchronized(lock) {
            val want = awaitingPath ?: return
            val t = trace ?: return
            if (path.trimStart('/').endsWith(want) && t.has(Mark.T2) && !t.has(Mark.T4)) t.mark(Mark.T3)
        }
    }

    /** T4: `DeviceBridge` received `speech.say` (after the quiet-hours gate passed). */
    fun onSpeechSay() {
        val ok = synchronized(lock) { trace?.let { it.has(Mark.T2) && it.mark(Mark.T4) } ?: false }
        if (ok) main.post { main.removeCallbacks(noAnswer) }
    }

    /** T5: first TTS `onStart` of an answer → the conversation row (sukses=1). */
    fun onTtsStarted() {
        val row = synchronized(lock) {
            val t = trace ?: return
            if (!t.has(Mark.T4) || !t.mark(Mark.T5)) return
            trace = null
            awaitingPath = null
            t.row(System.currentTimeMillis(), success = true)
        }
        write(row)
    }

    // Lokal (backup switch, v1 definitions): T0 onEndOfSpeech, T1 onResults, T2 voice.text sent.

    /** The v1 recognizer turn started (backup switch on). */
    fun beginLocalTurn() {
        synchronized(lock) {
            trace = LatencyTrace(VoiceMode.LOCAL) { clock() }
            awaitingPath = null
        }
    }

    fun onLocalEndOfSpeech() {
        synchronized(lock) { trace?.takeIf { it.mode == VoiceMode.LOCAL }?.mark(Mark.T0) }
    }

    fun onLocalResult() {
        synchronized(lock) { trace?.takeIf { it.mode == VoiceMode.LOCAL }?.mark(Mark.T1) }
    }

    /** `voice.text` was emitted ([ok]) or not; not emitted = no conversation, no row. */
    fun onLocalTextSent(ok: Boolean) {
        var started = false
        synchronized(lock) {
            val t = trace?.takeIf { it.mode == VoiceMode.LOCAL }
            if (t != null) {
                if (ok) started = t.mark(Mark.T2) else trace = null
            }
        }
        if (started) main.post { main.removeCallbacks(noAnswer); main.postDelayed(noAnswer, ANSWER_TIMEOUT_MS) }
    }

    /** Recognition failed / cancelled: the turn is not a conversation (no row). */
    fun onLocalTurnEnded() {
        synchronized(lock) {
            val t = trace
            if (t != null && t.mode == VoiceMode.LOCAL && !t.has(Mark.T2)) trace = null
        }
    }

    private fun clearTrace() {
        synchronized(lock) {
            trace = null
            awaitingPath = null
        }
    }

    private fun write(row: String) {
        val l = log ?: return
        io.execute { l.write(row) }
    }

    // ------------------------------------------------------------------ session observer

    override fun onAvatarState(from: AvatarState, to: AvatarState) {
        // Leaving LISTENING for anything but THINKING (error, timeout, other cancel): stop the mic.
        if (from == AvatarState.LISTENING && to != AvatarState.THINKING && active != null) cancel()
        // The answer failed before TTS started (e.g. speech.error): record the failed conversation.
        if (to == AvatarState.ERROR || to == AvatarState.IDLE) {
            val row = synchronized(lock) {
                val t = trace ?: return@synchronized null
                if (!t.has(Mark.T4) || t.has(Mark.T5)) return@synchronized null
                trace = null
                awaitingPath = null
                t.row(System.currentTimeMillis(), success = false)
            }
            if (row != null) write(row)
        }
    }

    override fun onLevel(rms: Float) {}
    override fun onConnection(connected: Boolean) {}

    // ------------------------------------------------------------------ retention

    private val pruneLater = Runnable { prune() }

    private fun voiceDir(ctx: Context): File = File(File(ctx.filesDir, "workspace"), VoiceRecordPolicy.DIR)

    /** Deletes expired / surplus recordings (10 min, max 3); never other workspace files. */
    private fun prune() {
        val ctx = app ?: return
        val dir = voiceDir(ctx)
        io.execute {
            val files = dir.listFiles()?.filter { it.isFile }?.map { RecFile(it.name, it.lastModified()) } ?: return@execute
            for (f in VoiceRecordPolicy.toDelete(files, System.currentTimeMillis())) File(dir, f.name).delete()
        }
    }
}
