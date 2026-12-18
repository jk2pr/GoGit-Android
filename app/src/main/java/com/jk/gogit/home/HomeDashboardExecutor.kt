package com.jk.gogit.home

import com.apollographql.apollo.ApolloClient
import com.hoppers.GetHomeDashboardQuery
import com.hoppers.fragment.HomeIssueItem
import com.hoppers.fragment.HomePrItem
import com.hoppers.type.PullRequestReviewDecision
import com.hoppers.type.StatusState
import com.jk.gogit.extensions.GitHubApiException
import com.jk.gogit.extensions.formatRelativeTimestamp
import com.jk.gogit.extensions.parseIsoTimestampMillis
import com.jk.gogit.pullrequest.PrCheckStatus
import com.jk.gogit.pullrequest.PrReviewDecision
import javax.inject.Inject

interface HomeDashboardDataSource {
    suspend fun fetchDashboard(): HomeDashboardUiModel
}

class HomeDashboardExecutor
    @Inject
    constructor(
        private val client: ApolloClient,
    ) : HomeDashboardDataSource {
        override suspend fun fetchDashboard(): HomeDashboardUiModel {
            val response =
                client
                    .query(
                        GetHomeDashboardQuery(
                            reviewRequestedQuery = REVIEW_REQUESTED_QUERY,
                            myOpenPrsQuery = MY_OPEN_PRS_QUERY,
                            myInvolvedPrsQuery = MY_INVOLVED_PRS_QUERY,
                            myOpenIssuesQuery = MY_OPEN_ISSUES_QUERY,
                        ),
                    ).execute()
            response.exception?.let { throw it }

            val data = response.data
            if (data == null) {
                val apiError = response.errors?.firstOrNull()?.message
                if (!apiError.isNullOrBlank()) {
                    throw GitHubApiException(apiError)
                }
                throw IllegalStateException("Unable to load home dashboard")
            }

            return data.toHomeDashboardUiModel()
        }

        companion object {
            const val REVIEW_REQUESTED_QUERY: String =
                "is:open is:pr review-requested:@me archived:false sort:updated-desc"
            const val MY_OPEN_PRS_QUERY: String =
                "is:open is:pr author:@me archived:false sort:updated-desc"
            const val MY_INVOLVED_PRS_QUERY: String =
                "is:open is:pr involves:@me archived:false"
            const val MY_OPEN_ISSUES_QUERY: String =
                "is:open is:issue involves:@me archived:false sort:updated-desc"
            const val MAX_ATTENTION_ITEMS: Int = 5
        }
    }

internal fun GetHomeDashboardQuery.Data.toHomeDashboardUiModel(): HomeDashboardUiModel {
    val reviewRequestedItems =
        reviewRequested.nodes
            ?.mapNotNull { node ->
                node?.onPullRequest?.homePrItem?.toHomeAttentionItem(isReviewRequested = true)
            }.orEmpty()

    val myOpenPrItems =
        myOpenPrs.nodes
            ?.mapNotNull { node ->
                node?.onPullRequest?.homePrItem?.toHomeAttentionItem(isReviewRequested = false)
            }.orEmpty()

    val myOpenIssueItems =
        myOpenIssues.nodes
            ?.mapNotNull { node ->
                node?.onIssue?.homeIssueItem?.toHomeAttentionItem()
            }.orEmpty()

    val deduplicated = LinkedHashMap<String, HomeAttentionItem>()
    for (item in reviewRequestedItems + myOpenPrItems + myOpenIssueItems) {
        val existing = deduplicated[item.uniqueKey]
        if (existing == null || item.kind.priority < existing.kind.priority) {
            deduplicated[item.uniqueKey] = item
        }
    }

    val sortedAttention =
        deduplicated.values
            .sortedWith(
                compareBy<HomeAttentionItem> { it.kind.priority }
                    .thenByDescending { it.updatedAtMillis },
            ).take(HomeDashboardExecutor.MAX_ATTENTION_ITEMS)

    val recentRepos =
        viewer.recentRepositories.nodes
            ?.mapNotNull { repo ->
                repo?.let {
                    HomeRecentRepoItem(
                        owner = it.owner.login,
                        name = it.name,
                        nameWithOwner = it.nameWithOwner,
                        isPrivate = it.isPrivate,
                        primaryLanguageName = it.primaryLanguage?.name,
                        primaryLanguageColor = it.primaryLanguage?.color,
                        stargazerCount = it.stargazerCount,
                        openPullRequestsCount = it.pullRequests.totalCount,
                        updatedAt = (it.pushedAt ?: it.updatedAt).formatRelativeTimestamp(),
                    )
                }
            }.orEmpty()

    return HomeDashboardUiModel(
        viewerLogin = viewer.login,
        viewerAvatarUrl = viewer.avatarUrl.toString(),
        workSummary =
            HomeWorkSummary(
                openIssuesCount = myOpenIssues.issueCount,
                openPullRequestsCount = myInvolvedPrs.issueCount,
                reviewRequestedCount = reviewRequested.issueCount,
                repositoriesCount = viewer.repositories.totalCount,
                starredCount = viewer.starredRepositories.totalCount,
            ),
        attentionItems = sortedAttention,
        recentRepositories = recentRepos,
    )
}

