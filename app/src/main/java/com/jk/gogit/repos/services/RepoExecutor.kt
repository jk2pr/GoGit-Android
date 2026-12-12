package com.jk.gogit.repos.services

import com.apollographql.apollo.ApolloClient
import com.hoppers.GetForksQuery
import com.hoppers.GetOrgReposQuery
import com.hoppers.GetUserReposQuery
import com.hoppers.GetUserStarredReposQuery
import com.hoppers.fragment.Repos
import com.jk.gogit.extensions.formatDateRelativeToToday
import com.jk.gogit.extensions.toDate
import javax.inject.Inject

class RepoExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) {
        suspend fun execute(
            user: String,
            isStarred: Boolean = false,
            isOrg: Boolean = false,
            filter: String? = null,
            repoName: String = "",
        ): List<Repos?> {
            val apolloResponse =
                if (isOrg) {
                    client.query(GetOrgReposQuery(user)).execute()
                } else if (filter == "Forks") {
                    client.query(GetForksQuery(ownerName = user, repoName = repoName)).execute()
                } else if (isStarred) {
                    client.query(GetUserStarredReposQuery(user)).execute()
                } else {
                    client.query(GetUserReposQuery(user)).execute()
                }
            apolloResponse.exception?.let { throw it }

            val response =
                when (val data = apolloResponse.data) {
                    is GetOrgReposQuery.Data ->
                        data.organization
                            ?.repositories
                            ?.nodes
                            ?.map { it?.repos as Repos }
                    is GetForksQuery.Data ->
                        data.repository
                            ?.forks
                            ?.nodes
                            ?.map { it?.repos as Repos }
                    is GetUserStarredReposQuery.Data ->
                        data.user
                            ?.starredRepositories
                            ?.nodes
                            ?.map { it?.repos as Repos }
                    is GetUserReposQuery.Data ->
                        data.user
                            ?.repositories
                            ?.nodes
                            ?.map { it?.repos as Repos }
                    else -> null
                }

            return response
                ?.map { repos ->
                    repos.copy(
                        updatedAt =
                            repos.updatedAt
                                .toString()
                                .toDate()
                                .formatDateRelativeToToday(),
                    )
                }.orEmpty()
        }
    }
