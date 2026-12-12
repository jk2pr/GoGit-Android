package com.jk.gogit.pullrequest

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.jk.gogit.R
import com.jk.gogit.UiState
import com.jk.gogit.components.DropdownMenuItemContent
import com.jk.gogit.components.GoGitSnackbarVisuals
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.components.localproviders.LocalSnackBarHostState
import com.jk.gogit.navigation.AppScreens
import com.jk.gogit.navigation.NavigationArgs
import com.jk.gogit.ui.theme.GoGitTheme
import dev.jeziellago.compose.markdowntext.MarkdownText
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun IssuePrDetailScreen() {
    val navController = LocalNavController.current
    val previousSavedState = navController.previousBackStackEntry?.savedStateHandle
    val owner = previousSavedState?.get<String>(NavigationArgs.USER_NAME).orEmpty()
    val repo = previousSavedState?.get<String>(NavigationArgs.REPO_NAME).orEmpty()
    val number = previousSavedState?.get<Int>(NavigationArgs.ISSUE_NUMBER) ?: 0
    val isPullRequest = previousSavedState?.get<Boolean>(NavigationArgs.IS_PULL_REQUEST) ?: false

    val viewModel =
        koinViewModel<IssuePrDetailViewModel>(
            parameters = { parametersOf(owner, repo, number, isPullRequest) },
        )

    val detailState by viewModel.detailStateFlow.collectAsState()
    val actionState by viewModel.actionStateFlow.collectAsState()
    val snackbarHostState = LocalSnackBarHostState.current

    var commentDraft by rememberSaveable { mutableStateOf("") }
    var wasSubmittingComment by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(actionState) {
        when (val state = actionState) {
            is IssuePrActionState.SubmittingComment -> {
                wasSubmittingComment = true
            }

            is IssuePrActionState.Idle -> {
                if (wasSubmittingComment) {
                    commentDraft = ""
                    wasSubmittingComment = false
                }
            }

            is IssuePrActionState.Error -> {
                wasSubmittingComment = false
                snackbarHostState.showSnackbar(GoGitSnackbarVisuals.Error(state.message))
                viewModel.clearActionError()
            }

            is IssuePrActionState.TogglingState,
            is IssuePrActionState.Merging,
            -> Unit
        }
    }

    val typeLabel = if (isPullRequest) "Pull Request" else "Issue"

    Page(
        title = {
            Column {
                Text(
                    text = "$typeLabel #$number",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (owner.isNotBlank() && repo.isNotBlank()) {
                    Text(
                        text = "$owner/$repo",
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
                    IconButton(onClick = { viewModel.loadDetail() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                        )
                    }
                },
            ),
    ) {
        when (val result = detailState) {
            is UiState.Loading -> CircularProgressIndicator()

            is UiState.Error ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OfflineError(message = result.message)
                    TextButton(onClick = { viewModel.loadDetail() }) {
                        Text(text = "Retry")
                    }
                }

            is UiState.Empty -> Unit

            is UiState.Content<*> -> {
                val detail = result.data as IssuePrDetailUiModel
                IssuePrDetailContent(
                    detail = detail,
                    actionState = actionState,
                    commentDraft = commentDraft,
                    onCommentDraftChange = { commentDraft = it },
                    onSubmitComment = { viewModel.addComment(commentDraft) },
                    onToggleState = { viewModel.toggleState() },
                    onMergePullRequest = { method -> viewModel.mergePullRequest(method) },
                    onAuthorClick = { login ->
                        if (login.isNotBlank()) {
                            navController.currentBackStackEntry
                                ?.savedStateHandle
                                ?.set(AppScreens.USERPROFILE.route, login)
                            navController.navigate(AppScreens.USERPROFILE.route)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun IssuePrDetailContent(
    detail: IssuePrDetailUiModel,
    actionState: IssuePrActionState,
    commentDraft: String,
    onCommentDraftChange: (String) -> Unit,
    onSubmitComment: () -> Unit,
    onToggleState: () -> Unit,
    onMergePullRequest: (PrMergeMethod) -> Unit,
    onAuthorClick: (String) -> Unit,
) {
    val isSubmittingComment = actionState is IssuePrActionState.SubmittingComment
    val isTogglingState = actionState is IssuePrActionState.TogglingState
    val isMerging = actionState is IssuePrActionState.Merging
    val isBusy = isSubmittingComment || isTogglingState || isMerging

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .imePadding(),
    ) {
        LazyColumn(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "header") {
                IssuePrHeaderCard(
                    detail = detail,
                    isTogglingState = isTogglingState,
                    isMerging = isMerging,
                    isBusy = isBusy,
                    onToggleState = onToggleState,
                    onMergePullRequest = onMergePullRequest,
                    onAuthorClick = onAuthorClick,
                )
            }

            item(key = "comments_header") {
                Text(
                    text = "Comments (${detail.comments.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            if (detail.comments.isEmpty()) {
                item(key = "no_comments") {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No comments yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontStyle = FontStyle.Italic,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            } else {
                items(
                    items = detail.comments,
                    key = { it.id },
                ) { comment ->
                    CommentCard(
                        comment = comment,
                        onAuthorClick = onAuthorClick,
                    )
                }
            }
        }

        CommentComposerBar(
            value = commentDraft,
            onValueChange = onCommentDraftChange,
            onSendClick = onSubmitComment,
            isSubmitting = isSubmittingComment,
            enabled = !isBusy,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IssuePrHeaderCard(
    detail: IssuePrDetailUiModel,
    isTogglingState: Boolean,
    isMerging: Boolean,
    isBusy: Boolean,
    onToggleState: () -> Unit,
    onMergePullRequest: (PrMergeMethod) -> Unit,
    onAuthorClick: (String) -> Unit,
) {
    val canToggle =
        (detail.state == IssuePrState.OPEN && detail.viewerCanClose) ||
            (detail.state == IssuePrState.CLOSED && detail.viewerCanReopen)
    val showMergeSection =
        detail.isPullRequest &&
            detail.state == IssuePrState.OPEN &&
            detail.viewerCanMerge

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = detail.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StateBadge(
                    state = detail.state,
                    isPullRequest = detail.isPullRequest,
                )
                AuthorChip(
                    login = detail.authorLogin,
                    avatarUrl = detail.authorAvatarUrl,
                    onClick = { onAuthorClick(detail.authorLogin) },
                )
                Text(
                    text = detail.createdAt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (detail.state == IssuePrState.MERGED && !detail.mergedByLogin.isNullOrBlank()) {
                Text(
                    text = "Merged by ${detail.mergedByLogin}${detail.mergedAt?.let { " $it" }.orEmpty()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MAGENTA_500,
                )
            }

            if (detail.isPullRequest && !detail.headRefName.isNullOrBlank() && !detail.baseRefName.isNullOrBlank()) {
                PullRequestMetadataRow(
                    headRef = detail.headRefName,
                    baseRef = detail.baseRefName,
                    additions = detail.additions,
                    deletions = detail.deletions,
                    changedFiles = detail.changedFiles,
                )
            }

            if (detail.labels.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    detail.labels.forEach { label ->
                        LabelPill(label = label)
                    }
                }
            }

            HorizontalDivider()

            if (detail.body.isBlank()) {
                Text(
                    text = "No description provided.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontStyle = FontStyle.Italic,
                )
            } else {
                MarkdownText(
                    markdown = detail.body,
                    modifier = Modifier.fillMaxWidth(),
                    style =
                        LocalTextStyle.current.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                )
            }

            if (showMergeSection) {
                HorizontalDivider()
                MergePullRequestSection(
                    detail = detail,
                    isMerging = isMerging,
                    isBusy = isBusy,
                    onMergePullRequest = onMergePullRequest,
                )
            }

            if (canToggle) {
                if (!showMergeSection) {
                    HorizontalDivider()
                }
                val isOpen = detail.state == IssuePrState.OPEN
                val actionText =
                    when {
                        isOpen && detail.isPullRequest -> "Close Pull Request"
                        isOpen -> "Close Issue"
                        detail.isPullRequest -> "Reopen Pull Request"
                        else -> "Reopen Issue"
                    }

                OutlinedButton(
                    onClick = onToggleState,
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isTogglingState) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(text = actionText)
                }
            }
        }
    }
}

@Composable
private fun MergePullRequestSection(
    detail: IssuePrDetailUiModel,
    isMerging: Boolean,
    isBusy: Boolean,
    onMergePullRequest: (PrMergeMethod) -> Unit,
) {
    when {
        detail.isDraft -> {
            Text(
                text = "Draft pull request — mark ready for review before merging.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        detail.mergeable == PrMergeableState.CONFLICTING -> {
            Text(
                text = "This branch has conflicts that must be resolved before merging.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        detail.mergeable == PrMergeableState.UNKNOWN -> {
            Text(
                text = "Checking mergeability...",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        detail.allowedMergeMethods.isEmpty() -> {
            Text(
                text = "No merge methods are enabled for this repository.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        else -> {
            var selectedMethod by remember(detail.id, detail.allowedMergeMethods) {
                mutableStateOf(detail.allowedMergeMethods.first())
            }
            var showMethodMenu by remember { mutableStateOf(false) }
            var showConfirmDialog by remember { mutableStateOf(false) }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = { showConfirmDialog = true },
                    enabled = !isBusy,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = GREEN_500,
                            contentColor = Color.White,
                        ),
                    modifier = Modifier.weight(1f),
                ) {
                    if (isMerging) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(text = selectedMethod.label)
                }

                if (detail.allowedMergeMethods.size > 1) {
                    Box {
                        OutlinedButton(
                            onClick = { showMethodMenu = true },
                            enabled = !isBusy,
                            contentPadding = PaddingValues(horizontal = 10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDropDown,
                                contentDescription = "Select merge method",
                            )
                        }
                        DropdownMenu(
                            expanded = showMethodMenu,
                            onDismissRequest = { showMethodMenu = false },
                        ) {
                            detail.allowedMergeMethods.forEach { method ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(
                                                text = method.label,
                                                fontWeight =
                                                    if (method == selectedMethod) {
                                                        FontWeight.SemiBold
                                                    } else {
                                                        FontWeight.Normal
                                                    },
                                            )
                                            Text(
                                                text = method.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedMethod = method
                                        showMethodMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (showConfirmDialog) {
                AlertDialog(
                    onDismissRequest = { showConfirmDialog = false },
                    title = { Text(text = selectedMethod.label) },
                    text = {
                        Text(
                            text =
                                "Merge #${detail.number} (${detail.headRefName} -> ${detail.baseRefName}) " +
                                    "using ${selectedMethod.label}?",
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showConfirmDialog = false
                                onMergePullRequest(selectedMethod)
                            },
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = GREEN_500,
                                    contentColor = Color.White,
                                ),
                        ) {
                            Text(text = "Confirm merge")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showConfirmDialog = false }) {
                            Text(text = "Cancel")
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun StateBadge(
    state: IssuePrState,
    isPullRequest: Boolean,
) {
    val containerColor =
        when (state) {
            IssuePrState.OPEN -> GREEN_500
            IssuePrState.MERGED -> MAGENTA_500
            IssuePrState.CLOSED -> Color(0xFFB3261E)
        }
    val iconRes =
        if (isPullRequest) {
            when (state) {
                IssuePrState.OPEN -> R.drawable.git_pull_request_merge
                IssuePrState.CLOSED -> R.drawable.git_pull_request_closed_svgrepo_com
                IssuePrState.MERGED -> R.drawable.git_pull_request_svgrepo_com
            }
        } else {
            if (state == IssuePrState.OPEN) {
                R.drawable.issue_opened_16
            } else {
                R.drawable.issue_closed_svgrepo_com
            }
        }
    val label =
        when (state) {
            IssuePrState.OPEN -> "Open"
            IssuePrState.MERGED -> "Merged"
            IssuePrState.CLOSED -> "Closed"
        }

    Surface(
        color = containerColor.copy(alpha = 0.15f),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(iconRes),
                contentDescription = label,
                tint = containerColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = containerColor,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun PullRequestMetadataRow(
    headRef: String,
    baseRef: String,
    additions: Int,
    deletions: Int,
    changedFiles: Int,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = "$headRef -> $baseRef",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "+$additions",
                style = MaterialTheme.typography.labelMedium,
                color = GREEN_500,
            )
            Text(
                text = "-$deletions",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFB3261E),
            )
            Text(
                text = "$changedFiles files",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LabelPill(label: IssuePrLabel) {
    val parsedColor =
        runCatching {
            Color("#${label.colorHex.removePrefix("#")}".toColorInt())
        }.getOrElse { MaterialTheme.colorScheme.primary }

    Surface(
        color = parsedColor.copy(alpha = 0.16f),
        shape = RoundedCornerShape(12.dp),
    ) {
        Text(
            text = label.name,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun CommentCard(
    comment: IssuePrComment,
    onAuthorClick: (String) -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                AuthorChip(
                    login = comment.authorLogin,
                    avatarUrl = comment.authorAvatarUrl,
                    onClick = { onAuthorClick(comment.authorLogin) },
                )
                Text(
                    text = comment.createdAt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider()
            MarkdownText(
                markdown = comment.body,
                modifier = Modifier.fillMaxWidth(),
                style =
                    LocalTextStyle.current.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
            )
        }
    }
}

@Composable
private fun AuthorChip(
    login: String,
    avatarUrl: String,
    onClick: () -> Unit,
) {
    val displayLogin = login.ifBlank { "ghost" }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.clickable(enabled = login.isNotBlank(), onClick = onClick),
    ) {
        val painter =
            rememberAsyncImagePainter(
                model =
                    ImageRequest
                        .Builder(LocalContext.current)
                        .data(avatarUrl)
                        .placeholder(R.drawable.face_24dp_fill0_wght400_grad0_opsz24)
                        .error(R.drawable.face_24dp_fill0_wght400_grad0_opsz24)
                        .crossfade(enable = true)
                        .build(),
                contentScale = ContentScale.Crop,
            )
        Image(
            painter = painter,
            contentDescription = displayLogin,
            modifier =
                Modifier
                    .size(20.dp)
                    .clip(CircleShape),
            contentScale = ContentScale.Crop,
        )
        Text(
            text = displayLogin,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun CommentComposerBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSendClick: () -> Unit,
    isSubmitting: Boolean,
    enabled: Boolean,
) {
    Surface(
        tonalElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            HorizontalDivider()
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    placeholder = { Text(text = "Add a comment...") },
                    enabled = enabled,
                    maxLines = 4,
                    modifier = Modifier.weight(1f),
                )
                Box(contentAlignment = Alignment.Center) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        IconButton(
                            onClick = onSendClick,
                            enabled = enabled && value.isNotBlank(),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send comment",
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun IssuePrDetailContentPreview() {
    GoGitTheme {
        IssuePrDetailContent(
            detail =
                IssuePrDetailUiModel(
                    id = "1",
                    number = 42,
                    title = "Add Issue and Pull Request detail screen",
                    body = "Supports reading the body, comments, and closing or reopening.",
                    state = IssuePrState.OPEN,
                    isPullRequest = true,
                    createdAt = "2 days ago",
                    authorLogin = "jitendra",
                    authorAvatarUrl = "",
                    labels = listOf(IssuePrLabel(name = "enhancement", colorHex = "A2EEEF")),
                    comments =
                        listOf(
                            IssuePrComment(
                                id = "c1",
                                body = "Looks clean and focused!",
                                createdAt = "1 hour ago",
                                authorLogin = "reviewer",
                                authorAvatarUrl = "",
                            ),
                        ),
                    viewerCanClose = true,
                    viewerCanReopen = false,
                    baseRefName = "main",
                    headRefName = "feat/issue-pr-detail",
                    additions = 180,
                    deletions = 12,
                    changedFiles = 6,
                    mergeable = PrMergeableState.MERGEABLE,
                    viewerCanMerge = true,
                    allowedMergeMethods =
                        listOf(
                            PrMergeMethod.MERGE,
                            PrMergeMethod.SQUASH,
                            PrMergeMethod.REBASE,
                        ),
                ),
            actionState = IssuePrActionState.Idle,
            commentDraft = "",
            onCommentDraftChange = {},
            onSubmitComment = {},
            onToggleState = {},
            onMergePullRequest = {},
            onAuthorClick = {},
        )
    }
}
