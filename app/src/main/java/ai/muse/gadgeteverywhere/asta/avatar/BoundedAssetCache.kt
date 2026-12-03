package ai.muse.gadgeteverywhere.asta.avatar

/**
 * Byte-bounded cache with its own accounting (no LruCache). Only the names in
 * the last [retain] set (plus the entry being requested) may stay resident.
 */
class BoundedAssetCache<V : Any>(
    val maxBytes: Long,
    private val sizeOf: (V) -> Long,
    private val loader: (String) -> V,
) {
    private val entries = LinkedHashMap<String, V>()
    private var retained: Set<String> = emptySet()

    var totalBytes: Long = 0L
        private set

    var decodeCount: Int = 0
        private set

    @Synchronized
    fun contains(name: String): Boolean = entries.containsKey(name)

    @Synchronized
    fun retain(names: Set<String>) {
        retained = names.toSet()
        evictOutsideRetained()
    }

    @Synchronized
    fun get(name: String): V {
        entries[name]?.let { return it }
        // Release everything outside the retain set before decoding a new entry.
        evictOutsideRetained()
        val value = loader(name)
        decodeCount++
        val size = sizeOf(value)
        if (totalBytes + size > maxBytes) throw IllegalStateException("cache budget")
        entries[name] = value
        totalBytes += size
        return value
    }

    private fun evictOutsideRetained() {
        val it = entries.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (e.key !in retained) {
                totalBytes -= sizeOf(e.value)
                it.remove()
            }
        }
    }
}
