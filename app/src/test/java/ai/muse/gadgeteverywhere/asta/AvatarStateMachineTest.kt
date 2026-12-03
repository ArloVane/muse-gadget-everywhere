package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.AvatarEffect
import ai.muse.gadgeteverywhere.asta.avatar.AvatarEvent
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.AvatarStateMachine
import ai.muse.gadgeteverywhere.asta.avatar.TimeoutKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarStateMachineTest {

    private fun allEvents(): List<AvatarEvent> = listOf(
        AvatarEvent.AppStarted, AvatarEvent.ConnectionReady, AvatarEvent.ConnectionLost,
        AvatarEvent.Tap, AvatarEvent.MicStarted, AvatarEvent.SpeechResult,
        AvatarEvent.Cancelled, AvatarEvent.RecognizerError, AvatarEvent.TtsStarted,
        AvatarEvent.TtsDone, AvatarEvent.TtsError, AvatarEvent.Interaction,
    ) + TimeoutKind.values().map { AvatarEvent.Timeout(it) }

    private fun machineIn(s: AvatarState) = AvatarStateMachine(initialState = s)

    @Test
    fun transition_table() {
        data class Row(val from: AvatarState, val event: AvatarEvent, val to: AvatarState)
        val rows = mutableListOf(
            Row(AvatarState.IDLE, AvatarEvent.Tap, AvatarState.LISTENING),
            Row(AvatarState.IDLE, AvatarEvent.MicStarted, AvatarState.LISTENING),
            Row(AvatarState.LISTENING, AvatarEvent.SpeechResult, AvatarState.THINKING),
            Row(AvatarState.LISTENING, AvatarEvent.Cancelled, AvatarState.IDLE),
            Row(AvatarState.LISTENING, AvatarEvent.RecognizerError, AvatarState.ERROR),
            Row(AvatarState.THINKING, AvatarEvent.TtsStarted, AvatarState.SPEAKING),
            // Spec deviation requested by Asta (sesi 3/5): proactive speech from IDLE animates the mouth.
            Row(AvatarState.IDLE, AvatarEvent.TtsStarted, AvatarState.SPEAKING),
            Row(AvatarState.THINKING, AvatarEvent.Timeout(TimeoutKind.THINKING), AvatarState.IDLE),
            Row(AvatarState.SPEAKING, AvatarEvent.TtsDone, AvatarState.IDLE),
            Row(AvatarState.ERROR, AvatarEvent.Timeout(TimeoutKind.ERROR), AvatarState.IDLE),
            Row(AvatarState.IDLE, AvatarEvent.Timeout(TimeoutKind.SLEEP), AvatarState.SLEEP),
            Row(AvatarState.SLEEP, AvatarEvent.Interaction, AvatarState.IDLE),
            Row(AvatarState.SLEEP, AvatarEvent.Tap, AvatarState.IDLE),
        )
        for (s in AvatarState.values()) {
            rows += Row(s, AvatarEvent.ConnectionLost, AvatarState.ERROR)
            rows += Row(s, AvatarEvent.RecognizerError, AvatarState.ERROR)
            rows += Row(s, AvatarEvent.TtsError, AvatarState.ERROR)
            rows += Row(s, AvatarEvent.AppStarted, AvatarState.BOOT)
        }
        for (r in rows) {
            val m = machineIn(r.from)
            m.onEvent(r.event)
            assertEquals("${r.from} + ${r.event}", r.to, m.state)
        }
    }

    @Test
    fun state_changed_effect_emitted() {
        val m = machineIn(AvatarState.IDLE)
        val fx = m.onEvent(AvatarEvent.Tap)
        assertTrue(fx.contains(AvatarEffect.StateChanged(AvatarState.IDLE, AvatarState.LISTENING)))
    }

    @Test
    fun error_schedules_8s() {
        val m = machineIn(AvatarState.IDLE)
        val fx = m.onEvent(AvatarEvent.ConnectionLost)
        assertEquals(AvatarState.ERROR, m.state)
        assertTrue(fx.contains(AvatarEffect.Schedule(TimeoutKind.ERROR, 8000L)))
    }

    @Test
    fun invalid_event_ignored() {
        val m = machineIn(AvatarState.IDLE)
        val fx = m.onEvent(AvatarEvent.TtsDone)
        assertEquals(AvatarState.IDLE, m.state)
        assertTrue(fx.isEmpty())
    }

    @Test
    fun boot_needs_both() {
        val a = machineIn(AvatarState.BOOT)
        a.onEvent(AvatarEvent.Timeout(TimeoutKind.BOOT))
        assertEquals(AvatarState.BOOT, a.state)
        a.onEvent(AvatarEvent.ConnectionReady)
        assertEquals(AvatarState.IDLE, a.state)

        val b = machineIn(AvatarState.BOOT)
        b.onEvent(AvatarEvent.ConnectionReady)
        assertEquals(AvatarState.BOOT, b.state)
        b.onEvent(AvatarEvent.Timeout(TimeoutKind.BOOT))
        assertEquals(AvatarState.IDLE, b.state)
    }

    @Test
    fun app_started_schedules_boot_2s() {
        val m = machineIn(AvatarState.IDLE)
        val fx = m.onEvent(AvatarEvent.AppStarted)
        assertTrue(fx.contains(AvatarEffect.Schedule(TimeoutKind.BOOT, 2000L)))
    }

    @Test
    fun thinking_times_out_30s() {
        val m = machineIn(AvatarState.LISTENING)
        val fx = m.onEvent(AvatarEvent.SpeechResult)
        assertTrue(fx.contains(AvatarEffect.Schedule(TimeoutKind.THINKING, 30000L)))
        m.onEvent(AvatarEvent.Timeout(TimeoutKind.THINKING))
        assertEquals(AvatarState.IDLE, m.state)
    }

    @Test
    fun sleep_schedule_resets_on_interaction() {
        val m = machineIn(AvatarState.IDLE)
        repeat(3) {
            val fx = m.onEvent(AvatarEvent.Interaction)
            assertEquals(AvatarState.IDLE, m.state)
            assertEquals(
                listOf(
                    AvatarEffect.Cancel(TimeoutKind.SLEEP),
                    AvatarEffect.Schedule(TimeoutKind.SLEEP, 900_000L),
                ),
                fx,
            )
        }
    }

    @Test
    fun proactive_tts_from_idle_speaks_then_returns_idle() {
        val m = machineIn(AvatarState.IDLE)
        val fx = m.onEvent(AvatarEvent.TtsStarted)
        assertEquals(AvatarState.SPEAKING, m.state)
        assertTrue(fx.contains(AvatarEffect.StateChanged(AvatarState.IDLE, AvatarState.SPEAKING)))
        assertTrue(fx.contains(AvatarEffect.Cancel(TimeoutKind.SLEEP)))
        m.onEvent(AvatarEvent.TtsDone)
        assertEquals(AvatarState.IDLE, m.state)
    }

    @Test
    fun tts_started_while_sleeping_or_listening_is_ignored() {
        for (s in listOf(AvatarState.SLEEP, AvatarState.LISTENING, AvatarState.BOOT, AvatarState.ERROR)) {
            val m = machineIn(s)
            assertTrue("$s", m.onEvent(AvatarEvent.TtsStarted).isEmpty())
            assertEquals(s, m.state)
        }
    }

    @Test
    fun entering_idle_schedules_sleep() {
        val m = machineIn(AvatarState.SPEAKING)
        val fx = m.onEvent(AvatarEvent.TtsDone)
        assertTrue(fx.contains(AvatarEffect.Schedule(TimeoutKind.SLEEP, 900_000L)))
    }

    @Test
    fun all_states_all_events_never_throw() {
        var combos = 0
        for (s in AvatarState.values()) {
            for (e in allEvents()) {
                val m = machineIn(s)
                m.onEvent(e)
                combos++
            }
        }
        assertEquals(7 * (12 + TimeoutKind.values().size), combos)
    }

    @Test
    fun listening_times_out() {
        val m = machineIn(AvatarState.IDLE)
        val fx = m.onEvent(AvatarEvent.Tap)
        assertTrue(fx.contains(AvatarEffect.Schedule(TimeoutKind.LISTENING, 15_000L)))
        val fx2 = m.onEvent(AvatarEvent.Timeout(TimeoutKind.LISTENING))
        assertEquals(AvatarState.IDLE, m.state)
        assertTrue(fx2.contains(AvatarEffect.Cancel(TimeoutKind.LISTENING)))
    }

    @Test
    fun leaving_listening_cancels_timer() {
        val m = machineIn(AvatarState.LISTENING)
        val fx = m.onEvent(AvatarEvent.SpeechResult)
        assertTrue(fx.contains(AvatarEffect.Cancel(TimeoutKind.LISTENING)))
    }

    @Test
    fun reconnect_after_loss_boots() {
        val m = machineIn(AvatarState.IDLE)
        m.onEvent(AvatarEvent.ConnectionLost)
        val fx = m.onEvent(AvatarEvent.ConnectionReady)
        assertEquals(AvatarState.BOOT, m.state)
        assertTrue(fx.contains(AvatarEffect.Schedule(TimeoutKind.BOOT, 2000L)))
        m.onEvent(AvatarEvent.Timeout(TimeoutKind.BOOT))
        assertEquals(AvatarState.IDLE, m.state)
    }

    @Test
    fun connection_ready_when_connected_is_ignored() {
        val m = machineIn(AvatarState.IDLE)
        assertTrue(m.onEvent(AvatarEvent.ConnectionReady).isEmpty())
        assertEquals(AvatarState.IDLE, m.state)
    }

    @Test
    fun app_started_when_already_connected_completes_on_timeout() {
        val m = machineIn(AvatarState.BOOT)
        m.onEvent(AvatarEvent.ConnectionReady)
        m.onEvent(AvatarEvent.Timeout(TimeoutKind.BOOT))
        assertEquals(AvatarState.IDLE, m.state)
        m.onEvent(AvatarEvent.AppStarted)
        assertEquals(AvatarState.BOOT, m.state)
        m.onEvent(AvatarEvent.Timeout(TimeoutKind.BOOT))
        assertEquals(AvatarState.IDLE, m.state)
    }
}
