package ai.muse.gadgeteverywhere.asta.avatar

import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import java.util.Random
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Avatar picture (spec avatar-state-machine, design D4/D5). Two stacked ImageViews give
 * the 180 ms crossfade plus the -8 dp -> 0 hop; breathing, blinking and mouth swaps run
 * from one [FrameClock] (never a free-running animator). Bitmaps are decoded on a single
 * background thread through [cache] and attached on the main thread.
 *
 * [assetLoader] must be the same loader [cache] was built with (see [AvatarAssets.newCache]);
 * the cache owns decoding, so the view only keeps the parameter for the documented signature.
 *
 * All public methods are main-thread only, except the @Volatile read-only properties.
 */
class AvatarView(
    context: Context,
    private val cache: BoundedAssetCache<Bitmap>,
    @Suppress("unused") private val assetLoader: (String) -> Bitmap,
) : FrameLayout(context) {

    /** Duration of the last finished transition in ms; -1 while one is in flight / none yet. */
    @Volatile
    var lastTransitionMs: Long = -1L
        private set

    /** Asset name currently shown as the base pose (idle's name after a fallback); null if blank. */
    @Volatile
    var shownAsset: String? = null
        private set

    val frameClock: FrameClock = FrameClock {
        FramePacer(1_000_000_000L / AstaTheme.motion.idleFps)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var executor: ExecutorService? = null
    private val random = Random()
    private val blink = BlinkScheduler(random)
    private val mouth = SpeakMouthScheduler(random)

    private val viewA = newImageView()
    private val viewB = newImageView()
    private var front: ImageView = viewA

    private var targetState: AvatarState? = null
    private var generation = 0
    private var transitionStartMs = 0L
    private var animator: ValueAnimator? = null

    private var base: Bitmap? = null
    private var alt: Bitmap? = null
    private var shownState: AvatarState? = null
    private var shownNames: Set<String> = emptySet()
    private var showingAlt = false

    private var nightOn = false
    private var stopped = false
    private var speakingActive = false
    private val deferred = ArrayList<Runnable>()

    private var epochMs = 0L
    private var nextBlinkAtMs = 0L
    private var eyesClosedUntilMs = 0L
    private var doubleBlinkPending = false
    private var secondBlink = false
    private var nextMouthAtMs = 0L

    /** True from showState() until its decoded pose has been applied (survives onStopped). */
    private var applyPending = false

    init {
        addView(viewA, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(viewB, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        viewB.alpha = 0f
    }

    private fun newImageView() = ImageView(context).apply {
        scaleType = ImageView.ScaleType.FIT_CENTER
        // Bitmaps are shared with the cache; the view must not mutate them.
        adjustViewBounds = false
    }

    // ---------------------------------------------------------------- public API

    fun showState(state: AvatarState, animate: Boolean) {
        if (state == targetState) return // re-show of the same state: no decode, no work
        targetState = state
        applyPending = true
        val gen = ++generation
        transitionStartMs = SystemClock.elapsedRealtime()
        lastTransitionMs = -1L
        // A new request supersedes whatever was in flight (cancel() does not run finish()).
        animator?.cancel()
        animator = null
        settleViews()
        if (state != AvatarState.IDLE) resetBreath()

        val names = poseNames(state)
        val keep = shownNames + names.first + (names.second ?: names.first)
        val doAnimate = animate && !nightOn

        runBg {
            cache.retain(keep)
            var shownPair = names
            var bmp = loadOrNull(names.first)
            if (bmp == null && names.first != IDLE_BASE) {
                // Missing/corrupt asset: fall back to the idle pose.
                cache.retain(keep + IDLE_BASE + IDLE_BLINK)
                shownPair = poseNames(AvatarState.IDLE)
                bmp = loadOrNull(IDLE_BASE)
            }
            val finalBmp = bmp
            val finalPair = shownPair
            postMain(gen) { applyBase(gen, state, finalPair, finalBmp, doAnimate) }
        }
    }

    /**
     * One small hop (-8 dp -> 0, 200 ms, decelerate) without changing the pose: DESIGN-BRIEF 6.4,
     * after the new layout appears on a day rotation. Never at night or while stopped.
     */
    fun hop() {
        if (nightOn || stopped) return
        animate().cancel()
        translationY = -HOP_DP * resources.displayMetrics.density
        animate().translationY(0f).setDuration(HOP_MS).setInterpolator(PathInterpolator(0f, 0f, 0f, 1f)).start()
    }

    fun setNightFilter(on: Boolean) {
        if (on == nightOn) return
        nightOn = on
        if (on) {
            val filter = ColorMatrixColorFilter(ColorMatrix(nightMatrix()))
            viewA.setColorFilter(filter)
            viewB.setColorFilter(filter)
        } else {
            viewA.clearColorFilter()
            viewB.clearColorFilter()
        }
        if (on) {
            // Night: no animation at all (0 fps). Finish a running hop at once.
            animator?.end()
            viewA.scaleY = 1f
            viewB.scaleY = 1f
            showingAlt = false
            refreshFront()
        }
        updateClock()
    }

    fun setSpeaking(active: Boolean) {
        if (active == speakingActive) return
        speakingActive = active
        if (active) {
            nextMouthAtMs = 0L
        } else {
            // Mouth must end closed (spec: <= 200 ms).
            showingAlt = false
            refreshFront()
        }
        updateClock()
    }

    /** Stops every frame and drops every pending callback (Activity onStop / screen off). */
    fun onStopped() {
        stopped = true
        frameClock.stop()
        resetBreath()
        handler.removeCallbacksAndMessages(null)
        animator?.end() // jumps to the end state; finish() hands work to deferred
    }

    /** Counterpart of [onStopped]; replays results that arrived while stopped. */
    fun onStarted() {
        if (!stopped) return
        stopped = false
        val pending = ArrayList(deferred)
        deferred.clear()
        pending.forEach { it.run() }
        // onStopped() dropped queued handler messages: redo what was lost.
        val t = targetState
        if (applyPending && t != null) {
            targetState = null
            showState(t, false)
        } else if (base != null && alt == null) {
            loadAlt(generation)
        }
        updateClock()
    }

    // ---------------------------------------------------------------- lifecycle

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val box = minOf(w, h).toFloat()
        val top = (h - box) / 2f
        val pivotY = top + box * FOOT_Y
        for (v in arrayOf(viewA, viewB)) {
            v.pivotX = w / 2f
            v.pivotY = pivotY
        }
    }

    override fun onDetachedFromWindow() {
        onStopped()
        executor?.shutdown() // lets an in-flight decode finish; results are dropped by generation
        executor = null
        generation++
        super.onDetachedFromWindow()
    }

    // ---------------------------------------------------------------- internals

    private fun loadOrNull(name: String): Bitmap? = try {
        cache.get(name)
    } catch (t: Throwable) {
        Log.e(TAG, "avatar asset failed: $name", t)
        null
    }

    private fun runBg(block: () -> Unit) {
        val ex = executor ?: Executors.newSingleThreadExecutor { r ->
            Thread(r, "asta-avatar-decode").apply { isDaemon = true }
        }.also { executor = it }
        try {
            ex.execute {
                try {
                    block()
                } catch (t: Throwable) {
                    Log.e(TAG, "avatar background task failed", t)
                }
            }
        } catch (e: java.util.concurrent.RejectedExecutionException) {
            Log.e(TAG, "avatar executor rejected task", e)
        }
    }

    /** Posts [block] to the main thread; dropped if superseded, held while stopped. */
    private fun postMain(gen: Int, block: () -> Unit) {
        handler.post {
            if (gen != generation) return@post
            if (stopped) deferred.add(Runnable { if (gen == generation) block() }) else block()
        }
    }

    private fun applyBase(
        gen: Int,
        state: AvatarState,
        pair: Pair<String, String?>,
        bmp: Bitmap?,
        animate: Boolean,
    ) {
        applyPending = false
        base = bmp
        alt = null
        showingAlt = false
        shownState = if (pair.first == IDLE_BASE) AvatarState.IDLE else state
        if (shownState != AvatarState.IDLE) resetBreath()
        shownNames = setOfNotNull(pair.first, pair.second)
        shownAsset = if (bmp != null) pair.first else null
        nextBlinkAtMs = 0L
        eyesClosedUntilMs = 0L
        doubleBlinkPending = false

        if (bmp == null) {
            // Not even idle could be decoded: blank, never crash.
            viewA.setImageDrawable(null)
            viewB.setImageDrawable(null)
            finishTransition(gen)
            return
        }
        if (!animate) {
            front.setImageBitmap(bmp)
            front.alpha = 1f
            front.translationY = 0f
            other().setImageDrawable(null)
            other().alpha = 0f
            finishTransition(gen)
            return
        }

        val old = front
        val incoming = other()
        incoming.setImageBitmap(bmp)
        incoming.alpha = 0f
        val hop = -HOP_DP * resources.displayMetrics.density
        incoming.translationY = hop
        val interp = PathInterpolator(0f, 0f, 0f, 1f)
        val anim = ValueAnimator.ofFloat(0f, 1f)
        anim.duration = AstaTheme.motion.crossfadeMs.toLong()
        anim.interpolator = interp
        anim.addUpdateListener {
            val t = it.animatedValue as Float
            incoming.alpha = t
            incoming.translationY = hop * (1f - t)
            old.alpha = 1f - t
        }
        anim.addListener(object : AnimatorListenerAdapter() {
            private var canceled = false
            override fun onAnimationCancel(a: Animator) {
                canceled = true
            }

            override fun onAnimationEnd(a: Animator) {
                if (canceled || gen != generation) return
                animator = null
                incoming.alpha = 1f
                incoming.translationY = 0f
                old.alpha = 0f
                old.setImageDrawable(null)
                front = incoming
                finishTransition(gen)
            }
        })
        animator = anim
        anim.start()
    }

    /** Transition is visually done: free the old pair, then load the blink/mouth partner. */
    private fun finishTransition(gen: Int) {
        lastTransitionMs = SystemClock.elapsedRealtime() - transitionStartMs
        loadAlt(gen)
        updateClock()
    }

    private fun loadAlt(gen: Int) {
        val names = shownNames
        val altName = if (base != null) names.firstOrNull { it != shownAsset } else null
        runBg {
            cache.retain(names) // release the previous pair
            val a = if (altName != null) loadOrNull(altName) else null
            postMain(gen) {
                alt = a
                updateClock()
            }
        }
    }

    /** Puts the visible ImageView into a consistent state after a superseded animation. */
    private fun settleViews() {
        val f = front
        val o = other()
        f.alpha = 1f
        f.translationY = 0f
        o.alpha = 0f
        o.translationY = 0f
        o.setImageDrawable(null)
    }

    private fun resetBreath() {
        viewA.scaleY = 1f
        viewB.scaleY = 1f
    }

    /** Current breathing scale of the visible pose (test hook). */
    val breathScaleY: Float get() = front.scaleY

    private fun other(): ImageView = if (front === viewA) viewB else viewA

    private fun refreshFront() {
        val b = if (showingAlt) alt ?: base else base
        if (b != null) front.setImageBitmap(b)
    }

    /** Idle frame cap from Settings (15 default or 30; spec settings "FPS idle"). */
    var idleFps: Int = AstaTheme.motion.idleFps
        set(value) {
            val v = if (value == 30) 30 else AstaTheme.motion.idleFps
            if (field == v) return
            field = v
            updateClock()
        }

    private fun updateClock() {
        val st = shownState
        val animating = !nightOn && !stopped && base != null && when (st) {
            AvatarState.IDLE -> true
            AvatarState.LISTENING, AvatarState.THINKING, AvatarState.ERROR -> true
            AvatarState.SPEAKING -> speakingActive
            else -> false // BOOT, SLEEP, null: static
        }
        if (!animating) {
            frameClock.stop()
            return
        }
        val fps = if (st == AvatarState.IDLE) idleFps else AstaTheme.motion.listenFps
        frameClock.setMinIntervalNanos(1_000_000_000L / fps)
        if (!frameClock.isRunning) {
            if (epochMs == 0L) epochMs = nowMs()
            frameClock.start { onFrame(it) }
        }
    }

    private fun nowMs(): Long = System.nanoTime() / 1_000_000L

    private fun onFrame(nowNanos: Long) {
        val now = nowNanos / 1_000_000L
        val st = shownState ?: return
        if (animator != null) return // hop in progress; do not fight it

        // Breathe only while idle is both shown and the requested state.
        if (st == AvatarState.IDLE && targetState == AvatarState.IDLE) {
            val s = BreathCurve.scaleY(now - epochMs)
            viewA.scaleY = s
            viewB.scaleY = s
        }

        if (st == AvatarState.SPEAKING) {
            if (speakingActive && alt != null && now >= nextMouthAtMs) {
                showingAlt = !showingAlt
                refreshFront()
                nextMouthAtMs = now + mouth.nextSwapDelayMs()
            }
            return
        }

        if (alt == null) return
        if (eyesClosedUntilMs != 0L) {
            if (now >= eyesClosedUntilMs) {
                showingAlt = false
                refreshFront()
                eyesClosedUntilMs = 0L
                if (doubleBlinkPending) {
                    doubleBlinkPending = false
                    secondBlink = true
                    nextBlinkAtMs = now + blink.closedMs
                } else {
                    secondBlink = false
                    nextBlinkAtMs = now + blink.nextDelayMs()
                }
            }
        } else if (nextBlinkAtMs == 0L) {
            nextBlinkAtMs = now + blink.nextDelayMs()
        } else if (now >= nextBlinkAtMs) {
            showingAlt = true
            refreshFront()
            eyesClosedUntilMs = now + blink.closedMs
            // The second blink of a double blink never chains into a third.
            doubleBlinkPending = if (secondBlink) false else blink.isDouble()
        }
    }

    companion object {
        private const val TAG = "AvatarView"
        private const val IDLE_BASE = "asta_idle_base"
        private const val IDLE_BLINK = "asta_idle_blink"
        private const val HOP_DP = 8f
        private const val HOP_MS = 200L

        /** Foot anchor as a fraction of the avatar box height (brief 3.2: y 1120 of 1200). */
        const val FOOT_FRACTION = 1120f / 1200f

        /** Foot anchor (600/1200, 1120/1200) of the avatar box (design D4). */
        private const val FOOT_Y = 1120f / 1200f

        /** (base, partner) asset names per state; partner = blink or open mouth, null if static. */
        fun poseNames(state: AvatarState): Pair<String, String?> = when (state) {
            AvatarState.BOOT -> "asta_boot" to null
            AvatarState.IDLE -> IDLE_BASE to IDLE_BLINK
            AvatarState.LISTENING -> "asta_listen_base" to "asta_listen_blink"
            AvatarState.THINKING -> "asta_think_base" to "asta_think_blink"
            AvatarState.SPEAKING -> "asta_speak_closed" to "asta_speak_open"
            AvatarState.ERROR -> "asta_error_base" to "asta_error_blink"
            AvatarState.SLEEP -> "asta_sleep" to null
        }

        /**
         * Night filter, 4x5 row-major ColorMatrix: red = luminance x0.35; green and blue =
         * red x0.15 (red spectrum only, DESIGN-BRIEF night mode); alpha untouched.
         */
        fun nightMatrix(): FloatArray {
            val luma = AstaTheme.colors.nightAvatarLuma
            val gb = AstaTheme.colors.nightAvatarGreenBlue
            val r = luma * 0.299f
            val g = luma * 0.587f
            val b = luma * 0.114f
            return floatArrayOf(
                r, g, b, 0f, 0f,
                r * gb, g * gb, b * gb, 0f, 0f,
                r * gb, g * gb, b * gb, 0f, 0f,
                0f, 0f, 0f, 1f, 0f,
            )
        }
    }
}
