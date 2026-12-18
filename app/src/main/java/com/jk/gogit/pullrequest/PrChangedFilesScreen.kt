package com.jk.gogit.pullrequest

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jk.gogit.UiState
import com.jk.gogit.components.DropdownMenuItemContent
import com.jk.gogit.components.GoGitSnackbarVisuals
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.localproviders.LocalSnackBarHostState
import com.jk.gogit.ui.theme.GoGitTheme
import com.jk.gogit.ui.theme.primerColors
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

private const val MAX_INITIAL_DIFF_LINES = 250

@Composable
fun PrChangedFilesScreen(
    owner: String = "",
    repo: String = "",
    number: Int = 0,
    commitSha: String = "",
    commitTitle: String = "",
) {
    val viewModel =
        koinViewModel<PrChangedFilesViewModel>(
            parameters = { parametersOf(owner, repo, number, commitSha) },
        )

    val state by viewModel.stateFlow.collectAsState()
    val paginationError by viewModel.paginationErrorFlow.collectAsState()
    val snackbarHostState = LocalSnackBarHostState.current

    LaunchedEffect(paginationError) {
        val message = paginationError ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(GoGitSnackbarVisuals.Error(message))
        viewModel.clearPaginationError()
    }

    val isCommitDiff = commitSha.isNotBlank()
    val headerTitle =
        if (isCommitDiff) {
            "Commit ${commitSha.take(7)}"
        } else {
            "Files changed (#$number)"
        }
    val headerSubtitle =
        if (isCommitDiff && commitTitle.isNotBlank()) {
            commitTitle
        } else if (owner.isNotBlank() && repo.isNotBlank()) {
            "$owner/$repo"
        } else {
            ""
        }

    Page(
        title = {
            Column {
                Text(
                    text = headerTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (headerSubtitle.isNotBlank()) {
                    Text(
                        text = headerSubtitle,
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
                    IconButton(onClick = { viewModel.loadFiles() }) {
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

            is UiState.Empty ->
                Text(
                    text =
                        if (isCommitDiff) {
                            "No changed files in this commit."
                        } else {
                            "No changed files in this pull request."
                        },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

            is UiState.Error ->
                OfflineError(
                    message = result.message,
                    retryHandler = { viewModel.loadFiles() },
                )

            is UiState.Content<*> -> {
                val data = result.data as PrChangedFilesUiModel
                PrChangedFilesContent(
                    model = data,
                    onLoadMore = { viewModel.loadMore() },
                )
            }
        }
    }
}

@Composable
private fun PrChangedFilesContent(
    model: PrChangedFilesUiModel,
    onLoadMore: () -> Unit,
    defaultExpanded: Boolean = true,
) {
    val expandedById = remember { mutableStateMapOf<String, Boolean>() }
    val allExpanded = model.files.all { expandedById[it.id] ?: defaultExpanded }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "summary") {
            ChangedFilesSummaryCard(
                fileCount = model.files.size,
                hasMore = model.hasMore,
                totalAdditions = model.totalAdditions,
                totalDeletions = model.totalDeletions,
                allExpanded = allExpanded,
                onToggleExpandAll = {
                    val target = !allExpanded
                    model.files.forEach { file ->
                        expandedById[file.id] = target
                    }
                },
            )
        }

        items(
            items = model.files,
            key = { it.id },
        ) { file ->
            val isExpanded = expandedById[file.id] ?: defaultExpanded
            PrChangedFileCard(
                file = file,
                expanded = isExpanded,
                onToggleExpanded = {
                    expandedById[file.id] = !isExpanded
                },
            )
        }

        if (model.hasMore) {
            item(key = "load_more") {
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
                    Text(text = if (model.isLoadingMore) "Loading more files..." else "Load more files")
                }
            }
        }
    }
}

@Composable
private fun ChangedFilesSummaryCard(
    fileCount: Int,
    hasMore: Boolean,
    totalAdditions: Int,
    totalDeletions: Int,
    allExpanded: Boolean,
    onToggleExpandAll: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "$fileCount${if (hasMore) "+" else ""} ${if (fileCount == 1) "file" else "files"} changed",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "+$totalAdditions",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.primerColors.fgOpen,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "-$totalDeletions",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.primerColors.fgClosed,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            TextButton(onClick = onToggleExpandAll) {
                Text(text = if (allExpanded) "Collapse all" else "Expand all")
            }
        }
    }
}

@Composable
private fun PrChangedFileCard(
    file: PrChangedFileUiModel,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onToggleExpanded)
                        .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FileChangeStatusBadge(status = file.status)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = file.filename,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    if (!file.previousFilename.isNullOrBlank()) {
                        Text(
                            text = "from ${file.previousFilename}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "+${file.additions}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.primerColors.fgOpen,
                        )
                        Text(
                            text = "-${file.deletions}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.primerColors.fgClosed,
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
                    contentDescription = if (expanded) "Collapse diff" else "Expand diff",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider()
                    if (!file.hasPatch) {
                        Text(
                            text = "Binary file or diff too large to display.",
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(12.dp),
                        )
                    } else {
                        DiffPatchBlock(diffLines = file.diffLines)
                    }
                }
            }
        }
    }
}

