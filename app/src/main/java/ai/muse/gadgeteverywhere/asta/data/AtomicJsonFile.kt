package ai.muse.gadgeteverywhere.asta.data

import ai.muse.gadgeteverywhere.DeviceBridge
import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import org.json.JSONObject

/**
 * One JSON-object file with the v2 durability rules (design D2, spec "Berkas state tahan gangguan"):
 *
 * - write = partial dot-file (`.name.tmp`, ignored by the workspace fence) → fsync → rename over the target;
 * - never writes more than [maxBytes] and never reads more than [maxBytes];
 * - an unreadable existing file (bad JSON / oversize) is moved to `name.bak` before a new file is
 *   written, so a corrupt file is never silently overwritten;
 * - the last valid content seen is kept in memory ([lastValid]) for callers that must keep showing it.
 *
 * Pure `java.io` + `org.json`; the Android-only part is [forWorkspace].
 */
class AtomicJsonFile(val file: File, val maxBytes: Int) {

    sealed class Read {
        object Missing : Read()
        data class Ok(val json: JSONObject) : Read()
        data class Unreadable(val reason: String) : Read()
    }

    @Volatile var lastValid: JSONObject? = null
        private set

    private val lock = Any()

    init { require(maxBytes > 0) { "maxBytes must be positive" } }

    val backupFile: File get() = File(file.parentFile, file.name + ".bak")
    private val partialFile: File get() = File(file.parentFile, "." + file.name + ".tmp")

    fun read(): Read = synchronized(lock) { readLocked() }

    /** Valid content now if there is any, else the last valid content (or null). */
    fun current(): JSONObject? = (read() as? Read.Ok)?.json ?: lastValid

    /**
     * Atomically replace the file with [value]. Throws [IllegalArgumentException] when the encoded
     * form exceeds [maxBytes] (target untouched) and [IOException] if the filesystem refuses.
     */
    fun write(value: JSONObject) { synchronized(lock) {
        val bytes = value.toString().toByteArray(Charsets.UTF_8)
        require(bytes.size <= maxBytes) { "file_too_large" }
        val dir = file.parentFile ?: throw IOException("no parent directory")
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("cannot create directory")
        if (readLocked() is Read.Unreadable) {
            // Keep the corrupt original for the owner; replace any older backup.
            backupFile.delete()
            if (!file.renameTo(backupFile)) throw IOException("cannot back up unreadable file")
        }
        val partial = partialFile
        try {
            FileOutputStream(partial).use { out ->
                out.write(bytes)
                out.flush()
                out.fd.sync()
            }
            if (!partial.renameTo(file)) throw IOException("rename failed")
        } finally {
            if (partial.exists()) partial.delete()
        }
        lastValid = JSONObject(value.toString())
    } }

    private fun readLocked(): Read {
        if (!file.isFile) return Read.Missing
        if (file.length() > maxBytes) return Read.Unreadable("oversize")
        return try {
            val text = file.readText(Charsets.UTF_8)
            val json = JSONObject(text)
            lastValid = json
            Read.Ok(json)
        } catch (e: org.json.JSONException) {
            Read.Unreadable("invalid_json")
        } catch (e: IOException) {
            Read.Unreadable("io_error")
        }
    }

    companion object {
        /**
         * File under the app workspace, resolved through the same fence as `file.write`
         * ([DeviceBridge.workspaceFile]: no escapes, no symlinks, no dot-segments).
         */
        fun forWorkspace(context: Context, relativePath: String, maxBytes: Int): AtomicJsonFile =
            forWorkspace(relativePath, maxBytes) { DeviceBridge.workspaceFile(context, it) }

        /** Same, with an injectable resolver so the fence behaviour is testable on the JVM. */
        fun forWorkspace(relativePath: String, maxBytes: Int, resolve: (String) -> File): AtomicJsonFile =
            AtomicJsonFile(resolve(relativePath), maxBytes)
    }
}
