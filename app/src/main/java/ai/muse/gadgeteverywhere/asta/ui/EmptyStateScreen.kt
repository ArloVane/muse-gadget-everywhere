package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.R
import ai.muse.gadgeteverywhere.asta.layout.AstaLayout
import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Honest empty state for B, C, D, E in v1 (spec screen-navigation): screen title (28 sp, bar
 * zone), one icon (48 dp in a 96 dp surface circle), one sentence (22 sp, no dates promised, no
 * sample data) and one 64 dp back button. Same composition in both orientations, centred in the
 * safe area between the bar and the bottom hint band.
 */
internal object EmptyStateScreen {

    fun iconFor(screen: AstaScreen): Int = when (screen) {
        AstaScreen.INBOX -> R.drawable.ic_notifications
        AstaScreen.TODAY -> R.drawable.ic_wb_sunny
        AstaScreen.HOME_MEDIA -> R.drawable.ic_home
        AstaScreen.TOOLS -> R.drawable.ic_bolt
        else -> R.drawable.ic_schedule
    }

    fun build(ctx: Context, screen: AstaScreen, layout: AstaLayout, onBack: () -> Unit): ScreenPage {
        val c = AstaTheme.colors
        val root = FrameLayout(ctx).apply {
            setBackgroundColor(c.bgBase)
            isClickable = true // nothing behind it reacts to taps
        }

        val title = Kit.text(ctx, AstaTheme.text.title, Fonts.semibold(ctx), c.textPrimary).apply {
            text = AstaText.screenTitle(screen)
        }
        root.addView(title, FrameLayout.LayoutParams(-2, -2).also {
            it.gravity = Gravity.TOP or Gravity.START
            it.leftMargin = ViewKit.px(ctx, layout.bar.l)
            it.topMargin = ViewKit.px(ctx, layout.bar.t)
        })

        val column = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val circle = FrameLayout(ctx).apply {
            background = Kit.oval(c.bgSurface1, c.lineSubtle, Math.max(1, ViewKit.px(ctx, 1f)))
            val icon = ImageView(ctx).apply {
                setImageResource(iconFor(screen))
                setColorFilter(c.textSecondary)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val s = ViewKit.px(ctx, 48f)
            addView(icon, FrameLayout.LayoutParams(s, s, Gravity.CENTER))
        }
        val d = ViewKit.px(ctx, 96f)
        column.addView(circle, LinearLayout.LayoutParams(d, d))

        val sentence: TextView = Kit.text(ctx, AstaTheme.text.body, Fonts.regular(ctx), c.textSecondary, maxLines = 3).apply {
            text = AstaText.emptySentence(screen)
            gravity = Gravity.CENTER_HORIZONTAL
            setLineSpacing(0f, 1.15f)
            maxWidth = ViewKit.px(ctx, minOf(SENTENCE_MAX_DP, layout.bar.r - layout.bar.l))
        }
        column.addView(sentence, LinearLayout.LayoutParams(-2, -2).also { it.topMargin = ViewKit.px(ctx, 24f) })

        val back = Kit.secondaryButton(ctx, AstaText.BACK).apply {
            setOnClickListener { onBack() }
            contentDescription = AstaText.BACK
        }
        column.addView(back, LinearLayout.LayoutParams(-2, ViewKit.px(ctx, Kit.BUTTON_DP)).also {
            it.topMargin = ViewKit.px(ctx, 32f)
        })

        root.addView(column, FrameLayout.LayoutParams(-1, -2).also {
            it.gravity = Gravity.CENTER_VERTICAL
            it.leftMargin = ViewKit.px(ctx, layout.bar.l)
            it.rightMargin = ViewKit.px(ctx, layout.widthDp - layout.bar.r)
            // Centre in the band between the bar and the bottom hint row.
            it.topMargin = ViewKit.px(ctx, layout.bar.b)
            it.bottomMargin = ViewKit.px(ctx, layout.heightDp - layout.hintBottom.b)
        })

        return object : ScreenPage {
            override val view: View = root
        }
    }

    private const val SENTENCE_MAX_DP = 480f
}
