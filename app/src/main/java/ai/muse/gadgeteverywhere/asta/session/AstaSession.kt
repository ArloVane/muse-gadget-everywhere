package ai.muse.gadgeteverywhere.asta.session

import ai.muse.gadgeteverywhere.asta.avatar.AvatarEffect
import ai.muse.gadgeteverywhere.asta.avatar.AvatarEvent
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.AvatarStateMachine
import ai.muse.gadgeteverywhere.asta.avatar.TimeoutKind
import ai.muse.gadgeteverywhere.asta.data.QuietGate
import ai.muse.gadgeteverywhere.asta.data.QuietHoursFile
import ai.muse.gadgeteverywhere.asta.data.QuietHoursResolver
import ai.muse.gadgeteverywhere.asta.data.QuietWindows
import ai.muse.gadgeteverywhere.asta.data.WorkspaceFileSource
import ai.muse.gadgeteverywhere.asta.data.WorkspaceWatcher
import ai.muse.gadgeteverywhere.asta.settings.AppSettingsStore
import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import android.content.Context
import android.os.Handler
import android.os.Looper
import java.time.ZonedDateTime
import java.util.concurrent.CopyOnWriteArrayList

interface SessionObserver {
    fun onAvatarState(from: AvatarState, to: AvatarState)
    fun onLevel(rms: Float)
    fun onConnection(connected: Boolean)

    /** Caption sentence [index] of [AstaSession.captionSentences] became active (task 15). */
    fun onCaption(index: Int) {}

    /** v2 `mood`: the displayed pose changed without a real state change (machine.pose). */
    fun onPose(pose: AvatarState) {}

    /** v2: a custom command changed a workspace file (glance, notes, quick actions, timers). */
    fun onAstaDataChanged() {}
}

/** Why the avatar is in ERROR, so the overlay can say something true (spec overlays). */
enum class ErrorCause { MISHEARD, PERMISSION, NO_RECOGNIZER, SPEECH_OUTPUT, OFFLINE }

/**
 * Presents `screen.show` cards inside Home (design D14). Set only while HomeActivity is resumed;
 * called on the main thread. [showCard] returns false when it cannot show (caller falls back to
 * DisplayActivity); [clearCard] returns true when a card was closed.
 */
interface CardHost {
    fun showCard(request: org.json.JSONObject): Boolean
    fun clearCard(): Boolean

    /**
     * v2 local card (note saved, timer finished): same card view, but no `screen.*` state/events to
     * Muse; button taps go to [onAction]. Returns false when Home cannot show it.
     */
    fun showLocalCard(request: org.json.JSONObject, onAction: (String) -> Unit): Boolean = false
}

/** Runs timers for the state machine's Schedule/Cancel effects. Production: main-looper Handler. */
interface TimerPort {
    fun schedule(kind: TimeoutKind, delayMs: Long, action: () -> Unit)
    fun cancel(kind: TimeoutKind)
}

/** Moves work onto the main thread (inline when already there). Tests inject an inline version. */
fun interface MainPoster {
    fun runOnMain(block: () -> Unit)
}

private class NoopTimers : TimerPort {
    override fun schedule(kind: TimeoutKind, delayMs: Long, action: () -> Unit) {}
    override fun cancel(kind: TimeoutKind) {}
}

private class HandlerTimers : TimerPort {
    private val handler = Handler(Looper.getMainLooper())
    private val pending = HashMap<TimeoutKind, Runnable>()

    override fun schedule(kind: TimeoutKind, delayMs: Long, action: () -> Unit) {
        cancel(kind)
        val r = Runnable {
            pending.remove(kind)
            action()
        }
        pending[kind] = r
        handler.postDelayed(r, delayMs)
    }

    override fun cancel(kind: TimeoutKind) {
        pending.remove(kind)?.let { handler.removeCallbacks(it) }
    }
}

