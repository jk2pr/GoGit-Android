package com.jk.gogit.repos

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hoppers.fragment.Repos
import com.hoppers.networkmodule.AuthManager
import com.jk.gogit.R
import com.jk.gogit.UiState
import com.jk.gogit.components.DropdownFilter
import com.jk.gogit.components.IconWithText
import com.jk.gogit.components.OfflineError
import com.jk.gogit.components.Page
import com.jk.gogit.components.RepositoryItem
import com.jk.gogit.components.localproviders.LocalNavController
import com.jk.gogit.navigation.AppScreens
import com.jk.gogit.navigation.NavigationArgs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun RepositoryListScreen() {
    val localNavyController = LocalNavController.current
    val savedStateHandle =
        remember { localNavyController.previousBackStackEntry?.savedStateHandle }
    val login =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(AppScreens.REPOLIST.route)
                ?: AuthManager.getLogin().orEmpty()
        }
    val isStarred =
        remember(savedStateHandle) {
            savedStateHandle?.get<Boolean>(AppScreens.USERPROFILE.route) ?: false
        }
    val isOrg =
        remember(savedStateHandle) {
            savedStateHandle?.get<Boolean>(AppScreens.REPODETAIL.route) ?: false
        }
    val filter =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(NavigationArgs.FILTER).orEmpty()
        }
    val repoName =
        remember(savedStateHandle) {
            savedStateHandle?.get<String>(NavigationArgs.REPO_NAME).orEmpty()
        }

    val viewModel =
        koinViewModel<RepoListViewModel>(parameters = {
            parametersOf(
                login,
                isStarred,
                isOrg,
                filter,
                repoName,
            )
        })
    Page(title = {
        Text(
            text =
                if (isStarred) {
                    "Starred Repositories"
                } else if (filter.isNotEmpty()) {
                    filter
                } else {
                    "Repositories"
                },
        )
    }) {
        when (val result = viewModel.repoStateFlow.collectAsState().value) {
            is UiState.Loading -> CircularProgressIndicator()
            is UiState.Error -> OfflineError(message = result.message)
            is UiState.Empty -> {}
            is UiState.Content<*> -> {
                val nodes = result.data as List<*>
                if (nodes.isEmpty()) {
                    Text(
                        text = "No repositories found",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxSize(),
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top),
                    ) {
                        if (filter.isEmpty()) {
                            val languageMap = viewModel.languageMapStateFlow.collectAsState().value
                            DropdownFilter(options = languageMap.keys.toList()) { language ->
                                viewModel.setState(RepoListViewModel.MainState.FilterEvent(language))
                            }
                        }
                        LazyColumn(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .navigationBarsPadding(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                        ) {
                            items(nodes.size) {
                                if (it > 0) HorizontalDivider()
                                nodes[it]?.let { nodes ->
                                    if (filter == "Forks") {
                                        ForksItem(nodes as Repos)
                                    } else {
                                        RepositoryItem(nodes as Repos)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ForksItem(repo: Repos) {
    val localNavController = LocalNavController.current
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
                .clickable {
                    localNavController.currentBackStackEntry
                        ?.savedStateHandle
                        ?.let {
                            it[AppScreens.USERPROFILE.route] = repo.owner.login
                            it[AppScreens.REPOLIST.route] = repo.defaultBranchRef?.name.orEmpty()
                            it[AppScreens.REPODETAIL.route] = repo.repoName
                        }
                    localNavController.navigate(AppScreens.REPODETAIL.route)
                },
    ) {
        Text(
            text = "${repo.owner.login}/${repo.repoName}",
            style = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.primary),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconWithText(
                repo.stargazerCount.toString(),
                R.drawable.baseline_star_24,
                tint =
                    Color(
                        android.graphics.Color.parseColor("#FFA500"),
                    ),
            )
            IconWithText(repo.forkCount.toString(), R.drawable.baseline_fork_left_24)
        }
        Text(
            text = "Updated on " + repo.updatedAt.toString(),
            style = MaterialTheme.typography.bodySmall,
            //   fontFamily = FontFamily(Font(R.font.bebasneue_light)),
            textAlign = TextAlign.End,
        )
    }
}
