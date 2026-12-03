package ai.muse.gadgeteverywhere.asta.ui.settings

import ai.muse.gadgeteverywhere.R
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import ai.muse.gadgeteverywhere.asta.ui.Kit
import ai.muse.gadgeteverywhere.asta.ui.ViewKit
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView

/**
 * Settings controls drawn from the tokens (no Material widgets, no shadows). Every control has a
 * 64 dp touch height. Colours: accent for "on/selected", line.subtle for tracks and contours.
 */

/**
 * Brightness slider ("━━━━━━○── 60%", DESIGN-BRIEF 2.4 F): 6 dp pill track, 28 dp cream thumb.
 * [onPreview] fires while dragging (live window brightness), [onCommit] once on finger up (the
 * value is written then, never per frame). Excluded from the system back gesture (spec settings:
 * the only gesture exclusion in the app).
 */
internal class AstaSlider(context: Context, private val accent: Int) : View(context) {
    private val c = AstaTheme.colors
    private val d = resources.displayMetrics.density
    private val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.lineSubtle }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    private val thumb = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.textPrimary }
    private val r = RectF()
    private val exclusion = ArrayList<Rect>(1)

    /** 0..1 */
    var value: Float = 0f
        set(v) {
            field = v.coerceIn(min, 1f)
            invalidate()
        }

    /** Lowest selectable value (brightness never 0: a black screen looks broken). */
    var min: Float = 0.05f

    var onPreview: ((Float) -> Unit)? = null
    var onCommit: ((Float) -> Unit)? = null

    init {
        isClickable = true
        isFocusable = true
        minimumHeight = ViewKit.px(context, Kit.BUTTON_DP)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = ViewKit.px(context, Kit.BUTTON_DP)
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), resolveSize(h, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        super.onLayout(changed, left, top, right, bottom)
        if (Build.VERSION.SDK_INT >= 29) {
            exclusion.clear()
            exclusion.add(Rect(0, 0, width, height))
            systemGestureExclusionRects = exclusion
        }
    }

    private val thumbR get() = 14f * d
    private val x0 get() = paddingLeft + thumbR
    private val x1 get() = width - paddingRight - thumbR

    override fun onDraw(canvas: Canvas) {
        val cy = height / 2f
        val th = 3f * d
        r.set(x0 - th, cy - th, x1 + th, cy + th)
        canvas.drawRoundRect(r, th, th, track)
        val x = x0 + (x1 - x0) * value
        r.set(x0 - th, cy - th, x, cy + th)
        canvas.drawRoundRect(r, th, th, fill)
        canvas.drawCircle(x, cy, thumbR, thumb)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                isPressed = true
                moveTo(event.x)
            }
            MotionEvent.ACTION_MOVE -> moveTo(event.x)
            MotionEvent.ACTION_UP -> {
                moveTo(event.x)
                isPressed = false
                parent?.requestDisallowInterceptTouchEvent(false)
                onCommit?.invoke(value)
            }
            MotionEvent.ACTION_CANCEL -> {
                isPressed = false
                parent?.requestDisallowInterceptTouchEvent(false)
                onCommit?.invoke(value)
            }
        }
        return true
    }

    private fun moveTo(x: Float) {
        val span = (x1 - x0).coerceAtLeast(1f)
        val v = ((x - x0) / span).coerceIn(min, 1f)
        if (v != value) {
            value = v
            onPreview?.invoke(v)
        }
    }
}

/** On/off pill: 56x32 dp track (accent when on), cream thumb; the whole settings row toggles it. */
internal class AstaSwitch(context: Context, private val accent: Int) : View(context) {
    private val c = AstaTheme.colors
    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val r = RectF()

