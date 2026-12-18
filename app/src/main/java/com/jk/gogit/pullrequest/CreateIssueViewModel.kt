package com.jk.gogit.pullrequest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.extensions.printifyMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CreateIssueViewModel(
    private val dataSource: CreateIssueDataSource,
    private val dispatchers: DispatcherProvider,
    private val owner: String,
    private val repo: String,
) : ViewModel() {
    private val _contextStateFlow =
        MutableStateFlow<UiState<CreateIssueContextUiModel>>(UiState.Loading)
    val contextStateFlow = _contextStateFlow.asStateFlow()

    private val _formStateFlow = MutableStateFlow<CreateIssueFormState?>(null)
    val formStateFlow = _formStateFlow.asStateFlow()

    private val _submitStateFlow = MutableStateFlow<CreateIssueSubmitState>(CreateIssueSubmitState.Idle)
    val submitStateFlow = _submitStateFlow.asStateFlow()

    private val _createdIssueFlow = MutableStateFlow<CreatedIssueResult?>(null)
    val createdIssueFlow = _createdIssueFlow.asStateFlow()

    private var hasUserEditedTitle = false
    private var hasUserEditedBody = false
    private var hasUserEditedAssignees = false
    private var hasUserEditedLabels = false

    init {
        loadContext()
    }

    fun loadContext() {
        viewModelScope.launch(dispatchers.main) {
            _contextStateFlow.value = UiState.Loading
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchContext(owner = owner, repo = repo)
                }
            }.onSuccess { context ->
                _contextStateFlow.value = UiState.Content(context)
                if (_formStateFlow.value == null) {
                    _formStateFlow.value = CreateIssueFormState()
                }
            }.onFailure { error ->
                _contextStateFlow.value = UiState.Error(error.printifyMessage())
            }
        }
    }

    fun selectTemplate(templateFilename: String?) {
        val context =
            (_contextStateFlow.value as? UiState.Content<*>)?.data as? CreateIssueContextUiModel
                ?: return
        val current = _formStateFlow.value ?: CreateIssueFormState()
        val template =
            templateFilename?.let { filename ->
                context.issueTemplates.firstOrNull { it.filename == filename }
            }

        if (template == null && templateFilename != null) return
        if (current.selectedTemplateFilename == template?.filename) return

        val assignableUserIds = context.assignableUsers.map { it.id }.toSet()
        val repoLabelIds = context.labels.map { it.id }.toSet()

        val nextTitle =
            if (!hasUserEditedTitle || current.title.isBlank()) {
                template?.title.orEmpty()
            } else {
                current.title
            }
        val nextBody =
            if (!hasUserEditedBody || current.body.isBlank()) {
                template?.body.orEmpty()
            } else {
                current.body
            }
        val nextAssignees =
            if (!hasUserEditedAssignees || current.selectedAssigneeIds.isEmpty()) {
                template
                    ?.suggestedAssigneeIds
                    ?.filter { it in assignableUserIds }
                    ?.toSet()
                    .orEmpty()
            } else {
                current.selectedAssigneeIds
            }
        val nextLabels =
            if (!hasUserEditedLabels || current.selectedLabelIds.isEmpty()) {
                template
                    ?.suggestedLabelIds
                    ?.filter { it in repoLabelIds }
                    ?.toSet()
                    .orEmpty()
            } else {
                current.selectedLabelIds
            }

        _formStateFlow.value =
            current.copy(
                selectedTemplateFilename = template?.filename,
                title = nextTitle,
                body = nextBody,
                selectedAssigneeIds = nextAssignees,
                selectedLabelIds = nextLabels,
            )
        if (_submitStateFlow.value is CreateIssueSubmitState.Error) {
            _submitStateFlow.value = CreateIssueSubmitState.Idle
        }
    }

    fun updateTitle(title: String) {
        val current = _formStateFlow.value ?: return
        hasUserEditedTitle = title.isNotBlank()
        _formStateFlow.value = current.copy(title = title)
        if (_submitStateFlow.value is CreateIssueSubmitState.Error) {
            _submitStateFlow.value = CreateIssueSubmitState.Idle
        }
    }

    fun updateBody(body: String) {
        val current = _formStateFlow.value ?: return
        hasUserEditedBody = body.isNotBlank()
        _formStateFlow.value = current.copy(body = body)
    }

    fun toggleAssignee(userId: String) {
        val current = _formStateFlow.value ?: return
        hasUserEditedAssignees = true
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
        val context =
            (_contextStateFlow.value as? UiState.Content<*>)?.data as? CreateIssueContextUiModel
                ?: return
        val viewer = context.viewer ?: return
        val isAssignable = context.assignableUsers.any { it.id == viewer.id }
        if (!isAssignable) return
        hasUserEditedAssignees = true
        _formStateFlow.value =
            current.copy(selectedAssigneeIds = current.selectedAssigneeIds + viewer.id)
    }

    fun toggleLabel(labelId: String) {
        val current = _formStateFlow.value ?: return
        hasUserEditedLabels = true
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

    fun submitIssue() {
        val context =
            (_contextStateFlow.value as? UiState.Content<*>)?.data as? CreateIssueContextUiModel
                ?: return
        val form = _formStateFlow.value ?: return

        if (_submitStateFlow.value is CreateIssueSubmitState.Submitting) return
        if (!context.hasIssuesEnabled) {
            _submitStateFlow.value =
                CreateIssueSubmitState.Error("Issues are disabled for ${context.nameWithOwner}.")
            return
        }

        val trimmedTitle = form.title.trim()
        if (trimmedTitle.isEmpty()) {
            _submitStateFlow.value = CreateIssueSubmitState.Error("Issue title cannot be empty.")
            return
        }

        val canManage = context.canManageMetadata
        val templateName =
            if (!canManage) {
                form.selectedTemplateFilename?.takeIf { it.isNotBlank() }
            } else {
                null
            }

        viewModelScope.launch(dispatchers.main) {
            _submitStateFlow.value = CreateIssueSubmitState.Submitting
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.createIssue(
                        repositoryId = context.repositoryId,
                        title = trimmedTitle,
                        body = form.body,
                        assigneeIds = if (canManage) form.selectedAssigneeIds.toList() else emptyList(),
                        labelIds = if (canManage) form.selectedLabelIds.toList() else emptyList(),
                        milestoneId = if (canManage) form.selectedMilestoneId else null,
                        issueTemplate = templateName,
                    )
                }
            }.onSuccess { result ->
                _submitStateFlow.value = CreateIssueSubmitState.Idle
                _createdIssueFlow.value = result
            }.onFailure { error ->
                _submitStateFlow.value = CreateIssueSubmitState.Error(error.printifyMessage())
            }
        }
    }

    fun clearSubmitError() {
        if (_submitStateFlow.value is CreateIssueSubmitState.Error) {
            _submitStateFlow.value = CreateIssueSubmitState.Idle
        }
    }

    fun consumeCreatedIssue() {
        _createdIssueFlow.value = null
    }
}
