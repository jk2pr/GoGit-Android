package com.jk.gogit.pullrequest

import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.extensions.GitHubApiException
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.UnknownHostException

@OptIn(ExperimentalCoroutinesApi::class)
class PrChangedFilesViewModelTest {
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
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `parseUnifiedDiffPatch parses hunks, additions, deletions, and line numbers`() {
        val patch =
            """
            @@ -10,4 +10,5 @@ class Sample {
             val a = 1
            -val b = 2
            +val b = 3
            +val c = 4
             }
            \ No newline at end of file
            """.trimIndent()

        val lines = parseUnifiedDiffPatch(patch)

        assertEquals(7, lines.size)

        assertEquals(DiffLineType.HUNK_HEADER, lines[0].type)
        assertNull(lines[0].oldLineNumber)
        assertNull(lines[0].newLineNumber)

        assertEquals(DiffLineType.CONTEXT, lines[1].type)
        assertEquals(10, lines[1].oldLineNumber)
        assertEquals(10, lines[1].newLineNumber)

        assertEquals(DiffLineType.REMOVED, lines[2].type)
        assertEquals(11, lines[2].oldLineNumber)
        assertNull(lines[2].newLineNumber)

        assertEquals(DiffLineType.ADDED, lines[3].type)
        assertNull(lines[3].oldLineNumber)
        assertEquals(11, lines[3].newLineNumber)

        assertEquals(DiffLineType.ADDED, lines[4].type)
        assertNull(lines[4].oldLineNumber)
        assertEquals(12, lines[4].newLineNumber)

        assertEquals(DiffLineType.CONTEXT, lines[5].type)
        assertEquals(12, lines[5].oldLineNumber)
        assertEquals(13, lines[5].newLineNumber)

        assertEquals(DiffLineType.CONTEXT, lines[6].type)
        assertNull(lines[6].oldLineNumber)
        assertNull(lines[6].newLineNumber)
    }

    @Test
    fun `parseUnifiedDiffPatch returns empty list for null or blank patch`() {
        assertTrue(parseUnifiedDiffPatch(null).isEmpty())
        assertTrue(parseUnifiedDiffPatch("   ").isEmpty())
    }

    @Test
    fun `toUiModel maps file statuses and binary patch presence`() {
        val renamedDto =
            PrChangedFileDto(
                sha = "abc",
                filename = "src/NewName.kt",
                previousFilename = "src/OldName.kt",
                status = "renamed",
                additions = 4,
                deletions = 2,
                patch = "@@ -1,1 +1,1 @@\n-old\n+new",
            )
        val binaryDto =
            PrChangedFileDto(
                sha = "def",
                filename = "assets/logo.png",
                status = "added",
                additions = 0,
                deletions = 0,
                patch = null,
            )

        val renamedModel = renamedDto.toUiModel()
        val binaryModel = binaryDto.toUiModel()

        assertEquals(PrFileChangeStatus.RENAMED, renamedModel.status)
        assertEquals("src/OldName.kt", renamedModel.previousFilename)
        assertTrue(renamedModel.hasPatch)
        assertEquals(3, renamedModel.diffLines.size)

        assertEquals(PrFileChangeStatus.ADDED, binaryModel.status)
        assertFalse(binaryModel.hasPatch)
        assertTrue(binaryModel.diffLines.isEmpty())
    }

    @Test
    fun `initial load emits Content with summed additions and deletions`() =
        runTest(testDispatcher) {
            val fake =
                FakePrChangedFilesDataSource(
                    pages =
                        mapOf(
                            1 to
                                PrChangedFilesPage(
                                    files =
                                        listOf(
                                            sampleFile(id = "1", filename = "A.kt", additions = 10, deletions = 2),
                                            sampleFile(id = "2", filename = "B.kt", additions = 5, deletions = 3),
                                        ),
                                    hasMore = true,
                                ),
                        ),
                )

            val viewModel =
                PrChangedFilesViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 7,
                )
            advanceUntilIdle()

