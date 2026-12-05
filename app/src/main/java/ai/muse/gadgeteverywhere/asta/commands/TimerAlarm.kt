package ai.muse.gadgeteverywhere.asta.commands

import android.content.Context
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Timer finish sound (task 3.6, design D7): the system default alarm tone (`TYPE_ALARM`, no new
 * audio asset) on the alarm stream (`USAGE_ALARM`), until [stop] (owner touch) or [MAX_RING_MS].
 * Main thread only. **[verifikasi di device]** that USAGE_ALARM beats media volume 0 / LineageOS DND.
 */
class TimerAlarm(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private var ringtone: Ringtone? = null
    private var stopAtMs = 0L

    val ringing: Boolean get() = ringtone != null

    private val keepAlive = object : Runnable {
        override fun run() {
            val r = ringtone ?: return
            if (android.os.SystemClock.elapsedRealtime() >= stopAtMs) {
                stop()
                return
            }
            // API < 28 has no setLooping: restart the tone when it ends.
            if (!r.isPlaying) r.play()
            handler.postDelayed(this, LOOP_CHECK_MS)
        }
    }

    fun start() {
        stop()
        val uri = RingtoneManager.getActualDefaultRingtoneUri(context, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return
        val r = RingtoneManager.getRingtone(context, uri) ?: return
        r.audioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (Build.VERSION.SDK_INT >= 28) r.isLooping = true
        ringtone = r
        stopAtMs = android.os.SystemClock.elapsedRealtime() + MAX_RING_MS
        try {
            r.play()
        } catch (e: RuntimeException) {
            ringtone = null
            return
        }
        handler.postDelayed(keepAlive, LOOP_CHECK_MS)
    }

    fun stop() {
        handler.removeCallbacks(keepAlive)
        val r = ringtone ?: return
        ringtone = null
        try { r.stop() } catch (_: RuntimeException) {}
    }

    companion object {
        const val MAX_RING_MS = 60_000L
        private const val LOOP_CHECK_MS = 1_000L
    }
}