    var checked: Boolean = false
        set(v) {
            field = v
            contentDescription = if (v) "Aktif" else "Mati"
            invalidate()
        }

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        checked = false
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(ViewKit.px(context, 56f), ViewKit.px(context, 32f))
    }

    override fun onDraw(canvas: Canvas) {
        val h = height.toFloat()
        r.set(0f, 0f, width.toFloat(), h)
        val stroke = d
        if (checked) {
            paint.style = Paint.Style.FILL
            paint.color = accent
            canvas.drawRoundRect(r, h / 2f, h / 2f, paint)
        } else {
            paint.style = Paint.Style.FILL
            paint.color = c.bgSurface2
            canvas.drawRoundRect(r, h / 2f, h / 2f, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke
            paint.color = c.lineSubtle
            r.inset(stroke / 2f, stroke / 2f)
            canvas.drawRoundRect(r, h / 2f, h / 2f, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = if (checked) c.textPrimary else c.textSecondary
        val tr = 12f * d
        val cx = if (checked) width - h / 2f else h / 2f
        canvas.drawCircle(cx, h / 2f, tr, paint)
    }
}

/** One choice chip (44 dp pill): selected = accent container + accent contour + cream text. */
internal class ChoiceChip(context: Context, label: String, private val accent: Int, private val accentContainer: Int, swatch: Int? = null) :
    LinearLayout(context) {
    private val c = AstaTheme.colors
    private val text: TextView = Kit.text(context, AstaTheme.text.meta, Fonts.medium(context), c.textSecondary).apply { this.text = label }

    var selectedChoice: Boolean = false
        set(v) {
            field = v
            background = if (v) Kit.pill(context, accentContainer, accent, 1.5f) else Kit.pill(context, c.bgSurface1, c.lineSubtle)
            text.setTextColor(if (v) c.textPrimary else c.textSecondary)
            isSelected = v
        }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER
        val pad = ViewKit.px(context, 16f)
        setPadding(pad, 0, pad, 0)
        minimumHeight = ViewKit.px(context, Kit.CHIP_DP)
        isClickable = true
        isFocusable = true
        contentDescription = label
        if (swatch != null) {
            val dot = ViewKit.dot(context, 12f, swatch)
            (dot.layoutParams as LayoutParams).rightMargin = ViewKit.px(context, 8f)
            addView(dot)
        }
        addView(text)
        selectedChoice = false
    }
}

/**
 * Lays children out left to right and wraps onto the next line (8 dp gaps); rows are 64 dp tall
 * touch rows with the children centred. Used instead of any horizontal scroller (spec: no
 * horizontal scrolling anywhere).
 */
internal open class FlowRow(context: Context) : android.view.ViewGroup(context) {
    private val gap = ViewKit.px(context, 8f)
    private val rowH = ViewKit.px(context, Kit.BUTTON_DP)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val maxW = MeasureSpec.getSize(widthMeasureSpec).let { if (it == 0) Int.MAX_VALUE else it }
        var x = 0
        var rows = if (childCount > 0) 1 else 0
        var widest = 0
        for (i in 0 until childCount) {
            val ch = getChildAt(i)
            if (ch.visibility == GONE) continue
            val lp = ch.layoutParams
            val hSpec = if (lp != null && lp.height > 0) MeasureSpec.makeMeasureSpec(lp.height, MeasureSpec.EXACTLY)
            else MeasureSpec.makeMeasureSpec(rowH, MeasureSpec.AT_MOST)
            ch.measure(MeasureSpec.makeMeasureSpec(maxW, MeasureSpec.AT_MOST), hSpec)
            val w = ch.measuredWidth
            if (x > 0 && x + gap + w > maxW) {
                rows++
                x = w
            } else {
                x = if (x == 0) w else x + gap + w
            }
            widest = maxOf(widest, x)
        }
        val width = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.EXACTLY) maxW else widest
        setMeasuredDimension(width, rows * rowH)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val maxW = r - l
        var x = 0
        var row = 0
        for (i in 0 until childCount) {
            val ch = getChildAt(i)
            if (ch.visibility == GONE) continue
            val w = ch.measuredWidth
            val h = ch.measuredHeight
            if (x > 0 && x + w > maxW) {
                row++
                x = 0
            }
            val top = row * rowH + (rowH - h) / 2
            ch.layout(x, top, x + w, top + h)
            x += w + gap
        }
    }
}

/**
 * Wrapping row of [ChoiceChip]s (FPS 15/30, clock 12/24, accent, preview states): exactly one
 * selected. Chips are 44 dp high inside 64 dp tall touch rows.
 */
