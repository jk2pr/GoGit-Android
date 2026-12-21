package com.jk.gogit.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.DynamicFeed
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.navigation.NavBackStackEntry
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.hoppers.networkmodule.AuthManager
import com.hoppers.networkmodule.LogoutReason
import com.jk.gogit.R
import com.jk.gogit.UiState
import com.jk.gogit.components.DropdownMenuItemContent
import com.jk.gogit.components.GoGitSnackbarVisuals
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.SignOutConfirmationDialog
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.components.localproviders.LocalSnackBarHostState
import com.jk.gogit.extensions.formatNumber
import com.jk.gogit.extensions.toColor
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.navigation.NavigationArgs
import com.jk.gogit.notifications.FcmTokenRegistrar
import com.jk.gogit.pullrequest.PrCheckStatus
import com.jk.gogit.review.InAppReviewCoordinator
import com.jk.gogit.ui.theme.GoGitTheme
import com.jk.gogit.ui.theme.primerColors
import io.ktor.client.HttpClient
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun HomeScreen(currentBackStackEntry: NavBackStackEntry? = null) {
    val activity = LocalActivity.current
    val navController = LocalNavController.current
    val snackbarHostState = LocalSnackBarHostState.current
    val viewModel = koinViewModel<HomeDashboardViewModel>()
    val reviewCoordinator = koinInject<InAppReviewCoordinator>()

    val storedLogin = AuthManager.getLogin().orEmpty()
    val storedAvatarUrl = AuthManager.getAvatarUrl()

    val dashboardState by viewModel.dashboardStateFlow.collectAsState()
    val isRefreshing by viewModel.isRefreshingFlow.collectAsState()
    val refreshError by viewModel.refreshErrorFlow.collectAsState()

    val currentSavedState = currentBackStackEntry?.savedStateHandle
    val needsRefreshFlow = currentSavedState?.getStateFlow(NavigationArgs.NEEDS_REFRESH, false)
    val needsRefresh by (
        needsRefreshFlow?.collectAsState() ?: remember { mutableStateOf(false) }
    )

    LaunchedEffect(needsRefresh) {
        if (needsRefresh) {
            currentSavedState?.set(NavigationArgs.NEEDS_REFRESH, false)
            viewModel.refresh()
        }
    }

    LaunchedEffect(refreshError) {
        val message = refreshError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(GoGitSnackbarVisuals.Error(message))
        viewModel.clearRefreshError()
    }

    val isDashboardLoaded = dashboardState is UiState.Content<*>
    LaunchedEffect(isDashboardLoaded, activity) {
        if (isDashboardLoaded && activity != null) {
            reviewCoordinator.recordEngagementAndPromptIfEligible(activity)
        }
    }

    val loadedDashboard =
        (dashboardState as? UiState.Content<*>)?.data as? HomeDashboardUiModel
    val resolvedLogin = loadedDashboard?.viewerLogin?.ifBlank { storedLogin } ?: storedLogin
    val resolvedAvatarUrl =
        loadedDashboard?.viewerAvatarUrl?.ifBlank { storedAvatarUrl } ?: storedAvatarUrl

    val httpClient = koinInject<HttpClient>()
    val context = LocalContext.current

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val permissionLauncher =
            rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
                onResult = { isGranted ->
                    Log.d("HomeScreen", "Notification permission granted: $isGranted")
                },
            )
        LaunchedEffect(Unit) {
            val permissionCheck =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                )
            if (permissionCheck != PackageManager.PERMISSION_GRANTED) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(resolvedLogin) {
        if (resolvedLogin.isNotBlank()) {
            FcmTokenRegistrar.registerToken(httpClient, resolvedLogin)
        }
    }

    var showAccountMenu by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

    if (showSignOutDialog) {
        SignOutConfirmationDialog(
            login = resolvedLogin,
            onConfirm = {
                showSignOutDialog = false
                AuthManager.logout(LogoutReason.USER_REQUESTED)
            },
            onDismiss = { showSignOutDialog = false },
        )
    }

    Page(
        title = { Text(stringResource(id = R.string.app_name)) },
        showNavigationIcon = false,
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
                    IconButton(
                        onClick = { navController.navigate(AppRoute.Search) },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                        )
                    }
                    IconButton(
                        onClick = { navController.navigate(AppRoute.Notifications) },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = "Notifications",
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showAccountMenu = true },
                        ) {
                            val imagePainter =
                                rememberAsyncImagePainter(
                                    model =
                                        ImageRequest
                                            .Builder(LocalContext.current)
                                            .data(resolvedAvatarUrl)
                                            .placeholder(R.drawable.face_24dp_fill0_wght400_grad0_opsz24)
                                            .error(R.drawable.face_24dp_fill0_wght400_grad0_opsz24)
                                            .crossfade(enable = true)
                                            .build(),
                                    contentScale = ContentScale.Crop,
                                )
                            Image(
                                contentDescription = "Account menu",
                                modifier =
                                    Modifier
                                        .clip(CircleShape)
                                        .size(26.dp),
                                painter = imagePainter,
                            )
                        }
                        DropdownMenu(
                            expanded = showAccountMenu,
                            onDismissRequest = { showAccountMenu = false },
                        ) {
                            if (resolvedLogin.isNotBlank()) {
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = "Your profile",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Text(
                                                text = "@$resolvedLogin",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Person,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        showAccountMenu = false
                                        navController.navigate(
                                            AppRoute.UserProfile(login = resolvedLogin),
                                        )
                                    },
                                )
                                HorizontalDivider()
                            }
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "Sign out",
                                        color = MaterialTheme.primerColors.fgClosed,
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = null,
                                        tint = MaterialTheme.primerColors.fgClosed,
                                    )
                                },
                                onClick = {
                                    showAccountMenu = false
                                    showSignOutDialog = true
                                },
                            )
                        }
                    }
                },
            ),
    ) {
        when (val result = dashboardState) {
            is UiState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.size(48.dp))
            }

            is UiState.Error -> {
                OfflineError(
                    message = result.message,
                    retryHandler = { viewModel.retry() },
                )
            }

            is UiState.Empty -> Unit

            is UiState.Content<*> -> {
                val dashboard = result.data as HomeDashboardUiModel
                Column(modifier = Modifier.fillMaxSize()) {
                    if (isRefreshing) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    HomeDashboardContent(
                        dashboard = dashboard,
                        onOpenMyIssues = {
                            navController.navigate(
                                AppRoute.MyWorkList(
                                    isPullRequest = false,
                                    initialFilter = MyWorkFilter.ALL.name,
                                ),
                            )
                        },
                        onOpenMyPullRequests = { initialFilter ->
                            navController.navigate(
                                AppRoute.MyWorkList(
                                    isPullRequest = true,
                                    initialFilter = initialFilter.name,
                                ),
                            )
                        },
                        onOpenRepositories = {
                            navController.navigate(AppRoute.RepoList(login = dashboard.viewerLogin))
                        },
                        onOpenStarred = {
                            navController.navigate(
                                AppRoute.RepoList(
                                    login = dashboard.viewerLogin,
                                    isStarred = true,
                                ),
                            )
                        },
                        onAttentionItemClick = { item ->
                            navController.navigate(
                                AppRoute.IssuePrDetail(
                                    owner = item.owner,
                                    repoName = item.repoName,
                                    number = item.number,
                                    isPullRequest = item.isPullRequest,
                                ),
                            )
                        },
                        onRecentRepoClick = { repo ->
                            navController.navigate(
                                AppRoute.RepoDetail(
                                    owner = repo.owner,
                                    repoName = repo.name,
                                ),
                            )
                        },
                        onOpenFollowingActivity = {
                            navController.navigate(AppRoute.ActivityFeed)
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun HomeDashboardContent(
    dashboard: HomeDashboardUiModel,
    onOpenMyIssues: () -> Unit,
    onOpenMyPullRequests: (MyWorkFilter) -> Unit,
    onOpenRepositories: () -> Unit,
    onOpenStarred: () -> Unit,
    onAttentionItemClick: (HomeAttentionItem) -> Unit,
    onRecentRepoClick: (HomeRecentRepoItem) -> Unit,
    onOpenFollowingActivity: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier =
            modifier
                .fillMaxSize()
                .navigationBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "my-work-section") {
            MyWorkSection(
                summary = dashboard.workSummary,
                onOpenMyIssues = onOpenMyIssues,
                onOpenMyPullRequests = { onOpenMyPullRequests(MyWorkFilter.ALL) },
                onOpenRepositories = onOpenRepositories,
                onOpenStarred = onOpenStarred,
            )
        }

        item(key = "attention-section") {
            val viewAllFilter =
                if (dashboard.workSummary.reviewRequestedCount > 0) {
                    MyWorkFilter.REVIEW_REQUESTED
                } else {
                    MyWorkFilter.ALL
                }
            NeedsAttentionSection(
                items = dashboard.attentionItems,
                onViewAll = { onOpenMyPullRequests(viewAllFilter) },
                onItemClick = onAttentionItemClick,
            )
        }

        if (dashboard.recentRepositories.isNotEmpty()) {
            item(key = "recent-repos-section") {
                RecentRepositoriesSection(
                    repos = dashboard.recentRepositories,
                    onViewAll = onOpenRepositories,
                    onRepoClick = onRecentRepoClick,
                )
            }
        }

        item(key = "following-activity-section") {
            FollowingActivityEntryCard(onClick = onOpenFollowingActivity)
        }
    }
}

@Composable
private fun MyWorkSection(
    summary: HomeWorkSummary,
    onOpenMyIssues: () -> Unit,
    onOpenMyPullRequests: () -> Unit,
    onOpenRepositories: () -> Unit,
    onOpenStarred: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "My Work",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        val primerColors = MaterialTheme.primerColors
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            MyWorkShortcutRow(
                icon = ImageVector.vectorResource(R.drawable.issue_opened_16),
                iconTint = primerColors.fgOpen,
                label = "Issues",
                subtitle = "Open issues involving you",
                count = summary.openIssuesCount,
                onClick = onOpenMyIssues,
            )
            HorizontalDivider()
            MyWorkShortcutRow(
                icon = ImageVector.vectorResource(R.drawable.git_pull_request_merge),
                iconTint = primerColors.fgDone,
                label = "Pull Requests",
                subtitle =
                    if (summary.reviewRequestedCount > 0) {
                        "${summary.reviewRequestedCount} awaiting your review"
                    } else {
                        "Open PRs involving you"
                    },
                count = summary.openPullRequestsCount,
                onClick = onOpenMyPullRequests,
            )
            HorizontalDivider()
            MyWorkShortcutRow(
                icon = ImageVector.vectorResource(R.drawable.git_repository_line_1),
                iconTint = primerColors.fgAccent,
                label = "Repositories",
                subtitle = "Your repositories",
                count = summary.repositoriesCount,
                onClick = onOpenRepositories,
            )
            HorizontalDivider()
            MyWorkShortcutRow(
                icon = ImageVector.vectorResource(R.drawable.baseline_star_24),
                iconTint = primerColors.star,
                label = "Starred",
                subtitle = "Saved repositories",
                count = summary.starredCount,
                onClick = onOpenStarred,
            )
        }
    }
}

