package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.ControlActivity
import ai.muse.gadgeteverywhere.DeviceBridge
import ai.muse.gadgeteverywhere.LocalClient
import ai.muse.gadgeteverywhere.R
import ai.muse.gadgeteverywhere.asta.avatar.AvatarAssets
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.AvatarView
import ai.muse.gadgeteverywhere.asta.commands.AstaCommands
import ai.muse.gadgeteverywhere.asta.commands.AstaTimers
import ai.muse.gadgeteverywhere.asta.commands.Note
import ai.muse.gadgeteverywhere.asta.commands.NoteCommand
import ai.muse.gadgeteverywhere.asta.commands.NoteStore
import ai.muse.gadgeteverywhere.asta.commands.QuickAction
import ai.muse.gadgeteverywhere.asta.commands.QuickActionsFile
import ai.muse.gadgeteverywhere.asta.data.GlanceContent
import ai.muse.gadgeteverywhere.asta.data.GlanceFile
import ai.muse.gadgeteverywhere.asta.data.GlanceSelector
import ai.muse.gadgeteverywhere.asta.data.QuietHoursFile
import ai.muse.gadgeteverywhere.asta.data.QuietHoursResolver
import ai.muse.gadgeteverywhere.asta.data.WorkspaceFileSource
import ai.muse.gadgeteverywhere.asta.data.WorkspaceWatcher
import ai.muse.gadgeteverywhere.asta.layout.AstaLayout
import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.layout.GestureRouter
import ai.muse.gadgeteverywhere.asta.layout.Insets
import ai.muse.gadgeteverywhere.asta.layout.Layout
import ai.muse.gadgeteverywhere.asta.layout.LayoutSpec
import ai.muse.gadgeteverywhere.asta.layout.PixelShift
import ai.muse.gadgeteverywhere.asta.night.DayNight
import ai.muse.gadgeteverywhere.asta.night.NightController
import ai.muse.gadgeteverywhere.asta.night.NightPolicy
import ai.muse.gadgeteverywhere.asta.proactive.ProactiveCard
import ai.muse.gadgeteverywhere.asta.proactive.ProactiveEngine
import ai.muse.gadgeteverywhere.asta.settings.NightSetting
import ai.muse.gadgeteverywhere.asta.session.AndroidSpeechEngine
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.session.CardHost
import ai.muse.gadgeteverywhere.asta.session.ErrorCause
import ai.muse.gadgeteverywhere.asta.session.OverlayKind
import ai.muse.gadgeteverywhere.asta.session.SessionObserver
import ai.muse.gadgeteverywhere.asta.session.SpeechOutcome
import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.ui.settings.SettingsScreen
import ai.muse.gadgeteverywhere.asta.voice.VoiceError
import ai.muse.gadgeteverywhere.asta.voice.VoicePipeline
import ai.muse.gadgeteverywhere.asta.voice.VoiceTurns
import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import org.json.JSONObject
import java.time.Instant
import java.time.ZonedDateTime
import kotlin.math.abs

/**
 * Owner of the Home view tree (design D12): builds / rebuilds it from window insets and screen
 * size, runs the minute tick, pixel shift and edge-hint timers, listens to [AstaSession] and
 * drives [NightController]. All state that must survive rotation lives in [AstaSession]
 * (avatar state, pixel-shift index/time, [AstaSession.ui], caption) or in this object, which the
 * Activity keeps across rotations (manifest configChanges); views are disposable.
 *
 * Also hosts: screens B-F / Frame ([ScreenHost], task 14), overlays and the Home card (task 15),
 * Settings callbacks (task 16), orientation + rotation polish (task 17).
 *
 * Lifecycle contract with [HomeActivity]: [start] in onStart, [stop] in onStop, [release] in
 * onDestroy. Observers and handlers exist only between start/stop. Main thread only.
 */
