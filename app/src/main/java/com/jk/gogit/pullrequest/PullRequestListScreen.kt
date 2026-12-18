package com.jk.gogit.pullrequest

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import com.jk.gogit.R
import com.jk.gogit.UiState
import com.jk.gogit.components.DropdownMenuItemContent
import com.jk.gogit.components.GoGitSnackbarVisuals
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.components.localproviders.LocalSnackBarHostState
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.navigation.NavigationArgs
import com.jk.gogit.ui.theme.GoGitTheme
import com.jk.gogit.ui.theme.primerColors
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun PullRequestListScreen(
    owner: String = "",
    repoName: String = "",
    isPullRequest: Boolean = true,
    currentBackStackEntry: NavBackStackEntry? = null,
    onNeedsParentRefresh: () -> Unit = {},
) {
    val navController = LocalNavController.current
    val currentSavedState = currentBackStackEntry?.savedStateHandle

    val viewModel =
        koinViewModel<PullRequestListViewModel>(
            parameters = { parametersOf(owner, repoName, isPullRequest) },
        )

    val listState by viewModel.listStateFlow.collectAsState()
    val hasIssuesEnabled by viewModel.hasIssuesEnabledFlow.collectAsState()
    val isRefreshing by viewModel.isRefreshingFlow.collectAsState()
    val refreshError by viewModel.refreshErrorFlow.collectAsState()
    val snackbarHostState = LocalSnackBarHostState.current

    val needsRefreshFlow = currentSavedState?.getStateFlow(NavigationArgs.NEEDS_REFRESH, false)
    val needsRefresh by (
        needsRefreshFlow?.collectAsState() ?: remember { mutableStateOf(false) }
    )

    LaunchedEffect(needsRefresh) {
        if (needsRefresh) {
            currentSavedState?.set(NavigationArgs.NEEDS_REFRESH, false)
            onNeedsParentRefresh()
            viewModel.refresh()
        }
    }

    LaunchedEffect(refreshError) {
        val message = refreshError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(GoGitSnackbarVisuals.Error(message))
        viewModel.clearRefreshError()
    }

    val titleLabel = if (isPullRequest) "Pull Requests" else "Issues"

    Page(
        title = {
            Column {
                Text(
                    text = titleLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (owner.isNotBlank() && repoName.isNotBlank()) {
                    Text(
                        text = "$owner/$repoName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        menuItems =
            buildList {
                if (owner.isNotBlank() && repoName.isNotBlank() && (isPullRequest || hasIssuesEnabled)) {
                    add(
                        DropdownMenuItemContent {
                            IconButton(
                                onClick = {
                                    navController.navigate(
                                        if (isPullRequest) {
                                            AppRoute.CreatePullRequest(
                                                owner = owner,
                                                repoName = repoName,
                                            )
                                        } else {
                                            AppRoute.CreateIssue(
                                                owner = owner,
                                                repoName = repoName,
                                            )
                                        },
                                    )
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = if (isPullRequest) "New pull request" else "New issue",
                                )
                            }
                        },
                    )
                }
                add(
                    DropdownMenuItemContent {
                        IconButton(
                            onClick = { viewModel.refresh() },
                            enabled = !isRefreshing,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh",
                            )
                        }
                    },
                )
            },
    ) {
        when (val result = listState) {
            is UiState.Loading -> CircularProgressIndicator()

            is UiState.Error ->
                OfflineError(
                    message = result.message,
                    retryHandler = { viewModel.loadItems() },
                )

            is UiState.Empty -> Unit

            is UiState.Content<*> -> {
                @Suppress("UNCHECKED_CAST")
                val items = result.data as List<PullRequestListItemUiModel>
                var selectedFilter by rememberSaveable(owner, repoName, isPullRequest) {
                    mutableStateOf(IssuePrStateFilter.ALL)
                }
                val openCount = remember(items) { items.count { it.state == IssuePrState.OPEN } }
                val closedCount = remember(items) { items.count { it.state != IssuePrState.OPEN } }
                val filteredItems =
                    remember(items, selectedFilter) {
                        when (selectedFilter) {
                            IssuePrStateFilter.ALL -> items
                            IssuePrStateFilter.OPEN -> items.filter { it.state == IssuePrState.OPEN }
                            IssuePrStateFilter.CLOSED -> items.filter { it.state != IssuePrState.OPEN }
                        }
                    }

                Column(modifier = Modifier.fillMaxSize()) {
                    if (isRefreshing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (items.isNotEmpty()) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FilterChip(
                                selected = selectedFilter == IssuePrStateFilter.ALL,
                                onClick = { selectedFilter = IssuePrStateFilter.ALL },
                                label = { Text("All (${items.size})") },
                            )
                            FilterChip(
                                selected = selectedFilter == IssuePrStateFilter.OPEN,
                                onClick = { selectedFilter = IssuePrStateFilter.OPEN },
                                label = { Text("Open ($openCount)") },
                            )
                            FilterChip(
                                selected = selectedFilter == IssuePrStateFilter.CLOSED,
                                onClick = { selectedFilter = IssuePrStateFilter.CLOSED },
                                label = { Text("Closed ($closedCount)") },
                            )
                        }
                        HorizontalDivider()
                    }
                    if (filteredItems.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                val emptyLabel =
                                    if (!isPullRequest && !hasIssuesEnabled) {
                                        "Issues are disabled for this repository"
                                    } else {
                                        when (selectedFilter) {
                                            IssuePrStateFilter.ALL -> "No $titleLabel found"
                                            IssuePrStateFilter.OPEN -> "No open ${titleLabel.lowercase()} found"
                                            IssuePrStateFilter.CLOSED -> "No closed ${titleLabel.lowercase()} found"
                                        }
                                    }
                                Text(emptyLabel)
                                if (selectedFilter == IssuePrStateFilter.ALL &&
                                    owner.isNotBlank() &&
                                    repoName.isNotBlank() &&
                                    (isPullRequest || hasIssuesEnabled)
                                ) {
                                    FilledTonalButton(
                                        onClick = {
                                            navController.navigate(
                                                if (isPullRequest) {
                                                    AppRoute.CreatePullRequest(
                                                        owner = owner,
                                                        repoName = repoName,
                                                    )
                                                } else {
                                                    AppRoute.CreateIssue(
                                                        owner = owner,
                                                        repoName = repoName,
                                                    )
                                                },
                                            )
                                        },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(if (isPullRequest) "New pull request" else "New issue")
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 16.dp),
                        ) {
                            itemsIndexed(
                                items = filteredItems,
                                key = { _, item -> "${item.isPullRequest}-${item.number}" },
                            ) { index, item ->
                                if (index > 0) {
                                    HorizontalDivider()
                                }
                                PullRequestListRow(
                                    item = item,
                                    onClick = {
                                        if (owner.isNotBlank() && repoName.isNotBlank()) {
                                            navController.navigate(
                                                AppRoute.IssuePrDetail(
                                                    owner = owner,
                                                    repoName = repoName,
                                                    number = item.number,
                                                    isPullRequest = item.isPullRequest,
                                                ),
                                            )
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PullRequestListRow(
    item: PullRequestListItemUiModel,
    onClick: () -> Unit,
) {
    val imageVector =
        ImageVector.vectorResource(
            if (item.isPullRequest) {
                when (item.state) {
                    IssuePrState.OPEN -> R.drawable.git_pull_request_merge
                    IssuePrState.CLOSED -> R.drawable.git_pull_request_closed_svgrepo_com
                    IssuePrState.MERGED -> R.drawable.git_pull_request_svgrepo_com
                }
            } else {
                if (item.state == IssuePrState.OPEN) {
                    R.drawable.issue_opened_16
                } else {
                    R.drawable.issue_closed_svgrepo_com
                }
            },
        )
    val primerColors = MaterialTheme.primerColors
    val tint =
        if (item.isPullRequest) {
            when (item.state) {
                IssuePrState.OPEN -> primerColors.fgOpen
                IssuePrState.MERGED -> primerColors.fgDone
                IssuePrState.CLOSED -> primerColors.fgClosed
            }
        } else if (item.state == IssuePrState.OPEN) {
            primerColors.fgOpen
        } else {
            primerColors.fgDone
        }

    val author = item.authorLogin.ifBlank { "unknown" }
    val subtitle =
        when (item.state) {
            IssuePrState.OPEN -> "#${item.number} opened ${item.createdAt} by $author"
            IssuePrState.CLOSED -> "#${item.number} by $author · Closed (${item.createdAt})"
            IssuePrState.MERGED -> {
                val merger = item.mergedByLogin?.takeIf { it.isNotBlank() } ?: author
                "#${item.number} merged by $merger · ${item.createdAt}"
            }
        }

    PullRequestItem(
        title = item.title,
        body = item.body,
        message = "${item.state.name} $subtitle",
        isDraft = item.isDraft && item.state == IssuePrState.OPEN,
        commentsCount = item.commentsCount,
        tint = tint,
        imageVector = imageVector,
        onClick = onClick,
    )
}

@Composable
fun PullRequestItem(
    title: String,
    body: String,
    message: String,
    tint: Color,
    imageVector: ImageVector,
    isDraft: Boolean = false,
    commentsCount: Int = 0,
    onClick: () -> Unit = {},
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = imageVector,
            tint = tint,
            contentDescription = null,
            modifier =
                Modifier
                    .padding(top = 2.dp)
                    .size(16.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title.trim(),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f),
                )
                if (isDraft) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text(
                            text = "Draft",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                if (commentsCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "$commentsCount comments",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = commentsCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (body.isNotBlank()) {
                Text(
                    text = body.trim(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = message,
                overflow = TextOverflow.Ellipsis,
                maxLines = 1,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PullRequestListRowPreview() {
    GoGitTheme {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            PullRequestListRow(
                item =
                    PullRequestListItemUiModel(
                        number = 38,
                        title = "feat: Add PR changed files and unified diff viewer",
                        body = "Implements changed files screen using Ktor REST API.",
                        state = IssuePrState.MERGED,
                        isPullRequest = true,
                        createdAt = "Yesterday",
                        authorLogin = "jk2pr",
                        mergedByLogin = "jk2pr",
                        commentsCount = 4,
                    ),
                onClick = {},
            )
            HorizontalDivider()
            PullRequestListRow(
                item =
                    PullRequestListItemUiModel(
                        number = 39,
                        title = "WIP: Add PR reviews and reviewers section",
                        body = "",
                        state = IssuePrState.OPEN,
                        isPullRequest = true,
                        createdAt = "2 hours ago",
                        authorLogin = "jk2pr",
                        isDraft = true,
                        commentsCount = 1,
                    ),
                onClick = {},
            )
            HorizontalDivider()
            PullRequestListRow(
                item =
                    PullRequestListItemUiModel(
                        number = 12,
                        title = "Fix inverted open/closed issue icon tint",
                        body = "Open issues should render green and closed issues purple.",
                        state = IssuePrState.OPEN,
                        isPullRequest = false,
                        createdAt = "3 days ago",
                        authorLogin = "jk2pr",
                        commentsCount = 2,
                    ),
                onClick = {},
            )
        }
    }
}

private enum class IssuePrStateFilter {
    ALL,
    OPEN,
    CLOSED,
}
