package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.AvatarEffect
import ai.muse.gadgeteverywhere.asta.avatar.AvatarEvent
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.AvatarStateMachine
import ai.muse.gadgeteverywhere.asta.avatar.TimeoutKind
import ai.muse.gadgeteverywhere.asta.commands.AstaCommands
import ai.muse.gadgeteverywhere.asta.commands.MoodMapper
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/** Tasks 3.16 (MoodMapper), 3.17 (MoodOverride matrix), 3.18 (`mood` command + facade names). */
class MoodTest {

    // ---------------------------------------------------------------- 3.16 MoodMapper

    @Test
    fun maps_only_to_existing_p1_poses() {
        assertEquals(
            mapOf(
                "calm" to AvatarState.IDLE, "focus" to AvatarState.THINKING, "alert" to AvatarState.LISTENING,
                "sleepy" to AvatarState.SLEEP, "uneasy" to AvatarState.ERROR,
            ),
            MoodMapper.POSES,
        )
        val r = MoodMapper.parse(JSONObject().put("mood", "focus")) as MoodMapper.Request.Set
        assertEquals(AvatarState.THINKING, r.pose)
        assertEquals(120L, r.ttlS)
    }

    @Test
    fun ttl_bounds_5_to_3600() {
        MoodMapper.parse(JSONObject().put("mood", "calm").put("ttl_s", 5))
        MoodMapper.parse(JSONObject().put("mood", "calm").put("ttl_s", 3600))
        for (t in listOf(4, 3601, 0)) {
            try {
                MoodMapper.parse(JSONObject().put("mood", "calm").put("ttl_s", t))
                fail("$t")
            } catch (e: IllegalArgumentException) {
                assertEquals("ttl_s must be 5..3600", e.message)
            }
        }
    }

    @Test
    fun clear_and_unknown_mood() {
        assertEquals(MoodMapper.Request.Clear, MoodMapper.parse(JSONObject().put("mood", "clear")))
        try {
            MoodMapper.parse(JSONObject().put("mood", "happy"))
            fail()
        } catch (e: IllegalArgumentException) {
            assertEquals("unknown_mood", e.message)
        }
    }

    @Test
    fun unknown_parameter_rejected_and_pose_untouched() {
        var applied = false
        try {
            MoodMapper.run(JSONObject().put("mood", "calm").put("volume", 3)) { _, _ -> applied = true }
            fail()
        } catch (e: IllegalArgumentException) {
            assertEquals("unknown parameters", e.message)
        }
        assertFalse(applied)
    }

    @Test
    fun run_hands_pose_and_ttl_ms_to_session() {
        var got: Pair<AvatarState?, Long>? = null
        val out = MoodMapper.run(JSONObject().put("mood", "focus").put("ttl_s", 60)) { p, ms -> got = p to ms }
        assertEquals(AvatarState.THINKING to 60_000L, got)
        assertEquals("think", out.getString("pose"))
        MoodMapper.run(JSONObject().put("mood", "clear")) { p, ms -> got = p to ms }
        assertEquals(null to 0L, got)
    }

    // ---------------------------------------------------------------- 3.17 MoodOverride matrix

    private var now = 10_000L
    private fun machine(s: AvatarState) = AvatarStateMachine(initialState = s, clockMs = { now })
    private fun mood(p: AvatarState?, ttlMs: Long = 60_000L) = AvatarEvent.MoodOverride(p, now + ttlMs)

    @Test
    fun idle_shows_mood_pose_and_ttl_returns_to_idle() {
        val m = machine(AvatarState.IDLE)
        val fx = m.onEvent(mood(AvatarState.THINKING))
        assertEquals(AvatarState.IDLE, m.state)
        assertEquals(AvatarState.THINKING, m.pose)
        assertTrue(fx.contains(AvatarEffect.Schedule(TimeoutKind.MOOD, 60_000L)))
        assertTrue(fx.contains(AvatarEffect.PoseChanged(AvatarState.IDLE, AvatarState.THINKING)))
        val back = m.onEvent(AvatarEvent.Timeout(TimeoutKind.MOOD))
        assertEquals(AvatarState.IDLE, m.pose)
        assertEquals(listOf(AvatarEffect.PoseChanged(AvatarState.THINKING, AvatarState.IDLE)), back)
    }

