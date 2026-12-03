package ai.muse.gadgeteverywhere.asta.ui.settings

import ai.muse.gadgeteverywhere.asta.avatar.AvatarAssets
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.AvatarView
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.ui.AstaText
import ai.muse.gadgeteverywhere.asta.ui.Kit
import ai.muse.gadgeteverywhere.asta.ui.ThinkingArc
import ai.muse.gadgeteverywhere.asta.ui.ViewKit
import android.content.Context
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout

/**
 * Avatar preview in Settings > Tampilan (spec settings): plays each of the seven states on demand
 * without touching the mic, TTS or the session (it never dispatches events). It owns its own
 * [AvatarView] with a cache of the same 16 MB bound as Home, released when Settings closes.
 * Not shared with Home on purpose: retain() of one view would evict the other's bitmaps from the
 * accounting while that view still holds them (budget no longer honest).
 */
internal class AvatarPreview(context: Context, private val accent: Int, accentContainer: Int) : LinearLayout(context) {
    private val loader = AvatarAssets.loader(context)
    val cache = AvatarAssets.newCache(loader)
    private val avatar = AvatarView(context, cache, loader)
    private val arc = ThinkingArc(context).apply { setColor(accent) }
    private var state = AvatarState.IDLE
    private var started = false

    init {
        orientation = VERTICAL
        val stage = FrameLayout(context).apply {
            background = Kit.round(context, AstaTheme.colors.bgSurface1, AstaTheme.grid.radiusCardDp.toFloat(), AstaTheme.colors.lineSubtle)
        }
        val box = ViewKit.px(context, BOX_DP)
        stage.addView(avatar, FrameLayout.LayoutParams(box, box, Gravity.CENTER))
        stage.addView(arc, FrameLayout.LayoutParams(box, box, Gravity.CENTER))
        addView(stage, LayoutParams(LayoutParams.MATCH_PARENT, ViewKit.px(context, BOX_DP + 32f)))

        val states = listOf(
            AvatarState.BOOT to AstaText.ST_BOOT, AvatarState.IDLE to AstaText.ST_IDLE,
            AvatarState.LISTENING to AstaText.ST_LISTEN, AvatarState.THINKING to AstaText.ST_THINK,
            AvatarState.SPEAKING to AstaText.ST_SPEAK, AvatarState.ERROR to AstaText.ST_ERROR,
            AvatarState.SLEEP to AstaText.ST_SLEEP,
        )
        // Chips wrap onto a second line (spec: no horizontal scrolling anywhere).
        val chips = ChoiceGroup(context, states, state, accent, accentContainer) { play(it) }
        addView(chips, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).also {
            it.topMargin = ViewKit.px(context, 8f)
        })
        avatar.showState(state, false)
        arc.visibility = GONE
    }

    /** Shows [s] as a demonstration only (no session event, no mic, no TTS). */
    fun play(s: AvatarState) {
        state = s
        avatar.setSpeaking(s == AvatarState.SPEAKING)
        avatar.showState(s, true)
        arc.visibility = if (s == AvatarState.THINKING) VISIBLE else GONE
        if (s == AvatarState.THINKING && started) arc.start() else arc.stop()
    }

    fun start() {
        started = true
        avatar.onStarted()
        if (state == AvatarState.THINKING) arc.start()
    }

    fun stop() {
        started = false
        avatar.onStopped()
        arc.stop()
    }

    internal val previewState: AvatarState get() = state

    companion object {
        const val BOX_DP = 200f
    }
}
