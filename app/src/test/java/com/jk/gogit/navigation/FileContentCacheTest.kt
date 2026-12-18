package com.jk.gogit.navigation

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class FileContentCacheTest {
    @Before
    fun setUp() {
        FileContentCache.clear()
    }

    @After
    fun tearDown() {
        FileContentCache.clear()
    }

    @Test
    fun `put stores content and get retrieves it by returned key`() {
        val key = FileContentCache.put("fun main() = println(\"hello\")")

        assertEquals("fun main() = println(\"hello\")", FileContentCache.get(key))
    }

    @Test
    fun `get returns null for unknown key`() {
        assertNull(FileContentCache.get("missing-key"))
    }

    @Test
    fun `cache evicts least recently used entry when exceeding 20 items`() {
        val firstKey = FileContentCache.put("entry-0")
        val secondKey = FileContentCache.put("entry-1")
        // Touch firstKey so secondKey becomes the least recently used entry.
        assertEquals("entry-0", FileContentCache.get(firstKey))

        repeat(19) { index ->
            FileContentCache.put("extra-$index")
        }

        assertEquals("entry-0", FileContentCache.get(firstKey))
        assertNull(FileContentCache.get(secondKey))
    }

    @Test
    fun `clear removes all cached entries`() {
        val key = FileContentCache.put("content")

        FileContentCache.clear()

        assertNull(FileContentCache.get(key))
    }

    @Test
    fun `putEntry and getEntry preserve blob metadata`() {
        val entry =
            CachedFileContent(
                text = "class Foo",
                isBinary = false,
                isTruncated = true,
                byteSize = 1024,
                entryType = "blob",
            )
        val key = FileContentCache.putEntry(entry)

        assertEquals(entry, FileContentCache.getEntry(key))
        assertEquals("class Foo", FileContentCache.get(key))
    }
}
