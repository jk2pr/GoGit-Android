package com.jk.gogit.pullrequest

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.hoppers.CompareBranchesQuery
import com.hoppers.CreatePullRequestMutation
import com.hoppers.GetCreatePrContextQuery
import com.hoppers.type.ComparisonStatus
import com.jk.gogit.extensions.GitHubApiException
import com.jk.gogit.extensions.formatDateRelativeToToday
import com.jk.gogit.extensions.toDate
import javax.inject.Inject

interface CreatePullRequestDataSource {
    suspend fun fetchContext(
        owner: String,
        repo: String,
    ): CreatePrContextUiModel

    suspend fun compareBranches(
        baseRepo: CreatePrRepoTarget,
        baseBranch: String,
        headRepo: CreatePrRepoTarget,
        headBranch: String,
    ): BranchComparisonUiModel

    suspend fun createPullRequest(
        baseRepoId: String,
        baseBranch: String,
        headRefName: String,
        headRepoId: String?,
        title: String,
        body: String,
        isDraft: Boolean,
        maintainerCanModify: Boolean,
    ): CreatedPullRequestResult
}

class CreatePullRequestExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) : CreatePullRequestDataSource {
        override suspend fun fetchContext(
            owner: String,
            repo: String,
        ): CreatePrContextUiModel {
            val response =
                client
                    .query(GetCreatePrContextQuery(owner = owner, repo = repo))
                    .execute()
            response.exception?.let { throw it }

            val repository =
                response.data?.repository
                    ?: throw GitHubApiException(
                        response.errors?.firstOrNull()?.message
                            ?: "Unable to load repository details for $owner/$repo",
                    )

            val currentRepo = repository.toRepoTarget()
            val parentRepo = repository.parent?.toRepoTarget()

            return CreatePrContextUiModel(
                currentRepo = currentRepo,
                parentRepo = parentRepo,
                isFork = repository.isFork && parentRepo != null,
            )
        }

        override suspend fun compareBranches(
            baseRepo: CreatePrRepoTarget,
            baseBranch: String,
            headRepo: CreatePrRepoTarget,
            headBranch: String,
        ): BranchComparisonUiModel {
            val isCrossRepo = baseRepo.id != headRepo.id
            val compareRef = if (isCrossRepo) "${headRepo.owner}:$headBranch" else headBranch

            val response =
                client
                    .query(
                        CompareBranchesQuery(
                            baseOwner = baseRepo.owner,
                            baseRepo = baseRepo.name,
                            baseBranch = baseBranch,
                            compareRef = compareRef,
                            prHeadRefName = headBranch,
                        ),
                    ).execute()
            response.exception?.let { throw it }

            val repository =
                response.data?.repository
                    ?: throw GitHubApiException(
                        response.errors?.firstOrNull()?.message
                            ?: "Unable to compare $baseBranch with $compareRef",
                    )

            val existingOpenPr =
                repository.pullRequests.nodes
                    ?.firstOrNull { node ->
                        node != null &&
                            (
                                !isCrossRepo ||
                                    node.headRepository?.nameWithOwner.equals(
                                        headRepo.nameWithOwner,
                                        ignoreCase = true,
                                    )
                            )
                    }?.let { node ->
                        ExistingOpenPrUiModel(
                            number = node.number,
                            title = node.title,
                            isDraft = node.isDraft,
                            authorLogin = node.author?.login.orEmpty(),
                        )
                    }

            val compare = repository.ref?.compare
            if (compare == null) {
                val apiError = response.errors?.firstOrNull()?.message
                if (!apiError.isNullOrBlank()) {
                    throw GitHubApiException(apiError)
                }
                return BranchComparisonUiModel(
                    status = BranchComparisonStatus.IDENTICAL,
                    aheadBy = 0,
                    behindBy = 0,
                    totalCommits = 0,
                    commits = emptyList(),
                    existingOpenPr = existingOpenPr,
                )
            }

            val commits =
                compare.commits.nodes
                    ?.mapNotNull { commit ->
                        commit?.let {
                            CompareCommitUiModel(
                                abbreviatedOid = it.abbreviatedOid,
                                headline = it.messageHeadline,
                                body = it.messageBody,
                                authorLogin =
                                    it.author?.user?.login
                                        ?: it.author?.name.orEmpty(),
                                authorAvatarUrl =
                                    it.author
                                        ?.user
                                        ?.avatarUrl
                                        ?.toString()
                                        .orEmpty(),
                                authoredAt = formatTimestamp(it.authoredDate),
                            )
                        }
                    }.orEmpty()

            return BranchComparisonUiModel(
                status = compare.status.toComparisonStatus(),
                aheadBy = compare.aheadBy,
                behindBy = compare.behindBy,
                totalCommits = compare.commits.totalCount,
                commits = commits,
                existingOpenPr = existingOpenPr,
            )
        }

