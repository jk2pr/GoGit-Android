package com.jk.gogit.pullrequest

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.hoppers.AddCommentMutation
import com.hoppers.AddPullRequestReviewMutation
import com.hoppers.CloseIssueMutation
import com.hoppers.ClosePullRequestMutation
import com.hoppers.GetIssueDetailQuery
import com.hoppers.GetPullRequestCommitsQuery
import com.hoppers.GetPullRequestDetailQuery
import com.hoppers.MergePullRequestMutation
import com.hoppers.ReopenIssueMutation
import com.hoppers.ReopenPullRequestMutation
import com.hoppers.type.CheckConclusionState
import com.hoppers.type.CheckStatusState
import com.hoppers.type.IssueState
import com.hoppers.type.MergeableState
import com.hoppers.type.PullRequestMergeMethod
import com.hoppers.type.PullRequestReviewDecision
import com.hoppers.type.PullRequestReviewEvent
import com.hoppers.type.PullRequestReviewState
import com.hoppers.type.PullRequestState
import com.hoppers.type.RepositoryPermission
import com.hoppers.type.StatusState
import com.jk.gogit.extensions.GitHubApiException
import com.jk.gogit.extensions.formatDateGroupHeader
import com.jk.gogit.extensions.formatRelativeTimestamp
import com.jk.gogit.extensions.parseIsoTimestampMillis
import com.jk.gogit.extensions.toDate
import javax.inject.Inject

interface IssuePrDetailDataSource {
    suspend fun fetchDetail(
        owner: String,
        repo: String,
        number: Int,
        isPullRequest: Boolean,
    ): IssuePrDetailUiModel

    suspend fun addComment(
        subjectId: String,
        body: String,
    ): IssuePrComment?

    suspend fun setClosed(
        subjectId: String,
        isPullRequest: Boolean,
        close: Boolean,
    ): IssuePrStateUpdate

    suspend fun mergePullRequest(
        pullRequestId: String,
        method: PrMergeMethod,
    ): IssuePrMergeResult

    suspend fun submitReview(
        pullRequestId: String,
        event: PrReviewEvent,
        body: String,
    ): PrReviewItem

    suspend fun fetchPullRequestCommits(
        owner: String,
        repo: String,
        number: Int,
        after: String? = null,
        first: Int = 50,
    ): PrCommitsPage
}

class IssuePrDetailExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) : IssuePrDetailDataSource {
        override suspend fun fetchDetail(
            owner: String,
            repo: String,
            number: Int,
            isPullRequest: Boolean,
        ): IssuePrDetailUiModel =
            if (isPullRequest) {
                fetchPullRequestDetail(owner, repo, number)
            } else {
                fetchIssueDetail(owner, repo, number)
            }

        private suspend fun fetchIssueDetail(
            owner: String,
            repo: String,
            number: Int,
        ): IssuePrDetailUiModel {
            val response =
                client
                    .query(GetIssueDetailQuery(owner = owner, repoName = repo, number = number))
                    .execute()
            response.exception?.let { throw it }

            val issue =
                response.data?.repository?.issue
                    ?: throw IllegalStateException("Issue #$number not found in $owner/$repo")

            return IssuePrDetailUiModel(
                id = issue.id,
                number = issue.number,
                title = issue.title,
                body = issue.body,
                state =
                    when (issue.state) {
                        IssueState.OPEN -> IssuePrState.OPEN
                        else -> IssuePrState.CLOSED
                    },
                isPullRequest = false,
                createdAt = formatTimestamp(issue.createdAt),
                authorLogin = issue.author?.login.orEmpty(),
                authorAvatarUrl =
                    issue.author
                        ?.avatarUrl
                        ?.toString()
                        .orEmpty(),
                labels =
                    issue.labels
                        ?.nodes
                        ?.mapNotNull { node ->
                            node?.let { IssuePrLabel(name = it.name, colorHex = it.color) }
                        }.orEmpty(),
                comments =
                    issue.comments.nodes
                        ?.mapNotNull { node ->
                            node?.let {
                                IssuePrComment(
                                    id = it.id,
                                    body = it.body,
                                    createdAt = formatTimestamp(it.createdAt),
                                    authorLogin = it.author?.login.orEmpty(),
                                    authorAvatarUrl =
                                        it.author
                                            ?.avatarUrl
                                            ?.toString()
                                            .orEmpty(),
                                )
                            }
                        }.orEmpty(),
                viewerCanClose = issue.viewerCanClose,
                viewerCanReopen = issue.viewerCanReopen,
            )
        }

