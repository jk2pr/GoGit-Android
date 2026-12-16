package com.jk.gogit.repositorydetails

import com.apollographql.apollo.ApolloClient
import com.hoppers.GetRepoDetailsQuery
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
            val branchRef =
                formattedPath
                    .substringBefore(":", "HEAD")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?: "HEAD"

            val repoResponse =
                client
                    .query(
                        GetRepoDetailsQuery(
                            owner_name = user,
                            repoName = repo,
                            path = formattedPath,
                            branchRef = branchRef,
                        ),
                    ).execute()
            repoResponse.exception?.let { throw it }
            var repositoryData = repoResponse.data?.repository

            if (repositoryData != null && repositoryData.readme == null && formattedPath.endsWith("README.md")) {
                val fallbackPath = formattedPath.replace("README.md", "readme.md")
                val fallbackResponse =
                    client
                        .query(
                            GetRepoDetailsQuery(
                                owner_name = user,
                                repoName = repo,
                                path = fallbackPath,
                                branchRef = branchRef,
                            ),
                        ).execute()
                fallbackResponse.exception?.let { throw it }
                val fallbackData = fallbackResponse.data?.repository
                if (fallbackData?.readme != null) {
                    repositoryData = repositoryData.copy(readme = fallbackData.readme)
                }
            }

            return repositoryData ?: throw IllegalStateException("Unable to fetch repository details for $user/$repo")
        }
    }
