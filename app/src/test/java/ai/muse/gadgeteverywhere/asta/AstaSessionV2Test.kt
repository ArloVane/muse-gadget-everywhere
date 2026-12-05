package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.AvatarEvent
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.TimeoutKind
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.session.MainPoster
import ai.muse.gadgeteverywhere.asta.session.SessionObserver
import ai.muse.gadgeteverywhere.asta.session.TimerPort
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Tasks 3.6 (touch stops the alarm via the hook) and 3.17/3.18 (mood through the session). */
class AstaSessionV2Test {
    private class FakeTimers : TimerPort {
        val pending = LinkedHashMap<TimeoutKind, Pair<Long, () -> Unit>>()
        override fun schedule(kind: TimeoutKind, delayMs: Long, action: () -> Unit) { pending[kind] = delayMs to action }
        override fun cancel(kind: TimeoutKind) { pending.remove(kind) }
        fun fire(kind: TimeoutKind) { pending.remove(kind)!!.second.invoke() }
    }

    private class Recorder : SessionObserver {
        val states = mutableListOf<AvatarState>()
        val poses = mutableListOf<AvatarState>()
        var dataChanged = 0
        override fun onAvatarState(from: AvatarState, to: AvatarState) { states += to }
        override fun onLevel(rms: Float) {}
        override fun onConnection(connected: Boolean) {}
        override fun onPose(pose: AvatarState) { poses += pose }
        override fun onAstaDataChanged() { dataChanged++ }
    }

    private lateinit var timers: FakeTimers
    private val rec = Recorder()

    @Before fun setUp() {
        AstaSession.resetForTest()
        timers = FakeTimers()
        AstaSession.initCore(timers, MainPoster { it() })
        AstaSession.addObserver(rec)
        AstaSession.dispatch(AvatarEvent.ConnectionReady)
        timers.fire(TimeoutKind.BOOT)
        assertEquals(AvatarState.IDLE, AstaSession.machine.state)
    }

    @After fun tearDown() = AstaSession.resetForTest()

    @Test fun mood_shows_pose_schedules_ttl_and_returns_to_idle() {
        AstaSession.setMood(AvatarState.THINKING, 60_000L)
        assertEquals(listOf(AvatarState.THINKING), rec.poses)
        assertEquals(AvatarState.IDLE, AstaSession.machine.state) // no overlay: state untouched
        val ttl = timers.pending[TimeoutKind.MOOD]!!.first
        assertTrue("ttl $ttl", ttl in 59_000L..60_000L)
        timers.fire(TimeoutKind.MOOD)
        assertEquals(listOf(AvatarState.THINKING, AvatarState.IDLE), rec.poses)
    }

    @Test fun clear_mood_cancels_timer() {
        AstaSession.setMood(AvatarState.SLEEP, 60_000L)
        AstaSession.setMood(null, 0L)
        assertTrue(TimeoutKind.MOOD !in timers.pending)
        assertEquals(AvatarState.IDLE, AstaSession.machine.pose)
    }

    @Test fun mood_never_touches_speaking() {
        AstaSession.dispatch(AvatarEvent.TtsStarted)
        AstaSession.setMood(AvatarState.SLEEP, 60_000L)
        assertEquals(AvatarState.SPEAKING, AstaSession.machine.pose)
        assertTrue(rec.poses.isEmpty())
        AstaSession.dispatch(AvatarEvent.TtsDone)
        assertEquals(AvatarState.SLEEP, AstaSession.machine.pose)
        assertEquals(AvatarState.IDLE, rec.states.last())
        assertEquals(AvatarState.SLEEP, rec.poses.last())
    }

    @Test fun owner_touch_runs_interaction_hook() {
        var stopped = 0
        AstaSession.interactionHook = { stopped++ }
        AstaSession.noteUserInteraction()
        assertEquals(1, stopped)
    }

    @Test fun data_changed_reaches_observers() {
        AstaSession.notifyDataChanged()
        assertEquals(1, rec.dataChanged)
    }
}
