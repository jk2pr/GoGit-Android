package com.jk.gogit.pullrequest

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.jk.gogit.R
import com.jk.gogit.UiState
import com.jk.gogit.components.GoGitMarkdown
import com.jk.gogit.components.GoGitSnackbarVisuals
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.components.localproviders.LocalSnackBarHostState
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.ui.theme.GoGitTheme
import com.jk.gogit.ui.theme.primerColors
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

private enum class CreatePrPickerTarget {
    BASE_REPO,
    BASE_BRANCH,
    HEAD_BRANCH,
    REVIEWERS,
    ASSIGNEES,
    LABELS,
    MILESTONE,
    CLOSING_ISSUES,
}

@Composable
fun CreatePullRequestScreen(
    owner: String = "",
    repoName: String = "",
    initialHeadBranch: String = "",
    initialLinkedIssueNumber: Int = 0,
    onPullRequestCreated: () -> Unit = {},
) {
    if (owner.isBlank() || repoName.isBlank()) {
        Page {
            OfflineError(message = "Repository details are unavailable.")
        }
        return
    }

    val navController = LocalNavController.current
    val snackbarHostState = LocalSnackBarHostState.current
    val coroutineScope = rememberCoroutineScope()
    val viewModel =
        koinViewModel<CreatePullRequestViewModel>(
            parameters = { parametersOf(owner, repoName, initialHeadBranch, initialLinkedIssueNumber) },
        )

    val contextState by viewModel.contextStateFlow.collectAsState()
    val formState by viewModel.formStateFlow.collectAsState()
    val comparisonState by viewModel.comparisonStateFlow.collectAsState()
    val submitState by viewModel.submitStateFlow.collectAsState()
    val createdPr by viewModel.createdPrFlow.collectAsState()

    LaunchedEffect(submitState) {
        val error = submitState as? CreatePrSubmitState.Error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(GoGitSnackbarVisuals.Error(error.message))
        viewModel.clearSubmitError()
    }

    LaunchedEffect(createdPr) {
        val pr = createdPr ?: return@LaunchedEffect
        val targetBaseRepo = formState?.baseRepo
        val targetOwner = targetBaseRepo?.owner ?: owner
        val targetRepo = targetBaseRepo?.name ?: repoName
        pr.metadataWarning?.let { warning ->
            coroutineScope.launch {
                snackbarHostState.showSnackbar(GoGitSnackbarVisuals.Error(warning))
            }
        }
        viewModel.consumeCreatedPr()
        onPullRequestCreated()
        navController.navigate(
            AppRoute.IssuePrDetail(
                owner = targetOwner,
                repoName = targetRepo,
                number = pr.number,
                isPullRequest = true,
            ),
        ) {
            popUpTo<AppRoute.CreatePullRequest> {
                inclusive = true
            }
        }
    }

    Page(
        title = {
            Column {
                Text(
                    text = "Open a pull request",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "$owner/$repoName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        when (val result = contextState) {
            is UiState.Loading -> CircularProgressIndicator()

            is UiState.Error ->
                OfflineError(
                    message = result.message,
                    retryHandler = { viewModel.loadContext() },
                )

            is UiState.Empty -> Unit

            is UiState.Content<*> -> {
                val form = formState
                val viewer = (result.data as? CreatePrContextUiModel)?.viewer
                if (form == null) {
                    CircularProgressIndicator()
                } else {
                    CreatePullRequestContent(
                        form = form,
                        viewer = viewer,
                        comparisonState = comparisonState,
                        isSubmitting = submitState is CreatePrSubmitState.Submitting,
                        onSelectBaseRepo = viewModel::selectBaseRepository,
                        onSelectBaseBranch = viewModel::selectBaseBranch,
                        onSelectHeadBranch = viewModel::selectHeadBranch,
                        onRetryComparison = viewModel::retryComparison,
                        onTitleChange = viewModel::updateTitle,
                        onBodyChange = viewModel::updateBody,
                        onSubmitModeChange = viewModel::updateSubmitMode,
                        onMaintainerCanModifyChange = viewModel::updateMaintainerCanModify,
                        onToggleReviewerUser = viewModel::toggleReviewerUser,
                        onToggleReviewerTeam = viewModel::toggleReviewerTeam,
                        onToggleAssignee = viewModel::toggleAssignee,
                        onAssignYourself = viewModel::assignYourself,
                        onToggleLabel = viewModel::toggleLabel,
                        onSelectMilestone = viewModel::selectMilestone,
                        onToggleClosingIssue = viewModel::toggleClosingIssue,
                        onSubmit = viewModel::submitPullRequest,
                        onOpenExistingPr = { existingNumber ->
                            navController.navigate(
                                AppRoute.IssuePrDetail(
                                    owner = form.baseRepo.owner,
                                    repoName = form.baseRepo.name,
                                    number = existingNumber,
                                    isPullRequest = true,
                                ),
                            )
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreatePullRequestContent(
    form: CreatePullRequestFormState,
    viewer: CreatePrUserOption?,
    comparisonState: CreatePrComparisonState,
    isSubmitting: Boolean,
    onSelectBaseRepo: (CreatePrRepoTarget) -> Unit,
    onSelectBaseBranch: (String) -> Unit,
    onSelectHeadBranch: (String) -> Unit,
    onRetryComparison: () -> Unit,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onSubmitModeChange: (CreatePrSubmitMode) -> Unit,
    onMaintainerCanModifyChange: (Boolean) -> Unit,
    onToggleReviewerUser: (String) -> Unit,
    onToggleReviewerTeam: (String) -> Unit,
    onToggleAssignee: (String) -> Unit,
    onAssignYourself: () -> Unit,
    onToggleLabel: (String) -> Unit,
    onSelectMilestone: (String?) -> Unit,
    onToggleClosingIssue: (Int) -> Unit,
    onSubmit: () -> Unit,
    onOpenExistingPr: (Int) -> Unit,
) {
    var activePicker by remember { mutableStateOf<CreatePrPickerTarget?>(null) }
    val modalSheetState = rememberModalBottomSheetState()
    val coroutineScope = rememberCoroutineScope()

    val dismissPicker: () -> Unit = {
        coroutineScope.launch { modalSheetState.hide() }.invokeOnCompletion {
            activePicker = null
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CompareSelectorCard(
            form = form,
            onOpenBaseRepoPicker = { activePicker = CreatePrPickerTarget.BASE_REPO },
            onOpenBaseBranchPicker = { activePicker = CreatePrPickerTarget.BASE_BRANCH },
            onOpenHeadBranchPicker = { activePicker = CreatePrPickerTarget.HEAD_BRANCH },
        )

        when (comparisonState) {
            is CreatePrComparisonState.Idle -> {
                ComparisonInfoCard(
                    title = "Choose a compare branch",
                    subtitle =
                        "Select the branch with your changes to compare against " +
                            "${form.baseRepo.nameWithOwner}:${form.baseBranch}.",
                )
            }

            is CreatePrComparisonState.SameBranch -> {
                ComparisonInfoCard(
                    title = "There isn't anything to compare.",
                    subtitle = "Choose two different branches to compare changes.",
                )
            }

            is CreatePrComparisonState.Loading -> {
                OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Comparing ${form.baseBranch} and ${form.headBranch}...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            is CreatePrComparisonState.Error -> {
                OutlinedCard(
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Unable to compare branches",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            text = comparisonState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(
                            onClick = onRetryComparison,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }

            is CreatePrComparisonState.Loaded -> {
                val comparison = comparisonState.comparison
                val existingOpenPr = comparison.existingOpenPr
                if (existingOpenPr != null) {
                    ExistingOpenPrCard(
                        existingPr = existingOpenPr,
                        onOpenPr = { onOpenExistingPr(existingOpenPr.number) },
                    )
                } else if (!comparison.hasChangesToCompare) {
                    ComparisonInfoCard(
                        title = "There isn't anything to compare.",
                        subtitle =
                            "${form.baseBranch} is up to date with all commits from " +
                                "${form.headBranch}.",
                    )
                } else {
                    ComparisonSummaryCard(
                        comparison = comparison,
                    )

                    PullRequestFormCard(
                        form = form,
                        isSubmitting = isSubmitting,
                        onTitleChange = onTitleChange,
                        onBodyChange = onBodyChange,
                    )

                    PullRequestOptionsCard(
                        form = form,
                        viewer = viewer,
                        enabled = !isSubmitting,
                        onOpenReviewersPicker = { activePicker = CreatePrPickerTarget.REVIEWERS },
                        onOpenAssigneesPicker = { activePicker = CreatePrPickerTarget.ASSIGNEES },
                        onAssignYourself = onAssignYourself,
                        onOpenLabelsPicker = { activePicker = CreatePrPickerTarget.LABELS },
                        onOpenMilestonePicker = { activePicker = CreatePrPickerTarget.MILESTONE },
                    )

                    PullRequestDevelopmentCard(
                        form = form,
                        enabled = !isSubmitting,
                        onOpenClosingIssuesPicker = { activePicker = CreatePrPickerTarget.CLOSING_ISSUES },
                        onRemoveClosingIssue = onToggleClosingIssue,
                    )

                    PullRequestSubmitCard(
                        form = form,
                        isSubmitting = isSubmitting,
                        onSubmitModeChange = onSubmitModeChange,
                        onMaintainerCanModifyChange = onMaintainerCanModifyChange,
                        onSubmit = onSubmit,
                    )
                }
            }
        }
    }

    val picker = activePicker
    if (picker != null) {
        when (picker) {
            CreatePrPickerTarget.BASE_REPO -> {
                RepoTargetPickerSheet(
                    sheetState = modalSheetState,
                    repos = form.availableBaseRepos,
                    selectedRepoId = form.baseRepo.id,
                    onSelect = { repoTarget ->
                        onSelectBaseRepo(repoTarget)
                        dismissPicker()
                    },
                    onDismiss = { activePicker = null },
                )
            }

            CreatePrPickerTarget.BASE_BRANCH -> {
                BranchPickerSheet(
                    sheetState = modalSheetState,
                    title = "Choose base branch",
                    branches = form.baseRepo.branches,
                    defaultBranch = form.baseRepo.defaultBranch,
                    selectedBranch = form.baseBranch,
                    onSelect = { branch ->
                        onSelectBaseBranch(branch)
                        dismissPicker()
                    },
                    onDismiss = { activePicker = null },
                )
            }

            CreatePrPickerTarget.HEAD_BRANCH -> {
                BranchPickerSheet(
                    sheetState = modalSheetState,
                    title = "Choose compare branch",
                    branches = form.headRepo.branches,
                    defaultBranch = form.headRepo.defaultBranch,
                    selectedBranch = form.headBranch,
                    onSelect = { branch ->
                        onSelectHeadBranch(branch)
                        dismissPicker()
                    },
                    onDismiss = { activePicker = null },
                )
            }

            CreatePrPickerTarget.REVIEWERS -> {
                val eligibleUsers =
                    remember(form.baseRepo.assignableUsers, viewer?.id) {
                        form.baseRepo.assignableUsers.filter { user ->
                            viewer == null || user.id != viewer.id
                        }
                    }
                ReviewerPickerSheet(
                    sheetState = modalSheetState,
                    users = eligibleUsers,
                    teams = form.baseRepo.teams,
                    selectedUserIds = form.selectedReviewerUserIds,
                    selectedTeamIds = form.selectedReviewerTeamIds,
                    excludedViewerOnly =
                        form.baseRepo.assignableUsers.isNotEmpty() &&
                            eligibleUsers.isEmpty() &&
                            form.baseRepo.teams.isEmpty(),
                    onToggleUser = onToggleReviewerUser,
                    onToggleTeam = onToggleReviewerTeam,
                    onDone = dismissPicker,
                    onDismiss = { activePicker = null },
                )
            }

            CreatePrPickerTarget.ASSIGNEES -> {
                AssigneePickerSheet(
                    sheetState = modalSheetState,
                    users = form.baseRepo.assignableUsers,
                    viewer = viewer,
                    selectedUserIds = form.selectedAssigneeIds,
                    onToggleUser = onToggleAssignee,
                    onAssignYourself = onAssignYourself,
                    onDone = dismissPicker,
                    onDismiss = { activePicker = null },
                )
            }

            CreatePrPickerTarget.LABELS -> {
                LabelPickerSheet(
                    sheetState = modalSheetState,
                    labels = form.baseRepo.labels,
                    selectedLabelIds = form.selectedLabelIds,
                    onToggleLabel = onToggleLabel,
                    onDone = dismissPicker,
                    onDismiss = { activePicker = null },
                )
            }

            CreatePrPickerTarget.MILESTONE -> {
                MilestonePickerSheet(
                    sheetState = modalSheetState,
                    milestones = form.baseRepo.milestones,
                    selectedMilestoneId = form.selectedMilestoneId,
                    onSelectMilestone = { milestoneId ->
                        onSelectMilestone(milestoneId)
                        dismissPicker()
                    },
                    onDismiss = { activePicker = null },
                )
            }

            CreatePrPickerTarget.CLOSING_ISSUES -> {
                ClosingIssuePickerSheet(
                    sheetState = modalSheetState,
                    openIssues = form.baseRepo.openIssues,
                    selectedIssueNumbers = form.selectedClosingIssueNumbers,
                    onToggleIssue = onToggleClosingIssue,
                    onDone = dismissPicker,
                    onDismiss = { activePicker = null },
                )
            }
        }
    }
}

@Composable
private fun CompareSelectorCard(
    form: CreatePullRequestFormState,
    onOpenBaseRepoPicker: () -> Unit,
    onOpenBaseBranchPicker: () -> Unit,
    onOpenHeadBranchPicker: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.git_pull_request_merge),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "Comparing changes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (form.availableBaseRepos.size > 1) {
                SelectorChipRow(
                    value = form.baseRepo.nameWithOwner,
                    onClick = onOpenBaseRepoPicker,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BranchChip(
                    prefix = "base",
                    branch = form.baseBranch.ifBlank { "Select" },
                    modifier = Modifier.weight(1f),
                    onClick = onOpenBaseBranchPicker,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "pull into",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                val headDisplay =
                    when {
                        form.headBranch.isBlank() -> "Choose branch"
                        form.isCrossRepo -> "${form.headRepo.owner}:${form.headBranch}"
                        else -> form.headBranch
                    }
                BranchChip(
                    prefix = "compare",
                    branch = headDisplay,
                    isPlaceholder = form.headBranch.isBlank(),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenHeadBranchPicker,
                )
            }
        }
    }
}

@Composable
private fun SelectorChipRow(
    value: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "base repository",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Select base repository",
            )
        }
    }
}

@Composable
private fun BranchChip(
    prefix: String,
    branch: String,
    modifier: Modifier = Modifier,
    isPlaceholder: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier =
            modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(id = R.drawable.branch_svgrepo_com),
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = prefix,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = branch,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isPlaceholder) FontWeight.Normal else FontWeight.Medium,
                    color =
                        if (isPlaceholder) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = "Change $prefix branch",
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun ComparisonInfoCard(
    title: String,
    subtitle: String,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ExistingOpenPrCard(
    existingPr: ExistingOpenPrUiModel,
    onOpenPr: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "A pull request already exists for these branches",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "#${existingPr.number} · ${existingPr.title}",
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (existingPr.authorLogin.isNotBlank()) {
                Text(
                    text =
                        buildString {
                            append("Opened by ${existingPr.authorLogin}")
                            if (existingPr.isDraft) append(" · Draft")
                        },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(onClick = onOpenPr) {
                Text("View pull request #${existingPr.number}")
            }
        }
    }
}

@Composable
private fun ComparisonSummaryCard(comparison: BranchComparisonUiModel) {
    var commitsExpanded by rememberSaveable(comparison.totalCommits, comparison.aheadBy) {
        mutableStateOf(comparison.commits.size <= 3)
    }
    val commitsLabel = if (comparison.totalCommits == 1) "1 commit" else "${comparison.totalCommits} commits"
    val behindSuffix = if (comparison.behindBy > 0) " · ${comparison.behindBy} behind" else ""

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { commitsExpanded = !commitsExpanded }
                        .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = MaterialTheme.primerColors.fgOpen,
                    modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Able to merge · $commitsLabel ahead$behindSuffix",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (comparison.totalCommits > comparison.commits.size) {
                        Text(
                            text = "Showing ${comparison.commits.size} of ${comparison.totalCommits} commits",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (comparison.commits.isNotEmpty()) {
                    Icon(
                        imageVector =
                            if (commitsExpanded) {
                                Icons.Default.KeyboardArrowUp
                            } else {
                                Icons.Default.KeyboardArrowDown
                            },
                        contentDescription = if (commitsExpanded) "Collapse commits" else "Expand commits",
                    )
                }
            }

            if (commitsExpanded && comparison.commits.isNotEmpty()) {
                HorizontalDivider()
                comparison.commits.forEachIndexed { index, commit ->
                    if (index > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.commit_svgrepo_com),
                            contentDescription = null,
                            modifier =
                                Modifier
                                    .padding(top = 2.dp)
                                    .size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = commit.headline,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val meta =
                                listOfNotNull(
                                    commit.authorLogin.takeIf { it.isNotBlank() },
                                    commit.authoredAt.takeIf { it.isNotBlank() },
                                ).joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = commit.abbreviatedOid,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PullRequestFormCard(
    form: CreatePullRequestFormState,
    isSubmitting: Boolean,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = form.title,
                onValueChange = onTitleChange,
                label = { Text("Title") },
                placeholder = { Text("Title") },
                singleLine = true,
                enabled = !isSubmitting,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val tabs = listOf("Write", "Preview")
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    tabs.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            shape =
                                SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = tabs.size,
                                ),
                            label = { Text(label) },
                        )
                    }
                }

                if (selectedTabIndex == 0) {
                    OutlinedTextField(
                        value = form.body,
                        onValueChange = onBodyChange,
                        label = { Text("Description") },
                        placeholder = { Text("Add a description (Markdown supported)") },
                        minLines = 5,
                        maxLines = 10,
                        enabled = !isSubmitting,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp),
                    ) {
                        Box(modifier = Modifier.padding(12.dp)) {
                            if (form.body.isBlank()) {
                                Text(
                                    text = "Nothing to preview",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                GoGitMarkdown(
                                    markdown = form.body,
                                    modifier = Modifier.fillMaxWidth(),
                                    owner = form.baseRepo.owner,
                                    repo = form.baseRepo.name,
                                    branch = form.headBranch,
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
private fun PullRequestOptionsCard(
    form: CreatePullRequestFormState,
    viewer: CreatePrUserOption?,
    enabled: Boolean,
    onOpenReviewersPicker: () -> Unit,
    onOpenAssigneesPicker: () -> Unit,
    onAssignYourself: () -> Unit,
    onOpenLabelsPicker: () -> Unit,
    onOpenMilestonePicker: () -> Unit,
) {
    if (!form.baseRepo.canManageMetadata) {
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text =
                        "Reviewers, assignees, labels, and milestones require triage or write " +
                            "access on ${form.baseRepo.nameWithOwner}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    val selectedReviewerUsers =
        remember(form.baseRepo.assignableUsers, form.selectedReviewerUserIds) {
            form.baseRepo.assignableUsers.filter { it.id in form.selectedReviewerUserIds }
        }
    val selectedReviewerTeams =
        remember(form.baseRepo.teams, form.selectedReviewerTeamIds) {
            form.baseRepo.teams.filter { it.id in form.selectedReviewerTeamIds }
        }
    val selectedAssignees =
        remember(form.baseRepo.assignableUsers, form.selectedAssigneeIds) {
            form.baseRepo.assignableUsers.filter { it.id in form.selectedAssigneeIds }
        }
    val selectedLabels =
        remember(form.baseRepo.labels, form.selectedLabelIds) {
            form.baseRepo.labels.filter { it.id in form.selectedLabelIds }
        }
    val selectedMilestone =
        remember(form.baseRepo.milestones, form.selectedMilestoneId) {
            form.baseRepo.milestones.firstOrNull { it.id == form.selectedMilestoneId }
        }
    val canAssignSelf =
        viewer != null &&
            form.baseRepo.assignableUsers.any { it.id == viewer.id } &&
            viewer.id !in form.selectedAssigneeIds

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            MetadataOptionRow(
                title = "Reviewers",
                enabled = enabled,
                onClick = onOpenReviewersPicker,
            ) {
                if (selectedReviewerUsers.isEmpty() && selectedReviewerTeams.isEmpty()) {
                    Text(
                        text = "No reviews — tap to request",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        selectedReviewerUsers.forEach { user ->
                            UserSelectionChip(
                                login = user.login,
                                avatarUrl = user.avatarUrl,
                            )
                        }
                        selectedReviewerTeams.forEach { team ->
                            TeamSelectionChip(slug = team.combinedSlug)
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            MetadataOptionRow(
                title = "Assignees",
                enabled = enabled,
                onClick = onOpenAssigneesPicker,
                headerAction = {
                    if (canAssignSelf) {
                        TextButton(
                            onClick = onAssignYourself,
                            enabled = enabled,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp),
                        ) {
                            Text(
                                text = "Assign yourself",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                },
            ) {
                if (selectedAssignees.isEmpty()) {
                    Text(
                        text = "No one assigned",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        selectedAssignees.forEach { user ->
                            UserSelectionChip(
                                login = user.login,
                                avatarUrl = user.avatarUrl,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            MetadataOptionRow(
                title = "Labels",
                enabled = enabled,
                onClick = onOpenLabelsPicker,
            ) {
                if (selectedLabels.isEmpty()) {
                    Text(
                        text = "None yet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        selectedLabels.forEach { label ->
                            CreatePrLabelPill(label = label)
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            MetadataOptionRow(
                title = "Milestone",
                enabled = enabled,
                onClick = onOpenMilestonePicker,
            ) {
                if (selectedMilestone == null) {
                    Text(
                        text = "No milestone",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text =
                            buildString {
                                append(selectedMilestone.title)
                                if (selectedMilestone.dueOn.isNotBlank()) {
                                    append(" · Due ${selectedMilestone.dueOn}")
                                }
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun PullRequestDevelopmentCard(
    form: CreatePullRequestFormState,
    enabled: Boolean,
    onOpenClosingIssuesPicker: () -> Unit,
    onRemoveClosingIssue: (Int) -> Unit,
) {
    val sortedSelectedNumbers =
        remember(form.selectedClosingIssueNumbers) {
            form.selectedClosingIssueNumbers.sorted()
        }
    val issuesByNumber =
        remember(form.baseRepo.openIssues) {
            form.baseRepo.openIssues.associateBy { it.number }
        }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        MetadataOptionRow(
            title = "Development · Closing issues",
            enabled = enabled,
            onClick = onOpenClosingIssuesPicker,
        ) {
            if (sortedSelectedNumbers.isEmpty()) {
                Text(
                    text = "Link open issues that this pull request will close",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        sortedSelectedNumbers.forEach { issueNumber ->
                            val issue = issuesByNumber[issueNumber]
                            val primerColors = MaterialTheme.primerColors
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = primerColors.bgOpenMuted,
                                border = BorderStroke(1.dp, primerColors.fgOpen.copy(alpha = 0.35f)),
                            ) {
                                Row(
                                    modifier =
                                        Modifier.padding(
                                            start = 8.dp,
                                            end = 4.dp,
                                            top = 4.dp,
                                            bottom = 4.dp,
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.issue_opened_16),
                                        contentDescription = null,
                                        tint = primerColors.fgOpen,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text =
                                            if (issue != null) {
                                                "#$issueNumber · ${issue.title}"
                                            } else {
                                                "#$issueNumber"
                                            },
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    IconButton(
                                        onClick = { onRemoveClosingIssue(issueNumber) },
                                        enabled = enabled,
                                        modifier = Modifier.size(20.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Unlink #$issueNumber",
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text =
                            "Appends ${sortedSelectedNumbers.joinToString(", ") { "Closes #$it" }} on submit",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun MetadataOptionRow(
    title: String,
    enabled: Boolean,
    onClick: () -> Unit,
    headerAction: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                headerAction()
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Configure $title",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        content()
    }
}

@Composable
internal fun UserSelectionChip(
    login: String,
    avatarUrl: String,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            UserAvatar(avatarUrl = avatarUrl, contentDescription = login, sizeDp = 20)
            Text(
                text = login,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TeamSelectionChip(slug: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Groups,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "@$slug",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun CreatePrLabelPill(label: CreatePrLabelOption) {
    val parsedColor =
        runCatching {
            Color("#${label.colorHex.removePrefix("#")}".toColorInt())
        }.getOrElse { MaterialTheme.colorScheme.primary }

    Surface(
        color = parsedColor.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, parsedColor.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(parsedColor),
            )
            Text(
                text = label.name,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun UserAvatar(
    avatarUrl: String,
    contentDescription: String,
    sizeDp: Int = 32,
) {
    Image(
        painter =
            rememberAsyncImagePainter(
                model =
                    ImageRequest
                        .Builder(LocalContext.current)
                        .data(avatarUrl.ifBlank { R.drawable.face_24dp_fill0_wght400_grad0_opsz24 })
                        .placeholder(R.drawable.face_24dp_fill0_wght400_grad0_opsz24)
                        .error(R.drawable.face_24dp_fill0_wght400_grad0_opsz24)
                        .crossfade(true)
                        .build(),
            ),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier =
            Modifier
                .size(sizeDp.dp)
                .clip(CircleShape),
    )
}

@Composable
private fun PullRequestSubmitCard(
    form: CreatePullRequestFormState,
    isSubmitting: Boolean,
    onSubmitModeChange: (CreatePrSubmitMode) -> Unit,
    onMaintainerCanModifyChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
) {
    var submitMenuExpanded by remember { mutableStateOf(false) }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (form.isCrossRepo) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = !isSubmitting) {
                                onMaintainerCanModifyChange(!form.maintainerCanModify)
                            },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = form.maintainerCanModify,
                        onCheckedChange = onMaintainerCanModifyChange,
                        enabled = !isSubmitting,
                    )
                    Text(
                        text = "Allow edits by maintainers",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onSubmit,
                    enabled = !isSubmitting && form.title.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = form.submitMode.label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box {
                    OutlinedButton(
                        onClick = { submitMenuExpanded = true },
                        enabled = !isSubmitting,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowDropDown,
                            contentDescription = "Choose pull request type",
                        )
                    }

                    DropdownMenu(
                        expanded = submitMenuExpanded,
                        onDismissRequest = { submitMenuExpanded = false },
                    ) {
                        CreatePrSubmitMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(
                                            text = mode.label,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = mode.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                trailingIcon = {
                                    if (form.submitMode == mode) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                },
                                onClick = {
                                    onSubmitModeChange(mode)
                                    submitMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReviewerPickerSheet(
    sheetState: androidx.compose.material3.SheetState,
    users: List<CreatePrUserOption>,
    teams: List<CreatePrTeamOption>,
    selectedUserIds: Set<String>,
    selectedTeamIds: Set<String>,
    excludedViewerOnly: Boolean,
    onToggleUser: (String) -> Unit,
    onToggleTeam: (String) -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    val filteredUsers =
        remember(users, query) {
            if (query.isBlank()) {
                users
            } else {
                val needle = query.trim()
                users.filter {
                    it.login.contains(needle, ignoreCase = true) ||
                        it.name.contains(needle, ignoreCase = true)
                }
            }
        }
    val filteredTeams =
        remember(teams, query) {
            if (query.isBlank()) {
                teams
            } else {
                val needle = query.trim()
                teams.filter {
                    it.name.contains(needle, ignoreCase = true) ||
                        it.combinedSlug.contains(needle, ignoreCase = true)
                }
            }
        }

    BackHandler(sheetState.isVisible) {
        coroutineScope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
        }
    }

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetHeaderRow(title = "Request reviewers", onDone = onDone)

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Type or choose a user or team...") },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (filteredUsers.isEmpty() && filteredTeams.isEmpty()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text =
                            if (excludedViewerOnly && query.isBlank()) {
                                "No eligible reviewers found.\nYou cannot request a review from yourself."
                            } else {
                                "No matching reviewers"
                            },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                ) {
                    itemsIndexed(filteredUsers, key = { _, user -> "u-${user.id}" }) { index, user ->
                        if (index > 0) {
                            HorizontalDivider()
                        }
                        SelectableUserRow(
                            user = user,
                            isViewer = false,
                            selected = user.id in selectedUserIds,
                            onClick = { onToggleUser(user.id) },
                        )
                    }
                    itemsIndexed(filteredTeams, key = { _, team -> "t-${team.id}" }) { index, team ->
                        if (index > 0 || filteredUsers.isNotEmpty()) {
                            HorizontalDivider()
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleTeam(team.id) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Groups,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "@${team.combinedSlug}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (team.name.isNotBlank()) {
                                    Text(
                                        text = team.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Checkbox(
                                checked = team.id in selectedTeamIds,
                                onCheckedChange = { onToggleTeam(team.id) },
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AssigneePickerSheet(
    sheetState: androidx.compose.material3.SheetState,
    users: List<CreatePrUserOption>,
    viewer: CreatePrUserOption?,
    selectedUserIds: Set<String>,
    onToggleUser: (String) -> Unit,
    onAssignYourself: () -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    val filteredUsers =
        remember(users, query) {
            if (query.isBlank()) {
                users
            } else {
                val needle = query.trim()
                users.filter {
                    it.login.contains(needle, ignoreCase = true) ||
                        it.name.contains(needle, ignoreCase = true)
                }
            }
        }
    val canAssignSelf =
        viewer != null &&
            users.any { it.id == viewer.id } &&
            viewer.id !in selectedUserIds

    BackHandler(sheetState.isVisible) {
        coroutineScope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
        }
    }

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetHeaderRow(title = "Assign up to 10 people", onDone = onDone)

            if (canAssignSelf) {
                FilledTonalButton(
                    onClick = onAssignYourself,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Assign yourself (${viewer.login})")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Type or choose a user...") },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (filteredUsers.isEmpty()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No matching assignees",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                ) {
                    itemsIndexed(filteredUsers, key = { _, user -> user.id }) { index, user ->
                        if (index > 0) {
                            HorizontalDivider()
                        }
                        SelectableUserRow(
                            user = user,
                            isViewer = viewer?.id == user.id,
                            selected = user.id in selectedUserIds,
                            onClick = { onToggleUser(user.id) },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SelectableUserRow(
    user: CreatePrUserOption,
    isViewer: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 10.dp, horizontal = 4.dp),
    ) {
        UserAvatar(avatarUrl = user.avatarUrl, contentDescription = user.login, sizeDp = 32)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isViewer) "${user.login} (you)" else user.login,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (user.name.isNotBlank() && !user.name.equals(user.login, ignoreCase = true)) {
                Text(
                    text = user.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Checkbox(
            checked = selected,
            onCheckedChange = { onClick() },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LabelPickerSheet(
    sheetState: androidx.compose.material3.SheetState,
    labels: List<CreatePrLabelOption>,
    selectedLabelIds: Set<String>,
    onToggleLabel: (String) -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    val filteredLabels =
        remember(labels, query) {
            if (query.isBlank()) {
                labels
            } else {
                val needle = query.trim()
                labels.filter {
                    it.name.contains(needle, ignoreCase = true) ||
                        it.description.contains(needle, ignoreCase = true)
                }
            }
        }

    BackHandler(sheetState.isVisible) {
        coroutineScope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
        }
    }

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetHeaderRow(title = "Apply labels", onDone = onDone)

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Filter labels...") },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (filteredLabels.isEmpty()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (labels.isEmpty()) "No labels in this repository" else "No matching labels",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                ) {
                    itemsIndexed(filteredLabels, key = { _, label -> label.id }) { index, label ->
                        if (index > 0) {
                            HorizontalDivider()
                        }
                        val parsedColor =
                            runCatching {
                                Color("#${label.colorHex.removePrefix("#")}".toColorInt())
                            }.getOrElse { MaterialTheme.colorScheme.primary }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleLabel(label.id) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(parsedColor),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (label.description.isNotBlank()) {
                                    Text(
                                        text = label.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Checkbox(
                                checked = label.id in selectedLabelIds,
                                onCheckedChange = { onToggleLabel(label.id) },
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MilestonePickerSheet(
    sheetState: androidx.compose.material3.SheetState,
    milestones: List<CreatePrMilestoneOption>,
    selectedMilestoneId: String?,
    onSelectMilestone: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    val filteredMilestones =
        remember(milestones, query) {
            if (query.isBlank()) {
                milestones
            } else {
                milestones.filter { it.title.contains(query.trim(), ignoreCase = true) }
            }
        }

    BackHandler(sheetState.isVisible) {
        coroutineScope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
        }
    }

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Set milestone",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (selectedMilestoneId != null) {
                    TextButton(onClick = { onSelectMilestone(null) }) {
                        Text("Clear")
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Filter milestones...") },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (filteredMilestones.isEmpty()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text =
                            if (milestones.isEmpty()) {
                                "No open milestones in this repository"
                            } else {
                                "No matching milestones"
                            },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                ) {
                    itemsIndexed(filteredMilestones, key = { _, m -> m.id }) { index, milestone ->
                        if (index > 0) {
                            HorizontalDivider()
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectMilestone(milestone.id) }
                                    .padding(vertical = 12.dp, horizontal = 4.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = milestone.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta =
                                    buildString {
                                        append("#${milestone.number}")
                                        if (milestone.dueOn.isNotBlank()) {
                                            append(" · Due ${milestone.dueOn}")
                                        }
                                    }
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (milestone.id == selectedMilestoneId) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClosingIssuePickerSheet(
    sheetState: androidx.compose.material3.SheetState,
    openIssues: List<CreatePrOpenIssueOption>,
    selectedIssueNumbers: Set<Int>,
    onToggleIssue: (Int) -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var query by rememberSaveable { mutableStateOf("") }
    val allIssues =
        remember(openIssues, selectedIssueNumbers) {
            val openNumbers = openIssues.mapTo(HashSet()) { it.number }
            val extraSelected =
                selectedIssueNumbers
                    .filter { it > 0 && it !in openNumbers }
                    .sorted()
                    .map { number ->
                        CreatePrOpenIssueOption(
                            id = "selected-$number",
                            number = number,
                            title = "Issue #$number",
                        )
                    }
            extraSelected + openIssues
        }
    val filteredIssues =
        remember(allIssues, query) {
            if (query.isBlank()) {
                allIssues
            } else {
                val needle = query.trim().removePrefix("#")
                allIssues.filter {
                    it.number.toString().contains(needle, ignoreCase = true) ||
                        it.title.contains(needle, ignoreCase = true) ||
                        it.authorLogin.contains(needle, ignoreCase = true)
                }
            }
        }

    BackHandler(sheetState.isVisible) {
        coroutineScope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
        }
    }

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SheetHeaderRow(title = "Link closing issues", onDone = onDone)

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search by #number, title, or author...") },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (filteredIssues.isEmpty()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text =
                            if (allIssues.isEmpty()) {
                                "No open issues in this repository"
                            } else {
                                "No matching open issues"
                            },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                ) {
                    itemsIndexed(filteredIssues, key = { _, issue -> issue.number }) { index, issue ->
                        if (index > 0) {
                            HorizontalDivider()
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleIssue(issue.number) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.issue_opened_16),
                                contentDescription = "Open issue",
                                tint = MaterialTheme.primerColors.fgOpen,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = issue.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta =
                                    buildString {
                                        append("#${issue.number}")
                                        if (issue.authorLogin.isNotBlank()) {
                                            append(" · opened by ${issue.authorLogin}")
                                        }
                                    }
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Checkbox(
                                checked = issue.number in selectedIssueNumbers,
                                onCheckedChange = { onToggleIssue(issue.number) },
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
internal fun SheetHeaderRow(
    title: String,
    onDone: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        TextButton(onClick = onDone) {
            Text("Done")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BranchPickerSheet(
    sheetState: androidx.compose.material3.SheetState,
    title: String,
    branches: List<String>,
    defaultBranch: String,
    selectedBranch: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    var query by rememberSaveable(title) { mutableStateOf("") }
    val filteredBranches =
        remember(branches, query) {
            if (query.isBlank()) {
                branches
            } else {
                branches.filter { it.contains(query.trim(), ignoreCase = true) }
            }
        }

    BackHandler(sheetState.isVisible) {
        coroutineScope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
        }
    }

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Find a branch...") },
                singleLine = true,
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                            )
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (filteredBranches.isEmpty()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "No matching branches",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                ) {
                    itemsIndexed(filteredBranches) { index, branchName ->
                        if (index > 0) {
                            HorizontalDivider()
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(branchName) }
                                    .padding(vertical = 12.dp, horizontal = 4.dp),
                        ) {
                            Text(
                                text = branchName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (branchName == defaultBranch) {
                                    Card(
                                        colors =
                                            CardDefaults.cardColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                            ),
                                    ) {
                                        Text(
                                            text = "default",
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                if (branchName == selectedBranch) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RepoTargetPickerSheet(
    sheetState: androidx.compose.material3.SheetState,
    repos: List<CreatePrRepoTarget>,
    selectedRepoId: String,
    onSelect: (CreatePrRepoTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()

    BackHandler(sheetState.isVisible) {
        coroutineScope.launch { sheetState.hide() }.invokeOnCompletion {
            onDismiss()
        }
    }

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Choose base repository",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            repos.forEachIndexed { index, repoTarget ->
                if (index > 0) {
                    HorizontalDivider()
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(repoTarget) }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                ) {
                    Text(
                        text = repoTarget.nameWithOwner,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (repoTarget.id == selectedRepoId) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun CreatePullRequestContentPreview() {
    val viewer = CreatePrUserOption(id = "u-1", login = "jk2pr", name = "Jitendra")
    val reviewer = CreatePrUserOption(id = "u-2", login = "octocat", name = "Octocat")
    val label =
        CreatePrLabelOption(
            id = "l-1",
            name = "enhancement",
            colorHex = "a2eeef",
            description = "New feature or request",
        )
    val milestone = CreatePrMilestoneOption(id = "m-1", number = 1, title = "v1.3 Release")
    val openIssue =
        CreatePrOpenIssueOption(
            id = "i-12",
            number = 12,
            title = "Support bidirectional Issue and PR links",
            authorLogin = "jk2pr",
        )
    val repo =
        CreatePrRepoTarget(
            id = "repo-1",
            owner = "jk2pr",
            name = "GoGit-Android",
            nameWithOwner = "jk2pr/GoGit-Android",
            defaultBranch = "master",
            branches = listOf("master", "feat/create-pull-request"),
            canManageMetadata = true,
            assignableUsers = listOf(viewer, reviewer),
            labels = listOf(label),
            milestones = listOf(milestone),
            openIssues = listOf(openIssue),
        )
    GoGitTheme {
        CreatePullRequestContent(
            form =
                CreatePullRequestFormState(
                    baseRepo = repo,
                    headRepo = repo,
                    availableBaseRepos = listOf(repo),
                    baseBranch = "master",
                    headBranch = "feat/create-pull-request",
                    title = "feat: Add create pull request flow",
                    body = "Implements GitHub web-style branch comparison and PR creation.",
                    selectedReviewerUserIds = setOf(reviewer.id),
                    selectedAssigneeIds = setOf(viewer.id),
                    selectedLabelIds = setOf(label.id),
                    selectedMilestoneId = milestone.id,
                    selectedClosingIssueNumbers = setOf(openIssue.number),
                ),
            viewer = viewer,
            comparisonState =
                CreatePrComparisonState.Loaded(
                    BranchComparisonUiModel(
                        status = BranchComparisonStatus.AHEAD,
                        aheadBy = 1,
                        behindBy = 0,
                        totalCommits = 1,
                        commits =
                            listOf(
                                CompareCommitUiModel(
                                    abbreviatedOid = "a1b2c3d",
                                    headline = "feat: Add create pull request flow",
                                    body = "",
                                    authorLogin = "jk2pr",
                                    authorAvatarUrl = "",
                                    authoredAt = "Just now",
                                ),
                            ),
                    ),
                ),
            isSubmitting = false,
            onSelectBaseRepo = {},
            onSelectBaseBranch = {},
            onSelectHeadBranch = {},
            onRetryComparison = {},
            onTitleChange = {},
            onBodyChange = {},
            onSubmitModeChange = {},
            onMaintainerCanModifyChange = {},
            onToggleReviewerUser = {},
            onToggleReviewerTeam = {},
            onToggleAssignee = {},
            onAssignYourself = {},
            onToggleLabel = {},
            onSelectMilestone = {},
            onToggleClosingIssue = {},
            onSubmit = {},
            onOpenExistingPr = {},
        )
    }
}
