package ai.muse.gadgeteverywhere.asta.ui.settings

import ai.muse.gadgeteverywhere.R
import ai.muse.gadgeteverywhere.asta.layout.AstaLayout
import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.layout.Layout
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import ai.muse.gadgeteverywhere.asta.ui.AstaText
import ai.muse.gadgeteverywhere.asta.ui.Kit
import ai.muse.gadgeteverywhere.asta.ui.ScreenPage
import ai.muse.gadgeteverywhere.asta.ui.ViewKit
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Settings F (spec settings, DESIGN-BRIEF 2.4 F / 6.2 F). Landscape: master-detail (section list
 * in columns 1-4, detail in 5-12, both visible). Portrait: list, then the detail slides in from
 * the right (280 ms, decelerate) with "← <section>" back to the list. Rows 72 dp, labels 22 sp;
 * seen from close up, so the "near" text scale applies (DESIGN-BRIEF 2.6).
 *
 * Survives rotation through [AstaSession.ui]: open section, first visible row (per item, not
 * pixels) and the text being edited. Every change is written at once (sliders on finger up) and
 * reported through [Callbacks.onChanged] so Home applies it within a second.
 */
internal class SettingsScreen(
    private val ctx: Context,
    private val settings: AstaSettings,
    private val session: AstaSession,
    private val layout: AstaLayout,
    private val callbacks: Callbacks,
) : ScreenPage {

    interface Callbacks {
        fun onBack()
        fun openControlPanel()
        fun openFrame()
        fun onChanged()
        fun previewBrightness(day: Boolean, value: Float)
        fun applyOrientation()
    }

    private val c = AstaTheme.colors
    private val portrait = layout.kind == Layout.PORTRAIT
    private val handler = Handler(Looper.getMainLooper())
    private val interp = PathInterpolator(0f, 0f, 0f, 1f)
    private val root = FrameLayout(ctx).apply {
        setBackgroundColor(c.bgBase)
        isClickable = true
    }
    private val header = LinearLayout(ctx)
    private val headerTitle: TextView = Kit.text(ctx, AstaTheme.text.title, Fonts.semibold(ctx), c.textPrimary)
    private val masterScroll = ScrollView(ctx)
    private val master = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val detailScroll = ScrollView(ctx)
    private val detail = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private var sections: SettingsSections? = null
    private var started = false

    /** Open section; null = portrait list. */
    private var section: SettingsSection? = SettingsSection.fromKey(session.ui.settingsSection)

    override val view: View = root

    private val ticker = object : Runnable {
        override fun run() {
            sections?.tick()
            handler.postDelayed(this, TICK_MS)
        }
    }

    // Declared before init: renderDetail (called from init) passes it on.
    private val sectionCallbacks = object : SettingsSections.Host {
        override fun changed() = callbacks.onChanged()
        override fun accentChanged() {
            callbacks.onChanged()
            renderMaster()
            renderDetail(restoreScroll = false)
        }
        override fun nameChanged() {
            callbacks.onChanged()
            renderMaster()
            updateHeader()
            if (!portrait) (detail.getChildAt(0) as? TextView)?.text = settings.name
        }
        override fun previewBrightness(day: Boolean, value: Float) = callbacks.previewBrightness(day, value)
        override fun applyOrientation() = callbacks.applyOrientation()
        override fun openFrame() = callbacks.openFrame()
        override fun openControlPanel() = callbacks.openControlPanel()
    }

    init {
        if (!portrait && section == null) section = SettingsSection.ASTA
        buildFrame()
        renderMaster()
        renderDetail(restoreScroll = true)
        applyMode(animate = false)
    }

    // ------------------------------------------------------------------ frame

    private fun buildFrame() {
        val headerTop = (layout.bar.t - 16f).coerceAtLeast(0f)
        header.apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val pad = ViewKit.px(ctx, 12f)
            setPadding(pad, 0, ViewKit.px(ctx, 24f), 0)
            background = Kit.pressable(Kit.pill(ctx, 0), Kit.pill(ctx, c.bgSurface2))
            isClickable = true
            val icon = ImageView(ctx).apply {
                setImageResource(R.drawable.ic_chevron_left)
                setColorFilter(c.textPrimary)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val s = ViewKit.px(ctx, 28f)
            addView(icon, LinearLayout.LayoutParams(s, s).also { it.rightMargin = ViewKit.px(ctx, 8f) })
            addView(headerTitle)
            setOnClickListener { onHeaderBack() }
        }
        root.addView(header, FrameLayout.LayoutParams(-2, ViewKit.px(ctx, Kit.BUTTON_DP)).also {
            it.gravity = Gravity.TOP or Gravity.START
            it.leftMargin = ViewKit.px(ctx, layout.bar.l - 12f)
            it.topMargin = ViewKit.px(ctx, headerTop)
        })

        val bodyTop = headerTop + Kit.BUTTON_DP + 8f
        val bottomGap = layout.heightDp - layout.hintBottom.b
        masterScroll.isVerticalScrollBarEnabled = false
        masterScroll.addView(master, FrameLayout.LayoutParams(-1, -2))
        detailScroll.isVerticalScrollBarEnabled = false
        detailScroll.addView(detail, FrameLayout.LayoutParams(-1, -2))

        if (portrait) {
            root.addView(masterScroll, region(layout.bar.l, bodyTop, layout.bar.r, bottomGap))
            detailScroll.setBackgroundColor(c.bgBase)
            root.addView(detailScroll, region(layout.bar.l, bodyTop, layout.bar.r, bottomGap))
        } else {
            val colW = 46f
            val gutter = AstaTheme.grid.gutterDp.toFloat()
            val masterR = layout.bar.l + 4 * colW + 3 * gutter
            root.addView(masterScroll, region(layout.bar.l, bodyTop, masterR, bottomGap))
            root.addView(detailScroll, region(masterR + gutter, headerTop + 8f, layout.bar.r, bottomGap))
        }
    }

    private fun region(l: Float, t: Float, r: Float, bottomGap: Float) = FrameLayout.LayoutParams(-1, -1).also {
        it.leftMargin = ViewKit.px(ctx, l)
        it.rightMargin = ViewKit.px(ctx, layout.widthDp - r)
        it.topMargin = ViewKit.px(ctx, t)
        it.bottomMargin = ViewKit.px(ctx, bottomGap)
    }

    private fun sectionTitle(s: SettingsSection): String = when (s) {
        SettingsSection.ASTA -> settings.name
        SettingsSection.DISPLAY -> AstaText.SEC_DISPLAY
        SettingsSection.QUIET -> AstaText.SEC_QUIET
        SettingsSection.VOICE -> AstaText.SEC_VOICE
        SettingsSection.PRIVACY -> AstaText.SEC_PRIVACY
        SettingsSection.HEALTH -> AstaText.SEC_HEALTH
    }

    // ------------------------------------------------------------------ master list

    private fun renderMaster() {
        master.removeAllViews()
        val accent = Kit.accent(settings.accent)
        for (s in SettingsSection.values()) {
            val selected = !portrait && s == section
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = ViewKit.px(ctx, Kit.ROW_DP)
                val normal = if (selected) Kit.round(ctx, c.bgSurface2, 16f) else Kit.round(ctx, 0, 16f)
                background = Kit.pressable(normal, Kit.round(ctx, c.bgSurface2, 16f))
                isClickable = true
                contentDescription = sectionTitle(s)
                isSelected = selected
            }
            val marker = View(ctx).apply {
                background = Kit.pill(ctx, accent)
                visibility = if (selected) View.VISIBLE else View.INVISIBLE
            }
            row.addView(marker, LinearLayout.LayoutParams(ViewKit.px(ctx, 4f), ViewKit.px(ctx, 28f)).also {
                it.leftMargin = ViewKit.px(ctx, 8f)
                it.rightMargin = ViewKit.px(ctx, 12f)
            })
            val label = Kit.text(ctx, AstaTheme.text.body, if (selected) Fonts.semibold(ctx) else Fonts.regular(ctx),
                if (selected || portrait) c.textPrimary else c.textSecondary).apply { text = sectionTitle(s) }
            row.addView(label, LinearLayout.LayoutParams(0, -2, 1f))
            if (portrait) {
                val chev = ImageView(ctx).apply {
                    setImageResource(R.drawable.ic_chevron_right)
                    setColorFilter(c.textTertiary)
                }
                val sz = ViewKit.px(ctx, 24f)
                row.addView(chev, LinearLayout.LayoutParams(sz, sz).also { it.rightMargin = ViewKit.px(ctx, 8f) })
            }
            row.setOnClickListener { open(s) }
            master.addView(row, LinearLayout.LayoutParams(-1, -2).also {
                if (!portrait) it.bottomMargin = ViewKit.px(ctx, 4f)
            })
            if (portrait) master.addView(SettingsSections.divider(ctx))
        }
    }

    private fun open(s: SettingsSection) {
        val changed = s != section
        section = s
        session.ui = session.ui.copy(
            settingsSection = s.key,
            scrollIndex = session.ui.scrollIndex + (AstaScreen.SETTINGS to 0),
        )
        if (portrait) {
            renderDetail(restoreScroll = false)
            applyMode(animate = true)
        } else if (changed) {
            renderMaster()
            renderDetail(restoreScroll = false)
        }
    }

    // ------------------------------------------------------------------ detail

    private fun renderDetail(restoreScroll: Boolean) {
        sections?.release()
        sections = null
        detail.removeAllViews()
        val s = section ?: return
        if (!portrait) {
            detail.addView(Kit.text(ctx, AstaTheme.text.title, Fonts.semibold(ctx), c.textPrimary).apply {
                text = sectionTitle(s)
            }, LinearLayout.LayoutParams(-1, -2).also { it.bottomMargin = ViewKit.px(ctx, 8f) })
        }
        val built = SettingsSections(ctx, settings, session, portrait, sectionCallbacks)
        built.build(s, detail)
        sections = built
        if (started) built.start()
        detailScroll.scrollTo(0, 0)
        if (restoreScroll) {
            val index = session.ui.scrollIndex[AstaScreen.SETTINGS] ?: 0
            if (index > 0) detailScroll.post {
                val child = detail.getChildAt(index.coerceAtMost(detail.childCount - 1))
                if (child != null) detailScroll.scrollTo(0, child.top)
            }
        }
    }

    /** Portrait: list or detail; landscape: both always. */
    private fun applyMode(animate: Boolean) {
        updateHeader()
        if (!portrait) {
            masterScroll.visibility = View.VISIBLE
            detailScroll.visibility = View.VISIBLE
            return
        }
        val showDetail = section != null
        val width = (root.width.takeIf { it > 0 } ?: ctx.resources.displayMetrics.widthPixels).toFloat()
        detailScroll.animate().cancel()
        if (showDetail) {
            detailScroll.visibility = View.VISIBLE
            if (animate) {
                detailScroll.translationX = width
                detailScroll.animate().translationX(0f).setDuration(AstaTheme.motion.screenSlideMs.toLong())
                    .setInterpolator(interp).withEndAction { masterScroll.visibility = View.INVISIBLE }.start()
            } else {
                detailScroll.translationX = 0f
                masterScroll.visibility = View.INVISIBLE
            }
        } else {
            masterScroll.visibility = View.VISIBLE
            if (animate) {
                detailScroll.animate().translationX(width).setDuration(AstaTheme.motion.screenSlideMs.toLong())
                    .setInterpolator(interp).withEndAction {
                        if (section == null) {
                            detailScroll.visibility = View.GONE
                            sections?.release()
                            sections = null
                            detail.removeAllViews()
                        }
                    }.start()
            } else {
                detailScroll.visibility = View.GONE
            }
        }
    }

    private fun updateHeader() {
        val s = section
        val title = if (portrait && s != null) sectionTitle(s) else AstaText.SETTINGS
        headerTitle.text = title
        header.contentDescription = "${AstaText.BACK}: $title"
    }

    private fun onHeaderBack() {
        if (portrait && section != null) {
            saveScroll()
            section = null
            session.ui = session.ui.copy(settingsSection = null)
            applyMode(animate = true)
        } else {
            callbacks.onBack()
        }
    }

    private fun saveScroll() {
        if (section == null) return
        val y = detailScroll.scrollY
        var index = 0
        for (i in 0 until detail.childCount) {
            if (detail.getChildAt(i).bottom > y) {
                index = i
                break
            }
        }
        session.ui = session.ui.copy(scrollIndex = session.ui.scrollIndex + (AstaScreen.SETTINGS to index))
    }

    // ------------------------------------------------------------------ ScreenPage

    override fun start() {
        if (started) return
        started = true
        sections?.start()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun stop() {
        started = false
        handler.removeCallbacks(ticker)
        sections?.stop()
    }

    override fun release() {
        saveScroll()
        stop()
        detailScroll.animate().cancel()
        sections?.release()
        sections = null
    }

    internal val openSection: SettingsSection? get() = section
    internal val isDetailVisible: Boolean get() = detailScroll.visibility == View.VISIBLE
    internal val isMasterVisible: Boolean get() = masterScroll.visibility == View.VISIBLE
    internal val sectionsForTest: SettingsSections? get() = sections

    companion object {
        const val TICK_MS = 5_000L
    }
}

enum class SettingsSection(val key: String) {
    ASTA("asta"), DISPLAY("display"), QUIET("quiet"), VOICE("voice"), PRIVACY("privacy"), HEALTH("health");

    companion object {
        fun fromKey(key: String?): SettingsSection? = values().firstOrNull { it.key == key }
    }
}
