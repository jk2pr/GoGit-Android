package com.jk.gogit.pullrequest

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import androidx.navigation.NavBackStackEntry
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.jk.gogit.R
import com.jk.gogit.UiState
import com.jk.gogit.components.DropdownMenuItemContent
import com.jk.gogit.components.GitHubIssuePrLinkTarget
import com.jk.gogit.components.GoGitMarkdown
import com.jk.gogit.components.GoGitSnackbarVisuals
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.components.localproviders.LocalSnackBarHostState
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.navigation.NavigationArgs
import com.jk.gogit.ui.theme.GoGitTheme
import com.jk.gogit.ui.theme.primerColors
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun IssuePrDetailScreen(
    owner: String = "",
    repo: String = "",
    number: Int = 0,
    isPullRequest: Boolean = false,
    currentBackStackEntry: NavBackStackEntry? = null,
    onNeedsParentRefresh: () -> Unit = {},
) {
    val navController = LocalNavController.current
    val currentSavedState = currentBackStackEntry?.savedStateHandle

    val viewModel =
        koinViewModel<IssuePrDetailViewModel>(
            parameters = { parametersOf(owner, repo, number, isPullRequest) },
        )

    val detailState by viewModel.detailStateFlow.collectAsState()
    val actionState by viewModel.actionStateFlow.collectAsState()
    val mutationCount by viewModel.mutationCountFlow.collectAsState()
    val createdBranch by viewModel.createdBranchFlow.collectAsState()
    val commitsState by viewModel.commitsStateFlow.collectAsState()
    val commitsPaginationError by viewModel.commitsPaginationErrorFlow.collectAsState()
    val snackbarHostState = LocalSnackBarHostState.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val needsRefreshFlow = currentSavedState?.getStateFlow(NavigationArgs.NEEDS_REFRESH, false)
    val needsRefresh by (
        needsRefreshFlow?.collectAsState() ?: remember { mutableStateOf(false) }
    )

    var selectedTab by rememberSaveable { mutableStateOf(PrDetailTab.CONVERSATION) }
    var commentDraft by rememberSaveable { mutableStateOf("") }
    var wasSubmittingComment by rememberSaveable { mutableStateOf(false) }
    var showReviewDialog by rememberSaveable { mutableStateOf(false) }
    var wasSubmittingReview by rememberSaveable { mutableStateOf(false) }
    var showCreateBranchDialog by rememberSaveable { mutableStateOf(false) }
    val effectiveIsPullRequest =
        (detailState as? UiState.Content<*>)
            ?.let { (it.data as? IssuePrDetailUiModel)?.isPullRequest }
            ?: isPullRequest

    LaunchedEffect(needsRefresh) {
        if (needsRefresh) {
            currentSavedState?.set(NavigationArgs.NEEDS_REFRESH, false)
            onNeedsParentRefresh()
            viewModel.loadDetail()
        }
    }

    LaunchedEffect(selectedTab, effectiveIsPullRequest) {
        if (effectiveIsPullRequest && selectedTab == PrDetailTab.COMMITS) {
            viewModel.ensureCommitsLoaded()
        }
    }

    LaunchedEffect(commitsPaginationError) {
        val message = commitsPaginationError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(GoGitSnackbarVisuals.Error(message))
        viewModel.clearCommitsPaginationError()
    }

    LaunchedEffect(mutationCount) {
        if (mutationCount > 0) {
            onNeedsParentRefresh()
        }
    }

    LaunchedEffect(createdBranch) {
        val branch = createdBranch ?: return@LaunchedEffect
        showCreateBranchDialog = false
        viewModel.consumeCreatedBranch()
        snackbarHostState.showSnackbar("Created linked branch ${branch.name}")
    }

    LaunchedEffect(actionState) {
        when (val state = actionState) {
            is IssuePrActionState.SubmittingComment -> {
                wasSubmittingComment = true
            }

            is IssuePrActionState.SubmittingReview -> {
                wasSubmittingReview = true
            }

            is IssuePrActionState.Idle -> {
                if (wasSubmittingComment) {
                    commentDraft = ""
                    wasSubmittingComment = false
                }
                if (wasSubmittingReview) {
                    showReviewDialog = false
                    wasSubmittingReview = false
                }
            }

            is IssuePrActionState.Error -> {
                wasSubmittingComment = false
                wasSubmittingReview = false
                snackbarHostState.showSnackbar(GoGitSnackbarVisuals.Error(state.message))
                viewModel.clearActionError()
            }

            is IssuePrActionState.TogglingState,
            is IssuePrActionState.Merging,
            is IssuePrActionState.CreatingLinkedBranch,
            -> Unit
        }
    }

    val typeLabel = if (effectiveIsPullRequest) "Pull Request" else "Issue"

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
            buildList {
                if (owner.isNotBlank() && repo.isNotBlank()) {
                    val segment = if (effectiveIsPullRequest) "pull" else "issues"
                    add(
                        DropdownMenuItemContent {
                            com.jk.gogit.components.ShareIconButton(
                                url = "https://github.com/$owner/$repo/$segment/$number",
                                title = "$owner/$repo #$number",
                            )
                        },
                    )
                }
                add(
                    DropdownMenuItemContent {
                        IconButton(
                            onClick = {
                                if (effectiveIsPullRequest && selectedTab == PrDetailTab.COMMITS) {
                                    viewModel.loadCommits(forceRefresh = true)
                                } else {
                                    viewModel.loadDetail()
                                }
                            },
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
        when (val result = detailState) {
            is UiState.Loading -> CircularProgressIndicator()

            is UiState.Error ->
                OfflineError(
                    message = result.message,
                    retryHandler = { viewModel.loadDetail() },
                )

            is UiState.Empty -> Unit

            is UiState.Content<*> -> {
                val detail = result.data as IssuePrDetailUiModel
                IssuePrDetailContent(
                    detail = detail,
                    owner = owner,
                    repo = repo,
                    selectedTab = selectedTab,
                    onSelectTab = { selectedTab = it },
                    commitsState = commitsState,
                    onRetryCommits = { viewModel.loadCommits(forceRefresh = true) },
                    onLoadMoreCommits = { viewModel.loadMoreCommits() },
                    onCommitClick = { commit ->
                        navController.navigate(
                            AppRoute.PrChangedFiles(
                                owner = owner,
                                repoName = repo,
                                number = number,
                                commitSha = commit.oid,
                                commitTitle = commit.headline,
                            ),
                        )
                    },
                    onCopyCommitSha = { commit ->
                        val clipboard = context.getSystemService(ClipboardManager::class.java)
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText("Commit SHA", commit.oid),
                        )
                        scope.launch {
                            snackbarHostState.showSnackbar("Copied commit ${commit.shortSha}")
                        }
                    },
                    actionState = actionState,
                    commentDraft = commentDraft,
                    onCommentDraftChange = { commentDraft = it },
                    onSubmitComment = { viewModel.addComment(commentDraft) },
                    onToggleState = { viewModel.toggleState() },
                    onMergePullRequest = { method -> viewModel.mergePullRequest(method) },
                    onCheckClick = { url ->
                        val intent =
                            Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                                if (context !is Activity) {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                            }
                        if (context.packageManager.resolveActivity(intent, 0) == null) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    GoGitSnackbarVisuals.Error(
                                        "No web browser found. Please install a browser to open this link.",
                                    ),
                                )
                            }
                        } else {
                            context.startActivity(intent)
                        }
                    },
                    onAuthorClick = { login ->
                        if (login.isNotBlank()) {
                            navController.navigate(AppRoute.UserProfile(login = login))
                        }
                    },
                    onChangedFilesClick = {
                        navController.navigate(
                            AppRoute.PrChangedFiles(
                                owner = owner,
                                repoName = repo,
                                number = number,
                            ),
                        )
                    },
                    onOpenReviewDialog = { showReviewDialog = true },
                    onLinkedItemClick = { linkedItem ->
                        navController.navigate(
                            AppRoute.IssuePrDetail(
                                owner = linkedItem.owner,
                                repoName = linkedItem.repo,
                                number = linkedItem.number,
                                isPullRequest = linkedItem.isPullRequest,
                            ),
                        )
                    },
                    onLinkedBranchClick = { branch ->
                        navController.navigate(
                            AppRoute.CommitList(
                                owner = owner,
                                repoName = repo,
                                branchName = branch.name,
                            ),
                        )
                    },
                    onIssuePrLinkClick = { target ->
                        navController.navigate(
                            AppRoute.IssuePrDetail(
                                owner = target.owner,
                                repoName = target.repo,
                                number = target.number,
                                isPullRequest = target.isPullRequestHint == true,
                            ),
                        )
                    },
                    onOpenCreateBranchDialog = { showCreateBranchDialog = true },
                    onCreatePrFromIssue = { branchName ->
                        navController.navigate(
                            AppRoute.CreatePullRequest(
                                owner = owner,
                                repoName = repo,
                                initialHeadBranch = branchName,
                                initialLinkedIssueNumber = detail.number,
                            ),
                        )
                    },
                )
                if (showReviewDialog) {
                    SubmitPullRequestReviewDialog(
                        prNumber = detail.number,
                        viewerDidAuthor = detail.viewerDidAuthor,
                        isSubmitting = actionState is IssuePrActionState.SubmittingReview,
                        onDismiss = {
                            if (actionState !is IssuePrActionState.SubmittingReview) {
                                showReviewDialog = false
                            }
                        },
                        onSubmit = { event, body ->
                            viewModel.submitReview(event = event, rawBody = body)
                        },
                    )
                }
                if (showCreateBranchDialog) {
                    CreateLinkedBranchDialog(
                        issueNumber = detail.number,
                        issueTitle = detail.title,
                        defaultBranchName = detail.defaultBranchName,
                        isCreating = actionState is IssuePrActionState.CreatingLinkedBranch,
                        onDismiss = {
                            if (actionState !is IssuePrActionState.CreatingLinkedBranch) {
                                showCreateBranchDialog = false
                            }
                        },
                        onCreate = { branchName ->
                            viewModel.createLinkedBranch(branchName)
                        },
                    )
                }
            }
        }
    }
}