class HomeController(
    private val activity: HomeActivity,
    private val settings: AstaSettings,
    private val session: AstaSession,
) {
    /** Activity content view; its children are replaced on every (re)build. */
    val rootView: FrameLayout = FrameLayout(activity).apply {
        setBackgroundColor(AstaTheme.colors.bgBase)
    }

    private val handler = Handler(Looper.getMainLooper())
    private val density = activity.resources.displayMetrics.density
    private val night = NightController(activity.window, settings)
    internal val orientation = OrientationController(activity, settings)

    // One AvatarView per Activity: re-parented on rebuild so its cache and pose survive rotation.
    private val avatarLoader = AvatarAssets.loader(activity)
    internal val avatarCache = AvatarAssets.newCache(avatarLoader)
    private val avatar = AvatarView(activity, avatarCache, avatarLoader)

    internal var views: HomeViews? = null
        private set

    private var started = false
    private var resumed = false
    private var timeReceiverRegistered = false
    private var avatarInNight: Boolean? = null
    private var overlayAlpha = 0f
    private var lastGlance: GlanceContent? = null
    private var glanceSuppressed = false
    private var name: String = settings.name
    private var gestureInsets = ZERO

    // Contract files (glance.json, quiet-hours.json), polled every 5 s while the screen is on.
    private val fileSource = WorkspaceFileSource(activity)
    private val glanceWatcher = WorkspaceWatcher(fileSource, "asta/glance.json", GlanceFile.MAX_BYTES) { GlanceFile.parse(it) }
    private val quietWatcher = WorkspaceWatcher(fileSource, "asta/quiet-hours.json", QuietHoursFile.MAX_BYTES) { QuietHoursFile.parse(it) }
    private val quickActionsWatcher = WorkspaceWatcher(fileSource, QuickActionsFile.PATH, QuickActionsFile.MAX_BYTES) { QuickActionsFile.parse(it) }

    /** Screen E shows the notes list (survives rotation; reset when E is left). */
    private var toolsNotesOpen = false

    /** True once a view tree exists. */
    val isBuilt: Boolean get() = views != null

    val currentLayout: AstaLayout
        get() = views?.layout ?: run {
            val dm = activity.resources.displayMetrics
            LayoutSpec.compute(dm.widthPixels / dm.density, dm.heightPixels / dm.density, ZERO, ZERO)
        }

    // ------------------------------------------------------------------ screens (task 14)

    private val hostListener = object : ScreenHost.Listener {
        override fun onHomeCovered(covered: Boolean) {
            val v = views ?: return
            v.contentRoot.visibility = if (covered) View.INVISIBLE else View.VISIBLE
            if (started) {
                // Nothing animates behind an opaque screen (heat budget, brief 2.8).
                if (covered) avatar.onStopped() else avatar.onStarted()
            }
            renderOverlay(animate = false)
        }

        override fun onScreenChanged(screen: AstaScreen) {
            val keepSection = screen == AstaScreen.SETTINGS || screen == AstaScreen.FRAME
            session.ui = session.ui.copy(
                screen = screen,
                settingsSection = if (keepSection) session.ui.settingsSection else null,
                editBuffer = if (keepSection) session.ui.editBuffer else emptyMap(),
            )
            if (screen != AstaScreen.TOOLS) toolsNotesOpen = false
            if (screen == AstaScreen.HOME) {
                handler.removeCallbacks(autoReturnTick)
                views?.hints?.show()
                handler.removeCallbacks(hideHints)
                handler.postDelayed(hideHints, HINT_IDLE_MS)
            } else {
                scheduleAutoReturn()
            }
            renderOverlay(animate = false)
        }
    }

    internal val screens: ScreenHost = ScreenHost({ screen: AstaScreen -> buildPage(screen) }, hostListener)

    private val settingsCallbacks = object : SettingsScreen.Callbacks {
        override fun onBack() = navigate(AstaScreen.HOME)
        override fun openControlPanel() = activity.startActivity(Intent(activity, ControlActivity::class.java))
        override fun openFrame() = navigate(AstaScreen.FRAME)
        override fun onChanged() = refresh()
        override fun previewBrightness(day: Boolean, value: Float) = night.preview(day, value)
        override fun applyOrientation() = orientation.apply()
    }

    private fun buildPage(screen: AstaScreen): ScreenPage? {
        val v = views ?: return null
        return when (screen) {
            AstaScreen.INBOX, AstaScreen.TODAY, AstaScreen.HOME_MEDIA ->
                EmptyStateScreen.build(activity, screen, v.layout) { navigate(AstaScreen.HOME) }
            AstaScreen.TOOLS -> ToolsScreen(activity, v.layout, toolsData, toolsCallbacks, toolsNotesOpen)
            AstaScreen.SETTINGS -> SettingsScreen(activity, settings, session, v.layout, settingsCallbacks)
            AstaScreen.FRAME -> FrameScreen(activity, v.layout, { settings.clock24 }) { navigate(AstaScreen.SETTINGS) }
            AstaScreen.HOME -> null
        }
    }

    // ------------------------------------------------------------------ screen E (tasks 3.13–3.15)

    private val toolsData = object : ToolsScreen.Data {
        override fun quickActions(): List<QuickAction> = quickActionsWatcher.current ?: emptyList()
        override fun notes(): List<Note>? = NoteStore.read(AstaCommands.notesFile(activity))?.newestFirst()
    }

    private val toolsCallbacks = object : ToolsScreen.Callbacks {
        override fun onBack() = navigate(AstaScreen.HOME)

        /** `quick_action.tapped {id}` with notify:true (spec); false = no runtime to hand it to. */
        override fun onQuickAction(id: String): Boolean {
            val bridge = DeviceBridge.current ?: return false
            bridge.emit("quick_action.tapped", JSONObject().put("id", id), notify = true)
            return true
        }

        override fun onDeleteNote(id: String) {
            NoteCommand.deleteFromUi(AstaCommands.notesFile(activity), id)
        }

        override fun onNotesOpen(open: Boolean) {
            toolsNotesOpen = open
        }
    }

    private fun refreshTools() {
        (screens.currentPage as? ToolsScreen)?.refresh()
    }

    // ------------------------------------------------------------------ session / time listeners

    private val observer = object : SessionObserver {
        override fun onAvatarState(from: AvatarState, to: AvatarState) {
            updateIndicators()
            renderOverlay(animate = true)
            if (avatarInNight == true) return // night keeps the sleeping pose
            avatar.setSpeaking(to == AvatarState.SPEAKING)
            // machine.pose == to unless a v2 mood re-applies on return to IDLE.
            avatar.showState(session.machine.pose, true)
        }

        override fun onPose(pose: AvatarState) {
            if (avatarInNight == true) return // Night Mode / Quiet Hours keep the sleeping pose
            avatar.showState(pose, true)
        }

        override fun onAstaDataChanged() {
            pollFiles()
            scheduleTimerTick()
            // v2: the proactive engine changed earlyNight (wind-down) — re-decide day/night now.
            if (views != null) refreshTime(ZonedDateTime.now())
        }

        override fun onLevel(rms: Float) {
            views?.strip?.onRms(rms)
        }

        override fun onConnection(connected: Boolean) {
            if (!connected) {
                handler.removeCallbacks(offlineTick)
                handler.postDelayed(offlineTick, OFFLINE_BANNER_MS + 50L)
            }
            updateIndicators()
            renderOverlay(animate = false)
        }

        override fun onCaption(index: Int) = renderOverlay(animate = false)
    }

    private val timeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (views == null || !started) return
            refreshTime(ZonedDateTime.now())
            scheduleMinuteTick()
        }
    }

    private val minuteTick = object : Runnable {
        override fun run() {
            refreshTime(ZonedDateTime.now())
            scheduleMinuteTick()
        }
    }

    private val shiftTick = object : Runnable {
        override fun run() {
            advancePixelShift()
            schedulePixelShift()
        }
    }

    private val watchTick = object : Runnable {
        override fun run() {
            pollFiles()
            handler.postDelayed(this, WATCH_INTERVAL_MS)
        }
    }

    private val autoReturnTick = object : Runnable {
        override fun run() {
            if (!started) return
            screens.tickAutoReturn(SystemClock.elapsedRealtime())
            if (screens.current != AstaScreen.HOME) handler.postDelayed(this, AUTO_RETURN_TICK_MS)
        }
    }

    private val offlineTick = Runnable {
        updateIndicators()
        renderOverlay(animate = false)
    }

    private val hideHints = Runnable { views?.hints?.hide() }

    // v2 timers: 1 s countdown in the glance, only while a timer runs and Home is started (D7).
    private val timerTick = object : Runnable {
        override fun run() {
            if (!started) return
            renderGlance(Instant.now())
            scheduleTimerTick()
        }
    }

    private fun scheduleTimerTick() {
        handler.removeCallbacks(timerTick)
        if (!started || views == null) return
        val now = System.currentTimeMillis()
        if (AstaTimers.store.nearest(now) == null) {
            renderGlance(Instant.ofEpochMilli(now)) // last timer gone: back to file/manual glance
            return
        }
        handler.postDelayed(timerTick, 1_000L - now % 1_000L + TICK_SLACK_MS)
    }

    // ------------------------------------------------------------------ card host (design D14)

    private var activeCard: JSONObject? = null
    private val cardClose = Runnable { closeCard() }

    /** Button handler of a v2 local card (timer finished, note saved); null for Muse cards. */
    private var localCardAction: ((String) -> Unit)? = null

    /** Registered in [AstaSession.cardHost] by HomeActivity while resumed. */
    val cardHost: CardHost = object : CardHost {
        override fun showCard(request: JSONObject): Boolean {
            if (views == null || !resumed || !CardRules.fitsHome(request)) return false
            activeCard = request
            localCardAction = null // a Muse card replacing a local one reports its own buttons
            handler.removeCallbacks(cardClose)
            CardRules.closeAfterMs(request)?.let { handler.postDelayed(cardClose, it) }
            if (screens.current != AstaScreen.HOME) navigate(AstaScreen.HOME)
            if (ProactiveEngine.earlyNight) refreshTime(ZonedDateTime.now()) // early night yields to the card
            renderOverlay(animate = true)
            val job = request.optString("job_id")
            DeviceBridge.current?.let { b ->
                b.screen = JSONObject().put("state", "rendered").put("mode", "card").put("job_id", job)
                    .put("title", request.optString("title", activity.getString(R.string.app_name)))
                    .put("text", request.optString("text")).put("image_state", "none")
                b.emit("screen.shown", JSONObject().put("job_id", job))
            }
            return true
        }

        override fun clearCard(): Boolean {
            if (activeCard == null) return false
            closeCard()
            return true
        }

        override fun showLocalCard(request: JSONObject, onAction: (String) -> Unit): Boolean {
            if (views == null || !resumed || !CardRules.fitsHome(request)) return false
            closeCard() // a replaced Muse card is reported hidden first
            activeCard = request
            localCardAction = onAction
            CardRules.closeAfterMs(request)?.let { handler.postDelayed(cardClose, it) }
            if (screens.current != AstaScreen.HOME) navigate(AstaScreen.HOME)
            if (ProactiveEngine.earlyNight) refreshTime(ZonedDateTime.now()) // back to day to show it
            renderOverlay(animate = true)
            return true
        }
    }

    private fun closeCard() {
        val req = activeCard ?: return
        activeCard = null
        localCardAction = null
        handler.removeCallbacks(cardClose)
        DeviceBridge.current?.let { b ->
            if (b.screen.optString("job_id") == req.optString("job_id")) {
                b.screen = JSONObject().put("state", "hidden").put("job_id", req.optString("job_id"))
            }
        }
        if (ProactiveEngine.earlyNight && started && views != null) refreshTime(ZonedDateTime.now()) // early night resumes
        renderOverlay(animate = true)
    }

    private fun onCardAction(id: String) {
        val req = activeCard ?: return
        val local = localCardAction
        if (local != null) {
            local(id)
            closeCard()
            return
        }
        DeviceBridge.current?.emit("screen.action", JSONObject().put("job_id", req.optString("job_id")).put("id", id))
    }

    // ------------------------------------------------------------------ voice (spec overlays: tap-to-talk)

    private val voiceOutcome: (SpeechOutcome) -> Unit = { outcome ->
        if (outcome is SpeechOutcome.Text && outcome.value.isNotBlank()) {
            VoiceTurns.onLocalResult() // mode=lokal T1 (onResults)
            // Same local event as the existing voice flow (VoiceActivity).
            LocalClient.execute(activity, "events.emit", JSONObject()
                .put("type", "voice.text").put("data", JSONObject().put("text", outcome.value))
                .put("notify", true).put("ttl_s", 300)) { r -> VoiceTurns.onLocalTextSent(r.optBoolean("ok")) } // T2
        } else if (outcome !is SpeechOutcome.Level) {
            VoiceTurns.onLocalTurnEnded()
        }
    }

    private fun ensureSpeech() {
        if (!session.hasSpeech) {
            val app = activity.applicationContext
            val engine = AndroidSpeechEngine(app)
            session.attachSpeech(
                engine,
                { app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED },
                { engine.isAvailable() },
            )
        }
        session.outcomeHandler = voiceOutcome
    }

    /**
     * Tap on the avatar: ask for the mic permission once, then one voice turn. The ONLY branch of
     * the voice loop (spec voice-loop, D17): the owner's backup switch picks the v1 recognizer;
     * otherwise record → `voice.audio` → Muse. No automatic routing.
     */
    fun talk() {
        if (session.machine.state == AvatarState.LISTENING) return
        val pipeline = VoicePipeline.choose(settings.voiceBackup)
        if (pipeline == VoicePipeline.LOCAL_RECOGNIZER) ensureSpeech()
        if (activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
            return
        }
        startTurn(pipeline)
    }

    /** Permission answer: granted -> turn; denied -> an honest error pose (no recording). */
    fun onMicPermissionResult() {
        val pipeline = VoicePipeline.choose(settings.voiceBackup)
        if (pipeline == VoicePipeline.LOCAL_RECOGNIZER) ensureSpeech()
        startTurn(pipeline)
    }

    private fun startTurn(pipeline: VoicePipeline) {
        when (pipeline) {
            VoicePipeline.CLOUD_RECORD -> VoiceTurns.startTap()
            VoicePipeline.LOCAL_RECOGNIZER -> {
                if (!android.speech.SpeechRecognizer.isRecognitionAvailable(activity)) {
                    session.failVoice(VoiceError.NO_RECOGNIZER) // "Pengenal suara tidak tersedia"
                    return
                }
                VoiceTurns.beginLocalTurn()
                session.startListening()
            }
        }
    }

    // ------------------------------------------------------------------ v2 recorder indicator (K9)

    private val recordTick = object : Runnable {
        override fun run() {
            val v = views ?: return
            if (!VoiceTurns.isRecording) { v.privacy.setRecording(null); return }
            v.privacy.setRecording(AstaText.recordingElapsed(VoiceTurns.elapsedMs() / 1000L))
            handler.postDelayed(this, 250L)
        }
    }

    private val voiceHost = object : VoiceTurns.Host {
        override fun afterNextFrame(block: () -> Unit) {
            // The frame callback runs before this frame's draw; the posted block after it.
            android.view.Choreographer.getInstance().postFrameCallback { handler.post { block() } }
        }

        override fun recordingChanged() {
            if (VoiceTurns.isRecording) {
                // The indicator must be on screen: Home page, no card over the Listening overlay.
                if (activeCard != null) closeCard()
                if (screens.current != AstaScreen.HOME) navigate(AstaScreen.HOME)
            }
            handler.removeCallbacks(recordTick)
            recordTick.run()
            updateIndicators()
            renderOverlay(animate = false)
        }
    }

    // ------------------------------------------------------------------ touch: avatar, gestures

    private var avatarDownX = 0f
    private var avatarDownY = 0f
    private var avatarHoldFired = false
    private val avatarHold = Runnable {
        avatarHoldFired = true
        navigate(AstaScreen.SETTINGS)
    }

    private var gStartX = 0f
    private var gStartY = 0f
    private var gTracking = false
    private var gFired = false

    @SuppressLint("ClickableViewAccessibility")
    private fun onAvatarTouch(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                avatarDownX = e.rawX
                avatarDownY = e.rawY
                avatarHoldFired = false
                handler.removeCallbacks(avatarHold)
                handler.postDelayed(avatarHold, AVATAR_HOLD_MS)
            }
            MotionEvent.ACTION_MOVE -> {
                val slop = ViewConfiguration.get(activity).scaledTouchSlop
                if (abs(e.rawX - avatarDownX) > slop || abs(e.rawY - avatarDownY) > slop) handler.removeCallbacks(avatarHold)
            }
            MotionEvent.ACTION_UP -> {
                handler.removeCallbacks(avatarHold)
                val slop = ViewConfiguration.get(activity).scaledTouchSlop
                val still = abs(e.rawX - avatarDownX) <= slop && abs(e.rawY - avatarDownY) <= slop
                if (!avatarHoldFired && !gFired && still) onAvatarTap()
            }
            MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(avatarHold)
        }
        return true
    }

    private fun onAvatarTap() {
        if (activeCard != null) {
            closeCard()
            return
        }
        talk()
    }

    /**
     * Root gesture detector (design D12), fed by HomeActivity.dispatchTouchEvent. Returns true
     * once a gesture navigated: the Activity then cancels the children and swallows the rest.
     */
    fun interceptTouch(ev: MotionEvent): Boolean {
        val v = views ?: return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                gStartX = ev.x / density
                gStartY = ev.y / density
                gTracking = true
                gFired = false
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!gTracking) return false
                if (gFired) return true
                if (!navigationAllowed()) return false
                val target = GestureRouter.decide(
                    screens.current, gStartX, gStartY, ev.x / density - gStartX, ev.y / density - gStartY,
                    v.layout, gestureInsets,
                ) ?: return false
                gFired = true
                handler.removeCallbacks(avatarHold)
                navigate(target)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val fired = gFired
                gTracking = false
                gFired = false
                return fired
            }
        }
        return gFired
    }

    /** No screen swipes while an overlay owns Home (Listening/Thinking/Speaking/Card). */
    private fun navigationAllowed(): Boolean {
        if (screens.current != AstaScreen.HOME) return true
        return currentOverlay() == null || avatarInNight == true
    }

    fun navigate(screen: AstaScreen) {
        if (views == null) return
        screens.show(screen, animate = !night.isNight, nowMs = SystemClock.elapsedRealtime())
    }

    /** System back: Frame -> Settings, any other screen -> Home; never leaves the launcher. */
    fun onBack() {
        when (screens.current) {
            AstaScreen.HOME -> if (activeCard != null) closeCard()
            AstaScreen.FRAME -> navigate(AstaScreen.SETTINGS)
            else -> navigate(AstaScreen.HOME)
        }
    }

    init {
        night.progressListener = { p -> applyProgress(p) }
        night.overlayListener = { a ->
            overlayAlpha = a
            applyOverlay()
        }
        night.revealListener = { applyProgress(night.progress) }
        avatar.setOnTouchListener { _, e -> onAvatarTouch(e) }
        avatar.idleFps = settings.idleFps
    }

    // ------------------------------------------------------------------ build

    /** First build (or build after [detachAll]). */
    fun build(config: Configuration, insets: WindowInsets?) {
        if (views != null) detachAll()
        val dm = activity.resources.displayMetrics
        var wDp = dm.widthPixels / dm.density
        var hDp = dm.heightPixels / dm.density
        if (wDp <= 0f || hDp <= 0f) {
            wDp = config.screenWidthDp.toFloat()
            hDp = config.screenHeightDp.toFloat()
        }
        buildFor(wDp, hDp, InsetsReader.cutout(insets, density), InsetsReader.gestures(insets, density))
    }

    /**
     * Rotation / inset change (design D13): stop everything of the old tree, build the new one
     * from the screen ratio, restore screen / overlay / caption / pixel shift from the session.
     * Day: the window crossfades (OrientationController) and the avatar hops once; night or
     * quiet hours (spec orientation-rotation): cut, same brightness, no hop. The auto-return
     * count is untouched (ScreenHost keeps it).
     */
    fun rebuild(config: Configuration, insets: WindowInsets?) {
        val rotated = views != null
        val cut = rotationCuts()
        detachAll()
        build(config, insets)
        if (rotated && started && !cut && screens.current == AstaScreen.HOME) avatar.hop()
    }

    /** Rotation is a plain cut (no crossfade, no hop) in night mode and during quiet hours. */
    private fun rotationCuts(): Boolean =
        night.isNight || avatarInNight == true || night.lastQuiet?.quiet == true

    /**
     * Stops frame clocks, animators, handlers and the session observer, then removes every view.
     * The (single) AvatarView, the screen host state and an open card survive for the next build.
     */
    fun detachAll() {
        pauseTimers()
        session.removeObserver(observer)
        screens.detach()
        views?.let { v ->
            v.statusBar.cancelHold()
            v.strip.stop()
            v.arc.stop()
        }
        avatar.animate().cancel()
        avatar.translationY = 0f // a cancelled hop must not leave the avatar floating
        (avatar.parent as? ViewGroup)?.removeView(avatar)
        rootView.removeAllViews()
        views = null
        avatarInNight = null
        lastGlance = null
    }

    /** Test seam and implementation of [build]: explicit size (dp) and insets (dp). */
    internal fun buildFor(widthDp: Float, heightDp: Float, cutout: Insets, gestures: Insets) {
        val layout = LayoutSpec.compute(widthDp, heightDp, cutout, gestures)
        gestureInsets = gestures
        val v = HomeViews(activity, layout, avatar)
        if (layout.kind == Layout.PORTRAIT) HomeLayoutPortrait.arrange(v) else HomeLayoutLandscape.arrange(v)
        v.assemble(rootView)
        views = v
        name = settings.name
        avatar.contentDescription = name
        avatar.idleFps = settings.idleFps
        v.statusBar.onHold = null // the control panel lives in Settings now
        v.statusBar.onSettings = { navigate(AstaScreen.SETTINGS) }
        v.cancelButton.setOnClickListener { if (VoiceTurns.isRecording) VoiceTurns.cancel() else session.cancelListening() }
        v.doneButton.setOnClickListener { VoiceTurns.finish() }
        v.retryButton.setOnClickListener {
            session.dismissError()
            talk()
        }
        v.hints.setInboxCount(0) // v1: Inbox is always empty, so no badge
        applyOverlay()
        applyPixelShift()
        renderDayParts(ZonedDateTime.now())
        renderNightClock(ZonedDateTime.now())
        applyProgress(night.progress)
        screens.attach(v.screenLayer, session.ui.screen)
        updateIndicators()
        renderOverlay(animate = false)
        if (started) activate()
    }

    // ------------------------------------------------------------------ lifecycle

    fun start() {
        if (started) return
        started = true
        orientation.apply()
        registerTimeReceiver()
        screens.start()
        if (views != null) activate()
    }

    fun stop() {
        started = false
        pauseTimers()
        screens.stop()
        session.removeObserver(observer)
        unregisterTimeReceiver()
        night.onStop()
    }

    fun onResumed() {
        resumed = true
        VoiceTurns.host = voiceHost // recording allowed only while Home can show its indicator
        AstaTimers.onHomeResumed() // finish cards that waited for Home (posted: cardHost is set next)
    }

    fun onPaused() {
        resumed = false
        if (VoiceTurns.host === voiceHost) VoiceTurns.host = null
        VoiceTurns.cancel() // K9: no recording without the visible indicator
        handler.removeCallbacks(recordTick)
    }

    /** Activity destroyed: stop and drop the tree; an open Home card is reported hidden. */
    fun release() {
        stop()
        closeCard()
        screens.detach()
        if (session.outcomeHandler === voiceOutcome) session.outcomeHandler = null
        views?.statusBar?.cancelHold()
        rootView.removeAllViews()
        views = null
    }

    /** Re-read settings after another screen changed them (name, 24h, glance, night, brightness, FPS, accent). */
    fun refresh() {
        name = settings.name
        avatar.contentDescription = name
        avatar.idleFps = settings.idleFps
        updateIndicators()
        night.refreshBrightness()
        // v2 Guest Mode (task 4.8): a private proactive card disappears at once; the private
        // glance falls back in renderGlance (via refreshTime); the chip in updateIndicators.
        if (settings.guest && activeCard?.optBoolean(ProactiveCard.PRIVATE_FLAG) == true) closeCard()
        views?.let { refreshTime(ZonedDateTime.now()) }
        renderOverlay(animate = false)
    }

    /** Owner touched the screen (called by HomeActivity.dispatchTouchEvent on ACTION_DOWN). */
    fun onUserTouch() {
        session.noteUserInteraction()
        night.onUserTouch()
        screens.onTouch(SystemClock.elapsedRealtime())
        val v = views ?: return
        if (!night.isNight && screens.current == AstaScreen.HOME) {
            v.hints.show()
            handler.removeCallbacks(hideHints)
            handler.postDelayed(hideHints, HINT_IDLE_MS)
        }
    }

    /** Programmatic screen switch (tests, settings rows). */
    fun showScreen(screen: AstaScreen) = navigate(screen)

    private fun activate() {
        session.addObserver(observer)
        if (screens.current == AstaScreen.HOME) avatar.onStarted()
        if (screens.current == AstaScreen.HOME) views?.hints?.show()
        handler.removeCallbacks(watchTick)
        watchTick.run() // reads both files now, then every 5 s
        refreshTime(ZonedDateTime.now())
        scheduleMinuteTick()
        schedulePixelShift()
        scheduleAutoReturn()
        scheduleTimerTick()
        handler.removeCallbacks(hideHints)
        handler.postDelayed(hideHints, HINT_IDLE_MS)
        val since = session.offlineSinceMs
        if (since > 0L) {
            val left = OFFLINE_BANNER_MS - (session.monoNowMs() - since)
            if (left > 0) handler.postDelayed(offlineTick, left + 50L)
        }
        updateIndicators()
        renderOverlay(animate = false)
    }

    private fun pauseTimers() {
        handler.removeCallbacks(minuteTick)
        handler.removeCallbacks(shiftTick)
        handler.removeCallbacks(watchTick)
        handler.removeCallbacks(hideHints)
        handler.removeCallbacks(autoReturnTick)
        handler.removeCallbacks(offlineTick)
        handler.removeCallbacks(avatarHold)
        handler.removeCallbacks(timerTick)
        views?.hints?.cancelAnimation()
        views?.statusBar?.cancelHold()
        views?.strip?.stop()
        views?.arc?.stop()
        avatar.onStopped()
        night.finishFade()
    }

    private fun scheduleAutoReturn() {
        handler.removeCallbacks(autoReturnTick)
        if (started && screens.current != AstaScreen.HOME) handler.postDelayed(autoReturnTick, AUTO_RETURN_TICK_MS)
    }

    // ------------------------------------------------------------------ rendering

    /** Re-read the contract files when they changed; repaint only on a real change. */
    internal fun pollFiles() {
        val glanceChanged = glanceWatcher.tick()
        val quietChanged = quietWatcher.tick()
        if (quietChanged) session.quietWindows = quietWatcher.current
        if ((glanceChanged || quietChanged) && views != null) refreshTime(ZonedDateTime.now())
        AstaTimers.pollFile() // Muse may write timers.json directly
        // Quick actions change E; notes are read on demand, so a visible E is redrawn as well.
        if (quickActionsWatcher.tick() || screens.current == AstaScreen.TOOLS) refreshTools()
    }

    /** Minute tick body: clock, date, glance, and the day/night decision. */
    private fun refreshTime(now: ZonedDateTime) {
        views ?: return
        val quiet = QuietHoursResolver.resolve(now, settings.quietManual, session.quietWindows, settings.quietFollowDynamic)
        // v2 wind-down (task 4.10): night early while the wind-down window runs or after "Ya, tidur"
        // (never when the owner chose "always day"). v1 shows no card at night, so the early night
        // waits while a card is open (the wind-down card itself) and fades in when it closes.
        val early = ProactiveEngine.earlyNight && settings.nightMode != NightSetting.OFF && activeCard == null
        val mode = if (early) DayNight.NIGHT else NightPolicy.decide(settings.nightMode, quiet.quiet)
        renderNightClock(now)
        // Fully night: do not touch the hidden day layer (0 redraws beyond the minute change).
        if (mode == DayNight.DAY || night.isFading || night.progress < 1f) renderDayParts(now)
        night.apply(mode, quiet)
        orientation.setNight(rotationCuts())
        screens.onMinute(now)
    }

    internal fun renderDayParts(now: ZonedDateTime) {
        val v = views ?: return
        val time = HomeText.time(now.hour, now.minute, settings.clock24)
        v.clock.setClockText(time)
        v.miniClock.setClockText(time)
        val date = HomeText.date(now.toLocalDate())
        if (v.date.text.toString() != date) v.date.text = date
        renderGlance(Instant.from(now))
    }

    /**
     * Glance slot: a running timer (nearest, countdown) wins (spec custom-commands `timer`), then
     * glance.json unless it is private in guest mode (task 3.2), then the Pengaturan text.
     */
    private fun renderGlance(now: Instant) {
        val v = views ?: return
        val glance = TimerGlance.content(AstaTimers.store, now.toEpochMilli())
            ?: GlanceSelector.select(glanceWatcher.current, settings.glanceText, now, settings.guest)
        if (glance != lastGlance || v.glance.visibility == View.GONE != (glance == null)) {
            lastGlance = glance
            v.glance.bind(glance)
        }
        if (glanceSuppressed) v.glance.visibility = View.GONE
    }

    internal fun renderNightClock(now: ZonedDateTime) {
        val v = views ?: return
        val text = if (v.layout.kind == Layout.PORTRAIT) {
            HomeLayoutPortrait.nightText(now.hour, now.minute, settings.clock24)
        } else {
            HomeLayoutLandscape.nightText(now.hour, now.minute, settings.clock24)
        }
        v.nightClock.setClockText(text)
    }

    /** Status bar indicator, Offline chip and the privacy indicator, from the session. */
    private fun updateIndicators() {
        val v = views ?: return
        val state = session.machine.state
        val mic = state == AvatarState.LISTENING
        v.privacy.setMic(mic)
        v.statusBar.setGuest(settings.guest)
        val portrait = v.layout.kind == Layout.PORTRAIT
        if (session.connected == false && !mic) {
            // Landscape: the full sentence, wide (the centre Inbox hint is suppressed meanwhile).
            val barW = v.layout.bar.r - v.layout.bar.l
            val text = if (portrait) AstaText.OFFLINE_SHORT else AstaText.OFFLINE_FULL
            v.statusBar.setOffline(text, ViewKit.px(activity, barW - GEAR_DP - 8f))
            return
        }
        v.statusBar.setOffline(null, 0)
        val kind = when {
            mic -> StatusBar.Kind.NONE // the privacy indicator already says it
            state == AvatarState.ERROR -> StatusBar.Kind.ERROR
            state == AvatarState.THINKING -> StatusBar.Kind.THINKING
            else -> StatusBar.Kind.NAME
        }
        v.statusBar.setIndicator(kind, name)
    }

    private fun currentOverlay(): OverlayKind? {
        if (activeCard != null) return OverlayKind.CARD
        return when (session.machine.state) {
            AvatarState.LISTENING -> OverlayKind.LISTENING
            AvatarState.THINKING -> OverlayKind.THINKING
            AvatarState.SPEAKING -> OverlayKind.SPEAKING
            AvatarState.ERROR -> if (session.errorCause == ErrorCause.OFFLINE && session.voiceError == null) null else OverlayKind.ERROR
            else -> null
        }
    }

    private fun offlineBannerActive(): Boolean {
        val since = session.offlineSinceMs
        return session.connected == false && since > 0L && session.monoNowMs() - since < OFFLINE_BANNER_MS
    }

    /**
     * Shows the overlay parts for the current state (DESIGN-BRIEF 2.4 Overlay table, 6.2):
     * Listening (label in the glance slot, cancel button, green strip), Thinking (label, gold
     * arc), Speaking (caption panel + 28 sp clock in the corner), Card (themed card, avatar at
     * 70%), Error (red ribbon card 8 s), portrait Offline sentence 8 s. Nothing at night (red
     * only; the privacy indicator stays) and nothing while a screen covers Home.
     */
    private fun renderOverlay(animate: Boolean) {
        val v = views ?: return
        val c = AstaTheme.colors
        val nightSide = avatarInNight == true
        val onHome = screens.current == AstaScreen.HOME
        // K9: a recording keeps its Listening overlay (Selesai/Batal) even on the night side.
        val kind = if (nightSide && !VoiceTurns.isRecording) null else currentOverlay()
        if (session.ui.overlay != kind) session.ui = session.ui.copy(overlay = kind)
        val show = if (onHome) kind else null
        val portrait = v.layout.kind == Layout.PORTRAIT
        val accent = Kit.accent(settings.accent)

        var hideClock = false
        var hideGlance = false
        var hideTop = !portrait && session.connected == false && session.machine.state != AvatarState.LISTENING
        var hideBottom = false

        v.overlayLabel.visibility = View.GONE
        v.notice.visibility = View.GONE
        v.miniClock.visibility = View.GONE
        v.caption.visibility = View.GONE
        v.cancelButton.visibility = View.GONE
        v.doneButton.visibility = View.GONE
        v.retryButton.visibility = View.GONE
        var arcOn = false
        var stripOn = false

        when (show) {
            OverlayKind.LISTENING -> {
                val recording = VoiceTurns.isRecording
                v.overlayLabel.text = if (recording) AstaText.RECORDING else AstaText.LISTENING
                v.overlayLabel.setTextColor(c.textPrimary)
                v.overlayLabel.visibility = View.VISIBLE
                v.cancelButton.visibility = View.VISIBLE
                if (recording) v.doneButton.visibility = View.VISIBLE
                stripOn = true
                hideGlance = true
                if (portrait) hideBottom = true
            }
            OverlayKind.THINKING -> {
                v.overlayLabel.text = AstaText.thinking(name)
                v.overlayLabel.setTextColor(c.textPrimary)
                v.overlayLabel.visibility = View.VISIBLE
                arcOn = true
                hideGlance = true
            }
            OverlayKind.SPEAKING -> {
                v.caption.bind(session.captionSentences, session.ui.captionIndex)
                v.caption.visibility = if (session.captionSentences.isEmpty()) View.GONE else View.VISIBLE
                v.miniClock.visibility = View.VISIBLE
                hideClock = true
                hideGlance = true
                if (portrait) hideTop = true
            }
            OverlayKind.ERROR -> {
                val voiceError = session.voiceError
                v.notice.bind(NoticeCard.Tone.RED, voiceError?.text ?: ErrorText.forCause(session.errorCause, name))
                v.notice.visibility = View.VISIBLE
                if (voiceError != null) v.retryButton.visibility = View.VISIBLE
                hideGlance = true
            }
            OverlayKind.CARD -> {
                v.miniClock.visibility = View.VISIBLE
                hideClock = true
                hideGlance = true
                hideBottom = true
                if (portrait) hideTop = true
            }
            null -> if (onHome && !nightSide && portrait && offlineBannerActive()) {
                v.notice.bind(NoticeCard.Tone.AMBER, AstaText.OFFLINE_FULL)
                v.notice.visibility = View.VISIBLE
                hideGlance = true
            }
        }

        renderCard(v, if (show == OverlayKind.CARD) activeCard else null, portrait, accent)

        v.clock.visibility = if (hideClock) View.INVISIBLE else View.VISIBLE
        v.date.visibility = if (hideClock) View.INVISIBLE else View.VISIBLE
        glanceSuppressed = hideGlance
        if (hideGlance) v.glance.visibility = View.GONE else v.glance.bind(lastGlance)
        v.hints.suppress(hideTop, hideBottom)

        v.arc.setColor(accent)
        v.arc.visibility = if (arcOn) View.VISIBLE else View.GONE
        if (arcOn && started) v.arc.start() else v.arc.stop()
        v.strip.visibility = if (stripOn) View.VISIBLE else View.GONE
        if (stripOn && started) v.strip.start() else v.strip.stop()

        applyAvatarTransform(v, show == OverlayKind.CARD, portrait, animate && !night.isNight)
    }

    private fun renderCard(v: HomeViews, request: JSONObject?, portrait: Boolean, accent: Int) {
        if (request == null) {
            v.card?.let { v.overlayLayer.removeView(it) }
            v.card = null
            v.overlayLayer.setOnClickListener(null)
            v.overlayLayer.isClickable = false
            return
        }
        val card = v.card ?: CardOverlay(activity, portrait, accent).also {
            v.card = it
            v.overlayLayer.addView(it, v.cardParams())
        }
        card.bind(request, name) { id -> onCardAction(id) }
        // A tap beside the card closes it (the card itself consumes its own taps).
        v.overlayLayer.setOnClickListener { closeCard() }
    }

    /**
     * Card: avatar shrinks to 70% around its foot anchor; landscape it moves to the centre of
     * columns 1-3, portrait it stays centred (320 -> 224 dp). Otherwise identity.
     */
    private fun applyAvatarTransform(v: HomeViews, card: Boolean, portrait: Boolean, animate: Boolean) {
        val inNight = avatarInNight == true
        val box = if (inNight) v.avatarNight else v.avatarDay
        val wPx = (box.r - box.l) * density
        val hPx = (box.b - box.t) * density
        v.avatar.pivotX = wPx / 2f
        v.avatar.pivotY = (hPx - minOf(wPx, hPx)) / 2f + minOf(wPx, hPx) * AvatarView.FOOT_FRACTION
        val scale = if (card && !inNight) CARD_AVATAR_SCALE else 1f
        val tx = if (card && !inNight && !portrait) {
            val target = v.layout.stage.l + (3 * COL_DP + 2 * AstaTheme.grid.gutterDp) / 2f
            (target - (box.l + box.r) / 2f) * density
        } else 0f
        if (v.avatar.scaleX == scale && v.avatar.translationX == tx) return
        if (!animate) {
            v.avatar.animate().cancel()
            v.avatar.scaleX = scale
            v.avatar.scaleY = scale
            v.avatar.translationX = tx
            return
        }
        val entering = scale < 1f
        v.avatar.animate().scaleX(scale).scaleY(scale).translationX(tx)
            .setDuration((if (entering) AstaTheme.motion.overlayInMs else AstaTheme.motion.overlayOutMs).toLong())
            .setInterpolator(if (entering) EASE_STANDARD else EASE_ACCELERATE)
            .start()
    }

    /**
     * Applies fade progress [p] (0 day, 1 night): background colour, layer cross-fade, and the
     * avatar's move between its day box and the small night corner at the half-way point (it
     * dips to invisible there, so the jump is never seen).
     */
    private fun applyProgress(p: Float) {
        val v = views ?: return
        val c = AstaTheme.colors
        rootView.setBackgroundColor(ViewKit.lerpColor(c.bgBase, c.nightBg, p))
        val hidden = night.isNight && settings.clockOffAtNight && !night.isRevealed

        v.dayLayer.alpha = 1f - p
        v.dayLayer.visibility = if (p >= 1f) View.GONE else View.VISIBLE
        v.nightLayer.alpha = p
        v.nightLayer.visibility = when {
            p <= 0f -> View.GONE
            hidden -> View.INVISIBLE
            else -> View.VISIBLE
        }

        val nightSide = p >= 0.5f
        if (avatarInNight != nightSide) {
            moveAvatar(v, nightSide)
            screens.night = nightSide
            orientation.setNight(rotationCuts())
            renderOverlay(animate = false)
        }
        v.overlayLayer.alpha = 1f - p
        v.avatar.alpha = abs(1f - 2f * p)
        v.avatar.visibility = if (nightSide && hidden) View.INVISIBLE else View.VISIBLE
    }

    private fun moveAvatar(v: HomeViews, toNight: Boolean) {
        avatarInNight = toNight
        v.avatar.layoutParams = v.avatarParams(toNight)
        v.avatar.setNightFilter(toNight)
        if (toNight) {
            v.avatar.setSpeaking(false)
            v.avatar.showState(AvatarState.SLEEP, false)
        } else {
            val st = session.machine.state
            v.avatar.showState(session.machine.pose, false)
            v.avatar.setSpeaking(st == AvatarState.SPEAKING)
        }
    }

    private fun applyOverlay() {
        val v = views ?: return
        v.dim.alpha = overlayAlpha
        v.dim.visibility = if (overlayAlpha > 0.001f) View.VISIBLE else View.GONE
    }

    // ------------------------------------------------------------------ pixel shift

    private fun applyPixelShift() {
        val v = views ?: return
        val (dx, dy) = PixelShift.offsetDp(session.pixelShiftIndex)
        for (target in listOf(v.contentRoot, v.screenLayer, v.privacy)) {
            target.translationX = dx * density
            target.translationY = dy * density
        }
    }

    private fun advancePixelShift() {
        val now = SystemClock.elapsedRealtime()
        val steps = ((now - session.pixelShiftAtMs) / PixelShift.INTERVAL_MS).toInt().coerceIn(1, 9)
        var idx = session.pixelShiftIndex
        repeat(steps) { idx = PixelShift.next(idx) }
        session.pixelShiftIndex = idx
        session.pixelShiftAtMs = now
        applyPixelShift()
    }

    private fun schedulePixelShift() {
        handler.removeCallbacks(shiftTick)
        val now = SystemClock.elapsedRealtime()
        if (session.pixelShiftAtMs == 0L) session.pixelShiftAtMs = now
        val due = session.pixelShiftAtMs + PixelShift.INTERVAL_MS - now
        handler.postDelayed(shiftTick, due.coerceIn(0L, PixelShift.INTERVAL_MS))
    }

    private fun scheduleMinuteTick() {
        handler.removeCallbacks(minuteTick)
        val now = System.currentTimeMillis()
        handler.postDelayed(minuteTick, 60_000L - now % 60_000L + TICK_SLACK_MS)
    }

    // ------------------------------------------------------------------ misc

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    private fun registerTimeReceiver() {
        if (timeReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            activity.registerReceiver(timeReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            activity.registerReceiver(timeReceiver, filter)
        }
        timeReceiverRegistered = true
    }

    private fun unregisterTimeReceiver() {
        if (!timeReceiverRegistered) return
        timeReceiverRegistered = false
        try {
            activity.unregisterReceiver(timeReceiver)
        } catch (_: IllegalArgumentException) {
            // already gone
        }
    }

    /** Test seam: force a fade progress without a real day/night transition. */
    internal fun setNightProgressForTest(p: Float) = applyProgress(p)

    /** Test seam: the overlay currently drawn on Home (null = none). */
    internal val shownOverlay: OverlayKind?
        get() = if (screens.current == AstaScreen.HOME && avatarInNight != true) currentOverlay() else null

    companion object {
        const val HINT_IDLE_MS = 10_000L
        const val WATCH_INTERVAL_MS = 5_000L
        const val AVATAR_HOLD_MS = 600L
        const val OFFLINE_BANNER_MS = 8_000L
        const val CARD_AVATAR_SCALE = 0.7f
        const val REQ_MIC = 41
        private const val AUTO_RETURN_TICK_MS = 1_000L
        private const val TICK_SLACK_MS = 50L
        private const val GEAR_DP = 40f
        private const val COL_DP = 46f
        private val ZERO = Insets(0f, 0f, 0f, 0f)
        private val EASE_STANDARD = PathInterpolator(0.2f, 0f, 0f, 1f)
        private val EASE_ACCELERATE = PathInterpolator(0.3f, 0f, 1f, 1f)
    }
}

/** Reads cutout and system-gesture insets (px -> dp) with API guards. */
internal object InsetsReader {
    /** [insets] null = not dispatched yet (first frame): no insets, the listener corrects it. */
    fun cutout(insets: WindowInsets?, density: Float): Insets {
        if (insets == null || Build.VERSION.SDK_INT < 28) return Insets(0f, 0f, 0f, 0f)
        val c = insets.displayCutout ?: return Insets(0f, 0f, 0f, 0f)
        return Insets(
            c.safeInsetLeft / density, c.safeInsetTop / density,
            c.safeInsetRight / density, c.safeInsetBottom / density,
        )
    }

    @Suppress("DEPRECATION")
    fun gestures(insets: WindowInsets?, density: Float): Insets {
        if (insets == null) return Insets(0f, 0f, 0f, 0f)
        val g = when {
            Build.VERSION.SDK_INT >= 30 -> insets.getInsets(WindowInsets.Type.systemGestures())
            Build.VERSION.SDK_INT >= 29 -> insets.systemGestureInsets
            else -> return Insets(0f, 0f, 0f, 0f)
        }
        return Insets(g.left / density, g.top / density, g.right / density, g.bottom / density)
    }
}
