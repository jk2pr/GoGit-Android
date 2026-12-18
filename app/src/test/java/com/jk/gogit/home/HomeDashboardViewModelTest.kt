package com.jk.gogit.home

import com.hoppers.GetHomeDashboardQuery
import com.hoppers.fragment.HomeIssueItem
import com.hoppers.fragment.HomePrItem
import com.hoppers.type.IssueState
import com.hoppers.type.PullRequestReviewDecision
import com.hoppers.type.PullRequestState
import com.hoppers.type.StatusState
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.pullrequest.PrCheckStatus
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
class HomeDashboardViewModelTest {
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
    fun `initial load emits Content with dashboard model`() =
        runTest(testDispatcher) {
            val dashboard = sampleDashboard(reviewRequestedCount = 2)
            val fake = FakeHomeDashboardDataSource(ArrayDeque(listOf(Result.success(dashboard))))

            val viewModel = HomeDashboardViewModel(dataSource = fake, dispatchers = testDispatchers)
            advanceUntilIdle()

            val state = viewModel.dashboardStateFlow.value
            assertTrue(state is UiState.Content<*>)
            assertEquals(dashboard, (state as UiState.Content<HomeDashboardUiModel>).data)
            assertFalse(viewModel.isRefreshingFlow.value)
        }

    @Test
    fun `initial load failure emits Error state and retry recovers`() =
        runTest(testDispatcher) {
            val recovered = sampleDashboard(reviewRequestedCount = 1)
            val fake =
                FakeHomeDashboardDataSource(
                    ArrayDeque(
                        listOf(
                            Result.failure(UnknownHostException("offline")),
                            Result.success(recovered),
                        ),
                    ),
                )

            val viewModel = HomeDashboardViewModel(dataSource = fake, dispatchers = testDispatchers)
            advanceUntilIdle()

            val errorState = viewModel.dashboardStateFlow.value
            assertTrue(errorState is UiState.Error)
            assertEquals("No Internet Connection", (errorState as UiState.Error).message)

            viewModel.retry()
            advanceUntilIdle()

            val contentState = viewModel.dashboardStateFlow.value
            assertTrue(contentState is UiState.Content<*>)
            assertEquals(recovered, (contentState as UiState.Content<HomeDashboardUiModel>).data)
        }

    @Test
    fun `refresh updates loaded Content silently and preserves content on refresh failure`() =
        runTest(testDispatcher) {
            val initial = sampleDashboard(reviewRequestedCount = 1)
            val updated = sampleDashboard(reviewRequestedCount = 3)
            val fake =
                FakeHomeDashboardDataSource(
                    ArrayDeque(
                        listOf(
                            Result.success(initial),
                            Result.success(updated),
                            Result.failure(UnknownHostException("offline")),
                        ),
                    ),
                )

            val viewModel = HomeDashboardViewModel(dataSource = fake, dispatchers = testDispatchers)
            advanceUntilIdle()

            viewModel.refresh()
            advanceUntilIdle()

            assertEquals(
                updated,
                (viewModel.dashboardStateFlow.value as UiState.Content<HomeDashboardUiModel>).data,
            )
            assertNull(viewModel.refreshErrorFlow.value)

            viewModel.refresh()
            advanceUntilIdle()

            assertEquals(
                updated,
                (viewModel.dashboardStateFlow.value as UiState.Content<HomeDashboardUiModel>).data,
            )
            assertEquals("No Internet Connection", viewModel.refreshErrorFlow.value)
            assertFalse(viewModel.isRefreshingFlow.value)

            viewModel.clearRefreshError()
            assertNull(viewModel.refreshErrorFlow.value)
        }

