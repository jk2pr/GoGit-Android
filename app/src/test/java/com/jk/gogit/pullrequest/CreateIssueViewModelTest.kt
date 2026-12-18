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
class CreateIssueViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    private val testDispatchers =
        object : DispatcherProvider {
            override val main: CoroutineDispatcher = testDispatcher
            override val io: CoroutineDispatcher = testDispatcher
            override val default: CoroutineDispatcher = testDispatcher
        }

    private val viewerUser = CreatePrUserOption(id = "user-viewer", login = "jk2pr", name = "Jitendra")
    private val otherUser = CreatePrUserOption(id = "user-other", login = "octocat", name = "Octocat")
    private val bugLabel = CreatePrLabelOption(id = "label-bug", name = "bug", colorHex = "d73a4a")
    private val featureLabel = CreatePrLabelOption(id = "label-feat", name = "enhancement", colorHex = "a2eeef")
    private val milestoneV1 = CreatePrMilestoneOption(id = "ms-1", number = 1, title = "v1.0")

    private val bugTemplate =
        IssueTemplateOption(
            filename = "bug_report.md",
            name = "Bug report",
            about = "Report a bug",
            title = "[Bug]: ",
            body = "### Steps to reproduce\n1. ",
            suggestedLabelIds = listOf("label-bug"),
            suggestedAssigneeIds = listOf("user-other"),
        )

    private val featureTemplate =
        IssueTemplateOption(
            filename = "feature_request.md",
            name = "Feature request",
            about = "Suggest an idea",
            title = "[Feature]: ",
            body = "### Problem statement\n",
            suggestedLabelIds = listOf("label-feat"),
            suggestedAssigneeIds = emptyList(),
        )

    private val baseContext =
        CreateIssueContextUiModel(
            repositoryId = "repo-1",
            owner = "jk2pr",
            name = "GoGit-Android",
            nameWithOwner = "jk2pr/GoGit-Android",
            defaultBranch = "master",
            hasIssuesEnabled = true,
            canManageMetadata = true,
            viewer = viewerUser,
            issueTemplates = listOf(bugTemplate, featureTemplate),
            assignableUsers = listOf(viewerUser, otherUser),
            labels = listOf(bugLabel, featureLabel),
            milestones = listOf(milestoneV1),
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
    fun `initial load populates context and blank form`() =
        runTest(testDispatcher) {
            val fake = FakeCreateIssueDataSource(contextResults = ArrayDeque(listOf(Result.success(baseContext))))

            val viewModel =
                CreateIssueViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                )
            advanceUntilIdle()

            assertTrue(viewModel.contextStateFlow.value is UiState.Content<*>)
            assertEquals(CreateIssueFormState(), viewModel.formStateFlow.value)
        }

    @Test
    fun `context load failure emits Error and loadContext retries cleanly`() =
        runTest(testDispatcher) {
            val fake =
                FakeCreateIssueDataSource(
                    contextResults =
                        ArrayDeque(
                            listOf(
                                Result.failure(UnknownHostException("offline")),
                                Result.success(baseContext),
                            ),
                        ),
                )

            val viewModel =
                CreateIssueViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                )
            advanceUntilIdle()

            val errorState = viewModel.contextStateFlow.value
            assertTrue(errorState is UiState.Error)
            assertEquals("No Internet Connection", (errorState as UiState.Error).message)

            viewModel.loadContext()
            advanceUntilIdle()

            assertTrue(viewModel.contextStateFlow.value is UiState.Content<*>)
        }

    @Test
    fun `selecting template prefills fields and respects user edits when switching`() =
        runTest(testDispatcher) {
            val fake = FakeCreateIssueDataSource(contextResults = ArrayDeque(listOf(Result.success(baseContext))))
            val viewModel =
                CreateIssueViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                )
            advanceUntilIdle()

            viewModel.selectTemplate("bug_report.md")
            var form = viewModel.formStateFlow.value!!
            assertEquals("bug_report.md", form.selectedTemplateFilename)
            assertEquals("[Bug]: ", form.title)
            assertEquals("### Steps to reproduce\n1. ", form.body)
            assertEquals(setOf("label-bug"), form.selectedLabelIds)
            assertEquals(setOf("user-other"), form.selectedAssigneeIds)

            // Switch to another template before user edits: fields swap to the new template
            viewModel.selectTemplate("feature_request.md")
            form = viewModel.formStateFlow.value!!
            assertEquals("feature_request.md", form.selectedTemplateFilename)
            assertEquals("[Feature]: ", form.title)
            assertEquals("### Problem statement\n", form.body)
            assertEquals(setOf("label-feat"), form.selectedLabelIds)
            assertEquals(emptySet<String>(), form.selectedAssigneeIds)

            // Edit title manually, then switch back to blank issue: custom title is preserved
            viewModel.updateTitle("Custom issue title")
            viewModel.selectTemplate(null)
            form = viewModel.formStateFlow.value!!
            assertNull(form.selectedTemplateFilename)
            assertEquals("Custom issue title", form.title)
            assertEquals("", form.body)
        }

    @Test
    fun `submitIssue with collaborator access sends metadata and emits createdIssueFlow`() =
        runTest(testDispatcher) {
            val created = CreatedIssueResult(id = "issue-99", number = 99, title = "Support creating issues")
            val fake =
                FakeCreateIssueDataSource(
                    contextResults = ArrayDeque(listOf(Result.success(baseContext))),
                    createResult = Result.success(created),
                )
            val viewModel =
                CreateIssueViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                )
            advanceUntilIdle()

            viewModel.selectTemplate("bug_report.md")
            viewModel.updateTitle("  Support creating issues  ")
            viewModel.updateBody("Detailed description")
            viewModel.assignYourself()
            viewModel.toggleLabel("label-feat")
            viewModel.selectMilestone("ms-1")

            viewModel.submitIssue()
            advanceUntilIdle()

            val call = fake.lastCreateCall!!
            assertEquals("repo-1", call.repositoryId)
            assertEquals("Support creating issues", call.title)
            assertEquals("Detailed description", call.body)
            assertEquals(setOf("user-other", "user-viewer"), call.assigneeIds.toSet())
            assertEquals(setOf("label-bug", "label-feat"), call.labelIds.toSet())
            assertEquals("ms-1", call.milestoneId)
            assertNull(call.issueTemplate)
            assertEquals(created, viewModel.createdIssueFlow.value)

            viewModel.consumeCreatedIssue()
            assertNull(viewModel.createdIssueFlow.value)
        }

    @Test
    fun `submitIssue without metadata permission omits metadata IDs and passes issueTemplate`() =
        runTest(testDispatcher) {
            val readOnlyContext = baseContext.copy(canManageMetadata = false)
            val created = CreatedIssueResult(id = "issue-100", number = 100, title = "Public bug report")
            val fake =
                FakeCreateIssueDataSource(
                    contextResults = ArrayDeque(listOf(Result.success(readOnlyContext))),
                    createResult = Result.success(created),
                )
            val viewModel =
                CreateIssueViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                )
            advanceUntilIdle()

            viewModel.selectTemplate("bug_report.md")
            viewModel.updateTitle("Public bug report")
            viewModel.submitIssue()
            advanceUntilIdle()

            val call = fake.lastCreateCall!!
            assertTrue(call.assigneeIds.isEmpty())
            assertTrue(call.labelIds.isEmpty())
            assertNull(call.milestoneId)
            assertEquals("bug_report.md", call.issueTemplate)
        }

    @Test
    fun `submitIssue rejects blank title and disabled issues and handles API errors`() =
        runTest(testDispatcher) {
            val fake =
                FakeCreateIssueDataSource(
                    contextResults = ArrayDeque(listOf(Result.success(baseContext))),
                    createResult = Result.failure(GitHubApiException("Validation failed")),
                )
            val viewModel =
                CreateIssueViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                )
            advanceUntilIdle()

            viewModel.submitIssue()
            assertEquals(
                CreateIssueSubmitState.Error("Issue title cannot be empty."),
                viewModel.submitStateFlow.value,
            )

            viewModel.updateTitle("Valid title")
            assertEquals(CreateIssueSubmitState.Idle, viewModel.submitStateFlow.value)

            viewModel.submitIssue()
            advanceUntilIdle()

            assertEquals(
                CreateIssueSubmitState.Error("Validation failed"),
                viewModel.submitStateFlow.value,
            )

            viewModel.clearSubmitError()
            assertEquals(CreateIssueSubmitState.Idle, viewModel.submitStateFlow.value)
        }

    @Test
    fun `submitIssue refuses submission when issues are disabled`() =
        runTest(testDispatcher) {
            val disabledContext = baseContext.copy(hasIssuesEnabled = false)
            val fake = FakeCreateIssueDataSource(contextResults = ArrayDeque(listOf(Result.success(disabledContext))))
            val viewModel =
                CreateIssueViewModel(
                    dataSource = fake,
                    dispatchers = testDispatchers,
                    owner = "jk2pr",
                    repo = "GoGit-Android",
                )
            advanceUntilIdle()

            viewModel.updateTitle("Blocked issue")
            viewModel.submitIssue()

            assertEquals(
                CreateIssueSubmitState.Error("Issues are disabled for jk2pr/GoGit-Android."),
                viewModel.submitStateFlow.value,
            )
            assertNull(fake.lastCreateCall)
        }

    private data class CreateIssueCall(
        val repositoryId: String,
        val title: String,
        val body: String,
        val assigneeIds: List<String>,
        val labelIds: List<String>,
        val milestoneId: String?,
        val issueTemplate: String?,
    )

    private class FakeCreateIssueDataSource(
        private val contextResults: ArrayDeque<Result<CreateIssueContextUiModel>>,
        private val createResult: Result<CreatedIssueResult> =
            Result.success(CreatedIssueResult(id = "issue-1", number = 1, title = "Issue")),
    ) : CreateIssueDataSource {
        var lastCreateCall: CreateIssueCall? = null

        override suspend fun fetchContext(
            owner: String,
            repo: String,
        ): CreateIssueContextUiModel = contextResults.removeFirst().getOrThrow()

        override suspend fun createIssue(
            repositoryId: String,
            title: String,
            body: String,
            assigneeIds: List<String>,
            labelIds: List<String>,
            milestoneId: String?,
            issueTemplate: String?,
        ): CreatedIssueResult {
            lastCreateCall =
                CreateIssueCall(
                    repositoryId = repositoryId,
                    title = title,
                    body = body,
                    assigneeIds = assigneeIds,
                    labelIds = labelIds,
                    milestoneId = milestoneId,
                    issueTemplate = issueTemplate,
                )
            return createResult.getOrThrow()
        }
    }
}
