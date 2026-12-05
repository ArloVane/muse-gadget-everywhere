package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.R
import ai.muse.gadgeteverywhere.asta.commands.Note
import ai.muse.gadgeteverywhere.asta.commands.QuickAction
import ai.muse.gadgeteverywhere.asta.layout.AstaLayout
import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.layout.Layout
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Screen E · Alat (tasks 3.13–3.15, design D8, DESIGN-BRIEF "E · Alat (v2)").
 *
 * - Tiles: Muse's quick actions (`quick-actions.json`, ≤ 4) + the fixed local "Catatan" tile;
 *   140 dp high (≥ 64 dp spec), 48 dp icon, 24 sp label, `bg.surface1` + 1 dp `line.subtle`,
 *   radius 24 (tile token). Landscape 3 columns, portrait 2 columns in the lower half.
 * - No quick actions: the v1 empty composition (title, icon circle, one sentence, 64 dp "Kembali")
 *   stays, plus the "Catatan" tile.
 * - "Catatan": list of `notes.json`, newest first, delete per item; back returns to the tiles.
 * - Tap a quick action → [Callbacks.onQuickAction] (event `quick_action.tapped`) and a short
 *   "Terkirim" card at the bottom (or an honest "not sent" one).
 *
 * The auto-return (30 s, v1) is ScreenHost's; touches reset it. No numbers on the tile view.
 */
