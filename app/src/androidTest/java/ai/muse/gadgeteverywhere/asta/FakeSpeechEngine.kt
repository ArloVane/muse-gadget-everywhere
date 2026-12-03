package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.session.SpeechEngine

/** Engine that stays "listening" until the test delivers a result or error. */
class FakeSpeechEngine : SpeechEngine {
    @Volatile override var isListening: Boolean = false
    @Volatile var errorCount: Int = 0
    @Volatile var startCount: Int = 0
    private var resultCb: ((String) -> Unit)? = null
    private var errorCb: ((Int) -> Unit)? = null

    override fun start(onRms: (Float) -> Unit, onResult: (String) -> Unit, onError: (Int) -> Unit) {
        startCount++
        isListening = true
        resultCb = onResult
        errorCb = { code -> errorCount++; onError(code) }
    }

    override fun stop() { isListening = false }
    override fun cancel() { isListening = false }

    fun deliver(text: String) {
        isListening = false
        resultCb?.invoke(text)
    }

    fun fail(code: Int) {
        isListening = false
        errorCb?.invoke(code)
    }
}
