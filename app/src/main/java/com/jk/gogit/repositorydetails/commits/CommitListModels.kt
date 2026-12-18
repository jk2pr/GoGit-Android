package com.jk.gogit.repositorydetails.commits

import com.jk.gogit.pullrequest.PrCheckStatus

data class RepoCommitItem(
    val oid: String,
    val shortSha: String,
    val headline: String,
    val body: String,
    val authorName: String,
    val authorLogin: String,
    val authorAvatarUrl: String,
    val relativeDate: String,
    val dateGroupHeader: String,
    val isVerified: Boolean = false,
    val checkStatus: PrCheckStatus? = null,
    val additions: Int = 0,
    val deletions: Int = 0,
    val changedFiles: Int? = null,
)

data class RepoCommitGroup(
    val dateHeader: String,
    val commits: List<RepoCommitItem>,
)

data class RepoCommitsPage(
    val defaultBranch: String,
    val resolvedBranch: String,
    val branches: List<String>,
    val branchesTotalCount: Int,
    val totalCommitsCount: Int,
    val groups: List<RepoCommitGroup>,
    val hasNextPage: Boolean,
    val endCursor: String?,
)

data class CommitListUiModel(
    val defaultBranch: String,
    val selectedBranch: String,
    val branches: List<String>,
    val branchesTotalCount: Int,
    val totalCommitsCount: Int,
    val groups: List<RepoCommitGroup>,
    val hasNextPage: Boolean,
    val endCursor: String?,
    val isSwitchingBranch: Boolean = false,
    val isLoadingMore: Boolean = false,
)

fun groupRepoCommitsByDate(items: List<RepoCommitItem>): List<RepoCommitGroup> {
    if (items.isEmpty()) return emptyList()
    return items
        .groupBy { it.dateGroupHeader.ifBlank { "Unknown date" } }
        .map { (dateHeader, commits) ->
            RepoCommitGroup(
                dateHeader = dateHeader,
                commits = commits,
            )
        }
}
