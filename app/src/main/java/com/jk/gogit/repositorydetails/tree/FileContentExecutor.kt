package com.jk.gogit.repositorydetails.tree

import com.apollographql.apollo.ApolloClient
import com.hoppers.GetRepositoryBlobQuery
import com.jk.gogit.extensions.GitHubApiException
import com.jk.gogit.navigation.CachedFileContent
import javax.inject.Inject

interface FileContentDataSource {
    suspend fun fetchBlob(
        owner: String,
        repo: String,
        ref: String,
    ): CachedFileContent
}

class FileContentExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) : FileContentDataSource {
        override suspend fun fetchBlob(
            owner: String,
            repo: String,
            ref: String,
        ): CachedFileContent {
            val response =
                client
                    .query(GetRepositoryBlobQuery(owner = owner, repo = repo, ref = ref))
                    .execute()
            response.exception?.let { throw it }

            val repository = response.data?.repository
            if (repository == null) {
                val apiError = response.errors?.firstOrNull()?.message
                if (!apiError.isNullOrBlank()) {
                    throw GitHubApiException(apiError)
                }
                throw IllegalStateException("Unable to load file content for $owner/$repo")
            }

            val blob = repository.`object`?.onBlob
            return if (blob == null) {
                CachedFileContent(
                    text = null,
                    isBinary = null,
                    isTruncated = false,
                    byteSize = null,
                    entryType = "unknown",
                )
            } else {
                CachedFileContent(
                    text = blob.text,
                    isBinary = blob.isBinary,
                    isTruncated = blob.isTruncated,
                    byteSize = blob.byteSize,
                    entryType = "blob",
                )
            }
        }
    }

internal fun buildGitBlobRef(
    refPath: String,
    fileName: String,
): String {
    val cleanName = fileName.trimStart('/')
    if (refPath.isBlank()) return "HEAD:$cleanName"
    if (!refPath.contains(':')) return "$refPath:$cleanName"
    return if (refPath.endsWith(":")) {
        "$refPath$cleanName"
    } else {
        "${refPath.trimEnd('/')}/$cleanName"
    }
}
