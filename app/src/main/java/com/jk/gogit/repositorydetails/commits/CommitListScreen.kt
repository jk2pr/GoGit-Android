package com.jk.gogit.repositorydetails.commits

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.hoppers.networkmodule.AuthManager
import com.jk.gogit.R
import com.jk.gogit.UiState
import com.jk.gogit.components.DropdownMenuItemContent
import com.jk.gogit.components.GoGitSnackbarVisuals
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.components.localproviders.LocalSnackBarHostState
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.pullrequest.PrCheckStatus
import com.jk.gogit.repositorydetails.BranchPickerBottomSheet
import com.jk.gogit.repositorydetails.BranchSelectorPill
import com.jk.gogit.ui.theme.GoGitTheme
import com.jk.gogit.ui.theme.primerColors
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommitListScreen(
    login: String = AuthManager.getLogin().orEmpty(),
    branchName: String = "",
    repoName: String = "",
) {
    val resolvedLogin = login.ifBlank { AuthManager.getLogin().orEmpty() }
    if (resolvedLogin.isBlank() || repoName.isBlank()) {
        Page(title = { Text(text = "Commits") }) {
            OfflineError(message = "Commits are unavailable.")
        }
        return
    }

    val navController = LocalNavController.current
    val snackbarHostState = LocalSnackBarHostState.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val viewModel =
        koinViewModel<CommitListViewModel>(
            parameters = { parametersOf(resolvedLogin, repoName, branchName) },
        )

    val state by viewModel.stateFlow.collectAsState()
    val transientError by viewModel.transientErrorFlow.collectAsState()
    val modalSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var isBranchSheetOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(transientError) {
        val message = transientError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(GoGitSnackbarVisuals.Error(message))
        viewModel.clearTransientError()
    }

    Page(
        title = {
            Column {
                Text(
                    text = "Commits",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$resolvedLogin/$repoName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        menuItems =
            listOf(
                DropdownMenuItemContent {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                        )
                    }
                },
            ),
    ) {
        when (val result = state) {
            is UiState.Loading -> CircularProgressIndicator()

            is UiState.Error ->
                OfflineError(
                    message = result.message,
                    retryHandler = { viewModel.loadCommits() },
                )

            is UiState.Empty -> Unit

            is UiState.Content<*> -> {
                val model = result.data as CommitListUiModel
                CommitListContent(
                    model = model,
                    onOpenBranchPicker = { isBranchSheetOpen = true },
                    onCommitClick = { commit ->
                        navController.navigate(
                            AppRoute.PrChangedFiles(
                                owner = resolvedLogin,
                                repoName = repoName,
                                number = 0,
                                commitSha = commit.oid,
                                commitTitle = commit.headline,
                            ),
                        )
                    },
                    onAuthorClick = { authorLogin ->
                        if (authorLogin.isNotBlank()) {
                            navController.navigate(AppRoute.UserProfile(authorLogin))
                        }
                    },
                    onCopySha = { commit ->
                        clipboardManager.setText(AnnotatedString(commit.oid))
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(
                                GoGitSnackbarVisuals.Normal("Copied SHA ${commit.shortSha}"),
                            )
                        }
                    },
                    onLoadMore = { viewModel.loadMore() },
                )

                if (isBranchSheetOpen) {
                    BranchPickerBottomSheet(
                        modalSheetState = modalSheetState,
                        defaultBranch = model.defaultBranch,
                        selectedBranch = model.selectedBranch,
                        branchNames = model.branches,
                        onDismiss = { isBranchSheetOpen = false },
                        onBranchSelected = { selected ->
                            viewModel.switchBranch(selected)
                            coroutineScope.launch { modalSheetState.hide() }.invokeOnCompletion {
                                isBranchSheetOpen = false
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CommitListContent(
    model: CommitListUiModel,
    onOpenBranchPicker: () -> Unit,
    onCommitClick: (RepoCommitItem) -> Unit,
    onAuthorClick: (String) -> Unit,
    onCopySha: (RepoCommitItem) -> Unit,
    onLoadMore: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BranchSelectorPill(
                    branchName = model.selectedBranch,
                    isDefault = model.selectedBranch.isNotBlank() && model.selectedBranch == model.defaultBranch,
                    enabled = !model.isSwitchingBranch && model.branches.isNotEmpty(),
                    modifier = Modifier.weight(1f, fill = false),
                    onClick = onOpenBranchPicker,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${model.totalCommitsCount} ${if (model.totalCommitsCount == 1) "commit" else "commits"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider()
        if (model.isSwitchingBranch) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (model.groups.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "No commits found on ${model.selectedBranch.ifBlank { "this branch" }}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(24.dp),
                )
            }
        } else {
            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
            ) {
                items(
                    items = model.groups,
                    key = { it.dateHeader },
                ) { group ->
                    CommitDateGroupCard(
                        group = group,
                        onCommitClick = onCommitClick,
                        onAuthorClick = onAuthorClick,
                        onCopySha = onCopySha,
                    )
                }

                if (model.hasNextPage) {
                    item(key = "load_more_repo_commits") {
                        OutlinedButton(
                            onClick = onLoadMore,
                            enabled = !model.isLoadingMore && !model.isSwitchingBranch,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (model.isLoadingMore) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Loading commits...")
                            } else {
                                Text("Load more commits")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommitDateGroupCard(
    group: RepoCommitGroup,
    onCommitClick: (RepoCommitItem) -> Unit,
    onAuthorClick: (String) -> Unit,
    onCopySha: (RepoCommitItem) -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(
                modifier =
                    Modifier
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.commit_svgrepo_com),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text =
                        when (group.dateHeader) {
                            "Today" -> "Commits today"
                            "Yesterday" -> "Commits yesterday"
                            else -> "Commits on ${group.dateHeader}"
                        },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            group.commits.forEachIndexed { index, commit ->
                if (index > 0) {
                    HorizontalDivider()
                }
                RepoCommitRow(
                    commit = commit,
                    onClick = { onCommitClick(commit) },
                    onAuthorClick = onAuthorClick,
                    onCopySha = { onCopySha(commit) },
                )
            }
        }
    }
}

@Composable
private fun RepoCommitRow(
    commit: RepoCommitItem,
    onClick: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onCopySha: () -> Unit,
) {
    var bodyExpanded by rememberSaveable(commit.oid) { mutableStateOf(false) }

    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = commit.headline.ifBlank { "(no commit message)" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (commit.body.isNotBlank()) {
                IconButton(
                    onClick = { bodyExpanded = !bodyExpanded },
                    modifier = Modifier.size(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription = if (bodyExpanded) "Hide commit description" else "Show commit description",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            commit.checkStatus?.let { status ->
                CommitCheckStatusIcon(
                    status = status,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }

        if (bodyExpanded && commit.body.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = commit.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(10.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier =
                    Modifier
                        .weight(1f)
                        .clickable(enabled = commit.authorLogin.isNotBlank()) {
                            onAuthorClick(commit.authorLogin)
                        },
            ) {
                if (commit.authorAvatarUrl.isNotBlank()) {
                    Image(
                        painter =
                            rememberAsyncImagePainter(
                                model =
                                    ImageRequest
                                        .Builder(LocalContext.current)
                                        .data(commit.authorAvatarUrl)
                                        .build(),
                                contentScale = ContentScale.Crop,
                            ),
                        contentDescription = commit.authorName,
                        modifier =
                            Modifier
                                .size(18.dp)
                                .clip(CircleShape),
                    )
                }
                Text(
                    text = commit.authorLogin.ifBlank { commit.authorName },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (commit.relativeDate.isNotBlank()) {
                    Text(
                        text = "· ${commit.relativeDate}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (commit.isVerified) {
                    val primerColors = MaterialTheme.primerColors
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, primerColors.fgOpen.copy(alpha = 0.5f)),
                        color = primerColors.bgOpenMuted,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Verified,
                                contentDescription = "Verified",
                                tint = primerColors.fgOpen,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "Verified",
                                style = MaterialTheme.typography.labelSmall,
                                color = primerColors.fgOpen,
                            )
                        }
                    }
                }

                if (commit.shortSha.isNotBlank()) {
                    Surface(
                        onClick = onCopySha,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = commit.shortSha,
                                style =
                                    MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace,
                                    ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copy SHA",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                }
            }
        }

        if (commit.additions > 0 || commit.deletions > 0 || commit.changedFiles != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (commit.additions > 0 || commit.deletions > 0) {
                    Text(
                        text = "+${commit.additions}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.primerColors.fgOpen,
                    )
                    Text(
                        text = "-${commit.deletions}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.primerColors.fgClosed,
                    )
                }
                commit.changedFiles?.let { count ->
                    Text(
                        text = "$count ${if (count == 1) "file" else "files"} changed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun CommitCheckStatusIcon(
    status: PrCheckStatus,
    modifier: Modifier = Modifier,
) {
    val icon =
        when (status) {
            PrCheckStatus.PASSED -> Icons.Default.CheckCircle
            PrCheckStatus.FAILED -> Icons.Default.Cancel
            PrCheckStatus.PENDING -> Icons.Default.Schedule
            PrCheckStatus.NEUTRAL -> Icons.Default.RemoveCircleOutline
        }
    val primerColors = MaterialTheme.primerColors
    val tint =
        when (status) {
            PrCheckStatus.PASSED -> primerColors.fgOpen
            PrCheckStatus.FAILED -> primerColors.fgClosed
            PrCheckStatus.PENDING -> primerColors.fgAttention
            PrCheckStatus.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val label =
        when (status) {
            PrCheckStatus.PASSED -> "Passed"
            PrCheckStatus.FAILED -> "Failed"
            PrCheckStatus.PENDING -> "In progress"
            PrCheckStatus.NEUTRAL -> "Skipped"
        }
    Icon(
        imageVector = icon,
        contentDescription = label,
        tint = tint,
        modifier = modifier.size(16.dp),
    )
}

@Preview(showBackground = true)
@Composable
private fun CommitListContentPreview() {
    GoGitTheme {
        Surface {
            CommitListContent(
                model =
                    CommitListUiModel(
                        defaultBranch = "master",
                        selectedBranch = "master",
                        branches = listOf("master", "feat/pr-commits", "feat/repo-branch-commits-ux"),
                        branchesTotalCount = 3,
                        totalCommitsCount = 34,
                        groups =
                            listOf(
                                RepoCommitGroup(
                                    dateHeader = "Today",
                                    commits =
                                        listOf(
                                            RepoCommitItem(
                                                oid = "fa166f15bb81a79c889418bb00545207368d0334",
                                                shortSha = "fa166f1",
                                                headline = "feat: Add PR sidebar options and fix checks, timestamps, and comment counts",
                                                body = "Deduplicate status checks and preserve UTC instants.",
                                                authorName = "Jitendra",
                                                authorLogin = "jk2pr",
                                                authorAvatarUrl = "",
                                                relativeDate = "2 hours ago",
                                                dateGroupHeader = "Today",
                                                isVerified = true,
                                                checkStatus = PrCheckStatus.PASSED,
                                                additions = 2251,
                                                deletions = 213,
                                                changedFiles = 19,
                                            ),
                                            RepoCommitItem(
                                                oid = "acb9b85ec5e0d8558e30e457cd45e9c13a01a844",
                                                shortSha = "acb9b85",
                                                headline = "feat: Add create pull request flow using GraphQL",
                                                body = "",
                                                authorName = "Jitendra",
                                                authorLogin = "jk2pr",
                                                authorAvatarUrl = "",
                                                relativeDate = "4 hours ago",
                                                dateGroupHeader = "Today",
                                                isVerified = false,
                                                checkStatus = PrCheckStatus.PASSED,
                                                additions = 2637,
                                                deletions = 14,
                                                changedFiles = 13,
                                            ),
                                        ),
                                ),
                            ),
                        hasNextPage = true,
                        endCursor = "cursor-1",
                    ),
                onOpenBranchPicker = {},
                onCommitClick = {},
                onAuthorClick = {},
                onCopySha = {},
                onLoadMore = {},
            )
        }
    }
}
