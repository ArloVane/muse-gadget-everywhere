package ai.muse.gadgeteverywhere.asta.data

/**
 * Rejects proactive `speech.say` / `screen.show` during quiet hours, unless the owner interacted
 * with the device within [exemptMs]. Throws IllegalStateException("quiet_hours").
 * Other commands always pass.
 *
 * [nowMs] and [lastUserInteractionMs] MUST use the same clock. "Never interacted" must be a value
 * far in the past (e.g. Long.MIN_VALUE / 2, or 0 when both use elapsedRealtime).
 */
class QuietGate(
    private val nowMs: () -> Long,
    private val isQuiet: () -> Boolean,
    private val lastUserInteractionMs: () -> Long,
    private val exemptMs: Long = 120_000,
) {
    fun checkProactive(command: String) {
        if (command != "speech.say" && command != "screen.show") return
        if (isQuiet() && nowMs() - lastUserInteractionMs() > exemptMs) {
            throw IllegalStateException("quiet_hours")
        }
    }

    /**
     * v2 `voice.record` (spec voice-loop): the microphone follows the same rule as proactive output
     * — during quiet hours only within [exemptMs] of an owner interaction. Throws "quiet_hours".
     */
    fun checkRecording() {
        if (isQuiet() && nowMs() - lastUserInteractionMs() > exemptMs) {
            throw IllegalStateException("quiet_hours")
        }
    }
}
