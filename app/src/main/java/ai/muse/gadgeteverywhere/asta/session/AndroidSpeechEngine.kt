package ai.muse.gadgeteverywhere.asta.session

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

/**
 * Real [SpeechEngine] over [SpeechRecognizer]. All recognizer calls happen on the main thread
 * (platform requirement). Prefers the on-device recognizer when available (API 31+), like
 * VoiceActivity does for its offline toggle. [onError]/[onResult] fire at most once per start.
 */
class AndroidSpeechEngine(context: Context) : SpeechEngine {
    private val appContext: Context = context.applicationContext ?: context
    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    @Volatile override var isListening: Boolean = false
        private set

    fun isAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(appContext) ||
            (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext))

    override fun start(onRms: (Float) -> Unit, onResult: (String) -> Unit, onError: (Int) -> Unit) {
        // Aliases: the RecognitionListener overrides below shadow the names onError/onRms.
        val emitRms = onRms
        val emitResult = onResult
        val emitError = onError
        isListening = true
        runMain {
            destroyRecognizer() // keeps isListening = true (set above)
            val onDevice = Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)
            val r = try {
                if (onDevice) SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
                else SpeechRecognizer.createSpeechRecognizer(appContext)
            } catch (_: RuntimeException) {
                null
            }
            if (r == null) {
                isListening = false
                emitError(SpeechRecognizer.ERROR_CLIENT)
                return@runMain
            }
            recognizer = r
            r.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) { if (recognizer === r) emitRms(rmsdB) }
                override fun onBufferReceived(buffer: ByteArray?) {}
                // v2 latency marker T0 of mode=lokal (backup switch); measurement only.
                override fun onEndOfSpeech() { if (recognizer === r) ai.muse.gadgeteverywhere.asta.voice.VoiceTurns.onLocalEndOfSpeech() }
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
                override fun onError(error: Int) {
                    if (recognizer !== r) return
                    releaseNow()
                    emitError(error)
                }
                override fun onResults(results: Bundle?) {
                    if (recognizer !== r) return
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    releaseNow()
                    if (text.isNullOrBlank()) emitError(SpeechRecognizer.ERROR_NO_MATCH) else emitResult(text)
                }
            })
            try {
                r.startListening(
                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, onDevice),
                )
                isListening = true
            } catch (_: RuntimeException) {
                releaseNow()
                emitError(SpeechRecognizer.ERROR_CLIENT)
            }
        }
    }

    override fun stop() = runMain { recognizer?.stopListening() }

    override fun cancel() = runMain { releaseNow() }

    /** Main thread only. */
    private fun releaseNow() {
        isListening = false
        destroyRecognizer()
    }

    /** Main thread only. Does not touch [isListening]. */
    private fun destroyRecognizer() {
        val r = recognizer
        recognizer = null
        if (r != null) {
            try { r.cancel() } catch (_: RuntimeException) {}
            try { r.destroy() } catch (_: RuntimeException) {}
        }
    }

    private fun runMain(block: () -> Unit) {
        if (Looper.myLooper() === Looper.getMainLooper()) block() else main.post(block)
    }
}
