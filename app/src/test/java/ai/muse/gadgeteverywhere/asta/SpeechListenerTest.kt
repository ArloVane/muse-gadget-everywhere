package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.session.SpeechEngine
import ai.muse.gadgeteverywhere.asta.session.SpeechListener
import ai.muse.gadgeteverywhere.asta.session.SpeechOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechListenerTest {
    private class FakeEngine : SpeechEngine {
        var starts = 0
        var onRms: ((Float) -> Unit)? = null
        var onResult: ((String) -> Unit)? = null
        var onError: ((Int) -> Unit)? = null
        override var isListening = false
        override fun start(onRms: (Float) -> Unit, onResult: (String) -> Unit, onError: (Int) -> Unit) {
            starts++
            isListening = true
            this.onRms = onRms; this.onResult = onResult; this.onError = onError
        }
        override fun stop() { isListening = false }
        override fun cancel() { isListening = false }
    }

    private val outcomes = mutableListOf<SpeechOutcome>()

    private fun listener(engine: FakeEngine, perm: Boolean = true, rec: Boolean = true) =
        SpeechListener(engine, { perm }, { rec }) { outcomes += it }

    @Test fun listener_permission_denied_emits_denied_without_starting_engine() {
        val e = FakeEngine()
        listener(e, perm = false).begin()
        assertEquals(listOf<SpeechOutcome>(SpeechOutcome.PermissionDenied), outcomes)
        assertEquals(0, e.starts)
    }

    @Test fun listener_no_recognizer_emits_no_recognizer() {
        val e = FakeEngine()
        listener(e, rec = false).begin()
        assertEquals(listOf<SpeechOutcome>(SpeechOutcome.NoRecognizer), outcomes)
        assertEquals(0, e.starts)
    }

    @Test fun listener_result_emits_text() {
        val e = FakeEngine()
        listener(e).begin()
        e.onResult!!("jam berapa")
        assertEquals(listOf<SpeechOutcome>(SpeechOutcome.Text("jam berapa")), outcomes)
    }

    @Test fun listener_no_rms_still_ok() {
        val e = FakeEngine()
        listener(e).begin()
        assertTrue(e.isListening)
        e.onResult!!("halo")
        assertEquals(1, outcomes.size)
    }

    @Test fun listener_error_emits_failure_and_level_passes_through() {
        val e = FakeEngine()
        listener(e).begin()
        e.onRms!!(3f)
        e.onError!!(7)
        assertEquals(listOf(SpeechOutcome.Level(3f), SpeechOutcome.Failure(7)), outcomes)
    }

    @Test fun listener_begin_while_already_listening_does_not_restart() {
        val e = FakeEngine()
        val l = listener(e)
        l.begin()
        l.begin()
        assertEquals(1, e.starts)
        l.cancel()
        assertFalse(e.isListening)
    }
}
