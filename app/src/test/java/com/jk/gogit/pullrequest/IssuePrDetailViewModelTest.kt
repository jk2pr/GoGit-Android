package com.jk.gogit.pullrequest

import com.hoppers.GetIssueDetailQuery
import com.hoppers.GetPullRequestCommitsQuery
import com.hoppers.GetPullRequestDetailQuery
import com.hoppers.type.CheckConclusionState
import com.hoppers.type.CheckStatusState
import com.hoppers.type.IssueState
import com.hoppers.type.MergeableState
import com.hoppers.type.PullRequestReviewState
import com.hoppers.type.PullRequestState
import com.hoppers.type.StatusState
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

    @Test
    fun `mergePullRequest transitions PR to MERGED using selected method`() =
        runTest(testDispatcher) {
            val fake = FakeIssuePrDetailDataSource()
            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 10,
                    isPullRequest = true,
                )
            advanceUntilIdle()

            viewModel.mergePullRequest(PrMergeMethod.SQUASH)
            advanceUntilIdle()

            assertEquals(PrMergeMethod.SQUASH, fake.lastMergeMethod)
            val mergedDetail = (viewModel.detailStateFlow.value as UiState.Content<IssuePrDetailUiModel>).data
            assertEquals(IssuePrState.MERGED, mergedDetail.state)
            assertEquals("octocat", mergedDetail.mergedByLogin)
            assertEquals("just now", mergedDetail.mergedAt)
            assertEquals(false, mergedDetail.viewerCanClose)
            assertEquals(IssuePrActionState.Idle, viewModel.actionStateFlow.value)
        }

    @Test
    fun `mergePullRequest is ignored when draft conflicting or method disallowed`() =
        runTest(testDispatcher) {
            val fake =
                FakeIssuePrDetailDataSource().apply {
                    isDraft = true
                }
            val draftVm =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 11,
                    isPullRequest = true,
                )
            advanceUntilIdle()
            draftVm.mergePullRequest(PrMergeMethod.MERGE)
            advanceUntilIdle()
            assertNull(fake.lastMergeMethod)

            fake.isDraft = false
            fake.mergeable = PrMergeableState.CONFLICTING
            val conflictVm =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 12,
                    isPullRequest = true,
                )
            advanceUntilIdle()
            conflictVm.mergePullRequest(PrMergeMethod.MERGE)
            advanceUntilIdle()
            assertNull(fake.lastMergeMethod)

            fake.mergeable = PrMergeableState.MERGEABLE
            fake.allowedMergeMethods = listOf(PrMergeMethod.SQUASH)
            val disallowedMethodVm =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 13,
                    isPullRequest = true,
                )
            advanceUntilIdle()
            disallowedMethodVm.mergePullRequest(PrMergeMethod.REBASE)
            advanceUntilIdle()
            assertNull(fake.lastMergeMethod)
        }

    @Test
    fun `mergePullRequest failure surfaces GitHubApiException message`() =
        runTest(testDispatcher) {
            val fake =
                FakeIssuePrDetailDataSource().apply {
                    mergeError = GitHubApiException("Required status check is expected.")
                }
            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 14,
                    isPullRequest = true,
                )
            advanceUntilIdle()

            viewModel.mergePullRequest(PrMergeMethod.MERGE)
            advanceUntilIdle()

            val detail = (viewModel.detailStateFlow.value as UiState.Content<IssuePrDetailUiModel>).data
            assertEquals(IssuePrState.OPEN, detail.state)
            assertEquals(
                IssuePrActionState.Error("Required status check is expected."),
                viewModel.actionStateFlow.value,
            )
        }

    @Test
    fun `PR checks rollup is exposed on load and preserved across comment and merge`() =
        runTest(testDispatcher) {
            val expectedChecks =
                PrChecksRollup(
                    overallStatus = PrCheckStatus.PASSED,
                    totalCount = 2,
                    items =
                        listOf(
                            PrCheckItem(
                                name = "Android CI",
                                status = PrCheckStatus.PASSED,
                                appName = "GitHub Actions",
                                summary = "All tests passed",
                                detailsUrl = "https://github.com/octocat/hello-world/actions/runs/1",
                                isRequired = true,
                            ),
                            PrCheckItem(
                                name = "GitGuardian Security Checks",
                                status = PrCheckStatus.PASSED,
                                appName = "GitGuardian",
                                summary = "No secrets detected",
                                detailsUrl = "https://dashboard.gitguardian.com",
                                isRequired = false,
                            ),
                        ),
                )
            val fake =
                FakeIssuePrDetailDataSource().apply {
                    checks = expectedChecks
                }
            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 15,
                    isPullRequest = true,
                )
            advanceUntilIdle()

            val loaded = (viewModel.detailStateFlow.value as UiState.Content<IssuePrDetailUiModel>).data
            assertEquals(expectedChecks, loaded.checks)

            viewModel.addComment("Checks look green!")
            advanceUntilIdle()
            viewModel.mergePullRequest(PrMergeMethod.SQUASH)
            advanceUntilIdle()

            val merged = (viewModel.detailStateFlow.value as UiState.Content<IssuePrDetailUiModel>).data
            assertEquals(IssuePrState.MERGED, merged.state)
            assertEquals(expectedChecks, merged.checks)
        }

    @Test
    fun `toPrChecksRollup maps CheckRun and StatusContext states and sorts failures first`() {
        val rollup =
            GetPullRequestDetailQuery.StatusCheckRollup(
                state = StatusState.FAILURE,
                contexts =
                    GetPullRequestDetailQuery.Contexts(
                        totalCount = 4,
                        nodes =
                            listOf(
                                GetPullRequestDetailQuery.Node3(
                                    __typename = "CheckRun",
                                    onCheckRun =
                                        GetPullRequestDetailQuery.OnCheckRun(
                                            name = "Android CI",
                                            title = "Passed",
                                            status = CheckStatusState.COMPLETED,
                                            conclusion = CheckConclusionState.SUCCESS,
                                            detailsUrl = null,
                                            permalink = "https://github.com/org/repo/runs/1",
                                            startedAt = "2026-12-17T10:00:00Z",
                                            completedAt = "2026-12-17T10:05:00Z",
                                            isRequired = true,
                                            checkSuite =
                                                GetPullRequestDetailQuery.CheckSuite(
                                                    createdAt = "2026-12-17T09:59:50Z",
                                                    updatedAt = "2026-12-17T10:05:00Z",
                                                    app = GetPullRequestDetailQuery.App(name = "GitHub Actions"),
                                                    workflowRun = null,
                                                ),
                                        ),
                                    onStatusContext = null,
                                ),
                                GetPullRequestDetailQuery.Node3(
                                    __typename = "CheckRun",
                                    onCheckRun =
                                        GetPullRequestDetailQuery.OnCheckRun(
                                            name = "build",
                                            title = "Running",
                                            status = CheckStatusState.IN_PROGRESS,
                                            conclusion = null,
                                            detailsUrl = "https://github.com/org/repo/runs/2",
                                            permalink = "https://github.com/org/repo/runs/2",
                                            startedAt = "2026-12-17T10:01:00Z",
                                            completedAt = null,
                                            isRequired = false,
                                            checkSuite =
                                                GetPullRequestDetailQuery.CheckSuite(
                                                    createdAt = "2026-12-17T10:00:50Z",
                                                    updatedAt = "2026-12-17T10:01:00Z",
                                                    app = GetPullRequestDetailQuery.App(name = "GitHub Actions"),
                                                    workflowRun = null,
                                                ),
                                        ),
                                    onStatusContext = null,
                                ),
                                GetPullRequestDetailQuery.Node3(
                                    __typename = "StatusContext",
                                    onCheckRun = null,
                                    onStatusContext =
                                        GetPullRequestDetailQuery.OnStatusContext(
                                            context = "ci/legacy-lint",
                                            state = StatusState.FAILURE,
                                            description = "Lint failed",
                                            targetUrl = "https://ci.example.com/123",
                                            createdAt = "2026-12-17T10:02:00Z",
                                            isRequired = true,
                                        ),
                                ),
                                GetPullRequestDetailQuery.Node3(
                                    __typename = "CheckRun",
                                    onCheckRun =
                                        GetPullRequestDetailQuery.OnCheckRun(
                                            name = "GitGuardian",
                                            title = null,
                                            status = CheckStatusState.COMPLETED,
                                            conclusion = CheckConclusionState.SKIPPED,
                                            detailsUrl = "https://dashboard.gitguardian.com/1",
                                            permalink = "https://github.com/org/repo/runs/3",
                                            startedAt = "2026-12-17T10:00:00Z",
                                            completedAt = "2026-12-17T10:00:10Z",
                                            isRequired = false,
                                            checkSuite =
                                                GetPullRequestDetailQuery.CheckSuite(
                                                    createdAt = "2026-12-17T09:59:50Z",
                                                    updatedAt = "2026-12-17T10:00:10Z",
                                                    app = GetPullRequestDetailQuery.App(name = "GitGuardian"),
                                                    workflowRun = null,
                                                ),
                                        ),
                                    onStatusContext = null,
                                ),
                            ),
                    ),
            )

        val mapped = rollup.toPrChecksRollup()!!
        assertEquals(PrCheckStatus.FAILED, mapped.overallStatus)
        assertEquals(4, mapped.totalCount)
        assertEquals(
            listOf(
                PrCheckStatus.FAILED,
                PrCheckStatus.PENDING,
                PrCheckStatus.PASSED,
                PrCheckStatus.NEUTRAL,
            ),
            mapped.items.map { it.status },
        )
        assertEquals("ci/legacy-lint", mapped.items[0].name)
        assertEquals(true, mapped.items[0].isRequired)
        assertEquals("https://ci.example.com/123", mapped.items[0].detailsUrl)
        assertEquals("https://github.com/org/repo/runs/1", mapped.items[2].detailsUrl)
        assertEquals("GitHub Actions", mapped.items[2].appName)
    }

    @Test
    fun `toPrChecksRollup deduplicates repeated check runs and status contexts using latest run`() {
        val rollup =
            GetPullRequestDetailQuery.StatusCheckRollup(
                state = StatusState.SUCCESS,
                contexts =
                    GetPullRequestDetailQuery.Contexts(
                        totalCount = 7,
                        nodes =
                            listOf(
                                checkRunNode(
                                    name = "build",
                                    appName = "GitHub Actions",
                                    workflowId = "wf-android",
                                    status = CheckStatusState.COMPLETED,
                                    conclusion = CheckConclusionState.FAILURE,
                                    detailsUrl = "https://github.com/org/repo/runs/101",
                                    startedAt = "2026-12-17T10:57:23Z",
                                    completedAt = "2026-12-17T11:00:49Z",
                                    suiteCreatedAt = "2026-12-17T10:57:20Z",
                                    suiteUpdatedAt = "2026-12-17T11:00:49Z",
                                ),
                                checkRunNode(
                                    name = "build",
                                    appName = "GitHub Actions",
                                    workflowId = "wf-android",
                                    status = CheckStatusState.COMPLETED,
                                    conclusion = CheckConclusionState.SUCCESS,
                                    detailsUrl = "https://github.com/org/repo/runs/103",
                                    startedAt = "2026-12-17T11:12:33Z",
                                    completedAt = "2026-12-17T11:17:39Z",
                                    suiteCreatedAt = "2026-12-17T11:12:30Z",
                                    suiteUpdatedAt = "2026-12-17T11:17:39Z",
                                ),
                                checkRunNode(
                                    name = "build",
                                    appName = "GitHub Actions",
                                    workflowId = "wf-android",
                                    status = CheckStatusState.COMPLETED,
                                    conclusion = CheckConclusionState.CANCELLED,
                                    detailsUrl = "https://github.com/org/repo/runs/102",
                                    startedAt = "2026-12-17T10:59:55Z",
                                    completedAt = "2026-12-17T11:04:43Z",
                                    suiteCreatedAt = "2026-12-17T10:59:50Z",
                                    suiteUpdatedAt = "2026-12-17T11:04:43Z",
                                ),
                                checkRunNode(
                                    name = "build",
                                    appName = "GitHub Actions",
                                    workflowId = "wf-release",
                                    status = CheckStatusState.IN_PROGRESS,
                                    conclusion = null,
                                    detailsUrl = "https://github.com/org/repo/runs/201",
                                    startedAt = "2026-12-17T11:15:00Z",
                                    completedAt = null,
                                    suiteCreatedAt = "2026-12-17T11:14:55Z",
                                    suiteUpdatedAt = "2026-12-17T11:15:00Z",
                                ),
                                checkRunNode(
                                    name = "Analyze (actions)",
                                    appName = "GitHub Actions",
                                    workflowId = "wf-codeql",
                                    status = CheckStatusState.COMPLETED,
                                    conclusion = CheckConclusionState.SUCCESS,
                                    detailsUrl = "https://github.com/org/repo/runs/302",
                                    startedAt = "2026-12-17T11:12:27Z",
                                    completedAt = "2026-12-17T11:12:59Z",
                                    suiteCreatedAt = "2026-12-17T11:12:20Z",
                                    suiteUpdatedAt = "2026-12-17T11:12:59Z",
                                ),
                                checkRunNode(
                                    name = "Analyze (actions)",
                                    appName = "GitHub Actions",
                                    workflowId = "wf-codeql",
                                    status = CheckStatusState.COMPLETED,
                                    conclusion = CheckConclusionState.FAILURE,
                                    detailsUrl = "https://github.com/org/repo/runs/301",
                                    startedAt = "2026-12-17T10:57:23Z",
                                    completedAt = "2026-12-17T10:58:03Z",
                                    suiteCreatedAt = "2026-12-17T10:57:20Z",
                                    suiteUpdatedAt = "2026-12-17T10:58:03Z",
                                ),
                                GetPullRequestDetailQuery.Node3(
                                    __typename = "StatusContext",
                                    onCheckRun = null,
                                    onStatusContext =
                                        GetPullRequestDetailQuery.OnStatusContext(
                                            context = "ci/external",
                                            state = StatusState.FAILURE,
                                            description = "Old failure",
                                            targetUrl = "https://ci.example.com/1",
                                            createdAt = "2026-12-17T10:55:00Z",
                                            isRequired = false,
                                        ),
                                ),
                                GetPullRequestDetailQuery.Node3(
                                    __typename = "StatusContext",
                                    onCheckRun = null,
                                    onStatusContext =
                                        GetPullRequestDetailQuery.OnStatusContext(
                                            context = "ci/external",
                                            state = StatusState.SUCCESS,
                                            description = "Latest passed",
                                            targetUrl = "https://ci.example.com/2",
                                            createdAt = "2026-12-17T11:10:00Z",
                                            isRequired = false,
                                        ),
                                ),
                            ),
                    ),
            )

        val mapped = rollup.toPrChecksRollup()!!
        assertEquals(4, mapped.totalCount)
        assertEquals(4, mapped.items.size)
        assertEquals(PrCheckStatus.PENDING, mapped.overallStatus)
        assertEquals("https://github.com/org/repo/runs/201", mapped.items[0].detailsUrl)
        assertEquals(PrCheckStatus.PENDING, mapped.items[0].status)

        val androidBuild = mapped.items.first { it.detailsUrl == "https://github.com/org/repo/runs/103" }
        assertEquals(PrCheckStatus.PASSED, androidBuild.status)

        val analyze = mapped.items.first { it.name == "Analyze (actions)" }
        assertEquals(PrCheckStatus.PASSED, analyze.status)
        assertEquals("https://github.com/org/repo/runs/302", analyze.detailsUrl)

        val external = mapped.items.first { it.name == "ci/external" }
        assertEquals(PrCheckStatus.PASSED, external.status)
        assertEquals("https://ci.example.com/2", external.detailsUrl)
    }

    @Test
    fun `toPrChecksRollup prefers newly queued check run over older completed run`() {
        val rollup =
            GetPullRequestDetailQuery.StatusCheckRollup(
                state = StatusState.SUCCESS,
                contexts =
                    GetPullRequestDetailQuery.Contexts(
                        totalCount = 2,
                        nodes =
                            listOf(
                                checkRunNode(
                                    name = "build",
                                    appName = "GitHub Actions",
                                    workflowId = "wf-android",
                                    status = CheckStatusState.COMPLETED,
                                    conclusion = CheckConclusionState.SUCCESS,
                                    detailsUrl = "https://github.com/org/repo/runs/1",
                                    startedAt = "2026-12-17T10:57:23Z",
                                    completedAt = "2026-12-17T11:00:49Z",
                                    suiteCreatedAt = "2026-12-17T10:57:20Z",
                                    suiteUpdatedAt = "2026-12-17T11:00:49Z",
                                ),
                                checkRunNode(
                                    name = "build",
                                    appName = "GitHub Actions",
                                    workflowId = "wf-android",
                                    status = CheckStatusState.QUEUED,
                                    conclusion = null,
                                    detailsUrl = "https://github.com/org/repo/runs/2",
                                    startedAt = null,
                                    completedAt = null,
                                    suiteCreatedAt = "2026-12-17T11:05:00Z",
                                    suiteUpdatedAt = "2026-12-17T11:05:00Z",
                                ),
                            ),
                    ),
            )

        val mapped = rollup.toPrChecksRollup()!!
        assertEquals(1, mapped.totalCount)
        assertEquals(PrCheckStatus.PENDING, mapped.overallStatus)
        assertEquals("https://github.com/org/repo/runs/2", mapped.items.single().detailsUrl)
    }

    private fun checkRunNode(
        name: String,
        appName: String,
        workflowId: String?,
        status: CheckStatusState,
        conclusion: CheckConclusionState?,
        detailsUrl: String,
        startedAt: String?,
        completedAt: String?,
        suiteCreatedAt: String,
        suiteUpdatedAt: String,
    ): GetPullRequestDetailQuery.Node3 =
        GetPullRequestDetailQuery.Node3(
            __typename = "CheckRun",
            onCheckRun =
                GetPullRequestDetailQuery.OnCheckRun(
                    name = name,
                    title = null,
                    status = status,
                    conclusion = conclusion,
                    detailsUrl = detailsUrl,
                    permalink = detailsUrl,
                    startedAt = startedAt,
                    completedAt = completedAt,
                    isRequired = false,
                    checkSuite =
                        GetPullRequestDetailQuery.CheckSuite(
                            createdAt = suiteCreatedAt,
                            updatedAt = suiteUpdatedAt,
                            app = GetPullRequestDetailQuery.App(name = appName),
                            workflowRun =
                                workflowId?.let { id ->
                                    GetPullRequestDetailQuery.WorkflowRun(
                                        workflow =
                                            GetPullRequestDetailQuery.Workflow(
                                                id = id,
                                                name = id,
                                            ),
                                    )
                                },
                        ),
                ),
            onStatusContext = null,
        )

    @Test
    fun `toPrChecksRollup returns null when no check nodes exist`() {
        val emptyRollup =
            GetPullRequestDetailQuery.StatusCheckRollup(
                state = StatusState.SUCCESS,
                contexts =
                    GetPullRequestDetailQuery.Contexts(
                        totalCount = 0,
                        nodes = emptyList(),
                    ),
            )

        assertNull(emptyRollup.toPrChecksRollup())
    }

    @Test
    fun `submitReview approves PR with optional body and refreshes review decision`() =
        runTest(testDispatcher) {
            val fake =
                FakeIssuePrDetailDataSource().apply {
                    reviewDecision = PrReviewDecision.REVIEW_REQUIRED
                    requestedReviewers =
                        listOf(
                            PrRequestedReviewer(
                                displayName = "alice",
                                avatarUrl = "",
                                asCodeOwner = true,
                            ),
                        )
                }
            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 20,
                    isPullRequest = true,
                )
            advanceUntilIdle()

            val initial = (viewModel.detailStateFlow.value as UiState.Content<IssuePrDetailUiModel>).data
            assertEquals(PrReviewDecision.REVIEW_REQUIRED, initial.reviewDecision)
            assertEquals(1, initial.requestedReviewers.size)

            viewModel.submitReview(PrReviewEvent.APPROVE, "   ")
            advanceUntilIdle()

            assertEquals(PrReviewEvent.APPROVE, fake.lastReviewEvent)
            val updated = (viewModel.detailStateFlow.value as UiState.Content<IssuePrDetailUiModel>).data
            assertEquals(PrReviewDecision.APPROVED, updated.reviewDecision)
            assertEquals(1, updated.reviews.size)
            assertEquals(PrReviewState.APPROVED, updated.reviews.first().state)
            assertEquals(IssuePrActionState.Idle, viewModel.actionStateFlow.value)
        }

    @Test
    fun `submitReview blocks self-approval or empty body when required`() =
        runTest(testDispatcher) {
            val fake =
                FakeIssuePrDetailDataSource().apply {
                    viewerDidAuthor = true
                }
            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 21,
                    isPullRequest = true,
                )
            advanceUntilIdle()

            viewModel.submitReview(PrReviewEvent.APPROVE, "LGTM")
            advanceUntilIdle()
            assertNull(fake.lastReviewEvent)

            viewModel.submitReview(PrReviewEvent.REQUEST_CHANGES, "Fix bug")
            advanceUntilIdle()
            assertNull(fake.lastReviewEvent)

            viewModel.submitReview(PrReviewEvent.COMMENT, "   ")
            advanceUntilIdle()
            assertNull(fake.lastReviewEvent)

            viewModel.submitReview(PrReviewEvent.COMMENT, "Self review note")
            advanceUntilIdle()
            assertEquals(PrReviewEvent.COMMENT, fake.lastReviewEvent)
            val updated = (viewModel.detailStateFlow.value as UiState.Content<IssuePrDetailUiModel>).data
            assertEquals("Self review note", updated.reviews.first().body)
        }

    @Test
    fun `submitReview failure surfaces error and preserves loaded content`() =
        runTest(testDispatcher) {
            val fake =
                FakeIssuePrDetailDataSource().apply {
                    reviewError = GitHubApiException("Review submission failed")
                }
            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 22,
                    isPullRequest = true,
                )
            advanceUntilIdle()

            viewModel.submitReview(PrReviewEvent.REQUEST_CHANGES, "Needs work")
            advanceUntilIdle()

            assertTrue(viewModel.detailStateFlow.value is UiState.Content<*>)
            assertEquals(
                IssuePrActionState.Error("Review submission failed"),
                viewModel.actionStateFlow.value,
            )
        }

    @Test
    fun `mutationCountFlow increments only on successful comment, state toggle, review, and merge`() =
        runTest(testDispatcher) {
            val fake = FakeIssuePrDetailDataSource()
            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "octocat",
                    repo = "hello-world",
                    number = 20,
                    isPullRequest = true,
                )
            advanceUntilIdle()
            assertEquals(0, viewModel.mutationCountFlow.value)

            viewModel.addComment("   ")
            advanceUntilIdle()
            assertEquals(0, viewModel.mutationCountFlow.value)

            fake.commentError = UnknownHostException("offline")
            viewModel.addComment("Fails")
            advanceUntilIdle()
            assertEquals(0, viewModel.mutationCountFlow.value)

            fake.commentError = null
            viewModel.clearActionError()
            viewModel.addComment("LGTM")
            advanceUntilIdle()
            assertEquals(1, viewModel.mutationCountFlow.value)

            viewModel.submitReview(PrReviewEvent.APPROVE, "Ship it")
            advanceUntilIdle()
            assertEquals(2, viewModel.mutationCountFlow.value)

            viewModel.toggleState()
            advanceUntilIdle()
            assertEquals(3, viewModel.mutationCountFlow.value)

            viewModel.toggleState()
            advanceUntilIdle()
            assertEquals(4, viewModel.mutationCountFlow.value)

            viewModel.mergePullRequest(PrMergeMethod.SQUASH)
            advanceUntilIdle()
            assertEquals(5, viewModel.mutationCountFlow.value)
        }

    @Test
    fun `toConversationComments merges general comments, non-pending reviews, and review thread comments chronologically`() {
        val pr =
            samplePullRequest(
                comments =
                    listOf(
                        GetPullRequestDetailQuery.Node1(
                            id = "c1",
                            body = "Initial comment",
                            createdAt = "2026-12-13T01:00:00Z",
                            author =
                                GetPullRequestDetailQuery.Author1(
                                    login = "alice",
                                    avatarUrl = "https://avatars.example/alice",
                                ),
                        ),
                    ),
                reviews =
                    listOf(
                        GetPullRequestDetailQuery.Node5(
                            id = "r-pending",
                            state = PullRequestReviewState.PENDING,
                            body = "Unpublished draft",
                            submittedAt = null,
                            createdAt = "2026-12-13T01:30:00Z",
                            author =
                                GetPullRequestDetailQuery.Author2(
                                    login = "bob",
                                    avatarUrl = "",
                                ),
                        ),
                        GetPullRequestDetailQuery.Node5(
                            id = "r-blank-approve",
                            state = PullRequestReviewState.APPROVED,
                            body = "   ",
                            submittedAt = "2026-12-13T01:45:00Z",
                            createdAt = "2026-12-13T01:45:00Z",
                            author =
                                GetPullRequestDetailQuery.Author2(
                                    login = "carol",
                                    avatarUrl = "",
                                ),
                        ),
                        GetPullRequestDetailQuery.Node5(
                            id = "r-commented",
                            state = PullRequestReviewState.COMMENTED,
                            body = "good lets merge this",
                            submittedAt = "2026-12-13T03:54:07Z",
                            createdAt = "2026-12-13T03:54:07Z",
                            author =
                                GetPullRequestDetailQuery.Author2(
                                    login = "jk2pr",
                                    avatarUrl = "https://avatars.example/jk2pr",
                                ),
                        ),
                    ),
                reviewThreads =
                    listOf(
                        GetPullRequestDetailQuery.Node6(
                            id = "thread-1",
                            path = "app/Foo.kt",
                            line = 42,
                            originalLine = 40,
                            isOutdated = false,
                            comments =
                                GetPullRequestDetailQuery.Comments1(
                                    nodes =
                                        listOf(
                                            GetPullRequestDetailQuery.Node7(
                                                id = "rc1",
                                                body = "Rename this helper",
                                                createdAt = "2026-12-13T02:00:00Z",
                                                author =
                                                    GetPullRequestDetailQuery.Author3(
                                                        login = "bob",
                                                        avatarUrl = "",
                                                    ),
                                            ),
                                        ),
                                ),
                        ),
                        GetPullRequestDetailQuery.Node6(
                            id = "thread-2",
                            path = "app/Bar.kt",
                            line = null,
                            originalLine = 18,
                            isOutdated = true,
                            comments =
                                GetPullRequestDetailQuery.Comments1(
                                    nodes =
                                        listOf(
                                            GetPullRequestDetailQuery.Node7(
                                                id = "rc2",
                                                body = "Fixed in latest commit",
                                                createdAt = "2026-12-13T04:00:00Z",
                                                author =
                                                    GetPullRequestDetailQuery.Author3(
                                                        login = "alice",
                                                        avatarUrl = "",
                                                    ),
                                            ),
                                        ),
                                ),
                        ),
                    ),
            )

        val mapped = pr.toConversationComments()
        assertEquals(4, mapped.size)
        assertEquals(listOf("c1", "thread-rc1", "review-r-commented", "thread-rc2"), mapped.map { it.id })
        assertNull(mapped[0].badge)
        assertNull(mapped[0].contextLabel)

        assertEquals("Review comment", mapped[1].badge)
        assertEquals("app/Foo.kt:42", mapped[1].contextLabel)

        assertEquals("Review · Commented", mapped[2].badge)
        assertEquals("good lets merge this", mapped[2].body)
        assertEquals("jk2pr", mapped[2].authorLogin)
        assertNull(mapped[2].contextLabel)

        assertEquals("Outdated review comment", mapped[3].badge)
        assertEquals("app/Bar.kt:18", mapped[3].contextLabel)
    }

    @Test
    fun `toLatestReviews includes COMMENTED reviews, skips PENDING, and keeps latest per author`() {
        val pr =
            samplePullRequest(
                reviews =
                    listOf(
                        GetPullRequestDetailQuery.Node5(
                            id = "r1",
                            state = PullRequestReviewState.COMMENTED,
                            body = "good lets merge this",
                            submittedAt = "2026-12-13T01:00:00Z",
                            createdAt = "2026-12-13T01:00:00Z",
                            author =
                                GetPullRequestDetailQuery.Author2(
                                    login = "jk2pr",
                                    avatarUrl = "",
                                ),
                        ),
                        GetPullRequestDetailQuery.Node5(
                            id = "r2",
                            state = PullRequestReviewState.APPROVED,
                            body = "LGTM",
                            submittedAt = "2026-12-13T02:00:00Z",
                            createdAt = "2026-12-13T02:00:00Z",
                            author =
                                GetPullRequestDetailQuery.Author2(
                                    login = "jk2pr",
                                    avatarUrl = "",
                                ),
                        ),
                        GetPullRequestDetailQuery.Node5(
                            id = "r3",
                            state = PullRequestReviewState.COMMENTED,
                            body = "One question",
                            submittedAt = "2026-12-13T01:30:00Z",
                            createdAt = "2026-12-13T01:30:00Z",
                            author =
                                GetPullRequestDetailQuery.Author2(
                                    login = "bob",
                                    avatarUrl = "",
                                ),
                        ),
                        GetPullRequestDetailQuery.Node5(
                            id = "r4",
                            state = PullRequestReviewState.PENDING,
                            body = "Draft",
                            submittedAt = null,
                            createdAt = "2026-12-13T03:00:00Z",
                            author =
                                GetPullRequestDetailQuery.Author2(
                                    login = "carol",
                                    avatarUrl = "",
                                ),
                        ),
                    ),
            )

        val latest = pr.toLatestReviews()
        assertEquals(2, latest.size)
        assertEquals("r3", latest[0].id)
        assertEquals(PrReviewState.COMMENTED, latest[0].state)
        assertEquals("r2", latest[1].id)
        assertEquals(PrReviewState.APPROVED, latest[1].state)
    }

    @Test
    fun `toPrCommitsPage maps commit metadata, verified signature, check status, and pagination`() {
        val commits =
            GetPullRequestCommitsQuery.Commits(
                totalCount = 3,
                pageInfo =
                    GetPullRequestCommitsQuery.PageInfo(
                        hasNextPage = true,
                        endCursor = "cursor-1",
                    ),
                nodes =
                    listOf(
                        GetPullRequestCommitsQuery.Node(
                            commit =
                                GetPullRequestCommitsQuery.Commit(
                                    oid = "acb9b85ec5e0d8558e30e457cd45e9c13a01a844",
                                    abbreviatedOid = "acb9b85",
                                    messageHeadline = "feat: Add create pull request flow",
                                    messageBody = "- Item 1\n- Item 2",
                                    authoredDate = "2026-12-17T10:00:00Z",
                                    committedDate = "2026-12-17T10:05:00Z",
                                    additions = 120,
                                    deletions = 15,
                                    changedFilesIfAvailable = 4,
                                    author =
                                        GetPullRequestCommitsQuery.Author(
                                            name = "Jitendra",
                                            avatarUrl = "https://avatars.example/git",
                                            user =
                                                GetPullRequestCommitsQuery.User(
                                                    login = "jk2pr",
                                                    avatarUrl = "https://avatars.example/jk2pr",
                                                ),
                                        ),
                                    signature = GetPullRequestCommitsQuery.Signature(isValid = true),
                                    statusCheckRollup =
                                        GetPullRequestCommitsQuery.StatusCheckRollup(
                                            state = StatusState.SUCCESS,
                                        ),
                                ),
                        ),
                        GetPullRequestCommitsQuery.Node(
                            commit =
                                GetPullRequestCommitsQuery.Commit(
                                    oid = "1234567890abcdef",
                                    abbreviatedOid = "",
                                    messageHeadline = "fix: Handle unsigned commit",
                                    messageBody = "",
                                    authoredDate = "2026-12-17T11:00:00Z",
                                    committedDate = "2026-12-17T11:00:00Z",
                                    additions = 5,
                                    deletions = 2,
                                    changedFilesIfAvailable = null,
                                    author = null,
                                    signature = null,
                                    statusCheckRollup =
                                        GetPullRequestCommitsQuery.StatusCheckRollup(
                                            state = StatusState.FAILURE,
                                        ),
                                ),
                        ),
                    ),
            )

        val page = commits.toPrCommitsPage()

        assertEquals(3, page.totalCount)
        assertTrue(page.hasNextPage)
        assertEquals("cursor-1", page.endCursor)
        assertEquals(2, page.commits.size)

        val first = page.commits[0]
        assertEquals("acb9b85", first.shortSha)
        assertEquals("jk2pr", first.authorLogin)
        assertEquals("Jitendra", first.authorDisplayName)
        assertEquals("https://avatars.example/jk2pr", first.authorAvatarUrl)
        assertEquals(120, first.additions)
        assertEquals(15, first.deletions)
        assertEquals(4, first.changedFiles)
        assertTrue(first.isVerified)
        assertEquals(PrCheckStatus.PASSED, first.checkStatus)

        val second = page.commits[1]
        assertEquals("1234567", second.shortSha)
        assertEquals("", second.authorLogin)
        assertEquals("unknown", second.authorDisplayName)
        assertEquals(false, second.isVerified)
        assertEquals(PrCheckStatus.FAILED, second.checkStatus)
        assertNull(second.changedFiles)
    }

    @Test
    fun `groupPrCommitsByDate groups commits by dateHeader preserving order`() {
        val commits =
            listOf(
                samplePrCommit(oid = "c1", dateHeader = "Yesterday"),
                samplePrCommit(oid = "c2", dateHeader = "Yesterday"),
                samplePrCommit(oid = "c3", dateHeader = "Today"),
            )

        val groups = groupPrCommitsByDate(commits)

        assertEquals(2, groups.size)
        assertEquals("Yesterday", groups[0].dateHeader)
        assertEquals(listOf("c1", "c2"), groups[0].commits.map { it.oid })
        assertEquals("Today", groups[1].dateHeader)
        assertEquals(listOf("c3"), groups[1].commits.map { it.oid })
    }

    @Test
    fun `ensureCommitsLoaded and loadMoreCommits paginate and deduplicate PR commits`() =
        runTest(testDispatcher) {
            val fake =
                FakeIssuePrDetailDataSource().apply {
                    commitPages[null] =
                        PrCommitsPage(
                            totalCount = 3,
                            commits =
                                listOf(
                                    samplePrCommit(oid = "sha-1", dateHeader = "Yesterday"),
                                    samplePrCommit(oid = "sha-2", dateHeader = "Yesterday"),
                                ),
                            hasNextPage = true,
                            endCursor = "cursor-1",
                        )
                    commitPages["cursor-1"] =
                        PrCommitsPage(
                            totalCount = 3,
                            commits =
                                listOf(
                                    samplePrCommit(oid = "sha-2", dateHeader = "Yesterday"),
                                    samplePrCommit(oid = "sha-3", dateHeader = "Today"),
                                ),
                            hasNextPage = false,
                            endCursor = null,
                        )
                }

            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    number = 45,
                    isPullRequest = true,
                )
            advanceUntilIdle()
            assertEquals(0, fake.commitFetchCount)

            viewModel.ensureCommitsLoaded()
            advanceUntilIdle()
            assertEquals(1, fake.commitFetchCount)

            val firstPage = (viewModel.commitsStateFlow.value as UiState.Content<PrCommitsUiModel>).data
            assertEquals(listOf("sha-1", "sha-2"), firstPage.commits.map { it.oid })
            assertTrue(firstPage.hasNextPage)

            viewModel.ensureCommitsLoaded()
            advanceUntilIdle()
            assertEquals(1, fake.commitFetchCount)

            viewModel.loadMoreCommits()
            advanceUntilIdle()

            val secondPage = (viewModel.commitsStateFlow.value as UiState.Content<PrCommitsUiModel>).data
            assertEquals(listOf("sha-1", "sha-2", "sha-3"), secondPage.commits.map { it.oid })
            assertEquals(false, secondPage.hasNextPage)
            assertEquals(3, secondPage.totalCount)
        }

    @Test
    fun `ensureCommitsLoaded works when issue route resolves to pull request detail`() =
        runTest(testDispatcher) {
            val fake =
                FakeIssuePrDetailDataSource().apply {
                    overrideIsPullRequest = true
                    commitPages[null] =
                        PrCommitsPage(
                            totalCount = 1,
                            commits = listOf(samplePrCommit(oid = "sha-46", dateHeader = "Today")),
                            hasNextPage = false,
                            endCursor = null,
                        )
                }

            val viewModel =
                IssuePrDetailViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                    number = 46,
                    isPullRequest = false,
                )
            advanceUntilIdle()

            val detail = (viewModel.detailStateFlow.value as UiState.Content<IssuePrDetailUiModel>).data
            assertTrue(detail.isPullRequest)

            viewModel.ensureCommitsLoaded()
            advanceUntilIdle()

            assertEquals(1, fake.commitFetchCount)
            val commits = (viewModel.commitsStateFlow.value as UiState.Content<PrCommitsUiModel>).data
            assertEquals(listOf("sha-46"), commits.commits.map { it.oid })
        }

    @Test
    fun `issue toLinkedItems handles cross-references, manual connect and disconnect, closed events, and branches`() {
        val issue =
            GetIssueDetailQuery.Issue(
                id = "issue-12",
                number = 12,
                title = "Add Issue-PR linking",
                body = "",
                state = IssueState.CLOSED,
                createdAt = "2026-12-17T00:00:00Z",
                viewerCanClose = false,
                viewerCanReopen = true,
                author = null,
                labels = null,
                comments = GetIssueDetailQuery.Comments(nodes = emptyList()),
                linkedBranches =
                    GetIssueDetailQuery.LinkedBranches(
                        nodes =
                            listOf(
                                GetIssueDetailQuery.Node2(
                                    id = "lb-1",
                                    ref = GetIssueDetailQuery.Ref(name = "feat/issue-pr-linking"),
                                ),
                                GetIssueDetailQuery.Node2(
                                    id = "lb-2",
                                    ref = null,
                                ),
                            ),
                    ),
                timelineItems =
                    GetIssueDetailQuery.TimelineItems(
                        nodes =
                            listOf(
                                // PR #40 manually connected then disconnected -> should be excluded
                                GetIssueDetailQuery.Node3(
                                    __typename = "ConnectedEvent",
                                    onCrossReferencedEvent = null,
                                    onConnectedEvent =
                                        GetIssueDetailQuery.OnConnectedEvent(
                                            isCrossRepository = false,
                                            source =
                                                GetIssueDetailQuery.Source1(
                                                    __typename = "PullRequest",
                                                    onPullRequest =
                                                        GetIssueDetailQuery.OnPullRequest1(
                                                            number = 40,
                                                            title = "Disconnected PR",
                                                            prState = PullRequestState.OPEN,
                                                            isDraft = false,
                                                            repository =
                                                                GetIssueDetailQuery.Repository3(
                                                                    name = "GoGit-Android",
                                                                    owner = GetIssueDetailQuery.Owner2("jk2pr"),
                                                                ),
                                                        ),
                                                ),
                                        ),
                                    onDisconnectedEvent = null,
                                    onClosedEvent = null,
                                ),
                                GetIssueDetailQuery.Node3(
                                    __typename = "DisconnectedEvent",
                                    onCrossReferencedEvent = null,
                                    onConnectedEvent = null,
                                    onDisconnectedEvent =
                                        GetIssueDetailQuery.OnDisconnectedEvent(
                                            isCrossRepository = false,
                                            source =
                                                GetIssueDetailQuery.Source2(
                                                    __typename = "PullRequest",
                                                    onPullRequest =
                                                        GetIssueDetailQuery.OnPullRequest2(
                                                            number = 40,
                                                            repository =
                                                                GetIssueDetailQuery.Repository4(
                                                                    name = "GoGit-Android",
                                                                    owner = GetIssueDetailQuery.Owner3("jk2pr"),
                                                                ),
                                                        ),
                                                ),
                                        ),
                                    onClosedEvent = null,
                                ),
                                // PR #46 cross-referenced with willCloseTarget=true and closed the issue via ClosedEvent
                                GetIssueDetailQuery.Node3(
                                    __typename = "CrossReferencedEvent",
                                    onCrossReferencedEvent =
                                        GetIssueDetailQuery.OnCrossReferencedEvent(
                                            willCloseTarget = true,
                                            isCrossRepository = false,
                                            source =
                                                GetIssueDetailQuery.Source(
                                                    __typename = "PullRequest",
                                                    onPullRequest =
                                                        GetIssueDetailQuery.OnPullRequest(
                                                            number = 46,
                                                            title = "PR Commits tab",
                                                            prState = PullRequestState.MERGED,
                                                            isDraft = false,
                                                            repository =
                                                                GetIssueDetailQuery.Repository1(
                                                                    name = "GoGit-Android",
                                                                    owner = GetIssueDetailQuery.Owner("jk2pr"),
                                                                ),
                                                        ),
                                                    onIssue = null,
                                                ),
                                        ),
                                    onConnectedEvent = null,
                                    onDisconnectedEvent = null,
                                    onClosedEvent = null,
                                ),
                                GetIssueDetailQuery.Node3(
                                    __typename = "ClosedEvent",
                                    onCrossReferencedEvent = null,
                                    onConnectedEvent = null,
                                    onDisconnectedEvent = null,
                                    onClosedEvent =
                                        GetIssueDetailQuery.OnClosedEvent(
                                            closer =
                                                GetIssueDetailQuery.Closer(
                                                    __typename = "PullRequest",
                                                    onPullRequest =
                                                        GetIssueDetailQuery.OnPullRequest3(
                                                            number = 46,
                                                            title = "PR Commits tab",
                                                            prState = PullRequestState.MERGED,
                                                            isDraft = false,
                                                            repository =
                                                                GetIssueDetailQuery.Repository5(
                                                                    name = "GoGit-Android",
                                                                    owner = GetIssueDetailQuery.Owner4("jk2pr"),
                                                                ),
                                                        ),
                                                ),
                                        ),
                                ),
                                // PR #47 manually connected (active)
                                GetIssueDetailQuery.Node3(
                                    __typename = "ConnectedEvent",
                                    onCrossReferencedEvent = null,
                                    onConnectedEvent =
                                        GetIssueDetailQuery.OnConnectedEvent(
                                            isCrossRepository = false,
                                            source =
                                                GetIssueDetailQuery.Source1(
                                                    __typename = "PullRequest",
                                                    onPullRequest =
                                                        GetIssueDetailQuery.OnPullRequest1(
                                                            number = 47,
                                                            title = "Repo branch UX",
                                                            prState = PullRequestState.OPEN,
                                                            isDraft = true,
                                                            repository =
                                                                GetIssueDetailQuery.Repository3(
                                                                    name = "GoGit-Android",
                                                                    owner = GetIssueDetailQuery.Owner2("jk2pr"),
                                                                ),
                                                        ),
                                                ),
                                        ),
                                    onDisconnectedEvent = null,
                                    onClosedEvent = null,
                                ),
                                // Issue #5 mentioned this issue from another repo
                                GetIssueDetailQuery.Node3(
                                    __typename = "CrossReferencedEvent",
                                    onCrossReferencedEvent =
                                        GetIssueDetailQuery.OnCrossReferencedEvent(
                                            willCloseTarget = false,
                                            isCrossRepository = true,
                                            source =
                                                GetIssueDetailQuery.Source(
                                                    __typename = "Issue",
                                                    onPullRequest = null,
                                                    onIssue =
                                                        GetIssueDetailQuery.OnIssue(
                                                            number = 5,
                                                            title = "Tracking issue",
                                                            issueState = IssueState.OPEN,
                                                            repository =
                                                                GetIssueDetailQuery.Repository2(
                                                                    name = "OtherRepo",
                                                                    owner = GetIssueDetailQuery.Owner1("octocat"),
                                                                ),
                                                        ),
                                                ),
                                        ),
                                    onConnectedEvent = null,
                                    onDisconnectedEvent = null,
                                    onClosedEvent = null,
                                ),
                            ),
                    ),
            )

        val linkedBranches = issue.toLinkedBranches()
        assertEquals(listOf("feat/issue-pr-linking"), linkedBranches.map { it.name })

        val linkedItems = issue.toLinkedItems(currentOwner = "jk2pr", currentRepo = "GoGit-Android")
        assertEquals(3, linkedItems.size)

        // PRs closing/connected first, sorted by priority then number
        assertEquals(46, linkedItems[0].number)
        assertEquals(LinkedItemRelationship.CLOSED_BY, linkedItems[0].relationship)
        assertEquals(IssuePrState.MERGED, linkedItems[0].state)
        assertTrue(linkedItems[0].isPullRequest)

        assertEquals(47, linkedItems[1].number)
        assertEquals(LinkedItemRelationship.CONNECTED, linkedItems[1].relationship)
        assertTrue(linkedItems[1].isDraft)

        assertEquals(5, linkedItems[2].number)
        assertEquals(LinkedItemRelationship.MENTIONED, linkedItems[2].relationship)
        assertTrue(linkedItems[2].isCrossRepository)
        assertEquals(false, linkedItems[2].isPullRequest)
    }

    @Test
    fun `pull request toLinkedItems combines closingIssuesReferences and cross-references without duplicates`() {
        val pr =
            samplePullRequest(
                state = PullRequestState.OPEN,
                closingIssues =
                    listOf(
                        GetPullRequestDetailQuery.Node8(
                            number = 12,
                            title = "Fix crash on empty commits",
                            state = IssueState.OPEN,
                            repository =
                                GetPullRequestDetailQuery.Repository1(
                                    name = "GoGit-Android",
                                    owner = GetPullRequestDetailQuery.Owner("jk2pr"),
                                ),
                        ),
                    ),
                timelineCrossRefs =
                    listOf(
                        // Same issue #12 also cross-referenced -> CLOSES should win over MENTIONED
                        GetPullRequestDetailQuery.Node9(
                            __typename = "CrossReferencedEvent",
                            onCrossReferencedEvent =
                                GetPullRequestDetailQuery.OnCrossReferencedEvent(
                                    isCrossRepository = false,
                                    source =
                                        GetPullRequestDetailQuery.Source(
                                            __typename = "Issue",
                                            onIssue =
                                                GetPullRequestDetailQuery.OnIssue(
                                                    number = 12,
                                                    title = "Fix crash on empty commits",
                                                    issueState = IssueState.OPEN,
                                                    repository =
                                                        GetPullRequestDetailQuery.Repository2(
                                                            name = "GoGit-Android",
                                                            owner = GetPullRequestDetailQuery.Owner1("jk2pr"),
                                                        ),
                                                ),
                                            onPullRequest = null,
                                        ),
                                ),
                        ),
                        // Another PR #50 mentioned this PR
                        GetPullRequestDetailQuery.Node9(
                            __typename = "CrossReferencedEvent",
                            onCrossReferencedEvent =
                                GetPullRequestDetailQuery.OnCrossReferencedEvent(
                                    isCrossRepository = false,
                                    source =
                                        GetPullRequestDetailQuery.Source(
                                            __typename = "PullRequest",
                                            onIssue = null,
                                            onPullRequest =
                                                GetPullRequestDetailQuery.OnPullRequest(
                                                    number = 50,
                                                    title = "Follow-up cleanup",
                                                    prState = PullRequestState.OPEN,
                                                    isDraft = false,
                                                    repository =
                                                        GetPullRequestDetailQuery.Repository3(
                                                            name = "GoGit-Android",
                                                            owner = GetPullRequestDetailQuery.Owner2("jk2pr"),
                                                        ),
                                                ),
                                        ),
                                ),
                        ),
                    ),
            )

        val linked = pr.toLinkedItems(currentOwner = "jk2pr", currentRepo = "GoGit-Android")
        assertEquals(2, linked.size)
        assertEquals(12, linked[0].number)
        assertEquals(LinkedItemRelationship.CLOSES, linked[0].relationship)
        assertEquals(false, linked[0].isPullRequest)

        assertEquals(50, linked[1].number)
        assertEquals(LinkedItemRelationship.MENTIONED, linked[1].relationship)
        assertTrue(linked[1].isPullRequest)
    }

    @Test
    fun `createLinkedBranch adds linked branch, emits createdBranchFlow, and increments mutation count`() =
        runTest(testDispatcher) {
            val fake =
                FakeIssuePrDetailDataSource().apply {
                    viewerCanCreateBranch = true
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

            viewModel.createLinkedBranch("42-fix-login-crash")
            advanceUntilIdle()

            val detail = (viewModel.detailStateFlow.value as UiState.Content<IssuePrDetailUiModel>).data
            assertEquals(listOf("42-fix-login-crash"), detail.linkedBranches.map { it.name })
            assertEquals("42-fix-login-crash", viewModel.createdBranchFlow.value?.name)
            assertEquals(1, viewModel.mutationCountFlow.value)
            assertEquals(IssuePrActionState.Idle, viewModel.actionStateFlow.value)

            viewModel.consumeCreatedBranch()
            assertNull(viewModel.createdBranchFlow.value)
        }

    @Test
    fun `createLinkedBranch rejects invalid names and surfaces API errors`() =
        runTest(testDispatcher) {
            val fake =
                FakeIssuePrDetailDataSource().apply {
                    viewerCanCreateBranch = true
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

            viewModel.createLinkedBranch("   ")
            assertEquals(
                IssuePrActionState.Error("Branch name cannot be empty."),
                viewModel.actionStateFlow.value,
            )
            viewModel.clearActionError()

            viewModel.createLinkedBranch("42 fix crash")
            assertEquals(
                IssuePrActionState.Error("Branch name cannot contain spaces."),
                viewModel.actionStateFlow.value,
            )
            viewModel.clearActionError()

            fake.createBranchError = GitHubApiException("Branch already exists")
            viewModel.createLinkedBranch("42-fix-crash")
            advanceUntilIdle()

            assertEquals(
                IssuePrActionState.Error("Branch already exists"),
                viewModel.actionStateFlow.value,
            )
            assertNull(viewModel.createdBranchFlow.value)
        }

    @Test
    fun `suggestLinkedBranchName builds GitHub style branch slug`() {
        assertEquals(
            "42-fix-crash-on-login-screen",
            suggestLinkedBranchName(42, "Fix crash on Login screen!!"),
        )
        assertEquals(
            "issue-99",
            suggestLinkedBranchName(99, "🚀🔥"),
        )
    }

    private fun samplePrCommit(
        oid: String,
        dateHeader: String,
    ): PrCommitItem =
        PrCommitItem(
            oid = oid,
            shortSha = oid.take(7),
            headline = "Commit $oid",
            body = "",
            authorLogin = "jk2pr",
            authorDisplayName = "Jitendra",
            authorAvatarUrl = "",
            dateHeader = dateHeader,
            committedAt = "1 hour ago",
            committedAtMillis = 0L,
            additions = 10,
            deletions = 2,
            changedFiles = 1,
            isVerified = false,
            checkStatus = null,
        )

    private fun samplePullRequest(
        state: PullRequestState = PullRequestState.OPEN,
        comments: List<GetPullRequestDetailQuery.Node1> = emptyList(),
        reviews: List<GetPullRequestDetailQuery.Node5> = emptyList(),
        reviewThreads: List<GetPullRequestDetailQuery.Node6> = emptyList(),
        closingIssues: List<GetPullRequestDetailQuery.Node8> = emptyList(),
        timelineCrossRefs: List<GetPullRequestDetailQuery.Node9> = emptyList(),
    ): GetPullRequestDetailQuery.PullRequest =
        GetPullRequestDetailQuery.PullRequest(
            id = "pr-39",
            number = 39,
            title = "Sample PR",
            body = "",
            state = state,
            createdAt = "2026-12-13T00:00:00Z",
            isDraft = false,
            mergeable = MergeableState.MERGEABLE,
            merged = false,
            mergedAt = null,
            mergedBy = null,
            baseRefName = "master",
            headRefName = "feature",
            additions = 10,
            deletions = 2,
            changedFiles = 1,
            viewerCanClose = true,
            viewerCanReopen = false,
            viewerDidAuthor = false,
            reviewDecision = null,
            author = null,
            labels = null,
            comments = GetPullRequestDetailQuery.Comments(nodes = comments),
            commits = GetPullRequestDetailQuery.Commits(totalCount = 0, nodes = emptyList()),
            reviewRequests = null,
            reviews = GetPullRequestDetailQuery.Reviews(nodes = reviews),
            reviewThreads = GetPullRequestDetailQuery.ReviewThreads(nodes = reviewThreads),
            closingIssuesReferences = GetPullRequestDetailQuery.ClosingIssuesReferences(nodes = closingIssues),
            timelineItems = GetPullRequestDetailQuery.TimelineItems(nodes = timelineCrossRefs),
        )

    private class FakeIssuePrDetailDataSource : IssuePrDetailDataSource {
        var fetchError: Throwable? = null
        var commentError: Throwable? = null
        var mergeError: Throwable? = null
        var reviewError: Throwable? = null
        var createBranchError: Throwable? = null
        var commitFetchCount: Int = 0
        val commitPages = mutableMapOf<String?, PrCommitsPage>()
        var overrideIsPullRequest: Boolean? = null
        var isDraft: Boolean = false
        var mergeable: PrMergeableState = PrMergeableState.MERGEABLE
        var allowedMergeMethods: List<PrMergeMethod> =
            listOf(PrMergeMethod.MERGE, PrMergeMethod.SQUASH, PrMergeMethod.REBASE)
        var checks: PrChecksRollup? = null
        var viewerDidAuthor: Boolean = false
        var reviewDecision: PrReviewDecision? = null
        var requestedReviewers: List<PrRequestedReviewer> = emptyList()
        val reviews = mutableListOf<PrReviewItem>()
        var lastMergeMethod: PrMergeMethod? = null
        var lastReviewEvent: PrReviewEvent? = null
        val addedComments = mutableListOf<String>()
        var viewerCanCreateBranch: Boolean = false
        val createdBranchNames = mutableListOf<String>()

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
                isPullRequest = overrideIsPullRequest ?: isPullRequest,
                createdAt = "just now",
                authorLogin = owner,
                authorAvatarUrl = "",
                labels = emptyList(),
                comments = emptyList(),
                viewerCanClose = true,
                viewerCanReopen = false,
                isDraft = isDraft,
                mergeable = mergeable,
                viewerCanMerge = true,
                allowedMergeMethods = allowedMergeMethods,
                checks = checks,
                viewerDidAuthor = viewerDidAuthor,
                reviewDecision = reviewDecision,
                requestedReviewers = requestedReviewers,
                reviews = reviews.toList(),
                repositoryId = "repo-id-1",
                defaultBranchName = "master",
                defaultBranchHeadOid = "abcdef1234567890",
                viewerCanCreateBranch = viewerCanCreateBranch,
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

        override suspend fun mergePullRequest(
            pullRequestId: String,
            method: PrMergeMethod,
        ): IssuePrMergeResult {
            mergeError?.let { throw it }
            lastMergeMethod = method
            return IssuePrMergeResult(
                state = IssuePrState.MERGED,
                mergedByLogin = "octocat",
                mergedAt = "just now",
                viewerCanClose = false,
                viewerCanReopen = false,
            )
        }

        override suspend fun submitReview(
            pullRequestId: String,
            event: PrReviewEvent,
            body: String,
        ): PrReviewItem {
            reviewError?.let { throw it }
            lastReviewEvent = event
            val reviewState =
                when (event) {
                    PrReviewEvent.APPROVE -> PrReviewState.APPROVED
                    PrReviewEvent.REQUEST_CHANGES -> PrReviewState.CHANGES_REQUESTED
                    PrReviewEvent.COMMENT -> PrReviewState.COMMENTED
                }
            if (event == PrReviewEvent.APPROVE) {
                reviewDecision = PrReviewDecision.APPROVED
            } else if (event == PrReviewEvent.REQUEST_CHANGES) {
                reviewDecision = PrReviewDecision.CHANGES_REQUESTED
            }
            val item =
                PrReviewItem(
                    id = "review-${reviews.size + 1}",
                    authorLogin = "alice",
                    authorAvatarUrl = "",
                    state = reviewState,
                    body = body,
                    submittedAt = "just now",
                )
            reviews.removeAll { it.authorLogin == item.authorLogin }
            reviews.add(item)
            return item
        }

        override suspend fun createLinkedBranch(
            issueId: String,
            repositoryId: String,
            oid: String,
            branchName: String,
        ): LinkedBranchItem {
            createBranchError?.let { throw it }
            createdBranchNames.add(branchName)
            return LinkedBranchItem(
                id = "branch-${createdBranchNames.size}",
                name = branchName,
            )
        }

        override suspend fun fetchPullRequestCommits(
            owner: String,
            repo: String,
            number: Int,
            after: String?,
            first: Int,
        ): PrCommitsPage {
            commitFetchCount += 1
            return commitPages[after]
                ?: PrCommitsPage(
                    totalCount = 0,
                    commits = emptyList(),
                    hasNextPage = false,
                    endCursor = null,
                )
        }
    }
}