            val state = viewModel.stateFlow.value
            assertTrue(state is UiState.Content<*>)
            val content = (state as UiState.Content<PrChangedFilesUiModel>).data
            assertEquals(2, content.files.size)
            assertEquals(15, content.totalAdditions)
            assertEquals(5, content.totalDeletions)
            assertTrue(content.hasMore)
        }

    @Test
    fun `initial load emits Empty when pull request has no files`() =
        runTest(testDispatcher) {
            val fake =
                FakePrChangedFilesDataSource(
                    pages = mapOf(1 to PrChangedFilesPage(files = emptyList(), hasMore = false)),
                )

            val viewModel =
                PrChangedFilesViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 8,
                )
            advanceUntilIdle()

            assertEquals(UiState.Empty, viewModel.stateFlow.value)
        }

    @Test
    fun `initial load emits Error on network or API failure`() =
        runTest(testDispatcher) {
            val fake =
                FakePrChangedFilesDataSource(
                    errorOnPage = mapOf(1 to UnknownHostException("offline")),
                )

            val viewModel =
                PrChangedFilesViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 9,
                )
            advanceUntilIdle()

            val state = viewModel.stateFlow.value
            assertTrue(state is UiState.Error)
            assertEquals("No Internet Connection", (state as UiState.Error).message)
        }

    @Test
    fun `loadMore appends files and handles pagination errors without clearing loaded files`() =
        runTest(testDispatcher) {
            val fake =
                FakePrChangedFilesDataSource(
                    pages =
                        mapOf(
                            1 to
                                PrChangedFilesPage(
                                    files = listOf(sampleFile(id = "1", filename = "A.kt", additions = 4, deletions = 1)),
                                    hasMore = true,
                                ),
                            2 to
                                PrChangedFilesPage(
                                    files =
                                        listOf(
                                            sampleFile(id = "1", filename = "A.kt", additions = 4, deletions = 1),
                                            sampleFile(id = "2", filename = "B.kt", additions = 6, deletions = 3),
                                        ),
                                    hasMore = false,
                                ),
                        ),
                    errorOnPage = mapOf(2 to GitHubApiException("Rate limit exceeded")),
                )

            val viewModel =
                PrChangedFilesViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 10,
                )
            advanceUntilIdle()

            viewModel.loadMore()
            advanceUntilIdle()

            val afterFailedPage = (viewModel.stateFlow.value as UiState.Content<PrChangedFilesUiModel>).data
            assertEquals(1, afterFailedPage.files.size)
            assertFalse(afterFailedPage.isLoadingMore)
            assertTrue(afterFailedPage.hasMore)
            assertEquals("Rate limit exceeded", viewModel.paginationErrorFlow.value)

            viewModel.clearPaginationError()
            assertNull(viewModel.paginationErrorFlow.value)

            fake.errorOnPage = emptyMap()
            viewModel.loadMore()
            advanceUntilIdle()

            val afterSuccessPage = (viewModel.stateFlow.value as UiState.Content<PrChangedFilesUiModel>).data
            assertEquals(2, afterSuccessPage.files.size)
            assertEquals(10, afterSuccessPage.totalAdditions)
            assertEquals(4, afterSuccessPage.totalDeletions)
            assertFalse(afterSuccessPage.hasMore)
        }

    @Test
    fun `initial load with commitSha fetches commit files instead of PR files`() =
        runTest(testDispatcher) {
            val fake =
                FakePrChangedFilesDataSource(
                    commitFiles =
                        mapOf(
                            "acb9b85" to
                                PrChangedFilesPage(
                                    files =
                                        listOf(
                                            sampleFile(
                                                id = "c1",
                                                filename = "CreatePullRequestScreen.kt",
                                                additions = 50,
                                                deletions = 4,
                                            ),
                                        ),
                                    hasMore = false,
                                ),
                        ),
                )

            val viewModel =
                PrChangedFilesViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    number = 45,
                    commitSha = "acb9b85",
                )
            advanceUntilIdle()

            val state = viewModel.stateFlow.value
            assertTrue(state is UiState.Content<*>)
            val content = (state as UiState.Content<PrChangedFilesUiModel>).data
            assertEquals(1, content.files.size)
            assertEquals("CreatePullRequestScreen.kt", content.files.first().filename)
            assertEquals(50, content.totalAdditions)
            assertEquals(4, content.totalDeletions)
            assertFalse(content.hasMore)
        }

    private fun sampleFile(
        id: String,
        filename: String,
        additions: Int,
        deletions: Int,
    ): PrChangedFileUiModel =
        PrChangedFileUiModel(
            id = id,
            filename = filename,
            status = PrFileChangeStatus.MODIFIED,
            additions = additions,
            deletions = deletions,
            diffLines = emptyList(),
            hasPatch = false,
        )

    private class FakePrChangedFilesDataSource(
        private val pages: Map<Int, PrChangedFilesPage> = emptyMap(),
        private val commitFiles: Map<String, PrChangedFilesPage> = emptyMap(),
        var errorOnPage: Map<Int, Throwable> = emptyMap(),
    ) : PrChangedFilesDataSource {
        override suspend fun fetchChangedFiles(
            owner: String,
            repo: String,
            number: Int,
            page: Int,
            perPage: Int,
        ): PrChangedFilesPage {
            errorOnPage[page]?.let { throw it }
            return pages[page] ?: PrChangedFilesPage(files = emptyList(), hasMore = false)
        }

        override suspend fun fetchCommitFiles(
            owner: String,
            repo: String,
            commitSha: String,
        ): PrChangedFilesPage = commitFiles[commitSha] ?: PrChangedFilesPage(files = emptyList(), hasMore = false)
    }
}
