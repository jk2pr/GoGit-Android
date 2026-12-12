package com.jk.gogit.pullrequest

enum class IssuePrState {
    OPEN,
    CLOSED,
    MERGED,
}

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
)

data class IssuePrStateUpdate(
    val state: IssuePrState,
    val viewerCanClose: Boolean,
    val viewerCanReopen: Boolean,
)

sealed interface IssuePrActionState {
    data object Idle : IssuePrActionState

    data object SubmittingComment : IssuePrActionState

    data object TogglingState : IssuePrActionState

    data class Error(
        val message: String,
    ) : IssuePrActionState
}
