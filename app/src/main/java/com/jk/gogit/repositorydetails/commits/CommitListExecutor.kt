package com.jk.gogit.repositorydetails.commits

import com.apollographql.apollo.ApolloClient
import com.hoppers.GetCommitsQuery
import com.jk.gogit.extensions.formatDateGroupHeader
import com.jk.gogit.extensions.toDate
import javax.inject.Inject

class CommitListExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) {
        data class CommitData(
            val date: String,
            val commits: List<GetCommitsQuery.Commit?>,
        )

        suspend fun execute(
            user: String,
            repo: String,
            branch: String,
            page: Int,
            perPage: Int,
        ): List<CommitData> {
            val commitResponse =
                client
                    .query(GetCommitsQuery(owner = user, name = repo, branch = branch))
                    .execute()
            commitResponse.exception?.let { throw it }
            val r =
                commitResponse.data!!
                    .repository
                    ?.ref
                    ?.target
                    ?.onCommit
                    ?.history
                    ?.commits
                    .orEmpty()
                    .groupBy { commit ->
                        val raw = commit?.committedDate?.toString().orEmpty()
                        runCatching { raw.toDate().formatDateGroupHeader() }.getOrDefault(raw)
                    }
            return r.map {
                CommitData(
                    date = it.key,
                    commits = it.value,
                )
            }
        }
    }
