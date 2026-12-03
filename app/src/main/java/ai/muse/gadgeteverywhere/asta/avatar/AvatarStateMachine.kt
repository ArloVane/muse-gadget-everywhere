package ai.muse.gadgeteverywhere.asta.avatar

import ai.muse.gadgeteverywhere.asta.theme.AstaTheme

enum class AvatarState { BOOT, IDLE, LISTENING, THINKING, SPEAKING, ERROR, SLEEP }

enum class TimeoutKind { BOOT, LISTENING, ERROR, THINKING, SLEEP }

sealed interface AvatarEvent {
    object AppStarted : AvatarEvent
    object ConnectionReady : AvatarEvent
    object ConnectionLost : AvatarEvent
    object Tap : AvatarEvent
    object MicStarted : AvatarEvent
    object SpeechResult : AvatarEvent
    object Cancelled : AvatarEvent
    object RecognizerError : AvatarEvent
    object TtsStarted : AvatarEvent
    object TtsDone : AvatarEvent
    object TtsError : AvatarEvent
    object Interaction : AvatarEvent
    data class Timeout(val kind: TimeoutKind) : AvatarEvent
}

sealed interface AvatarEffect {
    data class StateChanged(val from: AvatarState, val to: AvatarState) : AvatarEffect
    /** Replaces any pending timer of the same kind. */
    data class Schedule(val kind: TimeoutKind, val delayMs: Long) : AvatarEffect
    data class Cancel(val kind: TimeoutKind) : AvatarEffect
}

/**
 * Pure avatar state machine (spec avatar-state-machine). Events outside the
 * transition table are ignored: state unchanged, no effects. The caller turns
 * Schedule/Cancel effects into real timers and feeds back AvatarEvent.Timeout.
 *
 * [initialState] exists so tests (and state restoration) can start anywhere.
 */
