package com.jk.gogit

sealed class UiState<out T> {
    data class Content<out T>(
        val data: T,
        val tag: Long = System.currentTimeMillis(),
    ) : UiState<T>()

    data class Error(
        val message: String,
        val tag: Long = System.currentTimeMillis(),
    ) : UiState<Nothing>()

    data object Loading : UiState<Nothing>()

    data object Empty : UiState<Nothing>()
}
