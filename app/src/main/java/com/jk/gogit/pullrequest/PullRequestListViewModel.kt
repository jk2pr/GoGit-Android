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

class PullRequestListViewModel(
    private val dataSource: PullRequestListDataSource,
    private val dispatchers: DispatcherProvider,
    private val owner: String,
    private val repo: String,
    private val isPullRequest: Boolean,
) : ViewModel() {
    private val _listStateFlow =
        MutableStateFlow<UiState<List<PullRequestListItemUiModel>>>(UiState.Loading)
    val listStateFlow = _listStateFlow.asStateFlow()

    private val _hasIssuesEnabledFlow = MutableStateFlow(true)
    val hasIssuesEnabledFlow = _hasIssuesEnabledFlow.asStateFlow()

    private val _isRefreshingFlow = MutableStateFlow(false)
    val isRefreshingFlow = _isRefreshingFlow.asStateFlow()

    private val _refreshErrorFlow = MutableStateFlow<String?>(null)
    val refreshErrorFlow = _refreshErrorFlow.asStateFlow()

    init {
        loadItems()
    }

    fun loadItems() {
        viewModelScope.launch(dispatchers.main) {
            _listStateFlow.value = UiState.Loading
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchItemsWithMetadata(
                        owner = owner,
                        repo = repo,
                        isPullRequest = isPullRequest,
                    )
                }
            }.onSuccess { result ->
                _hasIssuesEnabledFlow.value = result.hasIssuesEnabled
                _listStateFlow.value = UiState.Content(result.items)
            }.onFailure { error ->
                _listStateFlow.value = UiState.Error(error.printifyMessage())
            }
        }
    }

    fun refresh() {
        if (_listStateFlow.value !is UiState.Content<*>) {
            loadItems()
            return
        }
        if (_isRefreshingFlow.value) return

        viewModelScope.launch(dispatchers.main) {
            _isRefreshingFlow.value = true
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchItemsWithMetadata(
                        owner = owner,
                        repo = repo,
                        isPullRequest = isPullRequest,
                    )
                }
            }.onSuccess { result ->
                _hasIssuesEnabledFlow.value = result.hasIssuesEnabled
                _listStateFlow.value = UiState.Content(result.items)
            }.onFailure { error ->
                _refreshErrorFlow.value = error.printifyMessage()
            }
            _isRefreshingFlow.value = false
        }
    }

    fun clearRefreshError() {
        _refreshErrorFlow.value = null
    }
}