        private suspend fun fetchPullRequestDetail(
            owner: String,
            repo: String,
            number: Int,
        ): IssuePrDetailUiModel {
            val response =
                client
                    .query(GetPullRequestDetailQuery(owner = owner, repoName = repo, number = number))
                    .execute()
            response.exception?.let { throw it }

            val repository =
                response.data?.repository
                    ?: throw IllegalStateException("Repository $owner/$repo not found")
            val pr =
                repository.pullRequest
                    ?: throw IllegalStateException("Pull request #$number not found in $owner/$repo")

            val allowedMethods =
                buildList {
                    if (repository.mergeCommitAllowed) add(PrMergeMethod.MERGE)
                    if (repository.squashMergeAllowed) add(PrMergeMethod.SQUASH)
                    if (repository.rebaseMergeAllowed) add(PrMergeMethod.REBASE)
                }

            val canWrite =
                repository.viewerPermission == RepositoryPermission.ADMIN ||
                    repository.viewerPermission == RepositoryPermission.MAINTAIN ||
                    repository.viewerPermission == RepositoryPermission.WRITE

            return IssuePrDetailUiModel(
                id = pr.id,
                number = pr.number,
                title = pr.title,
                body = pr.body,
                state = pr.state.toIssuePrState(),
                isPullRequest = true,
                createdAt = formatTimestamp(pr.createdAt),
                authorLogin = pr.author?.login.orEmpty(),
                authorAvatarUrl =
                    pr.author
                        ?.avatarUrl
                        ?.toString()
                        .orEmpty(),
                labels =
                    pr.labels
                        ?.nodes
                        ?.mapNotNull { node ->
                            node?.let { IssuePrLabel(name = it.name, colorHex = it.color) }
                        }.orEmpty(),
                comments = pr.toConversationComments(),
                viewerCanClose = pr.viewerCanClose,
                viewerCanReopen = pr.viewerCanReopen,
                baseRefName = pr.baseRefName,
                headRefName = pr.headRefName,
                additions = pr.additions,
                deletions = pr.deletions,
                changedFiles = pr.changedFiles,
                commitsCount = pr.commits.totalCount,
                mergedByLogin = pr.mergedBy?.login,
                mergedAt = pr.mergedAt?.let { formatTimestamp(it) },
                isDraft = pr.isDraft,
                mergeable =
                    when (pr.mergeable) {
                        MergeableState.MERGEABLE -> PrMergeableState.MERGEABLE
                        MergeableState.CONFLICTING -> PrMergeableState.CONFLICTING
                        else -> PrMergeableState.UNKNOWN
                    },
                viewerCanMerge = canWrite,
                allowedMergeMethods = allowedMethods,
                checks =
                    pr.commits.nodes
                        ?.firstOrNull()
                        ?.commit
                        ?.statusCheckRollup
                        ?.toPrChecksRollup(),
                viewerDidAuthor = pr.viewerDidAuthor,
                reviewDecision = pr.reviewDecision?.toPrReviewDecision(),
                requestedReviewers =
                    pr.reviewRequests
                        ?.nodes
                        ?.mapNotNull { node ->
                            val asCodeOwner = node?.asCodeOwner ?: false
                            val reviewer = node?.requestedReviewer
                            reviewer?.onUser?.let {
                                PrRequestedReviewer(
                                    displayName = it.login,
                                    avatarUrl = it.avatarUrl.toString(),
                                    isTeam = false,
                                    asCodeOwner = asCodeOwner,
                                )
                            } ?: reviewer?.onTeam?.let {
                                PrRequestedReviewer(
                                    displayName = it.name,
                                    avatarUrl = it.teamAvatarUrl?.toString().orEmpty(),
                                    isTeam = true,
                                    asCodeOwner = asCodeOwner,
                                )
                            } ?: reviewer?.onBot?.let {
                                PrRequestedReviewer(
                                    displayName = it.login,
                                    avatarUrl = it.avatarUrl.toString(),
                                    isTeam = false,
                                    asCodeOwner = asCodeOwner,
                                )
                            }
                        }.orEmpty(),
                reviews = pr.toLatestReviews(),
            )
        }

