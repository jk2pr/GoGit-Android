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
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.jk.gogit.navigation.AppRoute
import com.jk.gogit.ui.theme.primerColors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
fun RepositoryListScreen(
    login: String = AuthManager.getLogin().orEmpty(),
    isStarred: Boolean = false,
    isOrg: Boolean = false,
    filter: String = "",
    repoName: String = "",
) {
    val resolvedLogin = login.ifBlank { AuthManager.getLogin().orEmpty() }
    val viewModel =
        koinViewModel<RepoListViewModel>(parameters = {
            parametersOf(
                resolvedLogin,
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
            is UiState.Error ->
                OfflineError(
                    message = result.message,
                    retryHandler = { viewModel.retry() },
                )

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
                    localNavController.navigate(
                        AppRoute.RepoDetail(
                            owner = repo.owner.login,
                            repoName = repo.repoName,
                            branch = repo.defaultBranchRef?.name.orEmpty(),
                        ),
                    )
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
                text = repo.stargazerCount.toString(),
                res = R.drawable.baseline_star_24,
                tint = MaterialTheme.primerColors.star,
            )
            IconWithText(
                text = repo.forkCount.toString(),
                res = R.drawable.baseline_fork_left_24,
                tint = LocalContentColor.current,
            )
        }
        Text(
            text = "Updated on " + repo.updatedAt.toString(),
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.End,
        )
    }
}
