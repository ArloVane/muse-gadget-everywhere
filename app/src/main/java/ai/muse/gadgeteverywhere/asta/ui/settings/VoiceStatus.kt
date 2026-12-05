package ai.muse.gadgeteverywhere.asta.ui.settings

/**
 * Pure read-only status lines of Pengaturan → Suara (spec voice-loop: Prasyarat setup; task 5.7).
 * Each returns (sentence, dot level). The Android side only gathers the facts.
 */
object VoiceStatus {
    const val SHERPA_PACKAGE = "org.woheller69.ttsengine"
    const val WHISPER_PACKAGE = "org.woheller69.whisper"

    /** Selectable default TTS languages (BCP-47 → label). id-ID first: it is the default. */
    val LANGUAGES: List<Pair<String, String>> = listOf("id-ID" to "Indonesia", "en-US" to "English", "ja-JP" to "日本語")

    /** Default TTS engine: SherpaTTS expected; another engine works but is not the setup's voice. */
    fun engine(defaultEngine: String?, sherpaInstalled: Boolean): Pair<String, HealthLevel> = when {
        defaultEngine == SHERPA_PACKAGE -> "SherpaTTS (mesin bawaan)" to HealthLevel.OK
        sherpaInstalled -> "SherpaTTS terpasang, tapi bukan mesin bawaan" to HealthLevel.WARN
        defaultEngine.isNullOrBlank() -> "Belum ada mesin suara" to HealthLevel.BAD
        else -> "Mesin lain: $defaultEngine" to HealthLevel.WARN
    }

    /** Language actually used by the last/next utterance; fallback = id-ID voice missing. */
    fun language(configured: String, used: String?, fallback: Boolean): Pair<String, HealthLevel> = when {
        used.isNullOrBlank() -> "Bawaan $configured (belum dipakai)" to HealthLevel.UNKNOWN
        fallback -> "$used — suara $configured tidak tersedia" to HealthLevel.WARN
        else -> used.orEmpty() to HealthLevel.OK
    }

    /** Voice conversations need Muse (thin client): no offline promise here. */
    fun muse(connected: Boolean?): Pair<String, HealthLevel> = when (connected) {
        true -> "Terhubung" to HealthLevel.OK
        false -> "Terputus — percakapan suara butuh internet" to HealthLevel.BAD
        null -> "Belum terhubung — percakapan suara butuh internet" to HealthLevel.UNKNOWN
    }

    fun microphone(granted: Boolean): Pair<String, HealthLevel> =
        if (granted) "Diizinkan" to HealthLevel.OK else "Belum diizinkan — diminta saat pertama mengetuk avatar" to HealthLevel.WARN

    /** WhisperIME is optional: only the manual backup switch uses it. */
    fun whisper(installed: Boolean, backupOn: Boolean): Pair<String, HealthLevel> = when {
        installed -> "Terpasang (opsional)" to HealthLevel.OK
        backupOn -> "Tidak terpasang — saklar cadangan tidak bisa dipakai" to HealthLevel.BAD
        else -> "Tidak terpasang (opsional)" to HealthLevel.UNKNOWN
    }
}
