package com.jk.gogit.pullrequest

import com.apollographql.apollo.ApolloClient
import com.hoppers.GetRepoIssuesQuery
import com.hoppers.GetRepoPullRequestsQuery
import com.hoppers.type.IssueState
import com.hoppers.type.PullRequestState
import com.jk.gogit.extensions.GitHubApiException
import com.jk.gogit.extensions.formatRelativeTimestamp
import javax.inject.Inject

data class IssuePrListResult(
    val items: List<PullRequestListItemUiModel>,
    val hasIssuesEnabled: Boolean = true,
)

interface PullRequestListDataSource {
    suspend fun fetchItems(
        owner: String,
        repo: String,
        isPullRequest: Boolean,
    ): List<PullRequestListItemUiModel>

    suspend fun fetchItemsWithMetadata(
        owner: String,
        repo: String,
        isPullRequest: Boolean,
    ): IssuePrListResult = IssuePrListResult(items = fetchItems(owner = owner, repo = repo, isPullRequest = isPullRequest))
}

class PullRequestListExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) : PullRequestListDataSource {
        override suspend fun fetchItems(
            owner: String,
            repo: String,
            isPullRequest: Boolean,
        ): List<PullRequestListItemUiModel> = fetchItemsWithMetadata(owner = owner, repo = repo, isPullRequest = isPullRequest).items

        override suspend fun fetchItemsWithMetadata(
            owner: String,
            repo: String,
            isPullRequest: Boolean,
        ): IssuePrListResult =
            if (isPullRequest) {
                IssuePrListResult(
                    items = fetchPullRequests(owner = owner, repo = repo),
                    hasIssuesEnabled = true,
                )
            } else {
                fetchIssuesWithMetadata(owner = owner, repo = repo)
            }

        private suspend fun fetchPullRequests(
            owner: String,
            repo: String,
        ): List<PullRequestListItemUiModel> {
            val response =
                client
                    .query(GetRepoPullRequestsQuery(owner = owner, repo = repo))
                    .execute()
            response.exception?.let { throw it }

            val repository = response.data?.repository
            if (repository == null) {
                val apiError = response.errors?.firstOrNull()?.message
                if (!apiError.isNullOrBlank()) {
                    throw GitHubApiException(apiError)
                }
                throw IllegalStateException("Unable to fetch pull requests for $owner/$repo")
            }

            return repository.pullRequests.nodes
                ?.mapNotNull { pr -> pr?.toPullRequestListItemUiModel() }
                .orEmpty()
        }

        private suspend fun fetchIssuesWithMetadata(
            owner: String,
            repo: String,
        ): IssuePrListResult {
            val response =
                client
                    .query(GetRepoIssuesQuery(owner = owner, repo = repo))
                    .execute()
            response.exception?.let { throw it }

            val repository = response.data?.repository
            if (repository == null) {
                val apiError = response.errors?.firstOrNull()?.message
                if (!apiError.isNullOrBlank()) {
                    throw GitHubApiException(apiError)
                }
                throw IllegalStateException("Unable to fetch issues for $owner/$repo")
            }

            val items =
                repository.issues.nodes
                    ?.mapNotNull { issue ->
                        issue?.let {
                            PullRequestListItemUiModel(
                                number = it.number,
                                title = it.title,
                                body = it.body,
                                state = it.state.toIssuePrState(),
                                isPullRequest = false,
                                createdAt = formatTimestamp(it.createdAt),
                                authorLogin = it.author?.login.orEmpty(),
                                commentsCount = it.comments.totalCount,
                            )
                        }
                    }.orEmpty()

            return IssuePrListResult(
                items = items,
                hasIssuesEnabled = repository.hasIssuesEnabled,
            )
        }

        private fun IssueState.toIssuePrState(): IssuePrState =
            when (this) {
                IssueState.OPEN -> IssuePrState.OPEN
                else -> IssuePrState.CLOSED
            }

        private fun formatTimestamp(raw: Any?): String = raw.formatRelativeTimestamp()
    }

internal fun GetRepoPullRequestsQuery.Node.toPullRequestListItemUiModel(): PullRequestListItemUiModel =
    PullRequestListItemUiModel(
        number = number,
        title = title,
        body = body,
        state = state.toIssuePrState(),
        isPullRequest = true,
        createdAt = createdAt.formatRelativeTimestamp(),
        authorLogin = author?.login.orEmpty(),
        mergedByLogin = mergedBy?.login,
        isDraft = isDraft,
        commentsCount = totalCommentsCount ?: comments.totalCount,
    )

private fun PullRequestState.toIssuePrState(): IssuePrState =
    when (this) {
        PullRequestState.OPEN -> IssuePrState.OPEN
        PullRequestState.MERGED -> IssuePrState.MERGED
        else -> IssuePrState.CLOSED
    }
