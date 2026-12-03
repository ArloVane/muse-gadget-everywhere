package ai.muse.gadgeteverywhere.asta.theme

/** Design tokens "Black Bulls" (DESIGN-BRIEF §2.5-2.8). Pure Kotlin, no android.* imports. */
object AstaTheme {
    val colors: Colors = Colors()
    val text: TextTokens = TextTokens()
    val motion: Motion = Motion()
    val grid: GridTokens = GridTokens()

    class Colors {
        val bgBase: Int = 0xFF0C0B0D.toInt()
        val bgSurface1: Int = 0xFF17161A.toInt()
        val bgSurface2: Int = 0xFF221F26.toInt()
        val lineSubtle: Int = 0xFF2E2A33.toInt()
        val textPrimary: Int = 0xFFF3EBDD.toInt()
        val textSecondary: Int = 0xFFB8AD9B.toInt()
        val textTertiary: Int = 0xFF7A7266.toInt()
        val accentGold: Int = 0xFFD9AE4F.toInt()
        val accentGoldContainer: Int = 0xFF3A2E14.toInt()
        val accentGreen: Int = 0xFF43C98A.toInt()
        val accentGreenContainer: Int = 0xFF10291C.toInt()
        val accentRed: Int = 0xFFE2473D.toInt()
        val accentRedContainer: Int = 0xFF3A1412.toInt()

        /** Text on a filled accent button (brief 2.7 "Tombol besar": #1A1408). */
        val onAccent: Int = 0xFF1A1408.toInt()

        /** #000000 at 60% alpha (0x99 = 153/255). */
        val scrim: Int = 0x99000000.toInt()

        // Urgency scale: fill / line / text.
        val u0Fill: Int = 0xFF17161A.toInt()
        val u0Line: Int = 0xFFB8AD9B.toInt()
        val u0Text: Int = 0xFFF3EBDD.toInt()
        val u1Fill: Int = 0xFF33250D.toInt()
        val u1Line: Int = 0xFFF2A93B.toInt()
        val u1Text: Int = 0xFFF7E3BF.toInt()
        val u2Fill: Int = 0xFF3A1412.toInt()
        val u2Line: Int = 0xFFE2473D.toInt()
        val u2Text: Int = 0xFFF8D9D5.toInt()
        val successFill: Int = 0xFF10291C.toInt()
        val successLine: Int = 0xFF43C98A.toInt()
        val successText: Int = 0xFFD6F2E3.toInt()

        // Privacy indicators (K9).
        val privacyMic: Int = 0xFF43C98A.toInt()
        val privacyCamera: Int = 0xFFF2A93B.toInt()

        // Night mode: red spectrum only.
        val nightBg: Int = 0xFF000000.toInt()
        val nightClock: Int = 0xFFA3261C.toInt()
        val nightSecondary: Int = 0xFF5C1711.toInt()

        /** Night avatar colour filter: luminance x0.35, green/blue channels x0.15. */
        val nightAvatarLuma: Float = 0.35f
        val nightAvatarGreenBlue: Float = 0.15f

        /** Every colour int above (not the float filter factors). */
        fun all(): List<Int> = listOf(
            bgBase, bgSurface1, bgSurface2, lineSubtle,
            textPrimary, textSecondary, textTertiary,
            accentGold, accentGoldContainer, accentGreen, accentGreenContainer,
            accentRed, accentRedContainer, onAccent, scrim,
            u0Fill, u0Line, u0Text, u1Fill, u1Line, u1Text,
            u2Fill, u2Line, u2Text, successFill, successLine, successText,
            privacyMic, privacyCamera,
            nightBg, nightClock, nightSecondary,
        )
    }

    /** Sizes in sp; spacing in em. */
    class TextTokens {
        val clockNight: Float = 168f
        val clockHome: Float = 104f
        val clockAlarm: Float = 120f
        val display: Float = 48f
        val glance: Float = 32f
        val title: Float = 28f
        val captionLive: Float = 36f
        val body: Float = 22f
        val meta: Float = 20f
        val labelCaps: Float = 16f
        val labelCapsSpacingEm: Float = 0.08f
        val clockSpacingEm: Float = -0.02f
    }

    class Motion {
        val crossfadeMs: Int = 180
        val transitionMaxMs: Int = 500
        val errorHoldMs: Int = 8000
        val bootMs: Int = 2000
        val idleFps: Int = 15
        val listenFps: Int = 30
        val transitionFps: Int = 60
        val transitionFpsMaxMs: Int = 600
        val nightFps: Int = 0

        val screenSlideMs: Int = 280
        val overlayInMs: Int = 200
        val overlayOutMs: Int = 160

        // Easing cubic-bezier control points (x1, y1, x2, y2).
        val easeDecelerate: FloatArray get() = floatArrayOf(0f, 0f, 0f, 1f)
        val easeStandard: FloatArray get() = floatArrayOf(0.2f, 0f, 0f, 1f)
        val easeAccelerate: FloatArray get() = floatArrayOf(0.3f, 0f, 1f, 1f)

        // Auto-return to Home per screen (milliseconds): B 30, C 60, D 60, E 30, F 120 s.
        val autoReturnBMs: Long = 30_000L
        val autoReturnCMs: Long = 60_000L
        val autoReturnDMs: Long = 60_000L
        val autoReturnEMs: Long = 30_000L
        val autoReturnFMs: Long = 120_000L
    }

    class GridTokens {
        val columnsLandscape: Int = 12
        val columnsPortrait: Int = 4
        val marginHLandscapeDp: Int = 40
        val marginHPortraitDp: Int = 24
        val marginVDp: Int = 24
        val gutterDp: Int = 16
        val touchTargetDp: Int = 64
        val radiusCardDp: Int = 28
        val radiusTileDp: Int = 24
        val radiusCoverDp: Int = 16
        val pixelShiftDp: Int = 6
    }
}
