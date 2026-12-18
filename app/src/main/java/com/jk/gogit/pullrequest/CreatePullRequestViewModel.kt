package com.jk.gogit.pullrequest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.extensions.printifyMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CreatePullRequestViewModel(
    private val dataSource: CreatePullRequestDataSource,
    private val dispatchers: DispatcherProvider,
    private val owner: String,
    private val repo: String,
    private val initialHeadBranch: String = "",
    private val initialLinkedIssueNumber: Int? = null,
) : ViewModel() {
    private val _contextStateFlow =
        MutableStateFlow<UiState<CreatePrContextUiModel>>(UiState.Loading)
    val contextStateFlow = _contextStateFlow.asStateFlow()

    private val _formStateFlow = MutableStateFlow<CreatePullRequestFormState?>(null)
    val formStateFlow = _formStateFlow.asStateFlow()

    private val _comparisonStateFlow =
        MutableStateFlow<CreatePrComparisonState>(CreatePrComparisonState.Idle)
    val comparisonStateFlow = _comparisonStateFlow.asStateFlow()

    private val _submitStateFlow = MutableStateFlow<CreatePrSubmitState>(CreatePrSubmitState.Idle)
    val submitStateFlow = _submitStateFlow.asStateFlow()

    private val _createdPrFlow = MutableStateFlow<CreatedPullRequestResult?>(null)
    val createdPrFlow = _createdPrFlow.asStateFlow()

    private var hasUserEditedTitle = false
    private var hasUserEditedBody = false
    private var compareJob: Job? = null

    init {
        loadContext()
    }

    fun loadContext() {
        compareJob?.cancel()
        viewModelScope.launch(dispatchers.main) {
            _contextStateFlow.value = UiState.Loading
            _comparisonStateFlow.value = CreatePrComparisonState.Idle
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchContext(owner = owner, repo = repo)
                }
            }.onSuccess { context ->
                _contextStateFlow.value = UiState.Content(context)
                val parent = context.parentRepo
                val defaultBaseRepo = if (context.isFork && parent != null) parent else context.currentRepo
                val availableBaseRepos =
                    if (context.isFork && parent != null) {
                        listOf(parent, context.currentRepo)
                    } else {
                        listOf(context.currentRepo)
                    }
                val baseBranch =
                    defaultBaseRepo.defaultBranch.ifBlank {
                        defaultBaseRepo.branches.firstOrNull().orEmpty()
                    }
                val initialHead =
                    resolveInitialHeadBranch(
                        context = context,
                        baseRepo = defaultBaseRepo,
                        baseBranch = baseBranch,
                    )
                val initialBody =
                    if (!hasUserEditedBody) {
                        defaultBaseRepo.pullRequestTemplate.orEmpty()
                    } else {
                        _formStateFlow.value?.body.orEmpty()
                    }
                val initialLinkedIssues =
                    initialLinkedIssueNumber?.takeIf { it > 0 }?.let(::setOf) ?: emptySet()

                _formStateFlow.value =
                    CreatePullRequestFormState(
                        baseRepo = defaultBaseRepo,
                        headRepo = context.currentRepo,
                        availableBaseRepos = availableBaseRepos,
                        baseBranch = baseBranch,
                        headBranch = initialHead,
                        body = initialBody,
                        selectedClosingIssueNumbers = initialLinkedIssues,
                    )

                triggerComparison()
            }.onFailure { error ->
                _contextStateFlow.value = UiState.Error(error.printifyMessage())
            }
        }
    }

    fun selectBaseRepository(repoTarget: CreatePrRepoTarget) {
        val current = _formStateFlow.value ?: return
        if (current.baseRepo.id == repoTarget.id) return

        val nextBaseBranch =
            repoTarget.defaultBranch.ifBlank {
                repoTarget.branches.firstOrNull().orEmpty()
            }
        val nextBody =
            if (!hasUserEditedBody) {
                repoTarget.pullRequestTemplate.orEmpty()
            } else {
                current.body
            }

        _formStateFlow.value =
            current.copy(
                baseRepo = repoTarget,
                baseBranch = nextBaseBranch,
                body = nextBody,
                selectedReviewerUserIds = emptySet(),
                selectedReviewerTeamIds = emptySet(),
                selectedAssigneeIds = emptySet(),
                selectedLabelIds = emptySet(),
                selectedMilestoneId = null,
                selectedClosingIssueNumbers = emptySet(),
            )
        triggerComparison()
    }

    fun selectBaseBranch(branch: String) {
        val current = _formStateFlow.value ?: return
        if (current.baseBranch == branch) return
        _formStateFlow.value = current.copy(baseBranch = branch)
        triggerComparison()
    }

    fun selectHeadBranch(branch: String) {
        val current = _formStateFlow.value ?: return
        if (current.headBranch == branch) return
        _formStateFlow.value = current.copy(headBranch = branch)
        triggerComparison()
    }

    fun updateTitle(title: String) {
        val current = _formStateFlow.value ?: return
        hasUserEditedTitle = true
        _formStateFlow.value = current.copy(title = title)
        if (_submitStateFlow.value is CreatePrSubmitState.Error) {
            _submitStateFlow.value = CreatePrSubmitState.Idle
        }
    }

    fun updateBody(body: String) {
        val current = _formStateFlow.value ?: return
        hasUserEditedBody = true
        _formStateFlow.value = current.copy(body = body)
    }

    fun updateSubmitMode(mode: CreatePrSubmitMode) {
        val current = _formStateFlow.value ?: return
        _formStateFlow.value = current.copy(submitMode = mode)
    }

    fun updateMaintainerCanModify(allowed: Boolean) {
        val current = _formStateFlow.value ?: return
        _formStateFlow.value = current.copy(maintainerCanModify = allowed)
    }

    fun toggleReviewerUser(userId: String) {
        val current = _formStateFlow.value ?: return
        val next =
            if (userId in current.selectedReviewerUserIds) {
                current.selectedReviewerUserIds - userId
            } else {
                current.selectedReviewerUserIds + userId
            }
        _formStateFlow.value = current.copy(selectedReviewerUserIds = next)
    }

    fun toggleReviewerTeam(teamId: String) {
        val current = _formStateFlow.value ?: return
        val next =
            if (teamId in current.selectedReviewerTeamIds) {
                current.selectedReviewerTeamIds - teamId
            } else {
                current.selectedReviewerTeamIds + teamId
            }
        _formStateFlow.value = current.copy(selectedReviewerTeamIds = next)
    }

    fun toggleAssignee(userId: String) {
        val current = _formStateFlow.value ?: return
        val next =
            if (userId in current.selectedAssigneeIds) {
                current.selectedAssigneeIds - userId
            } else {
                current.selectedAssigneeIds + userId
            }
        _formStateFlow.value = current.copy(selectedAssigneeIds = next)
    }

    fun assignYourself() {
        val current = _formStateFlow.value ?: return
        val viewer =
            ((_contextStateFlow.value as? UiState.Content<*>)?.data as? CreatePrContextUiModel)?.viewer
                ?: return
        val isAssignable = current.baseRepo.assignableUsers.any { it.id == viewer.id }
        if (!isAssignable) return
        _formStateFlow.value =
            current.copy(selectedAssigneeIds = current.selectedAssigneeIds + viewer.id)
    }

    fun toggleLabel(labelId: String) {
        val current = _formStateFlow.value ?: return
        val next =
            if (labelId in current.selectedLabelIds) {
                current.selectedLabelIds - labelId
            } else {
                current.selectedLabelIds + labelId
            }
        _formStateFlow.value = current.copy(selectedLabelIds = next)
    }

    fun selectMilestone(milestoneId: String?) {
        val current = _formStateFlow.value ?: return
        _formStateFlow.value = current.copy(selectedMilestoneId = milestoneId)
    }

    fun toggleClosingIssue(issueNumber: Int) {
        if (issueNumber <= 0) return
        val current = _formStateFlow.value ?: return
        val next =
            if (issueNumber in current.selectedClosingIssueNumbers) {
                current.selectedClosingIssueNumbers - issueNumber
            } else {
                current.selectedClosingIssueNumbers + issueNumber
            }
        _formStateFlow.value = current.copy(selectedClosingIssueNumbers = next)
    }

    fun retryComparison() {
        triggerComparison()
    }

    fun submitPullRequest() {
        val form = _formStateFlow.value ?: return
        val comparisonState = _comparisonStateFlow.value
        val comparison = (comparisonState as? CreatePrComparisonState.Loaded)?.comparison ?: return

        if (_submitStateFlow.value is CreatePrSubmitState.Submitting) return
        if (form.baseBranch.isBlank() || form.headBranch.isBlank()) return
        if (!comparison.hasChangesToCompare || comparison.existingOpenPr != null) return

        val trimmedTitle = form.title.trim()
        if (trimmedTitle.isEmpty()) {
            _submitStateFlow.value = CreatePrSubmitState.Error("Pull request title cannot be empty.")
            return
        }

        val headRefName =
            if (form.isCrossRepo) {
                "${form.headRepo.owner}:${form.headBranch}"
            } else {
                form.headBranch
            }
        val headRepoId = if (form.isCrossRepo) form.headRepo.id else null
        val canManage = form.baseRepo.canManageMetadata
        val finalBody =
            appendClosingIssueKeywords(
                body = form.body,
                issueNumbers = form.selectedClosingIssueNumbers,
            )

        viewModelScope.launch(dispatchers.main) {
            _submitStateFlow.value = CreatePrSubmitState.Submitting
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.createPullRequest(
                        baseRepoId = form.baseRepo.id,
                        baseBranch = form.baseBranch,
                        headRefName = headRefName,
                        headRepoId = headRepoId,
                        title = trimmedTitle,
                        body = finalBody,
                        isDraft = form.submitMode == CreatePrSubmitMode.DRAFT,
                        maintainerCanModify = if (form.isCrossRepo) form.maintainerCanModify else true,
                        reviewerUserIds = if (canManage) form.selectedReviewerUserIds.toList() else emptyList(),
                        reviewerTeamIds = if (canManage) form.selectedReviewerTeamIds.toList() else emptyList(),
                        assigneeIds = if (canManage) form.selectedAssigneeIds.toList() else emptyList(),
                        labelIds = if (canManage) form.selectedLabelIds.toList() else emptyList(),
                        milestoneId = if (canManage) form.selectedMilestoneId else null,
                    )
                }
            }.onSuccess { result ->
                _submitStateFlow.value = CreatePrSubmitState.Idle
                _createdPrFlow.value = result
            }.onFailure { error ->
                _submitStateFlow.value = CreatePrSubmitState.Error(error.printifyMessage())
            }
        }
    }

    fun clearSubmitError() {
        if (_submitStateFlow.value is CreatePrSubmitState.Error) {
            _submitStateFlow.value = CreatePrSubmitState.Idle
        }
    }

    fun consumeCreatedPr() {
        _createdPrFlow.value = null
    }

    private fun resolveInitialHeadBranch(
        context: CreatePrContextUiModel,
        baseRepo: CreatePrRepoTarget,
        baseBranch: String,
    ): String {
        val headBranches = context.currentRepo.branches
        val normalizedInitial = initialHeadBranch.trim()
        if (normalizedInitial.isNotBlank() && normalizedInitial in headBranches) {
            if (baseRepo.id != context.currentRepo.id || normalizedInitial != baseBranch) {
                return normalizedInitial
            }
        }

        if (baseRepo.id != context.currentRepo.id) {
            return context.currentRepo.defaultBranch.takeIf { it in headBranches }
                ?: headBranches.firstOrNull().orEmpty()
        }

        return ""
    }

    private fun triggerComparison() {
        compareJob?.cancel()
        val form = _formStateFlow.value ?: return

        if (form.baseBranch.isBlank() || form.headBranch.isBlank()) {
            _comparisonStateFlow.value = CreatePrComparisonState.Idle
            return
        }

        if (form.baseRepo.id == form.headRepo.id && form.baseBranch == form.headBranch) {
            _comparisonStateFlow.value = CreatePrComparisonState.SameBranch
            return
        }

        compareJob =
            viewModelScope.launch(dispatchers.main) {
                _comparisonStateFlow.value = CreatePrComparisonState.Loading
                runCatching {
                    withContext(dispatchers.io) {
                        dataSource.compareBranches(
                            baseRepo = form.baseRepo,
                            baseBranch = form.baseBranch,
                            headRepo = form.headRepo,
                            headBranch = form.headBranch,
                        )
                    }
                }.onSuccess { comparison ->
                    _comparisonStateFlow.value = CreatePrComparisonState.Loaded(comparison)
                    applyGitHubWebPrefill(comparison)
                }.onFailure { error ->
                    _comparisonStateFlow.value = CreatePrComparisonState.Error(error.printifyMessage())
                }
            }
    }

    private fun applyGitHubWebPrefill(comparison: BranchComparisonUiModel) {
        val current = _formStateFlow.value ?: return
        if (!comparison.hasChangesToCompare || comparison.existingOpenPr != null) return

        var updated = current
        if (comparison.totalCommits == 1 && comparison.commits.isNotEmpty()) {
            val commit = comparison.commits.first()
            if (!hasUserEditedTitle && commit.headline.isNotBlank()) {
                updated = updated.copy(title = commit.headline)
            }
            if (!hasUserEditedBody) {
                val commitBody = commit.body.trim()
                val nextBody =
                    commitBody.ifEmpty {
                        current.baseRepo.pullRequestTemplate.orEmpty()
                    }
                updated = updated.copy(body = nextBody)
            }
        } else if (!hasUserEditedBody) {
            val template = current.baseRepo.pullRequestTemplate.orEmpty()
            updated = updated.copy(body = template)
        }

        if (updated != current) {
            _formStateFlow.value = updated
        }
    }
}

private val CLOSING_ISSUE_KEYWORD_REGEX =
    Regex(
        """(?i)\b(?:close[sd]?|fix(?:e[sd])?|resolve[sd]?)\s*:?\s*(?:[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+)?#(\d+)(?!\d)""",
    )

internal fun appendClosingIssueKeywords(
    body: String,
    issueNumbers: Set<Int>,
): String {
    val validIssues = issueNumbers.filter { it > 0 }
    if (validIssues.isEmpty()) return body

    val alreadyClosed =
        CLOSING_ISSUE_KEYWORD_REGEX
            .findAll(body)
            .mapNotNull { it.groupValues.getOrNull(1)?.toIntOrNull() }
            .toSet()

    val missingLines =
        validIssues
            .filter { it !in alreadyClosed }
            .distinct()
            .sorted()
            .map { "Closes #$it" }

    if (missingLines.isEmpty()) return body

    val suffix = missingLines.joinToString("\n")
    val trimmedBody = body.trimEnd()
    return if (trimmedBody.isEmpty()) {
        suffix
    } else {
        "$trimmedBody\n\n$suffix"
    }
}
