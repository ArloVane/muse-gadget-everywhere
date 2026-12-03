package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.theme.AstaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AstaThemeTest {
    private val c = AstaTheme.colors

    @Test
    fun base_palette() {
        assertEquals(0xFF0C0B0D.toInt(), c.bgBase)
        assertEquals(0xFF17161A.toInt(), c.bgSurface1)
        assertEquals(0xFF221F26.toInt(), c.bgSurface2)
        assertEquals(0xFF2E2A33.toInt(), c.lineSubtle)
        assertEquals(0xFFF3EBDD.toInt(), c.textPrimary)
        assertEquals(0xFFB8AD9B.toInt(), c.textSecondary)
        assertEquals(0xFF7A7266.toInt(), c.textTertiary)
        assertEquals(0xFFD9AE4F.toInt(), c.accentGold)
        assertEquals(0xFF3A2E14.toInt(), c.accentGoldContainer)
        assertEquals(0xFF43C98A.toInt(), c.accentGreen)
        assertEquals(0xFF10291C.toInt(), c.accentGreenContainer)
        assertEquals(0xFFE2473D.toInt(), c.accentRed)
        assertEquals(0xFF3A1412.toInt(), c.accentRedContainer)
        assertEquals(0x99000000.toInt(), c.scrim)
    }

    @Test
    fun urgency_scale() {
        assertEquals(0xFF17161A.toInt(), c.u0Fill)
        assertEquals(0xFFB8AD9B.toInt(), c.u0Line)
        assertEquals(0xFFF3EBDD.toInt(), c.u0Text)
        assertEquals(0xFF33250D.toInt(), c.u1Fill)
        assertEquals(0xFFF2A93B.toInt(), c.u1Line)
        assertEquals(0xFFF7E3BF.toInt(), c.u1Text)
        assertEquals(0xFF3A1412.toInt(), c.u2Fill)
        assertEquals(0xFFE2473D.toInt(), c.u2Line)
        assertEquals(0xFFF8D9D5.toInt(), c.u2Text)
        assertEquals(0xFF10291C.toInt(), c.successFill)
        assertEquals(0xFF43C98A.toInt(), c.successLine)
        assertEquals(0xFFD6F2E3.toInt(), c.successText)
    }

    @Test
    fun privacy_and_night() {
        assertEquals(0xFF43C98A.toInt(), c.privacyMic)
        assertEquals(0xFFF2A93B.toInt(), c.privacyCamera)
        assertEquals(0xFF000000.toInt(), c.nightBg)
        assertEquals(0xFFA3261C.toInt(), c.nightClock)
        assertEquals(0xFF5C1711.toInt(), c.nightSecondary)
        assertEquals(0.35f, AstaTheme.colors.nightAvatarLuma, 0f)
        assertEquals(0.15f, AstaTheme.colors.nightAvatarGreenBlue, 0f)
    }

    @Test
    fun text_tokens() {
        val t = AstaTheme.text
        assertEquals(168f, t.clockNight, 0f)
        assertEquals(104f, t.clockHome, 0f)
        assertEquals(120f, t.clockAlarm, 0f)
        assertEquals(48f, t.display, 0f)
        assertEquals(32f, t.glance, 0f)
        assertEquals(28f, t.title, 0f)
        assertEquals(36f, t.captionLive, 0f)
        assertEquals(22f, t.body, 0f)
        assertEquals(20f, t.meta, 0f)
        assertEquals(16f, t.labelCaps, 0f)
        assertEquals(0.08f, t.labelCapsSpacingEm, 0f)
        assertEquals(-0.02f, t.clockSpacingEm, 0f)
    }

    @Test
    fun motion_tokens() {
        val m = AstaTheme.motion
        assertEquals(180, m.crossfadeMs)
        assertEquals(500, m.transitionMaxMs)
        assertEquals(8000, m.errorHoldMs)
        assertEquals(2000, m.bootMs)
        assertEquals(15, m.idleFps)
        assertEquals(30, m.listenFps)
        assertEquals(280, m.screenSlideMs)
        assertEquals(200, m.overlayInMs)
        assertEquals(160, m.overlayOutMs)
        assertEquals(30_000L, m.autoReturnBMs)
        assertEquals(60_000L, m.autoReturnCMs)
        assertEquals(60_000L, m.autoReturnDMs)
        assertEquals(30_000L, m.autoReturnEMs)
        assertEquals(120_000L, m.autoReturnFMs)
    }

    @Test
    fun grid_tokens() {
        val g = AstaTheme.grid
        assertEquals(40, g.marginHLandscapeDp)
        assertEquals(24, g.marginHPortraitDp)
        assertEquals(24, g.marginVDp)
        assertEquals(16, g.gutterDp)
        assertEquals(12, g.columnsLandscape)
        assertEquals(4, g.columnsPortrait)
        assertEquals(64, g.touchTargetDp)
        assertEquals(28, g.radiusCardDp)
        assertEquals(24, g.radiusTileDp)
        assertEquals(16, g.radiusCoverDp)
    }

    @Test
    fun no_pure_white() {
        val all = c.all()
        assertTrue(all.size >= 25)
        all.forEach { assertNotEquals(0xFFFFFFFF.toInt(), it) }
    }
}