private class LooperPoster : MainPoster {
    private val handler = Handler(Looper.getMainLooper())
    override fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() === Looper.getMainLooper()) block() else handler.post(block)
    }
}

/**
 * App-lifetime owner of avatar state, UI state, mic session and timers. Activities only observe it,
 * so rotation / recreation never resets state or drops the mic (Review Focus 3).
 *
 * Thread model: all mutation happens on the main thread; [dispatch] and [onConnection] may be
 * called from any thread (TTS callbacks) and hop to main via [MainPoster].
 */
object AstaSession {
    // The machine's mood clock is [monoNowMs], same as [setMood].
    @Volatile var machine: AvatarStateMachine = AvatarStateMachine(clockMs = { monoNowMs() })
        private set

    @Volatile var ui: HomeUiState = HomeUiState()
    @Volatile var pixelShiftIndex: Int = 0

    /** SystemClock.elapsedRealtime() of the last pixel-shift step; 0 = none yet. Survives rotation. */
    @Volatile var pixelShiftAtMs: Long = 0L
    @Volatile var lastUserInteractionMs: Long = NEVER_INTERACTED

    /** Filled by WorkspaceWatcher (task 13). */
    @Volatile var quietWindows: QuietWindows? = null

    /** Receives final recognition text / failures (task 15 consumes); levels go to observers. */
    @Volatile var outcomeHandler: ((SpeechOutcome) -> Unit)? = null

    @Volatile var settings: AstaSettings? = null
        private set

    /** Sentences of the utterance being spoken; [HomeUiState.captionIndex] is the active one. */
    @Volatile var captionSentences: List<String> = emptyList()
        private set

    /** Reason of the current/last ERROR state. */
    @Volatile var errorCause: ErrorCause = ErrorCause.MISHEARD
        private set

    /** Monotonic ms ([monoNowMs]); JVM-test safe (no android.os.SystemClock). */
    fun monoNowMs(): Long = System.nanoTime() / 1_000_000L

    /** [monoNowMs] when the connection was lost; 0 while connected/unknown. */
    @Volatile var offlineSinceMs: Long = 0L
        private set

    /** Home's card presenter while it is resumed (design D14); null otherwise. */
    @Volatile var cardHost: CardHost? = null

    /** v2: called on every owner touch (main thread); the timer runner uses it to stop the alarm. */
    @Volatile var interactionHook: (() -> Unit)? = null

    /**
     * v2 proactive "wake" signal (task 4.9): every owner interaction (touch, avatar tap, mic tap all
     * pass through [noteUserInteraction]) pokes the ProactiveEngine so the morning briefing's
     * trigger (a) is evaluated at once. The engine reads [lastUserInteractionMs] (wall clock).
     */
    @Volatile var wakeHook: (() -> Unit)? = null

    /**
     * v2 voice loop (spec voice-loop): the honest reason of a voice-turn ERROR (no Muse connection,
     * empty recording, no answer in 30 s, ...). Non-null only while that ERROR is shown; it takes
     * precedence over [errorCause] in the error card, which then also offers "Ulang".
     */
    @Volatile var voiceError: ai.muse.gadgeteverywhere.asta.voice.VoiceError? = null
        private set

    /**
     * v2: returns true to hold a machine timeout while the voice loop owns the clock (recording up
     * to 30 s holds LISTENING; waiting for `speech.say` holds THINKING until the loop's own 30 s
     * no-answer timer). Null = never held (v1 behaviour).
     */
    @Volatile var timeoutHold: ((TimeoutKind) -> Boolean)? = null

    val quietGate: QuietGate = QuietGate(
        nowMs = { System.currentTimeMillis() },
        isQuiet = { isQuietNow() },
        lastUserInteractionMs = { lastUserInteractionMs },
    )

    private val observers = CopyOnWriteArrayList<SessionObserver>()
    private var timers: TimerPort = NoopTimers()
    private var poster: MainPoster = MainPoster { it() }
    private var speech: SpeechListener? = null
    private var lastConnected: Boolean? = null
    private var initialized = false

