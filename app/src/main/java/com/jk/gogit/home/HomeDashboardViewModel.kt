package com.jk.gogit.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.extensions.printifyMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HomeDashboardViewModel(
    private val dataSource: HomeDashboardDataSource,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {
    private val _dashboardStateFlow =
        MutableStateFlow<UiState<HomeDashboardUiModel>>(UiState.Loading)
    val dashboardStateFlow = _dashboardStateFlow.asStateFlow()

    private val _isRefreshingFlow = MutableStateFlow(false)
    val isRefreshingFlow = _isRefreshingFlow.asStateFlow()

    private val _refreshErrorFlow = MutableStateFlow<String?>(null)
    val refreshErrorFlow = _refreshErrorFlow.asStateFlow()

    init {
        loadDashboard()
    }

    fun loadDashboard() {
        viewModelScope.launch(dispatchers.main) {
            _dashboardStateFlow.value = UiState.Loading
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchDashboard()
                }
            }.onSuccess { dashboard ->
                _dashboardStateFlow.value = UiState.Content(dashboard)
            }.onFailure { error ->
                _dashboardStateFlow.value = UiState.Error(error.printifyMessage())
            }
        }
    }

    fun refresh() {
        if (_dashboardStateFlow.value !is UiState.Content<*>) {
            loadDashboard()
            return
        }
        if (_isRefreshingFlow.value) return

        viewModelScope.launch(dispatchers.main) {
            _isRefreshingFlow.value = true
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchDashboard()
                }
            }.onSuccess { dashboard ->
                _dashboardStateFlow.value = UiState.Content(dashboard)
            }.onFailure { error ->
                _refreshErrorFlow.value = error.printifyMessage()
            }
            _isRefreshingFlow.value = false
        }
    }

    fun retry() {
        loadDashboard()
    }

    fun clearRefreshError() {
        _refreshErrorFlow.value = null
    }
}
