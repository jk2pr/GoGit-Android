package com.jk.gogit.search

import com.apollographql.apollo.ApolloClient
import com.hoppers.SearchThingsQuery
import com.hoppers.type.IssueState
import com.hoppers.type.PullRequestState
import com.hoppers.type.SearchType
import com.jk.gogit.extensions.formatDateRelativeToToday
import com.jk.gogit.extensions.toDate
import javax.inject.Inject

data class SearchIssueItem(
    val owner: String,
    val repoName: String,
    val number: Int,
    val title: String,
    val stateLabel: String,
    val isOpen: Boolean,
    val isPullRequest: Boolean,
    val authorLogin: String,
    val createdAt: String,
    val commentCount: Int,
)

class SearchExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) {
        suspend fun execute(
            user: String,
            type: SearchType,
        ): List<Any?> {
            val response = client.query(SearchThingsQuery(queryString = user, type = type)).execute()
            response.exception?.let { throw it }
            val nodes = response.data?.search?.nodes ?: emptyList()

            return nodes.mapNotNull { node ->
                when (type) {
                    SearchType.REPOSITORY -> node?.asRepos()
                    SearchType.USER -> node?.asUser() ?: node?.org
                    SearchType.ISSUE -> node?.asIssueOrPr()
                    else -> null
                }
            }
        }

        private fun SearchThingsQuery.Node.asRepos() =
            repos?.copy(
                updatedAt =
                    this.repos.updatedAt
                        .toString()
                        .toDate()
                        .formatDateRelativeToToday(),
            )

        private fun SearchThingsQuery.Node.asIssueOrPr(): SearchIssueItem? {
            onIssue?.let { issue ->
                return SearchIssueItem(
                    owner = issue.repository.owner.login,
                    repoName = issue.repository.name,
                    number = issue.number,
                    title = issue.title,
                    stateLabel = issue.issueState.rawValue,
                    isOpen = issue.issueState == IssueState.OPEN,
                    isPullRequest = false,
                    authorLogin = issue.author?.login.orEmpty(),
                    createdAt =
                        issue.createdAt
                            .toString()
                            .toDate()
                            .formatDateRelativeToToday(),
                    commentCount = issue.comments.totalCount,
                )
            }
            onPullRequest?.let { pr ->
                return SearchIssueItem(
                    owner = pr.repository.owner.login,
                    repoName = pr.repository.name,
                    number = pr.number,
                    title = pr.title,
                    stateLabel = pr.prState.rawValue,
                    isOpen = pr.prState == PullRequestState.OPEN,
                    isPullRequest = true,
                    authorLogin = pr.author?.login.orEmpty(),
                    createdAt =
                        pr.createdAt
                            .toString()
                            .toDate()
                            .formatDateRelativeToToday(),
                    commentCount = pr.totalCommentsCount ?: pr.comments.totalCount,
                )
            }
            return null
        }
    }

private fun SearchThingsQuery.Node.asUser() = this.userFields
