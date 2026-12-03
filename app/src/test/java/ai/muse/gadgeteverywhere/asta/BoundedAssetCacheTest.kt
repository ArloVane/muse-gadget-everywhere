package ai.muse.gadgeteverywhere.asta

import ai.muse.gadgeteverywhere.asta.avatar.BoundedAssetCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class BoundedAssetCacheTest {
    private val max = 16L * 1024 * 1024

    private fun cache(bytes: Int, maxBytes: Long = max) =
        BoundedAssetCache<ByteArray>(maxBytes, { it.size.toLong() }, { ByteArray(bytes) })

    @Test
    fun budget_never_exceeded() {
        val c = cache(3_097_600)
        val names = listOf("a", "b", "c", "d")
        for (i in 0 until 1000) {
            val pair = setOf(names[i % 4], names[(i + 1) % 4])
            c.retain(pair)
            assertTrue(c.totalBytes <= max)
            for (n in pair) {
                c.get(n)
                assertTrue(c.totalBytes <= max)
            }
        }
    }

    @Test
    fun retain_releases_others() {
        val c = cache(1000)
        c.retain(setOf("a", "b", "c"))
        c.get("a"); c.get("b"); c.get("c")
        assertTrue(c.contains("b") && c.contains("c"))
        c.retain(setOf("a"))
        assertTrue(c.contains("a"))
        assertFalse(c.contains("b"))
        assertFalse(c.contains("c"))
        assertEquals(1000L, c.totalBytes)
    }

    @Test
    fun second_get_is_cached() {
        val c = cache(1000)
        c.retain(setOf("a"))
        val first = c.get("a")
        val count = c.decodeCount
        val second = c.get("a")
        assertEquals(count, c.decodeCount)
        assertTrue(first === second)
    }

    @Test
    fun over_budget_throws() {
        val c = cache(10 * 1024 * 1024)
        c.retain(setOf("a", "b"))
        c.get("a")
        try {
            c.get("b")
            fail("expected IllegalStateException")
        } catch (e: IllegalStateException) {
            assertEquals("cache budget", e.message)
        }
        assertTrue(c.totalBytes <= max)
    }

    @Test
    fun real_pair_sizes_fit() {
        assertTrue(4 * 880 * 880 * 4L + 1L * 880 * 880 * 4 <= 16 * 1024 * 1024)
    }
}
