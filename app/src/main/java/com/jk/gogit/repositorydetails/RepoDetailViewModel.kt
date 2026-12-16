package com.jk.gogit.repositorydetails

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hoppers.GetRepoDetailsQuery
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.extensions.printifyMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RepoDetailViewModel(
    private val repoDetailExecutor: RepoDetailExecutor,
    private val dispatchers: DispatcherProvider,
    private val login: String,
    private val repo: String,
    private var path: String,
) : ViewModel() {
    private val _userListStateFlow = MutableStateFlow<UiState<Any>>(UiState.Empty)
    val userListStateFlow = _userListStateFlow.asStateFlow()

    private val initialBranch =
        path
            .substringBefore(":", "")
            .takeIf { it.isNotBlank() && it != "HEAD" && it != "null" }
            .orEmpty()
    private val _selectedBranchStateFlow = MutableStateFlow(initialBranch)
    val selectedBranchStateFlow = _selectedBranchStateFlow.asStateFlow()

    init {
        setState(MainState.FeedEvent)
    }

    fun refresh() {
        setState(MainState.RefreshEvent)
    }

    fun switchBranch(branch: String) {
        if (branch.isBlank() || branch == _selectedBranchStateFlow.value) return
        _selectedBranchStateFlow.value = branch
        path = "$branch:README.md"
        setState(MainState.RefreshEvent)
    }

    private fun setState(mainState: MainState) {
        viewModelScope.launch(dispatchers.main) {
            when (mainState) {
                is MainState.FeedEvent -> {
                    flow {
                        emit(UiState.Loading)
                        val result =
                            repoDetailExecutor.execute(
                                page = 1,
                                perPage = 10,
                                user = login,
                                repo = repo,
                                path = path,
                            )

                        emit(UiState.Content(result))
                    }.catch {
                        emit(UiState.Error(it.printifyMessage()))
                    }.flowOn(dispatchers.main)
                        .collect {
                            _userListStateFlow.value = it
                            val content = (it as? UiState.Content<*>)?.data as? GetRepoDetailsQuery.Repository
                            if (_selectedBranchStateFlow.value.isBlank() && content != null) {
                                _selectedBranchStateFlow.value = content.defaultBranchRef?.name.orEmpty()
                            }
                        }
                }

                is MainState.RefreshEvent -> {
                    if (_userListStateFlow.value !is UiState.Content<*>) {
                        setState(MainState.FeedEvent)
                        return@launch
                    }
                    runCatching {
                        withContext(dispatchers.io) {
                            repoDetailExecutor.execute(
                                page = 1,
                                perPage = 10,
                                user = login,
                                repo = repo,
                                path = path,
                            )
                        }
                    }.onSuccess { result ->
                        _userListStateFlow.value = UiState.Content(result)
                    }
                }
            }
        }
    }

    sealed class MainState {
        object FeedEvent : MainState()

        object RefreshEvent : MainState()
    }
}
