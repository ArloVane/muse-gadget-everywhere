package ai.muse.gadgeteverywhere.asta.voice

import java.io.File

/** Conversation pipeline of one latency row (spec voice-loop: `mode` ∈ cloud|lokal). */
enum class VoiceMode(val key: String) { CLOUD("cloud"), LOCAL("lokal") }

/**
 * Stage markers (spec voice-loop, Instrumentasi latensi).
 * Cloud: T0 recording stopped, T1 audio file final, T2 `voice.audio` emitted, T3 first `file.read`
 * of the recording (optional), T4 first `speech.say` after T2, T5 first TTS `onStart`.
 * Lokal (backup switch, v1 definitions): T0 `onEndOfSpeech`, T1 `onResults`, T2 `voice.text`
 * emitted, T3 never, T4 `speech.say`, T5 TTS `onStart`.
 */
enum class Mark { T0, T1, T2, T3, T4, T5 }

/**
 * Pure per-conversation marker set (task 5.1). Monotonic clock injected; only the FIRST value of a
 * marker counts (a second `speech.say` or TTS start never moves it). Holds numbers only — no
 * transcript, answer text or path ever enters a trace.
 */
class LatencyTrace(val mode: VoiceMode, private val clockMs: () -> Long) {
    private val at = LongArray(Mark.values().size) { UNSET }

    /** Records [m] now unless already set. Returns true when this call set it. */
    fun mark(m: Mark): Boolean {
        if (at[m.ordinal] != UNSET) return false
        at[m.ordinal] = clockMs()
        return true
    }

    fun has(m: Mark): Boolean = at[m.ordinal] != UNSET

    /** Monotonic ms of [m], or null. */
    fun at(m: Mark): Long? = at[m.ordinal].takeIf { it != UNSET }

    /** One CSV row; see [LatencyCsv.HEADER]. */
    fun row(epochMs: Long, success: Boolean): String = LatencyCsv.row(epochMs, mode, at(Mark.T0), at(Mark.T1),
        at(Mark.T2), at(Mark.T3), at(Mark.T4), at(Mark.T5), success)

    private companion object {
        const val UNSET = Long.MIN_VALUE
    }
}

/**
 * Pure CSV rules for `filesDir/asta-state/voice-latency.csv`: header + ≤ [MAX_ROWS] data rows
 * (oldest dropped). A column is empty when either of its markers is missing or the difference
 * would be negative (clock misuse is never written as data). Without T3, `T3-T2` and `T4-T3` stay
 * empty; the summary script derives the combined T4−T2 from the total.
 */
object LatencyCsv {
    const val HEADER = "waktu_epoch,mode,T1-T0,T2-T1,T3-T2,T4-T3,T5-T4,T5-T0,sukses"
    const val MAX_ROWS = 500

    fun row(epochMs: Long, mode: VoiceMode, t0: Long?, t1: Long?, t2: Long?, t3: Long?, t4: Long?, t5: Long?, success: Boolean): String =
        listOf(
            epochMs.toString(), mode.key,
            diff(t1, t0), diff(t2, t1), diff(t3, t2), diff(t4, t3), diff(t5, t4), diff(t5, t0),
            if (success) "1" else "0",
        ).joinToString(",")

    private fun diff(later: Long?, earlier: Long?): String {
        if (later == null || earlier == null) return ""
        val d = later - earlier
        return if (d >= 0) d.toString() else ""
    }

    /** [existing] file lines (header optional) + [row] → header + the newest ≤ [max] rows. */
    fun append(existing: List<String>, row: String, max: Int = MAX_ROWS): List<String> {
        val data = existing.filter { it.isNotBlank() && it != HEADER } + row
        return listOf(HEADER) + data.takeLast(max)
    }
}

/** Appends rows to the CSV file (trimmed on every write). Thread-safe; I/O errors are swallowed. */
class LatencyLog(private val file: File) {
    @Synchronized
    fun write(row: String) {
        try {
            file.parentFile?.mkdirs()
            val lines = if (file.isFile) file.readLines() else emptyList()
            val out = LatencyCsv.append(lines, row)
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(out.joinToString("\n", postfix = "\n"))
            if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
        } catch (_: Exception) {
            // Measurement must never change behaviour (spec: ≤ 5 ms, no behaviour change).
        }
    }

    companion object {
        const val DIR = "asta-state"
        const val NAME = "voice-latency.csv"
    }
}