@Composable
private fun FileChangeStatusBadge(status: PrFileChangeStatus) {
    val primerColors = MaterialTheme.primerColors
    val color =
        when (status) {
            PrFileChangeStatus.ADDED -> primerColors.fgOpen
            PrFileChangeStatus.MODIFIED -> primerColors.fgAttention
            PrFileChangeStatus.REMOVED -> primerColors.fgClosed
            PrFileChangeStatus.RENAMED -> primerColors.fgDone
            PrFileChangeStatus.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val containerColor =
        when (status) {
            PrFileChangeStatus.ADDED -> primerColors.bgOpenMuted
            PrFileChangeStatus.MODIFIED -> primerColors.bgAttentionMuted
            PrFileChangeStatus.REMOVED -> primerColors.bgClosedMuted
            PrFileChangeStatus.RENAMED -> primerColors.bgDoneMuted
            PrFileChangeStatus.OTHER -> primerColors.bgNeutralMuted
        }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text = status.label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun DiffPatchBlock(diffLines: List<DiffLine>) {
    var showAllLines by remember(diffLines) { mutableStateOf(false) }
    val truncated = !showAllLines && diffLines.size > MAX_INITIAL_DIFF_LINES
    val visibleLines =
        if (truncated) {
            diffLines.take(MAX_INITIAL_DIFF_LINES)
        } else {
            diffLines
        }

    Column(modifier = Modifier.fillMaxWidth()) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val minDiffWidth = maxWidth
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
            ) {
                Column(
                    modifier =
                        Modifier
                            .width(IntrinsicSize.Max)
                            .defaultMinSize(minWidth = minDiffWidth)
                            .padding(vertical = 4.dp),
                ) {
                    visibleLines.forEach { line ->
                        DiffLineRow(line = line)
                    }
                }
            }
        }

        if (truncated) {
            HorizontalDivider()
            TextButton(
                onClick = { showAllLines = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = "Show all ${diffLines.size} lines")
            }
        }
    }
}

@Composable
private fun DiffLineRow(line: DiffLine) {
    val primerColors = MaterialTheme.primerColors
    val backgroundColor =
        when (line.type) {
            DiffLineType.HUNK_HEADER -> primerColors.bgAccentMuted
            DiffLineType.ADDED -> primerColors.bgOpenMuted
            DiffLineType.REMOVED -> primerColors.bgClosedMuted
            DiffLineType.CONTEXT -> Color.Transparent
        }
    val textColor =
        when (line.type) {
            DiffLineType.HUNK_HEADER -> primerColors.fgAccent
            DiffLineType.ADDED -> primerColors.fgOpen
            DiffLineType.REMOVED -> primerColors.fgClosed
            DiffLineType.CONTEXT -> MaterialTheme.colorScheme.onSurface
        }
    val oldNum = line.oldLineNumber?.toString()?.padStart(4) ?: "    "
    val newNum = line.newLineNumber?.toString()?.padStart(4) ?: "    "

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .background(backgroundColor)
                .padding(horizontal = 8.dp, vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$oldNum $newNum",
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = line.text,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = textColor,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PrChangedFilesContentPreview() {
    val samplePatch =
        """
        @@ -12,6 +12,8 @@ class IssuePrDetailViewModel(
             private val number: Int,
             private val isPullRequest: Boolean,
         ) : ViewModel() {
        +    fun openChangedFiles() {
        +        // Navigate to diff viewer
        +    }
         }
        """.trimIndent()

    GoGitTheme {
        PrChangedFilesContent(
            model =
                PrChangedFilesUiModel(
                    files =
                        listOf(
                            PrChangedFileUiModel(
                                id = "1",
                                filename = "app/src/main/java/com/jk/gogit/pullrequest/IssuePrDetailViewModel.kt",
                                status = PrFileChangeStatus.MODIFIED,
                                additions = 3,
                                deletions = 0,
                                diffLines = parseUnifiedDiffPatch(samplePatch),
                                hasPatch = true,
                            ),
                            PrChangedFileUiModel(
                                id = "2",
                                filename = "app/src/main/res/drawable/diff_icon.png",
                                status = PrFileChangeStatus.ADDED,
                                additions = 0,
                                deletions = 0,
                                diffLines = emptyList(),
                                hasPatch = false,
                            ),
                        ),
                    totalAdditions = 3,
                    totalDeletions = 0,
                    hasMore = false,
                ),
            onLoadMore = {},
        )
    }
}
