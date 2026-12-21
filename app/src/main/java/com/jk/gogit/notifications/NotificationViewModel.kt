package com.jk.gogit.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.extensions.printifyMessage
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.notifications.model.NotificationFilter
import com.jk.gogit.notifications.model.NotificationItem
import com.jk.gogit.notifications.services.NotificationExecutor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotificationViewModel(
    private val executor: NotificationExecutor,
    private val dispatchers: DispatcherProvider,
) : ViewModel() {
    private val _notificationsStateFlow =
        MutableStateFlow<UiState<List<NotificationItem>>>(UiState.Loading)
    val notificationsStateFlow = _notificationsStateFlow.asStateFlow()

    private val _filterStateFlow = MutableStateFlow(NotificationFilter.UNREAD)
    val filterStateFlow = _filterStateFlow.asStateFlow()

    private val _isRefreshingFlow = MutableStateFlow(false)
    val isRefreshingFlow = _isRefreshingFlow.asStateFlow()

    private val _actionMessageFlow = MutableStateFlow<String?>(null)
    val actionMessageFlow = _actionMessageFlow.asStateFlow()

    init {
        fetchNotifications()
    }

    fun updateFilter(filter: NotificationFilter) {
        _filterStateFlow.value = filter
        fetchNotifications(filter = filter)
    }

    fun fetchNotifications(
        filter: NotificationFilter = _filterStateFlow.value,
        isRefresh: Boolean = false,
    ) {
        viewModelScope.launch(dispatchers.main) {
            if (isRefresh) {
                _isRefreshingFlow.value = true
            } else {
                _notificationsStateFlow.value = UiState.Loading
            }

            val all = filter == NotificationFilter.ALL
            val participating = filter == NotificationFilter.PARTICIPATING

            runCatching {
                withContext(dispatchers.io) {
                    executor.getNotifications(all = all, participating = participating)
                }
            }.onSuccess { list ->
                _notificationsStateFlow.value =
                    if (list.isEmpty()) {
                        UiState.Empty
                    } else {
                        UiState.Content(list)
                    }
            }.onFailure { e ->
                _notificationsStateFlow.value = UiState.Error(e.printifyMessage())
            }

            _isRefreshingFlow.value = false
        }
    }

    fun markAsRead(threadId: String) {
        viewModelScope.launch(dispatchers.main) {
            val success =
                withContext(dispatchers.io) {
                    executor.markThreadAsRead(threadId)
                }
            if (success) {
                _actionMessageFlow.value = "Notification marked as read"
                // Update local list state
                val currentState = _notificationsStateFlow.value
                if (currentState is UiState.Content) {
                    val updated =
                        currentState.data.map {
                            if (it.id == threadId) it.copy(unread = false) else it
                        }
                    _notificationsStateFlow.value = UiState.Content(updated)
                }
            } else {
                _actionMessageFlow.value = "Failed to mark as read"
            }
        }
    }

    fun markAllAsRead() {
        viewModelScope.launch(dispatchers.main) {
            val success =
                withContext(dispatchers.io) {
                    executor.markAllAsRead()
                }
            if (success) {
                _actionMessageFlow.value = "All notifications marked as read"
                fetchNotifications(isRefresh = true)
            } else {
                _actionMessageFlow.value = "Failed to mark all as read"
            }
        }
    }

    fun clearActionMessage() {
        _actionMessageFlow.value = null
    }

    fun resolveRoute(item: NotificationItem): AppRoute {
        val owner = item.repoOwner
        val repo = item.repoName
        val number = item.targetNumber ?: 0

        return when (item.subject.type.lowercase()) {
            "issue" ->
                AppRoute.IssuePrDetail(
                    owner = owner,
                    repoName = repo,
                    number = number,
                    isPullRequest = false,
                )
            "pullrequest" ->
                AppRoute.IssuePrDetail(
                    owner = owner,
                    repoName = repo,
                    number = number,
                    isPullRequest = true,
                )
            "commit" ->
                AppRoute.CommitList(
                    owner = owner,
                    repoName = repo,
                )
            else ->
                AppRoute.RepoDetail(
                    owner = owner,
                    repoName = repo,
                )
        }
    }
}
