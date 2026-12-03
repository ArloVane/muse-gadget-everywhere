package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.TimeoutKind
import ai.muse.gadgeteverywhere.asta.layout.Insets
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.session.MainPoster
import ai.muse.gadgeteverywhere.asta.session.TimerPort
import ai.muse.gadgeteverywhere.asta.ui.HomeActivity
import ai.muse.gadgeteverywhere.asta.ui.HomeController
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry

/** Shared helpers for the UI instrumentation tests (tasks 14-17). */
object UiTestKit {
    val zero = Insets(0f, 0f, 0f, 0f)

    /** Timers the test fires by hand (no 2 s boot, no 8 s error wait). */
    class Timers : TimerPort {
        val pending = LinkedHashMap<TimeoutKind, () -> Unit>()
        override fun schedule(kind: TimeoutKind, delayMs: Long, action: () -> Unit) { pending[kind] = action }
        override fun cancel(kind: TimeoutKind) { pending.remove(kind) }
        fun fire(kind: TimeoutKind) {
            val a = pending.remove(kind) ?: return
            onMain { a() }
        }
    }

    fun onMain(block: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

    /** Fresh session in IDLE and connected, with hand-fired timers. Call [restoreSession] after. */
    fun sessionAtIdle(): Timers {
        val t = Timers()
        onMain {
            AstaSession.resetForTest()
            AstaSession.initCore(t, MainPoster { block ->
                if (Looper.myLooper() === Looper.getMainLooper()) block() else Handler(Looper.getMainLooper()).post(block)
            })
            AstaSession.onConnection(true)
        }
        t.fire(TimeoutKind.BOOT)
        return t
    }

    fun restoreSession() {
        onMain {
            AstaSession.resetForTest()
            AstaSession.init(InstrumentationRegistry.getInstrumentation().targetContext)
        }
    }

    /** Launches Home and rebuilds it at an exact size so geometry does not depend on the device. */
    fun launchAt(widthDp: Float, heightDp: Float): ActivityScenario<HomeActivity> {
        val sc = ActivityScenario.launch(HomeActivity::class.java)
        sc.onActivity { act ->
            act.controller.detachAll()
            act.controller.buildFor(widthDp, heightDp, zero, zero)
        }
        return sc
    }

    fun controller(sc: ActivityScenario<HomeActivity>): HomeController {
        var c: HomeController? = null
        sc.onActivity { c = it.controller }
        return c!!
    }

    fun dp(v: View): Float = v.height / v.resources.displayMetrics.density

    fun allViews(root: View, out: MutableList<View> = ArrayList()): List<View> {
        out += root
        if (root is ViewGroup) for (i in 0 until root.childCount) allViews(root.getChildAt(i), out)
        return out
    }

    fun findText(root: View, text: String): TextView? =
        allViews(root).filterIsInstance<TextView>().firstOrNull { it.text.toString() == text }

    fun findByDescription(root: View, desc: String): View? =
        allViews(root).firstOrNull { it.contentDescription?.toString() == desc }

    fun shown(v: View): Boolean {
        var cur: View? = v
        while (cur != null) {
            if (cur.visibility != View.VISIBLE) return false
            cur = cur.parent as? View
        }
        return true
    }

    fun settle(ms: Long = 450L) {
        Thread.sleep(ms)
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
    }
}
