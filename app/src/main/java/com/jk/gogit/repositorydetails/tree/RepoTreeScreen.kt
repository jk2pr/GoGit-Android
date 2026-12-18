package com.jk.gogit.repositorydetails.tree

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hoppers.GetRepositoryTreeQuery
import com.jk.gogit.R
import com.jk.gogit.UiState
import com.jk.gogit.components.GoGitSnackbarVisuals
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.components.localproviders.LocalSnackBarHostState
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.navigation.CachedFileContent
import com.jk.gogit.navigation.FileContentCache
import com.jk.gogit.ui.theme.primerColors
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun RepoTreeScreen(
    login: String = "",
    repoName: String = "",
    rawBranch: String? = null,
) {
    val localNavyController = LocalNavController.current
    val snackbarHostState = LocalSnackBarHostState.current
    val branch =
        rawBranch
            ?.takeIf { it.isNotBlank() && it != "null" }
            ?: "HEAD"
    if (login.isBlank() || repoName.isBlank()) {
        Page(title = { Text(text = "Files") }) {
            OfflineError(message = "Repository files are unavailable.")
        }
        return
    }
    val data = remember { mutableStateListOf<GetRepositoryTreeQuery.Entry>() }
    val filePath = remember { mutableStateListOf<PathToFile>() }
    var currentPath by rememberSaveable(login, repoName, branch) { mutableStateOf("$branch:") }
    val viewModel =
        koinViewModel<RepoTreeViewModel>(parameters = { parametersOf(login, repoName, "$branch:") })
    val result = viewModel.userListStateFlow.collectAsState().value

    LaunchedEffect(result) {
        when (result) {
            is UiState.Content<*> -> {
                val d = result.data as PathToFile
                data.clear()
                data.addAll(d.file)
                val existingIndex = filePath.indexOfFirst { it.path == d.path }
                if (existingIndex >= 0) {
                    filePath.removeRange(existingIndex + 1, filePath.size)
                    filePath[existingIndex] = d
                } else {
                    filePath.add(d)
                }
                currentPath = d.path
            }

            is UiState.Error -> {
                if (data.isNotEmpty()) {
                    snackbarHostState.showSnackbar(GoGitSnackbarVisuals.Error(result.message))
                }
            }

            else -> Unit
        }
    }

    val onPathSelected: (PathToFile) -> Unit = { p ->
        val index = filePath.indexOf(p)
        if (index >= 0) {
            filePath.removeRange(index + 1, filePath.size)
            currentPath = p.path
            data.clear()
            data.addAll(p.file)
        }
    }
    val onFolderSelected: (GetRepositoryTreeQuery.Entry) -> Unit = { tree ->
        if (tree.type == "tree") {
            val delimiters = if (currentPath.lastOrNull() == ':') "" else "/"
            val nextPath = "$currentPath$delimiters${tree.name}"
            val cached = filePath.firstOrNull { it.path == nextPath }
            if (cached != null) {
                onPathSelected(cached)
            } else {
                currentPath = nextPath
                viewModel.setState(
                    RepoTreeViewModel.MainState.RefreshEvent(nextPath),
                )
            }
        } else {
            val activePath = filePath.lastOrNull()?.path ?: currentPath
            val blob = tree.`object`?.onBlob
            val contentKey =
                FileContentCache.putEntry(
                    CachedFileContent(
                        text = blob?.text,
                        isBinary = blob?.isBinary,
                        isTruncated = blob?.isTruncated == true,
                        byteSize = blob?.byteSize,
                        entryType = tree.type,
                    ),
                )
            localNavyController.navigate(
                AppRoute.FileContent(
                    fileName = tree.name,
                    owner = login,
                    repoName = repoName,
                    refPath = activePath,
                    contentKey = contentKey,
                ),
            )
        }
    }

    Page(title = { Text(text = "Files") }) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (result is UiState.Loading && data.isNotEmpty()) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            when {
                result is UiState.Error && data.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        OfflineError(
                            message = result.message,
                            retryHandler = { viewModel.retry(currentPath) },
                        )
                    }
                }

                result is UiState.Loading && data.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }

                else -> {
                    Form(
                        filePath = filePath,
                        data = data,
                        onPathSelected = onPathSelected,
                        onFolderSelected = onFolderSelected,
                    )
                }
            }
        }
    }
}

@Composable
private fun Form(
    filePath: List<PathToFile>,
    data: List<GetRepositoryTreeQuery.Entry>,
    onPathSelected: (PathToFile) -> Unit,
    onFolderSelected: (GetRepositoryTreeQuery.Entry) -> Unit,
) {
    if (filePath.isEmpty() && data.isEmpty()) return
    Column(
        modifier =
            Modifier
                .padding(8.dp)
                .fillMaxSize(),
        horizontalAlignment = Alignment.Start,
    ) {
        LazyRow(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(filePath.size) { index ->
                val path = filePath[index]
                val relativePath = path.path.substringAfter(":", "")
                val label =
                    if (relativePath.isEmpty()) {
                        "/"
                    } else {
                        relativePath.substringAfterLast("/")
                    }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier =
                        Modifier
                            .clickable {
                                onPathSelected(path)
                            }.padding(horizontal = 4.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (index < filePath.lastIndex || relativePath.isEmpty()) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_chevron_right_white_24dp),
                            contentDescription = "separator",
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.size(8.dp))
        if (data.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Empty directory",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            OutlinedCard(
                modifier =
                    Modifier
                        .padding(vertical = 8.dp)
                        .navigationBarsPadding(),
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(4.dp),
                    modifier =
                        Modifier
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    items(data.size) { index ->
                        if (index > 0) {
                            HorizontalDivider()
                        }
                        data[index].let { tree ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp)
                                        .clickable {
                                            onFolderSelected(tree)
                                        },
                            ) {
                                Icon(
                                    painter =
                                        painterResource(
                                            if (tree.type == "tree") {
                                                R.drawable.folder_svgrepo_com
                                            } else {
                                                R.drawable.ic_file_black_24dp
                                            },
                                        ),
                                    tint =
                                        if (tree.type == "tree") {
                                            MaterialTheme.primerColors.folder
                                        } else {
                                            MaterialTheme.primerColors.fgMuted
                                        },
                                    contentDescription = "Icon",
                                    modifier = Modifier.size(24.dp),
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(text = tree.name)
                            }
                        }
                    }
                }
            }
        }
    }
}