private enum class PrDetailTab(
    val label: String,
) {
    CONVERSATION("Conversation"),
    COMMITS("Commits"),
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
    onCheckClick: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    onChangedFilesClick: () -> Unit,
    onOpenReviewDialog: () -> Unit,
    owner: String = "",
    repo: String = "",
    selectedTab: PrDetailTab = PrDetailTab.CONVERSATION,
    onSelectTab: (PrDetailTab) -> Unit = {},
    commitsState: UiState<PrCommitsUiModel> = UiState.Loading,
    onRetryCommits: () -> Unit = {},
    onLoadMoreCommits: () -> Unit = {},
    onCommitClick: (PrCommitItem) -> Unit = {},
    onCopyCommitSha: (PrCommitItem) -> Unit = {},
    onLinkedItemClick: (LinkedIssuePrItem) -> Unit = {},
    onLinkedBranchClick: (LinkedBranchItem) -> Unit = {},
    onIssuePrLinkClick: (GitHubIssuePrLinkTarget) -> Unit = {},
    onOpenCreateBranchDialog: () -> Unit = {},
    onCreatePrFromIssue: (String) -> Unit = {},
) {
    val isSubmittingComment = actionState is IssuePrActionState.SubmittingComment
    val isTogglingState = actionState is IssuePrActionState.TogglingState
    val isMerging = actionState is IssuePrActionState.Merging
    val isSubmittingReview = actionState is IssuePrActionState.SubmittingReview
    val isCreatingLinkedBranch = actionState is IssuePrActionState.CreatingLinkedBranch
    val isBusy =
        isSubmittingComment ||
            isTogglingState ||
            isMerging ||
            isSubmittingReview ||
            isCreatingLinkedBranch

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .imePadding(),
    ) {
        if (detail.isPullRequest) {
            PrimaryTabRow(selectedTabIndex = selectedTab.ordinal) {
                PrDetailTab.entries.forEach { tab ->
                    val count =
                        when (tab) {
                            PrDetailTab.CONVERSATION -> detail.comments.size
                            PrDetailTab.COMMITS -> detail.commitsCount
                        }
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { onSelectTab(tab) },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (count > 0) {
                                    Surface(
                                        color =
                                            if (selectedTab == tab) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                        shape = RoundedCornerShape(10.dp),
                                    ) {
                                        Text(
                                            text = count.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color =
                                                if (selectedTab == tab) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                        },
                    )
                }
            }
        }

        if (detail.isPullRequest && selectedTab == PrDetailTab.COMMITS) {
            PrCommitsTabContent(
                state = commitsState,
                onRetry = onRetryCommits,
                onLoadMore = onLoadMoreCommits,
                onCommitClick = onCommitClick,
                onAuthorClick = onAuthorClick,
                onCopySha = onCopyCommitSha,
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth(),
            )
        } else {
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
                        owner = owner,
                        repo = repo,
                        isTogglingState = isTogglingState,
                        isMerging = isMerging,
                        isBusy = isBusy,
                        onToggleState = onToggleState,
                        onMergePullRequest = onMergePullRequest,
                        onCheckClick = onCheckClick,
                        onAuthorClick = onAuthorClick,
                        onCommitsClick = { onSelectTab(PrDetailTab.COMMITS) },
                        onChangedFilesClick = onChangedFilesClick,
                        onOpenReviewDialog = onOpenReviewDialog,
                        onLinkedItemClick = onLinkedItemClick,
                        onLinkedBranchClick = onLinkedBranchClick,
                        onIssuePrLinkClick = onIssuePrLinkClick,
                        onOpenCreateBranchDialog = onOpenCreateBranchDialog,
                        onCreatePrFromIssue = onCreatePrFromIssue,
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
                            owner = owner,
                            repo = repo,
                            onAuthorClick = onAuthorClick,
                            onIssuePrLinkClick = onIssuePrLinkClick,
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
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IssuePrHeaderCard(
    detail: IssuePrDetailUiModel,
    owner: String,
    repo: String,
    isTogglingState: Boolean,
    isMerging: Boolean,
    isBusy: Boolean,
    onToggleState: () -> Unit,
    onMergePullRequest: (PrMergeMethod) -> Unit,
    onCheckClick: (String) -> Unit,
    onAuthorClick: (String) -> Unit,
    onCommitsClick: () -> Unit,
    onChangedFilesClick: () -> Unit,
    onOpenReviewDialog: () -> Unit,
    onLinkedItemClick: (LinkedIssuePrItem) -> Unit,
    onLinkedBranchClick: (LinkedBranchItem) -> Unit,
    onIssuePrLinkClick: (GitHubIssuePrLinkTarget) -> Unit,
    onOpenCreateBranchDialog: () -> Unit,
    onCreatePrFromIssue: (String) -> Unit,
) {
    val canToggle =
        (detail.state == IssuePrState.OPEN && detail.viewerCanClose) ||
            (detail.state == IssuePrState.CLOSED && detail.viewerCanReopen)
    val showReviewsSection =
        detail.isPullRequest &&
            (
                detail.reviewDecision != null ||
                    detail.requestedReviewers.isNotEmpty() ||
                    detail.reviews.isNotEmpty() ||
                    detail.state == IssuePrState.OPEN
            )
    val showChecksSection =
        detail.isPullRequest &&
            detail.checks != null &&
            detail.checks.items.isNotEmpty()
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
                    color = MaterialTheme.primerColors.fgDone,
                )
            }

            if (detail.isPullRequest && !detail.headRefName.isNullOrBlank() && !detail.baseRefName.isNullOrBlank()) {
                PullRequestMetadataRow(
                    headRef = detail.headRefName,
                    baseRef = detail.baseRefName,
                    additions = detail.additions,
                    deletions = detail.deletions,
                    changedFiles = detail.changedFiles,
                    commitsCount = detail.commitsCount,
                    onCommitsClick = onCommitsClick,
                    onChangedFilesClick = onChangedFilesClick,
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
                GoGitMarkdown(
                    markdown = detail.body,
                    owner = owner,
                    repo = repo,
                    onIssuePrLinkClick = onIssuePrLinkClick,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val showDevelopmentSection =
                detail.linkedItems.isNotEmpty() ||
                    detail.linkedBranches.isNotEmpty() ||
                    (!detail.isPullRequest && detail.state == IssuePrState.OPEN)
            if (showDevelopmentSection) {
                HorizontalDivider()
                DevelopmentLinksSection(
                    detail = detail,
                    isBusy = isBusy,
                    onLinkedItemClick = onLinkedItemClick,
                    onLinkedBranchClick = onLinkedBranchClick,
                    onOpenCreateBranchDialog = onOpenCreateBranchDialog,
                    onCreatePrFromIssue = onCreatePrFromIssue,
                )
            }

            if (showReviewsSection) {
                HorizontalDivider()
                PullRequestReviewsSection(
                    detail = detail,
                    owner = owner,
                    repo = repo,
                    isBusy = isBusy,
                    onAuthorClick = onAuthorClick,
                    onOpenReviewDialog = onOpenReviewDialog,
                    onIssuePrLinkClick = onIssuePrLinkClick,
                )
            }

            if (showChecksSection) {
                HorizontalDivider()
                PullRequestChecksSection(
                    prId = detail.id,
                    checks = checkNotNull(detail.checks),
                    onCheckClick = onCheckClick,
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
private fun PullRequestChecksSection(
    prId: String,
    checks: PrChecksRollup,
    onCheckClick: (String) -> Unit,
    initialExpanded: Boolean = false,
) {
    var expanded by rememberSaveable(prId) { mutableStateOf(initialExpanded) }
    val failedCount = checks.items.count { it.status == PrCheckStatus.FAILED }
    val pendingCount = checks.items.count { it.status == PrCheckStatus.PENDING }
    val passedCount = checks.items.count { it.status == PrCheckStatus.PASSED }
    val neutralCount = checks.items.count { it.status == PrCheckStatus.NEUTRAL }

    val summaryStatus =
        when {
            failedCount > 0 -> PrCheckStatus.FAILED
            pendingCount > 0 -> PrCheckStatus.PENDING
            checks.overallStatus == PrCheckStatus.PASSED || passedCount > 0 -> PrCheckStatus.PASSED
            else -> checks.overallStatus
        }

    val titleText =
        when {
            failedCount > 0 ->
                "$failedCount ${if (failedCount == 1) "check" else "checks"} failed"
            pendingCount > 0 ->
                "$pendingCount ${if (pendingCount == 1) "check" else "checks"} in progress"
            summaryStatus == PrCheckStatus.PASSED ->
                "All checks have passed (${checks.totalCount})"
            else ->
                "Checks (${checks.totalCount})"
        }

    val breakdownParts =
        buildList {
            if (failedCount > 0) add("$failedCount failed")
            if (pendingCount > 0) add("$pendingCount pending")
            if (passedCount > 0) add("$passedCount passed")
            if (neutralCount > 0) add("$neutralCount skipped")
            if (checks.totalCount > checks.items.size) {
                add("showing ${checks.items.size} of ${checks.totalCount}")
            }
        }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CheckStatusIcon(status = summaryStatus, modifier = Modifier.size(20.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (breakdownParts.isNotEmpty()) {
                    Text(
                        text = breakdownParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Icon(
                imageVector =
                    if (expanded) {
                        Icons.Default.KeyboardArrowUp
                    } else {
                        Icons.Default.KeyboardArrowDown
                    },
                contentDescription = if (expanded) "Hide checks" else "Show checks",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        AnimatedVisibility(visible = expanded) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    checks.items.forEachIndexed { index, item ->
                        if (index > 0) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                            )
                        }
                        PullRequestCheckRow(
                            item = item,
                            onClick = {
                                item.detailsUrl?.let(onCheckClick)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PullRequestCheckRow(
    item: PrCheckItem,
    onClick: () -> Unit,
) {
    val hasUrl = !item.detailsUrl.isNullOrBlank()
    val subtitle =
        listOfNotNull(
            item.appName?.takeIf { it.isNotBlank() },
            item.summary?.takeIf { it.isNotBlank() },
        ).joinToString(" · ")
            .ifBlank { item.status.toReadableLabel() }

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = hasUrl, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        CheckStatusIcon(status = item.status, modifier = Modifier.size(18.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.isRequired) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = "Required",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (hasUrl) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = "Open check details",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun CheckStatusIcon(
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
    val description =
        when (status) {
            PrCheckStatus.PASSED -> "Passed"
            PrCheckStatus.FAILED -> "Failed"
            PrCheckStatus.PENDING -> "In progress"
            PrCheckStatus.NEUTRAL -> "Skipped"
        }

    Icon(
        imageVector = icon,
        contentDescription = description,
        tint = tint,
        modifier = modifier,
    )
}

private fun PrCheckStatus.toReadableLabel(): String =
    when (this) {
        PrCheckStatus.PASSED -> "Passed"
        PrCheckStatus.FAILED -> "Failed"
        PrCheckStatus.PENDING -> "In progress"
        PrCheckStatus.NEUTRAL -> "Skipped"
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
                val primerColors = MaterialTheme.primerColors
                Button(
                    onClick = { showConfirmDialog = true },
                    enabled = !isBusy,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = primerColors.bgOpenEmphasis,
                            contentColor = primerColors.onOpenEmphasis,
                        ),
                    modifier = Modifier.weight(1f),
                ) {
                    if (isMerging) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = primerColors.onOpenEmphasis,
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
                        val primerColors = MaterialTheme.primerColors
                        Button(
                            onClick = {
                                showConfirmDialog = false
                                onMergePullRequest(selectedMethod)
                            },
                            colors =
                                ButtonDefaults.buttonColors(
                                    containerColor = primerColors.bgOpenEmphasis,
                                    contentColor = primerColors.onOpenEmphasis,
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
    val primerColors = MaterialTheme.primerColors
    val contentColor =
        when (state) {
            IssuePrState.OPEN -> primerColors.fgOpen
            IssuePrState.MERGED -> primerColors.fgDone
            IssuePrState.CLOSED -> if (isPullRequest) primerColors.fgClosed else primerColors.fgDone
        }
    val containerColor =
        when (state) {
            IssuePrState.OPEN -> primerColors.bgOpenMuted
            IssuePrState.MERGED -> primerColors.bgDoneMuted
            IssuePrState.CLOSED -> if (isPullRequest) primerColors.bgClosedMuted else primerColors.bgDoneMuted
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
        color = containerColor,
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
                tint = contentColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PullRequestMetadataRow(
    headRef: String,
    baseRef: String,
    additions: Int,
    deletions: Int,
    changedFiles: Int,
    commitsCount: Int,
    onCommitsClick: () -> Unit,
    onChangedFilesClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (commitsCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(8.dp),
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onCommitsClick),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.commit_svgrepo_com),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "$commitsCount ${if (commitsCount == 1) "commit" else "commits"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Medium,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "View PR commits",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(8.dp),
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = changedFiles > 0, onClick = onChangedFilesClick),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "+$additions",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.primerColors.fgOpen,
                    )
                    Text(
                        text = "-$deletions",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.primerColors.fgClosed,
                    )
                    Text(
                        text = "$changedFiles ${if (changedFiles == 1) "file" else "files"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                    if (changedFiles > 0) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "View changed files",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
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
    owner: String,
    repo: String,
    onAuthorClick: (String) -> Unit,
    onIssuePrLinkClick: (GitHubIssuePrLinkTarget) -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    AuthorChip(
                        login = comment.authorLogin,
                        avatarUrl = comment.authorAvatarUrl,
                        onClick = { onAuthorClick(comment.authorLogin) },
                    )
                }
                Text(
                    text = comment.createdAt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            if (!comment.badge.isNullOrBlank() || !comment.contextLabel.isNullOrBlank()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    comment.badge?.takeIf { it.isNotBlank() }?.let { badgeText ->
                        val badgeColor = commentBadgeColor(badgeText)
                        Surface(
                            color = badgeColor.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    comment.contextLabel?.takeIf { it.isNotBlank() }?.let { location ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = location,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
            HorizontalDivider()
            GoGitMarkdown(
                markdown = comment.body,
                owner = owner,
                repo = repo,
                onIssuePrLinkClick = onIssuePrLinkClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun commentBadgeColor(badge: String): Color {
    val primerColors = MaterialTheme.primerColors
    return when {
        badge.contains("Approved", ignoreCase = true) -> primerColors.fgOpen
        badge.contains("Changes requested", ignoreCase = true) -> primerColors.fgClosed
        badge.contains("Outdated", ignoreCase = true) -> MaterialTheme.colorScheme.onSurfaceVariant
        else -> MaterialTheme.colorScheme.primary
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
                            IssuePrComment(
                                id = "review-r1",
                                body = "good lets merge this",
                                createdAt = "30 minutes ago",
                                authorLogin = "jk2pr",
                                authorAvatarUrl = "",
                                badge = "Review · Commented",
                            ),
                            IssuePrComment(
                                id = "thread-t1",
                                body = "Consider extracting this mapper.",
                                createdAt = "10 minutes ago",
                                authorLogin = "alice",
                                authorAvatarUrl = "",
                                badge = "Review comment",
                                contextLabel = "IssuePrDetailExecutor.kt:214",
                            ),
                        ),
                    viewerCanClose = true,
                    viewerCanReopen = false,
                    baseRefName = "main",
                    headRefName = "feat/issue-pr-detail",
                    additions = 180,
                    deletions = 12,
                    changedFiles = 6,
                    commitsCount = 2,
                    mergeable = PrMergeableState.MERGEABLE,
                    viewerCanMerge = true,
                    allowedMergeMethods =
                        listOf(
                            PrMergeMethod.MERGE,
                            PrMergeMethod.SQUASH,
                            PrMergeMethod.REBASE,
                        ),
                    checks =
                        PrChecksRollup(
                            overallStatus = PrCheckStatus.PASSED,
                            totalCount = 3,
                            items =
                                listOf(
                                    PrCheckItem(
                                        name = "Android CI / test",
                                        status = PrCheckStatus.PASSED,
                                        appName = "GitHub Actions",
                                        summary = "All unit tests passed",
                                        detailsUrl = "https://github.com/octocat/hello-world/actions/runs/1",
                                        isRequired = true,
                                    ),
                                    PrCheckItem(
                                        name = "GitGuardian Security Checks",
                                        status = PrCheckStatus.PASSED,
                                        appName = "GitGuardian",
                                        summary = "No secrets detected",
                                        detailsUrl = "https://dashboard.gitguardian.com",
                                        isRequired = false,
                                    ),
                                    PrCheckItem(
                                        name = "ktlintCheck",
                                        status = PrCheckStatus.PASSED,
                                        appName = "GitHub Actions",
                                        summary = "Passed",
                                        detailsUrl = "https://github.com/octocat/hello-world/actions/runs/2",
                                        isRequired = false,
                                    ),
                                ),
                        ),
                    reviewDecision = PrReviewDecision.APPROVED,
                    requestedReviewers =
                        listOf(
                            PrRequestedReviewer(
                                displayName = "alice",
                                avatarUrl = "",
                                asCodeOwner = true,
                            ),
                        ),
                    reviews =
                        listOf(
                            PrReviewItem(
                                id = "r1",
                                authorLogin = "reviewer",
                                authorAvatarUrl = "",
                                state = PrReviewState.APPROVED,
                                body = "LGTM, clean implementation!",
                                submittedAt = "30 minutes ago",
                            ),
                        ),
                    linkedItems =
                        listOf(
                            LinkedIssuePrItem(
                                owner = "octocat",
                                repo = "hello-world",
                                number = 12,
                                title = "Support clickable #number issue links in markdown",
                                state = IssuePrState.OPEN,
                                isPullRequest = false,
                                relationship = LinkedItemRelationship.CLOSES,
                            ),
                        ),
                ),
            actionState = IssuePrActionState.Idle,
            commentDraft = "",
            onCommentDraftChange = {},
            onSubmitComment = {},
            onToggleState = {},
            onMergePullRequest = {},
            onCheckClick = {},
            onAuthorClick = {},
            onChangedFilesClick = {},
            onOpenReviewDialog = {},
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PullRequestReviewsSection(
    detail: IssuePrDetailUiModel,
    owner: String,
    repo: String,
    isBusy: Boolean,
    onAuthorClick: (String) -> Unit,
    onOpenReviewDialog: () -> Unit,
    onIssuePrLinkClick: (GitHubIssuePrLinkTarget) -> Unit,
    initialExpanded: Boolean = false,
) {
    val hasItems = detail.requestedReviewers.isNotEmpty() || detail.reviews.isNotEmpty()
    var expanded by rememberSaveable(detail.id) { mutableStateOf(initialExpanded) }

    val statusText =
        detail.reviewDecision?.label ?: when {
            detail.reviews.any { it.state == PrReviewState.CHANGES_REQUESTED } -> "Changes requested"
            detail.reviews.any { it.state == PrReviewState.APPROVED } -> "Approved"
            detail.requestedReviewers.isNotEmpty() -> "Review requested"
            detail.reviews.isNotEmpty() -> "${detail.reviews.size} ${if (detail.reviews.size == 1) "review" else "reviews"}"
            else -> "No reviews yet"
        }

    val primerColors = MaterialTheme.primerColors
    val statusColor =
        when (detail.reviewDecision) {
            PrReviewDecision.APPROVED -> primerColors.fgOpen
            PrReviewDecision.CHANGES_REQUESTED -> primerColors.fgClosed
            PrReviewDecision.REVIEW_REQUIRED -> primerColors.fgAttention
            null ->
                when {
                    detail.reviews.any { it.state == PrReviewState.CHANGES_REQUESTED } -> primerColors.fgClosed
                    detail.reviews.any { it.state == PrReviewState.APPROVED } -> primerColors.fgOpen
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
        }

    val subtitleParts =
        buildList {
            if (detail.reviews.isNotEmpty()) {
                add("${detail.reviews.size} ${if (detail.reviews.size == 1) "review" else "reviews"}")
            }
            if (detail.requestedReviewers.isNotEmpty()) {
                add("${detail.requestedReviewers.size} awaiting")
            }
        }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = hasItems) { expanded = !expanded }
                    .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ReviewDecisionIcon(
                decision = detail.reviewDecision,
                reviews = detail.reviews,
                modifier = Modifier.size(20.dp),
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color =
                        if (detail.reviewDecision != null || detail.reviews.isNotEmpty()) {
                            statusColor
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                )
                if (subtitleParts.isNotEmpty()) {
                    Text(
                        text = subtitleParts.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (detail.state == IssuePrState.OPEN) {
                OutlinedButton(
                    onClick = onOpenReviewDialog,
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.RateReview,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Review")
                }
            }

            if (hasItems) {
                Icon(
                    imageVector =
                        if (expanded) {
                            Icons.Default.KeyboardArrowUp
                        } else {
                            Icons.Default.KeyboardArrowDown
                        },
                    contentDescription = if (expanded) "Hide reviews" else "Show reviews",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        AnimatedVisibility(visible = expanded && hasItems) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (detail.requestedReviewers.isNotEmpty()) {
                        Text(
                            text = "Awaiting review",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            detail.requestedReviewers.forEach { reviewer ->
                                RequestedReviewerChip(
                                    reviewer = reviewer,
                                    onClick = {
                                        if (!reviewer.isTeam) {
                                            onAuthorClick(reviewer.displayName)
                                        }
                                    },
                                )
                            }
                        }
                    }

                    if (detail.requestedReviewers.isNotEmpty() && detail.reviews.isNotEmpty()) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                    }

                    if (detail.reviews.isNotEmpty()) {
                        Text(
                            text = "Latest reviews",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        detail.reviews.forEachIndexed { index, review ->
                            if (index > 0) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                )
                            }
                            PullRequestReviewRow(
                                review = review,
                                owner = owner,
                                repo = repo,
                                onAuthorClick = onAuthorClick,
                                onIssuePrLinkClick = onIssuePrLinkClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewDecisionIcon(
    decision: PrReviewDecision?,
    reviews: List<PrReviewItem>,
    modifier: Modifier = Modifier,
) {
    val icon =
        when (decision) {
            PrReviewDecision.APPROVED -> Icons.Default.CheckCircle
            PrReviewDecision.CHANGES_REQUESTED -> Icons.Default.Cancel
            PrReviewDecision.REVIEW_REQUIRED -> Icons.Default.Schedule
            null ->
                when {
                    reviews.any { it.state == PrReviewState.CHANGES_REQUESTED } -> Icons.Default.Cancel
                    reviews.any { it.state == PrReviewState.APPROVED } -> Icons.Default.CheckCircle
                    else -> Icons.Default.RateReview
                }
        }
    val primerColors = MaterialTheme.primerColors
    val tint =
        when (decision) {
            PrReviewDecision.APPROVED -> primerColors.fgOpen
            PrReviewDecision.CHANGES_REQUESTED -> primerColors.fgClosed
            PrReviewDecision.REVIEW_REQUIRED -> primerColors.fgAttention
            null ->
                when {
                    reviews.any { it.state == PrReviewState.CHANGES_REQUESTED } -> primerColors.fgClosed
                    reviews.any { it.state == PrReviewState.APPROVED } -> primerColors.fgOpen
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
        }

    Icon(
        imageVector = icon,
        contentDescription = decision?.label ?: "Reviews",
        tint = tint,
        modifier = modifier,
    )
}

@Composable
private fun RequestedReviewerChip(
    reviewer: PrRequestedReviewer,
    onClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        modifier =
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable(enabled = !reviewer.isTeam && reviewer.displayName.isNotBlank(), onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (reviewer.isTeam) {
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = reviewer.displayName,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                val painter =
                    rememberAsyncImagePainter(
                        model =
                            ImageRequest
                                .Builder(LocalContext.current)
                                .data(reviewer.avatarUrl)
                                .placeholder(R.drawable.face_24dp_fill0_wght400_grad0_opsz24)
                                .error(R.drawable.face_24dp_fill0_wght400_grad0_opsz24)
                                .crossfade(enable = true)
                                .build(),
                        contentScale = ContentScale.Crop,
                    )
                Image(
                    painter = painter,
                    contentDescription = reviewer.displayName,
                    modifier =
                        Modifier
                            .size(18.dp)
                            .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            }
            Text(
                text = reviewer.displayName,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (reviewer.asCodeOwner) {
                Text(
                    text = "Owner",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun PullRequestReviewRow(
    review: PrReviewItem,
    owner: String,
    repo: String,
    onAuthorClick: (String) -> Unit,
    onIssuePrLinkClick: (GitHubIssuePrLinkTarget) -> Unit,
) {
    val primerColors = MaterialTheme.primerColors
    val stateColor =
        when (review.state) {
            PrReviewState.APPROVED -> primerColors.fgOpen
            PrReviewState.CHANGES_REQUESTED -> primerColors.fgClosed
            PrReviewState.COMMENTED -> MaterialTheme.colorScheme.primary
            PrReviewState.DISMISSED,
            PrReviewState.PENDING,
            -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val stateIcon =
        when (review.state) {
            PrReviewState.APPROVED -> Icons.Default.CheckCircle
            PrReviewState.CHANGES_REQUESTED -> Icons.Default.Cancel
            PrReviewState.COMMENTED -> Icons.AutoMirrored.Filled.Comment
            PrReviewState.DISMISSED,
            PrReviewState.PENDING,
            -> Icons.Default.RemoveCircleOutline
        }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = stateIcon,
                    contentDescription = review.state.label,
                    tint = stateColor,
                    modifier = Modifier.size(16.dp),
                )
                AuthorChip(
                    login = review.authorLogin,
                    avatarUrl = review.authorAvatarUrl,
                    onClick = { onAuthorClick(review.authorLogin) },
                )
                Surface(
                    color = stateColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(
                        text = review.state.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = stateColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }

            Text(
                text = review.submittedAt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (review.body.isNotBlank()) {
            GoGitMarkdown(
                markdown = review.body,
                owner = owner,
                repo = repo,
                onIssuePrLinkClick = onIssuePrLinkClick,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun DevelopmentLinksSection(
    detail: IssuePrDetailUiModel,
    isBusy: Boolean,
    onLinkedItemClick: (LinkedIssuePrItem) -> Unit,
    onLinkedBranchClick: (LinkedBranchItem) -> Unit,
    onOpenCreateBranchDialog: () -> Unit,
    onCreatePrFromIssue: (String) -> Unit,
) {
    val totalCount = detail.linkedItems.size + detail.linkedBranches.size
    val isOpenIssue = !detail.isPullRequest && detail.state == IssuePrState.OPEN
    val sectionTitle =
        when {
            detail.isPullRequest && detail.linkedItems.any { it.relationship != LinkedItemRelationship.MENTIONED } ->
                "Development"
            !detail.isPullRequest -> "Development"
            else -> "Referenced by"
        }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.baseline_link_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = sectionTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (totalCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(
                        text = totalCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            if (isOpenIssue && detail.viewerCanCreateBranch) {
                TextButton(
                    onClick = onOpenCreateBranchDialog,
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = "Create branch",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }

        if (totalCount == 0 && isOpenIssue) {
            Text(
                text = "No pull requests or branches linked yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (totalCount > 0) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                detail.linkedItems.forEach { item ->
                    LinkedIssuePrRow(
                        item = item,
                        parentIsPullRequest = detail.isPullRequest,
                        onClick = { onLinkedItemClick(item) },
                    )
                }
                detail.linkedBranches.forEach { branch ->
                    LinkedBranchRow(
                        branch = branch,
                        showCreatePrAction = isOpenIssue,
                        isBusy = isBusy,
                        onClick = { onLinkedBranchClick(branch) },
                        onCreatePrClick = { onCreatePrFromIssue(branch.name) },
                    )
                }
            }
        }

        if (isOpenIssue && detail.linkedBranches.isEmpty()) {
            OutlinedButton(
                onClick = { onCreatePrFromIssue("") },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = "Open pull request for #${detail.number}")
            }
        }
    }
}

@Composable
private fun LinkedIssuePrRow(
    item: LinkedIssuePrItem,
    parentIsPullRequest: Boolean,
    onClick: () -> Unit,
) {
    val iconRes =
        if (item.isPullRequest) {
            when (item.state) {
                IssuePrState.OPEN -> R.drawable.git_pull_request_merge
                IssuePrState.MERGED -> R.drawable.git_pull_request_svgrepo_com
                IssuePrState.CLOSED -> R.drawable.git_pull_request_closed_svgrepo_com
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
        when {
            item.isPullRequest && item.isDraft -> MaterialTheme.colorScheme.onSurfaceVariant
            item.isPullRequest && item.state == IssuePrState.OPEN -> primerColors.fgOpen
            item.isPullRequest && item.state == IssuePrState.MERGED -> primerColors.fgDone
            item.isPullRequest -> primerColors.fgClosed
            item.state == IssuePrState.OPEN -> primerColors.fgOpen
            else -> primerColors.fgDone
        }

    val relationLabel =
        when (item.relationship) {
            LinkedItemRelationship.CLOSED_BY -> if (parentIsPullRequest) "Closed" else "Closed by"
            LinkedItemRelationship.CLOSES -> "Closes"
            LinkedItemRelationship.CONNECTED -> "Linked"
            LinkedItemRelationship.MENTIONED -> "Mentioned"
        }

    val relationColor =
        when (item.relationship) {
            LinkedItemRelationship.CLOSED_BY -> primerColors.fgDone
            LinkedItemRelationship.CLOSES,
            LinkedItemRelationship.CONNECTED,
            -> primerColors.fgOpen
            LinkedItemRelationship.MENTIONED -> MaterialTheme.colorScheme.onSurfaceVariant
        }

    val refText =
        if (item.isCrossRepository) {
            "${item.owner}/${item.repo}#${item.number}"
        } else {
            "#${item.number}"
        }

    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(10.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(iconRes),
                contentDescription = item.state.name,
                tint = iconTint,
                modifier = Modifier.size(16.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = refText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        color = relationColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = relationLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = relationColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                    if (item.isDraft) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "Draft",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                            )
                        }
                    }
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Open $refText",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun LinkedBranchRow(
    branch: LinkedBranchItem,
    showCreatePrAction: Boolean,
    isBusy: Boolean,
    onClick: () -> Unit,
    onCreatePrClick: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(10.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.branch_svgrepo_com),
                contentDescription = "Linked branch",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = branch.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Linked branch",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (showCreatePrAction) {
                TextButton(
                    onClick = onCreatePrClick,
                    enabled = !isBusy,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = "Create PR",
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "View branch commits",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun CreateLinkedBranchDialog(
    issueNumber: Int,
    issueTitle: String,
    defaultBranchName: String,
    isCreating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var branchName by rememberSaveable(issueNumber, issueTitle) {
        mutableStateOf(suggestLinkedBranchName(issueNumber = issueNumber, title = issueTitle))
    }
    val hasWhitespace = branchName.any { it.isWhitespace() }
    val canSubmit = !isCreating && branchName.isNotBlank() && !hasWhitespace

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Create branch for #$issueNumber") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text =
                        "Creates a branch from ${defaultBranchName.ifBlank { "default branch" }} " +
                            "and links it to this issue.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = branchName,
                    onValueChange = { branchName = it },
                    label = { Text("Branch name") },
                    singleLine = true,
                    isError = hasWhitespace,
                    supportingText =
                        if (hasWhitespace) {
                            { Text("Branch name cannot contain spaces.") }
                        } else {
                            null
                        },
                    enabled = !isCreating,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(branchName) },
                enabled = canSubmit,
            ) {
                if (isCreating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(text = "Create branch")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isCreating,
            ) {
                Text(text = "Cancel")
            }
        },
    )
}

@Composable
private fun SubmitPullRequestReviewDialog(
    prNumber: Int,
    viewerDidAuthor: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (PrReviewEvent, String) -> Unit,
) {
    var selectedEvent by rememberSaveable(prNumber) { mutableStateOf(PrReviewEvent.COMMENT) }
    var reviewBody by rememberSaveable(prNumber) { mutableStateOf("") }
    val canSubmit = !isSubmitting && (!selectedEvent.requiresBody || reviewBody.isNotBlank())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Submit review (#$prNumber)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PrReviewEvent.entries.forEach { event ->
                    val enabled = !viewerDidAuthor || event == PrReviewEvent.COMMENT
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = enabled && !isSubmitting) {
                                    selectedEvent = event
                                }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selectedEvent == event,
                            onClick = { selectedEvent = event },
                            enabled = enabled && !isSubmitting,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = event.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color =
                                    if (enabled) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    },
                            )
                            Text(
                                text = event.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (viewerDidAuthor) {
                    Text(
                        text = "You can't approve or request changes on your own pull request.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = reviewBody,
                    onValueChange = { reviewBody = it },
                    label = {
                        Text(
                            text =
                                if (selectedEvent.requiresBody) {
                                    "Leave a comment (required)"
                                } else {
                                    "Leave a comment (optional)"
                                },
                        )
                    },
                    enabled = !isSubmitting,
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(selectedEvent, reviewBody) },
                enabled = canSubmit,
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(text = "Submit review")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSubmitting,
            ) {
                Text(text = "Cancel")
            }
        },
    )
}

@Preview(showBackground = true)
@Composable
private fun PullRequestReviewsExpandedPreview() {
    GoGitTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            PullRequestReviewsSection(
                detail =
                    IssuePrDetailUiModel(
                        id = "preview-reviews",
                        number = 42,
                        title = "Sample PR",
                        body = "",
                        state = IssuePrState.OPEN,
                        isPullRequest = true,
                        createdAt = "today",
                        authorLogin = "jitendra",
                        authorAvatarUrl = "",
                        labels = emptyList(),
                        comments = emptyList(),
                        viewerCanClose = true,
                        viewerCanReopen = false,
                        reviewDecision = PrReviewDecision.CHANGES_REQUESTED,
                        requestedReviewers =
                            listOf(
                                PrRequestedReviewer(
                                    displayName = "alice",
                                    avatarUrl = "",
                                    asCodeOwner = true,
                                ),
                                PrRequestedReviewer(
                                    displayName = "android-core",
                                    avatarUrl = "",
                                    isTeam = true,
                                ),
                            ),
                        reviews =
                            listOf(
                                PrReviewItem(
                                    id = "r1",
                                    authorLogin = "bob",
                                    authorAvatarUrl = "",
                                    state = PrReviewState.CHANGES_REQUESTED,
                                    body = "Please add unit tests for pagination errors.",
                                    submittedAt = "15 minutes ago",
                                ),
                                PrReviewItem(
                                    id = "r2",
                                    authorLogin = "carol",
                                    authorAvatarUrl = "",
                                    state = PrReviewState.APPROVED,
                                    body = "",
                                    submittedAt = "1 hour ago",
                                ),
                            ),
                    ),
                owner = "octocat",
                repo = "hello-world",
                isBusy = false,
                onAuthorClick = {},
                onOpenReviewDialog = {},
                onIssuePrLinkClick = {},
                initialExpanded = true,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PullRequestChecksExpandedPreview() {
    GoGitTheme {
        Surface(modifier = Modifier.padding(16.dp)) {
            PullRequestChecksSection(
                prId = "preview-pr",
                initialExpanded = true,
                checks =
                    PrChecksRollup(
                        overallStatus = PrCheckStatus.FAILED,
                        totalCount = 4,
                        items =
                            listOf(
                                PrCheckItem(
                                    name = "Android CI / ktlintCheck",
                                    status = PrCheckStatus.FAILED,
                                    appName = "GitHub Actions",
                                    summary = "2 formatting violations",
                                    detailsUrl = "https://github.com/octocat/hello-world/actions/runs/1",
                                    isRequired = true,
                                ),
                                PrCheckItem(
                                    name = "assembleDebug",
                                    status = PrCheckStatus.PENDING,
                                    appName = "GitHub Actions",
                                    summary = "Running build...",
                                    detailsUrl = "https://github.com/octocat/hello-world/actions/runs/2",
                                    isRequired = false,
                                ),
                                PrCheckItem(
                                    name = "GitGuardian Security Checks",
                                    status = PrCheckStatus.PASSED,
                                    appName = "GitGuardian",
                                    summary = "No secrets detected",
                                    detailsUrl = "https://dashboard.gitguardian.com",
                                    isRequired = true,
                                ),
                                PrCheckItem(
                                    name = "Codecov",
                                    status = PrCheckStatus.NEUTRAL,
                                    appName = "Codecov",
                                    summary = "Skipped",
                                    detailsUrl = null,
                                    isRequired = false,
                                ),
                            ),
                    ),
                onCheckClick = {},
            )
        }
    }
}

@Composable
private fun PrCommitsTabContent(
    state: UiState<PrCommitsUiModel>,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onCommitClick: (PrCommitItem) -> Unit,
    onAuthorClick: (String) -> Unit,
    onCopySha: (PrCommitItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        when (state) {
            is UiState.Loading -> CircularProgressIndicator()

            is UiState.Error ->
                OfflineError(
                    message = state.message,
                    retryHandler = onRetry,
                )

            is UiState.Empty ->
                Text(
                    text = "No commits found in this pull request.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontStyle = FontStyle.Italic,
                    modifier = Modifier.padding(16.dp),
                )

            is UiState.Content<*> -> {
                val model = state.data as PrCommitsUiModel
                val groups = remember(model.commits) { groupPrCommitsByDate(model.commits) }
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "commits_summary") {
                        val summaryText =
                            if (model.totalCount > model.commits.size) {
                                "Showing ${model.commits.size} of ${model.totalCount} commits"
                            } else {
                                "${model.totalCount} ${if (model.totalCount == 1) "commit" else "commits"} in this pull request"
                            }
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    items(
                        items = groups,
                        key = { it.dateHeader },
                    ) { group ->
                        PrCommitDateGroupCard(
                            group = group,
                            onCommitClick = onCommitClick,
                            onAuthorClick = onAuthorClick,
                            onCopySha = onCopySha,
                        )
                    }

                    if (model.hasNextPage) {
                        item(key = "load_more_commits") {
                            OutlinedButton(
                                onClick = onLoadMore,
                                enabled = !model.isLoadingMore,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                if (model.isLoadingMore) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(text = "Load more commits")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrCommitDateGroupCard(
    group: PrCommitGroup,
    onCommitClick: (PrCommitItem) -> Unit,
    onAuthorClick: (String) -> Unit,
    onCopySha: (PrCommitItem) -> Unit,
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
                PrCommitRow(
                    commit = commit,
                    onClick = { onCommitClick(commit) },
                    onAuthorClick = onAuthorClick,
                    onCopySha = { onCopySha(commit) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrCommitRow(
    commit: PrCommitItem,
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
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )

            if (commit.body.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp),
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { bodyExpanded = !bodyExpanded },
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreHoriz,
                        contentDescription =
                            if (bodyExpanded) {
                                "Hide commit description"
                            } else {
                                "Show commit description"
                            },
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp).size(16.dp),
                    )
                }
            }

            commit.checkStatus?.let { status ->
                CheckStatusIcon(
                    status = status,
                    modifier = Modifier.padding(top = 2.dp).size(16.dp),
                )
            }
        }

        AnimatedVisibility(visible = bodyExpanded && commit.body.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(8.dp),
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
                val painter =
                    rememberAsyncImagePainter(
                        model =
                            ImageRequest
                                .Builder(LocalContext.current)
                                .data(commit.authorAvatarUrl)
                                .placeholder(R.drawable.face_24dp_fill0_wght400_grad0_opsz24)
                                .error(R.drawable.face_24dp_fill0_wght400_grad0_opsz24)
                                .crossfade(enable = true)
                                .build(),
                        contentScale = ContentScale.Crop,
                    )
                Image(
                    painter = painter,
                    contentDescription = commit.authorDisplayName,
                    modifier =
                        Modifier
                            .size(18.dp)
                            .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
                Text(
                    text = commit.authorLogin.ifBlank { commit.authorDisplayName },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (commit.committedAt.isNotBlank()) {
                    Text(
                        text = "· ${commit.committedAt}",
                        style = MaterialTheme.typography.bodySmall,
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
                        color = primerColors.bgOpenMuted,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Verified,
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

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp),
                    modifier =
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onCopySha),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = commit.shortSha,
                            style =
                                MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.primary,
                                ),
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

        if (commit.additions > 0 || commit.deletions > 0 || commit.changedFiles != null) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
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
                commit.changedFiles?.let { filesCount ->
                    Text(
                        text = "$filesCount ${if (filesCount == 1) "file" else "files"} changed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PrCommitsTabPreview() {
    GoGitTheme {
        Surface {
            PrCommitsTabContent(
                state =
                    UiState.Content(
                        PrCommitsUiModel(
                            totalCount = 2,
                            hasNextPage = false,
                            endCursor = null,
                            commits =
                                listOf(
                                    PrCommitItem(
                                        oid = "acb9b85ec5e0d8558e30e457cd45e9c13a01a844",
                                        shortSha = "acb9b85",
                                        headline = "feat: Add create pull request flow using GraphQL",
                                        body = "- Add compareBranches and createPullRequest queries\n- Build CreatePullRequestScreen",
                                        authorLogin = "jk2pr",
                                        authorDisplayName = "Jitendra",
                                        authorAvatarUrl = "",
                                        dateHeader = "Today",
                                        committedAt = "2 hours ago",
                                        committedAtMillis = 0L,
                                        additions = 2637,
                                        deletions = 14,
                                        changedFiles = 13,
                                        isVerified = false,
                                        checkStatus = PrCheckStatus.PASSED,
                                    ),
                                    PrCommitItem(
                                        oid = "fa166f1234567890abcdef1234567890abcdef12",
                                        shortSha = "fa166f1",
                                        headline = "feat: Add PR sidebar options and fix checks, timestamps, and comment counts",
                                        body = "",
                                        authorLogin = "jk2pr",
                                        authorDisplayName = "Jitendra",
                                        authorAvatarUrl = "",
                                        dateHeader = "Today",
                                        committedAt = "12 minutes ago",
                                        committedAtMillis = 1L,
                                        additions = 2251,
                                        deletions = 213,
                                        changedFiles = 19,
                                        isVerified = true,
                                        checkStatus = PrCheckStatus.PASSED,
                                    ),
                                ),
                        ),
                    ),
                onRetry = {},
                onLoadMore = {},
                onCommitClick = {},
                onAuthorClick = {},
                onCopySha = {},
            )
        }
    }
}