        override suspend fun fetchPullRequestCommits(
            owner: String,
            repo: String,
            number: Int,
            after: String?,
            first: Int,
        ): PrCommitsPage {
            val response =
                client
                    .query(
                        GetPullRequestCommitsQuery(
                            owner = owner,
                            repoName = repo,
                            number = number,
                            first = Optional.present(first),
                            after = Optional.presentIfNotNull(after),
                        ),
                    ).execute()
            response.exception?.let { throw it }

            val pr =
                response.data?.repository?.pullRequest
                    ?: throw GitHubApiException(
                        response.errors?.firstOrNull()?.message
                            ?: "Pull request #$number not found in $owner/$repo",
                    )

            return pr.commits.toPrCommitsPage()
        }

        override suspend fun addComment(
            subjectId: String,
            body: String,
        ): IssuePrComment? {
            val response =
                client
                    .mutation(AddCommentMutation(subjectId = subjectId, body = body))
                    .execute()
            response.exception?.let { throw it }

            return response.data
                ?.addComment
                ?.commentEdge
                ?.node
                ?.let { node ->
                    IssuePrComment(
                        id = node.id,
                        body = node.body,
                        createdAt = formatTimestamp(node.createdAt),
                        authorLogin = node.author?.login.orEmpty(),
                        authorAvatarUrl =
                            node.author
                                ?.avatarUrl
                                ?.toString()
                                .orEmpty(),
                    )
                }
        }

        override suspend fun setClosed(
            subjectId: String,
            isPullRequest: Boolean,
            close: Boolean,
        ): IssuePrStateUpdate =
            if (isPullRequest) {
                if (close) {
                    val response =
                        client
                            .mutation(ClosePullRequestMutation(pullRequestId = subjectId))
                            .execute()
                    response.exception?.let { throw it }
                    val pr =
                        response.data?.closePullRequest?.pullRequest
                            ?: throw GitHubApiException(
                                response.errors?.firstOrNull()?.message ?: "Unable to close pull request",
                            )
                    IssuePrStateUpdate(
                        state = pr.state.toIssuePrState(),
                        viewerCanClose = pr.viewerCanClose,
                        viewerCanReopen = pr.viewerCanReopen,
                    )
                } else {
                    val response =
                        client
                            .mutation(ReopenPullRequestMutation(pullRequestId = subjectId))
                            .execute()
                    response.exception?.let { throw it }
                    val pr =
                        response.data?.reopenPullRequest?.pullRequest
                            ?: throw GitHubApiException(
                                response.errors?.firstOrNull()?.message ?: "Unable to reopen pull request",
                            )
                    IssuePrStateUpdate(
                        state = pr.state.toIssuePrState(),
                        viewerCanClose = pr.viewerCanClose,
                        viewerCanReopen = pr.viewerCanReopen,
                    )
                }
            } else {
                if (close) {
                    val response =
                        client
                            .mutation(CloseIssueMutation(issueId = subjectId))
                            .execute()
                    response.exception?.let { throw it }
                    val issue =
                        response.data?.closeIssue?.issue
                            ?: throw GitHubApiException(
                                response.errors?.firstOrNull()?.message ?: "Unable to close issue",
                            )
                    IssuePrStateUpdate(
                        state = issue.state.toIssuePrState(),
                        viewerCanClose = issue.viewerCanClose,
                        viewerCanReopen = issue.viewerCanReopen,
                    )
                } else {
                    val response =
                        client
                            .mutation(ReopenIssueMutation(issueId = subjectId))
                            .execute()
                    response.exception?.let { throw it }
                    val issue =
                        response.data?.reopenIssue?.issue
                            ?: throw GitHubApiException(
                                response.errors?.firstOrNull()?.message ?: "Unable to reopen issue",
                            )
                    IssuePrStateUpdate(
                        state = issue.state.toIssuePrState(),
                        viewerCanClose = issue.viewerCanClose,
                        viewerCanReopen = issue.viewerCanReopen,
                    )
                }
            }

