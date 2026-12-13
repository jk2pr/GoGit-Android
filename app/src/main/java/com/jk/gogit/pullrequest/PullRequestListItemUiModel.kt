package com.jk.gogit.pullrequest

data class PullRequestListItemUiModel(
    val number: Int,
    val title: String,
    val body: String,
    val state: IssuePrState,
    val isPullRequest: Boolean,
    val createdAt: String,
    val authorLogin: String,
    val mergedByLogin: String? = null,
    val isDraft: Boolean = false,
    val commentsCount: Int = 0,
)