    /** Last known connection state; null until the first known state (read-only, main thread). */
    val connected: Boolean? get() = lastConnected

    private const val GATE_WATCH_MS = 5_000L
    private const val HOLD_RECHECK_MS = 1_000L
    private const val NEVER_INTERACTED = Long.MIN_VALUE / 2

    /** Production entry point: GadgetApplication.onCreate. Idempotent. */
    fun init(context: Context) {
        if (initialized) return
        settings = AstaSettings(AppSettingsStore(context))
        gateWatcher = WorkspaceWatcher(WorkspaceFileSource(context.applicationContext), "asta/quiet-hours.json", QuietHoursFile.MAX_BYTES) { QuietHoursFile.parse(it) }
        initCore(HandlerTimers(), LooperPoster())
        // v2 timers: restored from timers.json at every process start (task 3.4).
        ai.muse.gadgeteverywhere.asta.commands.AstaTimers.init(context.applicationContext)
        // v2 voice loop: recorder retention, latency log, timeout holds (tasks 5.2-5.5).
        ai.muse.gadgeteverywhere.asta.voice.VoiceTurns.init(context.applicationContext)
    }

    /** Injectable core (timers and main-thread hop); [init] uses the real ones. */
    internal fun initCore(timers: TimerPort, poster: MainPoster) {
        if (initialized) return
        initialized = true
        this.timers = timers
        this.poster = poster
        dispatch(AvatarEvent.AppStarted)
    }

    fun addObserver(o: SessionObserver) { if (!observers.contains(o)) observers.add(o) }
    fun removeObserver(o: SessionObserver) { observers.remove(o) }

    /** Thread-safe. */
    fun dispatch(e: AvatarEvent) {
        poster.runOnMain { process(e) }
    }

    /** Called by GadgetService with the bridge's connection state string. */
    fun onConnectionState(state: String) {
        when (state) {
            "connected" -> onConnection(true)
            // Upstream sends starting|unpaired|connecting|connected|reconnecting. Only a loss of
            // an established connection counts; "unpaired" as first state stays in BOOT.
            "unpaired", "reconnecting", "error", "stopped", "stopping" -> onConnection(false)
            else -> Unit // "starting", "connecting": not a loss
        }
    }

    fun onConnection(connected: Boolean) {
        poster.runOnMain {
            if (lastConnected == connected) return@runOnMain
            if (!connected && lastConnected == null) return@runOnMain // never connected: no loss
            lastConnected = connected
            offlineSinceMs = if (connected) 0L else monoNowMs()
            if (!connected) errorCause = ErrorCause.OFFLINE
            process(if (connected) AvatarEvent.ConnectionReady else AvatarEvent.ConnectionLost)
            for (o in observers) safely { o.onConnection(connected) }
        }
    }

    /** Owner touched the device: refreshes the quiet-hours exemption and the sleep timer. */
    fun noteUserInteraction() {
        lastUserInteractionMs = System.currentTimeMillis()
        interactionHook?.let { safely(it) }
        wakeHook?.let { safely(it) }
        dispatch(AvatarEvent.Interaction)
    }

    /**
     * v2 `mood`: override the idle pose for [ttlMs] ([pose] null = clear). Thread-safe. The machine
     * keeps real voice states and Sleep on top (spec custom-commands, matrix in AvatarStateMachine).
     */
    fun setMood(pose: AvatarState?, ttlMs: Long) {
        poster.runOnMain {
            process(AvatarEvent.MoodOverride(pose, if (pose == null) 0L else monoNowMs() + ttlMs))
        }
    }

    /** v2: a command rewrote a workspace file; Home re-reads it now instead of within 5 s. */
    fun notifyDataChanged() {
        poster.runOnMain { for (o in observers) safely { o.onAstaDataChanged() } }
    }