        override suspend fun mergePullRequest(
            pullRequestId: String,
            method: PrMergeMethod,
        ): IssuePrMergeResult {
            val apolloMethod =
                when (method) {
                    PrMergeMethod.MERGE -> PullRequestMergeMethod.MERGE
                    PrMergeMethod.SQUASH -> PullRequestMergeMethod.SQUASH
                    PrMergeMethod.REBASE -> PullRequestMergeMethod.REBASE
                }
            val response =
                client
                    .mutation(
                        MergePullRequestMutation(
                            pullRequestId = pullRequestId,
                            mergeMethod = apolloMethod,
                        ),
                    ).execute()
            response.exception?.let { throw it }

            val pr =
                response.data?.mergePullRequest?.pullRequest
                    ?: throw GitHubApiException(
                        response.errors?.firstOrNull()?.message ?: "Unable to merge pull request",
                    )

            return IssuePrMergeResult(
                state = pr.state.toIssuePrState(),
                mergedByLogin = pr.mergedBy?.login,
                mergedAt = pr.mergedAt?.let { formatTimestamp(it) },
                viewerCanClose = pr.viewerCanClose,
                viewerCanReopen = pr.viewerCanReopen,
            )
        }

        override suspend fun submitReview(
            pullRequestId: String,
            event: PrReviewEvent,
            body: String,
        ): PrReviewItem {
            val apolloEvent =
                when (event) {
                    PrReviewEvent.COMMENT -> PullRequestReviewEvent.COMMENT
                    PrReviewEvent.APPROVE -> PullRequestReviewEvent.APPROVE
                    PrReviewEvent.REQUEST_CHANGES -> PullRequestReviewEvent.REQUEST_CHANGES
                }
            val response =
                client
                    .mutation(
                        AddPullRequestReviewMutation(
                            pullRequestId = pullRequestId,
                            event = apolloEvent,
                            body = Optional.presentIfNotNull(body.takeIf { it.isNotBlank() }),
                        ),
                    ).execute()
            response.exception?.let { throw it }

            val review =
                response.data?.addPullRequestReview?.pullRequestReview
                    ?: throw GitHubApiException(
                        response.errors?.firstOrNull()?.message ?: "Unable to submit pull request review",
                    )

            return PrReviewItem(
                id = review.id,
                authorLogin = review.author?.login.orEmpty(),
                authorAvatarUrl =
                    review.author
                        ?.avatarUrl
                        ?.toString()
                        .orEmpty(),
                state = review.state.toPrReviewState(),
                body = review.body,
                submittedAt = formatTimestamp(review.submittedAt ?: review.createdAt),
            )
        }

        private fun PullRequestReviewDecision.toPrReviewDecision(): PrReviewDecision? =
            when (this) {
                PullRequestReviewDecision.APPROVED -> PrReviewDecision.APPROVED
                PullRequestReviewDecision.CHANGES_REQUESTED -> PrReviewDecision.CHANGES_REQUESTED
                PullRequestReviewDecision.REVIEW_REQUIRED -> PrReviewDecision.REVIEW_REQUIRED
                else -> null
            }

        private fun IssueState.toIssuePrState(): IssuePrState =
            when (this) {
                IssueState.OPEN -> IssuePrState.OPEN
                else -> IssuePrState.CLOSED
            }

        private fun PullRequestState.toIssuePrState(): IssuePrState =
            when (this) {
                PullRequestState.OPEN -> IssuePrState.OPEN
                PullRequestState.MERGED -> IssuePrState.MERGED
                else -> IssuePrState.CLOSED
            }

        private fun formatTimestamp(raw: Any?): String = raw.formatRelativeTimestamp()
    }

private data class TimedPrComment(
    val sortKey: Long,
    val index: Int,
    val comment: IssuePrComment,
)

