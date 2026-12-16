package com.jk.gogit.repositorydetails

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.toColorInt
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.hoppers.GetRepoDetailsQuery
import com.jk.gogit.R
import com.jk.gogit.UiState
import com.jk.gogit.components.GoGitMarkdown
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.TitleText
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.navigation.AppScreens
import com.jk.gogit.navigation.NavigationArgs
import com.jk.gogit.overview.InfoRow
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun RepoDetailScreen() {
    val localNavyController = LocalNavController.current
    val previousSavedState =
        remember { localNavyController.previousBackStackEntry?.savedStateHandle }
    val currentSavedState =
        remember { localNavyController.currentBackStackEntry?.savedStateHandle }
    val login =
        remember(previousSavedState) {
            previousSavedState?.get<String>(AppScreens.USERPROFILE.route).orEmpty()
        }
    val repoName =
        remember(previousSavedState) {
            previousSavedState?.get<String>(AppScreens.REPODETAIL.route).orEmpty()
        }
    val rawPath =
        remember(previousSavedState) {
            previousSavedState?.get<String>(AppScreens.REPOLIST.route)
        }
    if (login.isBlank() || repoName.isBlank()) {
        Page {
            OfflineError(message = "Repository details are unavailable.")
        }
        return
    }
    val readmePath =
        if (rawPath.isNullOrBlank() || rawPath == "null") "HEAD:README.md" else "$rawPath:README.md"

    val viewModel =
        koinViewModel<RepoDetailViewModel>(parameters = {
            parametersOf(
                login,
                repoName,
                readmePath,
            )
        })
    val needsRefreshFlow = currentSavedState?.getStateFlow(NavigationArgs.NEEDS_REFRESH, false)
    val needsRefresh by (
        needsRefreshFlow?.collectAsState() ?: remember { mutableStateOf(false) }
    )
    LaunchedEffect(needsRefresh) {
        if (needsRefresh) {
            currentSavedState?.set(NavigationArgs.NEEDS_REFRESH, false)
            viewModel.refresh()
        }
    }
    val scrollState = rememberScrollState()
    val titleKey = remember { mutableStateOf("") }
    val titleValue = remember { mutableStateOf("") }
    val selectedBranch by viewModel.selectedBranchStateFlow.collectAsState()

    Page(
        title = {
            Column {
                if (titleKey.value.isNotEmpty()) {
                    Text(
                        text = titleKey.value,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (titleValue.value.isNotEmpty()) {
                    TitleText(title = titleValue.value)
                }
            }
        },
    ) {
        when (val result = viewModel.userListStateFlow.collectAsState().value) {
            is UiState.Loading ->
                CircularProgressIndicator()

            is UiState.Content<*> -> {
                val repo = result.data as GetRepoDetailsQuery.Repository
                val effectiveBranch = selectedBranch.ifBlank { repo.defaultBranchRef?.name.orEmpty() }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top),
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(scrollState)
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    RepoDetailHeader(repo = repo)
                    RepoDetail(
                        repo = repo,
                        selectedBranch = effectiveBranch,
                        onBranchSelected = { branch ->
                            viewModel.switchBranch(branch)
                        },
                    )
                }
                LaunchedEffect(Unit) {
                    scrollState.scrollTo(0)
                    snapshotFlow { scrollState.value }
                        .collect { scrollOffset ->
                            if (scrollOffset > 100) {
                                titleKey.value = repo.owner.login
                                titleValue.value = repo.name
                            } else {
                                titleKey.value = ""
                                titleValue.value = ""
                            }
                        }
                }
            }

            is UiState.Error ->
                OfflineError(
                    message = result.message,
                    retryHandler = { viewModel.refresh() },
                )

            is UiState.Empty -> {}
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepoDetail(
    repo: GetRepoDetailsQuery.Repository,
    selectedBranch: String,
    onBranchSelected: (String) -> Unit,
) {
    val localNavController = LocalNavController.current
    val savedStateHandle =
        remember { localNavController.currentBackStackEntry?.savedStateHandle }
    val modalSheetState = rememberModalBottomSheetState()
    val coroutineScope = rememberCoroutineScope()
    var isSheetOpen by rememberSaveable { mutableStateOf(false) }

    OutlinedCard {
        InfoRow(
            iconId = R.drawable.issue_opened_16,
            label = "Issue",
            count = repo.issues.totalCount,
        ) {
            savedStateHandle?.let {
                it[NavigationArgs.USER_NAME] = repo.owner.login
                it[NavigationArgs.REPO_NAME] = repo.name
                it[NavigationArgs.IS_PULL_REQUEST] = false
            }
            localNavController.navigate(AppScreens.PULLREQUESTS.route)
        }

        InfoRow(
            iconId = R.drawable.git_pull_request_merge,
            label = "Pull Requests",
            count = repo.pullRequests.totalCount,
        ) {
            savedStateHandle?.let {
                it[NavigationArgs.USER_NAME] = repo.owner.login
                it[NavigationArgs.REPO_NAME] = repo.name
                it[NavigationArgs.IS_PULL_REQUEST] = true
            }
            localNavController.navigate(AppScreens.PULLREQUESTS.route)
        }
        InfoRow(
            iconId = R.drawable.baseline_star_24,
            label = "Stars",
            count = repo.stargazerCount,
            tint = Color("#FFA500".toColorInt()),
        ) {
            if (repo.stargazerCount > 0) {
                savedStateHandle?.let {
                    it[NavigationArgs.USER_NAME] = repo.owner.login
                    it[NavigationArgs.REPO_NAME] = repo.name
                    it[NavigationArgs.FILTER] = "stargazers"
                }
                localNavController.navigate(AppScreens.USERLIST.route)
            }
        }
        InfoRow(iconId = R.drawable.baseline_fork_left_24, label = "Forks", count = repo.forkCount) {
            if (repo.forkCount > 0) {
                savedStateHandle
                    ?.keys()
                    ?.toList()
                    ?.filter { it != NavigationArgs.NEEDS_REFRESH }
                    ?.forEach { savedStateHandle.remove<Any>(it) }

                savedStateHandle?.let {
                    it[AppScreens.REPOLIST.route] = repo.owner.login
                    it[NavigationArgs.REPO_NAME] = repo.name
                    it[NavigationArgs.FILTER] = "Forks"
                }
                localNavController.navigate(AppScreens.REPOLIST.route)
            }
        }
        InfoRow(
            iconId = R.drawable.baseline_remove_red_eye_24,
            label = "Watchers",
            count = repo.watchers.totalCount,
        ) {
            if (repo.watchers.totalCount > 0) {
                savedStateHandle
                    ?.keys()
                    ?.toList()
                    ?.filter { it != NavigationArgs.NEEDS_REFRESH }
                    ?.forEach { savedStateHandle.remove<Any>(it) }

                savedStateHandle?.let {
                    it[NavigationArgs.USER_NAME] = repo.owner.login
                    it[NavigationArgs.REPO_NAME] = repo.name
                    it[NavigationArgs.FILTER] = "watchers"
                }
                localNavController.navigate(AppScreens.USERLIST.route)
            }
        }
        HorizontalDivider()
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.branch_svgrepo_com),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = selectedBranch,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1,
                        modifier = Modifier.widthIn(max = 200.dp),
                    )
                }
                TextButton(onClick = { isSheetOpen = true }) {
                    Text(text = "Change branch")
                }
            }
            HorizontalDivider()
            InfoRow(iconId = R.drawable.code_2_svgrepo_com, label = "Code") {
                localNavController.currentBackStackEntry
                    ?.savedStateHandle
                    ?.let {
                        it[AppScreens.USERPROFILE.route] = repo.owner.login
                        it[AppScreens.REPOLIST.route] = selectedBranch
                        it[AppScreens.REPODETAIL.route] = repo.name
                    }
                localNavController.navigate(AppScreens.REPOTREESCREEN.route)
            }
            InfoRow(
                iconId = R.drawable.commit_svgrepo_com,
                label = "Commits",
                count =
                    repo.selectedBranchCommit
                        ?.onCommit
                        ?.history
                        ?.totalCount,
            ) {
                localNavController.currentBackStackEntry
                    ?.savedStateHandle
                    ?.let {
                        it[AppScreens.USERPROFILE.route] = repo.owner.login
                        it[AppScreens.REPOLIST.route] = selectedBranch
                        it[AppScreens.REPODETAIL.route] = repo.name
                    }

                localNavController.navigate(AppScreens.COMMITLIST.route)
            }
        }
    }

    val readmeText = repo.readme?.onBlob?.text
    if (!readmeText.isNullOrBlank()) {
        OutlinedCard(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.git_repository_line_1),
                        contentDescription = "README",
                        modifier = Modifier.size(18.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "README.md",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                HorizontalDivider(modifier = Modifier.padding(bottom = 12.dp))
                GoGitMarkdown(
                    markdown = readmeText,
                    modifier = Modifier.fillMaxWidth(),
                    owner = repo.owner.login,
                    repo = repo.name,
                    branch = selectedBranch.ifBlank { repo.defaultBranchRef?.name.orEmpty() },
                )
            }
        }
    }
    if (isSheetOpen) {
        val defaultBranch = repo.defaultBranchRef?.name.orEmpty()
        val branches =
            remember(repo.refs, defaultBranch, selectedBranch) {
                buildList {
                    if (defaultBranch.isNotBlank()) add(defaultBranch)
                    if (selectedBranch.isNotBlank() && selectedBranch != defaultBranch) add(selectedBranch)
                    repo.refs?.commits.orEmpty().mapNotNull { it?.name }.forEach { name ->
                        if (name !in this) add(name)
                    }
                }
            }
        BottomSheetLayout(
            modalSheetState = modalSheetState,
            selectedBranch = selectedBranch,
            defaultBranch = defaultBranch,
            branchNames = branches,
            onDismiss = { isSheetOpen = false },
            onBranchSelected = { sb ->
                onBranchSelected(sb)
                coroutineScope.launch { modalSheetState.hide() }.invokeOnCompletion {
                    isSheetOpen = false
                }
            },
        )
    }
}

