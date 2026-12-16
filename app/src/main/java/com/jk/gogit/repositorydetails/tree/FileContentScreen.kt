package com.jk.gogit.repositorydetails.tree

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jk.gogit.components.DropdownMenuItemContent
import com.jk.gogit.components.GoGitMarkdown
import com.jk.gogit.components.Page
import com.jk.gogit.components.isMarkdownFileName
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.navigation.NavigationArgs

@Composable
fun FileContentScreen() {
    val localNavyController = LocalNavController.current
    val savedStateHandle =
        remember { localNavyController.previousBackStackEntry?.savedStateHandle }
    val fileContent =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(NavigationArgs.FILE_CONTENT).orEmpty()
        }
    val fileName =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(NavigationArgs.FILE_NAME).orEmpty()
        }
    val owner =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(NavigationArgs.USER_NAME)
        }
    val repo =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(NavigationArgs.REPO_NAME)
        }
    val refPath =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(NavigationArgs.FILTER).orEmpty()
        }
    val branch = remember(refPath) { refPath.substringBefore(":", "") }
    val directoryPath = remember(refPath) { refPath.substringAfter(":", "") }
    val isMarkdown = remember(fileName) { isMarkdownFileName(fileName) }
    var showRaw by rememberSaveable(fileName) { mutableStateOf(false) }

    val menuItems =
        if (isMarkdown && fileContent.isNotEmpty()) {
            listOf(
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
        } else {
            emptyList()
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
        when {
            fileContent.isEmpty() -> {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Binary or empty file cannot be previewed.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            isMarkdown && !showRaw -> {
                Column(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .navigationBarsPadding()
                            .padding(16.dp),
                ) {
                    GoGitMarkdown(
                        markdown = fileContent,
                        modifier = Modifier.fillMaxWidth(),
                        owner = owner,
                        repo = repo,
                        branch = branch,
                        directoryPath = directoryPath,
                    )
                }
            }

            else -> {
                SelectionContainer {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .navigationBarsPadding()
                                .padding(12.dp),
                    ) {
                        Text(
                            text = fileContent,
                            style =
                                MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                        )
                    }
                }
            }
        }
    }
}
