package com.jk.gogit.repositorydetails.tree

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.WrapText
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jk.gogit.UiState
import com.jk.gogit.components.DropdownMenuItemContent
import com.jk.gogit.components.GoGitMarkdown
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.navigation.CachedFileContent
import com.jk.gogit.ui.theme.GoGitTheme
import dev.snipme.highlights.model.SyntaxLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun FileContentScreen(
    fileName: String = "",
    owner: String? = null,
    repo: String? = null,
    refPath: String = "",
    contentKey: String = "",
) {
    val navController = LocalNavController.current
    val viewModel =
        koinViewModel<FileContentViewModel>(
            key = "$owner|$repo|$refPath|$fileName|$contentKey",
            parameters = { parametersOf(owner, repo, refPath, fileName, contentKey) },
        )
    val state by viewModel.stateFlow.collectAsState()
    val branch = remember(refPath) { refPath.substringBefore(":", "") }
    val directoryPath = remember(refPath) { refPath.substringAfter(":", "") }

    FileContentPage(
        fileName = fileName,
        contentKey = contentKey,
        state = state,
        owner = owner,
        repo = repo,
        branch = branch,
        directoryPath = directoryPath,
        onRetry = { viewModel.retry() },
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
    )
}

@Composable
internal fun FileContentPage(
    fileName: String,
    contentKey: String,
    state: UiState<CachedFileContent>,
    owner: String? = null,
    repo: String? = null,
    branch: String = "",
    directoryPath: String = "",
    onRetry: () -> Unit = {},
    onIssuePrLinkClick: ((com.jk.gogit.components.GitHubIssuePrLinkTarget) -> Unit)? = null,
) {
    val classification = remember(fileName) { classifyFile(fileName) }
    val isMarkdown = classification.kind == FileRenderKind.MARKDOWN
    var showRaw by rememberSaveable(fileName, contentKey) { mutableStateOf(false) }
    var wrapLines by rememberSaveable(fileName, contentKey) { mutableStateOf(classification.defaultWrapLines) }

    val loadedContent = (state as? UiState.Content<CachedFileContent>)?.data
    val hasPreviewableText =
        loadedContent != null &&
            !loadedContent.text.isNullOrEmpty() &&
            loadedContent.isBinary != true &&
            loadedContent.entryType != "commit"

    val menuItems =
        buildList {
            if (!owner.isNullOrBlank() && !repo.isNullOrBlank()) {
                val safeBranch = branch.ifBlank { "HEAD" }
                val cleanDir = directoryPath.trim('/')
                val filePath =
                    if (cleanDir.isNotEmpty()) "$cleanDir/$fileName" else fileName
                add(
                    DropdownMenuItemContent(
                        menu = {
                            com.jk.gogit.components.ShareIconButton(
                                url = "https://github.com/$owner/$repo/blob/$safeBranch/$filePath",
                                title = fileName,
                            )
                        },
                    ),
                )
            }
            if (hasPreviewableText) {
                if (!isMarkdown || showRaw) {
                    add(
                        DropdownMenuItemContent(
                            menu = {
                                IconButton(onClick = { wrapLines = !wrapLines }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.WrapText,
                                        contentDescription = if (wrapLines) "Disable word wrap" else "Enable word wrap",
                                        tint =
                                            if (wrapLines) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                    )
                                }
                            },
                        ),
                    )
                }
                if (isMarkdown) {
                    add(
                        DropdownMenuItemContent(
                            menu = {
                                IconButton(onClick = { showRaw = !showRaw }) {
                                    Icon(
                                        imageVector = if (showRaw) Icons.Default.Description else Icons.Default.Code,
                                        contentDescription = if (showRaw) "Preview Markdown" else "View raw source",
                                    )
                                }
                            },
                        ),
                    )
                }
            }
        }

    Page(
        title = {
            Text(
                text = fileName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        menuItems = menuItems,
        contentAlignment = Alignment.TopStart,
    ) {
        when (state) {
            UiState.Empty,
            UiState.Loading,
            -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    OfflineError(
                        message = state.message,
                        retryHandler = onRetry,
                    )
                }
            }

            is UiState.Content -> {
                val cached = state.data
                val fileText = cached.text
                val unavailableMessage = resolveUnavailableMessage(cached)

                if (unavailableMessage != null || fileText == null) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = unavailableMessage ?: "File content is unavailable.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        if (cached.isTruncated) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                val sizeLabel = cached.byteSize?.let { " (${formatByteSize(it)})" }.orEmpty()
                                Text(
                                    text = "Showing partial preview — file$sizeLabel exceeds GitHub's preview size limit.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                )
                            }
                        }

                        if (isMarkdown && !showRaw) {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(16.dp),
                            ) {
                                GoGitMarkdown(
                                    markdown = fileText,
                                    modifier = Modifier.fillMaxWidth(),
                                    owner = owner,
                                    repo = repo,
                                    branch = branch,
                                    directoryPath = directoryPath,
                                    onIssuePrLinkClick = onIssuePrLinkClick,
                                )
                            }
                        } else {
                            CodeOrTextContent(
                                fileText = fileText,
                                syntaxLanguage = if (isMarkdown) null else classification.syntaxLanguage,
                                wrapLines = wrapLines,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun resolveUnavailableMessage(cached: CachedFileContent): String? =
    when {
        cached.entryType == "commit" -> "Git submodule cannot be previewed."
        cached.isBinary == true -> {
            val sizeLabel = cached.byteSize?.let { " (${formatByteSize(it)})" }.orEmpty()
            "Binary file$sizeLabel cannot be previewed."
        }
        cached.text == null -> "Binary or unsupported file encoding cannot be previewed."
        cached.text.isEmpty() -> "This file is empty."
        else -> null
    }

@Composable
private fun CodeOrTextContent(
    fileText: String,
    syntaxLanguage: SyntaxLanguage?,
    wrapLines: Boolean,
    modifier: Modifier = Modifier,
) {
    val isDarkTheme = isSystemInDarkTheme()
    val normalizedText = remember(fileText) { normalizeLineEndings(fileText) }
    val highlightedLines by produceHighlightedLinesState(
        normalizedText = normalizedText,
        language = syntaxLanguage,
        isDarkTheme = isDarkTheme,
        immediate = LocalInspectionMode.current,
    )

    val codeStyle =
        MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurface,
        )
    val lineNumberStyle =
        MaterialTheme.typography.bodySmall.copy(
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        )
    val gutterDigits = remember(highlightedLines.size) { maxOf(2, highlightedLines.size.toString().length) }

    if (wrapLines) {
        SelectionContainer(modifier = modifier) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 8.dp),
            ) {
                itemsIndexed(
                    items = highlightedLines,
                    key = { index, _ -> index },
                ) { index, line ->
                    FileLineRow(
                        lineNumber = index + 1,
                        gutterDigits = gutterDigits,
                        line = line,
                        lineNumberStyle = lineNumberStyle,
                        codeStyle = codeStyle,
                        softWrap = true,
                    )
                }
            }
        }
    } else {
        BoxWithConstraints(modifier = modifier) {
            val viewportWidthPx = constraints.maxWidth
            val density = LocalDensity.current
            val textMeasurer = rememberTextMeasurer()
            val longestLineForMeasure =
                remember(highlightedLines) {
                    highlightedLines
                        .maxByOrNull { it.length }
                        ?.text
                        ?.replace("\t", "    ")
                        .orEmpty()
                }
            val gutterSample = remember(gutterDigits) { "0".repeat(gutterDigits) }
            val contentWidthDp =
                remember(longestLineForMeasure, gutterSample, viewportWidthPx, codeStyle, lineNumberStyle) {
                    val codeWidthPx =
                        if (longestLineForMeasure.isEmpty()) {
                            0
                        } else {
                            textMeasurer.measure(text = longestLineForMeasure, style = codeStyle).size.width
                        }
                    val gutterWidthPx =
                        textMeasurer.measure(text = gutterSample, style = lineNumberStyle).size.width
                    val extraPaddingPx = with(density) { 48.dp.roundToPx() }
                    val totalPx = maxOf(viewportWidthPx, gutterWidthPx + codeWidthPx + extraPaddingPx)
                    with(density) { totalPx.toDp() }
                }

            SelectionContainer(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .horizontalScroll(rememberScrollState()),
                ) {
                    LazyColumn(
                        modifier =
                            Modifier
                                .width(contentWidthDp)
                                .fillMaxHeight(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        itemsIndexed(
                            items = highlightedLines,
                            key = { index, _ -> index },
                        ) { index, line ->
                            FileLineRow(
                                lineNumber = index + 1,
                                gutterDigits = gutterDigits,
                                line = line,
                                lineNumberStyle = lineNumberStyle,
                                codeStyle = codeStyle,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FileLineRow(
    lineNumber: Int,
    gutterDigits: Int,
    line: AnnotatedString,
    lineNumberStyle: TextStyle,
    codeStyle: TextStyle,
    softWrap: Boolean,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 1.dp),
        verticalAlignment = Alignment.Top,
    ) {
        DisableSelection {
            Text(
                text = lineNumber.toString().padStart(gutterDigits),
                style = lineNumberStyle,
                softWrap = false,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = line,
            style = codeStyle,
            softWrap = softWrap,
            maxLines = if (softWrap) Int.MAX_VALUE else 1,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun produceHighlightedLinesState(
    normalizedText: String,
    language: SyntaxLanguage?,
    isDarkTheme: Boolean,
    immediate: Boolean,
): State<List<AnnotatedString>> {
    val plainLines =
        remember(normalizedText) {
            splitAnnotatedStringLines(AnnotatedString(normalizedText))
        }

    if (immediate || language == null || normalizedText.length > MAX_HIGHLIGHT_CHARS) {
        val immediateLines =
            remember(normalizedText, language, isDarkTheme) {
                val highlighted =
                    buildHighlightedFileText(
                        normalizedText = normalizedText,
                        language = language,
                        isDarkTheme = isDarkTheme,
                    )
                splitAnnotatedStringLines(highlighted)
            }
        return rememberUpdatedState(immediateLines)
    }

    return produceState(
        initialValue = plainLines,
        key1 = normalizedText,
        key2 = language,
        key3 = isDarkTheme,
    ) {
        value =
            withContext(Dispatchers.Default) {
                val highlighted =
                    buildHighlightedFileText(
                        normalizedText = normalizedText,
                        language = language,
                        isDarkTheme = isDarkTheme,
                    )
                splitAnnotatedStringLines(highlighted)
            }
    }
}

@Preview(showBackground = true)
@Composable
private fun FileContentKotlinPreview() {
    GoGitTheme {
        FileContentPage(
            fileName = "MainActivity.kt",
            contentKey = "preview-kt",
            state =
                UiState.Content(
                    CachedFileContent(
                        text =
                            """
                            package com.jk.gogit

                            class MainActivity {
                                fun greet(name: String): String {
                                    // Print greeting
                                    return "Hello, ${'$'}name!"
                                }
                            }
                            """.trimIndent(),
                    ),
                ),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun FileContentPlainTextPreview() {
    GoGitTheme {
        FileContentPage(
            fileName = "notes.txt",
            contentKey = "preview-txt",
            state =
                UiState.Content(
                    CachedFileContent(
                        text =
                            "This is a long plain text paragraph in a .txt file that should wrap cleanly across multiple lines without requiring horizontal scrolling.\n\nSecond line after blank line.",
                    ),
                ),
        )
    }
}
