package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.AvatarEvent
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.TimeoutKind
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.session.ErrorCause
import ai.muse.gadgeteverywhere.asta.session.MainPoster
import ai.muse.gadgeteverywhere.asta.session.SessionObserver
import ai.muse.gadgeteverywhere.asta.session.SpeechEngine
import ai.muse.gadgeteverywhere.asta.session.TimerPort
import ai.muse.gadgeteverywhere.asta.ui.SentenceSplitter
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Session parts added for the overlays: caption index, error cause, offline time, proactive speech. */
class AstaSessionCaptionTest {
    private class Timers : TimerPort {
        val pending = LinkedHashMap<TimeoutKind, () -> Unit>()
        override fun schedule(kind: TimeoutKind, delayMs: Long, action: () -> Unit) { pending[kind] = action }
        override fun cancel(kind: TimeoutKind) { pending.remove(kind) }
        fun fire(kind: TimeoutKind) { pending.remove(kind)!!.invoke() }
    }

    private class Captions : SessionObserver {
        val indices = mutableListOf<Int>()
        val states = mutableListOf<AvatarState>()
        override fun onAvatarState(from: AvatarState, to: AvatarState) { states += to }
        override fun onLevel(rms: Float) {}
        override fun onConnection(connected: Boolean) {}
        override fun onCaption(index: Int) { indices += index }
    }

    private lateinit var timers: Timers

    @Before fun setUp() {
        AstaSession.resetForTest()
        timers = Timers()
        AstaSession.initCore(timers, MainPoster { it() })
        AstaSession.dispatch(AvatarEvent.ConnectionReady)
        timers.fire(TimeoutKind.BOOT)
    }

    @After fun tearDown() = AstaSession.resetForTest()

    @Test
    fun caption_advances_per_sentence_and_never_goes_back() {
        val obs = Captions()
        AstaSession.addObserver(obs)
        AstaSession.beginCaption(SentenceSplitter.split("Halo. Ini jawaban."))
        assertEquals(listOf("Halo.", "Ini jawaban."), AstaSession.captionSentences)
        assertEquals(0, AstaSession.ui.captionIndex)
        AstaSession.captionAt(1)
        assertEquals(1, AstaSession.ui.captionIndex)
        AstaSession.captionAt(0) // late / duplicate callback: ignored
        AstaSession.captionAt(5) // out of range: ignored
        assertEquals(1, AstaSession.ui.captionIndex)
        assertEquals(listOf(0, 1), obs.indices)
    }

    @Test
    fun caption_survives_observer_swap() {
        AstaSession.beginCaption(listOf("Satu.", "Dua.", "Tiga."))
        AstaSession.captionAt(1)
        // Rotation: the old tree's observer goes, a new one comes; nothing restarts the caption.
        val fresh = Captions()
        AstaSession.addObserver(fresh)
        assertEquals(1, AstaSession.ui.captionIndex)
        assertTrue(fresh.indices.isEmpty())
    }

    @Test
    fun proactive_tts_animates_from_idle() {
        val obs = Captions()
        AstaSession.addObserver(obs)
        AstaSession.dispatch(AvatarEvent.TtsStarted)
        assertEquals(AvatarState.SPEAKING, AstaSession.machine.state)
        AstaSession.dispatch(AvatarEvent.TtsDone)
        assertEquals(AvatarState.IDLE, AstaSession.machine.state)
        assertEquals(listOf(AvatarState.SPEAKING, AvatarState.IDLE), obs.states)
    }

    @Test
    fun error_cause_follows_the_failure() {
        val engine = object : SpeechEngine {
            override var isListening = false
            override fun start(onRms: (Float) -> Unit, onResult: (String) -> Unit, onError: (Int) -> Unit) { isListening = true }
            override fun stop() { isListening = false }
            override fun cancel() { isListening = false }
        }
        AstaSession.attachSpeech(engine, { false }, { true })
        AstaSession.startListening()
        assertEquals(AvatarState.ERROR, AstaSession.machine.state)
        assertEquals(ErrorCause.PERMISSION, AstaSession.errorCause)

        timers.fire(TimeoutKind.ERROR)
        AstaSession.dispatch(AvatarEvent.TtsError)
        assertEquals(ErrorCause.SPEECH_OUTPUT, AstaSession.errorCause)
    }

    @Test
    fun connection_loss_marks_offline_time() {
        AstaSession.onConnection(true)
        assertEquals(0L, AstaSession.offlineSinceMs)
        AstaSession.onConnection(false)
        assertTrue(AstaSession.offlineSinceMs > 0L)
        assertEquals(ErrorCause.OFFLINE, AstaSession.errorCause)
        AstaSession.onConnection(true)
        assertEquals(0L, AstaSession.offlineSinceMs)
    }
}
