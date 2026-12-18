package com.jk.gogit.repositorydetails.tree

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jk.gogit.DispatcherProvider
import com.jk.gogit.UiState
import com.jk.gogit.extensions.printifyMessage
import com.jk.gogit.navigation.CachedFileContent
import com.jk.gogit.navigation.FileContentCache
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FileContentViewModel(
    private val dataSource: FileContentDataSource,
    private val dispatchers: DispatcherProvider,
    private val owner: String?,
    private val repo: String?,
    private val refPath: String,
    private val fileName: String,
    private val contentKey: String,
) : ViewModel() {
    private val _stateFlow = MutableStateFlow<UiState<CachedFileContent>>(UiState.Empty)
    val stateFlow = _stateFlow.asStateFlow()

    init {
        loadContent()
    }

    fun retry() {
        loadContent(forceRefresh = true)
    }

    private fun loadContent(forceRefresh: Boolean = false) {
        if (!forceRefresh && contentKey.isNotBlank()) {
            val cached = FileContentCache.getEntry(contentKey)
            if (cached != null) {
                _stateFlow.value = UiState.Content(cached)
                return
            }
        }

        val targetOwner = owner?.takeIf { it.isNotBlank() }
        val targetRepo = repo?.takeIf { it.isNotBlank() }
        if (targetOwner == null || targetRepo == null || fileName.isBlank()) {
            _stateFlow.value =
                UiState.Content(
                    CachedFileContent(
                        text = null,
                        isBinary = null,
                        isTruncated = false,
                        byteSize = null,
                        entryType = "blob",
                    ),
                )
            return
        }

        viewModelScope.launch {
            _stateFlow.value = UiState.Loading
            runCatching {
                withContext(dispatchers.io) {
                    dataSource.fetchBlob(
                        owner = targetOwner,
                        repo = targetRepo,
                        ref = buildGitBlobRef(refPath = refPath, fileName = fileName),
                    )
                }
            }.onSuccess { loaded ->
                _stateFlow.value = UiState.Content(loaded)
            }.onFailure { error ->
                _stateFlow.value = UiState.Error(error.printifyMessage())
            }
        }
    }
}
