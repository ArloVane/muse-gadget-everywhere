package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.AvatarAssets
import ai.muse.gadgeteverywhere.asta.avatar.AvatarView
import ai.muse.gadgeteverywhere.asta.data.GlanceContent
import ai.muse.gadgeteverywhere.asta.data.Urgency
import ai.muse.gadgeteverywhere.asta.layout.Insets
import ai.muse.gadgeteverywhere.asta.layout.Layout
import ai.muse.gadgeteverywhere.asta.layout.LayoutSpec
import ai.muse.gadgeteverywhere.asta.settings.AppSettingsStore
import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.ui.ClockView
import ai.muse.gadgeteverywhere.asta.ui.HomeActivity
import ai.muse.gadgeteverywhere.asta.ui.HomeLayoutLandscape
import ai.muse.gadgeteverywhere.asta.ui.HomeLayoutPortrait
import ai.muse.gadgeteverywhere.asta.ui.HomeViews
import ai.muse.gadgeteverywhere.asta.ui.StatusBar
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Home layout checks (Tugas 12). Geometry tests build the real [HomeViews] + orientation object in
 * a stand-alone root of exact size (independent of the physical screen); the night test and the
 * launcher test use the real activity / package manager. Assertions run off the main thread:
 * only view mutation goes through [onMain].
 */
