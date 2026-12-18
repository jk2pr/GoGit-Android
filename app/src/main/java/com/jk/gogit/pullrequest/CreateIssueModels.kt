package com.jk.gogit.pullrequest

data class IssueTemplateOption(
    val filename: String,
    val name: String,
    val about: String = "",
    val title: String = "",
    val body: String = "",
    val suggestedLabelIds: List<String> = emptyList(),
    val suggestedAssigneeIds: List<String> = emptyList(),
)

data class CreateIssueContextUiModel(
    val repositoryId: String,
    val owner: String,
    val name: String,
    val nameWithOwner: String,
    val defaultBranch: String = "",
    val hasIssuesEnabled: Boolean = true,
    val canManageMetadata: Boolean = false,
    val viewer: CreatePrUserOption? = null,
    val issueTemplates: List<IssueTemplateOption> = emptyList(),
    val assignableUsers: List<CreatePrUserOption> = emptyList(),
    val labels: List<CreatePrLabelOption> = emptyList(),
    val milestones: List<CreatePrMilestoneOption> = emptyList(),
)

data class CreatedIssueResult(
    val id: String,
    val number: Int,
    val title: String,
)

sealed interface CreateIssueSubmitState {
    data object Idle : CreateIssueSubmitState

    data object Submitting : CreateIssueSubmitState

    data class Error(
        val message: String,
    ) : CreateIssueSubmitState
}

data class CreateIssueFormState(
    val selectedTemplateFilename: String? = null,
    val title: String = "",
    val body: String = "",
    val selectedAssigneeIds: Set<String> = emptySet(),
    val selectedLabelIds: Set<String> = emptySet(),
    val selectedMilestoneId: String? = null,
)
