package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.data.FileSource
import ai.muse.gadgeteverywhere.asta.data.FileStat
import ai.muse.gadgeteverywhere.asta.data.WorkspaceWatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceWatcherTest {
    private class FakeSource : FileSource {
        var content: String? = null
        var mtime = 1L
        var reads = 0

        fun write(text: String) {
            content = text
            mtime += 1
        }

        override fun stat(relativePath: String): FileStat? =
            content?.let { FileStat(mtime, it.toByteArray(Charsets.UTF_8).size.toLong()) }

        override fun readText(relativePath: String, maxBytes: Int): String? {
            reads++
            return content
        }
    }

    // "ok:" prefix is valid; anything else is "broken".
    private val parse: (String) -> String? = { if (it.startsWith("ok:")) it else null }

    private fun watcher(src: FileSource, maxBytes: Int = 100) =
        WorkspaceWatcher(src, "asta/glance.json", maxBytes, parse)

    @Test
    fun watcher_reads_only_on_change() {
        val src = FakeSource().apply { write("ok:one") }
        val w = watcher(src)
        assertTrue(w.tick())
        assertEquals("ok:one", w.current)
        assertFalse(w.tick())
        assertFalse(w.tick())
        assertEquals(1, src.reads)

        src.write("ok:two")
        assertTrue(w.tick())
        assertEquals("ok:two", w.current)
        assertEquals(2, src.reads)
    }

    @Test
    fun watcher_keeps_last_good_on_broken() {
        val src = FakeSource().apply { write("ok:good") }
        val w = watcher(src)
        assertTrue(w.tick())

        src.write("{broken json")
        assertFalse(w.tick())
        assertEquals("ok:good", w.current)
        // broken content is not re-read every tick
        assertFalse(w.tick())
        assertEquals(2, src.reads)

        src.write("ok:fixed")
        assertTrue(w.tick())
        assertEquals("ok:fixed", w.current)
    }

    @Test
    fun watcher_returns_false_when_rewritten_with_same_value() {
        val src = FakeSource().apply { write("ok:same") }
        val w = watcher(src)
        assertTrue(w.tick())
        src.write("ok:same")
        assertFalse(w.tick())
        assertEquals("ok:same", w.current)
    }

    @Test
    fun watcher_ignores_oversize() {
        val src = FakeSource().apply { write("ok:" + "x".repeat(20)) }
        val w = watcher(src, maxBytes = 10)
        assertFalse(w.tick())
        assertNull(w.current)
        assertEquals(0, src.reads)
    }

    @Test
    fun watcher_oversize_keeps_last_good() {
        val src = FakeSource().apply { write("ok:small") }
        val w = watcher(src, maxBytes = 10)
        assertTrue(w.tick())
        src.write("ok:" + "x".repeat(20))
        assertFalse(w.tick())
        assertEquals("ok:small", w.current)
    }

    @Test
    fun watcher_missing_file_keeps_none() {
        val src = FakeSource()
        val w = watcher(src)
        assertFalse(w.tick())
        assertNull(w.current)
        assertEquals(0, src.reads)

        src.write("ok:late")
        assertTrue(w.tick())
        assertEquals("ok:late", w.current)
    }

    @Test
    fun watcher_deleted_file_clears_current() {
        val src = FakeSource().apply { write("ok:good") }
        val w = watcher(src)
        assertTrue(w.tick())
        src.content = null
        assertTrue(w.tick())
        assertNull(w.current)
        assertFalse(w.tick())
        // re-created file (even with identical stat) is read again
        val reads = src.reads
        src.content = "ok:good"
        assertTrue(w.tick())
        assertEquals("ok:good", w.current)
        assertEquals(reads + 1, src.reads)
    }

    @Test
    fun watcher_parse_exception_is_treated_as_broken() {
        val src = FakeSource().apply { write("ok:good") }
        var boom = false
        val w = WorkspaceWatcher(src, "p", 100) { if (boom) throw IllegalArgumentException("x") else it }
        assertTrue(w.tick())
        boom = true
        src.write("ok:next")
        assertFalse(w.tick())
        assertEquals("ok:good", w.current)
    }
}
