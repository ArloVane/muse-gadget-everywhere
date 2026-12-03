package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.AvatarEvent
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.TimeoutKind
import ai.muse.gadgeteverywhere.asta.layout.AstaScreen
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.session.HomeUiState
import ai.muse.gadgeteverywhere.asta.session.MainPoster
import ai.muse.gadgeteverywhere.asta.session.SessionObserver
import ai.muse.gadgeteverywhere.asta.session.TimerPort
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AstaSessionTest {
    private class FakeTimers : TimerPort {
        val pending = LinkedHashMap<TimeoutKind, () -> Unit>()
        override fun schedule(kind: TimeoutKind, delayMs: Long, action: () -> Unit) { pending[kind] = action }
        override fun cancel(kind: TimeoutKind) { pending.remove(kind) }
        fun fire(kind: TimeoutKind) { pending.remove(kind)!!.invoke() }
    }

    private class Recorder : SessionObserver {
        val transitions = mutableListOf<Pair<AvatarState, AvatarState>>()
        val connections = mutableListOf<Boolean>()
        override fun onAvatarState(from: AvatarState, to: AvatarState) { transitions += from to to }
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

    @Test fun session_starts_in_boot_and_schedules_boot_timer() {
        assertEquals(AvatarState.BOOT, AstaSession.machine.state)
        assertTrue(timers.pending.containsKey(TimeoutKind.BOOT))
    }

    @Test fun session_observer_removed_gets_no_events() {
        val r = Recorder()
        AstaSession.addObserver(r)
        toIdle()
        val n = r.transitions.size
        assertTrue(n > 0)
        AstaSession.removeObserver(r)
        AstaSession.dispatch(AvatarEvent.Tap)
        assertEquals(n, r.transitions.size)
        assertEquals(AvatarState.LISTENING, AstaSession.machine.state)
    }

    @Test fun session_state_survives_observer_swap() {
        val first = Recorder()
        AstaSession.addObserver(first)
        toIdle()
        AstaSession.dispatch(AvatarEvent.Tap)
        AstaSession.ui = HomeUiState(screen = AstaScreen.TODAY, captionIndex = 2)
        val stateBefore = AstaSession.machine.state
        val uiBefore = AstaSession.ui

        AstaSession.removeObserver(first)
        AstaSession.addObserver(Recorder())

        assertEquals(stateBefore, AstaSession.machine.state)
        assertEquals(uiBefore, AstaSession.ui)
    }

    @Test fun tts_done_while_idle_is_ignored() {
        toIdle()
        val r = Recorder()
        AstaSession.addObserver(r)
        AstaSession.dispatch(AvatarEvent.TtsDone)
        assertEquals(AvatarState.IDLE, AstaSession.machine.state)
        assertTrue(r.transitions.isEmpty())
    }

    @Test fun timeout_effect_is_fed_back_as_timeout_event() {
        toIdle()
        AstaSession.dispatch(AvatarEvent.Tap)
        assertEquals(AvatarState.LISTENING, AstaSession.machine.state)
        timers.fire(TimeoutKind.LISTENING)
        assertEquals(AvatarState.IDLE, AstaSession.machine.state)
    }

    @Test fun leaving_a_state_cancels_its_timer() {
        toIdle()
        AstaSession.dispatch(AvatarEvent.Tap)
        assertFalse(timers.pending.containsKey(TimeoutKind.SLEEP))
        assertTrue(timers.pending.containsKey(TimeoutKind.LISTENING))
    }

    @Test fun connection_updates_are_deduplicated_and_notify_observers() {
        val r = Recorder()
        AstaSession.addObserver(r)
        AstaSession.onConnectionState("starting")
        AstaSession.onConnectionState("connected")
        AstaSession.onConnectionState("connected")
        AstaSession.onConnectionState("reconnecting")
        assertEquals(listOf(true, false), r.connections)
        assertEquals(AvatarState.ERROR, AstaSession.machine.state)
    }

    @Test fun quiet_gate_lets_commands_through_without_settings() {
        // No settings in JVM init: isQuiet is false, so proactive speech passes.
        AstaSession.quietGate.checkProactive("speech.say")
    }
}
