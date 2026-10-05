package dev.sadakat.qandeel.core.data

/**
 * A small access-ordered cache for the bundled Quran's in-memory pages: [get] touches its entry,
 * [put] inserts one and evicts the least recently used past [maxEntries]. The JVM's
 * `LinkedHashMap` access order has no multiplatform equivalent, so the order is explicit.
 */
internal class LruCache<K : Any, V>(private val maxEntries: Int) {

    private val values = HashMap<K, V>()
    private val lastUsedAt = HashMap<K, Long>()
    private var clock = 0L

    /** The cached value under [key], touched as most recently used; null on a miss. */
    fun get(key: K): V? {
        val value = values[key] ?: return null
        lastUsedAt[key] = clock++
        return value
    }

    /** Caches [value] under [key], evicting the least recently used entry past [maxEntries]. */
    fun put(key: K, value: V) {
        values[key] = value
        lastUsedAt[key] = clock++
        while (values.size > maxEntries) {
            val eldest = lastUsedAt.entries.minBy { it.value }.key
            if (eldest == key) break // Never evict the entry just put.
            values.remove(eldest)
            lastUsedAt.remove(eldest)
        }
    }
}