internal class ToolsScreen(
    private val ctx: Context,
    private val layout: AstaLayout,
    private val data: Data,
    private val callbacks: Callbacks,
    startInNotes: Boolean,
) : ScreenPage {

    interface Data {
        fun quickActions(): List<QuickAction>

        /** Notes newest first; null = the file is unreadable. */
        fun notes(): List<Note>?
    }

    interface Callbacks {
        fun onBack()

        /** @return true when the event was handed to the runtime. */
        fun onQuickAction(id: String): Boolean
        fun onDeleteNote(id: String)
        fun onNotesOpen(open: Boolean)
    }

    private val c = AstaTheme.colors
    private val root = FrameLayout(ctx).apply {
        setBackgroundColor(c.bgBase)
        isClickable = true // nothing behind it reacts to taps
    }
    private val content = FrameLayout(ctx)
    private var feedback: View? = null
    private val hideFeedback = Runnable { feedback?.let { root.removeView(it) }; feedback = null }

    var showingNotes: Boolean = startInNotes
        private set

    override val view: View = root

    // What the visible part was drawn from; refresh() redraws only on a real change (keeps scroll).
    // Declared before init: render() in init sets them.
    private var drawnActions: List<QuickAction>? = null
    private var drawnNotes: List<Note>? = null
    private var drawnNotesUnreadable = false

    init {
        root.addView(content, FrameLayout.LayoutParams(-1, -1))
        render()
    }

    /** Files may have changed (quick actions / notes): redraw only when what is shown changed. */
    fun refresh() {
        if (showingNotes) {
            val notes = data.notes()
            if (notes == drawnNotes && (notes == null) == drawnNotesUnreadable) return
        } else if (data.quickActions() == drawnActions) {
            return
        }
        render()
    }

    override fun release() {
        root.removeCallbacks(hideFeedback)
    }

    private fun px(dp: Float) = ViewKit.px(ctx, dp)
    private val portrait get() = layout.kind == Layout.PORTRAIT

    private fun render() {
        content.removeAllViews()
        if (showingNotes) renderNotes() else renderTiles()
    }

    private fun openNotes(open: Boolean) {
        showingNotes = open
        callbacks.onNotesOpen(open)
        render()
    }

    // ------------------------------------------------------------------ tiles

    private fun title(text: String) = Kit.text(ctx, AstaTheme.text.title, Fonts.semibold(ctx), c.textPrimary).also {
        it.text = text
    }

    private fun barParams() = FrameLayout.LayoutParams(-2, -2).also {
        it.gravity = Gravity.TOP or Gravity.START
        it.leftMargin = px(layout.bar.l)
        it.topMargin = px(layout.bar.t)
    }

    private fun renderTiles() {
        content.addView(title(AstaText.screenTitle(AstaScreen.TOOLS)), barParams())
        val actions = data.quickActions()
        drawnActions = actions
        val tiles = ToolsTiles.tiles(actions)
        if (actions.isEmpty()) renderEmpty(tiles) else renderGrid(tiles)
    }

    /** v1 empty state kept (icon circle, sentence, Kembali) + the fixed Catatan tile. */
    private fun renderEmpty(tiles: List<ToolsTiles.Tile>) {
        val group = LinearLayout(ctx).apply {
            orientation = if (portrait) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val circle = FrameLayout(ctx).apply {
            background = Kit.oval(c.bgSurface1, c.lineSubtle, Math.max(1, px(1f)))
            val icon = ImageView(ctx).apply {
                setImageResource(EmptyStateScreen.iconFor(AstaScreen.TOOLS))
                setColorFilter(c.textSecondary)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            addView(icon, FrameLayout.LayoutParams(px(48f), px(48f), Gravity.CENTER))
        }
        column.addView(circle, LinearLayout.LayoutParams(px(96f), px(96f)))
        // Landscape: 440 dp keeps the sentence at ≤ 3 lines so the column fits the 305 dp band
        // (96 + 20 + ~78 + 24 + 64); 440 + 48 + 200 = 688 dp ≤ 737 dp content width.
        val sentenceMax = if (portrait) layout.bar.r - layout.bar.l else 440f
        val sentence = Kit.text(ctx, AstaTheme.text.body, Fonts.regular(ctx), c.textSecondary, maxLines = 4).apply {
            text = AstaText.emptySentence(AstaScreen.TOOLS)
            gravity = Gravity.CENTER_HORIZONTAL
            setLineSpacing(0f, 1.15f)
            maxWidth = px(sentenceMax)
        }
        column.addView(sentence, LinearLayout.LayoutParams(-2, -2).also { it.topMargin = px(20f) })
        val back = Kit.secondaryButton(ctx, AstaText.BACK).apply {
            setOnClickListener { callbacks.onBack() }
            contentDescription = AstaText.BACK
        }
        column.addView(back, LinearLayout.LayoutParams(-2, px(Kit.BUTTON_DP)).also { it.topMargin = px(24f) })
        group.addView(column, LinearLayout.LayoutParams(-2, -2))

        val w = ToolsTiles.specWidthDp(layout.kind)
        group.addView(tileView(tiles.last()), LinearLayout.LayoutParams(px(w), px(ToolsTiles.TILE_H_DP)).also {
            if (portrait) it.topMargin = px(32f) else it.leftMargin = px(48f)
        })
        content.addView(group, bandParams(-2))
    }

    private fun renderGrid(tiles: List<ToolsTiles.Tile>) {
        val avail = layout.bar.r - layout.bar.l - (if (portrait) 0f else Kit.BUTTON_DP + ToolsTiles.GAP_DP)
        val w = ToolsTiles.tileWidthDp(layout.kind, avail, tiles.size)
        val cols = ToolsTiles.columns(layout.kind)
        val grid = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        tiles.chunked(cols).forEachIndexed { r, rowTiles ->
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            rowTiles.forEachIndexed { i, t ->
                row.addView(tileView(t), LinearLayout.LayoutParams(px(w), px(ToolsTiles.TILE_H_DP)).also {
                    if (i > 0) it.leftMargin = px(ToolsTiles.GAP_DP)
                })
            }
            grid.addView(row, LinearLayout.LayoutParams(-2, -2).also { if (r > 0) it.topMargin = px(ToolsTiles.GAP_DP) })
        }

        // Swipe down / back also return Home; the round button is the visible way back (64 dp).
        val back = Kit.iconButton(ctx, R.drawable.ic_expand_more, AstaText.BACK).apply {
            setOnClickListener { callbacks.onBack() }
        }
        val b = px(Kit.BUTTON_DP)
        if (portrait) {
            // Lower half, close to where the swipe-up started (brief 6.x).
            content.addView(grid, FrameLayout.LayoutParams(-2, -2).also {
                it.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                it.bottomMargin = px(layout.heightDp - layout.hintBottom.t + ToolsTiles.GAP_DP)
            })
            content.addView(back, FrameLayout.LayoutParams(b, b).also {
                it.gravity = Gravity.TOP or Gravity.END
                it.topMargin = px(layout.bar.b + 8f)
                it.rightMargin = px(layout.widthDp - layout.bar.r)
            })
        } else {
            content.addView(grid, bandParams(-2).also {
                it.gravity = Gravity.CENTER_VERTICAL or Gravity.START
                it.width = -2
            })
            content.addView(back, FrameLayout.LayoutParams(b, b).also {
                it.gravity = Gravity.CENTER_VERTICAL or Gravity.END
                it.rightMargin = px(layout.widthDp - layout.bar.r)
            })
        }
    }

    /** Band between the bar and the bottom hint row, inside the side margins. */
    private fun bandParams(width: Int) = FrameLayout.LayoutParams(width, -2).also {
        it.gravity = Gravity.CENTER
        it.leftMargin = px(layout.bar.l)
        it.rightMargin = px(layout.widthDp - layout.bar.r)
        it.topMargin = px(layout.bar.b)
        it.bottomMargin = px(layout.heightDp - layout.hintBottom.b)
    }

    private fun tileView(t: ToolsTiles.Tile): View {
        val pad = px(20f)
        val tile = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setPadding(pad, pad, pad, pad)
            background = Kit.pressable(
                Kit.round(ctx, c.bgSurface1, TILE_RADIUS_DP, c.lineSubtle),
                Kit.round(ctx, c.bgSurface2, TILE_RADIUS_DP, c.lineSubtle),
            )
            isClickable = true
            isFocusable = true
            contentDescription = t.label
        }
        val icon = ViewKit.icon(ctx, ViewKit.iconRes(ctx, t.icon), ToolsTiles.ICON_DP, c.textPrimary).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        tile.addView(icon)
        val label = Kit.text(ctx, ToolsTiles.LABEL_SP, Fonts.semibold(ctx), c.textPrimary).apply { text = t.label }
        tile.addView(label, LinearLayout.LayoutParams(-2, -2).also { it.topMargin = px(12f) })
        tile.setOnClickListener {
            when (t) {
                is ToolsTiles.Tile.Notes -> openNotes(true)
                is ToolsTiles.Tile.Action -> showFeedback(callbacks.onQuickAction(t.action.id))
            }
        }
        return tile
    }

    // ------------------------------------------------------------------ "Terkirim" card (task 3.14)

    private fun showFeedback(sent: Boolean) {
        root.removeCallbacks(hideFeedback)
        feedback?.let { root.removeView(it) }
        val (fill, line, ink, icon) = if (sent) {
            listOf(c.successFill, c.successLine, c.successText, R.drawable.ic_check_circle)
        } else {
            listOf(c.u1Fill, c.u1Line, c.u1Text, R.drawable.ic_warning)
        }
        val pad = px(16f)
        val chip = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(pad, 0, pad + px(4f), 0)
            minimumHeight = px(Kit.CHIP_DP)
            background = Kit.pill(ctx, fill, ViewKit.withAlpha(line, 0.6f))
        }
        chip.addView(ViewKit.icon(ctx, icon, 20f, line))
        val text: TextView = Kit.text(ctx, AstaTheme.text.body, Fonts.medium(ctx), ink).apply {
            this.text = if (sent) AstaText.SENT else AstaText.NOT_SENT
        }
        chip.addView(text, LinearLayout.LayoutParams(-2, -2).also { it.leftMargin = px(8f) })
        root.addView(chip, FrameLayout.LayoutParams(-2, px(Kit.CHIP_DP)).also {
            it.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            it.bottomMargin = px(layout.heightDp - layout.hintBottom.t + 8f)
        })
        chip.announceForAccessibility(text.text)
        feedback = chip
        root.postDelayed(hideFeedback, FEEDBACK_MS)
    }

    // ------------------------------------------------------------------ notes (task 3.15)

    private fun renderNotes() {
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val back = Kit.iconButton(ctx, R.drawable.ic_chevron_left, AstaText.BACK_TO_TOOLS).apply {
            setOnClickListener { openNotes(false) }
        }
        header.addView(back, LinearLayout.LayoutParams(px(Kit.BUTTON_DP), px(Kit.BUTTON_DP)))
        header.addView(title(AstaText.NOTES_TITLE), LinearLayout.LayoutParams(-2, -2).also { it.leftMargin = px(16f) })
        content.addView(header, FrameLayout.LayoutParams(-2, -2).also {
            it.gravity = Gravity.TOP or Gravity.START
            it.leftMargin = px(layout.bar.l)
            it.topMargin = px(layout.bar.t)
        })

        val listTop = layout.bar.t + Kit.BUTTON_DP + 12f
        val bodyParams = FrameLayout.LayoutParams(-1, -1).also {
            it.leftMargin = px(layout.bar.l)
            it.rightMargin = px(layout.widthDp - layout.bar.r)
            it.topMargin = px(listTop)
            it.bottomMargin = px(layout.heightDp - layout.hintBottom.t)
        }
        val notes = data.notes()
        drawnNotes = notes
        drawnNotesUnreadable = notes == null
        if (notes == null || notes.isEmpty()) {
            val msg = Kit.text(ctx, AstaTheme.text.body, Fonts.regular(ctx), c.textSecondary, maxLines = 3).apply {
                text = if (notes == null) AstaText.NOTES_UNREADABLE else AstaText.NOTES_EMPTY
            }
            content.addView(msg, FrameLayout.LayoutParams(-2, -2).also {
                it.leftMargin = bodyParams.leftMargin
                it.topMargin = bodyParams.topMargin + px(8f)
            })
            return
        }
        val list = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        notes.forEachIndexed { i, n ->
            list.addView(noteRow(n), LinearLayout.LayoutParams(-1, -2).also { if (i > 0) it.topMargin = px(12f) })
        }
        val scroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(list, FrameLayout.LayoutParams(-1, -2))
        }
        content.addView(scroll, bodyParams)
    }

    private fun noteRow(n: Note): View {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = px(Kit.ROW_DP)
            setPadding(px(20f), px(8f), px(4f), px(8f))
            background = Kit.round(ctx, c.bgSurface1, AstaTheme.grid.radiusCardDp.toFloat(), c.lineSubtle)
        }
        val text = Kit.text(ctx, AstaTheme.text.body, Fonts.regular(ctx), c.textPrimary, maxLines = 4).apply {
            this.text = n.text
            setLineSpacing(0f, 1.15f)
        }
        row.addView(text, LinearLayout.LayoutParams(0, -2, 1f))
        val del = Kit.iconButton(ctx, R.drawable.ic_close, AstaText.NOTE_DELETE).apply {
            setOnClickListener {
                callbacks.onDeleteNote(n.id)
                render()
            }
        }
        row.addView(del, LinearLayout.LayoutParams(px(Kit.BUTTON_DP), px(Kit.BUTTON_DP)))
        return row
    }

    private companion object {
        const val TILE_RADIUS_DP = 24f
        const val FEEDBACK_MS = 2_500L
    }
}
