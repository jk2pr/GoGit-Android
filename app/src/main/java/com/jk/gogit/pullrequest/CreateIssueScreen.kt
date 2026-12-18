package com.jk.gogit.pullrequest

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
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

private enum class CreateIssuePickerTarget {
    TEMPLATE,
    ASSIGNEES,
    LABELS,
    MILESTONE,
}

@Composable
fun CreateIssueScreen(
    owner: String = "",
    repoName: String = "",
    onIssueCreated: () -> Unit = {},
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
        koinViewModel<CreateIssueViewModel>(
            parameters = { parametersOf(owner, repoName) },
        )

    val contextState by viewModel.contextStateFlow.collectAsState()
    val formState by viewModel.formStateFlow.collectAsState()
    val submitState by viewModel.submitStateFlow.collectAsState()
    val createdIssue by viewModel.createdIssueFlow.collectAsState()

    LaunchedEffect(submitState) {
        val error = submitState as? CreateIssueSubmitState.Error ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(GoGitSnackbarVisuals.Error(error.message))
        viewModel.clearSubmitError()
    }

    LaunchedEffect(createdIssue) {
        val issue = createdIssue ?: return@LaunchedEffect
        viewModel.consumeCreatedIssue()
        onIssueCreated()
        navController.navigate(
            AppRoute.IssuePrDetail(
                owner = owner,
                repoName = repoName,
                number = issue.number,
                isPullRequest = false,
            ),
        ) {
            popUpTo<AppRoute.CreateIssue> {
                inclusive = true
            }
        }
    }

    Page(
        title = {
            Column {
                Text(
                    text = "New issue",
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
                val context = result.data as? CreateIssueContextUiModel
                val form = formState
                if (context == null || form == null) {
                    CircularProgressIndicator()
                } else if (!context.hasIssuesEnabled) {
                    IssuesDisabledNotice(nameWithOwner = context.nameWithOwner)
                } else {
                    CreateIssueContent(
                        context = context,
                        form = form,
                        isSubmitting = submitState is CreateIssueSubmitState.Submitting,
                        onSelectTemplate = viewModel::selectTemplate,
                        onTitleChange = viewModel::updateTitle,
                        onBodyChange = viewModel::updateBody,
                        onToggleAssignee = viewModel::toggleAssignee,
                        onAssignYourself = viewModel::assignYourself,
                        onToggleLabel = viewModel::toggleLabel,
                        onSelectMilestone = viewModel::selectMilestone,
                        onSubmit = viewModel::submitIssue,
                    )
                }
            }
        }
    }
}

@Composable
private fun IssuesDisabledNotice(nameWithOwner: String) {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Issues are disabled",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Issues are turned off for $nameWithOwner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateIssueContent(
    context: CreateIssueContextUiModel,
    form: CreateIssueFormState,
    isSubmitting: Boolean,
    onSelectTemplate: (String?) -> Unit,
    onTitleChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onToggleAssignee: (String) -> Unit,
    onAssignYourself: () -> Unit,
    onToggleLabel: (String) -> Unit,
    onSelectMilestone: (String?) -> Unit,
    onSubmit: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var activePicker by remember { mutableStateOf<CreateIssuePickerTarget?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun dismissPicker() {
        coroutineScope.launch { sheetState.hide() }.invokeOnCompletion {
            activePicker = null
        }
    }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (context.issueTemplates.isNotEmpty()) {
            IssueTemplateSelectorCard(
                templates = context.issueTemplates,
                selectedTemplateFilename = form.selectedTemplateFilename,
                enabled = !isSubmitting,
                onClick = { activePicker = CreateIssuePickerTarget.TEMPLATE },
            )
        }

        IssueFormCard(
            context = context,
            form = form,
            isSubmitting = isSubmitting,
            onTitleChange = onTitleChange,
            onBodyChange = onBodyChange,
        )

        IssueOptionsCard(
            context = context,
            form = form,
            enabled = !isSubmitting,
            onOpenAssigneesPicker = { activePicker = CreateIssuePickerTarget.ASSIGNEES },
            onAssignYourself = onAssignYourself,
            onOpenLabelsPicker = { activePicker = CreateIssuePickerTarget.LABELS },
            onOpenMilestonePicker = { activePicker = CreateIssuePickerTarget.MILESTONE },
        )

        IssueSubmitCard(
            titleNotBlank = form.title.isNotBlank(),
            isSubmitting = isSubmitting,
            onSubmit = onSubmit,
        )

        Spacer(modifier = Modifier.height(12.dp))
    }

    when (activePicker) {
        CreateIssuePickerTarget.TEMPLATE -> {
            IssueTemplatePickerSheet(
                sheetState = sheetState,
                templates = context.issueTemplates,
                selectedTemplateFilename = form.selectedTemplateFilename,
                onSelectTemplate = { filename ->
                    onSelectTemplate(filename)
                    dismissPicker()
                },
                onDismiss = { activePicker = null },
            )
        }

        CreateIssuePickerTarget.ASSIGNEES -> {
            AssigneePickerSheet(
                sheetState = sheetState,
                users = context.assignableUsers,
                viewer = context.viewer,
                selectedUserIds = form.selectedAssigneeIds,
                onToggleUser = onToggleAssignee,
                onAssignYourself = onAssignYourself,
                onDone = ::dismissPicker,
                onDismiss = { activePicker = null },
            )
        }

        CreateIssuePickerTarget.LABELS -> {
            LabelPickerSheet(
                sheetState = sheetState,
                labels = context.labels,
                selectedLabelIds = form.selectedLabelIds,
                onToggleLabel = onToggleLabel,
                onDone = ::dismissPicker,
                onDismiss = { activePicker = null },
            )
        }

        CreateIssuePickerTarget.MILESTONE -> {
            MilestonePickerSheet(
                sheetState = sheetState,
                milestones = context.milestones,
                selectedMilestoneId = form.selectedMilestoneId,
                onSelectMilestone = { milestoneId ->
                    onSelectMilestone(milestoneId)
                    dismissPicker()
                },
                onDismiss = { activePicker = null },
            )
        }

        null -> Unit
    }
}

@Composable
private fun IssueTemplateSelectorCard(
    templates: List<IssueTemplateOption>,
    selectedTemplateFilename: String?,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val selectedTemplate =
        remember(templates, selectedTemplateFilename) {
            templates.firstOrNull { it.filename == selectedTemplateFilename }
        }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = enabled, onClick = onClick)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Template",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = selectedTemplate?.name ?: "Blank issue",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle =
                    selectedTemplate?.about?.takeIf { it.isNotBlank() }
                        ?: "Choose from ${templates.size} repository templates"
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Choose issue template",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun IssueFormCard(
    context: CreateIssueContextUiModel,
    form: CreateIssueFormState,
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
                        minLines = 6,
                        maxLines = 12,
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
                                .heightIn(min = 140.dp),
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
                                    owner = context.owner,
                                    repo = context.name,
                                    branch = context.defaultBranch,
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
private fun IssueOptionsCard(
    context: CreateIssueContextUiModel,
    form: CreateIssueFormState,
    enabled: Boolean,
    onOpenAssigneesPicker: () -> Unit,
    onAssignYourself: () -> Unit,
    onOpenLabelsPicker: () -> Unit,
    onOpenMilestonePicker: () -> Unit,
) {
    if (!context.canManageMetadata) {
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
                        "Assignees, labels, and milestones require triage or write " +
                            "access on ${context.nameWithOwner}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    val selectedAssignees =
        remember(context.assignableUsers, form.selectedAssigneeIds) {
            context.assignableUsers.filter { it.id in form.selectedAssigneeIds }
        }
    val selectedLabels =
        remember(context.labels, form.selectedLabelIds) {
            context.labels.filter { it.id in form.selectedLabelIds }
        }
    val selectedMilestone =
        remember(context.milestones, form.selectedMilestoneId) {
            context.milestones.firstOrNull { it.id == form.selectedMilestoneId }
        }
    val viewer = context.viewer
    val canAssignSelf =
        viewer != null &&
            context.assignableUsers.any { it.id == viewer.id } &&
            viewer.id !in form.selectedAssigneeIds

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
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
private fun IssueSubmitCard(
    titleNotBlank: Boolean,
    isSubmitting: Boolean,
    onSubmit: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Button(
                onClick = onSubmit,
                enabled = !isSubmitting && titleNotBlank,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.primerColors.bgOpenEmphasis,
                        contentColor = MaterialTheme.primerColors.onOpenEmphasis,
                    ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.primerColors.onOpenEmphasis,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Create issue")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IssueTemplatePickerSheet(
    sheetState: androidx.compose.material3.SheetState,
    templates: List<IssueTemplateOption>,
    selectedTemplateFilename: String?,
    onSelectTemplate: (String?) -> Unit,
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
            SheetHeaderRow(title = "Choose a template", onDone = onDismiss)

            LazyColumn(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
            ) {
                item(key = "blank_issue") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelectTemplate(null) }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Blank issue",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Start with an empty title and description",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (selectedTemplateFilename == null) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                itemsIndexed(templates, key = { _, t -> t.filename }) { _, template ->
                    HorizontalDivider()
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { onSelectTemplate(template.filename) }
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = template.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (template.about.isNotBlank()) {
                                Text(
                                    text = template.about,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (template.filename == selectedTemplateFilename) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun CreateIssueContentPreview() {
    val viewer = CreatePrUserOption(id = "u1", login = "jk2pr", name = "Jitendra")
    val bugLabel = CreatePrLabelOption(id = "l1", name = "bug", colorHex = "d73a4a")
    val context =
        CreateIssueContextUiModel(
            repositoryId = "r1",
            owner = "jk2pr",
            name = "GoGit-Android",
            nameWithOwner = "jk2pr/GoGit-Android",
            defaultBranch = "master",
            hasIssuesEnabled = true,
            canManageMetadata = true,
            viewer = viewer,
            issueTemplates =
                listOf(
                    IssueTemplateOption(
                        filename = "bug_report.md",
                        name = "Bug report",
                        about = "Create a report to help us improve",
                        title = "[Bug]: ",
                        body = "### Describe the bug\n",
                        suggestedLabelIds = listOf("l1"),
                    ),
                ),
            assignableUsers = listOf(viewer),
            labels = listOf(bugLabel),
            milestones = listOf(CreatePrMilestoneOption(id = "m1", number = 1, title = "v1.0")),
        )
    GoGitTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            CreateIssueContent(
                context = context,
                form =
                    CreateIssueFormState(
                        selectedTemplateFilename = "bug_report.md",
                        title = "[Bug]: Issue list refresh",
                        body = "### Describe the bug\nSteps to reproduce...",
                        selectedAssigneeIds = setOf("u1"),
                        selectedLabelIds = setOf("l1"),
                        selectedMilestoneId = "m1",
                    ),
                isSubmitting = false,
                onSelectTemplate = {},
                onTitleChange = {},
                onBodyChange = {},
                onToggleAssignee = {},
                onAssignYourself = {},
                onToggleLabel = {},
                onSelectMilestone = {},
                onSubmit = {},
            )
        }
    }
}
