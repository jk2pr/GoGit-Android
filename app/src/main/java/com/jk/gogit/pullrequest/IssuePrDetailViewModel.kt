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
            }.onFailure { error ->
                _detailStateFlow.value = UiState.Error(error.printifyMessage())
            }
        }
    }

    fun addComment(rawBody: String) {
        val body = rawBody.trim()
        if (body.isEmpty()) return
        val currentContent = _detailStateFlow.value as? UiState.Content<IssuePrDetailUiModel> ?: return
        val currentDetail = currentContent.data

        if (_actionStateFlow.value is IssuePrActionState.SubmittingComment ||
            _actionStateFlow.value is IssuePrActionState.TogglingState
        ) {
            return
        }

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
        if (_actionStateFlow.value is IssuePrActionState.SubmittingComment ||
            _actionStateFlow.value is IssuePrActionState.TogglingState
        ) {
            return
        }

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
                _actionStateFlow.value = IssuePrActionState.Idle
            }.onFailure { error ->
                _actionStateFlow.value = IssuePrActionState.Error(error.printifyMessage())
            }
        }
    }

    fun clearActionError() {
        if (_actionStateFlow.value is IssuePrActionState.Error) {
            _actionStateFlow.value = IssuePrActionState.Idle
        }
    }
}
