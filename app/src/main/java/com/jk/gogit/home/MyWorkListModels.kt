package com.jk.gogit.home

import com.jk.gogit.pullrequest.IssuePrState
import com.jk.gogit.pullrequest.PrCheckStatus
import com.jk.gogit.pullrequest.PrReviewDecision

enum class MyWorkFilter(
    val label: String,
    val queryQualifier: String,
) {
    ALL(label = "All", queryQualifier = "involves:@me"),
    REVIEW_REQUESTED(label = "Review requested", queryQualifier = "review-requested:@me"),
    CREATED(label = "Created", queryQualifier = "author:@me"),
    ASSIGNED(label = "Assigned", queryQualifier = "assignee:@me"),
    MENTIONED(label = "Mentioned", queryQualifier = "mentions:@me"),
    ;

    companion object {
        fun filtersFor(isPullRequest: Boolean): List<MyWorkFilter> =
            if (isPullRequest) {
                listOf(ALL, REVIEW_REQUESTED, CREATED, ASSIGNED, MENTIONED)
            } else {
                listOf(ALL, ASSIGNED, CREATED, MENTIONED)
            }

        fun fromNameOrDefault(
            name: String,
            isPullRequest: Boolean,
        ): MyWorkFilter {
            val allowed = filtersFor(isPullRequest)
            return allowed.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: ALL
        }
    }
}

enum class MyWorkStateFilter(
    val label: String,
    val queryQualifier: String,
) {
    OPEN(label = "Open", queryQualifier = "is:open"),
    CLOSED(label = "Closed", queryQualifier = "is:closed"),
}

data class MyWorkListItem(
    val owner: String,
    val repoName: String,
    val nameWithOwner: String,
    val number: Int,
    val title: String,
    val isPullRequest: Boolean,
    val state: IssuePrState,
    val isDraft: Boolean = false,
    val authorLogin: String,
    val updatedAt: String,
    val commentsCount: Int = 0,
    val reviewDecision: PrReviewDecision? = null,
    val checkStatus: PrCheckStatus? = null,
) {
    val uniqueKey: String
        get() = "${if (isPullRequest) "pr" else "issue"}-$nameWithOwner#$number"
}

data class MyWorkListPage(
    val items: List<MyWorkListItem>,
    val totalCount: Int,
    val hasNextPage: Boolean,
    val endCursor: String?,
)

data class MyWorkListUiModel(
    val items: List<MyWorkListItem>,
    val totalCount: Int,
    val hasNextPage: Boolean,
    val endCursor: String?,
    val isLoadingMore: Boolean = false,
)