    @Test
    fun `toHomeDashboardUiModel deduplicates PRs and orders by attention priority`() {
        val duplicateReviewPr =
            homePrItem(
                number = 10,
                title = "Needs my review",
                updatedAt = "2026-12-18T05:00:00Z",
                reviewDecision = PullRequestReviewDecision.REVIEW_REQUIRED,
                checkState = StatusState.SUCCESS,
            )
        val readyPr =
            homePrItem(
                number = 11,
                title = "Approved and green",
                updatedAt = "2026-12-18T04:00:00Z",
                reviewDecision = PullRequestReviewDecision.APPROVED,
                checkState = StatusState.SUCCESS,
            )
        val changesRequestedPr =
            homePrItem(
                number = 12,
                title = "Failing checks PR",
                updatedAt = "2026-12-18T06:00:00Z",
                reviewDecision = PullRequestReviewDecision.CHANGES_REQUESTED,
                checkState = StatusState.FAILURE,
            )
        val openIssue =
            HomeIssueItem(
                number = 20,
                title = "Assigned issue",
                issueState = IssueState.OPEN,
                updatedAt = "2026-12-18T07:00:00Z",
                createdAt = "2026-12-17T07:00:00Z",
                author = HomeIssueItem.Author(login = "jk2pr"),
                repository =
                    HomeIssueItem.Repository(
                        name = "GoGit-Android",
                        nameWithOwner = "jk2pr/GoGit-Android",
                        owner = HomeIssueItem.Owner(login = "jk2pr"),
                    ),
                comments = HomeIssueItem.Comments(totalCount = 2),
            )

        val queryData =
            GetHomeDashboardQuery.Data(
                viewer =
                    GetHomeDashboardQuery.Viewer(
                        login = "jk2pr",
                        avatarUrl = "https://avatars.example/jk2pr",
                        repositories = GetHomeDashboardQuery.Repositories(totalCount = 15),
                        starredRepositories = GetHomeDashboardQuery.StarredRepositories(totalCount = 9),
                        recentRepositories =
                            GetHomeDashboardQuery.RecentRepositories(
                                nodes =
                                    listOf(
                                        GetHomeDashboardQuery.Node(
                                            name = "GoGit-Android",
                                            nameWithOwner = "jk2pr/GoGit-Android",
                                            isPrivate = false,
                                            updatedAt = "2026-12-18T06:00:00Z",
                                            pushedAt = "2026-12-18T06:30:00Z",
                                            owner = GetHomeDashboardQuery.Owner(login = "jk2pr"),
                                            primaryLanguage =
                                                GetHomeDashboardQuery.PrimaryLanguage(
                                                    name = "Kotlin",
                                                    color = "#A97BFF",
                                                ),
                                            stargazerCount = 12,
                                            pullRequests = GetHomeDashboardQuery.PullRequests(totalCount = 3),
                                        ),
                                    ),
                            ),
                    ),
                reviewRequested =
                    GetHomeDashboardQuery.ReviewRequested(
                        issueCount = 1,
                        nodes =
                            listOf(
                                GetHomeDashboardQuery.Node1(
                                    __typename = "PullRequest",
                                    onPullRequest =
                                        GetHomeDashboardQuery.OnPullRequest(
                                            __typename = "PullRequest",
                                            homePrItem = duplicateReviewPr,
                                        ),
                                ),
                            ),
                    ),
                myOpenPrs =
                    GetHomeDashboardQuery.MyOpenPrs(
                        issueCount = 3,
                        nodes =
                            listOf(
                                GetHomeDashboardQuery.Node2(
                                    __typename = "PullRequest",
                                    onPullRequest =
                                        GetHomeDashboardQuery.OnPullRequest1(
                                            __typename = "PullRequest",
                                            homePrItem = duplicateReviewPr,
                                        ),
                                ),
                                GetHomeDashboardQuery.Node2(
                                    __typename = "PullRequest",
                                    onPullRequest =
                                        GetHomeDashboardQuery.OnPullRequest1(
                                            __typename = "PullRequest",
                                            homePrItem = changesRequestedPr,
                                        ),
                                ),
                                GetHomeDashboardQuery.Node2(
                                    __typename = "PullRequest",
                                    onPullRequest =
                                        GetHomeDashboardQuery.OnPullRequest1(
                                            __typename = "PullRequest",
                                            homePrItem = readyPr,
                                        ),
                                ),
                            ),
                    ),
                myInvolvedPrs = GetHomeDashboardQuery.MyInvolvedPrs(issueCount = 4),
                myOpenIssues =
                    GetHomeDashboardQuery.MyOpenIssues(
                        issueCount = 1,
                        nodes =
                            listOf(
                                GetHomeDashboardQuery.Node3(
                                    __typename = "Issue",
                                    onIssue =
                                        GetHomeDashboardQuery.OnIssue(
                                            __typename = "Issue",
                                            homeIssueItem = openIssue,
                                        ),
                                ),
                            ),
                    ),
            )

        val result = queryData.toHomeDashboardUiModel()

        assertEquals("jk2pr", result.viewerLogin)
        assertEquals(4, result.workSummary.openPullRequestsCount)
        assertEquals(1, result.workSummary.reviewRequestedCount)
        assertEquals(1, result.workSummary.openIssuesCount)
        assertEquals(15, result.workSummary.repositoriesCount)
        assertEquals(9, result.workSummary.starredCount)

        // Deduplicated #10, and ordered: REVIEW_REQUESTED (#10) -> READY_TO_MERGE (#11) -> CHANGES_REQUESTED (#12) -> OPEN_ISSUE (#20)
        assertEquals(listOf(10, 11, 12, 20), result.attentionItems.map { it.number })
        assertEquals(HomeAttentionKind.REVIEW_REQUESTED, result.attentionItems[0].kind)
        assertEquals(HomeAttentionKind.READY_TO_MERGE, result.attentionItems[1].kind)
        assertEquals(PrCheckStatus.PASSED, result.attentionItems[1].checkStatus)
        assertEquals(HomeAttentionKind.CHANGES_REQUESTED, result.attentionItems[2].kind)
        assertEquals(PrCheckStatus.FAILED, result.attentionItems[2].checkStatus)
        assertEquals(HomeAttentionKind.OPEN_ISSUE, result.attentionItems[3].kind)
        assertEquals(1, result.recentRepositories.size)
        assertEquals("GoGit-Android", result.recentRepositories.first().name)
    }