        override suspend fun createPullRequest(
            baseRepoId: String,
            baseBranch: String,
            headRefName: String,
            headRepoId: String?,
            title: String,
            body: String,
            isDraft: Boolean,
            maintainerCanModify: Boolean,
        ): CreatedPullRequestResult {
            val response =
                client
                    .mutation(
                        CreatePullRequestMutation(
                            repositoryId = baseRepoId,
                            baseRefName = baseBranch,
                            headRefName = headRefName,
                            headRepositoryId = Optional.presentIfNotNull(headRepoId),
                            title = title.trim(),
                            body = Optional.presentIfNotNull(body.trim().takeIf { it.isNotEmpty() }),
                            draft = Optional.present(isDraft),
                            maintainerCanModify = Optional.present(maintainerCanModify),
                        ),
                    ).execute()
            response.exception?.let { throw it }

            val created =
                response.data?.createPullRequest?.pullRequest
                    ?: throw GitHubApiException(
                        response.errors?.firstOrNull()?.message
                            ?: "Unable to create pull request",
                    )

            return CreatedPullRequestResult(
                id = created.id,
                number = created.number,
                title = created.title,
                isDraft = created.isDraft,
            )
        }

        private fun GetCreatePrContextQuery.Repository.toRepoTarget(): CreatePrRepoTarget {
            val defaultBranch = defaultBranchRef?.name.orEmpty()
            val branchNames =
                buildBranchList(
                    defaultBranch = defaultBranch,
                    rawNames = refs?.nodes?.mapNotNull { it?.name }.orEmpty(),
                )
            val template =
                pullRequestTemplates
                    ?.firstOrNull { !it.body.isNullOrBlank() }
                    ?.body
                    ?.trim()

            return CreatePrRepoTarget(
                id = id,
                owner = owner.login,
                name = name,
                nameWithOwner = nameWithOwner,
                defaultBranch = defaultBranch,
                branches = branchNames,
                pullRequestTemplate = template,
            )
        }

        private fun GetCreatePrContextQuery.Parent.toRepoTarget(): CreatePrRepoTarget {
            val defaultBranch = defaultBranchRef?.name.orEmpty()
            val branchNames =
                buildBranchList(
                    defaultBranch = defaultBranch,
                    rawNames = refs?.nodes?.mapNotNull { it?.name }.orEmpty(),
                )
            val template =
                pullRequestTemplates
                    ?.firstOrNull { !it.body.isNullOrBlank() }
                    ?.body
                    ?.trim()

            return CreatePrRepoTarget(
                id = id,
                owner = owner.login,
                name = name,
                nameWithOwner = nameWithOwner,
                defaultBranch = defaultBranch,
                branches = branchNames,
                pullRequestTemplate = template,
            )
        }

        private fun buildBranchList(
            defaultBranch: String,
            rawNames: List<String>,
        ): List<String> =
            buildList {
                if (defaultBranch.isNotBlank()) add(defaultBranch)
                rawNames.forEach { branch ->
                    if (branch.isNotBlank() && branch !in this) {
                        add(branch)
                    }
                }
            }

        private fun ComparisonStatus.toComparisonStatus(): BranchComparisonStatus =
            when (this) {
                ComparisonStatus.AHEAD -> BranchComparisonStatus.AHEAD
                ComparisonStatus.BEHIND -> BranchComparisonStatus.BEHIND
                ComparisonStatus.DIVERGED -> BranchComparisonStatus.DIVERGED
                ComparisonStatus.IDENTICAL -> BranchComparisonStatus.IDENTICAL
                else -> BranchComparisonStatus.UNKNOWN
            }

        private fun formatTimestamp(raw: Any?): String {
            val value = raw?.toString().orEmpty()
            return runCatching {
                value
                    .toDate()
                    .formatDateRelativeToToday()
            }.getOrDefault(value)
        }
    }
