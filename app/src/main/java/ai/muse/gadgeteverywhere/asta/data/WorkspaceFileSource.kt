package ai.muse.gadgeteverywhere.asta.data

import ai.muse.gadgeteverywhere.DeviceBridge
import android.content.Context
import java.io.File

/**
 * [FileSource] over the app workspace. Every path goes through [DeviceBridge.workspaceFile], so
 * paths outside the workspace and dot-files / dot-directories (half-written `.x.tmp`) are refused.
 */
class WorkspaceFileSource(private val context: Context) : FileSource {
    private fun resolve(relativePath: String): File? = try {
        DeviceBridge.workspaceFile(context, relativePath).takeIf { it.isFile }
    } catch (e: IllegalArgumentException) {
        null
    } catch (e: java.io.IOException) {
        null
    }

    override fun stat(relativePath: String): FileStat? {
        val f = resolve(relativePath) ?: return null
        return FileStat(f.lastModified(), f.length())
    }

    override fun readText(relativePath: String, maxBytes: Int): String? {
        val f = resolve(relativePath) ?: return null
        return try {
            f.inputStream().use { input ->
                val buf = ByteArray(maxBytes + 1)
                var n = 0
                while (n < buf.size) {
                    val r = input.read(buf, n, buf.size - n)
                    if (r < 0) break
                    n += r
                }
                if (n > maxBytes) null else String(buf, 0, n, Charsets.UTF_8)
            }
        } catch (e: java.io.IOException) {
            null
        }
    }
}
