package com.jk.gogit.repositorydetails.commits

import com.hoppers.GetCommitsQuery
import com.hoppers.type.StatusState
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.extensions.GitHubApiException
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
class CommitListViewModelTest {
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
    fun `initial load resolves default branch and emits Content`() =
        runTest(testDispatcher) {
            val commit = sampleCommit(oid = "abc1234567890", headline = "Initial commit")
            val fake =
                FakeCommitListDataSource(
                    pagesByBranchAndCursor =
                        mapOf(
                            ("" to null) to
                                Result.success(
                                    RepoCommitsPage(
                                        defaultBranch = "master",
                                        resolvedBranch = "master",
                                        branches = listOf("master", "feat/ui"),
                                        branchesTotalCount = 2,
                                        totalCommitsCount = 12,
                                        groups = listOf(RepoCommitGroup("Today", listOf(commit))),
                                        hasNextPage = false,
                                        endCursor = null,
                                    ),
                                ),
                        ),
                )

            val viewModel =
                CommitListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    login = "jk2pr",
                    repo = "GoGit-Android",
                    initialBranch = "",
                )
            advanceUntilIdle()

            val state = viewModel.stateFlow.value
            assertTrue(state is UiState.Content<*>)
            val model = (state as UiState.Content<CommitListUiModel>).data
            assertEquals("master", model.defaultBranch)
            assertEquals("master", model.selectedBranch)
            assertEquals(listOf("master", "feat/ui"), model.branches)
            assertEquals(12, model.totalCommitsCount)
            assertEquals(1, model.groups.size)
            assertEquals(
                commit,
                model.groups
                    .first()
                    .commits
                    .first(),
            )
        }

    @Test
    fun `initial load failure emits Error and retry recovers`() =
        runTest(testDispatcher) {
            val commit = sampleCommit(oid = "111222333444", headline = "Fix crash")
            val fake =
                FakeCommitListDataSource(
                    sequentialResponses =
                        ArrayDeque(
                            listOf(
                                Result.failure(UnknownHostException("offline")),
                                Result.success(
                                    RepoCommitsPage(
                                        defaultBranch = "main",
                                        resolvedBranch = "main",
                                        branches = listOf("main"),
                                        branchesTotalCount = 1,
                                        totalCommitsCount = 1,
                                        groups = listOf(RepoCommitGroup("Today", listOf(commit))),
                                        hasNextPage = false,
                                        endCursor = null,
                                    ),
                                ),
                            ),
                        ),
                )

            val viewModel =
                CommitListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    login = "jk2pr",
                    repo = "GoGit-Android",
                    initialBranch = "main",
                )
            advanceUntilIdle()

            assertTrue(viewModel.stateFlow.value is UiState.Error)
            assertEquals("No Internet Connection", (viewModel.stateFlow.value as UiState.Error).message)

            viewModel.loadCommits()
            advanceUntilIdle()

            val model = (viewModel.stateFlow.value as UiState.Content<CommitListUiModel>).data
            assertEquals("main", model.selectedBranch)
            assertEquals(listOf(commit), model.groups.first().commits)
        }

    @Test
    fun `switchBranch updates commits and preserves existing commits on failure`() =
        runTest(testDispatcher) {
            val masterCommit = sampleCommit(oid = "aaa1111", headline = "Master commit")
            val featureCommit = sampleCommit(oid = "bbb2222", headline = "Feature commit")
            val fake =
                FakeCommitListDataSource(
                    pagesByBranchAndCursor =
                        mapOf(
                            ("master" to null) to
                                Result.success(
                                    RepoCommitsPage(
                                        defaultBranch = "master",
                                        resolvedBranch = "master",
                                        branches = listOf("master", "feat/ui", "broken"),
                                        branchesTotalCount = 3,
                                        totalCommitsCount = 10,
                                        groups = listOf(RepoCommitGroup("Today", listOf(masterCommit))),
                                        hasNextPage = false,
                                        endCursor = null,
                                    ),
                                ),
                            ("broken" to null) to
                                Result.failure(GitHubApiException("Branch lookup failed")),
                            ("feat/ui" to null) to
                                Result.success(
                                    RepoCommitsPage(
                                        defaultBranch = "master",
                                        resolvedBranch = "feat/ui",
                                        branches = listOf("master", "feat/ui", "broken"),
                                        branchesTotalCount = 3,
                                        totalCommitsCount = 4,
                                        groups = listOf(RepoCommitGroup("Yesterday", listOf(featureCommit))),
                                        hasNextPage = false,
                                        endCursor = null,
                                    ),
                                ),
                        ),
                )

            val viewModel =
                CommitListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    login = "jk2pr",
                    repo = "GoGit-Android",
                    initialBranch = "master",
                )
            advanceUntilIdle()

            viewModel.switchBranch("broken")
            advanceUntilIdle()

            val afterError = (viewModel.stateFlow.value as UiState.Content<CommitListUiModel>).data
            assertEquals("master", afterError.selectedBranch)
            assertFalse(afterError.isSwitchingBranch)
            assertEquals(listOf(masterCommit), afterError.groups.first().commits)
            assertEquals("Branch lookup failed", viewModel.transientErrorFlow.value)

            viewModel.clearTransientError()
            assertNull(viewModel.transientErrorFlow.value)

            viewModel.switchBranch("feat/ui")
            advanceUntilIdle()

            val afterSuccess = (viewModel.stateFlow.value as UiState.Content<CommitListUiModel>).data
            assertEquals("feat/ui", afterSuccess.selectedBranch)
            assertFalse(afterSuccess.isSwitchingBranch)
            assertEquals(4, afterSuccess.totalCommitsCount)
            assertEquals(listOf(featureCommit), afterSuccess.groups.first().commits)
        }

    @Test
    fun `loadMore merges same-date groups and deduplicates commits`() =
        runTest(testDispatcher) {
            val firstCommit = sampleCommit(oid = "111", headline = "First", dateHeader = "Today")
            val secondCommit = sampleCommit(oid = "222", headline = "Second", dateHeader = "Today")
            val olderCommit = sampleCommit(oid = "333", headline = "Third", dateHeader = "Yesterday")
            val fake =
                FakeCommitListDataSource(
                    pagesByBranchAndCursor =
                        mapOf(
                            ("master" to null) to
                                Result.success(
                                    RepoCommitsPage(
                                        defaultBranch = "master",
                                        resolvedBranch = "master",
                                        branches = listOf("master"),
                                        branchesTotalCount = 1,
                                        totalCommitsCount = 3,
                                        groups = listOf(RepoCommitGroup("Today", listOf(firstCommit))),
                                        hasNextPage = true,
                                        endCursor = "cursor-1",
                                    ),
                                ),
                            ("master" to "cursor-1") to
                                Result.success(
                                    RepoCommitsPage(
                                        defaultBranch = "master",
                                        resolvedBranch = "master",
                                        branches = listOf("master"),
                                        branchesTotalCount = 1,
                                        totalCommitsCount = 3,
                                        groups =
                                            listOf(
                                                RepoCommitGroup("Today", listOf(firstCommit, secondCommit)),
                                                RepoCommitGroup("Yesterday", listOf(olderCommit)),
                                            ),
                                        hasNextPage = false,
                                        endCursor = null,
                                    ),
                                ),
                        ),
                )

            val viewModel =
                CommitListViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    login = "jk2pr",
                    repo = "GoGit-Android",
                    initialBranch = "master",
                )
            advanceUntilIdle()

            viewModel.loadMore()
            advanceUntilIdle()

            val model = (viewModel.stateFlow.value as UiState.Content<CommitListUiModel>).data
            assertEquals(2, model.groups.size)
            assertEquals("Today", model.groups[0].dateHeader)
            assertEquals(listOf(firstCommit, secondCommit), model.groups[0].commits)
            assertEquals("Yesterday", model.groups[1].dateHeader)
            assertEquals(listOf(olderCommit), model.groups[1].commits)
            assertFalse(model.hasNextPage)
            assertFalse(model.isLoadingMore)
        }

    @Test
    fun `toRepoCommitsPage maps branches, signature, status checks, and stats`() {
        val repository =
            GetCommitsQuery.Repository(
                defaultBranchRef = GetCommitsQuery.DefaultBranchRef(name = "master"),
                refs =
                    GetCommitsQuery.Refs(
                        totalCount = 3,
                        nodes =
                            listOf(
                                GetCommitsQuery.Node(name = "alpha"),
                                GetCommitsQuery.Node(name = "master"),
                                GetCommitsQuery.Node(name = "feat/ui"),
                            ),
                    ),
                commitTarget =
                    GetCommitsQuery.CommitTarget(
                        __typename = "Commit",
                        onCommit =
                            GetCommitsQuery.OnCommit(
                                history =
                                    GetCommitsQuery.History(
                                        totalCount = 42,
                                        pageInfo =
                                            GetCommitsQuery.PageInfo(
                                                hasNextPage = true,
                                                endCursor = "cursor-next",
                                            ),
                                        commits =
                                            listOf(
                                                GetCommitsQuery.Commit(
                                                    oid = "fa166f15bb81a79c889418bb00545207368d0334",
                                                    abbreviatedOid = "fa166f1",
                                                    message = "Headline\n\nBody text",
                                                    messageHeadline = "Headline",
                                                    messageBody = "Body text",
                                                    committedDate = "2026-12-18T02:00:00Z",
                                                    authoredDate = "2026-12-18T02:00:00Z",
                                                    additions = 120,
                                                    deletions = 15,
                                                    changedFilesIfAvailable = 6,
                                                    author =
                                                        GetCommitsQuery.Author(
                                                            name = "Jitendra",
                                                            email = "jk2praj@gmail.com",
                                                            date = "2026-12-18T02:00:00Z",
                                                            avatarUrl = "https://example.com/a.png",
                                                            user =
                                                                GetCommitsQuery.User(
                                                                    login = "jk2pr",
                                                                    avatarUrl = "https://example.com/u.png",
                                                                ),
                                                        ),
                                                    signature = GetCommitsQuery.Signature(isValid = true),
                                                    statusCheckRollup =
                                                        GetCommitsQuery.StatusCheckRollup(
                                                            state = StatusState.SUCCESS,
                                                        ),
                                                ),
                                            ),
                                    ),
                            ),
                    ),
            )

        val page = repository.toRepoCommitsPage(requestedBranch = "feat/ui")

        assertEquals("master", page.defaultBranch)
        assertEquals("feat/ui", page.resolvedBranch)
        assertEquals(listOf("master", "feat/ui", "alpha"), page.branches)
        assertEquals(3, page.branchesTotalCount)
        assertEquals(42, page.totalCommitsCount)
        assertTrue(page.hasNextPage)
        assertEquals("cursor-next", page.endCursor)
        val commit =
            page.groups
                .single()
                .commits
                .single()
        assertEquals("fa166f1", commit.shortSha)
        assertEquals("Headline", commit.headline)
        assertEquals("Body text", commit.body)
        assertEquals("jk2pr", commit.authorLogin)
        assertEquals("https://example.com/u.png", commit.authorAvatarUrl)
        assertTrue(commit.isVerified)
        assertEquals(PrCheckStatus.PASSED, commit.checkStatus)
        assertEquals(120, commit.additions)
        assertEquals(15, commit.deletions)
        assertEquals(6, commit.changedFiles)
    }

    private fun sampleCommit(
        oid: String,
        headline: String,
        dateHeader: String = "Today",
    ): RepoCommitItem =
        RepoCommitItem(
            oid = oid,
            shortSha = oid.take(7),
            headline = headline,
            body = "",
            authorName = "Jitendra",
            authorLogin = "jk2pr",
            authorAvatarUrl = "",
            relativeDate = "1 hour ago",
            dateGroupHeader = dateHeader,
        )

    private class FakeCommitListDataSource(
        private val pagesByBranchAndCursor: Map<Pair<String, String?>, Result<RepoCommitsPage>> = emptyMap(),
        private val sequentialResponses: ArrayDeque<Result<RepoCommitsPage>> = ArrayDeque(),
    ) : CommitListDataSource {
        override suspend fun fetchCommits(
            owner: String,
            repo: String,
            branch: String,
            after: String?,
            first: Int,
        ): RepoCommitsPage {
            if (sequentialResponses.isNotEmpty()) {
                return sequentialResponses.removeFirst().getOrThrow()
            }
            return pagesByBranchAndCursor[branch to after]?.getOrThrow()
                ?: error("Unexpected fetchCommits call for branch=$branch after=$after")
        }
    }
}
