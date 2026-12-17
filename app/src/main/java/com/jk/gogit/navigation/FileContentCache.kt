package com.jk.gogit.navigation

import java.util.UUID

object FileContentCache {
    private const val MAX_ENTRIES = 20

    private val entries =
        object : LinkedHashMap<String, String>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > MAX_ENTRIES
        }

    @Synchronized
    fun put(content: String): String {
        val key = UUID.randomUUID().toString()
        entries[key] = content
        return key
    }

    @Synchronized
    fun get(key: String): String? = entries[key]

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