@Composable
fun RepoDetailHeader(repo: GetRepoDetailsQuery.Repository) {
    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val painter =
                rememberAsyncImagePainter(
                    model =
                        ImageRequest
                            .Builder(LocalContext.current)
                            .data(repo.owner.avatarUrl)
                            .build(),
                    contentScale = ContentScale.Crop,
                )

            Image(
                painter = painter,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(20.dp)
                        .clip(CircleShape),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = repo.owner.login)
        }
        Spacer(modifier = Modifier.height(4.dp))
        TitleText(title = repo.name)
        if (repo.isFork) {
            Text(
                text = "Forked from ${repo.owner.login}/${repo.name}",
                style = MaterialTheme.typography.bodySmall.copy(MaterialTheme.colorScheme.primary),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(id = R.drawable.baseline_star_24),
                contentDescription = null,
                tint = Color("#FFA500".toColorInt()),
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = "${repo.stargazerCount} Stars")
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                painter = painterResource(id = R.drawable.baseline_fork_left_24),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text = "${repo.forkCount} Forks")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheetLayout(
    modalSheetState: SheetState,
    defaultBranch: String,
    selectedBranch: String,
    branchNames: List<String>,
    onBranchSelected: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()

    val isSheetFullScreen by remember { mutableStateOf(false) }
    val modifier =
        if (isSheetFullScreen) {
            Modifier.fillMaxSize()
        } else {
            Modifier.fillMaxWidth()
        }

    BackHandler(modalSheetState.isVisible) {
        coroutineScope.launch { modalSheetState.hide() }.invokeOnCompletion {
            onDismiss()
        }
    }

    ModalBottomSheet(
        sheetState = modalSheetState,
        onDismissRequest = { onDismiss() },
        content = {
            Column(
                modifier = modifier,
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(4.dp),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                ) {
                    items(branchNames.size) { index ->
                        if (index > 0) {
                            HorizontalDivider()
                        }
                        val branchName = branchNames[index]
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onBranchSelected(branchName)
                                    }.padding(12.dp),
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
                                    Card {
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
        },
    )
}
