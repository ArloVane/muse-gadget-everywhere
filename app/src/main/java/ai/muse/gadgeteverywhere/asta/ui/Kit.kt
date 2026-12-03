package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.settings.Accent
import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import ai.muse.gadgeteverywhere.asta.theme.Fonts
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView

/**
 * Token-bound building blocks for screens, overlays and settings (DESIGN-BRIEF 2.7): big buttons
 * (64 dp, full radius, gold fill + #1A1408 text / 1.5 dp contour), round icon buttons (64 dp
 * target), caps labels, surfaces. No shadows anywhere: layers differ by surface colour only.
 */
internal object Kit {
    private val c = AstaTheme.colors

    const val BUTTON_DP = 64f
    const val ROW_DP = 72f
    const val CHIP_DP = 44f

    /** Main accent for the chosen setting (only `accent.*` changes; spec settings). */
    fun accent(a: Accent): Int = when (a) {
        Accent.GOLD -> c.accentGold
        Accent.GREEN -> c.accentGreen
        Accent.RED -> c.accentRed
    }

    fun accentContainer(a: Accent): Int = when (a) {
        Accent.GOLD -> c.accentGoldContainer
        Accent.GREEN -> c.accentGreenContainer
        Accent.RED -> c.accentRedContainer
    }

    fun text(ctx: Context, sizeSp: Float, face: Typeface, color: Int, maxLines: Int = 1): TextView =
        TextView(ctx).apply {
            textSize = sizeSp
            typeface = face
            setTextColor(color)
            includeFontPadding = false
            this.maxLines = maxLines
            ellipsize = TextUtils.TruncateAt.END
        }

    /** 16 sp SemiBold caps, +0.08 em tracking (token label.caps). */
    fun capsLabel(ctx: Context, value: String, color: Int): TextView =
        text(ctx, AstaTheme.text.labelCaps, Fonts.semibold(ctx), color).apply {
            letterSpacing = AstaTheme.text.labelCapsSpacingEm
            isAllCaps = true
            text = value
        }

    fun round(ctx: Context, fill: Int, radiusDp: Float, stroke: Int? = null, strokeDp: Float = 1f): GradientDrawable =
        GradientDrawable().apply {
            setColor(fill)
            cornerRadius = ViewKit.px(ctx, radiusDp).toFloat()
            if (stroke != null) setStroke(Math.max(1, ViewKit.px(ctx, strokeDp)), stroke)
        }

    /** Full radius (pill / circle). */
    fun pill(ctx: Context, fill: Int, stroke: Int? = null, strokeDp: Float = 1f): GradientDrawable =
        round(ctx, fill, 999f, stroke, strokeDp)

    fun oval(fill: Int, stroke: Int? = null, strokePx: Int = 1): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fill)
        if (stroke != null) setStroke(strokePx, stroke)
    }

    fun pressable(normal: Drawable, pressed: Drawable): StateListDrawable = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), pressed)
        addState(intArrayOf(), normal)
    }

    /** Primary big button: accent fill, #1A1408 22 sp SemiBold, 64 dp high, full radius. */
    fun primaryButton(ctx: Context, label: String, accent: Int): TextView =
        button(ctx, label, c.onAccent).apply {
            background = pressable(pill(ctx, accent), pill(ctx, ViewKit.lerpColor(accent, c.bgBase, 0.18f)))
        }

    /** Secondary big button: 1.5 dp `text.secondary` contour, cream text. */
    fun secondaryButton(ctx: Context, label: String): TextView =
        button(ctx, label, c.textPrimary).apply {
            background = pressable(
                pill(ctx, 0x00000000, c.textSecondary, 1.5f),
                pill(ctx, c.bgSurface2, c.textSecondary, 1.5f),
            )
        }

    private fun button(ctx: Context, label: String, textColor: Int): TextView =
        text(ctx, AstaTheme.text.body, Fonts.semibold(ctx), textColor).apply {
            text = label
            gravity = Gravity.CENTER
            minHeight = ViewKit.px(ctx, BUTTON_DP)
            minWidth = ViewKit.px(ctx, BUTTON_DP)
            val padH = ViewKit.px(ctx, 28f)
            setPadding(padH, 0, padH, 0)
            isClickable = true
            isFocusable = true
        }

    /** Round icon button: 64 dp target, surface1 fill, 1 dp line.subtle, 28 dp cream icon. */
    fun iconButton(ctx: Context, iconRes: Int, description: String, sizeDp: Float = BUTTON_DP): FrameLayout =
        FrameLayout(ctx).apply {
            val strokePx = Math.max(1, ViewKit.px(ctx, 1f))
            background = pressable(oval(c.bgSurface1, c.lineSubtle, strokePx), oval(c.bgSurface2, c.lineSubtle, strokePx))
            isClickable = true
            isFocusable = true
            contentDescription = description
            val icon = ImageView(ctx).apply {
                setImageResource(iconRes)
                setColorFilter(c.textPrimary)
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            val s = ViewKit.px(ctx, 28f)
            addView(icon, FrameLayout.LayoutParams(s, s, Gravity.CENTER))
            minimumWidth = ViewKit.px(ctx, sizeDp)
            minimumHeight = ViewKit.px(ctx, sizeDp)
        }
}
