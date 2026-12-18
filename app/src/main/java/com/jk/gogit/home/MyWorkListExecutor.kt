package com.jk.gogit.home

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.hoppers.GetMyWorkItemsQuery
import com.hoppers.fragment.HomeIssueItem
import com.hoppers.fragment.HomePrItem
import com.hoppers.type.IssueState
import com.hoppers.type.PullRequestState
import com.jk.gogit.extensions.GitHubApiException
import com.jk.gogit.extensions.formatRelativeTimestamp
import com.jk.gogit.pullrequest.IssuePrState
import javax.inject.Inject

interface MyWorkListDataSource {
    suspend fun fetchItems(
        isPullRequest: Boolean,
        filter: MyWorkFilter,
        stateFilter: MyWorkStateFilter,
        after: String? = null,
    ): MyWorkListPage
}

class MyWorkListExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) : MyWorkListDataSource {
        override suspend fun fetchItems(
            isPullRequest: Boolean,
            filter: MyWorkFilter,
            stateFilter: MyWorkStateFilter,
            after: String?,
        ): MyWorkListPage {
            val queryString =
                buildMyWorkSearchQuery(
                    isPullRequest = isPullRequest,
                    filter = filter,
                    stateFilter = stateFilter,
                )
            val response =
                client
                    .query(
                        GetMyWorkItemsQuery(
                            queryString = queryString,
                            after = Optional.presentIfNotNull(after),
                        ),
                    ).execute()
            response.exception?.let { throw it }

            val search = response.data?.search
            if (search == null) {
                val apiError = response.errors?.firstOrNull()?.message
                if (!apiError.isNullOrBlank()) {
                    throw GitHubApiException(apiError)
                }
                throw IllegalStateException("Unable to load work items")
            }

            val items =
                search.nodes
                    ?.mapNotNull { node ->
                        node?.onPullRequest?.homePrItem?.toMyWorkListItem()
                            ?: node?.onIssue?.homeIssueItem?.toMyWorkListItem()
                    }.orEmpty()

            return MyWorkListPage(
                items = items,
                totalCount = search.issueCount,
                hasNextPage = search.pageInfo.hasNextPage,
                endCursor = search.pageInfo.endCursor,
            )
        }
    }

internal fun buildMyWorkSearchQuery(
    isPullRequest: Boolean,
    filter: MyWorkFilter,
    stateFilter: MyWorkStateFilter,
): String {
    val typeQualifier = if (isPullRequest) "is:pr" else "is:issue"
    val effectiveFilter =
        if (!isPullRequest && filter == MyWorkFilter.REVIEW_REQUESTED) {
            MyWorkFilter.ALL
        } else {
            filter
        }
    return "${stateFilter.queryQualifier} $typeQualifier ${effectiveFilter.queryQualifier} archived:false sort:updated-desc"
}

internal fun HomePrItem.toMyWorkListItem(): MyWorkListItem =
    MyWorkListItem(
        owner = repository.owner.login,
        repoName = repository.name,
        nameWithOwner = repository.nameWithOwner,
        number = number,
        title = title,
        isPullRequest = true,
        state = prState.toIssuePrState(),
        isDraft = isDraft,
        authorLogin = author?.login.orEmpty(),
        updatedAt = updatedAt.formatRelativeTimestamp(),
        commentsCount = totalCommentsCount ?: 0,
        reviewDecision = reviewDecision?.toPrReviewDecision(),
        checkStatus =
            commits.nodes
                ?.firstOrNull()
                ?.commit
                ?.statusCheckRollup
                ?.state
                ?.toPrCheckStatus(),
    )

internal fun HomeIssueItem.toMyWorkListItem(): MyWorkListItem =
    MyWorkListItem(
        owner = repository.owner.login,
        repoName = repository.name,
        nameWithOwner = repository.nameWithOwner,
        number = number,
        title = title,
        isPullRequest = false,
        state = issueState.toIssuePrState(),
        isDraft = false,
        authorLogin = author?.login.orEmpty(),
        updatedAt = updatedAt.formatRelativeTimestamp(),
        commentsCount = comments.totalCount,
    )

private fun PullRequestState.toIssuePrState(): IssuePrState =
    when (this) {
        PullRequestState.OPEN -> IssuePrState.OPEN
        PullRequestState.MERGED -> IssuePrState.MERGED
        else -> IssuePrState.CLOSED
    }

private fun IssueState.toIssuePrState(): IssuePrState =
    when (this) {
        IssueState.OPEN -> IssuePrState.OPEN
        else -> IssuePrState.CLOSED
    }
