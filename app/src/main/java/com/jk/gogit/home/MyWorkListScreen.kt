package com.jk.gogit.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.jk.gogit.pullrequest.IssuePrState
import com.jk.gogit.pullrequest.PrCheckStatus
import com.jk.gogit.pullrequest.PrReviewDecision
import com.jk.gogit.ui.theme.GoGitTheme
import com.jk.gogit.ui.theme.primerColors
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun MyWorkListScreen(
    isPullRequest: Boolean,
    initialFilter: String = "",
    currentBackStackEntry: NavBackStackEntry? = null,
    onNeedsParentRefresh: () -> Unit = {},
) {
    val navController = LocalNavController.current
    val snackbarHostState = LocalSnackBarHostState.current
    val currentSavedState = currentBackStackEntry?.savedStateHandle

    val viewModel =
        koinViewModel<MyWorkListViewModel>(
            parameters = { parametersOf(isPullRequest, initialFilter) },
        )

    val selectedFilter by viewModel.selectedFilterFlow.collectAsState()
    val selectedState by viewModel.selectedStateFlow.collectAsState()
    val listState by viewModel.listStateFlow.collectAsState()
    val isRefreshing by viewModel.isRefreshingFlow.collectAsState()
    val refreshError by viewModel.refreshErrorFlow.collectAsState()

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

    val titleLabel = if (isPullRequest) "My Pull Requests" else "My Issues"
    val subtitleLabel =
        (listState as? UiState.Content<*>)
            ?.let { (it.data as? MyWorkListUiModel)?.totalCount }
            ?.let { count -> "${selectedState.label} · $count" }

    Page(
        title = {
            Column {
                Text(
                    text = titleLabel,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitleLabel.isNullOrBlank()) {
                    Text(
                        text = subtitleLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        menuItems =
            listOf(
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
            ),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            MyWorkFilterBar(
                isPullRequest = isPullRequest,
                selectedFilter = selectedFilter,
                selectedState = selectedState,
                onSelectFilter = { viewModel.selectFilter(it) },
                onSelectState = { viewModel.selectStateFilter(it) },
            )
            HorizontalDivider()
            if (isRefreshing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            MyWorkListContent(
                listState = listState,
                isPullRequest = isPullRequest,
                selectedFilter = selectedFilter,
                selectedState = selectedState,
                onRetry = { viewModel.loadItems() },
                onLoadMore = { viewModel.loadMore() },
                onItemClick = { item ->
                    navController.navigate(
                        AppRoute.IssuePrDetail(
                            owner = item.owner,
                            repoName = item.repoName,
                            number = item.number,
                            isPullRequest = item.isPullRequest,
                        ),
                    )
                },
            )
        }
    }
}

@Composable
private fun MyWorkFilterBar(
    isPullRequest: Boolean,
    selectedFilter: MyWorkFilter,
    selectedState: MyWorkStateFilter,
    onSelectFilter: (MyWorkFilter) -> Unit,
    onSelectState: (MyWorkStateFilter) -> Unit,
) {
    val roleFilters = remember(isPullRequest) { MyWorkFilter.filtersFor(isPullRequest) }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(
            items = MyWorkStateFilter.entries,
            key = { "state-${it.name}" },
        ) { stateOption ->
            FilterChip(
                selected = selectedState == stateOption,
                onClick = { onSelectState(stateOption) },
                label = { Text(stateOption.label) },
            )
        }
        items(
            items = roleFilters,
            key = { "role-${it.name}" },
        ) { roleFilter ->
            FilterChip(
                selected = selectedFilter == roleFilter,
                onClick = { onSelectFilter(roleFilter) },
                label = { Text(roleFilter.label) },
            )
        }
    }
}

@Composable
internal fun MyWorkListContent(
    listState: UiState<MyWorkListUiModel>,
    isPullRequest: Boolean,
    selectedFilter: MyWorkFilter,
    selectedState: MyWorkStateFilter,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onItemClick: (MyWorkListItem) -> Unit,
) {
    when (listState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }

        is UiState.Error -> {
            OfflineError(
                message = listState.message,
                retryHandler = onRetry,
            )
        }

        is UiState.Empty -> Unit

        is UiState.Content<*> -> {
            val model = listState.data as MyWorkListUiModel
            if (model.items.isEmpty()) {
                val noun = if (isPullRequest) "pull requests" else "issues"
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "No ${selectedState.label.lowercase()} $noun",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Nothing matched \"${selectedFilter.label}\" across your repositories.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                ) {
                    itemsIndexed(
                        items = model.items,
                        key = { _, item -> item.uniqueKey },
                    ) { index, item ->
                        if (index > 0) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        }
                        MyWorkListRow(
                            item = item,
                            onClick = { onItemClick(item) },
                        )
                    }
                    if (model.hasNextPage) {
                        item(key = "load-more-footer") {
                            Box(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (model.isLoadingMore) {
                                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                } else {
                                    TextButton(onClick = onLoadMore) {
                                        Text("Load more")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun MyWorkListRow(
    item: MyWorkListItem,
    onClick: () -> Unit,
) {
    val iconRes =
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
        }
    val primerColors = MaterialTheme.primerColors
    val iconTint =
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

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(iconRes),
            contentDescription = null,
            tint = iconTint,
            modifier =
                Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "${item.nameWithOwner} #${item.number}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item.checkStatus?.let { status ->
                        CheckStatusSmallIcon(status = status)
                    }
                    if (item.commentsCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = "${item.commentsCount} comments",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = item.commentsCount.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Text(
                text = item.title.trim(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MyWorkStatusBadge(item = item)
                val author = item.authorLogin.ifBlank { "unknown" }
                Text(
                    text = "by $author · ${item.updatedAt}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MyWorkStatusBadge(item: MyWorkListItem) {
    val primerColors = MaterialTheme.primerColors
    val label: String?
    val containerColor: Color
    val contentColor: Color
    when {
        item.isPullRequest && item.state == IssuePrState.OPEN && item.isDraft -> {
            label = "Draft"
            containerColor = primerColors.bgNeutralMuted
            contentColor = primerColors.fgMuted
        }
        item.reviewDecision == PrReviewDecision.APPROVED -> {
            label = "Approved"
            containerColor = primerColors.bgOpenMuted
            contentColor = primerColors.fgOpen
        }
        item.reviewDecision == PrReviewDecision.CHANGES_REQUESTED -> {
            label = "Changes requested"
            containerColor = primerColors.bgClosedMuted
            contentColor = primerColors.fgClosed
        }
        item.reviewDecision == PrReviewDecision.REVIEW_REQUIRED -> {
            label = "Review required"
            containerColor = primerColors.bgAttentionMuted
            contentColor = primerColors.fgAttention
        }
        item.state == IssuePrState.MERGED -> {
            label = "Merged"
            containerColor = primerColors.bgDoneMuted
            contentColor = primerColors.fgDone
        }
        item.state == IssuePrState.CLOSED -> {
            label = "Closed"
            if (item.isPullRequest) {
                containerColor = primerColors.bgClosedMuted
                contentColor = primerColors.fgClosed
            } else {
                containerColor = primerColors.bgDoneMuted
                contentColor = primerColors.fgDone
            }
        }
        else -> {
            label = null
            containerColor = Color.Transparent
            contentColor = Color.Transparent
        }
    }

    if (label != null) {
        Surface(
            color = containerColor,
            shape = RoundedCornerShape(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = contentColor,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
internal fun CheckStatusSmallIcon(status: PrCheckStatus) {
    val primerColors = MaterialTheme.primerColors
    when (status) {
        PrCheckStatus.PASSED ->
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Checks passed",
                tint = primerColors.fgOpen,
                modifier = Modifier.size(14.dp),
            )
        PrCheckStatus.FAILED ->
            Icon(
                imageVector = Icons.Default.Cancel,
                contentDescription = "Checks failed",
                tint = primerColors.fgClosed,
                modifier = Modifier.size(14.dp),
            )
        PrCheckStatus.PENDING ->
            Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = "Checks pending",
                tint = primerColors.fgAttention,
                modifier = Modifier.size(14.dp),
            )
        PrCheckStatus.NEUTRAL -> Unit
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(
    name = "Dark",
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
)
@Composable
private fun MyWorkListContentPreview() {
    GoGitTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column {
                MyWorkFilterBar(
                    isPullRequest = true,
                    selectedFilter = MyWorkFilter.REVIEW_REQUESTED,
                    selectedState = MyWorkStateFilter.OPEN,
                    onSelectFilter = {},
                    onSelectState = {},
                )
                HorizontalDivider()
                MyWorkListContent(
                    listState =
                        UiState.Content(
                            MyWorkListUiModel(
                                items =
                                    listOf(
                                        MyWorkListItem(
                                            owner = "jk2pr",
                                            repoName = "GoGit-Android",
                                            nameWithOwner = "jk2pr/GoGit-Android",
                                            number = 49,
                                            title = "feat: Replace passive home feed with actionable dashboard",
                                            isPullRequest = true,
                                            state = IssuePrState.OPEN,
                                            authorLogin = "jk2pr",
                                            updatedAt = "10 minutes ago",
                                            commentsCount = 3,
                                            reviewDecision = PrReviewDecision.APPROVED,
                                            checkStatus = PrCheckStatus.PASSED,
                                        ),
                                        MyWorkListItem(
                                            owner = "jk2pr",
                                            repoName = "GoGit-Android",
                                            nameWithOwner = "jk2pr/GoGit-Android",
                                            number = 47,
                                            title = "fix: Handle offline error on commit diff screen",
                                            isPullRequest = true,
                                            state = IssuePrState.OPEN,
                                            isDraft = true,
                                            authorLogin = "octocat",
                                            updatedAt = "Yesterday",
                                            commentsCount = 1,
                                            checkStatus = PrCheckStatus.PENDING,
                                        ),
                                    ),
                                totalCount = 2,
                                hasNextPage = false,
                                endCursor = null,
                            ),
                        ),
                    isPullRequest = true,
                    selectedFilter = MyWorkFilter.REVIEW_REQUESTED,
                    selectedState = MyWorkStateFilter.OPEN,
                    onRetry = {},
                    onLoadMore = {},
                    onItemClick = {},
                )
            }
        }
    }
}
