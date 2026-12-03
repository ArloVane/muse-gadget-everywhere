package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.data.QuietGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class QuietGateTest {
    private val now = 1_000_000L

    private fun gate(quiet: Boolean, lastInteraction: Long, nowMs: Long = now) =
        QuietGate(nowMs = { nowMs }, isQuiet = { quiet }, lastUserInteractionMs = { lastInteraction })

    @Test
    fun gate_blocks_proactive_in_quiet() {
        val e = assertThrows(IllegalStateException::class.java) {
            gate(quiet = true, lastInteraction = 0L).checkProactive("speech.say")
        }
        assertEquals("quiet_hours", e.message)
        assertThrows(IllegalStateException::class.java) {
            gate(quiet = true, lastInteraction = 0L).checkProactive("screen.show")
        }
    }

    @Test
    fun gate_allows_within_120s_of_interaction() {
        gate(quiet = true, lastInteraction = now - 30_000).checkProactive("speech.say")
        gate(quiet = true, lastInteraction = now - 120_000).checkProactive("speech.say")
    }

    @Test
    fun gate_blocks_at_120s_plus_1ms() {
        val e = assertThrows(IllegalStateException::class.java) {
            gate(quiet = true, lastInteraction = now - 120_001).checkProactive("speech.say")
        }
        assertEquals("quiet_hours", e.message)
    }

    @Test
    fun gate_ignores_other_commands() {
        gate(quiet = true, lastInteraction = 0L).checkProactive("voice.listen")
        gate(quiet = true, lastInteraction = 0L).checkProactive("file.write")
    }

    @Test
    fun gate_allows_when_not_quiet() {
        gate(quiet = false, lastInteraction = 0L).checkProactive("speech.say")
        gate(quiet = false, lastInteraction = 0L).checkProactive("screen.show")
    }
}
