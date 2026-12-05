package ai.muse.gadgeteverywhere.asta.ui.settings

import ai.muse.gadgeteverywhere.R
import ai.muse.gadgeteverywhere.asta.data.ManualRange
import ai.muse.gadgeteverywhere.asta.data.QuietHoursResolver
import ai.muse.gadgeteverywhere.asta.data.QuietSource
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.settings.Accent
import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import ai.muse.gadgeteverywhere.asta.settings.NightSetting
import ai.muse.gadgeteverywhere.asta.settings.OrientationMode
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import ai.muse.gadgeteverywhere.asta.ui.AstaText
import ai.muse.gadgeteverywhere.asta.ui.HomeText
import ai.muse.gadgeteverywhere.asta.ui.Kit
import ai.muse.gadgeteverywhere.asta.ui.ViewKit
import android.content.Context
import android.graphics.drawable.StateListDrawable
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Rows of one Settings section (spec settings). Built into the detail column by [SettingsScreen];
 * one instance per rendered section. Landscape puts compact controls beside their label; long
 * controls (text fields, day pills, preview) and, in portrait, sliders and chip rows sit under
 * their label (DESIGN-BRIEF 6.2 F: label above the slider in portrait).
 */
internal class SettingsSections(
    private val ctx: Context,
    private val settings: AstaSettings,
    private val session: AstaSession,
    private val portrait: Boolean,
    private val host: Host,
) {
    interface Host {
        fun changed()
        fun accentChanged()
        fun nameChanged()
        fun previewBrightness(day: Boolean, value: Float)
        fun applyOrientation()
        fun openFrame()
        fun openControlPanel()
    }

    private val c = AstaTheme.colors
    private val accent = Kit.accent(settings.accent)
    private val accentContainer = Kit.accentContainer(settings.accent)
    private var preview: AvatarPreview? = null
    private var healthRows: List<Pair<View, TextView>> = emptyList()
    private var quietStatus: Pair<View, TextView>? = null
    private var voiceRows: List<Pair<View, TextView>> = emptyList()
    private var current: SettingsSection? = null

    internal val previewForTest: AvatarPreview? get() = preview

    fun build(section: SettingsSection, into: LinearLayout) {
        current = section
        when (section) {
            SettingsSection.ASTA -> buildAsta(into)
            SettingsSection.DISPLAY -> buildDisplay(into)
            SettingsSection.QUIET -> buildQuiet(into)
            SettingsSection.VOICE -> buildVoice(into)
            SettingsSection.PRIVACY -> buildPrivacy(into)
            SettingsSection.HEALTH -> buildHealth(into)
        }
    }

    fun start() {
        preview?.start()
        tick()
    }

    fun stop() {
        preview?.stop()
    }

    fun release() {
        preview?.stop()
        preview = null
    }

    /** Every 5 s while Settings is shown: health values and the Jam Tenang status. */
    fun tick() {
        when (current) {
            SettingsSection.HEALTH -> refreshHealth()
            SettingsSection.QUIET -> refreshQuietStatus()
            SettingsSection.VOICE -> refreshVoiceStatus()
            else -> Unit
        }
    }

    // ------------------------------------------------------------------ sections

    private fun buildAsta(into: LinearLayout) {
        // Nickname: 1-16 characters, blank rejected (old name kept).
        val error = Kit.text(ctx, AstaTheme.text.meta, Fonts.regular(ctx), c.u2Line, maxLines = 2).apply {
            text = AstaText.NAME_REJECTED
            visibility = View.GONE
        }
        val name = field(KEY_NAME, settings.name, 32, AstaText.NAME)
        val saveName = Kit.primaryButton(ctx, AstaText.SAVE, accent)
        fun commitName() {
            if (settings.setName(name.text.toString())) {
                error.visibility = View.GONE
                dropBuffer(KEY_NAME)
                name.setText(settings.name)
                hideKeyboard(name)
                host.nameChanged()
            } else {
                error.visibility = View.VISIBLE
            }
        }
        saveName.setOnClickListener { commitName() }
        name.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_DONE) { commitName(); true } else false
        }
        val nameLine = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(name, LinearLayout.LayoutParams(0, ViewKit.px(ctx, Kit.BUTTON_DP), 1f))
            addView(saveName, LinearLayout.LayoutParams(-2, ViewKit.px(ctx, Kit.BUTTON_DP)).also {
                it.leftMargin = ViewKit.px(ctx, 12f)
            })
        }
        val nameBlock = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(nameLine)
            addView(error, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = ViewKit.px(ctx, 8f) })
        }
        into.addView(stacked(AstaText.NAME, null, nameBlock))
        into.addView(divider(ctx))

        val accents = listOf(Accent.GOLD to AstaText.ACCENT_GOLD, Accent.GREEN to AstaText.ACCENT_GREEN, Accent.RED to AstaText.ACCENT_RED)
        val swatches = listOf(c.accentGold, c.accentGreen, c.accentRed)
        val accentChips = ChoiceGroup(ctx, accents, settings.accent, accent, accentContainer, swatches) {
            settings.accent = it
            host.accentChanged()
        }
        into.addView(if (portrait) stacked(AstaText.ACCENT, null, accentChips) else row(AstaText.ACCENT, null, accentChips))
        into.addView(divider(ctx))

        val clock = ChoiceGroup(ctx, listOf(true to AstaText.CLOCK_24, false to AstaText.CLOCK_12), settings.clock24, accent, accentContainer) {
            settings.clock24 = it
            host.changed()
        }
        into.addView(row(AstaText.CLOCK_FORMAT, null, clock))
        into.addView(divider(ctx))

        // Manual glance text (<= 80 characters, may be cleared).
        val glance = field(KEY_GLANCE, settings.glanceText, GLANCE_MAX, AstaText.GLANCE_HINT)
        val save = Kit.primaryButton(ctx, AstaText.SAVE, accent)
        val clear = Kit.secondaryButton(ctx, AstaText.CLEAR)
        save.setOnClickListener {
            settings.glanceText = glance.text.toString().trim()
            dropBuffer(KEY_GLANCE)
            hideKeyboard(glance)
            host.changed()
        }
        clear.setOnClickListener {
            glance.setText("")
            settings.glanceText = ""
            dropBuffer(KEY_GLANCE)
            hideKeyboard(glance)
            host.changed()
        }
        val buttons = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(save, LinearLayout.LayoutParams(-2, ViewKit.px(ctx, Kit.BUTTON_DP)))
            addView(clear, LinearLayout.LayoutParams(-2, ViewKit.px(ctx, Kit.BUTTON_DP)).also {
                it.leftMargin = ViewKit.px(ctx, 12f)
            })
        }
        val glanceBlock = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(glance, LinearLayout.LayoutParams(-1, ViewKit.px(ctx, Kit.BUTTON_DP)))
            addView(buttons, LinearLayout.LayoutParams(-2, -2).also { it.topMargin = ViewKit.px(ctx, 12f) })
        }
        into.addView(stacked(AstaText.GLANCE_TEXT, AstaText.GLANCE_HINT, glanceBlock))
        into.addView(divider(ctx))

        into.addView(navRow(AstaText.FRAME_ROW, null) { host.openFrame() })
        into.addView(divider(ctx))
        into.addView(navRow(AstaText.CONTROL_PANEL, AstaText.CONTROL_PANEL_META) { host.openControlPanel() })
        into.addView(divider(ctx))
        into.addView(row(AstaText.ABOUT, aboutText(), null))
    }

    private fun buildDisplay(into: LinearLayout) {
        into.addView(sliderRow(AstaText.BRIGHT_DAY, settings.brightnessDay, day = true))
        into.addView(divider(ctx))
        into.addView(sliderRow(AstaText.BRIGHT_NIGHT, settings.brightnessNight, day = false))
        into.addView(divider(ctx))

        val night = Dropdown(ctx, listOf(
            NightSetting.AUTO to AstaText.NIGHT_AUTO, NightSetting.ALWAYS to AstaText.NIGHT_ALWAYS, NightSetting.OFF to AstaText.NIGHT_OFF,
        ), settings.nightMode, accent) {
            settings.nightMode = it
            host.changed()
        }
        into.addView(row(AstaText.NIGHT_MODE, null, night))
        into.addView(divider(ctx))

        val sw = AstaSwitch(ctx, accent).apply { checked = settings.clockOffAtNight }
        val clockOff = row(AstaText.CLOCK_OFF_NIGHT, AstaText.CLOCK_OFF_NIGHT_META, sw)
        clockOff.isClickable = true
        clockOff.background = rowPress()
        clockOff.setOnClickListener {
            sw.checked = !sw.checked
            settings.clockOffAtNight = sw.checked
            host.changed()
        }
        into.addView(clockOff)
        into.addView(divider(ctx))

        val fps = ChoiceGroup(ctx, listOf(15 to "15", 30 to "30"), settings.idleFps, accent, accentContainer) {
            settings.idleFps = it
            host.changed()
        }
        into.addView(row(AstaText.IDLE_FPS, null, fps))
        into.addView(divider(ctx))

        // Exactly three choices (spec settings, K11).
        val orientation = Dropdown(ctx, listOf(
            OrientationMode.AUTO to AstaText.ORIENT_AUTO,
            OrientationMode.LOCK_LANDSCAPE to AstaText.ORIENT_LANDSCAPE,
            OrientationMode.LOCK_PORTRAIT to AstaText.ORIENT_PORTRAIT,
        ), settings.orientation, accent) {
            settings.orientation = it
            host.applyOrientation()
        }
        into.addView(row(AstaText.ORIENTATION, null, orientation))
        into.addView(divider(ctx))

        val p = AvatarPreview(ctx, accent, accentContainer)
        preview = p
        into.addView(stacked(AstaText.PREVIEW, AstaText.PREVIEW_META, p))
    }

    private fun buildQuiet(into: LinearLayout) {
        val sw = AstaSwitch(ctx, accent).apply { checked = settings.quietFollowDynamic }
        val follow = row(AstaText.QUIET_FOLLOW, AstaText.QUIET_FOLLOW_META, sw)
        follow.isClickable = true
        follow.background = rowPress()
        follow.setOnClickListener {
            sw.checked = !sw.checked
            settings.quietFollowDynamic = sw.checked
            host.changed()
            refreshQuietStatus()
        }
        into.addView(follow)
        into.addView(divider(ctx))

        val fmt: (Int) -> String = { m -> HomeText.time(m / 60, m % 60, settings.clock24) }
        val start = TimeStepper(ctx, settings.quietManual.startMin, fmt) { v ->
            val m = settings.quietManual
            settings.quietManual = ManualRange(v, m.endMin, m.days)
            host.changed()
            refreshQuietStatus()
        }
        into.addView(row(AstaText.QUIET_START, null, start))
        into.addView(divider(ctx))
        val end = TimeStepper(ctx, settings.quietManual.endMin, fmt) { v ->
            val m = settings.quietManual
            settings.quietManual = ManualRange(m.startMin, v, m.days)
            host.changed()
            refreshQuietStatus()
        }
        into.addView(row(AstaText.QUIET_END, null, end))
        into.addView(divider(ctx))

        val pills = DayPills(ctx, AstaText.DAY_SHORT, settings.quietManual.days.map { it.value }.toSet(), accent, accentContainer) { days ->
            val m = settings.quietManual
            settings.quietManual = ManualRange(m.startMin, m.endMin, days.map { DayOfWeek.of(it) }.toSet())
            host.changed()
            refreshQuietStatus()
        }
        into.addView(stacked(AstaText.QUIET_DAYS, null, pills))
        into.addView(divider(ctx))

        val status = statusRow(AstaText.QUIET_STATUS)
        quietStatus = status
        into.addView(status.first.parent as View)
        refreshQuietStatus()
    }

    /** Privasi (v2, task 4.8): Guest Mode switch, persisted in AstaSettings.guest (default off). */
    private fun buildPrivacy(into: LinearLayout) {
        val sw = AstaSwitch(ctx, accent).apply { checked = settings.guest }
        val guest = row(AstaText.GUEST, AstaText.GUEST_META, sw)
        guest.isClickable = true
        guest.background = rowPress()
        guest.contentDescription = AstaText.GUEST
        guest.setOnClickListener {
            sw.checked = !sw.checked
            settings.guest = sw.checked
            host.changed() // Home: chip + private glance/card at once
            ai.muse.gadgeteverywhere.asta.proactive.ProactiveEngine.poke() // held private deliveries re-evaluated
        }
        into.addView(guest)
    }

    /**
     * Suara (v2, tasks 5.7/5.8): default TTS language, read-only status (engine, language in use,
     * Muse connection, mic permission, optional WhisperIME) and the manual backup switch.
     */
    private fun buildVoice(into: LinearLayout) {
        val lang = ChoiceGroup(ctx, VoiceStatus.LANGUAGES, settings.ttsLanguage, accent, accentContainer) {
            settings.ttsLanguage = it
            refreshVoiceStatus()
        }
        into.addView(stacked(AstaText.VOICE_LANGUAGE, AstaText.VOICE_LANGUAGE_META, lang))
        into.addView(divider(ctx))

        val labels = listOf(AstaText.VOICE_STATUS_ENGINE, AstaText.VOICE_STATUS_LANGUAGE, AstaText.VOICE_STATUS_MUSE,
            AstaText.VOICE_STATUS_MIC, AstaText.VOICE_STATUS_WHISPER)
        voiceRows = labels.map { label ->
            statusRow(label).also { r ->
                into.addView(r.first.parent as View)
                into.addView(divider(ctx))
            }
        }

        // The only voice branch: owner-controlled, default off, never switched on by the app.
        val sw = AstaSwitch(ctx, accent).apply { checked = settings.voiceBackup }
        val backup = row(AstaText.VOICE_BACKUP, AstaText.VOICE_BACKUP_META, sw)
        backup.isClickable = true
        backup.background = rowPress()
        backup.contentDescription = AstaText.VOICE_BACKUP
        backup.setOnClickListener {
            sw.checked = !sw.checked
            settings.voiceBackup = sw.checked
            refreshVoiceStatus()
        }
        into.addView(backup)
        refreshVoiceStatus()
    }

    private fun refreshVoiceStatus() {
        if (voiceRows.size != 5) return
        val pm = ctx.packageManager
        fun serves(action: String, pkg: String): Boolean = try {
            @Suppress("DEPRECATION")
            pm.queryIntentServices(android.content.Intent(action), 0).any { it.serviceInfo.packageName == pkg }
        } catch (_: RuntimeException) { false }
        val defaultEngine = try {
            android.provider.Settings.Secure.getString(ctx.contentResolver, "tts_default_synth")
        } catch (_: RuntimeException) { null }
        val speech = ai.muse.gadgeteverywhere.DeviceBridge.current?.media?.speechStatus()
        val used = speech?.optString("language")?.takeIf { it.isNotBlank() && it != "null" }
        val values = listOf(
            VoiceStatus.engine(defaultEngine, serves("android.intent.action.TTS_SERVICE", VoiceStatus.SHERPA_PACKAGE)),
            VoiceStatus.language(settings.ttsLanguage, used, speech?.optBoolean("language_fallback") ?: false),
            VoiceStatus.muse(session.connected),
            VoiceStatus.microphone(ctx.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED),
            VoiceStatus.whisper(serves("android.speech.RecognitionService", VoiceStatus.WHISPER_PACKAGE), settings.voiceBackup),
        )
        voiceRows.forEachIndexed { i, (dot, text) ->
            val (value, level) = values[i]
            text.text = value
            paintDot(dot, level)
        }
    }

    private fun buildHealth(into: LinearLayout) {
        val labels = listOf(AstaText.HEALTH_BATTERY, AstaText.HEALTH_TEMP, AstaText.HEALTH_WIFI, AstaText.HEALTH_SERVICE, AstaText.HEALTH_UPTIME)
        val rows = ArrayList<Pair<View, TextView>>()
        labels.forEachIndexed { i, label ->
            val r = statusRow(label)
            rows += r
            into.addView(r.first.parent as View)
            if (i < labels.size - 1) into.addView(divider(ctx))
        }
        healthRows = rows
        refreshHealth()
    }

    // ------------------------------------------------------------------ live values

    private fun refreshHealth() {
        if (healthRows.size != 5) return
        val s = HealthReader.read(ctx, session.connected)
        val values = listOf(
            HealthFormatter.battery(s.batteryPercent, s.plugged) to HealthFormatter.batteryLevel(s.batteryPercent, s.plugged),
            HealthFormatter.temperature(s.temperatureC) to HealthFormatter.temperatureLevel(s.temperatureC),
            HealthFormatter.connection(s.wifi) to HealthFormatter.connectionLevel(s.wifi),
            HealthFormatter.connection(s.service) to HealthFormatter.connectionLevel(s.service),
            HealthFormatter.uptime(s.uptimeMs) to HealthLevel.OK,
        )
        healthRows.forEachIndexed { i, (dot, text) ->
            val (value, level) = values[i]
            text.text = value
            paintDot(dot, level)
        }
    }

    private fun refreshQuietStatus() {
        val (dot, text) = quietStatus ?: return
        val now = ZonedDateTime.now()
        val d = QuietHoursResolver.resolve(now, settings.quietManual, session.quietWindows, settings.quietFollowDynamic)
        val source = if (d.source == QuietSource.DYNAMIC && d.dynamicCoveredUntil != null) {
            val until = d.dynamicCoveredUntil.atZone(ZoneId.systemDefault())
            AstaText.quietSourceDynamic("${HomeText.date(until.toLocalDate())} ${HomeText.time(until.hour, until.minute, settings.clock24)}")
        } else {
            AstaText.QUIET_SOURCE_MANUAL
        }
        text.text = "$source\n${if (d.quiet) AstaText.QUIET_ACTIVE else AstaText.QUIET_INACTIVE}"
        paintDot(dot, if (d.quiet) HealthLevel.OK else HealthLevel.UNKNOWN)
    }

    private fun paintDot(dot: View, level: HealthLevel) {
        val color = when (level) {
            HealthLevel.OK -> c.accentGreen
            HealthLevel.WARN -> c.u1Line
            HealthLevel.BAD -> c.accentRed
            HealthLevel.UNKNOWN -> c.textTertiary
        }
        dot.background = Kit.oval(color)
    }

    // ------------------------------------------------------------------ row builders

    private fun labelColumn(label: String, meta: String?): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        addView(Kit.text(ctx, AstaTheme.text.body, Fonts.regular(ctx), c.textPrimary, maxLines = 2).apply { text = label })
        if (meta != null) {
            addView(Kit.text(ctx, AstaTheme.text.meta, Fonts.regular(ctx), c.textTertiary, maxLines = 3).apply { text = meta },
                LinearLayout.LayoutParams(-1, -2).also { it.topMargin = ViewKit.px(ctx, 4f) })
        }
    }

    /** Label (+ meta) on the left, [control] on the right; 72 dp minimum. */
    private fun row(label: String, meta: String?, control: View?): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = ViewKit.px(ctx, Kit.ROW_DP)
        val pad = ViewKit.px(ctx, 12f)
        setPadding(0, pad, 0, pad)
        addView(labelColumn(label, meta), LinearLayout.LayoutParams(0, -2, 1f))
        if (control != null) {
            addView(control, LinearLayout.LayoutParams(-2, -2).also { it.leftMargin = ViewKit.px(ctx, 16f) })
        }
    }

    /** Label (+ meta) above, [control] below at full width. */
    private fun stacked(label: String, meta: String?, control: View): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        minimumHeight = ViewKit.px(ctx, Kit.ROW_DP)
        val pad = ViewKit.px(ctx, 16f)
        setPadding(0, pad, 0, pad)
        addView(labelColumn(label, meta), LinearLayout.LayoutParams(-1, -2))
        addView(control, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = ViewKit.px(ctx, 12f) })
    }

    private fun navRow(label: String, meta: String?, onClick: () -> Unit): LinearLayout {
        val chev = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_chevron_right)
            setColorFilter(c.textTertiary)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val s = ViewKit.px(ctx, 24f)
        val holder = FrameLayout(ctx).apply { addView(chev, FrameLayout.LayoutParams(s, s, Gravity.CENTER)) }
        return row(label, meta, holder).apply {
            isClickable = true
            background = rowPress()
            contentDescription = label
            setOnClickListener { onClick() }
        }
    }

    /** "Kecerahan siang ━━━━○── 60%": beside the label in landscape, under it in portrait. */
    private fun sliderRow(label: String, value: Float, day: Boolean): View {
        val slider = AstaSlider(ctx, accent).apply { this.value = value }
        val pct = Kit.text(ctx, AstaTheme.text.meta, Fonts.medium(ctx), c.textSecondary).apply {
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            Fonts.applyTnum(this)
            text = percent(value)
        }
        slider.contentDescription = label
        slider.onPreview = { v ->
            pct.text = percent(v)
            host.previewBrightness(day, v)
        }
        slider.onCommit = { v ->
            pct.text = percent(v)
            if (day) settings.brightnessDay = v else settings.brightnessNight = v
            host.changed()
        }
        val line = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(slider, LinearLayout.LayoutParams(0, ViewKit.px(ctx, Kit.BUTTON_DP), 1f))
            addView(pct, LinearLayout.LayoutParams(ViewKit.px(ctx, 64f), -2).also { it.leftMargin = ViewKit.px(ctx, 8f) })
        }
        if (portrait) return stacked(label, null, line)
        return LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = ViewKit.px(ctx, Kit.ROW_DP)
            addView(labelColumn(label, null), LinearLayout.LayoutParams(ViewKit.px(ctx, 176f), -2))
            addView(line, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = ViewKit.px(ctx, 16f) })
        }
    }

    /** Read-only row: 10 dp status dot, label, value (right / below). Returns (dot, value). */
    private fun statusRow(label: String): Pair<View, TextView> {
        val dot = View(ctx).apply { background = Kit.oval(c.textTertiary) }
        val value = Kit.text(ctx, AstaTheme.text.body, Fonts.regular(ctx), c.textSecondary, maxLines = 2).apply {
            gravity = if (portrait) Gravity.START else Gravity.END
        }
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = ViewKit.px(ctx, Kit.ROW_DP)
            val pad = ViewKit.px(ctx, 12f)
            setPadding(0, pad, 0, pad)
        }
        val s = ViewKit.px(ctx, 10f)
        row.addView(dot, LinearLayout.LayoutParams(s, s).also { it.rightMargin = ViewKit.px(ctx, 12f) })
        if (portrait) {
            row.addView(LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                addView(Kit.text(ctx, AstaTheme.text.body, Fonts.regular(ctx), c.textPrimary).apply { text = label })
                addView(value, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = ViewKit.px(ctx, 4f) })
            }, LinearLayout.LayoutParams(0, -2, 1f))
        } else {
            row.addView(Kit.text(ctx, AstaTheme.text.body, Fonts.regular(ctx), c.textPrimary).apply { text = label },
                LinearLayout.LayoutParams(-2, -2))
            row.addView(value, LinearLayout.LayoutParams(0, -2, 1f).also { it.leftMargin = ViewKit.px(ctx, 16f) })
        }
        return dot to value
    }

    private fun emptyState(icon: Int, sentence: String): View = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        val pad = ViewKit.px(ctx, 32f)
        setPadding(0, pad, 0, pad)
        val circle = FrameLayout(ctx).apply {
            background = Kit.oval(c.bgSurface1, c.lineSubtle, Math.max(1, ViewKit.px(ctx, 1f)))
            val s = ViewKit.px(ctx, 48f)
            addView(ImageView(ctx).apply {
                setImageResource(icon)
                setColorFilter(c.textSecondary)
            }, FrameLayout.LayoutParams(s, s, Gravity.CENTER))
        }
        val d = ViewKit.px(ctx, 96f)
        addView(circle, LinearLayout.LayoutParams(d, d))
        addView(Kit.text(ctx, AstaTheme.text.body, Fonts.regular(ctx), c.textSecondary, maxLines = 4).apply {
            text = sentence
            gravity = Gravity.CENTER_HORIZONTAL
            setLineSpacing(0f, 1.15f)
        }, LinearLayout.LayoutParams(-1, -2).also { it.topMargin = ViewKit.px(ctx, 24f) })
    }

    private fun field(key: String, initial: String, maxChars: Int, hint: String): EditText = EditText(ctx).apply {
        textSize = AstaTheme.text.body
        typeface = Fonts.regular(ctx)
        setTextColor(c.textPrimary)
        setHintTextColor(c.textTertiary)
        this.hint = hint
        isSingleLine = true
        imeOptions = EditorInfo.IME_ACTION_DONE
        filters = arrayOf<InputFilter>(InputFilter.LengthFilter(maxChars))
        val pad = ViewKit.px(ctx, 16f)
        setPadding(pad, 0, pad, 0)
        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), Kit.round(ctx, c.bgSurface1, 16f, accent, 1.5f))
            addState(intArrayOf(), Kit.round(ctx, c.bgSurface1, 16f, c.lineSubtle))
        }
        setText(session.ui.editBuffer[key] ?: initial)
        addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                session.ui = session.ui.copy(editBuffer = session.ui.editBuffer + (key to (s?.toString() ?: "")))
            }
        })
    }

    private fun dropBuffer(key: String) {
        session.ui = session.ui.copy(editBuffer = session.ui.editBuffer - key)
    }

    private fun hideKeyboard(v: View) {
        v.clearFocus()
        val imm = ctx.getSystemService(InputMethodManager::class.java)
        imm?.hideSoftInputFromWindow(v.windowToken, 0)
    }

    private fun rowPress() = Kit.pressable(Kit.round(ctx, 0, 16f), Kit.round(ctx, c.bgSurface1, 16f))

    private fun percent(v: Float) = "${Math.round(v * 100f)}%"

    private fun aboutText(): String {
        val version = try {
            @Suppress("DEPRECATION")
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
        } catch (_: Exception) {
            null
        }
        return listOfNotNull(version?.let { "Versi $it" }, AstaText.ABOUT_CREDITS).joinToString(" · ")
    }

    companion object {
        const val KEY_NAME = "name"
        const val KEY_GLANCE = "glance"
        const val GLANCE_MAX = 80

        fun divider(ctx: Context): View = View(ctx).apply {
            setBackgroundColor(AstaTheme.colors.lineSubtle)
            layoutParams = LinearLayout.LayoutParams(-1, Math.max(1, ViewKit.px(ctx, 1f)))
        }
    }
}