    /**
     * Installs the (app-lifetime) speech listener. Kept across Activity recreation: the engine
     * and its listening state belong to the session, not to a View.
     */
    fun attachSpeech(engine: SpeechEngine, hasPermission: () -> Boolean, hasRecognizer: () -> Boolean) {
        speech?.cancel()
        speech = SpeechListener(engine, hasPermission, hasRecognizer) { outcome -> onSpeechOutcome(outcome) }
    }

    fun startListening() {
        val s = speech ?: return
        poster.runOnMain {
            if (machine.state == AvatarState.SLEEP) process(AvatarEvent.Interaction) // wake first
            if (machine.state != AvatarState.LISTENING) process(AvatarEvent.MicStarted)
            // MicStarted is ignored outside IDLE/SLEEP: then the mic must not start either.
            if (machine.state == AvatarState.LISTENING) s.begin()
        }
    }

    fun cancelListening() {
        val s = speech ?: return
        poster.runOnMain {
            s.cancel()
            if (machine.state == AvatarState.LISTENING) process(AvatarEvent.Cancelled)
        }
    }

    /**
     * v2 recorder turn: enter LISTENING like [startListening] but without the v1 recognizer (the
     * voice loop drives the mic). Main thread. Returns true when LISTENING was entered.
     */
    fun beginRecording(): Boolean {
        if (machine.state == AvatarState.SLEEP) process(AvatarEvent.Interaction) // wake first
        if (machine.state == AvatarState.LISTENING) return false // v1 recognizer or another recording
        process(AvatarEvent.MicStarted)
        return machine.state == AvatarState.LISTENING
    }

    /** v2 recorder turn ended: to THINKING (audio sent to Muse) or back to IDLE. Main thread. */
    fun endRecording(toThinking: Boolean) {
        if (machine.state != AvatarState.LISTENING) return
        process(if (toThinking) AvatarEvent.SpeechResult else AvatarEvent.Cancelled)
    }

    /** v2 recorder: mic level for the listening strip (same path as v1 recognizer RMS). Thread-safe. */
    fun level(rms: Float) {
        poster.runOnMain { for (o in observers) safely { o.onLevel(rms) } }
    }

    /** v2 voice loop: show the honest error [e] (red card + "Ulang"). Thread-safe. */
    fun failVoice(e: ai.muse.gadgeteverywhere.asta.voice.VoiceError) {
        poster.runOnMain {
            voiceError = e
            process(AvatarEvent.RecognizerError)
        }
    }

    /** "Ulang" on the error card: leave ERROR now (same path as its hold timer). Main thread. */
    fun dismissError() {
        if (machine.state == AvatarState.ERROR) process(AvatarEvent.Timeout(TimeoutKind.ERROR))
    }

    private fun onSpeechOutcome(outcome: SpeechOutcome) {
        poster.runOnMain {
            if (outcome !is SpeechOutcome.Level && outcome !is SpeechOutcome.Text) voiceError = null
            when (outcome) {
                is SpeechOutcome.Level -> for (o in observers) safely { o.onLevel(outcome.rms) }
                is SpeechOutcome.Text -> process(AvatarEvent.SpeechResult)
                is SpeechOutcome.PermissionDenied -> {
                    errorCause = ErrorCause.PERMISSION
                    process(AvatarEvent.RecognizerError)
                }
                is SpeechOutcome.NoRecognizer -> {
                    errorCause = ErrorCause.NO_RECOGNIZER
                    process(AvatarEvent.RecognizerError)
                }
                is SpeechOutcome.Failure -> {
                    errorCause = ErrorCause.MISHEARD
                    process(AvatarEvent.RecognizerError)
                }
            }
            outcomeHandler?.let { safely { it(outcome) } }
        }
    }

    /** True once [attachSpeech] ran (the engine is app-lifetime; attach once). */
    val hasSpeech: Boolean get() = speech != null

