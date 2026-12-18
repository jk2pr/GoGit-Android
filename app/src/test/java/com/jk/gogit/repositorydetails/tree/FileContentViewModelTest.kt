package com.jk.gogit.repositorydetails.tree

import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.navigation.CachedFileContent
import com.jk.gogit.navigation.FileContentCache
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class FileContentViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private val testDispatchers =
        object : DispatcherProvider {
            override val main: CoroutineDispatcher = testDispatcher
            override val io: CoroutineDispatcher = testDispatcher
            override val default: CoroutineDispatcher = testDispatcher
        }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        FileContentCache.clear()
    }

    @After
    fun tearDown() {
        FileContentCache.clear()
        Dispatchers.resetMain()
    }

    @Test
    fun `cache hit emits Content immediately without network call`() =
        runTest(testDispatcher) {
            val cached = CachedFileContent(text = "fun main() {}", isBinary = false, byteSize = 13)
            val key = FileContentCache.putEntry(cached)
            var fetchCount = 0
            val dataSource =
                object : FileContentDataSource {
                    override suspend fun fetchBlob(
                        owner: String,
                        repo: String,
                        ref: String,
                    ): CachedFileContent {
                        fetchCount++
                        return cached
                    }
                }

            val viewModel =
                FileContentViewModel(
                    dataSource = dataSource,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    refPath = "master:app",
                    fileName = "Main.kt",
                    contentKey = key,
                )

            assertEquals(UiState.Content(cached), viewModel.stateFlow.value)
            assertEquals(0, fetchCount)
        }

    @Test
    fun `cache miss fetches blob via GraphQL ref and retry recovers from error`() =
        runTest(testDispatcher) {
            var shouldFail = true
            var requestedRef = ""
            val remoteBlob = CachedFileContent(text = "public class A {}", isBinary = false, byteSize = 17)
            val dataSource =
                object : FileContentDataSource {
                    override suspend fun fetchBlob(
                        owner: String,
                        repo: String,
                        ref: String,
                    ): CachedFileContent {
                        requestedRef = ref
                        if (shouldFail) throw IllegalStateException("Network error")
                        return remoteBlob
                    }
                }

            val viewModel =
                FileContentViewModel(
                    dataSource = dataSource,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    refPath = "master:src/main",
                    fileName = "A.java",
                    contentKey = "evicted-key",
                )
            advanceUntilIdle()

            assertEquals("master:src/main/A.java", requestedRef)
            assertTrue(viewModel.stateFlow.value is UiState.Error)

            shouldFail = false
            viewModel.retry()
            advanceUntilIdle()

            assertEquals(UiState.Content(remoteBlob), viewModel.stateFlow.value)
        }

    @Test
    fun `buildGitBlobRef constructs valid git object expressions`() {
        assertEquals("HEAD:README.md", buildGitBlobRef("", "README.md"))
        assertEquals("master:README.md", buildGitBlobRef("master:", "README.md"))
        assertEquals("master:app/src/Main.kt", buildGitBlobRef("master:app/src", "Main.kt"))
        assertEquals("main:notes.txt", buildGitBlobRef("main", "notes.txt"))
    }
}
