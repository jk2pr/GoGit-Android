package com.jk.gogit.pullrequest

import com.hoppers.GetRepoPullRequestsQuery
import com.hoppers.type.PullRequestState
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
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
class PullRequestListViewModelTest {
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
    fun `initial load emits Content with fetched items`() =
        runTest(testDispatcher) {
            val item =
                PullRequestListItemUiModel(
                    number = 38,
                    title = "Add changed files viewer",
                    body = "Diff support",
                    state = IssuePrState.OPEN,
                    isPullRequest = true,
                    createdAt = "Today",
                    authorLogin = "jk2pr",
                    commentsCount = 2,
                )
            val fake =
                FakePullRequestListDataSource(
                    responses = ArrayDeque(listOf(Result.success(listOf(item)))),
                )

            val viewModel =
                PullRequestListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    isPullRequest = true,
                )
            advanceUntilIdle()

            val state = viewModel.listStateFlow.value
            assertTrue(state is UiState.Content<*>)
            @Suppress("UNCHECKED_CAST")
            val items = (state as UiState.Content<List<PullRequestListItemUiModel>>).data
            assertEquals(listOf(item), items)
            assertFalse(viewModel.isRefreshingFlow.value)
        }

    @Test
    fun `initial load failure emits Error state`() =
        runTest(testDispatcher) {
            val fake =
                FakePullRequestListDataSource(
                    responses = ArrayDeque(listOf(Result.failure(UnknownHostException("offline")))),
                )

            val viewModel =
                PullRequestListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    isPullRequest = false,
                )
            advanceUntilIdle()

            val state = viewModel.listStateFlow.value
            assertTrue(state is UiState.Error)
            assertEquals("No Internet Connection", (state as UiState.Error).message)
        }

    @Test
    fun `refresh updates loaded Content silently without switching to Loading`() =
        runTest(testDispatcher) {
            val openPr =
                PullRequestListItemUiModel(
                    number = 39,
                    title = "feat: PR reviews",
                    body = "",
                    state = IssuePrState.OPEN,
                    isPullRequest = true,
                    createdAt = "Today",
                    authorLogin = "jk2pr",
                    commentsCount = 0,
                )
            val mergedPr =
                openPr.copy(
                    state = IssuePrState.MERGED,
                    mergedByLogin = "jk2pr",
                    commentsCount = 1,
                )
            val fake =
                FakePullRequestListDataSource(
                    responses =
                        ArrayDeque(
                            listOf(
                                Result.success(listOf(openPr)),
                                Result.success(listOf(mergedPr)),
                            ),
                        ),
                )

            val viewModel =
                PullRequestListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    isPullRequest = true,
                )
            advanceUntilIdle()

            viewModel.refresh()
            advanceUntilIdle()

            @Suppress("UNCHECKED_CAST")
            val items = (viewModel.listStateFlow.value as UiState.Content<List<PullRequestListItemUiModel>>).data
            assertEquals(listOf(mergedPr), items)
            assertFalse(viewModel.isRefreshingFlow.value)
            assertNull(viewModel.refreshErrorFlow.value)
            assertEquals(2, fake.fetchCount)
        }

    @Test
    fun `refresh failure preserves existing Content and surfaces refreshError`() =
        runTest(testDispatcher) {
            val initialItem =
                PullRequestListItemUiModel(
                    number = 10,
                    title = "Existing issue",
                    body = "",
                    state = IssuePrState.OPEN,
                    isPullRequest = false,
                    createdAt = "Yesterday",
                    authorLogin = "octocat",
                )
            val fake =
                FakePullRequestListDataSource(
                    responses =
                        ArrayDeque(
                            listOf(
                                Result.success(listOf(initialItem)),
                                Result.failure(UnknownHostException("offline")),
                            ),
                        ),
                )

            val viewModel =
                PullRequestListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    isPullRequest = false,
                )
            advanceUntilIdle()

            viewModel.refresh()
            advanceUntilIdle()

            @Suppress("UNCHECKED_CAST")
            val items = (viewModel.listStateFlow.value as UiState.Content<List<PullRequestListItemUiModel>>).data
            assertEquals(listOf(initialItem), items)
            assertEquals("No Internet Connection", viewModel.refreshErrorFlow.value)
            assertFalse(viewModel.isRefreshingFlow.value)

            viewModel.clearRefreshError()
            assertNull(viewModel.refreshErrorFlow.value)
        }

    @Test
    fun `refresh when in Error state reloads items cleanly`() =
        runTest(testDispatcher) {
            val recoveredItem =
                PullRequestListItemUiModel(
                    number = 12,
                    title = "Recovered PR",
                    body = "",
                    state = IssuePrState.OPEN,
                    isPullRequest = true,
                    createdAt = "Today",
                    authorLogin = "jk2pr",
                )
            val fake =
                FakePullRequestListDataSource(
                    responses =
                        ArrayDeque(
                            listOf(
                                Result.failure(UnknownHostException("offline")),
                                Result.success(listOf(recoveredItem)),
                            ),
                        ),
                )

            val viewModel =
                PullRequestListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    isPullRequest = true,
                )
            advanceUntilIdle()
            assertTrue(viewModel.listStateFlow.value is UiState.Error)

            viewModel.refresh()
            advanceUntilIdle()

            @Suppress("UNCHECKED_CAST")
            val items = (viewModel.listStateFlow.value as UiState.Content<List<PullRequestListItemUiModel>>).data
            assertEquals(listOf(recoveredItem), items)
        }

    @Test
    fun `toPullRequestListItemUiModel prefers totalCommentsCount over issue comments totalCount`() {
        val node =
            GetRepoPullRequestsQuery.Node(
                number = 41,
                title = "Fix/repo detail nav bugs",
                body = "PR description",
                state = PullRequestState.MERGED,
                createdAt = "2026-12-16T08:00:00Z",
                updatedAt = "2026-12-16T08:55:18Z",
                mergedAt = "2026-12-16T08:55:18Z",
                closedAt = "2026-12-16T08:55:18Z",
                isDraft = false,
                author = GetRepoPullRequestsQuery.Author(login = "jk2pr"),
                mergedBy = GetRepoPullRequestsQuery.MergedBy(login = "jk2pr"),
                totalCommentsCount = 2,
                comments = GetRepoPullRequestsQuery.Comments(totalCount = 1),
            )

        val item = node.toPullRequestListItemUiModel()

        assertEquals(41, item.number)
        assertEquals(2, item.commentsCount)
        assertEquals(IssuePrState.MERGED, item.state)
    }

    @Test
    fun `toPullRequestListItemUiModel falls back to comments totalCount when totalCommentsCount is null`() {
        val node =
            GetRepoPullRequestsQuery.Node(
                number = 42,
                title = "Fallback count PR",
                body = "",
                state = PullRequestState.OPEN,
                createdAt = "2026-12-17T08:00:00Z",
                updatedAt = "2026-12-17T08:00:00Z",
                mergedAt = null,
                closedAt = null,
                isDraft = true,
                author = GetRepoPullRequestsQuery.Author(login = "jk2pr"),
                mergedBy = null,
                totalCommentsCount = null,
                comments = GetRepoPullRequestsQuery.Comments(totalCount = 1),
            )

        val item = node.toPullRequestListItemUiModel()

        assertEquals(1, item.commentsCount)
        assertTrue(item.isDraft)
    }

    @Test
    fun `hasIssuesEnabledFlow reflects metadata from fetchItemsWithMetadata`() =
        runTest(testDispatcher) {
            val fake =
                FakePullRequestListDataSource(
                    responses = ArrayDeque(listOf(Result.success(emptyList()))),
                    hasIssuesEnabled = false,
                )

            val viewModel =
                PullRequestListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    isPullRequest = false,
                )
            advanceUntilIdle()

            assertFalse(viewModel.hasIssuesEnabledFlow.value)
        }

    private class FakePullRequestListDataSource(
        private val responses: ArrayDeque<Result<List<PullRequestListItemUiModel>>>,
        private val hasIssuesEnabled: Boolean = true,
    ) : PullRequestListDataSource {
        var fetchCount: Int = 0

        override suspend fun fetchItems(
            owner: String,
            repo: String,
            isPullRequest: Boolean,
        ): List<PullRequestListItemUiModel> {
            fetchCount += 1
            return responses.removeFirst().getOrThrow()
        }

        override suspend fun fetchItemsWithMetadata(
            owner: String,
            repo: String,
            isPullRequest: Boolean,
        ): IssuePrListResult =
            IssuePrListResult(
                items = fetchItems(owner = owner, repo = repo, isPullRequest = isPullRequest),
                hasIssuesEnabled = hasIssuesEnabled,
            )
    }
}
