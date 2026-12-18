package com.jk.gogit.pullrequest

data class CreatePrUserOption(
    val id: String,
    val login: String,
    val name: String = "",
    val avatarUrl: String = "",
)

data class CreatePrTeamOption(
    val id: String,
    val name: String,
    val combinedSlug: String,
    val avatarUrl: String = "",
)

data class CreatePrLabelOption(
    val id: String,
    val name: String,
    val colorHex: String,
    val description: String = "",
)

data class CreatePrMilestoneOption(
    val id: String,
    val number: Int,
    val title: String,
    val dueOn: String = "",
)

data class CreatePrOpenIssueOption(
    val id: String,
    val number: Int,
    val title: String,
    val authorLogin: String = "",
)

data class CreatePrRepoTarget(
    val id: String,
    val owner: String,
    val name: String,
    val nameWithOwner: String,
    val defaultBranch: String,
    val branches: List<String>,
    val pullRequestTemplate: String? = null,
    val canManageMetadata: Boolean = false,
    val assignableUsers: List<CreatePrUserOption> = emptyList(),
    val teams: List<CreatePrTeamOption> = emptyList(),
    val labels: List<CreatePrLabelOption> = emptyList(),
    val milestones: List<CreatePrMilestoneOption> = emptyList(),
    val openIssues: List<CreatePrOpenIssueOption> = emptyList(),
)

data class CreatePrContextUiModel(
    val currentRepo: CreatePrRepoTarget,
    val parentRepo: CreatePrRepoTarget? = null,
    val isFork: Boolean = false,
    val viewer: CreatePrUserOption? = null,
)

enum class BranchComparisonStatus {
    AHEAD,
    BEHIND,
    DIVERGED,
    IDENTICAL,
    UNKNOWN,
}

data class CompareCommitUiModel(
    val abbreviatedOid: String,
    val headline: String,
    val body: String,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val authoredAt: String,
)

data class ExistingOpenPrUiModel(
    val number: Int,
    val title: String,
    val isDraft: Boolean,
    val authorLogin: String,
)

data class BranchComparisonUiModel(
    val status: BranchComparisonStatus,
    val aheadBy: Int,
    val behindBy: Int,
    val totalCommits: Int,
    val commits: List<CompareCommitUiModel>,
    val existingOpenPr: ExistingOpenPrUiModel? = null,
) {
    val hasChangesToCompare: Boolean
        get() = aheadBy > 0 && (status == BranchComparisonStatus.AHEAD || status == BranchComparisonStatus.DIVERGED)
}

enum class CreatePrSubmitMode(
    val label: String,
    val description: String,
) {
    READY(
        label = "Create pull request",
        description = "Open for review and merge.",
    ),
    DRAFT(
        label = "Create draft pull request",
        description = "Cannot be merged until marked ready for review.",
    ),
}

data class CreatedPullRequestResult(
    val id: String,
    val number: Int,
    val title: String,
    val isDraft: Boolean,
    val metadataWarning: String? = null,
)

sealed interface CreatePrComparisonState {
    data object Idle : CreatePrComparisonState

    data object SameBranch : CreatePrComparisonState

    data object Loading : CreatePrComparisonState

    data class Loaded(
        val comparison: BranchComparisonUiModel,
    ) : CreatePrComparisonState

    data class Error(
        val message: String,
    ) : CreatePrComparisonState
}

sealed interface CreatePrSubmitState {
    data object Idle : CreatePrSubmitState

    data object Submitting : CreatePrSubmitState

    data class Error(
        val message: String,
    ) : CreatePrSubmitState
}

data class CreatePullRequestFormState(
    val baseRepo: CreatePrRepoTarget,
    val headRepo: CreatePrRepoTarget,
    val availableBaseRepos: List<CreatePrRepoTarget>,
    val baseBranch: String,
    val headBranch: String,
    val title: String = "",
    val body: String = "",
    val submitMode: CreatePrSubmitMode = CreatePrSubmitMode.READY,
    val maintainerCanModify: Boolean = true,
    val selectedReviewerUserIds: Set<String> = emptySet(),
    val selectedReviewerTeamIds: Set<String> = emptySet(),
    val selectedAssigneeIds: Set<String> = emptySet(),
    val selectedLabelIds: Set<String> = emptySet(),
    val selectedMilestoneId: String? = null,
    val selectedClosingIssueNumbers: Set<Int> = emptySet(),
) {
    val isCrossRepo: Boolean
        get() = baseRepo.id != headRepo.id
}