    @Test
    fun never_covers_real_voice_states_error_or_boot() {
        for (s in listOf(AvatarState.LISTENING, AvatarState.SPEAKING, AvatarState.THINKING, AvatarState.ERROR, AvatarState.BOOT)) {
            val m = machine(s)
            val fx = m.onEvent(mood(AvatarState.SLEEP))
            assertEquals("$s state", s, m.state)
            assertEquals("$s pose", s, m.pose)
            assertTrue("$s", fx.none { it is AvatarEffect.PoseChanged || it is AvatarEffect.StateChanged })
        }
    }

    @Test
    fun does_not_wake_from_sleep() {
        val m = machine(AvatarState.SLEEP)
        m.onEvent(mood(AvatarState.LISTENING))
        assertEquals(AvatarState.SLEEP, m.state)
        assertEquals(AvatarState.SLEEP, m.pose)
    }

    @Test
    fun applies_after_speech_ends_if_ttl_not_over() {
        val m = machine(AvatarState.SPEAKING)
        m.onEvent(mood(AvatarState.SLEEP))
        assertEquals(AvatarState.SPEAKING, m.pose)
        val fx = m.onEvent(AvatarEvent.TtsDone)
        assertEquals(AvatarState.IDLE, m.state)
        assertEquals(AvatarState.SLEEP, m.pose)
        // StateChanged first (Home draws idle), then the mood pose on top.
        assertTrue(fx.indexOf(AvatarEffect.StateChanged(AvatarState.SPEAKING, AvatarState.IDLE)) <
            fx.indexOf(AvatarEffect.PoseChanged(AvatarState.SPEAKING, AvatarState.SLEEP)))
    }

    @Test
    fun ttl_over_during_speech_means_plain_idle_after() {
        val m = machine(AvatarState.SPEAKING)
        m.onEvent(mood(AvatarState.SLEEP))
        m.onEvent(AvatarEvent.Timeout(TimeoutKind.MOOD))
        val fx = m.onEvent(AvatarEvent.TtsDone)
        assertEquals(AvatarState.IDLE, m.pose)
        assertTrue(fx.none { it is AvatarEffect.PoseChanged })
    }

    @Test
    fun tap_while_mood_listens_normally() {
        val m = machine(AvatarState.IDLE)
        m.onEvent(mood(AvatarState.SLEEP))
        m.onEvent(AvatarEvent.Tap)
        assertEquals(AvatarState.LISTENING, m.state)
        assertEquals(AvatarState.LISTENING, m.pose)
    }

    @Test
    fun clear_and_already_expired_cancel_the_timer() {
        val m = machine(AvatarState.IDLE)
        m.onEvent(mood(AvatarState.ERROR))
        val fx = m.onEvent(AvatarEvent.MoodOverride(null, 0L))
        assertNull(m.mood)
        assertTrue(fx.contains(AvatarEffect.Cancel(TimeoutKind.MOOD)))
        assertTrue(fx.contains(AvatarEffect.PoseChanged(AvatarState.ERROR, AvatarState.IDLE)))
        m.onEvent(AvatarEvent.MoodOverride(AvatarState.THINKING, now - 1))
        assertNull(m.mood)
    }

    @Test
    fun without_mood_no_pose_effects_ever() {
        for (s in AvatarState.values()) {
            for (e in listOf(AvatarEvent.Tap, AvatarEvent.TtsStarted, AvatarEvent.TtsDone, AvatarEvent.Interaction, AvatarEvent.ConnectionLost)) {
                val m = machine(s)
                assertTrue("$s $e", m.onEvent(e).none { it is AvatarEffect.PoseChanged })
                assertEquals(m.state, m.pose)
            }
        }
    }

    @Test
    fun mood_timeout_never_changes_state() {
        for (s in AvatarState.values()) {
            val m = machine(s)
            m.onEvent(AvatarEvent.Timeout(TimeoutKind.MOOD))
            assertEquals(s, m.state)
        }
    }

    // ---------------------------------------------------------------- 3.18 facade names

    @Test
    fun facade_routes_exactly_the_five_commands() {
        assertEquals(setOf("glance.set", "timer", "note", "quick_actions", "mood"), AstaCommands.NAMES)
        assertEquals(AstaCommands.V2_NAMES, AstaCommands.NAMES)
    }
}
