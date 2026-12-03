package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.AvatarEvent
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.TimeoutKind
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.session.MainPoster
import ai.muse.gadgeteverywhere.asta.session.SessionObserver
import ai.muse.gadgeteverywhere.asta.session.SpeechEngine
import ai.muse.gadgeteverywhere.asta.session.TimerPort
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AstaSessionRound1Test {
    private class FakeTimers : TimerPort {
        val pending = LinkedHashMap<TimeoutKind, () -> Unit>()
        override fun schedule(kind: TimeoutKind, delayMs: Long, action: () -> Unit) { pending[kind] = action }
        override fun cancel(kind: TimeoutKind) { pending.remove(kind) }
        fun fire(kind: TimeoutKind) { pending.remove(kind)!!.invoke() }
    }

    private class FakeEngine : SpeechEngine {
        var starts = 0
        var cancels = 0
        override var isListening = false
        override fun start(onRms: (Float) -> Unit, onResult: (String) -> Unit, onError: (Int) -> Unit) {
            starts++; isListening = true
        }
        override fun stop() { isListening = false }
        override fun cancel() { cancels++; isListening = false }
    }

    private class Conn : SessionObserver {
        val connections = mutableListOf<Boolean>()
        override fun onAvatarState(from: AvatarState, to: AvatarState) {}
        override fun onLevel(rms: Float) {}
        override fun onConnection(connected: Boolean) { connections += connected }
    }

    private lateinit var timers: FakeTimers

    @Before fun setUp() {
        AstaSession.resetForTest()
        timers = FakeTimers()
        AstaSession.initCore(timers, MainPoster { it() })
    }

    @After fun tearDown() = AstaSession.resetForTest()

    private fun toIdle() {
        AstaSession.dispatch(AvatarEvent.ConnectionReady)
        timers.fire(TimeoutKind.BOOT)
        assertEquals(AvatarState.IDLE, AstaSession.machine.state)
    }

    private fun listening(engine: FakeEngine) {
        AstaSession.attachSpeech(engine, { true }, { true })
        toIdle()
        AstaSession.startListening()
        assertEquals(AvatarState.LISTENING, AstaSession.machine.state)
        assertTrue(engine.isListening)
    }

    @Test fun listening_timeout_cancels_active_speech() {
        val e = FakeEngine()
        listening(e)
        timers.fire(TimeoutKind.LISTENING)
        assertEquals(AvatarState.IDLE, AstaSession.machine.state)
        assertEquals(1, e.cancels)
        assertFalse(e.isListening)
    }

    @Test fun entering_error_from_listening_cancels_active_speech() {
        val e = FakeEngine()
        listening(e)
        AstaSession.dispatch(AvatarEvent.TtsError)
        assertEquals(AvatarState.ERROR, AstaSession.machine.state)
        assertFalse(e.isListening)
    }

    @Test fun speech_result_to_thinking_does_not_cancel_engine() {
        val e = FakeEngine()
        listening(e)
        val before = e.cancels
        AstaSession.dispatch(AvatarEvent.SpeechResult)
        assertEquals(AvatarState.THINKING, AstaSession.machine.state)
        assertEquals(before, e.cancels)
    }

    @Test fun unpaired_as_first_state_does_not_error_or_notify() {
        val c = Conn()
        AstaSession.addObserver(c)
        AstaSession.onConnectionState("unpaired")
        assertEquals(AvatarState.BOOT, AstaSession.machine.state)
        assertTrue(c.connections.isEmpty())
    }

    @Test fun connection_lost_only_after_connected() {
        AstaSession.onConnectionState("reconnecting")
        assertEquals(AvatarState.BOOT, AstaSession.machine.state)
        AstaSession.onConnectionState("connected")
        AstaSession.onConnectionState("unpaired")
        assertEquals(AvatarState.ERROR, AstaSession.machine.state)
    }

    @Test fun attach_speech_cancels_previous_engine() {
        val old = FakeEngine()
        AstaSession.attachSpeech(old, { true }, { true })
        AstaSession.attachSpeech(FakeEngine(), { true }, { true })
        assertEquals(1, old.cancels)
    }

    @Test fun start_listening_does_not_start_engine_when_mic_event_ignored() {
        val e = FakeEngine()
        AstaSession.attachSpeech(e, { true }, { true })
        // Still in BOOT: MicStarted is outside the transition table.
        AstaSession.startListening()
        assertEquals(AvatarState.BOOT, AstaSession.machine.state)
        assertEquals(0, e.starts)
    }

    @Test fun start_listening_again_while_listening_does_not_restart_engine() {
        val e = FakeEngine()
        listening(e)
        AstaSession.startListening()
        assertEquals(1, e.starts)
    }
}