internal fun GetPullRequestDetailQuery.PullRequest.toConversationComments(): List<IssuePrComment> {
    val combined =
        buildList {
            comments.nodes?.forEach { node ->
                node?.let {
                    add(
                        TimedPrComment(
                            sortKey = parseIsoTimestampMillis(it.createdAt) ?: Long.MAX_VALUE,
                            index = size,
                            comment =
                                IssuePrComment(
                                    id = it.id,
                                    body = it.body,
                                    createdAt = it.createdAt.formatRelativeTimestamp(),
                                    authorLogin = it.author?.login.orEmpty(),
                                    authorAvatarUrl =
                                        it.author
                                            ?.avatarUrl
                                            ?.toString()
                                            .orEmpty(),
                                ),
                        ),
                    )
                }
            }

            reviews?.nodes?.forEach { node ->
                node
                    ?.takeIf { it.state != PullRequestReviewState.PENDING && it.body.isNotBlank() }
                    ?.let { review ->
                        val rawTimestamp = (review.submittedAt ?: review.createdAt).toString()
                        val reviewState = review.state.toPrReviewState()
                        add(
                            TimedPrComment(
                                sortKey = parseIsoTimestampMillis(rawTimestamp) ?: Long.MAX_VALUE,
                                index = size,
                                comment =
                                    IssuePrComment(
                                        id = "review-${review.id}",
                                        body = review.body,
                                        createdAt = rawTimestamp.formatRelativeTimestamp(),
                                        authorLogin = review.author?.login.orEmpty(),
                                        authorAvatarUrl =
                                            review.author
                                                ?.avatarUrl
                                                ?.toString()
                                                .orEmpty(),
                                        badge = "Review · ${reviewState.label}",
                                    ),
                            ),
                        )
                    }
            }

            reviewThreads.nodes?.forEach { thread ->
                thread?.let { reviewThread ->
                    val location =
                        formatThreadLocation(
                            path = reviewThread.path,
                            line = reviewThread.line ?: reviewThread.originalLine,
                        )
                    val badge =
                        if (reviewThread.isOutdated) {
                            "Outdated review comment"
                        } else {
                            "Review comment"
                        }
                    reviewThread.comments.nodes?.forEach { comment ->
                        comment?.let {
                            add(
                                TimedPrComment(
                                    sortKey = parseIsoTimestampMillis(it.createdAt) ?: Long.MAX_VALUE,
                                    index = size,
                                    comment =
                                        IssuePrComment(
                                            id = "thread-${it.id}",
                                            body = it.body,
                                            createdAt = it.createdAt.formatRelativeTimestamp(),
                                            authorLogin = it.author?.login.orEmpty(),
                                            authorAvatarUrl =
                                                it.author
                                                    ?.avatarUrl
                                                    ?.toString()
                                                    .orEmpty(),
                                            badge = badge,
                                            contextLabel = location,
                                        ),
                                ),
                            )
                        }
                    }
                }
            }
        }

    return combined
        .sortedWith(compareBy<TimedPrComment> { it.sortKey }.thenBy { it.index })
        .map { it.comment }
        .distinctBy { it.id }
}

internal fun GetPullRequestDetailQuery.PullRequest.toLatestReviews(): List<PrReviewItem> {
    val allReviews =
        reviews
            ?.nodes
            ?.mapNotNull { node ->
                node?.takeIf { it.state != PullRequestReviewState.PENDING }?.let {
                    val rawTimestamp = (it.submittedAt ?: it.createdAt).toString()
                    (parseIsoTimestampMillis(rawTimestamp) ?: Long.MAX_VALUE) to
                        PrReviewItem(
                            id = it.id,
                            authorLogin = it.author?.login.orEmpty(),
                            authorAvatarUrl =
                                it.author
                                    ?.avatarUrl
                                    ?.toString()
                                    .orEmpty(),
                            state = it.state.toPrReviewState(),
                            body = it.body,
                            submittedAt = rawTimestamp.formatRelativeTimestamp(),
                        )
                }
            }.orEmpty()
            .sortedBy { it.first }
            .map { it.second }

    val latestByAuthor = LinkedHashMap<String, PrReviewItem>()
    val anonymousReviews = mutableListOf<PrReviewItem>()
    allReviews.forEach { review ->
        if (review.authorLogin.isBlank()) {
            anonymousReviews.add(review)
        } else {
            latestByAuthor.remove(review.authorLogin)
            latestByAuthor[review.authorLogin] = review
        }
    }
    return anonymousReviews + latestByAuthor.values
}

