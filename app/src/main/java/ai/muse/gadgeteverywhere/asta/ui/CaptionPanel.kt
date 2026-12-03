package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.content.Context
import android.text.StaticLayout
import android.text.TextUtils
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

// SentenceSplitter and CaptionModel are pure (JVM-tested); CaptionView at the bottom is the View.

object SentenceSplitter {
    private val TERMINATORS = setOf('.', '!', '?', '…')
    private val TRAILING_CLOSERS = setOf('"', '\'', ')', ']', '”', '’')
    private val ABBREVIATIONS = setOf(
        "dr", "prof", "mr", "mrs", "ms", "mis", "hlm", "jl", "tgl", "sdr", "bpk",
    )

    /**
     * Splits on . ! ? followed by whitespace or end of text. A dot between digits ("3.5") never
     * splits (no whitespace follows), nor does a single dot after a known abbreviation ("dr.").
     * Whitespace (including newlines) is collapsed; blank input gives an empty list.
     */
    fun split(text: String): List<String> {
        val s = text.trim().replace(Regex("\\s+"), " ")
        if (s.isEmpty()) return emptyList()
        val out = ArrayList<String>()
        var start = 0
        var i = 0
        while (i < s.length) {
            if (s[i] in TERMINATORS) {
                var end = i + 1
                while (end < s.length && s[end] in TERMINATORS) end++
                val runLength = end - i
                while (end < s.length && s[end] in TRAILING_CLOSERS) end++
                val atBoundary = end >= s.length || s[end] == ' '
                if (atBoundary && !(runLength == 1 && s[i] == '.' && endsWithAbbreviation(s, start, i))) {
                    val sentence = s.substring(start, end).trim()
                    if (sentence.isNotEmpty()) out.add(sentence)
                    start = end
                }
                i = end
            } else {
                i++
            }
        }
        val rest = s.substring(start).trim()
        if (rest.isNotEmpty()) out.add(rest)
        return out
    }

    private fun endsWithAbbreviation(s: String, sentenceStart: Int, dotIndex: Int): Boolean {
        var w = dotIndex
        while (w > sentenceStart && s[w - 1].isLetter()) w--
        if (w == dotIndex) return false
        return s.substring(w, dotIndex).lowercase() in ABBREVIATIONS
    }
}

/** Per-sentence caption state: one active sentence and the one before it. */
class CaptionModel(val maxLinesLandscape: Int = 4, val maxLinesPortrait: Int = 5) {
    private var sentences: List<String> = emptyList()

    var index: Int = 0
        private set

    val active: String? get() = sentences.getOrNull(index)

    val previous: String? get() = if (index > 0) sentences.getOrNull(index - 1) else null

    /** Begins a new utterance at the first sentence. */
    fun start(sentences: List<String>) {
        this.sentences = sentences.toList()
        index = 0
    }

    /** Moves to the next sentence; stays on the last one. */
    fun advance() {
        if (index < sentences.size - 1) index++
    }

    /** Restores the position after rotation (re-created view); clamped, never restarts. */
    fun restore(index: Int) {
        this.index = if (sentences.isEmpty()) 0 else index.coerceIn(0, sentences.size - 1)
    }
}

/**
 * Caption panel (DESIGN-BRIEF 2.4 Speaking / 6.2): the previous sentence in 24 sp at 40% above the
 * active one in `caption.live` 36 sp SemiBold cream. At most [maxLines] lines in total (4
 * landscape, 5 portrait): when the active sentence needs them all, the previous one is dropped.
 */
class CaptionView(context: Context, private val maxLines: Int) : LinearLayout(context) {
    private val c = AstaTheme.colors
    private val model = CaptionModel()

    private val previous = TextView(context).apply {
        textSize = PREVIOUS_SP
        typeface = Fonts.regular(context)
        setTextColor(ViewKit.withAlpha(c.textPrimary, 0.4f))
        includeFontPadding = false
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.START
    }
    private val active = TextView(context).apply {
        textSize = AstaTheme.text.captionLive
        typeface = Fonts.semibold(context)
        setTextColor(c.textPrimary)
        includeFontPadding = false
        maxLines = this@CaptionView.maxLines
        ellipsize = TextUtils.TruncateAt.END
    }

    init {
        orientation = VERTICAL
        addView(previous, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).also {
            it.bottomMargin = ViewKit.px(context, 8f)
        })
        addView(active, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
    }

    /** Shows sentence [index] of [sentences] (restored as-is on rebuild: never restarts). */
    fun bind(sentences: List<String>, index: Int) {
        model.start(sentences)
        model.restore(index)
        active.text = model.active ?: ""
        val prev = model.previous
        previous.text = prev ?: ""
        previous.visibility = if (prev == null) View.GONE else View.VISIBLE
        requestLayout()
    }

    internal val activeText: CharSequence get() = active.text
    internal val previousText: CharSequence? get() = if (previous.visibility == View.VISIBLE) previous.text else null

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        if (w > 0 && previous.text.isNotEmpty()) {
            val t = active.text
            val lines = StaticLayout.Builder.obtain(t, 0, t.length, active.paint, w).build().lineCount
            previous.visibility = if (lines < maxLines) View.VISIBLE else View.GONE
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    companion object {
        const val PREVIOUS_SP = 24f
        const val LINES_LANDSCAPE = 4
        const val LINES_PORTRAIT = 5
    }
}
