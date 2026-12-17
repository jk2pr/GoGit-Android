package com.jk.gogit.pullrequest

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

private enum class BranchPickerTarget {
    BASE_REPO,
    BASE_BRANCH,
    HEAD_BRANCH,
}

@Composable
fun CreatePullRequestScreen(
    owner: String = "",
    repoName: String = "",
    initialHeadBranch: String = "",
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
    val viewModel =
        koinViewModel<CreatePullRequestViewModel>(
            parameters = { parametersOf(owner, repoName, initialHeadBranch) },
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
                if (form == null) {
                    CircularProgressIndicator()
                } else {
                    CreatePullRequestContent(
                        form = form,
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
    onSubmit: () -> Unit,
    onOpenExistingPr: (Int) -> Unit,
) {
    var activePicker by remember { mutableStateOf<BranchPickerTarget?>(null) }
    val modalSheetState = rememberModalBottomSheetState()
    val coroutineScope = rememberCoroutineScope()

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
            onOpenBaseRepoPicker = { activePicker = BranchPickerTarget.BASE_REPO },
            onOpenBaseBranchPicker = { activePicker = BranchPickerTarget.BASE_BRANCH },
            onOpenHeadBranchPicker = { activePicker = BranchPickerTarget.HEAD_BRANCH },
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
            BranchPickerTarget.BASE_REPO -> {
                RepoTargetPickerSheet(
                    sheetState = modalSheetState,
                    repos = form.availableBaseRepos,
                    selectedRepoId = form.baseRepo.id,
                    onSelect = { repoTarget ->
                        onSelectBaseRepo(repoTarget)
                        coroutineScope.launch { modalSheetState.hide() }.invokeOnCompletion {
                            activePicker = null
                        }
                    },
                    onDismiss = { activePicker = null },
                )
            }

            BranchPickerTarget.BASE_BRANCH -> {
                BranchPickerSheet(
                    sheetState = modalSheetState,
                    title = "Choose base branch",
                    branches = form.baseRepo.branches,
                    defaultBranch = form.baseRepo.defaultBranch,
                    selectedBranch = form.baseBranch,
                    onSelect = { branch ->
                        onSelectBaseBranch(branch)
                        coroutineScope.launch { modalSheetState.hide() }.invokeOnCompletion {
                            activePicker = null
                        }
                    },
                    onDismiss = { activePicker = null },
                )
            }

            BranchPickerTarget.HEAD_BRANCH -> {
                BranchPickerSheet(
                    sheetState = modalSheetState,
                    title = "Choose compare branch",
                    branches = form.headRepo.branches,
                    defaultBranch = form.headRepo.defaultBranch,
                    selectedBranch = form.headBranch,
                    onSelect = { branch ->
                        onSelectHeadBranch(branch)
                        coroutineScope.launch { modalSheetState.hide() }.invokeOnCompletion {
                            activePicker = null
                        }
                    },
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
                    tint = GREEN_500,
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
    onSubmitModeChange: (CreatePrSubmitMode) -> Unit,
    onMaintainerCanModifyChange: (Boolean) -> Unit,
    onSubmit: () -> Unit,
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var submitMenuExpanded by remember { mutableStateOf(false) }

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
    val repo =
        CreatePrRepoTarget(
            id = "repo-1",
            owner = "jk2pr",
            name = "GoGit-Android",
            nameWithOwner = "jk2pr/GoGit-Android",
            defaultBranch = "master",
            branches = listOf("master", "feat/create-pull-request"),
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
                ),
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
            onSubmit = {},
            onOpenExistingPr = {},
        )
    }
}
