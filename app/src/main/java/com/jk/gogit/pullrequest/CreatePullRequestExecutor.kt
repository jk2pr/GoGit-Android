package com.jk.gogit.pullrequest

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.hoppers.CompareBranchesQuery
import com.hoppers.CreatePullRequestMutation
import com.hoppers.GetCreatePrContextQuery
import com.hoppers.RequestReviewsMutation
import com.hoppers.UpdatePullRequestMetadataMutation
import com.hoppers.fragment.CreatePrRepoFields
import com.hoppers.type.ComparisonStatus
import com.hoppers.type.RepositoryPermission
import com.jk.gogit.extensions.GitHubApiException
import com.jk.gogit.extensions.formatCalendarDate
import com.jk.gogit.extensions.formatRelativeTimestamp
import com.jk.gogit.extensions.printifyMessage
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
        reviewerUserIds: List<String> = emptyList(),
        reviewerTeamIds: List<String> = emptyList(),
        assigneeIds: List<String> = emptyList(),
        labelIds: List<String> = emptyList(),
        milestoneId: String? = null,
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

            val data = response.data
            val repository =
                data?.repository
                    ?: throw GitHubApiException(
                        response.errors?.firstOrNull()?.message
                            ?: "Unable to load repository details for $owner/$repo",
                    )

            val viewer =
                data.viewer.let {
                    CreatePrUserOption(
                        id = it.id,
                        login = it.login,
                        name = it.name.orEmpty(),
                        avatarUrl = it.avatarUrl.toString(),
                    )
                }
            val currentRepo = repository.createPrRepoFields.toRepoTarget()
            val parentRepo = repository.parent?.createPrRepoFields?.toRepoTarget()

            return CreatePrContextUiModel(
                currentRepo = currentRepo,
                parentRepo = parentRepo,
                isFork = repository.isFork && parentRepo != null,
                viewer = viewer,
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
            reviewerUserIds: List<String>,
            reviewerTeamIds: List<String>,
            assigneeIds: List<String>,
            labelIds: List<String>,
            milestoneId: String?,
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

            val warnings = mutableListOf<String>()

            if (reviewerUserIds.isNotEmpty() || reviewerTeamIds.isNotEmpty()) {
                runCatching {
                    val reviewResponse =
                        client
                            .mutation(
                                RequestReviewsMutation(
                                    pullRequestId = created.id,
                                    userIds = Optional.presentIfNotNull(reviewerUserIds.takeIf { it.isNotEmpty() }),
                                    teamIds = Optional.presentIfNotNull(reviewerTeamIds.takeIf { it.isNotEmpty() }),
                                ),
                            ).execute()
                    reviewResponse.exception?.let { throw it }
                    val errorMsg = reviewResponse.errors?.firstOrNull()?.message
                    if (reviewResponse.data?.requestReviews?.pullRequest == null && !errorMsg.isNullOrBlank()) {
                        throw GitHubApiException(errorMsg)
                    }
                }.onFailure { error ->
                    warnings.add("reviewers (${error.printifyMessage()})")
                }
            }

            if (assigneeIds.isNotEmpty() || labelIds.isNotEmpty() || !milestoneId.isNullOrBlank()) {
                runCatching {
                    val updateResponse =
                        client
                            .mutation(
                                UpdatePullRequestMetadataMutation(
                                    pullRequestId = created.id,
                                    assigneeIds = Optional.presentIfNotNull(assigneeIds.takeIf { it.isNotEmpty() }),
                                    labelIds = Optional.presentIfNotNull(labelIds.takeIf { it.isNotEmpty() }),
                                    milestoneId = Optional.presentIfNotNull(milestoneId?.takeIf { it.isNotBlank() }),
                                ),
                            ).execute()
                    updateResponse.exception?.let { throw it }
                    val errorMsg = updateResponse.errors?.firstOrNull()?.message
                    if (updateResponse.data?.updatePullRequest?.pullRequest == null && !errorMsg.isNullOrBlank()) {
                        throw GitHubApiException(errorMsg)
                    }
                }.onFailure { error ->
                    warnings.add("details (${error.printifyMessage()})")
                }
            }

            val metadataWarning =
                if (warnings.isEmpty()) {
                    null
                } else {
                    "PR #${created.number} created, but failed to apply ${warnings.joinToString(" and ")}."
                }

            return CreatedPullRequestResult(
                id = created.id,
                number = created.number,
                title = created.title,
                isDraft = created.isDraft,
                metadataWarning = metadataWarning,
            )
        }

        private fun CreatePrRepoFields.toRepoTarget(): CreatePrRepoTarget {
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

            val canManageMetadata =
                viewerPermission in
                    setOf(
                        RepositoryPermission.ADMIN,
                        RepositoryPermission.MAINTAIN,
                        RepositoryPermission.WRITE,
                        RepositoryPermission.TRIAGE,
                    )

            val users =
                assignableUsers.nodes
                    ?.mapNotNull { node ->
                        node?.let {
                            CreatePrUserOption(
                                id = it.id,
                                login = it.login,
                                name = it.name.orEmpty(),
                                avatarUrl = it.avatarUrl.toString(),
                            )
                        }
                    }.orEmpty()

            val teamOptions =
                owner.onOrganization
                    ?.teams
                    ?.nodes
                    ?.mapNotNull { node ->
                        node?.let {
                            CreatePrTeamOption(
                                id = it.id,
                                name = it.name,
                                combinedSlug = it.combinedSlug,
                                avatarUrl = it.avatarUrl?.toString().orEmpty(),
                            )
                        }
                    }.orEmpty()

            val labelOptions =
                labels
                    ?.nodes
                    ?.mapNotNull { node ->
                        node?.let {
                            CreatePrLabelOption(
                                id = it.id,
                                name = it.name,
                                colorHex = it.color,
                                description = it.description.orEmpty(),
                            )
                        }
                    }.orEmpty()

            val milestoneOptions =
                milestones
                    ?.nodes
                    ?.mapNotNull { node ->
                        node?.let {
                            CreatePrMilestoneOption(
                                id = it.id,
                                number = it.number,
                                title = it.title,
                                dueOn = formatOptionalDate(it.dueOn),
                            )
                        }
                    }.orEmpty()

            val openIssueOptions =
                issues
                    .nodes
                    ?.mapNotNull { node ->
                        node?.let {
                            CreatePrOpenIssueOption(
                                id = it.id,
                                number = it.number,
                                title = it.title,
                                authorLogin = it.author?.login.orEmpty(),
                            )
                        }
                    }.orEmpty()

            return CreatePrRepoTarget(
                id = id,
                owner = owner.login,
                name = name,
                nameWithOwner = nameWithOwner,
                defaultBranch = defaultBranch,
                branches = branchNames,
                pullRequestTemplate = template,
                canManageMetadata = canManageMetadata,
                assignableUsers = users,
                teams = teamOptions,
                labels = labelOptions,
                milestones = milestoneOptions,
                openIssues = openIssueOptions,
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

        private fun formatTimestamp(raw: Any?): String = raw.formatRelativeTimestamp()

        private fun formatOptionalDate(raw: Any?): String = raw.formatCalendarDate()
    }
