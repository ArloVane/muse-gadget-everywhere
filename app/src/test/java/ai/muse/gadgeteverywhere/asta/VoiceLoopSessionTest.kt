package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.AvatarEvent
import ai.muse.gadgeteverywhere.asta.avatar.AvatarState
import ai.muse.gadgeteverywhere.asta.avatar.TimeoutKind
import ai.muse.gadgeteverywhere.asta.session.AstaSession
import ai.muse.gadgeteverywhere.asta.session.MainPoster
import ai.muse.gadgeteverywhere.asta.session.SessionObserver
import ai.muse.gadgeteverywhere.asta.session.TimerPort
import ai.muse.gadgeteverywhere.asta.settings.AstaSettings
import ai.muse.gadgeteverywhere.asta.settings.SettingsStore
import ai.muse.gadgeteverywhere.asta.voice.RecordRefusal
import ai.muse.gadgeteverywhere.asta.voice.VoiceError
import ai.muse.gadgeteverywhere.asta.voice.VoiceMode
import ai.muse.gadgeteverywhere.asta.voice.VoicePipeline
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tasks 5.4/5.8: the single pipeline branch (backup switch, no router), honest voice errors with
 * "Ulang", and the session hooks the recorder turn uses. Existing session tests are untouched.
 */
class VoiceLoopSessionTest {
    private class FakeTimers : TimerPort {
        val pending = LinkedHashMap<TimeoutKind, Pair<Long, () -> Unit>>()
        override fun schedule(kind: TimeoutKind, delayMs: Long, action: () -> Unit) { pending[kind] = delayMs to action }
        override fun cancel(kind: TimeoutKind) { pending.remove(kind) }
        fun fire(kind: TimeoutKind) { pending.remove(kind)!!.second.invoke() }
    }

    private class Levels : SessionObserver {
        val levels = mutableListOf<Float>()
        override fun onAvatarState(from: AvatarState, to: AvatarState) {}
        override fun onLevel(rms: Float) { levels += rms }
        override fun onConnection(connected: Boolean) {}
    }

    private class FakeStore(initial: String = "{}") : SettingsStore {
        var json = JSONObject(initial)
        override fun read(): JSONObject = JSONObject(json.toString())
        override fun write(value: JSONObject) { json = JSONObject(value.toString()) }
    }

    private lateinit var timers: FakeTimers

    @Before fun setUp() {
        AstaSession.resetForTest()
        timers = FakeTimers()
        AstaSession.initCore(timers, MainPoster { it() })
        AstaSession.dispatch(AvatarEvent.ConnectionReady)
        timers.fire(TimeoutKind.BOOT)
        assertEquals(AvatarState.IDLE, AstaSession.machine.state)
    }

    @After fun tearDown() = AstaSession.resetForTest()

    // ------------------------------------------------------------------ backup switch (5.8)

    @Test fun backup_switch_defaults_off_and_persists() {
        val store = FakeStore()
        assertFalse(AstaSettings(store).voiceBackup)
        AstaSettings(store).voiceBackup = true
        assertTrue(AstaSettings(store).voiceBackup) // new instance = after restart
        AstaSettings(store).voiceBackup = false
        assertFalse(AstaSettings(store).voiceBackup)
        assertFalse(AstaSettings(FakeStore("""{"asta":{"voiceBackup":"yes"}}""")).voiceBackup)
    }

    @Test fun one_branch_only_the_switch_decides() {
        assertEquals(VoicePipeline.CLOUD_RECORD, VoicePipeline.choose(backupSwitchOn = false))
        assertEquals(VoicePipeline.LOCAL_RECOGNIZER, VoicePipeline.choose(backupSwitchOn = true))
        assertEquals(VoiceMode.CLOUD, VoicePipeline.CLOUD_RECORD.mode)
        assertEquals(VoiceMode.LOCAL, VoicePipeline.LOCAL_RECOGNIZER.mode)
        assertEquals("lokal", VoiceMode.LOCAL.key)
        assertEquals(2, VoicePipeline.values().size) // no third "auto/router" pipeline
    }

    // ------------------------------------------------------------------ honest errors (5.4)

