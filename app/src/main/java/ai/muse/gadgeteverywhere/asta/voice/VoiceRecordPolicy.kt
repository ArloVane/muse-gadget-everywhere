package ai.muse.gadgeteverywhere.asta.voice

import org.json.JSONObject

/** One recording file seen in `workspace/voice/` (name + last-modified wall clock). */
data class RecFile(val name: String, val modifiedMs: Long)

/**
 * Pure rules of `voice.record` and the recorder (spec voice-loop, task 5.2/5.3): parameter
 * validation, file naming (never speech text), retention (10 min / max 3 files), metadata and the
 * "empty recording" test. The Android recorder ([VoiceRecorder]) only executes these.
 */
object VoiceRecordPolicy {
    const val NAME = "voice.record"
    const val DIR = "voice"
    const val MIN_SECONDS = 1
    const val MAX_SECONDS = 30
    const val DEFAULT_SECONDS = 15
    const val RETENTION_MS = 10 * 60_000L
    const val MAX_FILES = 3
    const val MIN_DURATION_MS = 300L

    /**
     * Peak `MediaRecorder.getMaxAmplitude()` (0..32767) below which a recording counts as "no voice
     * energy". Conservative first value, not tuned: spike S3 / baseline data may adjust it.
     */
    const val MIN_PEAK_AMPLITUDE = 600

    const val FORMAT = "ogg/opus"
    const val SAMPLE_RATE = 16_000
    const val CHANNELS = 1
    const val BITRATE = 24_000

    private val FILE_RE = Regex("rec-[0-9]{1,16}-[0-9]{1,4}\\.ogg")

    /** `max_seconds`: optional whole number 1..30 (default 15); anything else is rejected. */
    fun parseMaxSeconds(params: JSONObject): Int {
        val keys = params.keys()
        while (keys.hasNext()) require(keys.next() == "max_seconds") { "unknown parameters" }
        if (!params.has("max_seconds") || params.isNull("max_seconds")) return DEFAULT_SECONDS
        val n = params.opt("max_seconds") as? Number ?: throw IllegalArgumentException("max_seconds must be integer")
        val d = n.toDouble()
        require(!d.isNaN() && !d.isInfinite() && d == Math.floor(d)) { "max_seconds must be integer" }
        require(d >= MIN_SECONDS && d <= MAX_SECONDS) { "max_seconds must be $MIN_SECONDS..$MAX_SECONDS" }
        return d.toInt()
    }

    /** Neutral file name: wall-clock ms + a sequence number; no words from the speech. */
    fun fileName(epochMs: Long, seq: Int): String = "rec-${epochMs.coerceAtLeast(0)}-${Math.floorMod(seq, 10_000)}.ogg"

    fun relativePath(name: String): String = "$DIR/$name"

    /** True only for names this app created ([fileName]); other workspace files are never touched. */
    fun isRecording(name: String): Boolean = FILE_RE.matches(name)

    /**
     * Files to delete at [nowMs]: recordings older than 10 min, then the oldest beyond
     * [keep] newest. Non-recording names are ignored entirely.
     */
    fun toDelete(files: List<RecFile>, nowMs: Long, keep: Int = MAX_FILES): List<RecFile> {
        val ours = files.filter { isRecording(it.name) }
        val (expired, fresh) = ours.partition { nowMs - it.modifiedMs > RETENTION_MS }
        val surplus = fresh.sortedWith(compareByDescending<RecFile> { it.modifiedMs }.thenByDescending { it.name }).drop(keep.coerceAtLeast(0))
        return expired + surplus
    }

    /** Too short (< 300 ms) or without voice energy → no `voice.audio` (spec: Rekaman kosong). */
    fun isEmpty(durationMs: Long, sizeBytes: Long, peakAmplitude: Int): Boolean =
        durationMs < MIN_DURATION_MS || sizeBytes <= 0 || peakAmplitude < MIN_PEAK_AMPLITUDE

    /** Clamp to the max duration + 200 ms tolerance of the spec (recorder timers may overshoot). */
    fun durationMs(startedMs: Long, stoppedMs: Long, maxSeconds: Int): Long =
        (stoppedMs - startedMs).coerceIn(0L, maxSeconds * 1000L + 200L)

    /** `voice.record` success payload (spec voice-loop: Perintah voice.record). */
    fun result(path: String, durationMs: Long, sizeBytes: Long): JSONObject = JSONObject()
        .put("ok", true).put("path", path).put("duration_ms", durationMs).put("size_bytes", sizeBytes)
        .put("format", FORMAT).put("sample_rate", SAMPLE_RATE).put("channels", CHANNELS)

    /** `voice.audio` event data: ONLY path + metadata (locked contract: never audio bytes, never text). */
    fun eventData(path: String, durationMs: Long, sizeBytes: Long): JSONObject = JSONObject()
        .put("path", path).put("duration_ms", durationMs).put("size_bytes", sizeBytes)
}

/** Why a recording cannot start (checked before the microphone is touched). */
enum class RecordRefusal(val message: String) {
    UNSUPPORTED("ogg/opus recording needs Android 10 or newer"),
    PERMISSION("microphone permission not granted"),
    IN_PROGRESS("recording in progress"),
    QUIET("quiet_hours"),
    MIC_BUSY("microphone is in use by another app"),
    NO_INDICATOR("recording indicator cannot be shown; open Asta home screen first"),
    BUSY("voice is busy (speaking or thinking)"),
}

/** Pure order of the refusal checks; null = may record. */
object RecordGate {
    fun check(
        apiSupported: Boolean,
        hasPermission: Boolean,
        recording: Boolean,
        quietBlocked: Boolean,
        micBusy: Boolean,
        indicatorVisible: Boolean,
    ): RecordRefusal? = when {
        !apiSupported -> RecordRefusal.UNSUPPORTED
        !hasPermission -> RecordRefusal.PERMISSION
        recording -> RecordRefusal.IN_PROGRESS
        quietBlocked -> RecordRefusal.QUIET
        micBusy -> RecordRefusal.MIC_BUSY
        !indicatorVisible -> RecordRefusal.NO_INDICATOR
        else -> null
    }
}
