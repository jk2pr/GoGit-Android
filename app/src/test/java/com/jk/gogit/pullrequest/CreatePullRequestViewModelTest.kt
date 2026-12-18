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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.UnknownHostException

@OptIn(ExperimentalCoroutinesApi::class)
class CreatePullRequestViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private val testDispatchers =
        object : DispatcherProvider {
            override val main: CoroutineDispatcher = testDispatcher
            override val io: CoroutineDispatcher = testDispatcher
            override val default: CoroutineDispatcher = testDispatcher
        }

    private val viewerUser = CreatePrUserOption(id = "user-viewer", login = "jk2pr", name = "Jitendra")
    private val reviewerUser = CreatePrUserOption(id = "user-rev", login = "octocat", name = "Octocat")
    private val teamOption = CreatePrTeamOption(id = "team-1", name = "Android", combinedSlug = "org/android")
    private val labelBug = CreatePrLabelOption(id = "label-bug", name = "bug", colorHex = "d73a4a")
    private val labelFeature = CreatePrLabelOption(id = "label-feat", name = "enhancement", colorHex = "a2eeef")
    private val milestoneV1 = CreatePrMilestoneOption(id = "ms-1", number = 1, title = "v1.0")
    private val openIssue12 = CreatePrOpenIssueOption(id = "iss-12", number = 12, title = "Support closing issues", authorLogin = "jk2pr")
    private val openIssue25 = CreatePrOpenIssueOption(id = "iss-25", number = 25, title = "Improve markdown links", authorLogin = "octocat")

    private val mainRepo =
        CreatePrRepoTarget(
            id = "repo-1",
            owner = "jk2pr",
            name = "GoGit-Android",
            nameWithOwner = "jk2pr/GoGit-Android",
            defaultBranch = "master",
            branches = listOf("master", "feat/create-pr", "fix/bug"),
            pullRequestTemplate = "## Summary\n- ",
            canManageMetadata = true,
            assignableUsers = listOf(viewerUser, reviewerUser),
            teams = listOf(teamOption),
            labels = listOf(labelBug, labelFeature),
            milestones = listOf(milestoneV1),
            openIssues = listOf(openIssue12, openIssue25),
        )

    private val forkRepo =
        CreatePrRepoTarget(
            id = "fork-1",
            owner = "contributor",
            name = "GoGit-Android",
            nameWithOwner = "contributor/GoGit-Android",
            defaultBranch = "master",
            branches = listOf("master", "feat/fork-change"),
            canManageMetadata = true,
            assignableUsers = listOf(viewerUser),
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial load without head branch sets Idle comparison and default base branch`() =
        runTest(testDispatcher) {
            val fake =
                FakeCreatePullRequestDataSource(
                    contextResult = Result.success(CreatePrContextUiModel(currentRepo = mainRepo)),
                )

            val viewModel =
                CreatePullRequestViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                )
            advanceUntilIdle()

            assertTrue(viewModel.contextStateFlow.value is UiState.Content<*>)
            val form = viewModel.formStateFlow.value
            assertEquals("master", form?.baseBranch)
            assertEquals("", form?.headBranch)
            assertTrue(viewModel.comparisonStateFlow.value is CreatePrComparisonState.Idle)
        }

    @Test
    fun `initial load with non-default head branch compares and prefills single commit title and body`() =
        runTest(testDispatcher) {
            val comparison =
                BranchComparisonUiModel(
                    status = BranchComparisonStatus.AHEAD,
                    aheadBy = 1,
                    behindBy = 0,
                    totalCommits = 1,
                    commits =
                        listOf(
                            CompareCommitUiModel(
                                abbreviatedOid = "abc1234",
                                headline = "feat: Add create PR",
                                body = "Implements GraphQL createPullRequest flow.",
                                authorLogin = "jk2pr",
                                authorAvatarUrl = "",
                                authoredAt = "Today",
                            ),
                        ),
                )
            val fake =
                FakeCreatePullRequestDataSource(
                    contextResult = Result.success(CreatePrContextUiModel(currentRepo = mainRepo)),
                    compareResult = Result.success(comparison),
                )

            val viewModel =
                CreatePullRequestViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    initialHeadBranch = "feat/create-pr",
                )
            advanceUntilIdle()

            val form = viewModel.formStateFlow.value!!
            assertEquals("master", form.baseBranch)
            assertEquals("feat/create-pr", form.headBranch)
            assertEquals("feat: Add create PR", form.title)
            assertEquals("Implements GraphQL createPullRequest flow.", form.body)
            assertTrue(viewModel.comparisonStateFlow.value is CreatePrComparisonState.Loaded)
        }

    @Test
    fun `multi-commit comparison preserves PR template body when user has not edited body`() =
        runTest(testDispatcher) {
            val comparison =
                BranchComparisonUiModel(
                    status = BranchComparisonStatus.AHEAD,
                    aheadBy = 2,
                    behindBy = 0,
                    totalCommits = 2,
                    commits =
                        listOf(
                            CompareCommitUiModel("111", "First commit", "", "jk2pr", "", "Today"),
                            CompareCommitUiModel("222", "Second commit", "", "jk2pr", "", "Today"),
                        ),
                )
            val fake =
                FakeCreatePullRequestDataSource(
                    contextResult = Result.success(CreatePrContextUiModel(currentRepo = mainRepo)),
                    compareResult = Result.success(comparison),
                )

            val viewModel =
                CreatePullRequestViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                )
            advanceUntilIdle()

            viewModel.selectHeadBranch("feat/create-pr")
            advanceUntilIdle()

            val form = viewModel.formStateFlow.value!!
            assertEquals("", form.title)
            assertEquals("## Summary\n- ", form.body)
        }

    @Test
    fun `selecting same branch emits SameBranch state without calling compare`() =
        runTest(testDispatcher) {
            val fake =
                FakeCreatePullRequestDataSource(
                    contextResult = Result.success(CreatePrContextUiModel(currentRepo = mainRepo)),
                )

            val viewModel =
                CreatePullRequestViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                )
            advanceUntilIdle()

            viewModel.selectHeadBranch("master")
            advanceUntilIdle()

            assertTrue(viewModel.comparisonStateFlow.value is CreatePrComparisonState.SameBranch)
            assertEquals(0, fake.compareCalls)
        }

    @Test
    fun `user edited title and body are preserved when switching branches`() =
        runTest(testDispatcher) {
            val comparison =
                BranchComparisonUiModel(
                    status = BranchComparisonStatus.AHEAD,
                    aheadBy = 1,
                    behindBy = 0,
                    totalCommits = 1,
                    commits =
                        listOf(
                            CompareCommitUiModel("abc", "Auto commit headline", "Auto commit body", "jk2pr", "", "Today"),
                        ),
                )
            val fake =
                FakeCreatePullRequestDataSource(
                    contextResult = Result.success(CreatePrContextUiModel(currentRepo = mainRepo)),
                    compareResult = Result.success(comparison),
                )

            val viewModel =
                CreatePullRequestViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    initialHeadBranch = "feat/create-pr",
                )
            advanceUntilIdle()

            viewModel.updateTitle("Custom PR Title")
            viewModel.updateBody("Custom PR Body")
            viewModel.selectHeadBranch("fix/bug")
            advanceUntilIdle()

            val form = viewModel.formStateFlow.value!!
            assertEquals("Custom PR Title", form.title)
            assertEquals("Custom PR Body", form.body)
        }

    @Test
    fun `fork repository defaults baseRepo to parent and namespaces headRefName on submit`() =
        runTest(testDispatcher) {
            val comparison =
                BranchComparisonUiModel(
                    status = BranchComparisonStatus.AHEAD,
                    aheadBy = 1,
                    behindBy = 0,
                    totalCommits = 1,
                    commits =
                        listOf(
                            CompareCommitUiModel("def", "Fork fix", "", "contributor", "", "Today"),
                        ),
                )
            val fake =
                FakeCreatePullRequestDataSource(
                    contextResult =
                        Result.success(
                            CreatePrContextUiModel(
                                currentRepo = forkRepo,
                                parentRepo = mainRepo,
                                isFork = true,
                            ),
                        ),
                    compareResult = Result.success(comparison),
                    createResult =
                        Result.success(
                            CreatedPullRequestResult(
                                id = "pr-99",
                                number = 99,
                                title = "Fork fix",
                                isDraft = true,
                            ),
                        ),
                )

            val viewModel =
                CreatePullRequestViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "contributor",
                    repo = "GoGit-Android",
                    initialHeadBranch = "feat/fork-change",
                )
            advanceUntilIdle()

            val form = viewModel.formStateFlow.value!!
            assertEquals(mainRepo.id, form.baseRepo.id)
            assertEquals(forkRepo.id, form.headRepo.id)
            assertTrue(form.isCrossRepo)

            viewModel.updateSubmitMode(CreatePrSubmitMode.DRAFT)
            viewModel.updateMaintainerCanModify(false)
            viewModel.submitPullRequest()
            advanceUntilIdle()

            val submitted = fake.lastSubmittedRequest!!
            assertEquals(mainRepo.id, submitted.baseRepoId)
            assertEquals("master", submitted.baseBranch)
            assertEquals("contributor:feat/fork-change", submitted.headRefName)
            assertEquals(forkRepo.id, submitted.headRepoId)
            assertEquals(true, submitted.isDraft)
            assertEquals(false, submitted.maintainerCanModify)
            assertEquals(99, viewModel.createdPrFlow.value?.number)
        }

    @Test
    fun `selected reviewers, assignees, labels, and milestone are submitted and reset on base repo change`() =
        runTest(testDispatcher) {
            val comparison =
                BranchComparisonUiModel(
                    status = BranchComparisonStatus.AHEAD,
                    aheadBy = 1,
                    behindBy = 0,
                    totalCommits = 1,
                    commits = listOf(CompareCommitUiModel("abc", "Feature PR", "", "jk2pr", "", "Today")),
                )
            val fake =
                FakeCreatePullRequestDataSource(
                    contextResult =
                        Result.success(
                            CreatePrContextUiModel(
                                currentRepo = forkRepo,
                                parentRepo = mainRepo,
                                isFork = true,
                                viewer = viewerUser,
                            ),
                        ),
                    compareResult = Result.success(comparison),
                )

            val viewModel =
                CreatePullRequestViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "contributor",
                    repo = "GoGit-Android",
                    initialHeadBranch = "feat/fork-change",
                )
            advanceUntilIdle()

            viewModel.toggleReviewerUser(reviewerUser.id)
            viewModel.toggleReviewerTeam(teamOption.id)
            viewModel.assignYourself()
            viewModel.toggleLabel(labelBug.id)
            viewModel.toggleLabel(labelFeature.id)
            viewModel.selectMilestone(milestoneV1.id)

            val updatedForm = viewModel.formStateFlow.value!!
            assertEquals(setOf(reviewerUser.id), updatedForm.selectedReviewerUserIds)
            assertEquals(setOf(teamOption.id), updatedForm.selectedReviewerTeamIds)
            assertEquals(setOf(viewerUser.id), updatedForm.selectedAssigneeIds)
            assertEquals(setOf(labelBug.id, labelFeature.id), updatedForm.selectedLabelIds)
            assertEquals(milestoneV1.id, updatedForm.selectedMilestoneId)

            viewModel.submitPullRequest()
            advanceUntilIdle()

            val submitted = fake.lastSubmittedRequest!!
            assertEquals(listOf(reviewerUser.id), submitted.reviewerUserIds)
            assertEquals(listOf(teamOption.id), submitted.reviewerTeamIds)
            assertEquals(listOf(viewerUser.id), submitted.assigneeIds)
            assertEquals(listOf(labelBug.id, labelFeature.id), submitted.labelIds)
            assertEquals(milestoneV1.id, submitted.milestoneId)

            viewModel.selectBaseRepository(forkRepo)
            advanceUntilIdle()

            val resetForm = viewModel.formStateFlow.value!!
            assertTrue(resetForm.selectedReviewerUserIds.isEmpty())
            assertTrue(resetForm.selectedReviewerTeamIds.isEmpty())
            assertTrue(resetForm.selectedAssigneeIds.isEmpty())
            assertTrue(resetForm.selectedLabelIds.isEmpty())
            assertNull(resetForm.selectedMilestoneId)
        }

    @Test
    fun `existing open PR prevents submission`() =
        runTest(testDispatcher) {
            val comparison =
                BranchComparisonUiModel(
                    status = BranchComparisonStatus.AHEAD,
                    aheadBy = 1,
                    behindBy = 0,
                    totalCommits = 1,
                    commits = listOf(CompareCommitUiModel("111", "Some commit", "", "jk2pr", "", "Today")),
                    existingOpenPr = ExistingOpenPrUiModel(number = 42, title = "Existing PR", isDraft = false, authorLogin = "jk2pr"),
                )
            val fake =
                FakeCreatePullRequestDataSource(
                    contextResult = Result.success(CreatePrContextUiModel(currentRepo = mainRepo)),
                    compareResult = Result.success(comparison),
                )

            val viewModel =
                CreatePullRequestViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    initialHeadBranch = "feat/create-pr",
                )
            advanceUntilIdle()

            viewModel.updateTitle("Attempt duplicate")
            viewModel.submitPullRequest()
            advanceUntilIdle()

            assertNull(fake.lastSubmittedRequest)
            assertNull(viewModel.createdPrFlow.value)
        }

    @Test
    fun `context network error emits Error state and submit error emits CreatePrSubmitState Error`() =
        runTest(testDispatcher) {
            val failingContextFake =
                FakeCreatePullRequestDataSource(
                    contextResult = Result.failure(UnknownHostException("offline")),
                )
            val errorVm =
                CreatePullRequestViewModel(
                    dataSource = failingContextFake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                )
            advanceUntilIdle()
            assertTrue(errorVm.contextStateFlow.value is UiState.Error)
            assertEquals("No Internet Connection", (errorVm.contextStateFlow.value as UiState.Error).message)

            val comparison =
                BranchComparisonUiModel(
                    status = BranchComparisonStatus.AHEAD,
                    aheadBy = 1,
                    behindBy = 0,
                    totalCommits = 1,
                    commits = listOf(CompareCommitUiModel("111", "Fix", "", "jk2pr", "", "Today")),
                )
            val failingSubmitFake =
                FakeCreatePullRequestDataSource(
                    contextResult = Result.success(CreatePrContextUiModel(currentRepo = mainRepo)),
                    compareResult = Result.success(comparison),
                    createResult = Result.failure(GitHubApiException("Permission denied")),
                )
            val submitVm =
                CreatePullRequestViewModel(
                    dataSource = failingSubmitFake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    initialHeadBranch = "feat/create-pr",
                )
            advanceUntilIdle()
            submitVm.submitPullRequest()
            advanceUntilIdle()

            val submitState = submitVm.submitStateFlow.value
            assertTrue(submitState is CreatePrSubmitState.Error)
            assertEquals("Permission denied", (submitState as CreatePrSubmitState.Error).message)
        }

    @Test
    fun `initialLinkedIssueNumber and toggleClosingIssue append Closes keywords on submit and reset on base repo change`() =
        runTest(testDispatcher) {
            val comparison =
                BranchComparisonUiModel(
                    status = BranchComparisonStatus.AHEAD,
                    aheadBy = 1,
                    behindBy = 0,
                    totalCommits = 1,
                    commits = listOf(CompareCommitUiModel("abc", "Fix issue", "", "jk2pr", "", "Today")),
                )
            val fake =
                FakeCreatePullRequestDataSource(
                    contextResult =
                        Result.success(
                            CreatePrContextUiModel(
                                currentRepo = forkRepo,
                                parentRepo = mainRepo,
                                isFork = true,
                                viewer = viewerUser,
                            ),
                        ),
                    compareResult = Result.success(comparison),
                )

            val viewModel =
                CreatePullRequestViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "contributor",
                    repo = "GoGit-Android",
                    initialHeadBranch = "feat/fork-change",
                    initialLinkedIssueNumber = 12,
                )
            advanceUntilIdle()

            assertEquals(setOf(12), viewModel.formStateFlow.value?.selectedClosingIssueNumbers)

            viewModel.toggleClosingIssue(25)
            assertEquals(setOf(12, 25), viewModel.formStateFlow.value?.selectedClosingIssueNumbers)

            viewModel.submitPullRequest()
            advanceUntilIdle()

            val submitted = fake.lastSubmittedRequest!!
            assertEquals("## Summary\n-\n\nCloses #12\nCloses #25", submitted.body)

            viewModel.selectBaseRepository(forkRepo)
            advanceUntilIdle()
            assertTrue(
                viewModel.formStateFlow.value!!
                    .selectedClosingIssueNumbers
                    .isEmpty(),
            )
        }

    @Test
    fun `appendClosingIssueKeywords avoids duplicating issues already referenced by closing keywords`() {
        val bodyWithExistingKeywords =
            """
            Implements the fix.
            Fixes #12
            Resolves: jk2pr/GoGit-Android#25
            Mentions #30 without closing
            """.trimIndent()

        val result =
            appendClosingIssueKeywords(
                body = bodyWithExistingKeywords,
                issueNumbers = setOf(12, 25, 30),
            )

        assertEquals(
            "$bodyWithExistingKeywords\n\nCloses #30",
            result,
        )
        assertEquals(
            "Closes #7",
            appendClosingIssueKeywords(body = "   ", issueNumbers = setOf(7)),
        )
    }

    private data class SubmittedPrRequest(
        val baseRepoId: String,
        val baseBranch: String,
        val headRefName: String,
        val headRepoId: String?,
        val title: String,
        val body: String,
        val isDraft: Boolean,
        val maintainerCanModify: Boolean,
        val reviewerUserIds: List<String>,
        val reviewerTeamIds: List<String>,
        val assigneeIds: List<String>,
        val labelIds: List<String>,
        val milestoneId: String?,
    )

    private class FakeCreatePullRequestDataSource(
        private val contextResult: Result<CreatePrContextUiModel>,
        private val compareResult: Result<BranchComparisonUiModel> =
            Result.success(
                BranchComparisonUiModel(
                    status = BranchComparisonStatus.IDENTICAL,
                    aheadBy = 0,
                    behindBy = 0,
                    totalCommits = 0,
                    commits = emptyList(),
                ),
            ),
        private val createResult: Result<CreatedPullRequestResult> =
            Result.success(
                CreatedPullRequestResult(
                    id = "pr-1",
                    number = 1,
                    title = "Test",
                    isDraft = false,
                ),
            ),
    ) : CreatePullRequestDataSource {
        var compareCalls = 0
        var lastSubmittedRequest: SubmittedPrRequest? = null

        override suspend fun fetchContext(
            owner: String,
            repo: String,
        ): CreatePrContextUiModel = contextResult.getOrThrow()

        override suspend fun compareBranches(
            baseRepo: CreatePrRepoTarget,
            baseBranch: String,
            headRepo: CreatePrRepoTarget,
            headBranch: String,
        ): BranchComparisonUiModel {
            compareCalls++
            return compareResult.getOrThrow()
        }

        override suspend fun createPullRequest(
            baseRepoId: String,
            baseBranch: String,
            headRefName: String,
            headRepoId: String?,
            title: String,
            body: String,
            isDraft: Boolean,
            maintainerCanModify: Boolean,
            reviewerUserIds: List<String>,
            reviewerTeamIds: List<String>,
            assigneeIds: List<String>,
            labelIds: List<String>,
            milestoneId: String?,
        ): CreatedPullRequestResult {
            lastSubmittedRequest =
                SubmittedPrRequest(
                    baseRepoId = baseRepoId,
                    baseBranch = baseBranch,
                    headRefName = headRefName,
                    headRepoId = headRepoId,
                    title = title,
                    body = body,
                    isDraft = isDraft,
                    maintainerCanModify = maintainerCanModify,
                    reviewerUserIds = reviewerUserIds,
                    reviewerTeamIds = reviewerTeamIds,
                    assigneeIds = assigneeIds,
                    labelIds = labelIds,
                    milestoneId = milestoneId,
                )
            return createResult.getOrThrow()
        }
    }
}