internal fun HomePrItem.toHomeAttentionItem(isReviewRequested: Boolean): HomeAttentionItem {
    val mappedReviewDecision = reviewDecision?.toPrReviewDecision()
    val mappedCheckStatus =
        commits.nodes
            ?.firstOrNull()
            ?.commit
            ?.statusCheckRollup
            ?.state
            ?.toPrCheckStatus()

    val kind =
        when {
            isReviewRequested -> HomeAttentionKind.REVIEW_REQUESTED
            !isDraft &&
                mappedReviewDecision == PrReviewDecision.APPROVED &&
                (mappedCheckStatus == null || mappedCheckStatus == PrCheckStatus.PASSED) ->
                HomeAttentionKind.READY_TO_MERGE
            mappedReviewDecision == PrReviewDecision.CHANGES_REQUESTED ||
                mappedCheckStatus == PrCheckStatus.FAILED ->
                HomeAttentionKind.CHANGES_REQUESTED
            else -> HomeAttentionKind.OPEN_PR
        }

    return HomeAttentionItem(
        owner = repository.owner.login,
        repoName = repository.name,
        nameWithOwner = repository.nameWithOwner,
        number = number,
        title = title,
        isPullRequest = true,
        isDraft = isDraft,
        kind = kind,
        authorLogin = author?.login.orEmpty(),
        updatedAt = updatedAt.formatRelativeTimestamp(),
        updatedAtMillis = parseIsoTimestampMillis(updatedAt) ?: 0L,
        commentsCount = totalCommentsCount ?: 0,
        reviewDecision = mappedReviewDecision,
        checkStatus = mappedCheckStatus,
    )
}

internal fun HomeIssueItem.toHomeAttentionItem(): HomeAttentionItem =
    HomeAttentionItem(
        owner = repository.owner.login,
        repoName = repository.name,
        nameWithOwner = repository.nameWithOwner,
        number = number,
        title = title,
        isPullRequest = false,
        isDraft = false,
        kind = HomeAttentionKind.OPEN_ISSUE,
        authorLogin = author?.login.orEmpty(),
        updatedAt = updatedAt.formatRelativeTimestamp(),
        updatedAtMillis = parseIsoTimestampMillis(updatedAt) ?: 0L,
        commentsCount = comments.totalCount,
    )

internal fun PullRequestReviewDecision.toPrReviewDecision(): PrReviewDecision? =
    when (this) {
        PullRequestReviewDecision.APPROVED -> PrReviewDecision.APPROVED
        PullRequestReviewDecision.CHANGES_REQUESTED -> PrReviewDecision.CHANGES_REQUESTED
        PullRequestReviewDecision.REVIEW_REQUIRED -> PrReviewDecision.REVIEW_REQUIRED
        else -> null
    }

internal fun StatusState.toPrCheckStatus(): PrCheckStatus? =
    when (this) {
        StatusState.SUCCESS -> PrCheckStatus.PASSED
        StatusState.FAILURE,
        StatusState.ERROR,
        -> PrCheckStatus.FAILED
        StatusState.PENDING,
        StatusState.EXPECTED,
        -> PrCheckStatus.PENDING
        else -> null
    }