    private fun homePrItem(
        number: Int,
        title: String,
        updatedAt: String,
        reviewDecision: PullRequestReviewDecision?,
        checkState: StatusState?,
    ): HomePrItem =
        HomePrItem(
            number = number,
            title = title,
            prState = PullRequestState.OPEN,
            isDraft = false,
            reviewDecision = reviewDecision,
            updatedAt = updatedAt,
            createdAt = updatedAt,
            author = HomePrItem.Author(login = "jk2pr"),
            repository =
                HomePrItem.Repository(
                    name = "GoGit-Android",
                    nameWithOwner = "jk2pr/GoGit-Android",
                    owner = HomePrItem.Owner(login = "jk2pr"),
                ),
            totalCommentsCount = 1,
            commits =
                HomePrItem.Commits(
                    nodes =
                        checkState?.let {
                            listOf(
                                HomePrItem.Node(
                                    commit =
                                        HomePrItem.Commit(
                                            statusCheckRollup = HomePrItem.StatusCheckRollup(state = it),
                                        ),
                                ),
                            )
                        } ?: emptyList(),
                ),
        )

    private fun sampleDashboard(reviewRequestedCount: Int): HomeDashboardUiModel =
        HomeDashboardUiModel(
            viewerLogin = "jk2pr",
            viewerAvatarUrl = "https://avatars.example/jk2pr",
            workSummary =
                HomeWorkSummary(
                    openIssuesCount = 2,
                    openPullRequestsCount = 3,
                    reviewRequestedCount = reviewRequestedCount,
                    repositoriesCount = 12,
                    starredCount = 7,
                ),
            attentionItems = emptyList(),
            recentRepositories = emptyList(),
        )

    private class FakeHomeDashboardDataSource(
        private val responses: ArrayDeque<Result<HomeDashboardUiModel>>,
    ) : HomeDashboardDataSource {
        override suspend fun fetchDashboard(): HomeDashboardUiModel = responses.removeFirst().getOrThrow()
    }
}
