package com.jk.gogit.pullrequest

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.extensions.printifyMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class IssuePrDetailViewModel(
    private val dataSource: IssuePrDetailDataSource,
    private val dispatchers: DispatcherProvider,
    private val owner: String,
    private val repo: String,
    private val number: Int,
    private val isPullRequest: Boolean,
) : ViewModel() {
    private val _detailStateFlow = MutableStateFlow<UiState<IssuePrDetailUiModel>>(UiState.Loading)
    val detailStateFlow = _detailStateFlow.asStateFlow()

    private val _actionStateFlow = MutableStateFlow<IssuePrActionState>(IssuePrActionState.Idle)
    val actionStateFlow = _actionStateFlow.asStateFlow()

    private val _mutationCountFlow = MutableStateFlow(0)
    val mutationCountFlow = _mutationCountFlow.asStateFlow()

    private val _createdBranchFlow = MutableStateFlow<LinkedBranchItem?>(null)
    val createdBranchFlow = _createdBranchFlow.asStateFlow()

    private val _commitsStateFlow = MutableStateFlow<UiState<PrCommitsUiModel>>(UiState.Loading)
    val commitsStateFlow = _commitsStateFlow.asStateFlow()

    private val _commitsPaginationErrorFlow = MutableStateFlow<String?>(null)
    val commitsPaginationErrorFlow = _commitsPaginationErrorFlow.asStateFlow()

    private var hasRequestedCommits = false

    init {
        loadDetail()
    }

    fun loadDetail() {
        viewModelScope.launch(dispatchers.main) {
            _detailStateFlow.value = UiState.Loading
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchDetail(
                        owner = owner,
                        repo = repo,
                        number = number,
                        isPullRequest = isPullRequest,
                    )
                }
            }.onSuccess { detail ->
                _detailStateFlow.value = UiState.Content(detail)
                if (detail.isPullRequest && hasRequestedCommits) {
                    loadCommits(forceRefresh = true)
                }
            }.onFailure { error ->
                _detailStateFlow.value = UiState.Error(error.printifyMessage())
            }
        }
    }

    fun ensureCommitsLoaded() {
        val effectiveIsPr =
            (_detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel>)?.data?.isPullRequest
                ?: isPullRequest
        if (!effectiveIsPr || hasRequestedCommits) return
        loadCommits(forceRefresh = true)
    }

    fun loadCommits(forceRefresh: Boolean = true) {
        val effectiveIsPr =
            (_detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel>)?.data?.isPullRequest
                ?: isPullRequest
        if (!effectiveIsPr) return
        if (!forceRefresh && _commitsStateFlow.value is UiState.Content<*>) return
        hasRequestedCommits = true
        viewModelScope.launch(dispatchers.main) {
            _commitsStateFlow.value = UiState.Loading
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchPullRequestCommits(
                        owner = owner,
                        repo = repo,
                        number = number,
                    )
                }
            }.onSuccess { page ->
                if (page.commits.isEmpty()) {
                    _commitsStateFlow.value = UiState.Empty
                } else {
                    _commitsStateFlow.value =
                        UiState.Content(
                            PrCommitsUiModel(
                                totalCount = page.totalCount,
                                commits = page.commits,
                                hasNextPage = page.hasNextPage,
                                endCursor = page.endCursor,
                            ),
                        )
                }
            }.onFailure { error ->
                _commitsStateFlow.value = UiState.Error(error.printifyMessage())
            }
        }
    }

    fun loadMoreCommits() {
        val current = (_commitsStateFlow.value as? UiState.Content<PrCommitsUiModel>)?.data ?: return
        val cursor = current.endCursor
        if (!current.hasNextPage || cursor.isNullOrBlank() || current.isLoadingMore) return

        viewModelScope.launch(dispatchers.main) {
            _commitsStateFlow.value = UiState.Content(current.copy(isLoadingMore = true))
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchPullRequestCommits(
                        owner = owner,
                        repo = repo,
                        number = number,
                        after = cursor,
                    )
                }
            }.onSuccess { page ->
                val existingShas = current.commits.mapTo(HashSet()) { it.oid }
                val newCommits = page.commits.filter { it.oid !in existingShas }
                _commitsStateFlow.value =
                    UiState.Content(
                        PrCommitsUiModel(
                            totalCount = maxOf(current.totalCount, page.totalCount),
                            commits = current.commits + newCommits,
                            hasNextPage = page.hasNextPage,
                            endCursor = page.endCursor,
                            isLoadingMore = false,
                        ),
                    )
            }.onFailure { error ->
                _commitsStateFlow.value = UiState.Content(current.copy(isLoadingMore = false))
                _commitsPaginationErrorFlow.value = error.printifyMessage()
            }
        }
    }

    fun clearCommitsPaginationError() {
        _commitsPaginationErrorFlow.value = null
    }

    fun addComment(rawBody: String) {
        val body = rawBody.trim()
        if (body.isEmpty()) return
        val currentContent = _detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel> ?: return
        val currentDetail = currentContent.data

        if (isActionInFlight()) return

        viewModelScope.launch(dispatchers.main) {
            _actionStateFlow.value = IssuePrActionState.SubmittingComment
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.addComment(subjectId = currentDetail.id, body = body)
                }
            }.onSuccess { newComment ->
                if (newComment != null) {
                    val latest =
                        (_detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel>)?.data
                            ?: currentDetail
                    _detailStateFlow.value =
                        UiState.Content(
                            latest.copy(comments = latest.comments + newComment),
                        )
                } else {
                    loadDetail()
                }
                _mutationCountFlow.value += 1
                _actionStateFlow.value = IssuePrActionState.Idle
            }.onFailure { error ->
                _actionStateFlow.value = IssuePrActionState.Error(error.printifyMessage())
            }
        }
    }

    fun toggleState() {
        val currentContent = _detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel> ?: return
        val currentDetail = currentContent.data
        val shouldClose = currentDetail.state == IssuePrState.OPEN

        if (shouldClose && !currentDetail.viewerCanClose) return
        if (!shouldClose && !currentDetail.viewerCanReopen) return
        if (isActionInFlight()) return

        viewModelScope.launch(dispatchers.main) {
            _actionStateFlow.value = IssuePrActionState.TogglingState
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.setClosed(
                        subjectId = currentDetail.id,
                        isPullRequest = currentDetail.isPullRequest,
                        close = shouldClose,
                    )
                }
            }.onSuccess { updated ->
                val latest =
                    (_detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel>)?.data
                        ?: currentDetail
                _detailStateFlow.value =
                    UiState.Content(
                        latest.copy(
                            state = updated.state,
                            viewerCanClose = updated.viewerCanClose,
                            viewerCanReopen = updated.viewerCanReopen,
                        ),
                    )
                _mutationCountFlow.value += 1
                _actionStateFlow.value = IssuePrActionState.Idle
            }.onFailure { error ->
                _actionStateFlow.value = IssuePrActionState.Error(error.printifyMessage())
            }
        }
    }

    fun mergePullRequest(method: PrMergeMethod) {
        val currentContent = _detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel> ?: return
        val currentDetail = currentContent.data

        if (!currentDetail.isPullRequest ||
            currentDetail.state != IssuePrState.OPEN ||
            currentDetail.isDraft ||
            !currentDetail.viewerCanMerge ||
            currentDetail.mergeable != PrMergeableState.MERGEABLE ||
            method !in currentDetail.allowedMergeMethods ||
            isActionInFlight()
        ) {
            return
        }

        viewModelScope.launch(dispatchers.main) {
            _actionStateFlow.value = IssuePrActionState.Merging
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.mergePullRequest(
                        pullRequestId = currentDetail.id,
                        method = method,
                    )
                }
            }.onSuccess { merged ->
                val latest =
                    (_detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel>)?.data
                        ?: currentDetail
                _detailStateFlow.value =
                    UiState.Content(
                        latest.copy(
                            state = merged.state,
                            mergedByLogin = merged.mergedByLogin,
                            mergedAt = merged.mergedAt,
                            viewerCanClose = merged.viewerCanClose,
                            viewerCanReopen = merged.viewerCanReopen,
                        ),
                    )
                _mutationCountFlow.value += 1
                _actionStateFlow.value = IssuePrActionState.Idle
            }.onFailure { error ->
                _actionStateFlow.value = IssuePrActionState.Error(error.printifyMessage())
            }
        }
    }

    fun submitReview(
        event: PrReviewEvent,
        rawBody: String,
    ) {
        val body = rawBody.trim()
        val currentContent = _detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel> ?: return
        val currentDetail = currentContent.data

        if (!currentDetail.isPullRequest ||
            currentDetail.state != IssuePrState.OPEN ||
            (event != PrReviewEvent.COMMENT && currentDetail.viewerDidAuthor) ||
            (event.requiresBody && body.isEmpty()) ||
            isActionInFlight()
        ) {
            return
        }

        viewModelScope.launch(dispatchers.main) {
            _actionStateFlow.value = IssuePrActionState.SubmittingReview
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.submitReview(
                        pullRequestId = currentDetail.id,
                        event = event,
                        body = body,
                    )
                }
            }.onSuccess { submittedReview ->
                val refreshed =
                    runCatching {
                        withContext(dispatchers.io) {
                            dataSource.fetchDetail(
                                owner = owner,
                                repo = repo,
                                number = number,
                                isPullRequest = isPullRequest,
                            )
                        }
                    }.getOrNull()

                if (refreshed != null) {
                    _detailStateFlow.value = UiState.Content(refreshed)
                } else {
                    val latest =
                        (_detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel>)?.data
                            ?: currentDetail
                    val updatedReviews =
                        if (submittedReview.authorLogin.isNotBlank()) {
                            latest.reviews.filterNot { it.authorLogin == submittedReview.authorLogin } +
                                submittedReview
                        } else {
                            latest.reviews + submittedReview
                        }
                    val updatedComments =
                        if (submittedReview.body.isNotBlank()) {
                            latest.comments +
                                IssuePrComment(
                                    id = "review-${submittedReview.id}",
                                    body = submittedReview.body,
                                    createdAt = submittedReview.submittedAt,
                                    authorLogin = submittedReview.authorLogin,
                                    authorAvatarUrl = submittedReview.authorAvatarUrl,
                                    badge = "Review · ${submittedReview.state.label}",
                                )
                        } else {
                            latest.comments
                        }
                    _detailStateFlow.value =
                        UiState.Content(
                            latest.copy(
                                comments = updatedComments,
                                reviews = updatedReviews,
                            ),
                        )
                }
                _mutationCountFlow.value += 1
                _actionStateFlow.value = IssuePrActionState.Idle
            }.onFailure { error ->
                _actionStateFlow.value = IssuePrActionState.Error(error.printifyMessage())
            }
        }
    }

    fun createLinkedBranch(rawBranchName: String) {
        val branchName = rawBranchName.trim()
        val currentContent = _detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel> ?: return
        val currentDetail = currentContent.data

        if (currentDetail.isPullRequest ||
            currentDetail.state != IssuePrState.OPEN ||
            !currentDetail.viewerCanCreateBranch ||
            currentDetail.repositoryId.isBlank() ||
            currentDetail.defaultBranchHeadOid.isBlank() ||
            isActionInFlight()
        ) {
            return
        }

        if (branchName.isBlank()) {
            _actionStateFlow.value = IssuePrActionState.Error("Branch name cannot be empty.")
            return
        }

        if (branchName.any { it.isWhitespace() }) {
            _actionStateFlow.value = IssuePrActionState.Error("Branch name cannot contain spaces.")
            return
        }

        viewModelScope.launch(dispatchers.main) {
            _actionStateFlow.value = IssuePrActionState.CreatingLinkedBranch
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.createLinkedBranch(
                        issueId = currentDetail.id,
                        repositoryId = currentDetail.repositoryId,
                        oid = currentDetail.defaultBranchHeadOid,
                        branchName = branchName,
                    )
                }
            }.onSuccess { createdBranch ->
                val latest =
                    (_detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel>)?.data
                        ?: currentDetail
                val updatedBranches =
                    if (latest.linkedBranches.any { it.name == createdBranch.name }) {
                        latest.linkedBranches
                    } else {
                        latest.linkedBranches + createdBranch
                    }
                _detailStateFlow.value =
                    UiState.Content(
                        latest.copy(linkedBranches = updatedBranches),
                    )
                _createdBranchFlow.value = createdBranch
                _mutationCountFlow.value += 1
                _actionStateFlow.value = IssuePrActionState.Idle
            }.onFailure { error ->
                _actionStateFlow.value = IssuePrActionState.Error(error.printifyMessage())
            }
        }
    }

    fun consumeCreatedBranch() {
        _createdBranchFlow.value = null
    }

    fun clearActionError() {
        if (_actionStateFlow.value is IssuePrActionState.Error) {
            _actionStateFlow.value = IssuePrActionState.Idle
        }
    }

    private fun isActionInFlight(): Boolean =
        _actionStateFlow.value is IssuePrActionState.SubmittingComment ||
            _actionStateFlow.value is IssuePrActionState.TogglingState ||
            _actionStateFlow.value is IssuePrActionState.Merging ||
            _actionStateFlow.value is IssuePrActionState.SubmittingReview ||
            _actionStateFlow.value is IssuePrActionState.CreatingLinkedBranch
}