    /**
     * New utterance (NativeMedia.speak, any thread): its sentences become the caption, index 0.
     * Rotation never calls this, so a caption is never restarted by a rebuild.
     */
    fun beginCaption(sentences: List<String>) {
        poster.runOnMain {
            captionSentences = sentences
            ui = ui.copy(captionIndex = 0)
            for (o in observers) safely { o.onCaption(0) }
        }
    }

    /** Sentence [index] became active (TTS finished the one before it). Only moves forward. */
    fun captionAt(index: Int) {
        poster.runOnMain {
            if (index !in captionSentences.indices || index <= ui.captionIndex) return@runOnMain
            ui = ui.copy(captionIndex = index)
            for (o in observers) safely { o.onCaption(index) }
        }
    }

    private fun process(e: AvatarEvent) {
        if (e is AvatarEvent.TtsError) { errorCause = ErrorCause.SPEECH_OUTPUT; voiceError = null }
        for (fx in machine.onEvent(e)) {
            when (fx) {
                is AvatarEffect.StateChanged -> {
                    if (fx.from == AvatarState.ERROR) voiceError = null
                    // Leaving LISTENING for anything but THINKING (timeout, error, cancel): stop the mic.
                    if (fx.from == AvatarState.LISTENING && fx.to != AvatarState.THINKING) safely { speech?.cancel() }
                    for (o in observers) safely { o.onAvatarState(fx.from, fx.to) }
                }
                is AvatarEffect.Schedule -> scheduleTimeout(fx.kind, fx.delayMs)
                is AvatarEffect.Cancel -> timers.cancel(fx.kind)
                is AvatarEffect.PoseChanged -> for (o in observers) safely { o.onPose(fx.to) }
            }
        }
    }

    /**
     * Machine timeout; while [timeoutHold] holds it, it is re-checked every [HOLD_RECHECK_MS]
     * instead of being dropped, so a held state can never get stuck once the hold ends.
     */
    private fun scheduleTimeout(kind: TimeoutKind, delayMs: Long) {
        timers.schedule(kind, delayMs) {
            if (timeoutHold?.let { hold -> hold(kind) } == true) scheduleTimeout(kind, HOLD_RECHECK_MS)
            else process(AvatarEvent.Timeout(kind))
        }
    }

    // The gate also runs while Home is not resumed (screen off, service only), when Home's own
    // watcher is not polling; refresh the dynamic windows here, at most once per 5 s.
    private var gateWatcher: WorkspaceWatcher<QuietWindows>? = null
    private var gateWatchAtMs = 0L

    @Synchronized
    private fun refreshQuietWindows() {
        val w = gateWatcher ?: return
        val now = monoNowMs()
        if (gateWatchAtMs != 0L && now - gateWatchAtMs < GATE_WATCH_MS) return
        gateWatchAtMs = now
        if (w.tick()) quietWindows = w.current
    }

    private fun isQuietNow(): Boolean {
        val s = settings ?: return false
        refreshQuietWindows()
        return QuietHoursResolver.resolve(ZonedDateTime.now(), s.quietManual, quietWindows, s.quietFollowDynamic).quiet
    }

    private inline fun safely(block: () -> Unit) {
        try { block() } catch (_: RuntimeException) {}
    }

    /** Test isolation: back to a fresh, uninitialized session. */
    internal fun resetForTest() {
        observers.clear()
        timers = NoopTimers()
        poster = MainPoster { it() }
        speech = null
        lastConnected = null
        initialized = false
        machine = AvatarStateMachine(clockMs = { monoNowMs() })
        ui = HomeUiState()
        pixelShiftIndex = 0
        pixelShiftAtMs = 0L
        lastUserInteractionMs = NEVER_INTERACTED
        quietWindows = null
        gateWatcher = null
        gateWatchAtMs = 0L
        outcomeHandler = null
        settings = null
        captionSentences = emptyList()
        errorCause = ErrorCause.MISHEARD
        offlineSinceMs = 0L
        cardHost = null
        interactionHook = null
        wakeHook = null
        voiceError = null
        timeoutHold = null
    }
}
