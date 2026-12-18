package com.jk.gogit.repositorydetails.commits

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.hoppers.GetCommitsQuery
import com.hoppers.type.StatusState
import com.jk.gogit.extensions.GitHubApiException
import com.jk.gogit.extensions.formatDateGroupHeader
import com.jk.gogit.extensions.formatRelativeTimestamp
import com.jk.gogit.extensions.toDate
import com.jk.gogit.pullrequest.PrCheckStatus
import javax.inject.Inject

interface CommitListDataSource {
    suspend fun fetchCommits(
        owner: String,
        repo: String,
        branch: String,
        after: String? = null,
        first: Int = 30,
    ): RepoCommitsPage
}

class CommitListExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) : CommitListDataSource {
        override suspend fun fetchCommits(
            owner: String,
            repo: String,
            branch: String,
            after: String?,
            first: Int,
        ): RepoCommitsPage {
            val branchRef =
                branch
                    .trim()
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?: "HEAD"

            val response =
                client
                    .query(
                        GetCommitsQuery(
                            owner = owner,
                            name = repo,
                            branchRef = branchRef,
                            first = Optional.present(first),
                            after = Optional.presentIfNotNull(after),
                        ),
                    ).execute()
            response.exception?.let { throw it }

            val repository = response.data?.repository
            if (repository == null) {
                val apiError = response.errors?.firstOrNull()?.message
                if (!apiError.isNullOrBlank()) {
                    throw GitHubApiException(apiError)
                }
                throw IllegalStateException("Unable to load commits for $owner/$repo")
            }

            return repository.toRepoCommitsPage(requestedBranch = branch)
        }
    }

internal fun GetCommitsQuery.Repository.toRepoCommitsPage(requestedBranch: String): RepoCommitsPage {
    val defaultBranch = defaultBranchRef?.name.orEmpty()
    val resolvedBranch =
        requestedBranch
            .trim()
            .takeIf { it.isNotBlank() && it != "HEAD" && it != "null" }
            ?: defaultBranch

    val branches =
        buildList {
            if (defaultBranch.isNotBlank()) add(defaultBranch)
            if (resolvedBranch.isNotBlank() && resolvedBranch != defaultBranch) add(resolvedBranch)
            refs
                ?.nodes
                .orEmpty()
                .mapNotNull { it?.name }
                .forEach { name ->
                    if (name !in this) add(name)
                }
        }

    val history = commitTarget?.onCommit?.history
    val commits =
        history
            ?.commits
            .orEmpty()
            .mapNotNull { commit ->
                commit?.toRepoCommitItem()
            }

    return RepoCommitsPage(
        defaultBranch = defaultBranch,
        resolvedBranch = resolvedBranch,
        branches = branches,
        branchesTotalCount = refs?.totalCount ?: branches.size,
        totalCommitsCount = history?.totalCount ?: commits.size,
        groups = groupRepoCommitsByDate(commits),
        hasNextPage = history?.pageInfo?.hasNextPage == true,
        endCursor = history?.pageInfo?.endCursor,
    )
}

internal fun GetCommitsQuery.Commit.toRepoCommitItem(): RepoCommitItem {
    val fullOid = oid.toString().trim()
    val shortSha = abbreviatedOid.trim().ifBlank { fullOid.take(7) }
    val headline = messageHeadline.ifBlank { message.lineSequence().firstOrNull().orEmpty() }.trim()
    val body =
        messageBody
            .trim()
            .ifBlank {
                message
                    .trim()
                    .removePrefix(headline)
                    .trim()
            }
    val rawTimestamp = committedDate.toString().ifBlank { authoredDate.toString() }
    val authorLogin =
        author
            ?.user
            ?.login
            .orEmpty()
    val authorName =
        author
            ?.name
            ?.trim()
            .orEmpty()
            .ifBlank { authorLogin }
            .ifBlank { "Unknown" }
    val authorAvatarUrl =
        author
            ?.user
            ?.avatarUrl
            ?.toString()
            .orEmpty()
            .ifBlank { author?.avatarUrl?.toString().orEmpty() }

    return RepoCommitItem(
        oid = fullOid,
        shortSha = shortSha,
        headline = headline,
        body = body,
        authorName = authorName,
        authorLogin = authorLogin,
        authorAvatarUrl = authorAvatarUrl,
        relativeDate = rawTimestamp.formatRelativeTimestamp(),
        dateGroupHeader = runCatching { rawTimestamp.toDate().formatDateGroupHeader() }.getOrDefault(rawTimestamp),
        isVerified = signature?.isValid == true,
        checkStatus = statusCheckRollup?.state?.toPrCheckStatus(),
        additions = additions,
        deletions = deletions,
        changedFiles = changedFilesIfAvailable,
    )
}

private fun StatusState.toPrCheckStatus(): PrCheckStatus =
    when (this) {
        StatusState.SUCCESS -> PrCheckStatus.PASSED
        StatusState.PENDING,
        StatusState.EXPECTED,
        -> PrCheckStatus.PENDING
        StatusState.FAILURE,
        StatusState.ERROR,
        -> PrCheckStatus.FAILED
        else -> PrCheckStatus.NEUTRAL
    }
