package com.jk.gogit.repositorydetails.tree

import com.apollographql.apollo.ApolloClient
import com.hoppers.GetRepositoryTreeQuery
import javax.inject.Inject

class RepoTreeExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) {
        suspend fun execute(
            user: String,
            repo: String,
            path: String,
        ): List<GetRepositoryTreeQuery.Entry> {
            val treeResponse =
                client
                    .query(GetRepositoryTreeQuery(owner = user, repo = repo, ref = path))
                    .execute()
            treeResponse.exception?.let { throw it }
            val r =
                treeResponse.data!!
                    .repository
                    ?.`object`
                    ?.onTree
                    ?.entries
                    ?.sortedByDescending { it.type }
                    .orEmpty()

            return r
        }
    }
