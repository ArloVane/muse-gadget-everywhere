package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.settings.AppSettingsStore
import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager

/**
 * Launcher activity of Asta. A thin host: every decision lives in [HomeController] and the
 * app-lifetime [AstaSession]. Rotation is handled in-process (manifest `configChanges`), so the
 * Activity is not recreated; [onConfigurationChanged] rebuilds the view tree instead.
 *
 * Lifecycle contract: controller.start in onStart, stop in onStop, release in onDestroy.
 * Hooks left for later tasks: screen host / navigation (14, 16), overlays (15), full rotation
 * polish and orientation lock (17), glance watcher (13) - all through [controller].
 */
class HomeActivity : Activity() {

    internal lateinit var controller: HomeController
        private set

    private var lastInsets: WindowInsets? = null
    private var lastKey: BuildKey? = null

    /** What a built tree depends on; identical key = nothing to rebuild. */
    private data class BuildKey(
        val widthPx: Int,
        val heightPx: Int,
        val cutoutL: Float, val cutoutT: Float, val cutoutR: Float, val cutoutB: Float,
        val gestureBottom: Float,
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setUpEdgeToEdge()

        val settings = AstaSession.settings ?: AstaSettings(AppSettingsStore(applicationContext))
        controller = HomeController(this, settings, AstaSession)
        setContentView(controller.rootView)
        controller.rootView.setOnApplyWindowInsetsListener { _, insets ->
            lastInsets = insets
            applyInsets(insets, resources.configuration)
            insets
        }
    }

    override fun onStart() {
        super.onStart()
        if (!controller.isBuilt) {
            // Insets normally arrive through the listener; without them (first frame, odd ROMs)
            // build with none now and let the listener correct it. Never leave a black screen.
            // WindowInsets.Builder is API 29+ (minSdk 24): null = build without insets.
            val insets = lastInsets ?: controller.rootView.rootWindowInsets
            applyInsets(insets, resources.configuration)
        }
        controller.start()
    }

    override fun onStop() {
        controller.stop()
        super.onStop()
    }

    override fun onDestroy() {
        controller.release()
        super.onDestroy()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // The insets listener may not fire on a rotation without cutout, so rebuild here with the
        // latest known insets; a later (corrected) dispatch rebuilds again only if they differ.
        val insets = controller.rootView.rootWindowInsets ?: lastInsets
        applyInsets(insets, newConfig)
        controller.rootView.requestApplyInsets()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    override fun onResume() {
        super.onResume()
        controller.onResumed()
        AstaSession.cardHost = controller.cardHost
    }

    override fun onPause() {
        if (AstaSession.cardHost === controller.cardHost) AstaSession.cardHost = null
        controller.onPaused()
        super.onPause()
    }

    private var gestureCancelled = false

    /**
     * Every touch: note the interaction (quiet-hours exemption, dimming, auto-return), then let
     * the root gesture detector look at it. Once a swipe navigated, the children get one
     * ACTION_CANCEL and the rest of that gesture is swallowed (no stray taps or long presses).
     */
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (ev.actionMasked == MotionEvent.ACTION_DOWN) {
            gestureCancelled = false
            controller.onUserTouch()
        }
        if (controller.interceptTouch(ev)) {
            if (!gestureCancelled) {
                gestureCancelled = true
                val cancel = MotionEvent.obtain(ev)
                cancel.action = MotionEvent.ACTION_CANCEL
                super.dispatchTouchEvent(cancel)
                cancel.recycle()
            }
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == HomeController.REQ_MIC) controller.onMicPermissionResult()
    }

    /** Back never closes the launcher: screens go home, Frame goes back to Settings. */
    @Deprecated("Deprecated in Android 13; still delivered without enableOnBackInvokedCallback")
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        controller.onBack()
    }

    // ------------------------------------------------------------------ internals

    private fun applyInsets(insets: WindowInsets?, config: Configuration) {
        val density = resources.displayMetrics.density
        val dm = resources.displayMetrics
        val cutout = InsetsReader.cutout(insets, density)
        val gestures = InsetsReader.gestures(insets, density)
        val key = BuildKey(
            dm.widthPixels, dm.heightPixels,
            cutout.left, cutout.top, cutout.right, cutout.bottom, gestures.bottom,
        )
        if (controller.isBuilt && key == lastKey) return
        val rebuild = controller.isBuilt
        lastKey = key
        if (rebuild) controller.rebuild(config, insets) else controller.build(config, insets)
    }

    /** Edge-to-edge: forced by targetSdk 35; set explicitly so older SDKs behave the same. */
    @Suppress("DEPRECATION")
    private fun setUpEdgeToEdge() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        }
        if (Build.VERSION.SDK_INT >= 28) {
            // Draw under the cutout in every orientation; HomeController keeps content out of it.
            window.attributes = window.attributes.also {
                it.layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }
        }
    }

    /** Gadget display: system bars hidden, shown transiently on an edge swipe. */
    @Suppress("DEPRECATION")
    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.let {
                it.hide(WindowInsets.Type.systemBars())
                it.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }
    }
}
