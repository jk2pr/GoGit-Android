package com.jk.gogit.home

import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.pullrequest.IssuePrState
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
class MyWorkListViewModelTest {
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
    fun `buildMyWorkSearchQuery formats PR and Issue queries accurately`() {
        assertEquals(
            "is:open is:pr review-requested:@me archived:false sort:updated-desc",
            buildMyWorkSearchQuery(
                isPullRequest = true,
                filter = MyWorkFilter.REVIEW_REQUESTED,
                stateFilter = MyWorkStateFilter.OPEN,
            ),
        )
        assertEquals(
            "is:closed is:issue assignee:@me archived:false sort:updated-desc",
            buildMyWorkSearchQuery(
                isPullRequest = false,
                filter = MyWorkFilter.ASSIGNED,
                stateFilter = MyWorkStateFilter.CLOSED,
            ),
        )
        assertEquals(
            "is:open is:issue involves:@me archived:false sort:updated-desc",
            buildMyWorkSearchQuery(
                isPullRequest = false,
                filter = MyWorkFilter.REVIEW_REQUESTED,
                stateFilter = MyWorkStateFilter.OPEN,
            ),
        )
    }

    @Test
    fun `initial load respects initialFilter and filter switching reloads`() =
        runTest(testDispatcher) {
            val item1 = sampleItem(number = 49, isPullRequest = true)
            val item2 = sampleItem(number = 48, isPullRequest = true)
            val fake =
                FakeMyWorkListDataSource(
                    responses =
                        ArrayDeque(
                            listOf(
                                Result.success(MyWorkListPage(listOf(item1), totalCount = 1, hasNextPage = false, endCursor = null)),
                                Result.success(MyWorkListPage(listOf(item2), totalCount = 1, hasNextPage = false, endCursor = null)),
                            ),
                        ),
                )

            val viewModel =
                MyWorkListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    isPullRequest = true,
                    initialFilterName = MyWorkFilter.REVIEW_REQUESTED.name,
                )
            advanceUntilIdle()

            assertEquals(MyWorkFilter.REVIEW_REQUESTED, viewModel.selectedFilterFlow.value)
            assertEquals(listOf(MyWorkFilter.REVIEW_REQUESTED to MyWorkStateFilter.OPEN), fake.calls.map { it.filter to it.stateFilter })
            val firstModel = (viewModel.listStateFlow.value as UiState.Content<MyWorkListUiModel>).data
            assertEquals(listOf(item1), firstModel.items)

            viewModel.selectFilter(MyWorkFilter.CREATED)
            advanceUntilIdle()

            assertEquals(MyWorkFilter.CREATED, viewModel.selectedFilterFlow.value)
            val secondModel = (viewModel.listStateFlow.value as UiState.Content<MyWorkListUiModel>).data
            assertEquals(listOf(item2), secondModel.items)
        }

    @Test
    fun `loadMore appends deduplicated items and updates pagination state`() =
        runTest(testDispatcher) {
            val page1Item = sampleItem(number = 10, isPullRequest = false)
            val page2Item = sampleItem(number = 11, isPullRequest = false)
            val fake =
                FakeMyWorkListDataSource(
                    responses =
                        ArrayDeque(
                            listOf(
                                Result.success(
                                    MyWorkListPage(
                                        items = listOf(page1Item),
                                        totalCount = 2,
                                        hasNextPage = true,
                                        endCursor = "cursor-1",
                                    ),
                                ),
                                Result.success(
                                    MyWorkListPage(
                                        items = listOf(page1Item, page2Item),
                                        totalCount = 2,
                                        hasNextPage = false,
                                        endCursor = null,
                                    ),
                                ),
                            ),
                        ),
                )

            val viewModel =
                MyWorkListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    isPullRequest = false,
                )
            advanceUntilIdle()

            viewModel.loadMore()
            advanceUntilIdle()

            assertEquals("cursor-1", fake.calls[1].after)
            val model = (viewModel.listStateFlow.value as UiState.Content<MyWorkListUiModel>).data
            assertEquals(listOf(page1Item, page2Item), model.items)
            assertFalse(model.hasNextPage)
            assertFalse(model.isLoadingMore)
        }

    @Test
    fun `refresh failure preserves existing items and emits refreshError`() =
        runTest(testDispatcher) {
            val existing = sampleItem(number = 5, isPullRequest = true)
            val fake =
                FakeMyWorkListDataSource(
                    responses =
                        ArrayDeque(
                            listOf(
                                Result.success(
                                    MyWorkListPage(
                                        items = listOf(existing),
                                        totalCount = 1,
                                        hasNextPage = false,
                                        endCursor = null,
                                    ),
                                ),
                                Result.failure(UnknownHostException("offline")),
                            ),
                        ),
                )

            val viewModel =
                MyWorkListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    isPullRequest = true,
                )
            advanceUntilIdle()

            viewModel.refresh()
            advanceUntilIdle()

            val state = viewModel.listStateFlow.value
            assertTrue(state is UiState.Content<*>)
            assertEquals(listOf(existing), (state as UiState.Content<MyWorkListUiModel>).data.items)
            assertEquals("No Internet Connection", viewModel.refreshErrorFlow.value)
            assertFalse(viewModel.isRefreshingFlow.value)

            viewModel.clearRefreshError()
            assertNull(viewModel.refreshErrorFlow.value)
        }

    private fun sampleItem(
        number: Int,
        isPullRequest: Boolean,
    ): MyWorkListItem =
        MyWorkListItem(
            owner = "jk2pr",
            repoName = "GoGit-Android",
            nameWithOwner = "jk2pr/GoGit-Android",
            number = number,
            title = "Sample #$number",
            isPullRequest = isPullRequest,
            state = IssuePrState.OPEN,
            authorLogin = "jk2pr",
            updatedAt = "Today",
        )

    private data class CallRecord(
        val isPullRequest: Boolean,
        val filter: MyWorkFilter,
        val stateFilter: MyWorkStateFilter,
        val after: String?,
    )

    private class FakeMyWorkListDataSource(
        private val responses: ArrayDeque<Result<MyWorkListPage>>,
    ) : MyWorkListDataSource {
        val calls = mutableListOf<CallRecord>()

        override suspend fun fetchItems(
            isPullRequest: Boolean,
            filter: MyWorkFilter,
            stateFilter: MyWorkStateFilter,
            after: String?,
        ): MyWorkListPage {
            calls += CallRecord(isPullRequest, filter, stateFilter, after)
            return responses.removeFirst().getOrThrow()
        }
    }
}
