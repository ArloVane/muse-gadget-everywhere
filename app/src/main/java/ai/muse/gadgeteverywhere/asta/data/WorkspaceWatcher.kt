package ai.muse.gadgeteverywhere.asta.data

data class FileStat(val lastModified: Long, val size: Long)

interface FileSource {
    fun stat(relativePath: String): FileStat?
    fun readText(relativePath: String, maxBytes: Int): String?
}

/**
 * Polled by the owner (every >= 5 s). Re-reads [path] only when its stat changed and keeps the
 * last successfully parsed value when the file is oversize or fails to parse. When the file is
 * missing, [current] becomes null (spec: absent file means fallback).
 * Call [tick] from a single thread; [current] may be read from any thread.
 */
class WorkspaceWatcher<T : Any>(
    private val source: FileSource,
    private val path: String,
    private val maxBytes: Int,
    private val parse: (String) -> T?,
) {
    @Volatile
    var current: T? = null
        private set

    private var lastStat: FileStat? = null

    /** @return true when [current] changed. */
    fun tick(): Boolean {
        val st = source.stat(path)
        if (st == null) {
            lastStat = null // so a re-created file with identical stat is read again
            if (current == null) return false
            current = null // file gone: callers fall back (Pengaturan text / manual range)
            return true
        }
        if (st == lastStat) return false
        if (st.size > maxBytes) {
            lastStat = st
            return false
        }
        val text = source.readText(path, maxBytes) ?: return false // I/O failure: retry next tick
        lastStat = st
        val parsed: T? = try {
            parse(text)
        } catch (e: Exception) {
            null
        }
        if (parsed == null) return false
        if (parsed == current) return false
        current = parsed
        return true
    }
}
