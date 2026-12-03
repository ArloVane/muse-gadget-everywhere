package ai.muse.gadgeteverywhere.asta

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetInventoryTest {
    private val expected: Set<String> = setOf(
        "asta_boot.png",
        "asta_idle_base.png", "asta_idle_blink.png",
        "asta_listen_base.png", "asta_listen_blink.png",
        "asta_think_base.png", "asta_think_blink.png",
        "asta_speak_closed.png", "asta_speak_open.png",
        "asta_error_base.png", "asta_error_blink.png",
        "asta_sleep.png",
    )

    /** Gradle runs unit tests with user.dir = module dir (app/); IDE/root runs use the repo root. */
    private fun assetDir(): File {
        val base = File(System.getProperty("user.dir") ?: ".")
        val candidates = listOf(
            File(base, "src/main/assets/asta"),
            File(base, "app/src/main/assets/asta"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: throw AssertionError("assets/asta not found from ${base.absolutePath}")
    }

    private fun pngFiles(): List<File> = assetDir().listFiles()!!.sortedBy { it.name }

    @Test
    fun p1_assets_present() {
        val names = pngFiles().map { it.name }.toSet()
        assertEquals(12, expected.size)
        assertTrue("missing: ${expected - names}", names.containsAll(expected))
    }

    @Test
    fun no_unknown_assets() {
        val extra = pngFiles().map { it.name }.toSet() - expected
        assertTrue("unexpected files: $extra", extra.isEmpty())
    }

    @Test
    fun all_are_1200_square_rgba() {
        for (f in pngFiles()) {
            val h = f.inputStream().use { s -> ByteArray(26).also { require(s.read(it) == 26) { "${f.name} too short" } } }
            val sig = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
            assertTrue("${f.name}: bad PNG signature", h.copyOfRange(0, 8).contentEquals(sig))
            fun be32(o: Int) = ((h[o].toInt() and 0xFF) shl 24) or ((h[o + 1].toInt() and 0xFF) shl 16) or
                ((h[o + 2].toInt() and 0xFF) shl 8) or (h[o + 3].toInt() and 0xFF)
            assertEquals("${f.name} width", 1200, be32(16))
            assertEquals("${f.name} height", 1200, be32(20))
            assertEquals("${f.name} color type (6 = RGBA)", 6, h[25].toInt() and 0xFF)
        }
    }
}