internal class ChoiceGroup<T>(
    context: Context,
    private val options: List<Pair<T, String>>,
    selected: T,
    accent: Int,
    accentContainer: Int,
    swatches: List<Int>? = null,
    private val onPick: (T) -> Unit,
) : FlowRow(context) {
    private val chips = ArrayList<ChoiceChip>()

    init {
        options.forEachIndexed { i, (value, label) ->
            val chip = ChoiceChip(context, label, accent, accentContainer, swatches?.getOrNull(i))
            chip.selectedChoice = value == selected
            chip.setOnClickListener { select(i) }
            addView(chip, LayoutParams(LayoutParams.WRAP_CONTENT, ViewKit.px(context, Kit.CHIP_DP)))
            chips += chip
        }
    }

    private fun select(i: Int) {
        chips.forEachIndexed { j, chip -> chip.selectedChoice = i == j }
        onPick(options[i].first)
    }

    internal val chipViews: List<View> get() = chips
}

/**
 * Value pill "[Otomatis ▾]" (DESIGN-BRIEF 2.4 F) opening a token-styled list: surface2, radius 24,
 * 1 dp line.subtle, 64 dp option rows, the current one in the accent with a check.
 */
internal class Dropdown<T>(
    context: Context,
    private val options: List<Pair<T, String>>,
    private var selected: T,
    private val accent: Int,
    private val onPick: (T) -> Unit,
) : LinearLayout(context) {
    private val c = AstaTheme.colors
    private val label: TextView = Kit.text(context, AstaTheme.text.meta, Fonts.medium(context), c.textPrimary)
    private var popup: PopupWindow? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val pad = ViewKit.px(context, 16f)
        setPadding(pad, 0, ViewKit.px(context, 12f), 0)
        minimumHeight = ViewKit.px(context, Kit.CHIP_DP)
        background = Kit.pressable(Kit.pill(context, c.bgSurface1, c.lineSubtle), Kit.pill(context, c.bgSurface2, c.lineSubtle))
        isClickable = true
        isFocusable = true
        addView(label)
        val icon = ImageView(context).apply {
            setImageResource(R.drawable.ic_expand_more)
            setColorFilter(c.textSecondary)
        }
        val s = ViewKit.px(context, 20f)
        addView(icon, LayoutParams(s, s).also { it.leftMargin = ViewKit.px(context, 4f) })
        render()
        setOnClickListener { open() }
    }

    private fun render() {
        val text = options.firstOrNull { it.first == selected }?.second ?: ""
        label.text = text
        contentDescription = text
    }

    private fun open() {
        if (popup?.isShowing == true) return
        val list = LinearLayout(context).apply {
            orientation = VERTICAL
            val p = ViewKit.px(context, 8f)
            setPadding(0, p, 0, p)
            background = Kit.round(context, c.bgSurface2, AstaTheme.grid.radiusTileDp.toFloat(), c.lineSubtle)
        }
        val window = PopupWindow(list, ViewKit.px(context, 260f), LayoutParams.WRAP_CONTENT, true)
        for ((value, text) in options) {
            val on = value == selected
            val row = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val pad = ViewKit.px(context, 20f)
                setPadding(pad, 0, pad, 0)
                minimumHeight = ViewKit.px(context, Kit.BUTTON_DP)
                background = Kit.pressable(Kit.round(context, 0, 0f), Kit.round(context, c.bgSurface1, 0f))
                isClickable = true
                contentDescription = text
            }
            row.addView(
                Kit.text(context, AstaTheme.text.body, Fonts.regular(context), if (on) accent else c.textPrimary).apply { this.text = text },
                LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f),
            )
            if (on) {
                val s = ViewKit.px(context, 24f)
                row.addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_check_circle)
                    setColorFilter(accent)
                }, LayoutParams(s, s))
            }
            row.setOnClickListener {
                window.dismiss()
                if (value != selected) {
                    selected = value
                    render()
                    onPick(value)
                }
            }
            list.addView(row, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }
        window.elevation = 0f
        window.isOutsideTouchable = true
        window.setOnDismissListener { popup = null }
        popup = window
        window.showAsDropDown(this, 0, ViewKit.px(context, 8f))
    }

    fun dismiss() {
        popup?.dismiss()
        popup = null
    }

    override fun onDetachedFromWindow() {
        dismiss()
        super.onDetachedFromWindow()
    }
}

