package com.jk.gogit.repositorydetails

import com.apollographql.apollo.ApolloClient
import com.hoppers.GetRepoDetailsQuery
import com.jk.gogit.extensions.formatDateRelativeToToday
import com.jk.gogit.extensions.toDate
import javax.inject.Inject

class RepoDetailExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) {
        suspend fun execute(
            user: String,
            repo: String,
            path: String,
            page: Int,
            perPage: Int,
        ): GetRepoDetailsQuery.Repository {
            val formattedPath =
                if (path.isBlank() || path == "null" || path == ":README.md" || path == "null:README.md") {
                    "HEAD:README.md"
                } else if (!path.contains(":")) {
                    "$path:README.md"
                } else {
                    path
                }

            val repoResponse =
                client
                    .query(GetRepoDetailsQuery(owner_name = user, repoName = repo, path = formattedPath))
                    .execute()
            repoResponse.exception?.let { throw it }
            var repositoryData = repoResponse.data?.repository

            if (repositoryData != null && repositoryData.readme == null && formattedPath.endsWith("README.md")) {
                val fallbackPath = formattedPath.replace("README.md", "readme.md")
                val fallbackResponse =
                    client
                        .query(GetRepoDetailsQuery(owner_name = user, repoName = repo, path = fallbackPath))
                        .execute()
                fallbackResponse.exception?.let { throw it }
                val fallbackData = fallbackResponse.data?.repository
                if (fallbackData?.readme != null) {
                    repositoryData = repositoryData.copy(readme = fallbackData.readme)
                }
            }

            val r = repositoryData ?: throw IllegalStateException("Unable to fetch repository details for $user/$repo")

            return r.run {
                val modifiedPullRequests =
                    this.pullRequests.copy(
                        pr =
                            this.pullRequests.pr?.mapNotNull { pr ->
                                pr?.copy(
                                    createdAt =
                                        pr.createdAt
                                            .toString()
                                            .toDate()
                                            .formatDateRelativeToToday(),
                                )
                            },
                    )
                this.copy(pullRequests = modifiedPullRequests)
            }
        }
    }
