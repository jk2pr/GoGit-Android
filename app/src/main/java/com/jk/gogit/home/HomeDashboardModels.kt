package com.jk.gogit.home

import com.jk.gogit.pullrequest.PrCheckStatus
import com.jk.gogit.pullrequest.PrReviewDecision

enum class HomeAttentionKind(
    val priority: Int,
    val defaultBadge: String,
) {
    REVIEW_REQUESTED(priority = 0, defaultBadge = "Review requested"),
    READY_TO_MERGE(priority = 1, defaultBadge = "Ready to merge"),
    CHANGES_REQUESTED(priority = 2, defaultBadge = "Changes requested"),
    OPEN_PR(priority = 3, defaultBadge = "Open PR"),
    OPEN_ISSUE(priority = 4, defaultBadge = "Open issue"),
}

data class HomeWorkSummary(
    val openIssuesCount: Int,
    val openPullRequestsCount: Int,
    val reviewRequestedCount: Int,
    val repositoriesCount: Int,
    val starredCount: Int,
)

data class HomeAttentionItem(
    val owner: String,
    val repoName: String,
    val nameWithOwner: String,
    val number: Int,
    val title: String,
    val isPullRequest: Boolean,
    val isDraft: Boolean = false,
    val kind: HomeAttentionKind,
    val authorLogin: String,
    val updatedAt: String,
    val updatedAtMillis: Long = 0L,
    val commentsCount: Int = 0,
    val reviewDecision: PrReviewDecision? = null,
    val checkStatus: PrCheckStatus? = null,
) {
    val uniqueKey: String
        get() = "${if (isPullRequest) "pr" else "issue"}-$nameWithOwner#$number"

    val statusBadge: String
        get() =
            when {
                kind == HomeAttentionKind.CHANGES_REQUESTED &&
                    reviewDecision != PrReviewDecision.CHANGES_REQUESTED &&
                    checkStatus == PrCheckStatus.FAILED -> "Checks failed"
                isPullRequest && isDraft -> "Draft"
                else -> kind.defaultBadge
            }
}

data class HomeRecentRepoItem(
    val owner: String,
    val name: String,
    val nameWithOwner: String,
    val isPrivate: Boolean,
    val primaryLanguageName: String? = null,
    val primaryLanguageColor: String? = null,
    val stargazerCount: Int = 0,
    val openPullRequestsCount: Int = 0,
    val updatedAt: String,
)

data class HomeDashboardUiModel(
    val viewerLogin: String,
    val viewerAvatarUrl: String,
    val workSummary: HomeWorkSummary,
    val attentionItems: List<HomeAttentionItem>,
    val recentRepositories: List<HomeRecentRepoItem>,
)