class AvatarStateMachine(
    private val sleepAfterMs: Long = 15 * 60_000L,
    initialState: AvatarState = AvatarState.BOOT,
) {
    var state: AvatarState = initialState
        private set

    private var bootTimerDone = false
    private var bootConnectionReady = false

    /** True after ConnectionReady, false after ConnectionLost. Survives AppStarted. */
    private var connected: Boolean = initialState != AvatarState.BOOT

    private val bootMs: Long = AstaTheme.motion.bootMs.toLong()
    private val errorHoldMs: Long = AstaTheme.motion.errorHoldMs.toLong()

    fun onEvent(event: AvatarEvent): List<AvatarEffect> {
        // Wildcard transitions (any state).
        when (event) {
            is AvatarEvent.AppStarted -> return go(AvatarState.BOOT)
            is AvatarEvent.ConnectionLost -> {
                connected = false
                return go(AvatarState.ERROR)
            }
            is AvatarEvent.RecognizerError,
            is AvatarEvent.TtsError -> return go(AvatarState.ERROR)
            is AvatarEvent.ConnectionReady ->
                if (state != AvatarState.BOOT) {
                    if (connected) return ignored()
                    connected = true
                    return go(AvatarState.BOOT) // reconnect
                }
            else -> Unit
        }

        return when (state) {
            AvatarState.BOOT -> when (event) {
                is AvatarEvent.ConnectionReady -> {
                    connected = true
                    bootConnectionReady = true
                    bootDone()
                }
                is AvatarEvent.Timeout ->
                    if (event.kind == TimeoutKind.BOOT) {
                        bootTimerDone = true
                        bootDone()
                    } else ignored()
                else -> ignored()
            }
            AvatarState.IDLE -> when (event) {
                is AvatarEvent.Tap, is AvatarEvent.MicStarted -> go(AvatarState.LISTENING)
                // Spec deviation (Asta, sesi 3/5): proactive speech (no question asked) must still
                // animate the mouth, so TTS starting while IDLE enters SPEAKING; TtsDone returns IDLE.
                is AvatarEvent.TtsStarted -> go(AvatarState.SPEAKING)
                is AvatarEvent.Interaction -> listOf(
                    AvatarEffect.Cancel(TimeoutKind.SLEEP),
                    AvatarEffect.Schedule(TimeoutKind.SLEEP, sleepAfterMs),
                )
                is AvatarEvent.Timeout ->
                    if (event.kind == TimeoutKind.SLEEP) go(AvatarState.SLEEP) else ignored()
                else -> ignored()
            }
            AvatarState.LISTENING -> when (event) {
                is AvatarEvent.SpeechResult -> go(AvatarState.THINKING)
                is AvatarEvent.Cancelled -> go(AvatarState.IDLE)
                is AvatarEvent.Timeout ->
                    if (event.kind == TimeoutKind.LISTENING) go(AvatarState.IDLE) else ignored()
                else -> ignored()
            }
            AvatarState.THINKING -> when (event) {
                is AvatarEvent.TtsStarted -> go(AvatarState.SPEAKING)
                is AvatarEvent.Timeout ->
                    if (event.kind == TimeoutKind.THINKING) go(AvatarState.IDLE) else ignored()
                else -> ignored()
            }
            AvatarState.SPEAKING -> when (event) {
                is AvatarEvent.TtsDone -> go(AvatarState.IDLE)
                else -> ignored()
            }
            AvatarState.ERROR -> when (event) {
                is AvatarEvent.Timeout ->
                    if (event.kind == TimeoutKind.ERROR) go(AvatarState.IDLE) else ignored()
                else -> ignored()
            }
            AvatarState.SLEEP -> when (event) {
                is AvatarEvent.Tap, is AvatarEvent.MicStarted, is AvatarEvent.Interaction ->
                    go(AvatarState.IDLE)
                else -> ignored()
            }
        }
    }

    private fun ignored(): List<AvatarEffect> = emptyList()

    /** BOOT -> IDLE only once both the 2 s timer and the connection are done. */
    private fun bootDone(): List<AvatarEffect> =
        if (bootTimerDone && bootConnectionReady) go(AvatarState.IDLE) else ignored()

    private fun go(to: AvatarState): List<AvatarEffect> {
        val from = state
        val fx = mutableListOf<AvatarEffect>()
        state = to
        if (from != to) {
            fx += AvatarEffect.StateChanged(from, to)
            when (from) {
                AvatarState.BOOT -> fx += AvatarEffect.Cancel(TimeoutKind.BOOT)
                AvatarState.IDLE -> fx += AvatarEffect.Cancel(TimeoutKind.SLEEP)
                AvatarState.LISTENING -> fx += AvatarEffect.Cancel(TimeoutKind.LISTENING)
                AvatarState.THINKING -> fx += AvatarEffect.Cancel(TimeoutKind.THINKING)
                AvatarState.ERROR -> fx += AvatarEffect.Cancel(TimeoutKind.ERROR)
                else -> Unit
            }
        }
        when (to) {
            AvatarState.BOOT -> {
                bootTimerDone = false
                bootConnectionReady = connected
                fx += AvatarEffect.Schedule(TimeoutKind.BOOT, bootMs)
            }
            AvatarState.ERROR -> fx += AvatarEffect.Schedule(TimeoutKind.ERROR, errorHoldMs)
            AvatarState.LISTENING -> fx += AvatarEffect.Schedule(TimeoutKind.LISTENING, LISTENING_TIMEOUT_MS)
            AvatarState.THINKING -> fx += AvatarEffect.Schedule(TimeoutKind.THINKING, THINKING_TIMEOUT_MS)
            AvatarState.IDLE -> fx += AvatarEffect.Schedule(TimeoutKind.SLEEP, sleepAfterMs)
            else -> Unit
        }
        return fx
    }

    private companion object {
        const val THINKING_TIMEOUT_MS = 30_000L

        /** Spec gives no listening timeout; 15 s is our chosen default. */
        const val LISTENING_TIMEOUT_MS = 15_000L
    }
}
