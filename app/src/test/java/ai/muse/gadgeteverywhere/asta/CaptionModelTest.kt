package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.ui.CaptionModel
import ai.muse.gadgeteverywhere.asta.ui.SentenceSplitter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptionModelTest {
    @Test
    fun splits_on_sentence_punctuation() =
        assertEquals(listOf("Halo.", "Ini jawaban."), SentenceSplitter.split("Halo. Ini jawaban."))

    @Test
    fun keeps_abbreviation_decimals() {
        assertEquals(listOf("Harganya 3.5 juta.", "Ok?"), SentenceSplitter.split("Harganya 3.5 juta. Ok?"))
        assertEquals(listOf("Tanya dr. Budi dulu.", "Siap!"), SentenceSplitter.split("Tanya dr. Budi dulu. Siap!"))
    }

    @Test
    fun advance_moves_active_to_previous() {
        val m = CaptionModel()
        m.start(SentenceSplitter.split("Halo. Ini jawaban."))
        assertEquals("Halo.", m.active)
        assertNull(m.previous)
        m.advance()
        assertEquals("Ini jawaban.", m.active)
        assertEquals("Halo.", m.previous)
        assertEquals(1, m.index)
    }

    @Test
    fun advance_past_end_stays_on_last() {
        val m = CaptionModel()
        m.start(listOf("A.", "B."))
        repeat(5) { m.advance() }
        assertEquals("B.", m.active)
        assertEquals(1, m.index)
    }

    @Test
    fun restart_does_not_repeat() {
        val sentences = listOf("Satu.", "Dua.", "Tiga.")
        val m = CaptionModel()
        m.start(sentences)
        m.advance()
        val saved = m.index
        // rotation: rebuilt model gets the same list, then restores the saved index
        val rebuilt = CaptionModel()
        rebuilt.start(sentences)
        rebuilt.restore(saved)
        assertEquals(1, rebuilt.index)
        assertEquals("Dua.", rebuilt.active)
        assertEquals("Satu.", rebuilt.previous)
        rebuilt.restore(99)
        assertEquals(2, rebuilt.index)
    }

    @Test
    fun empty_text_no_crash() {
        assertEquals(emptyList<String>(), SentenceSplitter.split(""))
        assertEquals(emptyList<String>(), SentenceSplitter.split("   \n "))
        val m = CaptionModel()
        m.start(SentenceSplitter.split(""))
        m.advance()
        m.restore(3)
        assertNull(m.active)
        assertNull(m.previous)
        assertEquals(0, m.index)
    }

    @Test
    fun text_without_terminator_is_one_sentence() =
        assertEquals(listOf("Tanpa titik"), SentenceSplitter.split("Tanpa titik"))
}