private fun formatThreadLocation(
    path: String,
    line: Int?,
): String? {
    if (path.isBlank()) return null
    return if (line != null && line > 0) "$path:$line" else path
}

private fun PullRequestReviewState.toPrReviewState(): PrReviewState =
    when (this) {
        PullRequestReviewState.APPROVED -> PrReviewState.APPROVED
        PullRequestReviewState.CHANGES_REQUESTED -> PrReviewState.CHANGES_REQUESTED
        PullRequestReviewState.COMMENTED -> PrReviewState.COMMENTED
        PullRequestReviewState.DISMISSED -> PrReviewState.DISMISSED
        else -> PrReviewState.PENDING
    }

internal fun GetPullRequestDetailQuery.StatusCheckRollup.toPrChecksRollup(): PrChecksRollup? {
    val latestByKey = LinkedHashMap<CheckDedupKey, RankedCheckItem>()
    contexts.nodes
        .orEmpty()
        .forEachIndexed { index, node ->
            val candidate =
                node?.onCheckRun?.toRankedCheckItem(index)
                    ?: node?.onStatusContext?.toRankedCheckItem(index)
                    ?: return@forEachIndexed
            val existing = latestByKey[candidate.key]
            if (existing == null || candidate.isNewerThan(existing)) {
                latestByKey[candidate.key] = candidate
            }
        }

    val deduplicatedItems =
        latestByKey.values
            .map { it.item }
            .sortedBy { it.status.ordinal }

    if (deduplicatedItems.isEmpty()) return null

    val overallStatus =
        when {
            deduplicatedItems.any { it.status == PrCheckStatus.FAILED } -> PrCheckStatus.FAILED
            deduplicatedItems.any { it.status == PrCheckStatus.PENDING } -> PrCheckStatus.PENDING
            deduplicatedItems.any { it.status == PrCheckStatus.PASSED } -> PrCheckStatus.PASSED
            else -> state.toPrCheckStatus()
        }

    return PrChecksRollup(
        overallStatus = overallStatus,
        totalCount = deduplicatedItems.size,
        items = deduplicatedItems,
    )
}

private sealed interface CheckDedupKey {
    data class Run(
        val appName: String,
        val workflowId: String,
        val name: String,
    ) : CheckDedupKey

    data class Status(
        val context: String,
    ) : CheckDedupKey
}

private data class RankedCheckItem(
    val key: CheckDedupKey,
    val primaryTimestampMillis: Long,
    val secondaryTimestampMillis: Long,
    val index: Int,
    val item: PrCheckItem,
) {
    fun isNewerThan(other: RankedCheckItem): Boolean =
        when {
            primaryTimestampMillis != other.primaryTimestampMillis ->
                primaryTimestampMillis > other.primaryTimestampMillis
            secondaryTimestampMillis != other.secondaryTimestampMillis ->
                secondaryTimestampMillis > other.secondaryTimestampMillis
            else -> index > other.index
        }
}

private fun GetPullRequestDetailQuery.OnCheckRun.toRankedCheckItem(index: Int): RankedCheckItem {
    val completedMillis = parseIsoTimestampMillis(completedAt)
    val startedMillis = parseIsoTimestampMillis(startedAt)
    val suiteUpdatedMillis = parseIsoTimestampMillis(checkSuite.updatedAt)
    val suiteCreatedMillis = parseIsoTimestampMillis(checkSuite.createdAt)
    return RankedCheckItem(
        key =
            CheckDedupKey.Run(
                appName =
                    checkSuite.app
                        ?.name
                        ?.trim()
                        ?.lowercase()
                        .orEmpty(),
                workflowId =
                    checkSuite.workflowRun
                        ?.workflow
                        ?.id
                        ?.trim()
                        .orEmpty(),
                name = name.trim().lowercase(),
            ),
        primaryTimestampMillis =
            completedMillis
                ?: startedMillis
                ?: suiteUpdatedMillis
                ?: suiteCreatedMillis
                ?: 0L,
        secondaryTimestampMillis = startedMillis ?: suiteCreatedMillis ?: 0L,
        index = index,
        item =
            PrCheckItem(
                name = name,
                status = toPrCheckStatus(),
                appName = checkSuite.app?.name,
                summary = title?.takeIf { it.isNotBlank() },
                detailsUrl = (detailsUrl ?: permalink).toString(),
                isRequired = isRequired,
            ),
    )
}

