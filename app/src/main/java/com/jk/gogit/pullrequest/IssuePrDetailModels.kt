package com.jk.gogit.pullrequest

enum class IssuePrState {
    OPEN,
    CLOSED,
    MERGED,
}

enum class PrMergeMethod(
    val label: String,
    val description: String,
) {
    MERGE("Merge commit", "All commits will be added to the base branch via a merge commit."),
    SQUASH("Squash and merge", "The commits will be combined into one commit in the base branch."),
    REBASE("Rebase and merge", "All commits will be rebased and added to the base branch."),
}

enum class PrMergeableState {
    MERGEABLE,
    CONFLICTING,
    UNKNOWN,
}

enum class PrCheckStatus {
    FAILED,
    PENDING,
    PASSED,
    NEUTRAL,
}

data class PrCheckItem(
    val name: String,
    val status: PrCheckStatus,
    val appName: String? = null,
    val summary: String? = null,
    val detailsUrl: String? = null,
    val isRequired: Boolean = false,
)

data class PrChecksRollup(
    val overallStatus: PrCheckStatus,
    val totalCount: Int,
    val items: List<PrCheckItem>,
)

data class IssuePrLabel(
    val name: String,
    val colorHex: String,
)

data class IssuePrComment(
    val id: String,
    val body: String,
    val createdAt: String,
    val authorLogin: String,
    val authorAvatarUrl: String,
)

data class IssuePrDetailUiModel(
    val id: String,
    val number: Int,
    val title: String,
    val body: String,
    val state: IssuePrState,
    val isPullRequest: Boolean,
    val createdAt: String,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val labels: List<IssuePrLabel>,
    val comments: List<IssuePrComment>,
    val viewerCanClose: Boolean,
    val viewerCanReopen: Boolean,
    val baseRefName: String? = null,
    val headRefName: String? = null,
    val additions: Int = 0,
    val deletions: Int = 0,
    val changedFiles: Int = 0,
    val mergedByLogin: String? = null,
    val mergedAt: String? = null,
    val isDraft: Boolean = false,
    val mergeable: PrMergeableState = PrMergeableState.UNKNOWN,
    val viewerCanMerge: Boolean = false,
    val allowedMergeMethods: List<PrMergeMethod> = emptyList(),
    val checks: PrChecksRollup? = null,
)

data class IssuePrStateUpdate(
    val state: IssuePrState,
    val viewerCanClose: Boolean,
    val viewerCanReopen: Boolean,
)

data class IssuePrMergeResult(
    val state: IssuePrState,
    val mergedByLogin: String?,
    val mergedAt: String?,
    val viewerCanClose: Boolean,
    val viewerCanReopen: Boolean,
)

sealed interface IssuePrActionState {
    data object Idle : IssuePrActionState

    data object SubmittingComment : IssuePrActionState

    data object TogglingState : IssuePrActionState

    data object Merging : IssuePrActionState

    data class Error(
        val message: String,
    ) : IssuePrActionState
}