/**
 * Time value with earlier/later buttons ("‹ 23:00 ›"), 15-minute steps; holding a button repeats.
 * [onChange] fires on every step (cheap: one settings write per step).
 */
internal class TimeStepper(
    context: Context,
    minutes: Int,
    private val format: (Int) -> String,
    private val onChange: (Int) -> Unit,
) : LinearLayout(context) {
    private val c = AstaTheme.colors
    private val handler = Handler(Looper.getMainLooper())
    private val value: TextView = Kit.text(context, AstaTheme.text.title, Fonts.medium(context), c.textPrimary).apply {
        gravity = Gravity.CENTER
        ai.muse.gadgeteverywhere.asta.theme.Fonts.applyTnum(this)
    }
    private var current = minutes
    private var repeatDir = 0

    private val repeater = object : Runnable {
        override fun run() {
            step(repeatDir)
            handler.postDelayed(this, REPEAT_MS)
        }
    }

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(button(R.drawable.ic_chevron_left, "Lebih awal", -1))
        addView(value, LayoutParams(ViewKit.px(context, 112f), LayoutParams.WRAP_CONTENT))
        addView(button(R.drawable.ic_chevron_right, "Lebih lambat", +1))
        render()
    }

    private fun button(icon: Int, desc: String, dir: Int): FrameLayout {
        val b = Kit.iconButton(context, icon, desc)
        b.layoutParams = LayoutParams(ViewKit.px(context, Kit.BUTTON_DP), ViewKit.px(context, Kit.BUTTON_DP))
        b.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    step(dir)
                    repeatDir = dir
                    handler.postDelayed(repeater, HOLD_MS)
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    handler.removeCallbacks(repeater)
                }
            }
            true
        }
        return b
    }

    private fun step(dir: Int) {
        current = Math.floorMod(current + dir * STEP_MIN, 24 * 60)
        render()
        onChange(current)
    }

    private fun render() {
        value.text = format(current)
        value.contentDescription = format(current)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(repeater)
        super.onDetachedFromWindow()
    }

    companion object {
        const val STEP_MIN = 15
        private const val HOLD_MS = 450L
        private const val REPEAT_MS = 110L
    }
}

/** Seven day pills Sen..Min (44 dp circles; selected = accent container + accent contour). */
internal class DayPills(
    context: Context,
    labels: List<String>,
    selected: Set<Int>,
    private val accent: Int,
    private val accentContainer: Int,
    private val onToggle: (Set<Int>) -> Unit,
) : LinearLayout(context) {
    private val c = AstaTheme.colors
    private val state = selected.toMutableSet()
    private val pills = ArrayList<TextView>()

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = ViewKit.px(context, Kit.BUTTON_DP)
        labels.forEachIndexed { i, label ->
            val day = i + 1 // ISO: 1 = Monday
            val pill = Kit.text(context, AstaTheme.text.labelCaps, Fonts.semibold(context), c.textTertiary).apply {
                text = label
                gravity = Gravity.CENTER
                isClickable = true
                contentDescription = label
                setOnClickListener {
                    if (!state.remove(day)) state.add(day)
                    paintPill(this, day)
                    onToggle(state.toSet())
                }
            }
            paintPill(pill, day)
            val s = ViewKit.px(context, Kit.CHIP_DP)
            addView(pill, LayoutParams(s, s).also { if (i > 0) it.leftMargin = ViewKit.px(context, 6f) })
            pills += pill
        }
    }

    private fun paintPill(v: TextView, day: Int) {
        val on = day in state
        val strokePx = Math.max(1, ViewKit.px(context, if (on) 1.5f else 1f))
        v.background = Kit.oval(if (on) accentContainer else c.bgSurface1, if (on) accent else c.lineSubtle, strokePx)
        v.setTextColor(if (on) c.textPrimary else c.textTertiary)
        v.isSelected = on
    }
}
