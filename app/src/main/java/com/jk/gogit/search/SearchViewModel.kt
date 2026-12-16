package com.jk.gogit.search // ViewModel file: RepoSearchViewModel.kt

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hoppers.type.SearchType
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.extensions.printifyMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SearchViewModel(
    private val searchExecutor: SearchExecutor,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {
    private val _searchQueryStateFlow = MutableStateFlow("")
    val searchQueryStateFlow = _searchQueryStateFlow.asStateFlow()

    private val _searchStateFlow = MutableStateFlow<UiState<Any>>(UiState.Empty)
    val searchStateFlow = _searchStateFlow.asStateFlow()

    private val _typeStateFlow = MutableStateFlow(SearchType.REPOSITORY)
    val typeStateFlow = _typeStateFlow.asStateFlow()

    private var searchJob: Job? = null

    fun performSearch(
        query: String = _searchQueryStateFlow.value,
        type: SearchType = _typeStateFlow.value,
        debounceMs: Long = 300L,
    ) {
        _searchQueryStateFlow.value = query
        val trimmed = query.trim()
        searchJob?.cancel()

        if (trimmed.length < 2) {
            _searchStateFlow.value = UiState.Empty
            return
        }

        searchJob =
            viewModelScope.launch(dispatchers.main) {
                if (debounceMs > 0L) {
                    delay(debounceMs)
                }
                _searchStateFlow.value = UiState.Loading
                runCatching {
                    withContext(dispatchers.io) {
                        searchExecutor.execute(user = trimmed, type = type)
                    }
                }.onSuccess { results ->
                    _searchStateFlow.value = UiState.Content(results)
                }.onFailure { e ->
                    _searchStateFlow.value = UiState.Error(e.printifyMessage())
                }
            }
    }

    fun updateType(type: SearchType) {
        _typeStateFlow.value = type
        if (_searchQueryStateFlow.value.trim().length >= 2) {
            performSearch(query = _searchQueryStateFlow.value, type = type, debounceMs = 0L)
        }
    }
}