@RunWith(AndroidJUnit4::class)
class HomeLayoutTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val ctx: Context = instrumentation.targetContext
    private val density = ctx.resources.displayMetrics.density
    private val zero = Insets(0f, 0f, 0f, 0f)

    private class Built(val root: FrameLayout, val v: HomeViews, val wDp: Float, val hDp: Float)

    private fun onMain(block: () -> Unit) = instrumentation.runOnMainSync { block() }

    private fun px(dp: Float) = Math.round(dp * density)

    private fun build(wDp: Float, hDp: Float, cutout: Insets = zero): Built {
        var out: Built? = null
        onMain {
            val layout = LayoutSpec.compute(wDp, hDp, cutout, zero)
            val loader: (String) -> Bitmap = { throw java.io.IOException("unused in layout tests") }
            val avatar = AvatarView(ctx, AvatarAssets.newCache(loader), loader)
            val v = HomeViews(ctx, layout, avatar)
            if (layout.kind == Layout.PORTRAIT) HomeLayoutPortrait.arrange(v) else HomeLayoutLandscape.arrange(v)
            val root = FrameLayout(ctx)
            v.assemble(root)
            v.avatar.layoutParams = v.avatarParams(false)
            val b = Built(root, v, wDp, hDp)
            relayout(b)
            out = b
        }
        return out!!
    }

    private fun relayout(b: Built) {
        val w = px(b.wDp)
        val h = px(b.hDp)
        b.root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        b.root.layout(0, 0, w, h)
    }

    /** Rect of [view] in [root] coordinates, in dp (translation ignored). */
    private fun rectDp(view: View, root: View): FloatArray {
        var l = 0
        var t = 0
        var cur: View = view
        while (cur !== root) {
            l += cur.left
            t += cur.top
            cur = cur.parent as View
        }
        return floatArrayOf(l / density, t / density, (l + view.width) / density, (t + view.height) / density)
    }

    private fun visible(view: View, root: View): Boolean {
        var cur: View = view
        while (true) {
            if (cur.visibility != View.VISIBLE) return false
            if (cur === root) return true
            cur = cur.parent as? View ?: return false
        }
    }

    private fun textViews(group: View, out: MutableList<TextView> = ArrayList()): List<TextView> {
        if (group is TextView) out.add(group)
        if (group is ViewGroup) for (i in 0 until group.childCount) textViews(group.getChildAt(i), out)
        return out
    }

    private fun glance(text: String = "Rapat tim 15:30") =
        GlanceContent(text, "Ruang 2", "schedule", Urgency.U0, null, null)

    private fun containedIn(r: FloatArray, l: Float, t: Float, rr: Float, b: Float, tol: Float = 1f) =
        r[0] >= l - tol && r[1] >= t - tol && r[2] <= rr + tol && r[3] <= b + tol

    @Test
    fun home_landscape_hierarchy() {
        val b = build(817f, 393f)
        onMain {
            b.v.statusBar.setIndicator(StatusBar.Kind.NAME, "Asta")
            b.v.clock.setClockText("07:45")
            b.v.date.text = "Kamis, 4 Des"
            b.v.glance.bind(glance())
            relayout(b)
        }
        val l = b.v.layout
        assertEquals(Layout.LANDSCAPE, l.kind)
        val stage = l.stage
        assertEquals("stage = columns 1-7", 7 * 46f + 6 * 16f, stage.r - stage.l, 0.5f)
        val av = rectDp(b.v.avatar, b.root)
        assertTrue("avatar inside columns 1-7: ${av.toList()}", containedIn(av, stage.l, stage.t, stage.r, stage.b))
        val rail = l.rail!!
        val clock = rectDp(b.v.clock, b.root)
        assertTrue("clock in rail: ${clock.toList()}", containedIn(clock, rail.l, rail.t, rail.r, rail.b))
        assertTrue("avatar and rail do not overlap", av[2] <= rail.l + 1f)

        val zones = listOfNotNull(l.bar, l.rail, l.hintTop, l.hintBottom)
        for (tv in textViews(b.root).filter { visible(it, b.root) }) {
            val r = rectDp(tv, b.root)
            assertTrue(
                "TextView '${tv.text}' outside bar/rail/hints: ${r.toList()}",
                zones.any { containedIn(r, it.l, it.t, it.r, it.b) },
            )
        }
    }

    @Test
    fun home_portrait_stack_order() {
        val b = build(393f, 852f)
        onMain {
            b.v.glance.bind(glance())
            relayout(b)
        }
        val av = rectDp(b.v.avatar, b.root)
        val clock = rectDp(b.v.clock, b.root)
        val date = rectDp(b.v.date, b.root)
        val gl = rectDp(b.v.glance, b.root)
        assertTrue("avatar.y < clock.y", av[1] < clock[1])
        assertTrue("clock.y < date.y", clock[1] < date[1])
        assertTrue("date.y < glance.y", date[1] < gl[1])
        assertTrue("avatar above clock without overlap", av[3] <= clock[1] + 1f)
    }

    @Test
    fun glance_hidden_when_empty() {
        val b = build(393f, 852f)
        onMain { b.v.glance.bind(null) }
        assertEquals(View.GONE, b.v.glance.visibility)
        onMain { b.v.glance.bind(glance()) }
        assertEquals(View.VISIBLE, b.v.glance.visibility)
        onMain { b.v.glance.bind(null) }
        assertEquals(View.GONE, b.v.glance.visibility)
    }

    @Test
    fun avatar_does_not_move_when_glance_toggles() {
        val b = build(393f, 852f)
        onMain { b.v.glance.bind(null); relayout(b) }
        val avEmpty = rectDp(b.v.avatar, b.root).toList()
        val clockEmpty = rectDp(b.v.clock, b.root).toList()
        val dateEmpty = rectDp(b.v.date, b.root).toList()
        onMain { b.v.glance.bind(glance()); relayout(b) }
        assertEquals(avEmpty, rectDp(b.v.avatar, b.root).toList())
        assertEquals(clockEmpty, rectDp(b.v.clock, b.root).toList())
        assertEquals(dateEmpty, rectDp(b.v.date, b.root).toList())
        onMain { b.v.glance.bind(null); relayout(b) }
        assertEquals(avEmpty, rectDp(b.v.avatar, b.root).toList())
    }

    @Test
    fun night_layout_only_red_elements() {
        val settings = AstaSettings(AppSettingsStore(ctx))
        val oldClockOff = settings.clockOffAtNight
        settings.clockOffAtNight = false // else the night clock may be hidden by the schedule
        val colors = ArrayList<Int>()
        val texts = ArrayList<String>()
        var bg: Int? = null
        var bgIsColor = false
        try {
            ActivityScenario.launch(HomeActivity::class.java).use { sc ->
                sc.onActivity { act ->
                    val c = act.controller
                    c.detachAll()
                    c.buildFor(393f, 852f, zero, zero)
                    c.setNightProgressForTest(1f)
                    for (tv in textViews(c.rootView).filter { visible(it, c.rootView) }) {
                        colors.add(tv.currentTextColor)
                        texts.add(tv.text.toString())
                    }
                    val d = c.rootView.background
                    bgIsColor = d is ColorDrawable
                    if (d is ColorDrawable) bg = d.color
                }
            }
        } finally {
            settings.clockOffAtNight = oldClockOff
        }
        assertTrue("night shows at least the clock", colors.isNotEmpty())
        val allowed = setOf(AstaTheme.colors.nightClock, AstaTheme.colors.nightSecondary)
        assertEquals(0xFFA3261C.toInt(), AstaTheme.colors.nightClock)
        assertEquals(0xFF5C1711.toInt(), AstaTheme.colors.nightSecondary)
        colors.forEachIndexed { i, col ->
            assertTrue("text '${texts[i]}' has non-night colour ${Integer.toHexString(col)}", col in allowed)
        }
        assertTrue("root background is a plain colour", bgIsColor)
        assertEquals(0xFF000000.toInt(), bg)
    }

    @Test
    fun clock_not_clipped_portrait_night() {
        val b = build(393f, 852f)
        onMain {
            b.v.nightClock.setClockText("23\n59")
            relayout(b)
        }
        assertEquals("two lines", 2, b.v.nightClock.lineCount)
        val r = Rect()
        assertTrue("night clock has a visible area", b.v.nightClock.getGlobalVisibleRect(r))
        assertEquals("not clipped horizontally", b.v.nightClock.width, r.width())
        assertEquals("not clipped vertically", b.v.nightClock.height, r.height())
    }

    @Test
    fun privacy_indicator_not_in_cutout_band() {
        val portrait = build(393f, 852f, Insets(0f, 48f, 0f, 0f))
        onMain {
            portrait.v.privacy.setMic(true)
            relayout(portrait)
        }
        val p = rectDp(portrait.v.privacy, portrait.root)
        assertTrue("portrait: below the cutout band (top=${p[1]})", p[1] >= 48f - 0.5f)

        val land = build(817f, 393f, Insets(48f, 0f, 0f, 0f))
        onMain {
            land.v.privacy.setCamera(true)
            relayout(land)
        }
        val q = rectDp(land.v.privacy, land.root)
        assertTrue("landscape: right of the cutout band (left=${q[0]})", q[0] >= 48f - 0.5f)
        assertEquals(View.VISIBLE, land.v.privacy.visibility)
    }

    @Test
    fun clock_tnum_stable_width() {
        var a = 0f
        var b = 0f
        var c = 0f
        onMain {
            val clock = ClockView(ctx)
            clock.configure(AstaTheme.text.clockHome, AstaTheme.colors.textPrimary, 0)
            a = clock.paint.measureText("11:11")
            b = clock.paint.measureText("07:45")
            c = clock.paint.measureText("00:00")
        }
        assertTrue("measured something", a > 0f)
        assertEquals("11:11 vs 07:45", a, b, 0.01f)
        assertEquals("11:11 vs 00:00", a, c, 0.01f)
    }

    @Test
    fun launcher_is_home() {
        val pm = ctx.packageManager
        val home = "ai.muse.gadgeteverywhere.asta.ui.HomeActivity"
        for (category in listOf(Intent.CATEGORY_LAUNCHER, Intent.CATEGORY_LEANBACK_LAUNCHER)) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category).setPackage(ctx.packageName)
            val names = pm.queryIntentActivities(intent, 0).map { it.activityInfo.name }
            assertEquals("$category entries: $names", listOf(home), names)
        }
        assertNotNull(pm.getLaunchIntentForPackage(ctx.packageName))
        assertEquals(home, pm.getLaunchIntentForPackage(ctx.packageName)!!.component!!.className)
    }

    @Test
    fun long_name_ellipsized() {
        val longName = "WWWWWWWWWWWWWWWW" // 16 wide characters
        for ((w, h) in listOf(393f to 852f, 817f to 393f)) {
            val shortB = build(w, h)
            onMain { shortB.v.statusBar.setIndicator(StatusBar.Kind.NAME, "Asta"); relayout(shortB) }
            val b = build(w, h)
            onMain { b.v.statusBar.setIndicator(StatusBar.Kind.NAME, longName); relayout(b) }

            val bar = rectDp(b.v.statusBar, b.root)
            val shortBar = rectDp(shortB.v.statusBar, shortB.root)
            assertEquals("bar unchanged ($w)", shortBar.toList(), bar.toList())
            val label = b.v.statusBar.labelView
            assertEquals("single line ($w)", 1, label.lineCount)
            val lr = rectDp(label, b.root)
            val barL = b.v.layout.bar
            val centreLimit = barL.l + (barL.r - barL.l) / 2f - HomeViews.HINT_CENTER_HALF_DP
            assertTrue("label stays left of the Inbox hint ($w): right=${lr[2]} limit=$centreLimit", lr[2] <= centreLimit + 1f)
            if (w < h) {
                assertTrue("portrait label is ellipsized", label.layout.getEllipsisCount(0) > 0)
            }
            assertFalse("clock still present ($w)", rectDp(b.v.clock, b.root).isEmpty())
            assertEquals("clock unchanged ($w)", rectDp(shortB.v.clock, shortB.root).toList(), rectDp(b.v.clock, b.root).toList())
            assertEquals("avatar unchanged ($w)", rectDp(shortB.v.avatar, shortB.root).toList(), rectDp(b.v.avatar, b.root).toList())
        }
    }
}