private fun GetPullRequestDetailQuery.OnStatusContext.toRankedCheckItem(index: Int): RankedCheckItem {
    val createdMillis = parseIsoTimestampMillis(createdAt) ?: 0L
    return RankedCheckItem(
        key = CheckDedupKey.Status(context = context.trim().lowercase()),
        primaryTimestampMillis = createdMillis,
        secondaryTimestampMillis = createdMillis,
        index = index,
        item =
            PrCheckItem(
                name = context,
                status = state.toPrCheckStatus(),
                summary = description?.takeIf { it.isNotBlank() },
                detailsUrl = targetUrl?.toString(),
                isRequired = isRequired,
            ),
    )
}

private fun GetPullRequestDetailQuery.OnCheckRun.toPrCheckStatus(): PrCheckStatus =
    if (status != CheckStatusState.COMPLETED) {
        PrCheckStatus.PENDING
    } else {
        when (conclusion) {
            CheckConclusionState.SUCCESS -> PrCheckStatus.PASSED
            CheckConclusionState.NEUTRAL,
            CheckConclusionState.SKIPPED,
            -> PrCheckStatus.NEUTRAL

            CheckConclusionState.FAILURE,
            CheckConclusionState.TIMED_OUT,
            CheckConclusionState.CANCELLED,
            CheckConclusionState.ACTION_REQUIRED,
            CheckConclusionState.STARTUP_FAILURE,
            CheckConclusionState.STALE,
            -> PrCheckStatus.FAILED

            else -> PrCheckStatus.NEUTRAL
        }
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

internal fun GetPullRequestCommitsQuery.Commits.toPrCommitsPage(): PrCommitsPage {
    val items =
        nodes
            ?.mapNotNull { node ->
                node?.commit?.let { commit ->
                    val rawTimestamp =
                        commit.committedDate
                            .toString()
                            .ifBlank { commit.authoredDate.toString() }
                    val sha = commit.oid.toString().trim()
                    val shortSha = commit.abbreviatedOid.trim().ifBlank { sha.take(7) }
                    val user = commit.author?.user
                    val authorLogin = user?.login.orEmpty()
                    val authorDisplayName =
                        commit.author
                            ?.name
                            ?.trim()
                            ?.takeIf { it.isNotEmpty() }
                            ?: authorLogin.ifBlank { "unknown" }
                    val authorAvatarUrl =
                        (user?.avatarUrl ?: commit.author?.avatarUrl)
                            ?.toString()
                            .orEmpty()

                    PrCommitItem(
                        oid = sha,
                        shortSha = shortSha,
                        headline = commit.messageHeadline.trim(),
                        body = commit.messageBody.trim(),
                        authorLogin = authorLogin,
                        authorDisplayName = authorDisplayName,
                        authorAvatarUrl = authorAvatarUrl,
                        dateHeader =
                            runCatching { rawTimestamp.toDate().formatDateGroupHeader() }
                                .getOrDefault(rawTimestamp),
                        committedAt = rawTimestamp.formatRelativeTimestamp(),
                        committedAtMillis = parseIsoTimestampMillis(rawTimestamp),
                        additions = commit.additions,
                        deletions = commit.deletions,
                        changedFiles = commit.changedFilesIfAvailable,
                        isVerified = commit.signature?.isValid == true,
                        checkStatus =
                            commit.statusCheckRollup?.state?.let { state ->
                                when (state) {
                                    StatusState.SUCCESS -> PrCheckStatus.PASSED
                                    StatusState.PENDING,
                                    StatusState.EXPECTED,
                                    -> PrCheckStatus.PENDING

                                    StatusState.FAILURE,
                                    StatusState.ERROR,
                                    -> PrCheckStatus.FAILED

                                    else -> null
                                }
                            },
                    )
                }
            }.orEmpty()

    return PrCommitsPage(
        totalCount = totalCount,
        commits = items,
        hasNextPage = pageInfo.hasNextPage,
        endCursor = pageInfo.endCursor,
    )
}
