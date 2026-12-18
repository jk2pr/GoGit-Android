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

class PrChangedFilesViewModel(
    private val dataSource: PrChangedFilesDataSource,
    private val dispatchers: DispatcherProvider,
    private val owner: String,
    private val repo: String,
    private val number: Int,
    private val commitSha: String = "",
) : ViewModel() {
    private val _stateFlow = MutableStateFlow<UiState<PrChangedFilesUiModel>>(UiState.Loading)
    val stateFlow = _stateFlow.asStateFlow()

    private val _paginationErrorFlow = MutableStateFlow<String?>(null)
    val paginationErrorFlow = _paginationErrorFlow.asStateFlow()

    private var currentPage = 1

    init {
        loadFiles()
    }

    fun loadFiles() {
        viewModelScope.launch(dispatchers.main) {
            currentPage = 1
            _stateFlow.value = UiState.Loading
            runCatching {
                withContext(dispatchers.io) {
                    if (commitSha.isNotBlank()) {
                        dataSource.fetchCommitFiles(
                            owner = owner,
                            repo = repo,
                            commitSha = commitSha,
                        )
                    } else {
                        dataSource.fetchChangedFiles(
                            owner = owner,
                            repo = repo,
                            number = number,
                            page = 1,
                        )
                    }
                }
            }.onSuccess { pageResult ->
                if (pageResult.files.isEmpty()) {
                    _stateFlow.value = UiState.Empty
                } else {
                    _stateFlow.value =
                        UiState.Content(
                            PrChangedFilesUiModel(
                                files = pageResult.files,
                                totalAdditions = pageResult.files.sumOf { it.additions },
                                totalDeletions = pageResult.files.sumOf { it.deletions },
                                hasMore = pageResult.hasMore,
                            ),
                        )
                }
            }.onFailure { error ->
                _stateFlow.value = UiState.Error(error.printifyMessage())
            }
        }
    }

    fun loadMore() {
        val current = (_stateFlow.value as? UiState.Content<PrChangedFilesUiModel>)?.data ?: return
        if (!current.hasMore || current.isLoadingMore) return

        viewModelScope.launch(dispatchers.main) {
            _stateFlow.value = UiState.Content(current.copy(isLoadingMore = true))
            val nextPage = currentPage + 1
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchChangedFiles(
                        owner = owner,
                        repo = repo,
                        number = number,
                        page = nextPage,
                    )
                }
            }.onSuccess { pageResult ->
                currentPage = nextPage
                val existingIds = current.files.mapTo(HashSet()) { it.id }
                val newFiles = pageResult.files.filter { it.id !in existingIds }
                val combinedFiles = current.files + newFiles
                _stateFlow.value =
                    UiState.Content(
                        PrChangedFilesUiModel(
                            files = combinedFiles,
                            totalAdditions = combinedFiles.sumOf { it.additions },
                            totalDeletions = combinedFiles.sumOf { it.deletions },
                            hasMore = pageResult.hasMore,
                            isLoadingMore = false,
                        ),
                    )
            }.onFailure { error ->
                _stateFlow.value = UiState.Content(current.copy(isLoadingMore = false))
                _paginationErrorFlow.value = error.printifyMessage()
            }
        }
    }

    fun clearPaginationError() {
        _paginationErrorFlow.value = null
    }
}
