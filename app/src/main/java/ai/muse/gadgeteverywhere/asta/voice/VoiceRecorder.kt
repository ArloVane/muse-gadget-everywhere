package ai.muse.gadgeteverywhere.asta.voice

import android.content.Context
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.SystemClock
import java.io.File

/**
 * Android edge of the recorder (task 5.2): Opus in OGG, mono, 16 kHz via [MediaRecorder]
 * (API 29+; [start] refuses older systems at runtime). Main thread only. Writes to a dot-prefixed `.part` file (unreadable by `file.read`,
 * whose path fence rejects dotfiles) and renames it to the final name only when complete, so
 * Muse can never read half a recording. Limits and naming come from [VoiceRecordPolicy].
 */
class VoiceRecorder(private val context: Context, private val handler: Handler) {

    interface Listener {
        /** Recording stopped (Selesai or max duration): latency marker T0. */
        fun onStopped()
        /** Peak amplitude 0..32767 about every 100 ms (drives the listening strip). */
        fun onLevel(amplitude: Int)
        fun onOutcome(outcome: Outcome)
    }

    sealed interface Outcome {
        /** File is final in the workspace (marker T1). */
        data class Done(val file: File, val durationMs: Long, val sizeBytes: Long, val peakAmplitude: Int) : Outcome
        /** Nothing was captured (stop() failed right after start). */
        object Empty : Outcome
        object Cancelled : Outcome
        data class Failed(val reason: String) : Outcome
    }

    private var recorder: MediaRecorder? = null
    private var listener: Listener? = null
    private var part: File? = null
    private var target: File? = null
    private var startedAt = 0L
    private var maxSeconds = VoiceRecordPolicy.DEFAULT_SECONDS
    private var peak = 0

    val isActive: Boolean get() = recorder != null

    /** [SystemClock.elapsedRealtime] when audio capture started; 0 while idle. */
    val startedAtMs: Long get() = if (recorder != null) startedAt else 0L

    private val poll = object : Runnable {
        override fun run() {
            val r = recorder ?: return
            val amp = try { r.maxAmplitude } catch (_: RuntimeException) { 0 }
            if (amp > peak) peak = amp
            listener?.onLevel(amp)
            handler.postDelayed(this, POLL_MS)
        }
    }

    private val maxStop = Runnable { finish() }

    /** Starts capture into [dir]/[name]. Throws IllegalStateException when the mic cannot open. */
    @android.annotation.SuppressLint("InlinedApi") // OGG/OPUS constants: guarded by the SDK check below
    fun start(dir: File, name: String, maxSeconds: Int, listener: Listener) {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { RecordRefusal.UNSUPPORTED.message }
        check(recorder == null) { VoiceRecordPolicy.NAME + ": " + RecordRefusal.IN_PROGRESS.message }
        dir.mkdirs()
        val partFile = File(dir, ".$name.part").also { it.delete() }
        @Suppress("DEPRECATION")
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else MediaRecorder()
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC)
            r.setOutputFormat(MediaRecorder.OutputFormat.OGG)
            r.setAudioEncoder(MediaRecorder.AudioEncoder.OPUS)
            r.setAudioSamplingRate(VoiceRecordPolicy.SAMPLE_RATE)
            r.setAudioChannels(VoiceRecordPolicy.CHANNELS)
            r.setAudioEncodingBitRate(VoiceRecordPolicy.BITRATE)
            r.setOutputFile(partFile.path)
            r.prepare()
            r.start()
        } catch (_: Exception) {
            try { r.release() } catch (_: RuntimeException) {}
            partFile.delete()
            throw IllegalStateException("microphone could not be opened")
        }
        recorder = r
        this.listener = listener
        part = partFile
        target = File(dir, name)
        startedAt = SystemClock.elapsedRealtime()
        this.maxSeconds = maxSeconds
        peak = 0
        handler.postDelayed(poll, POLL_MS)
        handler.postDelayed(maxStop, maxSeconds * 1000L)
    }

    /** Selesai (or max duration): stop, finalize, report [Outcome.Done] / [Outcome.Failed]. */
    fun finish() {
        val r = recorder ?: return
        val l = listener
        val stoppedAt = SystemClock.elapsedRealtime()
        l?.onStopped()
        val ok = stopAndRelease(r)
        val partFile = part
        val finalFile = target
        clear()
        if (!ok || partFile == null || finalFile == null) {
            partFile?.delete()
            // MediaRecorder.stop() throws when no audio was captured at all: an empty recording.
            l?.onOutcome(Outcome.Empty)
            return
        }
        if (!partFile.renameTo(finalFile)) {
            partFile.delete()
            l?.onOutcome(Outcome.Failed("recording file could not be saved"))
            return
        }
        val duration = VoiceRecordPolicy.durationMs(startedAt, stoppedAt, maxSeconds)
        l?.onOutcome(Outcome.Done(finalFile, duration, finalFile.length(), peakSeen))
    }

    /** Batal: stop without a file. */
    fun cancel() {
        val r = recorder ?: return
        val l = listener
        stopAndRelease(r)
        part?.delete()
        clear()
        l?.onOutcome(Outcome.Cancelled)
    }

    private var peakSeen = 0

    private fun stopAndRelease(r: MediaRecorder): Boolean {
        handler.removeCallbacks(poll)
        handler.removeCallbacks(maxStop)
        peakSeen = peak
        val ok = try { r.stop(); true } catch (_: RuntimeException) { false }
        try { r.release() } catch (_: RuntimeException) {}
        return ok
    }

    private fun clear() {
        recorder = null
        listener = null
        part = null
        target = null
    }

    companion object {
        private const val POLL_MS = 100L

        /** Another app is recording right now (best effort; Android hides other apps' details). */
        fun micBusy(context: Context): Boolean = try {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.activeRecordingConfigurations.isNotEmpty()
        } catch (_: RuntimeException) {
            false
        }

        /** Peak amplitude → the RMS-dB-like scale of the v1 listening strip (-2..10). */
        fun stripRms(amplitude: Int): Float =
            -2f + 12f * Math.sqrt(amplitude.coerceIn(0, 32767) / 32767.0).toFloat()
    }
}
