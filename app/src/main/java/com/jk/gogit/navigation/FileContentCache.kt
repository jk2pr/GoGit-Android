package com.jk.gogit.navigation

import java.util.UUID

data class CachedFileContent(
    val text: String?,
    val isBinary: Boolean? = null,
    val isTruncated: Boolean = false,
    val byteSize: Int? = null,
    val entryType: String = "blob",
)

object FileContentCache {
    private const val MAX_ENTRIES = 20

    private val entries =
        object : LinkedHashMap<String, CachedFileContent>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedFileContent>?): Boolean = size > MAX_ENTRIES
        }

    @Synchronized
    fun put(content: String): String = putEntry(CachedFileContent(text = content))

    @Synchronized
    fun putEntry(content: CachedFileContent): String {
        val key = UUID.randomUUID().toString()
        entries[key] = content
        return key
    }

    @Synchronized
    fun get(key: String): String? = entries[key]?.text

    @Synchronized
    fun getEntry(key: String): CachedFileContent? = entries[key]

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