    @Test fun spec_sentences_are_exact() {
        assertEquals("Tidak ada koneksi ke Muse — percakapan suara butuh internet", VoiceError.NO_MUSE.text)
        assertEquals("Pengenal suara tidak tersedia", VoiceError.NO_RECOGNIZER.text)
        for (e in VoiceError.values()) {
            assertTrue(e.name, e.text.isNotBlank())
            assertFalse(e.name, e.text.contains("offline", ignoreCase = true)) // no "offline mode" promise
        }
        assertEquals(VoiceError.PERMISSION, VoiceError.from(RecordRefusal.PERMISSION))
        assertEquals(VoiceError.MIC_BUSY, VoiceError.from(RecordRefusal.MIC_BUSY))
    }

    @Test fun fail_voice_shows_error_and_retry_leaves_it() {
        AstaSession.failVoice(VoiceError.NO_MUSE)
        assertEquals(AvatarState.ERROR, AstaSession.machine.state)
        assertEquals(VoiceError.NO_MUSE, AstaSession.voiceError)
        AstaSession.dismissError() // "Ulang"
        assertEquals(AvatarState.IDLE, AstaSession.machine.state)
        assertNull(AstaSession.voiceError)
    }

    @Test fun error_hold_timeout_also_clears_the_voice_error() {
        AstaSession.failVoice(VoiceError.EMPTY)
        timers.fire(TimeoutKind.ERROR)
        assertEquals(AvatarState.IDLE, AstaSession.machine.state)
        assertNull(AstaSession.voiceError)
    }

    @Test fun a_v1_error_never_carries_a_stale_voice_error() {
        AstaSession.failVoice(VoiceError.NO_ANSWER)
        AstaSession.dispatch(AvatarEvent.TtsError)
        assertNull(AstaSession.voiceError)
    }

    // ------------------------------------------------------------------ recorder turn hooks

    @Test fun recording_turn_goes_listening_then_thinking() {
        assertTrue(AstaSession.beginRecording())
        assertEquals(AvatarState.LISTENING, AstaSession.machine.state)
        assertFalse(AstaSession.beginRecording()) // second recording refused
        AstaSession.endRecording(toThinking = true)
        assertEquals(AvatarState.THINKING, AstaSession.machine.state)
        AstaSession.dispatch(AvatarEvent.TtsStarted)
        assertEquals(AvatarState.SPEAKING, AstaSession.machine.state)
    }

    @Test fun cancelled_recording_returns_to_idle() {
        assertTrue(AstaSession.beginRecording())
        AstaSession.endRecording(toThinking = false)
        assertEquals(AvatarState.IDLE, AstaSession.machine.state)
    }

    @Test fun recording_wakes_from_sleep_first() {
        timers.fire(TimeoutKind.SLEEP)
        assertEquals(AvatarState.SLEEP, AstaSession.machine.state)
        assertTrue(AstaSession.beginRecording())
        assertEquals(AvatarState.LISTENING, AstaSession.machine.state)
    }

    @Test fun held_timeouts_do_not_fire_and_unheld_ones_do() {
        var holdThinking = true
        AstaSession.timeoutHold = { kind -> kind == TimeoutKind.THINKING && holdThinking }
        assertTrue(AstaSession.beginRecording())
        AstaSession.endRecording(toThinking = true)
        timers.fire(TimeoutKind.THINKING) // held: the voice loop's own 30 s timer decides
        assertEquals(AvatarState.THINKING, AstaSession.machine.state)
        assertEquals(1_000L, timers.pending[TimeoutKind.THINKING]!!.first) // re-checked, never dropped
        holdThinking = false
        timers.fire(TimeoutKind.THINKING) // hold over (e.g. late answer that failed): v1 timeout applies
        assertEquals(AvatarState.IDLE, AstaSession.machine.state)
        assertTrue(AstaSession.beginRecording())
        AstaSession.endRecording(toThinking = true)
        AstaSession.dispatch(AvatarEvent.TtsStarted)
        AstaSession.dispatch(AvatarEvent.TtsDone)
        assertTrue(AstaSession.beginRecording())
        AstaSession.endRecording(toThinking = true)
        timers.fire(TimeoutKind.THINKING) // not held: v1 behaviour (back to idle)
        assertEquals(AvatarState.IDLE, AstaSession.machine.state)
    }

    @Test fun recorder_levels_reach_observers() {
        val obs = Levels()
        AstaSession.addObserver(obs)
        AstaSession.level(3.5f)
        assertEquals(listOf(3.5f), obs.levels)
    }
}
