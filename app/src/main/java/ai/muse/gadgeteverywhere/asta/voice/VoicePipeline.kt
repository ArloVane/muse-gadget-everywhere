package ai.muse.gadgeteverywhere.asta.voice

/**
 * The single branch point of the voice loop (spec voice-loop, D17; task 5.8). There is NO router:
 * the choice depends only on the owner's backup switch, never on network quality or accuracy.
 */
enum class VoicePipeline {
    /** Default: record → `voice.audio` → Muse transcribes (cloud) → `speech.say`. */
    CLOUD_RECORD,

    /** Backup switch on: v1 path (`SpeechListener` with WhisperIME → `voice.text`), `mode=lokal`. */
    LOCAL_RECOGNIZER;

    val mode: VoiceMode get() = if (this == CLOUD_RECORD) VoiceMode.CLOUD else VoiceMode.LOCAL

    companion object {
        fun choose(backupSwitchOn: Boolean): VoicePipeline = if (backupSwitchOn) LOCAL_RECOGNIZER else CLOUD_RECORD
    }
}

/**
 * Honest end states of a voice turn (spec voice-loop). Shown in the red error card with the
 * "Ulang" button; separate from v1 `ErrorCause` so v1 wording stays untouched.
 */
enum class VoiceError(val text: String) {
    NO_MUSE("Tidak ada koneksi ke Muse — percakapan suara butuh internet"),
    PERMISSION("Izin mikrofon belum diberikan — izinkan dulu, lalu ketuk Ulang"),
    MIC_BUSY("Mikrofon sedang dipakai aplikasi lain"),
    RECORDER("Perekam suara gagal — coba lagi"),
    EMPTY("Tidak ada suara yang terekam — coba lagi"),
    NO_ANSWER("Belum ada jawaban dalam 30 detik — coba lagi"),
    UNSUPPORTED("Perekaman suara butuh Android 10 atau lebih baru"),
    NO_RECOGNIZER("Pengenal suara tidak tersedia"),
    EVENTS_OFF("Kirim event ke Muse masih mati — nyalakan di Panel Kontrol");

    companion object {
        /** Command refusal → what the owner sees when the refusal came from their own tap. */
        fun from(refusal: RecordRefusal): VoiceError = when (refusal) {
            RecordRefusal.UNSUPPORTED -> UNSUPPORTED
            RecordRefusal.PERMISSION -> PERMISSION
            RecordRefusal.MIC_BUSY -> MIC_BUSY
            RecordRefusal.IN_PROGRESS, RecordRefusal.QUIET, RecordRefusal.NO_INDICATOR, RecordRefusal.BUSY -> RECORDER
        }
    }
}
