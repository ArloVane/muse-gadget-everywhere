package ai.muse.gadgeteverywhere.asta.session

/** Thin seam over the platform recognizer so the session logic is JVM-testable. */
interface SpeechEngine {
    fun start(onRms: (Float) -> Unit, onResult: (String) -> Unit, onError: (Int) -> Unit)
    fun stop()
    fun cancel()
    val isListening: Boolean
}

sealed interface SpeechOutcome {
    data class Text(val value: String) : SpeechOutcome
    object PermissionDenied : SpeechOutcome
    object NoRecognizer : SpeechOutcome
    data class Failure(val code: Int) : SpeechOutcome
    data class Level(val rms: Float) : SpeechOutcome
}

/**
 * Drives one listening turn. Never throws for missing permission / recognizer: it reports an
 * outcome instead (Review Focus 4). If the engine is already listening (e.g. the Activity was
 * recreated while the session kept the mic), [begin] does not restart it.
 */
class SpeechListener(
    private val engine: SpeechEngine,
    private val hasPermission: () -> Boolean,
    private val hasRecognizer: () -> Boolean,
    private val sink: (SpeechOutcome) -> Unit,
) {
    fun begin() {
        if (!hasPermission()) { sink(SpeechOutcome.PermissionDenied); return }
        if (!hasRecognizer()) { sink(SpeechOutcome.NoRecognizer); return }
        if (engine.isListening) return
        engine.start(
            onRms = { sink(SpeechOutcome.Level(it)) },
            onResult = { sink(SpeechOutcome.Text(it)) },
            onError = { sink(SpeechOutcome.Failure(it)) },
        )
    }

    fun cancel() = engine.cancel()
}
