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

enum class PrReviewDecision(
    val label: String,
) {
    APPROVED("Approved"),
    CHANGES_REQUESTED("Changes requested"),
    REVIEW_REQUIRED("Review required"),
}

enum class PrReviewState(
    val label: String,
) {
    APPROVED("Approved"),
    CHANGES_REQUESTED("Changes requested"),
    COMMENTED("Commented"),
    DISMISSED("Dismissed"),
    PENDING("Pending"),
}

enum class PrReviewEvent(
    val label: String,
    val description: String,
    val requiresBody: Boolean,
) {
    COMMENT("Comment", "Submit general feedback without explicit approval.", requiresBody = true),
    APPROVE("Approve", "Submit feedback and approve merging these changes.", requiresBody = false),
    REQUEST_CHANGES(
        "Request changes",
        "Submit feedback that must be addressed before merging.",
        requiresBody = true,
    ),
}

data class PrRequestedReviewer(
    val displayName: String,
    val avatarUrl: String,
    val isTeam: Boolean = false,
    val asCodeOwner: Boolean = false,
)

data class PrReviewItem(
    val id: String,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val state: PrReviewState,
    val body: String,
    val submittedAt: String,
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
    val badge: String? = null,
    val contextLabel: String? = null,
)

enum class LinkedItemRelationship {
    CLOSED_BY,
    CLOSES,
    CONNECTED,
    MENTIONED,
}

data class LinkedIssuePrItem(
    val owner: String,
    val repo: String,
    val number: Int,
    val title: String,
    val state: IssuePrState,
    val isPullRequest: Boolean,
    val isDraft: Boolean = false,
    val relationship: LinkedItemRelationship = LinkedItemRelationship.CONNECTED,
    val isCrossRepository: Boolean = false,
)

data class LinkedBranchItem(
    val id: String,
    val name: String,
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
    val commitsCount: Int = 0,
    val mergedByLogin: String? = null,
    val mergedAt: String? = null,
    val isDraft: Boolean = false,
    val mergeable: PrMergeableState = PrMergeableState.UNKNOWN,
    val viewerCanMerge: Boolean = false,
    val allowedMergeMethods: List<PrMergeMethod> = emptyList(),
    val checks: PrChecksRollup? = null,
    val viewerDidAuthor: Boolean = false,
    val reviewDecision: PrReviewDecision? = null,
    val requestedReviewers: List<PrRequestedReviewer> = emptyList(),
    val reviews: List<PrReviewItem> = emptyList(),
    val linkedItems: List<LinkedIssuePrItem> = emptyList(),
    val linkedBranches: List<LinkedBranchItem> = emptyList(),
    val repositoryId: String = "",
    val defaultBranchName: String = "",
    val defaultBranchHeadOid: String = "",
    val viewerCanCreateBranch: Boolean = false,
)

data class PrCommitItem(
    val oid: String,
    val shortSha: String,
    val headline: String,
    val body: String,
    val authorLogin: String,
    val authorDisplayName: String,
    val authorAvatarUrl: String,
    val dateHeader: String,
    val committedAt: String,
    val committedAtMillis: Long?,
    val additions: Int,
    val deletions: Int,
    val changedFiles: Int?,
    val isVerified: Boolean,
    val checkStatus: PrCheckStatus?,
)

data class PrCommitGroup(
    val dateHeader: String,
    val commits: List<PrCommitItem>,
)

data class PrCommitsPage(
    val totalCount: Int,
    val commits: List<PrCommitItem>,
    val hasNextPage: Boolean,
    val endCursor: String?,
)

data class PrCommitsUiModel(
    val totalCount: Int,
    val commits: List<PrCommitItem>,
    val hasNextPage: Boolean,
    val endCursor: String?,
    val isLoadingMore: Boolean = false,
)

fun groupPrCommitsByDate(commits: List<PrCommitItem>): List<PrCommitGroup> {
    if (commits.isEmpty()) return emptyList()
    val groups = LinkedHashMap<String, MutableList<PrCommitItem>>()
    for (commit in commits) {
        val header = commit.dateHeader.ifBlank { "Unknown date" }
        groups.getOrPut(header) { mutableListOf() }.add(commit)
    }
    return groups.map { (dateHeader, items) ->
        PrCommitGroup(dateHeader = dateHeader, commits = items)
    }
}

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

    data object SubmittingReview : IssuePrActionState

    data object CreatingLinkedBranch : IssuePrActionState

    data class Error(
        val message: String,
    ) : IssuePrActionState
}

internal fun suggestLinkedBranchName(
    issueNumber: Int,
    title: String,
): String {
    val slug =
        title
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(48)
            .trimEnd('-')
    return if (slug.isNotEmpty()) "$issueNumber-$slug" else "issue-$issueNumber"
}