@Composable
private fun MyWorkShortcutRow(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    subtitle: String,
    count: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = count.formatNumber(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun NeedsAttentionSection(
    items: List<HomeAttentionItem>,
    onViewAll: () -> Unit,
    onItemClick: (HomeAttentionItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Needs Your Attention",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(
                onClick = onViewAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text("View all")
            }
        }

        if (items.isEmpty()) {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "All caught up",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "No open reviews, pull requests, or issues need your attention.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                items.forEachIndexed { index, item ->
                    if (index > 0) {
                        HorizontalDivider()
                    }
                    HomeAttentionRow(
                        item = item,
                        onClick = { onItemClick(item) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeAttentionRow(
    item: HomeAttentionItem,
    onClick: () -> Unit,
) {
    val iconRes =
        if (item.isPullRequest) {
            R.drawable.git_pull_request_merge
        } else {
            R.drawable.issue_opened_16
        }
    val primerColors = MaterialTheme.primerColors
    val iconTint =
        when (item.kind) {
            HomeAttentionKind.REVIEW_REQUESTED -> primerColors.fgAccent
            HomeAttentionKind.READY_TO_MERGE -> primerColors.fgOpen
            HomeAttentionKind.CHANGES_REQUESTED -> primerColors.fgClosed
            HomeAttentionKind.OPEN_PR,
            HomeAttentionKind.OPEN_ISSUE,
            -> primerColors.fgOpen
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
                AttentionStatusBadge(item = item)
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
private fun AttentionStatusBadge(item: HomeAttentionItem) {
    val primerColors = MaterialTheme.primerColors
    val containerColor: Color
    val contentColor: Color
    when {
        item.isPullRequest && item.isDraft -> {
            containerColor = primerColors.bgNeutralMuted
            contentColor = primerColors.fgMuted
        }
        item.kind == HomeAttentionKind.REVIEW_REQUESTED -> {
            containerColor = primerColors.bgAccentMuted
            contentColor = primerColors.fgAccent
        }
        item.kind == HomeAttentionKind.READY_TO_MERGE -> {
            containerColor = primerColors.bgOpenMuted
            contentColor = primerColors.fgOpen
        }
        item.kind == HomeAttentionKind.CHANGES_REQUESTED -> {
            containerColor = primerColors.bgClosedMuted
            contentColor = primerColors.fgClosed
        }
        else -> {
            containerColor = primerColors.bgNeutralMuted
            contentColor = MaterialTheme.colorScheme.onSurface
        }
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = item.statusBadge,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun RecentRepositoriesSection(
    repos: List<HomeRecentRepoItem>,
    onViewAll: () -> Unit,
    onRepoClick: (HomeRecentRepoItem) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Recent Repositories",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(
                onClick = onViewAll,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text("All repos")
            }
        }
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            repos.forEachIndexed { index, repo ->
                if (index > 0) {
                    HorizontalDivider()
                }
                RecentRepositoryRow(
                    repo = repo,
                    onClick = { onRepoClick(repo) },
                )
            }
        }
    }
}

@Composable
private fun RecentRepositoryRow(
    repo: HomeRecentRepoItem,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = repo.nameWithOwner,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (repo.isPrivate) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(4.dp),
                    ) {
                        Text(
                            text = "Private",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!repo.primaryLanguageName.isNullOrBlank()) {
                    val dotColor =
                        runCatching {
                            repo.primaryLanguageColor?.toColor()
                        }.getOrNull() ?: MaterialTheme.colorScheme.primary
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier =
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                        )
                        Text(
                            text = repo.primaryLanguageName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (repo.openPullRequestsCount > 0) {
                    val prText =
                        if (repo.openPullRequestsCount == 1) {
                            "1 open PR"
                        } else {
                            "${repo.openPullRequestsCount} open PRs"
                        }
                    Text(
                        text = prText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Text(
                    text = repo.updatedAt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun FollowingActivityEntryCard(onClick: () -> Unit) {
    OutlinedCard(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.DynamicFeed,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Following Activity",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "Stars, forks, and releases from people you follow",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(
    name = "Dark",
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
    showBackground = true,
)
@Composable
private fun HomeDashboardContentPreview() {
    GoGitTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            HomeDashboardContent(
                dashboard =
                    HomeDashboardUiModel(
                        viewerLogin = "jk2pr",
                        viewerAvatarUrl = "",
                        workSummary =
                            HomeWorkSummary(
                                openIssuesCount = 4,
                                openPullRequestsCount = 3,
                                reviewRequestedCount = 2,
                                repositoriesCount = 42,
                                starredCount = 18,
                            ),
                        attentionItems =
                            listOf(
                                HomeAttentionItem(
                                    owner = "jk2pr",
                                    repoName = "GoGit-Android",
                                    nameWithOwner = "jk2pr/GoGit-Android",
                                    number = 49,
                                    title = "feat: Replace passive home feed with actionable dashboard",
                                    isPullRequest = true,
                                    kind = HomeAttentionKind.REVIEW_REQUESTED,
                                    authorLogin = "octocat",
                                    updatedAt = "12 minutes ago",
                                    commentsCount = 3,
                                    checkStatus = PrCheckStatus.PASSED,
                                ),
                                HomeAttentionItem(
                                    owner = "jk2pr",
                                    repoName = "GoGit-Android",
                                    nameWithOwner = "jk2pr/GoGit-Android",
                                    number = 46,
                                    title = "fix: Handle offline retry on commit list screen",
                                    isPullRequest = true,
                                    kind = HomeAttentionKind.READY_TO_MERGE,
                                    authorLogin = "jk2pr",
                                    updatedAt = "Yesterday",
                                    commentsCount = 1,
                                    checkStatus = PrCheckStatus.PASSED,
                                ),
                                HomeAttentionItem(
                                    owner = "jk2pr",
                                    repoName = "GoGit-Android",
                                    nameWithOwner = "jk2pr/GoGit-Android",
                                    number = 31,
                                    title = "Add cross-repository issues and PRs inbox",
                                    isPullRequest = false,
                                    kind = HomeAttentionKind.OPEN_ISSUE,
                                    authorLogin = "jk2pr",
                                    updatedAt = "2 days ago",
                                    commentsCount = 2,
                                ),
                            ),
                        recentRepositories =
                            listOf(
                                HomeRecentRepoItem(
                                    owner = "jk2pr",
                                    name = "GoGit-Android",
                                    nameWithOwner = "jk2pr/GoGit-Android",
                                    isPrivate = false,
                                    primaryLanguageName = "Kotlin",
                                    primaryLanguageColor = "#A97BFF",
                                    stargazerCount = 12,
                                    openPullRequestsCount = 2,
                                    updatedAt = "12 minutes ago",
                                ),
                                HomeRecentRepoItem(
                                    owner = "jk2pr",
                                    name = "network-kmp",
                                    nameWithOwner = "jk2pr/network-kmp",
                                    isPrivate = true,
                                    primaryLanguageName = "Kotlin",
                                    primaryLanguageColor = "#A97BFF",
                                    stargazerCount = 3,
                                    openPullRequestsCount = 0,
                                    updatedAt = "3 days ago",
                                ),
                            ),
                    ),
                onOpenMyIssues = {},
                onOpenMyPullRequests = {},
                onOpenRepositories = {},
                onOpenStarred = {},
                onAttentionItemClick = {},
                onRecentRepoClick = {},
                onOpenFollowingActivity = {},
            )
        }
    }
}
