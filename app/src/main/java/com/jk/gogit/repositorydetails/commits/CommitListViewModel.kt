package com.jk.gogit.repositorydetails.commits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.extensions.printifyMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CommitListViewModel(
    private val dataSource: CommitListDataSource,
    private val dispatchers: DispatcherProvider,
    private val login: String,
    private val repo: String,
    initialBranch: String = "",
) : ViewModel() {
    private val _stateFlow = MutableStateFlow<UiState<CommitListUiModel>>(UiState.Loading)
    val stateFlow = _stateFlow.asStateFlow()

    private val _transientErrorFlow = MutableStateFlow<String?>(null)
    val transientErrorFlow = _transientErrorFlow.asStateFlow()

    private var activeBranch: String =
        initialBranch
            .trim()
            .takeIf { it.isNotBlank() && it != "null" }
            .orEmpty()

    init {
        loadCommits()
    }

    fun loadCommits() {
        viewModelScope.launch(dispatchers.main) {
            _stateFlow.value = UiState.Loading
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchCommits(
                        owner = login,
                        repo = repo,
                        branch = activeBranch,
                    )
                }
            }.onSuccess { page ->
                if (page.resolvedBranch.isNotBlank()) {
                    activeBranch = page.resolvedBranch
                }
                _stateFlow.value =
                    UiState.Content(
                        CommitListUiModel(
                            defaultBranch = page.defaultBranch,
                            selectedBranch = page.resolvedBranch,
                            branches = page.branches,
                            branchesTotalCount = page.branchesTotalCount,
                            totalCommitsCount = page.totalCommitsCount,
                            groups = page.groups,
                            hasNextPage = page.hasNextPage,
                            endCursor = page.endCursor,
                        ),
                    )
            }.onFailure { error ->
                _stateFlow.value = UiState.Error(error.printifyMessage())
            }
        }
    }

    fun refresh() {
        val current = (_stateFlow.value as? UiState.Content<CommitListUiModel>)?.data
        if (current == null) {
            loadCommits()
            return
        }
        if (current.isSwitchingBranch) return

        viewModelScope.launch(dispatchers.main) {
            _stateFlow.value = UiState.Content(current.copy(isSwitchingBranch = true))
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchCommits(
                        owner = login,
                        repo = repo,
                        branch = activeBranch,
                    )
                }
            }.onSuccess { page ->
                if (page.resolvedBranch.isNotBlank()) {
                    activeBranch = page.resolvedBranch
                }
                _stateFlow.value =
                    UiState.Content(
                        CommitListUiModel(
                            defaultBranch = page.defaultBranch,
                            selectedBranch = page.resolvedBranch,
                            branches = page.branches,
                            branchesTotalCount = page.branchesTotalCount,
                            totalCommitsCount = page.totalCommitsCount,
                            groups = page.groups,
                            hasNextPage = page.hasNextPage,
                            endCursor = page.endCursor,
                        ),
                    )
            }.onFailure { error ->
                _stateFlow.value = UiState.Content(current.copy(isSwitchingBranch = false))
                _transientErrorFlow.value = error.printifyMessage()
            }
        }
    }

    fun switchBranch(branch: String) {
        val trimmed = branch.trim()
        if (trimmed.isBlank()) return
        val current = (_stateFlow.value as? UiState.Content<CommitListUiModel>)?.data
        if (current == null) {
            activeBranch = trimmed
            loadCommits()
            return
        }
        if (trimmed == current.selectedBranch || current.isSwitchingBranch) return

        viewModelScope.launch(dispatchers.main) {
            _stateFlow.value = UiState.Content(current.copy(isSwitchingBranch = true))
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchCommits(
                        owner = login,
                        repo = repo,
                        branch = trimmed,
                    )
                }
            }.onSuccess { page ->
                activeBranch = page.resolvedBranch.ifBlank { trimmed }
                _stateFlow.value =
                    UiState.Content(
                        CommitListUiModel(
                            defaultBranch = page.defaultBranch,
                            selectedBranch = activeBranch,
                            branches = page.branches,
                            branchesTotalCount = page.branchesTotalCount,
                            totalCommitsCount = page.totalCommitsCount,
                            groups = page.groups,
                            hasNextPage = page.hasNextPage,
                            endCursor = page.endCursor,
                        ),
                    )
            }.onFailure { error ->
                _stateFlow.value = UiState.Content(current.copy(isSwitchingBranch = false))
                _transientErrorFlow.value = error.printifyMessage()
            }
        }
    }

    fun loadMore() {
        val current = (_stateFlow.value as? UiState.Content<CommitListUiModel>)?.data ?: return
        if (!current.hasNextPage || current.isLoadingMore || current.isSwitchingBranch || current.endCursor.isNullOrBlank()) {
            return
        }

        viewModelScope.launch(dispatchers.main) {
            _stateFlow.value = UiState.Content(current.copy(isLoadingMore = true))
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchCommits(
                        owner = login,
                        repo = repo,
                        branch = current.selectedBranch,
                        after = current.endCursor,
                    )
                }
            }.onSuccess { nextPage ->
                val existingCommits = current.groups.flatMap { it.commits }
                val existingOids = existingCommits.mapTo(HashSet()) { it.oid }
                val incomingCommits =
                    nextPage.groups
                        .flatMap { it.commits }
                        .filter { it.oid !in existingOids }
                val mergedGroups = groupRepoCommitsByDate(existingCommits + incomingCommits)
                _stateFlow.value =
                    UiState.Content(
                        current.copy(
                            groups = mergedGroups,
                            totalCommitsCount = maxOf(current.totalCommitsCount, nextPage.totalCommitsCount),
                            hasNextPage = nextPage.hasNextPage,
                            endCursor = nextPage.endCursor,
                            isLoadingMore = false,
                        ),
                    )
            }.onFailure { error ->
                _stateFlow.value = UiState.Content(current.copy(isLoadingMore = false))
                _transientErrorFlow.value = error.printifyMessage()
            }
        }
    }

    fun clearTransientError() {
        _transientErrorFlow.value = null
    }
}
