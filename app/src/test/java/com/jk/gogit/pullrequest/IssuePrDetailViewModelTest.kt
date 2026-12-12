package com.jk.gogit.pullrequest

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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.UnknownHostException

@OptIn(ExperimentalCoroutinesApi::class)
class IssuePrDetailViewModelTest {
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
    fun `initial load emits Content with fetched detail`() =
        runTest(testDispatcher) {
            val fake = FakeIssuePrDetailDataSource()
            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 42,
                    isPullRequest = false,
                )

            advanceUntilIdle()

            val state = viewModel.detailStateFlow.value
            assertTrue(state is UiState.Content<*>)
            val detail = (state as UiState.Content<IssuePrDetailUiModel>).data
            assertEquals(42, detail.number)
            assertEquals("Sample Issue", detail.title)
        }

    @Test
    fun `initial load failure emits Error state`() =
        runTest(testDispatcher) {
            val fake =
                FakeIssuePrDetailDataSource().apply {
                    fetchError = UnknownHostException("offline")
                }
            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 42,
                    isPullRequest = false,
                )

            advanceUntilIdle()

            val state = viewModel.detailStateFlow.value
            assertTrue(state is UiState.Error)
            assertEquals("No Internet Connection", (state as UiState.Error).message)
        }

    @Test
    fun `addComment appends comment and keeps actionState Idle`() =
        runTest(testDispatcher) {
            val fake = FakeIssuePrDetailDataSource()
            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 42,
                    isPullRequest = false,
                )
            advanceUntilIdle()

            viewModel.addComment("   ")
            assertEquals(0, fake.addedComments.size)

            viewModel.addComment("Great catch!")
            advanceUntilIdle()

            val detail = (viewModel.detailStateFlow.value as UiState.Content<IssuePrDetailUiModel>).data
            assertEquals(1, detail.comments.size)
            assertEquals("Great catch!", detail.comments.first().body)
            assertEquals(IssuePrActionState.Idle, viewModel.actionStateFlow.value)
        }

    @Test
    fun `toggleState closes open issue and reopens closed issue`() =
        runTest(testDispatcher) {
            val fake = FakeIssuePrDetailDataSource()
            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 42,
                    isPullRequest = false,
                )
            advanceUntilIdle()

            viewModel.toggleState()
            advanceUntilIdle()

            val closedDetail = (viewModel.detailStateFlow.value as UiState.Content<IssuePrDetailUiModel>).data
            assertEquals(IssuePrState.CLOSED, closedDetail.state)
            assertEquals(false, closedDetail.viewerCanClose)
            assertEquals(true, closedDetail.viewerCanReopen)

            viewModel.toggleState()
            advanceUntilIdle()

            val reopenedDetail = (viewModel.detailStateFlow.value as UiState.Content<IssuePrDetailUiModel>).data
            assertEquals(IssuePrState.OPEN, reopenedDetail.state)
            assertEquals(true, reopenedDetail.viewerCanClose)
            assertEquals(false, reopenedDetail.viewerCanReopen)
        }

    @Test
    fun `addComment failure emits action Error and preserves loaded content`() =
        runTest(testDispatcher) {
            val fake =
                FakeIssuePrDetailDataSource().apply {
                    commentError = UnknownHostException("offline")
                }
            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 42,
                    isPullRequest = false,
                )
            advanceUntilIdle()

            viewModel.addComment("Retry comment")
            advanceUntilIdle()

            assertTrue(viewModel.detailStateFlow.value is UiState.Content<*>)
            assertEquals(
                IssuePrActionState.Error("No Internet Connection"),
                viewModel.actionStateFlow.value,
            )

            viewModel.clearActionError()
            assertEquals(IssuePrActionState.Idle, viewModel.actionStateFlow.value)
        }

    private class FakeIssuePrDetailDataSource : IssuePrDetailDataSource {
        var fetchError: Throwable? = null
        var commentError: Throwable? = null
        val addedComments = mutableListOf<String>()

        override suspend fun fetchDetail(
            owner: String,
            repo: String,
            number: Int,
            isPullRequest: Boolean,
        ): IssuePrDetailUiModel {
            fetchError?.let { throw it }
            return IssuePrDetailUiModel(
                id = "issue-id-1",
                number = number,
                title = "Sample Issue",
                body = "Issue body",
                state = IssuePrState.OPEN,
                isPullRequest = isPullRequest,
                createdAt = "just now",
                authorLogin = owner,
                authorAvatarUrl = "",
                labels = emptyList(),
                comments = emptyList(),
                viewerCanClose = true,
                viewerCanReopen = false,
            )
        }

        override suspend fun addComment(
            subjectId: String,
            body: String,
        ): IssuePrComment {
            commentError?.let { throw it }
            addedComments.add(body)
            return IssuePrComment(
                id = "comment-${addedComments.size}",
                body = body,
                createdAt = "just now",
                authorLogin = "octocat",
                authorAvatarUrl = "",
            )
        }

        override suspend fun setClosed(
            subjectId: String,
            isPullRequest: Boolean,
            close: Boolean,
        ): IssuePrStateUpdate =
            if (close) {
                IssuePrStateUpdate(
                    state = IssuePrState.CLOSED,
                    viewerCanClose = false,
                    viewerCanReopen = true,
                )
            } else {
                IssuePrStateUpdate(
                    state = IssuePrState.OPEN,
                    viewerCanClose = true,
                    viewerCanReopen = false,
                )
            }
    }
}
