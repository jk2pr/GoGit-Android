package com.jk.gogit.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.extensions.printifyMessage
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MyWorkListViewModel(
    private val dataSource: MyWorkListDataSource,
    private val dispatchers: DispatcherProvider,
    val isPullRequest: Boolean,
    initialFilterName: String = "",
) : ViewModel() {
    private val _selectedFilterFlow =
        MutableStateFlow(MyWorkFilter.fromNameOrDefault(initialFilterName, isPullRequest))
    val selectedFilterFlow = _selectedFilterFlow.asStateFlow()

    private val _selectedStateFlow = MutableStateFlow(MyWorkStateFilter.OPEN)
    val selectedStateFlow = _selectedStateFlow.asStateFlow()

    private val _listStateFlow =
        MutableStateFlow<UiState<MyWorkListUiModel>>(UiState.Loading)
    val listStateFlow = _listStateFlow.asStateFlow()

    private val _isRefreshingFlow = MutableStateFlow(false)
    val isRefreshingFlow = _isRefreshingFlow.asStateFlow()

    private val _refreshErrorFlow = MutableStateFlow<String?>(null)
    val refreshErrorFlow = _refreshErrorFlow.asStateFlow()

    private var activeLoadJob: Job? = null

    init {
        loadItems()
    }

    fun selectFilter(filter: MyWorkFilter) {
        if (_selectedFilterFlow.value == filter) return
        _selectedFilterFlow.value = filter
        loadItems()
    }

    fun selectStateFilter(stateFilter: MyWorkStateFilter) {
        if (_selectedStateFlow.value == stateFilter) return
        _selectedStateFlow.value = stateFilter
        loadItems()
    }

    fun loadItems() {
        activeLoadJob?.cancel()
        val filter = _selectedFilterFlow.value
        val stateFilter = _selectedStateFlow.value
        activeLoadJob =
            viewModelScope.launch(dispatchers.main) {
                _isRefreshingFlow.value = false
                _listStateFlow.value = UiState.Loading
                runCatching {
                    withContext(dispatchers.io) {
                        dataSource.fetchItems(
                            isPullRequest = isPullRequest,
                            filter = filter,
                            stateFilter = stateFilter,
                            after = null,
                        )
                    }
                }.onSuccess { page ->
                    _listStateFlow.value =
                        UiState.Content(
                            MyWorkListUiModel(
                                items = page.items,
                                totalCount = page.totalCount,
                                hasNextPage = page.hasNextPage,
                                endCursor = page.endCursor,
                            ),
                        )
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

        val filter = _selectedFilterFlow.value
        val stateFilter = _selectedStateFlow.value
        activeLoadJob?.cancel()
        activeLoadJob =
            viewModelScope.launch(dispatchers.main) {
                _isRefreshingFlow.value = true
                runCatching {
                    withContext(dispatchers.io) {
                        dataSource.fetchItems(
                            isPullRequest = isPullRequest,
                            filter = filter,
                            stateFilter = stateFilter,
                            after = null,
                        )
                    }
                }.onSuccess { page ->
                    _listStateFlow.value =
                        UiState.Content(
                            MyWorkListUiModel(
                                items = page.items,
                                totalCount = page.totalCount,
                                hasNextPage = page.hasNextPage,
                                endCursor = page.endCursor,
                            ),
                        )
                }.onFailure { error ->
                    _refreshErrorFlow.value = error.printifyMessage()
                }
                _isRefreshingFlow.value = false
            }
    }

    fun loadMore() {
        val currentState = _listStateFlow.value as? UiState.Content<*> ?: return
        val currentModel = currentState.data as? MyWorkListUiModel ?: return
        if (_isRefreshingFlow.value || currentModel.isLoadingMore || !currentModel.hasNextPage) return
        val cursor = currentModel.endCursor ?: return

        val filter = _selectedFilterFlow.value
        val stateFilter = _selectedStateFlow.value
        viewModelScope.launch(dispatchers.main) {
            _listStateFlow.value = UiState.Content(currentModel.copy(isLoadingMore = true))
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchItems(
                        isPullRequest = isPullRequest,
                        filter = filter,
                        stateFilter = stateFilter,
                        after = cursor,
                    )
                }
            }.onSuccess { page ->
                val latest =
                    (_listStateFlow.value as? UiState.Content<*>)?.data as? MyWorkListUiModel
                        ?: currentModel
                val seen = latest.items.mapTo(HashSet()) { it.uniqueKey }
                val merged = latest.items + page.items.filter { seen.add(it.uniqueKey) }
                _listStateFlow.value =
                    UiState.Content(
                        latest.copy(
                            items = merged,
                            totalCount = page.totalCount,
                            hasNextPage = page.hasNextPage,
                            endCursor = page.endCursor,
                            isLoadingMore = false,
                        ),
                    )
            }.onFailure { error ->
                val latest =
                    (_listStateFlow.value as? UiState.Content<*>)?.data as? MyWorkListUiModel
                        ?: currentModel
                _listStateFlow.value = UiState.Content(latest.copy(isLoadingMore = false))
                _refreshErrorFlow.value = error.printifyMessage()
            }
        }
    }

    fun clearRefreshError() {
        _refreshErrorFlow.value = null
    }
}
