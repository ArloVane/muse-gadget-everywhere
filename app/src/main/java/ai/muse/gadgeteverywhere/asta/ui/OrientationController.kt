package ai.muse.gadgeteverywhere.asta.ui

import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import ai.muse.gadgeteverywhere.asta.settings.OrientationMode
import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager

/**
 * Orientation mode from Settings (spec orientation-rotation, K11) and the window rotation
 * animation (DESIGN-BRIEF 6.4: crossfade by day, jump-cut at night - no black corners, no wake).
 * [verifikasi di device] FULL_SENSOR gives reverse portrait on LineageOS 22.2 beryllium and how it
 * interacts with the system rotation lock.
 */
class OrientationController(private val activity: Activity, private val settings: AstaSettings) {

    /** Applies the saved mode at once (requestedOrientation re-lays out within a frame or two). */
    fun apply() {
        val wanted = mapping(settings.orientation)
        if (activity.requestedOrientation != wanted) activity.requestedOrientation = wanted
    }

    fun mapping(mode: OrientationMode): Int = map(mode)

    /** Day: system crossfade; night: cut (no animation, so the dark room is not lit up). */
    fun setNight(night: Boolean) {
        val anim = if (night) {
            WindowManager.LayoutParams.ROTATION_ANIMATION_JUMPCUT
        } else {
            WindowManager.LayoutParams.ROTATION_ANIMATION_CROSSFADE
        }
        val lp = activity.window.attributes
        if (lp.rotationAnimation != anim) {
            lp.rotationAnimation = anim
            activity.window.attributes = lp
        }
    }

    companion object {
        fun map(mode: OrientationMode): Int = when (mode) {
            OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            OrientationMode.LOCK_LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationMode.LOCK_PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }
}
